use serde::Serialize;
#[cfg(target_os = "windows")]
use tracing::{debug, warn};

#[derive(Debug, Clone, Default, Serialize)]
pub struct NowPlaying {
    pub title: String,
    pub artist: String,
    pub album: String,
    pub is_playing: bool,
    pub has_media: bool,
}

/// Fetch the currently playing track from the OS media system.
/// Windows: GlobalSystemMediaTransportControls (SMTC) — uses blocking `.get()` in spawn_blocking.
/// Other:   returns empty NowPlaying.
pub async fn now_playing() -> NowPlaying {
    #[cfg(target_os = "windows")]
    {
        match tokio::task::spawn_blocking(windows_now_playing_sync).await {
            Ok(Ok(np)) => return np,
            Ok(Err(e)) => warn!("SMTC error: {e}"),
            Err(e) => warn!("SMTC task panic: {e}"),
        }
    }
    NowPlaying::default()
}

#[cfg(target_os = "windows")]
fn windows_now_playing_sync() -> anyhow::Result<NowPlaying> {
    use windows::Media::Control::{
        GlobalSystemMediaTransportControlsSessionManager,
        GlobalSystemMediaTransportControlsSessionPlaybackStatus,
    };

    let manager = GlobalSystemMediaTransportControlsSessionManager::RequestAsync()?.get()?;
    let session = match manager.GetCurrentSession() {
        Ok(s) => s,
        Err(_) => return Ok(NowPlaying::default()),
    };

    let props = session.TryGetMediaPropertiesAsync()?.get()?;
    let pb_info = session.GetPlaybackInfo()?;

    let title = props.Title().map(|s| s.to_string()).unwrap_or_default();
    let artist = props.Artist().map(|s| s.to_string()).unwrap_or_default();
    let album = props
        .AlbumTitle()
        .map(|s| s.to_string())
        .unwrap_or_default();

    let is_playing = pb_info.PlaybackStatus()?
        == GlobalSystemMediaTransportControlsSessionPlaybackStatus::Playing;

    debug!("Now playing: {title} — {artist}");

    Ok(NowPlaying {
        title,
        artist,
        album,
        is_playing,
        has_media: true,
    })
}
