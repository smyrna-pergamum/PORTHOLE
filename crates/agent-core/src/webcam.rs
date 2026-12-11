//! The phone camera as a Windows webcam. Each camera frame is decoded, fitted into 1280 x 720
//! and written into the shared frame ring of PORTHOLE Camera (`crates/vcam`), the virtual
//! camera Windows 11 lists for every app. Work is done on one thread, only while some app has
//! the camera open, and only for the newest frame.

use porthole_vcam::frame::{fit_size, place_rgb};
use std::sync::{Arc, Condvar, Mutex, OnceLock};

/// What the Kamera tab shows about the virtual camera.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default, serde::Serialize)]
pub struct WebcamStatus {
    /// Windows 11 or later: Media Foundation virtual cameras exist.
    pub supported: bool,
    /// PORTHOLE Camera is registered for all users.
    pub installed: bool,
    /// An app has the camera open right now.
    pub in_use: bool,
}

/// Decodes `jpeg` and writes it, fitted and centred, into the NV12 camera picture `out`.
pub fn to_camera_picture(jpeg: &[u8], out: &mut [u8]) -> bool {
    let Ok(picture) = image::load_from_memory_with_format(jpeg, image::ImageFormat::Jpeg) else {
        return false;
    };
    let rgb = picture.to_rgb8();
    let (w, h) = fit_size(rgb.width() as usize, rgb.height() as usize);
    if w == 0 {
        return false;
    }
    let fitted = if rgb.dimensions() == (w as u32, h as u32) {
        rgb
    } else {
        image::imageops::resize(
            &rgb,
            w as u32,
            h as u32,
            image::imageops::FilterType::Triangle,
        )
    };
    place_rgb(fitted.as_raw(), w, h, false, out)
}

#[derive(Default)]
struct Latest {
    frame: Mutex<Option<Arc<Vec<u8>>>>,
    ready: Condvar,
}

/// Hands camera frames to the webcam thread, started with the first frame.
#[derive(Default)]
pub struct Webcam {
    latest: Arc<Latest>,
    thread: OnceLock<()>,
}

impl Webcam {
    /// Offers the newest phone frame; an older one not yet shown is dropped.
    pub fn push(&self, jpeg: Arc<Vec<u8>>) {
        if !cfg!(target_os = "windows") {
            return;
        }
        self.thread.get_or_init(|| imp::spawn(self.latest.clone()));
        if let Ok(mut slot) = self.latest.frame.lock() {
            *slot = Some(jpeg);
            self.latest.ready.notify_one();
        }
    }
}

/// Whether PORTHOLE Camera can be, is, and is being used on this PC.
pub fn status() -> WebcamStatus {
    imp::status()
}

#[cfg(target_os = "windows")]
mod imp {
    use super::*;
    use porthole_vcam::shared::{FRAME_BYTES, Mapping, now_ms};
    use std::time::{Duration, Instant};

    /// The ring exists only while an app has the camera open; look for it this often.
    const RETRY_OPEN: Duration = Duration::from_secs(1);

    pub fn spawn(latest: Arc<Latest>) {
        let started = std::thread::Builder::new()
            .name("webcam".into())
            .spawn(move || run(&latest));
        if let Err(e) = started {
            tracing::warn!("webcam thread not started: {e}");
        }
    }

    fn next(latest: &Latest) -> Option<Arc<Vec<u8>>> {
        let slot = latest.frame.lock().ok()?;
        let (mut slot, _) = latest
            .ready
            .wait_timeout_while(slot, RETRY_OPEN, |s| s.is_none())
            .ok()?;
        slot.take()
    }

    fn run(latest: &Latest) {
        let mut mapping: Option<Mapping> = None;
        let mut tried: Option<Instant> = None;
        let mut picture = vec![0u8; FRAME_BYTES];
        loop {
            let Some(jpeg) = next(latest) else {
                continue;
            };
            if mapping.is_none() && tried.is_none_or(|t| t.elapsed() >= RETRY_OPEN) {
                mapping = Mapping::open();
                tried = Some(Instant::now());
            }
            // Nobody watching: don't spend time decoding.
            let Some(m) = mapping.as_ref() else {
                continue;
            };
            if to_camera_picture(&jpeg, &mut picture) {
                m.ring.write(&picture, now_ms());
            }
        }
    }

    pub fn status() -> WebcamStatus {
        let supported = porthole_vcam::register::is_windows_11();
        WebcamStatus {
            supported,
            installed: supported && porthole_vcam::register::is_registered(),
            in_use: Mapping::open().is_some(),
        }
    }
}

#[cfg(not(target_os = "windows"))]
mod imp {
    use super::*;

    pub fn spawn(_latest: Arc<Latest>) {}

    pub fn status() -> WebcamStatus {
        WebcamStatus::default()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use porthole_vcam::shared::{FRAME_BYTES, HEIGHT, WIDTH};

    fn jpeg(w: u32, h: u32, rgb: [u8; 3]) -> Vec<u8> {
        let img = image::RgbImage::from_pixel(w, h, image::Rgb(rgb));
        let mut out = std::io::Cursor::new(Vec::new());
        img.write_to(&mut out, image::ImageFormat::Jpeg).unwrap();
        out.into_inner()
    }

    #[test]
    fn a_phone_frame_becomes_a_centred_camera_picture() {
        let mut out = vec![0u8; FRAME_BYTES];
        assert!(to_camera_picture(
            &jpeg(1280, 960, [255, 255, 255]),
            &mut out
        ));
        let mid = (HEIGHT / 2) * WIDTH;
        assert_eq!(out[mid], 16, "black bar on the left of a 4:3 picture");
        assert!(out[mid + WIDTH / 2] > 225, "white picture in the middle");
    }

    #[test]
    fn junk_is_not_a_picture() {
        let mut out = vec![7u8; FRAME_BYTES];
        assert!(!to_camera_picture(b"not a jpeg", &mut out));
        assert_eq!(out[0], 7);
    }
}
