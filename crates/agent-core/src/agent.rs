use crate::{Config, state::AppState};
use anyhow::Result;
use axum::{
    Router,
    extract::ws::{Message, WebSocket},
    extract::{State, WebSocketUpgrade},
    response::IntoResponse,
    routing::get,
};
use monitoring::SystemMonitor;
use std::sync::Arc;
use tokio::{
    net::TcpListener,
    time::{Duration, interval},
};
use tracing::{debug, info, warn};

pub struct Agent {
    pub config: Config,
}

impl Agent {
    pub fn new(config: Config) -> Self {
        Self { config }
    }

    pub async fn run(&self) -> Result<()> {
        info!("PORTHOLE agent v{} starting", env!("CARGO_PKG_VERSION"));

        let state = Arc::new(AppState::new());

        // ── System monitoring broadcast (1 s) ─────────────────────────────
        let mon_tx = state.snapshot_tx.clone();
        tokio::spawn(async move {
            let (mut monitor, _) = SystemMonitor::new();
            let mut tick = interval(Duration::from_secs(1));
            loop {
                tick.tick().await;
                if let Ok(snap) = monitor.snapshot() {
                    let _ = mon_tx.send(snap);
                }
            }
        });

        // ── Media "Now Playing" broadcast (3 s) ───────────────────────────
        let media_tx = state.media_tx.clone();
        tokio::spawn(async move {
            let mut tick = interval(Duration::from_secs(3));
            loop {
                tick.tick().await;
                let np = media::now_playing().await;
                let _ = media_tx.send(np);
            }
        });

        // ── mDNS advertisement ────────────────────────────────────────────
        let _mdns = transport::wifi::advertise_mdns(self.config.listen_port).unwrap_or_else(|e| {
            warn!("mDNS start failed (non-fatal): {e}");
            // Return a no-op handle
            transport::wifi::MdnsHandle::noop()
        });

        // ── HTTP + WebSocket server ───────────────────────────────────────
        let app = Router::new()
            .route("/ws", get(ws_handler))
            .route("/health", get(|| async { "ok" }))
            .with_state(state);

        let addr = format!("0.0.0.0:{}", self.config.listen_port);
        let listener = TcpListener::bind(&addr).await?;
        info!(
            "Listening on {addr}  (USB: adb reverse tcp:{p} tcp:{p})",
            p = self.config.listen_port
        );
        axum::serve(listener, app).await?;
        Ok(())
    }

    pub async fn shutdown(&self) {
        warn!("Agent shutting down");
    }
}

async fn ws_handler(ws: WebSocketUpgrade, State(state): State<Arc<AppState>>) -> impl IntoResponse {
    ws.on_upgrade(move |socket| handle_socket(socket, state))
}

#[derive(serde::Serialize)]
#[serde(tag = "msg_type", rename_all = "snake_case")]
enum ServerMessage<'a> {
    Snapshot(&'a monitoring::Snapshot),
    NowPlaying(&'a media::NowPlaying),
}

async fn handle_socket(mut socket: WebSocket, state: Arc<AppState>) {
    let mut snap_rx = state.snapshot_tx.subscribe();
    let mut media_rx = state.media_tx.subscribe();
    info!("Android client connected");

    loop {
        tokio::select! {
            Ok(snap) = snap_rx.recv() => {
                let msg = ServerMessage::Snapshot(&snap);
                if let Ok(json) = serde_json::to_string(&msg)
                    && socket.send(Message::Text(json.into())).await.is_err() { break; }
            }
            Ok(np) = media_rx.recv() => {
                let msg = ServerMessage::NowPlaying(&np);
                if let Ok(json) = serde_json::to_string(&msg)
                    && socket.send(Message::Text(json.into())).await.is_err() { break; }
            }
            Some(msg) = socket.recv() => {
                match msg {
                    Ok(Message::Text(text)) => handle_input(text.as_str()),
                    Ok(Message::Close(_)) | Err(_) => break,
                    _ => {}
                }
            }
        }
    }
    info!("Android client disconnected");
}

fn handle_input(json: &str) {
    #[derive(serde::Deserialize)]
    struct Event {
        #[serde(rename = "type")]
        kind: String,
        x: Option<f32>,
        y: Option<f32>,
        button: Option<String>,
        double_click: Option<bool>,
        delta_x: Option<f32>,
        delta_y: Option<f32>,
        key: Option<String>,
        id: Option<String>,
        action: Option<String>,
        text: Option<String>,
    }

    let Ok(ev) = serde_json::from_str::<Event>(json) else {
        return;
    };

    match ev.kind.as_str() {
        "mouse_move" => input::mouse_move(ev.x.unwrap_or(0.0), ev.y.unwrap_or(0.0)),
        "mouse_click" => input::mouse_click(
            ev.button.as_deref().unwrap_or("left"),
            ev.double_click.unwrap_or(false),
        ),
        "mouse_scroll" => input::mouse_scroll(ev.delta_x.unwrap_or(0.0), ev.delta_y.unwrap_or(0.0)),
        "key_press" => input::key_press(ev.key.as_deref().unwrap_or("")),
        "type_text" => input::type_text(ev.text.as_deref().unwrap_or("")),
        "button_press" => {
            debug!(
                "Button {} → {}",
                ev.id.as_deref().unwrap_or("?"),
                ev.action.as_deref().unwrap_or("?")
            );
            input::button_action(ev.action.as_deref().unwrap_or(""));
        }
        other => debug!("Unknown event type: {other}"),
    }
}
