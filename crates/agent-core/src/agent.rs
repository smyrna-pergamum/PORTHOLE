use crate::commands::{self, Event, Reply};
use crate::stream::{self, Target};
use crate::{Config, pairing, state::AppState};
use anyhow::Result;
use axum::{
    Router,
    extract::ws::{Message, WebSocket},
    extract::{ConnectInfo, Query, State, WebSocketUpgrade},
    http::StatusCode,
    response::{IntoResponse, Response},
    routing::get,
};
use monitoring::SystemMonitor;
use std::collections::HashMap;
use std::net::SocketAddr;
use std::sync::{Arc, Mutex};
use tokio::{
    net::TcpListener,
    sync::mpsc,
    task::JoinHandle,
    time::{Duration, interval},
};
use tracing::{info, warn};

pub struct Agent {
    pub config: Config,
    state: Arc<AppState>,
}

impl Agent {
    pub fn new(config: Config) -> Self {
        let state = Arc::new(AppState::new(pairing::load_or_create_token()));
        Self { config, state }
    }

    /// Shared state for the desktop UI (pairing token, connected phones).
    pub fn state(&self) -> Arc<AppState> {
        self.state.clone()
    }

    pub async fn run(&self) -> Result<()> {
        info!("PORTHOLE agent v{} starting", env!("CARGO_PKG_VERSION"));
        let state = self.state.clone();

        // ── System monitoring broadcast (1 s) ─────────────────────────────
        let mon_tx = state.snapshot_tx.clone();
        tokio::spawn(async move {
            let (mut monitor, _) = SystemMonitor::new();
            let mut tick = interval(Duration::from_secs(1));
            loop {
                tick.tick().await;
                if mon_tx.receiver_count() == 0 {
                    continue;
                }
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
                if media_tx.receiver_count() > 0 {
                    let _ = media_tx.send(media::now_playing().await);
                }
            }
        });

        // ── mDNS advertisement ────────────────────────────────────────────
        let _mdns = transport::wifi::advertise_mdns(self.config.listen_port).unwrap_or_else(|e| {
            warn!("mDNS start failed (non-fatal): {e}");
            transport::wifi::MdnsHandle::noop()
        });

        // ── HTTP + WebSocket server ───────────────────────────────────────
        let app = Router::new()
            .route("/ws", get(ws_handler))
            .route("/health", get(|| async { "ok" }))
            .with_state(state);

        let addr = format!("0.0.0.0:{}", self.config.listen_port);
        let listener = TcpListener::bind(&addr).await?;
        info!("Listening on {addr}");
        axum::serve(
            listener,
            app.into_make_service_with_connect_info::<SocketAddr>(),
        )
        .await?;
        Ok(())
    }
}

async fn ws_handler(
    ws: WebSocketUpgrade,
    Query(query): Query<HashMap<String, String>>,
    ConnectInfo(addr): ConnectInfo<SocketAddr>,
    State(state): State<Arc<AppState>>,
) -> Response {
    let token = query.get("token").map(String::as_str).unwrap_or("");
    if !state.token_matches(token) {
        warn!("Rejected {addr}: invalid pairing token");
        return (StatusCode::UNAUTHORIZED, "invalid pairing token").into_response();
    }
    let device = query
        .get("device")
        .map(|d| d.chars().take(40).collect())
        .unwrap_or_else(|| "Android".to_string());
    ws.on_upgrade(move |socket| handle_socket(socket, state, addr, device))
}

fn text(reply: &Reply) -> Message {
    Message::Text(serde_json::to_string(reply).unwrap_or_default().into())
}

/// Per-connection state that lives as long as the socket.
struct Session {
    id: u64,
    state: Arc<AppState>,
    out: mpsc::Sender<Message>,
    target: Target,
    stream: Option<JoinHandle<()>>,
}

impl Session {
    fn stop_stream(&mut self) {
        if let Some(task) = self.stream.take() {
            task.abort();
        }
        if let Ok(mut t) = self.target.lock() {
            *t = None;
        }
        self.state.set_streaming(self.id, false);
    }

    fn dispatch(&mut self, raw: &str) {
        let Ok(ev) = serde_json::from_str::<Event>(raw) else {
            return;
        };
        match ev.kind.as_str() {
            "display_start" => {
                self.stop_stream();
                let mode = ev.mode.unwrap_or_else(|| "duplicate".into());
                self.state.set_streaming(self.id, true);
                let task = stream::run(mode, self.out.clone(), self.target.clone());
                self.stream = Some(tokio::spawn(task));
            }
            "display_stop" => {
                self.stop_stream();
                let reply = Reply::DisplayInfo {
                    active: false,
                    mode: String::new(),
                    width: 0,
                    height: 0,
                };
                let _ = self.out.try_send(text(&reply));
            }
            "pointer_abs" => {
                let monitor = self.target.lock().ok().and_then(|t| *t);
                if let Some(m) = monitor {
                    let (x, y) = stream::to_desktop(&m, ev.x.unwrap_or(0.0), ev.y.unwrap_or(0.0));
                    input::pointer_abs(x, y, ev.action.as_deref().unwrap_or("move"));
                }
            }
            _ => {
                if commands::handle_input(&ev).is_some() {
                    return;
                }
                let out = self.out.clone();
                tokio::spawn(async move {
                    let replies =
                        tokio::task::spawn_blocking(move || commands::handle_control(&ev))
                            .await
                            .ok()
                            .flatten()
                            .unwrap_or_default();
                    for reply in replies {
                        if matches!(&reply, Reply::Notice { text, .. } if text.is_empty()) {
                            continue;
                        }
                        if out.send(text(&reply)).await.is_err() {
                            break;
                        }
                    }
                });
            }
        }
    }
}

#[derive(serde::Serialize)]
#[serde(tag = "msg_type", rename_all = "snake_case")]
enum Broadcast<'a> {
    Snapshot(&'a monitoring::Snapshot),
    NowPlaying(&'a media::NowPlaying),
}

async fn handle_socket(
    mut socket: WebSocket,
    state: Arc<AppState>,
    addr: SocketAddr,
    device: String,
) {
    let mut snap_rx = state.snapshot_tx.subscribe();
    let mut media_rx = state.media_tx.subscribe();
    let (out, mut out_rx) = mpsc::channel::<Message>(4);
    let id = state.add_client(addr.to_string(), device.clone());
    info!("Phone connected: {device} ({addr})");

    let mut session = Session {
        id,
        state: state.clone(),
        out,
        target: Arc::new(Mutex::new(None)),
        stream: None,
    };
    session.dispatch(r#"{"type":"request_status"}"#);

    loop {
        tokio::select! {
            Ok(snap) = snap_rx.recv() => {
                let msg = serde_json::to_string(&Broadcast::Snapshot(&snap)).unwrap_or_default();
                if socket.send(Message::Text(msg.into())).await.is_err() { break; }
            }
            Ok(np) = media_rx.recv() => {
                let msg = serde_json::to_string(&Broadcast::NowPlaying(&np)).unwrap_or_default();
                if socket.send(Message::Text(msg.into())).await.is_err() { break; }
            }
            Some(msg) = out_rx.recv() => {
                if socket.send(msg).await.is_err() { break; }
            }
            incoming = socket.recv() => match incoming {
                Some(Ok(Message::Text(t))) => session.dispatch(t.as_str()),
                Some(Ok(Message::Close(_))) | Some(Err(_)) | None => break,
                _ => {}
            }
        }
    }
    session.stop_stream();
    state.remove_client(id);
    info!("Phone disconnected: {device} ({addr})");
}
