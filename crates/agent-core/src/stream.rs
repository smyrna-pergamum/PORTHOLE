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

/// The desktop layout from before an Extend session, put back when it ends
/// so the virtual monitor does not stay on the PC's desktop.
pub type SavedLayout = Arc<Mutex<Option<platform::DisplayLayout>>>;

/// Restores the layout saved by [`run`], if any. Blocking.
pub fn restore_layout(saved: &SavedLayout) {
    let layout = saved.lock().ok().and_then(|mut l| l.take());
    if let Some(layout) = layout
        && let Err(e) = platform::restore_layout(&layout)
    {
        warn!("{e}");
    }
}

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

/// What to do with the Win+P mode, given the PC's displays.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Plan {
    /// Apply the requested topology.
    Apply,
    /// Nothing to change: one screen, which the phone mirrors.
    MirrorOnly,
    /// A second screen is needed but Windows has none: mirror instead.
    NoSecondScreen,
}

/// Windows can only switch topology when a second display exists. With a
/// single monitor and no virtual display driver, SetDisplayConfig fails with
/// code 31, so the phone simply mirrors the PC screen instead.
pub fn plan(topology: Topology, monitors: usize, virtual_driver: bool) -> Plan {
    if monitors >= 2 || virtual_driver {
        return Plan::Apply;
    }
    match topology {
        Topology::Extend | Topology::SecondScreenOnly => Plan::NoSecondScreen,
        Topology::Duplicate | Topology::PcScreenOnly => Plan::MirrorOnly,
    }
}

pub const NO_SECOND_SCREEN: &str = "PC'de ikinci ekran yok: Windows yalnızca tek ekran görüyor. \
Telefon şimdilik PC ekranını çoğaltıyor. Gerçek genişletme için PC'ye sanal ekran sürücüsü \
(IddCx, ör. Virtual Display Driver) kurun; PORTHOLE Agent → Ekran sekmesine bakın.";

/// Runs until the task is aborted or the socket's channel closes. A viewer
/// (`apply_topology == false`) streams without touching the Win+P mode.
pub async fn run(
    mode: String,
    apply_topology: bool,
    out: mpsc::Sender<Message>,
    target: Target,
    saved: SavedLayout,
) {
    let Some(requested) = Topology::parse(&mode) else {
        let _ = out
            .send(json(&Reply::err(format!("Bilinmeyen ekran modu: {mode}"))))
            .await;
        return;
    };

    let applied = tokio::task::spawn_blocking(move || {
        let before = platform::monitors();
        let virtual_driver = !platform::virtual_displays().is_empty();
        let plan = if apply_topology {
            plan(requested, before.len(), virtual_driver)
        } else {
            Plan::MirrorOnly
        };
        if plan == Plan::Apply
            && matches!(requested, Topology::Extend | Topology::SecondScreenOnly)
            && let Ok(mut slot) = saved.lock()
            && slot.is_none()
        {
            *slot = platform::save_layout();
        }
        let result = match plan {
            Plan::Apply => platform::set_topology(requested),
            _ => Ok(()),
        };
        if plan == Plan::Apply && result.is_ok() {
            std::thread::sleep(TOPOLOGY_SETTLE);
        }
        (plan, result, platform::monitors())
    })
    .await;
    let Ok((plan, result, monitors)) = applied else {
        return;
    };

    // The mode the phone actually gets, so its UI shows the truth.
    let mut topology = requested;
    let mut mode = mode;
    if plan == Plan::NoSecondScreen {
        let _ = out.send(json(&Reply::err(NO_SECOND_SCREEN))).await;
        topology = Topology::Duplicate;
        mode = "duplicate".into();
    }
    if let Err(e) = result {
        let _ = out
            .send(json(&Reply::err(format!(
                "{e}. Telefon PC ekranını çoğaltarak gösteriyor."
            ))))
            .await;
        topology = Topology::Duplicate;
        mode = "duplicate".into();
    }
    // Extend was applied but the virtual display did not come up.
    if apply_topology
        && plan == Plan::Apply
        && matches!(topology, Topology::Extend)
        && monitors.len() < 2
    {
        let _ = out.send(json(&Reply::err(NO_SECOND_SCREEN))).await;
        topology = Topology::Duplicate;
        mode = "duplicate".into();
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
                let frame = crate::peripherals::display_frame(jpeg);
                if out.send(Message::Binary(frame.into())).await.is_err() {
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
    fn single_screen_never_calls_windows() {
        assert_eq!(plan(Topology::Duplicate, 1, false), Plan::MirrorOnly);
        assert_eq!(plan(Topology::PcScreenOnly, 1, false), Plan::MirrorOnly);
        assert_eq!(plan(Topology::Extend, 1, false), Plan::NoSecondScreen);
        assert_eq!(
            plan(Topology::SecondScreenOnly, 1, false),
            Plan::NoSecondScreen
        );
        assert_eq!(plan(Topology::Extend, 1, true), Plan::Apply);
        assert_eq!(plan(Topology::Duplicate, 2, false), Plan::Apply);
    }

    #[test]
    fn touches_map_into_the_monitor() {
        assert_eq!(to_desktop(&SECOND, 0.0, 0.0), (1920, 0));
        assert_eq!(to_desktop(&SECOND, 1.0, 1.0), (3199, 719));
        assert_eq!(to_desktop(&SECOND, 2.0, -1.0), (3199, 0));
    }
}
