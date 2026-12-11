use crate::commands::Reply;
use crate::displays::{DisplayClaim, Displays, Release};
use crate::pairing::{self, Transport};
use crate::peripherals::Peripherals;
use crate::stream::{SavedLayout, Target};
use axum::extract::ws::Message;
use media::NowPlaying;
use monitoring::Snapshot;
use serde::Serialize;
use std::collections::HashMap;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{SystemTime, UNIX_EPOCH};
use tokio::sync::{broadcast, mpsc};

/// One phone connected over WebSocket.
#[derive(Debug, Clone, Serialize)]
pub struct ClientInfo {
    pub id: u64,
    pub addr: String,
    pub device: String,
    pub connected_at: u64,
    /// `wifi`, `usb` or `bluetooth`.
    pub via: String,
    /// The phone is showing a PC screen.
    pub streaming: bool,
    /// The phone has sent mouse or keyboard input.
    pub input: bool,
    /// `front` or `back` while the phone streams its camera.
    pub camera: Option<String>,
    /// The phone streams its microphone.
    pub mic: bool,
}

pub struct AppState {
    pub snapshot_tx: broadcast::Sender<Snapshot>,
    pub media_tx: broadcast::Sender<NowPlaying>,
    token: Mutex<String>,
    transport: Mutex<Transport>,
    clients: Mutex<Vec<ClientInfo>>,
    displays: Mutex<Displays>,
    /// The PC's screen layout from before the phones changed it, put back
    /// when none of them shows a screen any more.
    pub layout: SavedLayout,
    /// Serialises changes to the PC's screen layout.
    pub arranging: Mutex<()>,
    /// Outgoing message queue of each connected phone, for PC-side commands.
    links: Mutex<HashMap<u64, mpsc::Sender<Message>>>,
    pub peripherals: Peripherals,
    next_id: AtomicU64,
}

fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0)
}

impl AppState {
    pub fn new(token: String) -> Self {
        let (snapshot_tx, _) = broadcast::channel(32);
        let (media_tx, _) = broadcast::channel(16);
        Self {
            snapshot_tx,
            media_tx,
            token: Mutex::new(token),
            transport: Mutex::new(Transport::Wifi),
            clients: Mutex::new(Vec::new()),
            displays: Mutex::new(Displays::default()),
            layout: Arc::new(Mutex::new(None)),
            arranging: Mutex::new(()),
            links: Mutex::new(HashMap::new()),
            peripherals: Peripherals::default(),
            next_id: AtomicU64::new(1),
        }
    }

    pub fn token(&self) -> String {
        self.token.lock().map(|t| t.clone()).unwrap_or_default()
    }

    /// Constant-time comparison so the token can't be guessed byte by byte.
    pub fn token_matches(&self, candidate: &str) -> bool {
        let token = self.token();
        token.len() == candidate.len()
            && token
                .bytes()
                .zip(candidate.bytes())
                .fold(0u8, |acc, (a, b)| acc | (a ^ b))
                == 0
    }

    pub fn reset_token(&self) -> String {
        let token = pairing::reset_token();
        if let Ok(mut t) = self.token.lock() {
            t.clone_from(&token);
        }
        token
    }

    pub fn transport(&self) -> Transport {
        self.transport.lock().map(|t| *t).unwrap_or(Transport::Wifi)
    }

    pub fn set_transport(&self, transport: Transport) {
        if let Ok(mut t) = self.transport.lock() {
            *t = transport;
        }
    }

    pub fn clients(&self) -> Vec<ClientInfo> {
        self.clients.lock().map(|c| c.clone()).unwrap_or_default()
    }

    pub fn add_client(&self, addr: String, device: String, via: String) -> u64 {
        let id = self.next_id.fetch_add(1, Ordering::Relaxed);
        if let Ok(mut c) = self.clients.lock() {
            c.push(ClientInfo {
                id,
                addr,
                device,
                connected_at: now(),
                via,
                streaming: false,
                input: false,
                camera: None,
                mic: false,
            });
        }
        id
    }

    pub fn set_streaming(&self, id: u64, streaming: bool) {
        if let Ok(mut c) = self.clients.lock()
            && let Some(client) = c.iter_mut().find(|c| c.id == id)
        {
            client.streaming = streaming;
        }
    }

    fn update_client(&self, id: u64, f: impl FnOnce(&mut ClientInfo)) {
        if let Ok(mut c) = self.clients.lock()
            && let Some(client) = c.iter_mut().find(|c| c.id == id)
        {
            f(client);
        }
    }

    /// The phone reported its camera state (`None` = off).
    pub fn set_camera(&self, id: u64, facing: Option<String>) {
        if facing.is_none() {
            self.peripherals.clear_frame(id);
        }
        self.update_client(id, |c| c.camera = facing);
    }

