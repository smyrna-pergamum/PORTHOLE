use crate::commands::Reply;
use crate::pairing::{self, Transport};
use crate::peripherals::Peripherals;
use axum::extract::ws::Message;
use media::NowPlaying;
use monitoring::Snapshot;
use serde::Serialize;
use std::collections::HashMap;
use std::sync::Mutex;
use std::sync::atomic::{AtomicU64, Ordering};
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

/// Which phone decides the Win+P mode while it streams.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum DisplayClaim {
    /// This phone sets the projection mode.
    Owner,
    /// Another phone already set it; this one mirrors that phone's view.
    Viewer { owner: String, mode: String },
}

#[derive(Debug, Clone)]
struct DisplayOwner {
    id: u64,
    device: String,
    mode: String,
}

pub struct AppState {
    pub snapshot_tx: broadcast::Sender<Snapshot>,
    pub media_tx: broadcast::Sender<NowPlaying>,
    token: Mutex<String>,
    transport: Mutex<Transport>,
    clients: Mutex<Vec<ClientInfo>>,
    display_owner: Mutex<Option<DisplayOwner>>,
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
            display_owner: Mutex::new(None),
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

    /// The first phone to start Display owns the projection mode until it
    /// stops; later phones get the same picture without changing Win+P.
    pub fn claim_display(&self, id: u64, device: &str, mode: &str) -> DisplayClaim {
        let Ok(mut owner) = self.display_owner.lock() else {
            return DisplayClaim::Owner;
        };
        match owner.as_ref() {
            Some(o) if o.id != id => DisplayClaim::Viewer {
                owner: o.device.clone(),
                mode: o.mode.clone(),
            },
            _ => {
                *owner = Some(DisplayOwner {
                    id,
                    device: device.to_string(),
                    mode: mode.to_string(),
                });
                DisplayClaim::Owner
            }
        }
    }

    pub fn release_display(&self, id: u64) {
        if let Ok(mut owner) = self.display_owner.lock()
            && owner.as_ref().is_some_and(|o| o.id == id)
        {
            *owner = None;
        }
    }

    pub fn remove_client(&self, id: u64) {
        self.release_display(id);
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
    fn first_phone_owns_the_display_mode() {
        let s = AppState::new("t".repeat(16));
        assert_eq!(s.claim_display(1, "A", "extend"), DisplayClaim::Owner);
        assert_eq!(
            s.claim_display(2, "B", "duplicate"),
            DisplayClaim::Viewer {
                owner: "A".into(),
                mode: "extend".into()
            }
        );
        // The owner may change its own mode.
        assert_eq!(s.claim_display(1, "A", "duplicate"), DisplayClaim::Owner);
        s.release_display(1);
        assert_eq!(s.claim_display(2, "B", "duplicate"), DisplayClaim::Owner);
    }

    #[test]
    fn leaving_releases_the_display() {
        let s = AppState::new("t".repeat(16));
        let a = s.add_client("x".into(), "A".into(), "usb".into());
        s.claim_display(a, "A", "extend");
        s.remove_client(a);
        assert_eq!(s.claim_display(9, "B", "pc_only"), DisplayClaim::Owner);
    }
}
