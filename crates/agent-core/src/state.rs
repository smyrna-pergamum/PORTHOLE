use media::NowPlaying;
use monitoring::Snapshot;
use tokio::sync::broadcast;

pub struct AppState {
    pub snapshot_tx: broadcast::Sender<Snapshot>,
    pub media_tx: broadcast::Sender<NowPlaying>,
}

impl AppState {
    pub fn new() -> Self {
        let (snapshot_tx, _) = broadcast::channel(32);
        let (media_tx, _) = broadcast::channel(16);
        Self {
            snapshot_tx,
            media_tx,
        }
    }
}

impl Default for AppState {
    fn default() -> Self {
        Self::new()
    }
}