    /// The phone reported its microphone state.
    pub fn set_mic(&self, id: u64, on: bool) {
        if !on {
            self.peripherals.mic_stopped(id);
            if !self.clients().iter().any(|c| c.id != id && c.mic) {
                self.peripherals.stop_playback();
            }
        }
        self.update_client(id, |c| c.mic = on);
    }

    pub fn register_link(&self, id: u64, out: mpsc::Sender<Message>) {
        if let Ok(mut links) = self.links.lock() {
            links.insert(id, out);
        }
    }

    /// Sends a control message to one phone; false if it is gone or busy.
    pub fn send_to(&self, id: u64, reply: &Reply) -> bool {
        let Some(out) = self.links.lock().ok().and_then(|l| l.get(&id).cloned()) else {
            return false;
        };
        let json = serde_json::to_string(reply).unwrap_or_default();
        out.try_send(Message::Text(json.into())).is_ok()
    }

    pub fn mark_input(&self, id: u64) {
        if let Ok(mut c) = self.clients.lock()
            && let Some(client) = c.iter_mut().find(|c| c.id == id)
        {
            client.input = true;
        }
    }

    /// Gives the phone a screen for `mode`; see [`Displays`].
    pub fn claim_display(
        &self,
        id: u64,
        device: &str,
        mode: &str,
        target: &Target,
    ) -> DisplayClaim {
        match self.displays.lock() {
            Ok(mut d) => d.claim(id, device, mode, target),
            Err(_) => DisplayClaim::Viewer {
                owner: String::new(),
                mode: "duplicate".into(),
            },
        }
    }

    pub fn release_display(&self, id: u64) -> Release {
        self.displays
            .lock()
            .map(|mut d| d.release(id))
            .unwrap_or(Release {
                extenders_changed: false,
                idle: false,
            })
    }

    pub fn is_extender(&self, id: u64) -> bool {
        self.displays.lock().is_ok_and(|d| d.is_extender(id))
    }

    pub fn extender_targets(&self) -> Vec<Target> {
        self.displays
            .lock()
            .map(|d| d.extender_targets())
            .unwrap_or_default()
    }

    pub fn display_idle(&self) -> bool {
        self.displays.lock().is_ok_and(|d| d.idle())
    }

    pub fn remove_client(&self, id: u64) {
        self.set_mic(id, false);
        self.peripherals.forget(id);
        if let Ok(mut links) = self.links.lock() {
            links.remove(&id);
        }
        if let Ok(mut c) = self.clients.lock() {
            c.retain(|c| c.id != id);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn token_check_is_exact() {
        let s = AppState::new("abcdef0123456789".into());
        assert!(s.token_matches("abcdef0123456789"));
        assert!(!s.token_matches("abcdef012345678"));
        assert!(!s.token_matches("abcdef012345678x"));
    }

    #[test]
    fn clients_register_and_leave() {
        let s = AppState::new("t".repeat(16));
        let id = s.add_client("1.2.3.4:5".into(), "Pixel".into(), "wifi".into());
        s.set_streaming(id, true);
        assert!(s.clients()[0].streaming);
        s.remove_client(id);
        assert!(s.clients().is_empty());
    }

    #[test]
    fn camera_and_mic_state_follow_the_phone() {
        let s = AppState::new("t".repeat(16));
        let id = s.add_client("x".into(), "A".into(), "wifi".into());
        s.set_camera(id, Some("front".into()));
        s.set_mic(id, true);
        assert_eq!(s.clients()[0].camera.as_deref(), Some("front"));
        assert!(s.clients()[0].mic);
        s.peripherals.put_frame(id, &[1]);
        s.set_camera(id, None);
        assert!(s.peripherals.frame(id).is_none());
        assert!(s.clients()[0].camera.is_none());
    }

    #[test]
    fn commands_reach_the_phone() {
        let s = AppState::new("t".repeat(16));
        let id = s.add_client("x".into(), "A".into(), "wifi".into());
        assert!(!s.send_to(id, &Reply::ok("x")));
        let (tx, mut rx) = mpsc::channel(4);
        s.register_link(id, tx);
        assert!(s.send_to(id, &Reply::ok("x")));
        assert!(matches!(rx.try_recv(), Ok(Message::Text(_))));
        s.remove_client(id);
        assert!(!s.send_to(id, &Reply::ok("x")));
    }

    #[test]
    fn display_claims_go_through_the_registry() {
        let s = AppState::new("t".repeat(16));
        let slot: Target = Arc::new(Mutex::new(None));
        assert_eq!(
            s.claim_display(1, "A", "extend", &slot),
            DisplayClaim::Extend
        );
        assert!(s.is_extender(1));
        assert_eq!(s.extender_targets().len(), 1);
        assert!(s.release_display(1).idle);
        assert!(s.display_idle());
        assert_eq!(
            s.claim_display(9, "B", "pc_only", &slot),
            DisplayClaim::Owner
        );
    }
}
