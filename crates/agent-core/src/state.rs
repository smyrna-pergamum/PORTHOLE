use crate::pairing::{self, Transport};
use media::NowPlaying;
use monitoring::Snapshot;
use serde::Serialize;
use std::sync::Mutex;
use std::sync::atomic::{AtomicU64, Ordering};
use std::time::{SystemTime, UNIX_EPOCH};
use tokio::sync::broadcast;

/// One phone connected over WebSocket.
#[derive(Debug, Clone, Serialize)]
pub struct ClientInfo {
    pub id: u64,
    pub addr: String,
    pub device: String,
    pub connected_at: u64,
    pub streaming: bool,
}

pub struct AppState {
    pub snapshot_tx: broadcast::Sender<Snapshot>,
    pub media_tx: broadcast::Sender<NowPlaying>,
    token: Mutex<String>,
    transport: Mutex<Transport>,
    clients: Mutex<Vec<ClientInfo>>,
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

    pub fn add_client(&self, addr: String, device: String) -> u64 {
        let id = self.next_id.fetch_add(1, Ordering::Relaxed);
        if let Ok(mut c) = self.clients.lock() {
            c.push(ClientInfo {
                id,
                addr,
                device,
                connected_at: now(),
                streaming: false,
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

    pub fn remove_client(&self, id: u64) {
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
        let id = s.add_client("1.2.3.4:5".into(), "Pixel".into());
        s.set_streaming(id, true);
        assert!(s.clients()[0].streaming);
        s.remove_client(id);
        assert!(s.clients().is_empty());
    }
}
