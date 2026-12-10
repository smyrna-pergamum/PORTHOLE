//! PORTHOLE desktop agent: runs the agent server, shows the pairing QR code
//! and connection status, and lives in the system tray when minimised.

use agent_core::{Agent, AppState, ClientInfo, Config, Transport, pairing};
use qrcode::{QrCode, render::svg};
use serde::Serialize;
use std::sync::Arc;
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Manager, WindowEvent};

const PORT: u16 = 7437;
const MAIN: &str = "main";

struct Shared(Arc<AppState>);

#[derive(Serialize)]
struct Status {
    version: &'static str,
    host: String,
    ip: Option<String>,
    port: u16,
    transport: Transport,
    clients: Vec<ClientInfo>,
}

#[derive(Serialize)]
struct Pairing {
    transport: Transport,
    ok: bool,
    message: String,
    url: Option<String>,
    qr_svg: Option<String>,
}

#[tauri::command]
fn agent_status(state: tauri::State<'_, Shared>) -> Status {
    Status {
        version: env!("CARGO_PKG_VERSION"),
        host: pairing::host_name(),
        ip: pairing::lan_ip().map(|ip| ip.to_string()),
        port: PORT,
        transport: state.0.transport(),
        clients: state.0.clients(),
    }
}

fn qr_svg(url: &str) -> Option<String> {
    let code = QrCode::new(url.as_bytes()).ok()?;
    Some(
        code.render::<svg::Color>()
            .min_dimensions(240, 240)
            .quiet_zone(true)
            .dark_color(svg::Color("#080E1A"))
            .light_color(svg::Color("#FFFFFF"))
            .build(),
    )
}

/// Builds the QR code for the chosen transport. USB also sets up
/// `adb reverse` so the phone can reach the agent on its own localhost.
#[tauri::command]
async fn pairing_qr(
    transport: Transport,
    state: tauri::State<'_, Shared>,
) -> Result<Pairing, String> {
    state.0.set_transport(transport);
    let token = state.0.token();
    let (ok, message, host) = match transport {
        Transport::Wifi => match pairing::lan_ip() {
            Some(ip) => (
                true,
                format!("Telefon ve PC aynı Wi-Fi ağında olmalı · {ip}:{PORT}"),
                Some(ip.to_string()),
            ),
            None => (false, "Ağ bağlantısı bulunamadı".to_string(), None),
        },
        Transport::Usb => {
            let result = tauri::async_runtime::spawn_blocking(|| pairing::adb_reverse(PORT))
                .await
                .map_err(|e| e.to_string())?;
            match result {
                Ok(devices) => (
                    true,
                    format!("USB hazır · {} cihaz (adb reverse)", devices.len()),
                    Some("127.0.0.1".to_string()),
                ),
                Err(e) => (false, e.to_string(), Some("127.0.0.1".to_string())),
            }
        }
        Transport::Bluetooth => {
            let result =
                tauri::async_runtime::spawn_blocking(|| agent_core::bluetooth::start(PORT))
                    .await
                    .map_err(|e| e.to_string())?;
            match result {
                Ok(address) => (
                    true,
                    format!(
                        "Bluetooth hazır · {address} · ilk bağlantıda iki cihazda da eşleşme onayı istenir"
                    ),
                    Some(address),
                ),
                Err(e) => (false, e.to_string(), None),
            }
        }
    };
    let url = host.map(|h| pairing::pairing_url(transport, &h, PORT, &token));
    let qr = url.as_deref().and_then(qr_svg);
    Ok(Pairing {
        transport,
        ok,
        message,
        url,
        qr_svg: qr,
    })
}

/// Invalidates every paired phone and issues a new QR code secret.
#[tauri::command]
fn reset_pairing(state: tauri::State<'_, Shared>) {
    state.0.reset_token();
}

fn show_main(app: &AppHandle) {
    if let Some(w) = app.get_webview_window(MAIN) {
        let _ = w.unminimize();
        let _ = w.show();
        let _ = w.set_focus();
    }
}

fn build_tray(app: &AppHandle) -> tauri::Result<()> {
    let show = MenuItem::with_id(app, "show", "PORTHOLE'u göster", true, None::<&str>)?;
    let quit = MenuItem::with_id(app, "quit", "Çıkış", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&show, &quit])?;
    let mut tray = TrayIconBuilder::with_id("porthole")
        .tooltip("PORTHOLE Agent")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| match event.id.as_ref() {
            "show" => show_main(app),
            "quit" => app.exit(0),
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                show_main(tray.app_handle());
            }
        });
    if let Some(icon) = app.default_window_icon() {
        tray = tray.icon(icon.clone());
    }
    tray.build(app)?;
    Ok(())
}

pub fn run() {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()),
        )
        .init();

    let agent = Agent::new(Config {
        listen_port: PORT,
        ..Config::default()
    });
    let shared = Shared(agent.state());

    tauri::Builder::default()
        .manage(shared)
        .invoke_handler(tauri::generate_handler![
            agent_status,
            pairing_qr,
            reset_pairing
        ])
        .setup(move |app| {
            build_tray(app.handle())?;
            tauri::async_runtime::spawn(async move {
                if let Err(e) = agent.run().await {
                    tracing::error!("Agent exited: {e}");
                }
            });
            Ok(())
        })
        .on_window_event(|window, event| match event {
            // Closing or minimising keeps the agent running in the tray.
            WindowEvent::CloseRequested { api, .. } => {
                api.prevent_close();
                let _ = window.hide();
            }
            WindowEvent::Resized(_) if window.is_minimized().unwrap_or(false) => {
                let _ = window.hide();
            }
            _ => {}
        })
        .run(tauri::generate_context!())
        .expect("PORTHOLE desktop agent failed to start");
}
