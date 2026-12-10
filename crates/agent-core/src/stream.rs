//! Display mode: applies the Win+P topology the phone picked, then streams
//! the chosen monitor as JPEG frames until stopped.

use crate::commands::Reply;
use axum::extract::ws::Message;
use platform::{Monitor, Topology};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};
use tokio::sync::mpsc;
use tracing::warn;

const FRAME_INTERVAL: Duration = Duration::from_millis(100);
const TOPOLOGY_SETTLE: Duration = Duration::from_millis(1500);

/// The monitor currently streamed to one phone, used to map touches.
pub type Target = Arc<Mutex<Option<Monitor>>>;

/// Picks which monitor the phone should show for a projection mode.
pub fn pick_monitor(topology: Topology, monitors: &[Monitor]) -> Option<Monitor> {
    let primary = monitors.iter().find(|m| m.primary).or(monitors.first());
    match topology {
        Topology::Extend => monitors.iter().find(|m| !m.primary).or(primary),
        _ => primary,
    }
    .copied()
}

/// Maps a normalised (0..1) touch on the phone to desktop pixels.
pub fn to_desktop(m: &Monitor, nx: f32, ny: f32) -> (i32, i32) {
    let x = m.x + (nx.clamp(0.0, 1.0) * (m.width - 1) as f32).round() as i32;
    let y = m.y + (ny.clamp(0.0, 1.0) * (m.height - 1) as f32).round() as i32;
    (x, y)
}

fn json(reply: &Reply) -> Message {
    Message::Text(serde_json::to_string(reply).unwrap_or_default().into())
}

/// Runs until the task is aborted or the socket's channel closes. A viewer
/// (`apply_topology == false`) streams without touching the Win+P mode.
pub async fn run(mode: String, apply_topology: bool, out: mpsc::Sender<Message>, target: Target) {
    let Some(topology) = Topology::parse(&mode) else {
        let _ = out
            .send(json(&Reply::err(format!("Bilinmeyen ekran modu: {mode}"))))
            .await;
        return;
    };

    let applied = tokio::task::spawn_blocking(move || {
        let result = if apply_topology {
            platform::set_topology(topology)
        } else {
            Ok(())
        };
        if apply_topology && result.is_ok() {
            std::thread::sleep(TOPOLOGY_SETTLE);
        }
        (result, platform::monitors())
    })
    .await;
    let Ok((result, monitors)) = applied else {
        return;
    };

    if let Err(e) = result {
        let _ = out.send(json(&Reply::err(e.to_string()))).await;
    }
    if apply_topology
        && matches!(topology, Topology::Extend | Topology::SecondScreenOnly)
        && monitors.len() < 2
    {
        let text = "İkinci ekran yok: genişletmek için PC'de sanal ekran sürücüsü (IddCx) gerekir; ana ekran gösteriliyor";
        let _ = out.send(json(&Reply::err(text))).await;
    }
    let Some(monitor) = pick_monitor(topology, &monitors) else {
        let _ = out
            .send(json(&Reply::err("Aktif monitör bulunamadı")))
            .await;
        return;
    };
    if let Ok(mut t) = target.lock() {
        *t = Some(monitor);
    }
    let info = Reply::DisplayInfo {
        active: true,
        mode,
        width: monitor.width,
        height: monitor.height,
    };
    if out.send(json(&info)).await.is_err() {
        return;
    }

    loop {
        let started = Instant::now();
        let frame = tokio::task::spawn_blocking(move || display::capture_jpeg(&monitor)).await;
        match frame {
            Ok(Ok(jpeg)) => {
                if out.send(Message::Binary(jpeg.into())).await.is_err() {
                    break;
                }
            }
            Ok(Err(e)) => warn!("capture failed: {e}"),
            Err(_) => break,
        }
        tokio::time::sleep(FRAME_INTERVAL.saturating_sub(started.elapsed())).await;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const PRIMARY: Monitor = Monitor {
        x: 0,
        y: 0,
        width: 1920,
        height: 1080,
        primary: true,
    };
    const SECOND: Monitor = Monitor {
        x: 1920,
        y: 0,
        width: 1280,
        height: 720,
        primary: false,
    };

    #[test]
    fn extend_streams_the_second_screen() {
        assert_eq!(
            pick_monitor(Topology::Extend, &[PRIMARY, SECOND]),
            Some(SECOND)
        );
        assert_eq!(
            pick_monitor(Topology::Duplicate, &[PRIMARY, SECOND]),
            Some(PRIMARY)
        );
        assert_eq!(pick_monitor(Topology::Extend, &[PRIMARY]), Some(PRIMARY));
        assert_eq!(pick_monitor(Topology::Extend, &[]), None);
    }

    #[test]
    fn touches_map_into_the_monitor() {
        assert_eq!(to_desktop(&SECOND, 0.0, 0.0), (1920, 0));
        assert_eq!(to_desktop(&SECOND, 1.0, 1.0), (3199, 719));
        assert_eq!(to_desktop(&SECOND, 2.0, -1.0), (3199, 0));
    }
}
