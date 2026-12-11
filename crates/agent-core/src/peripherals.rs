//! The phone's camera and microphone as seen from the PC.
//!
//! Binary WebSocket messages carry a one-byte kind prefix:
//! `0x01` screen JPEG (PC → phone), `0x02` camera JPEG (phone → PC),
//! `0x04` microphone PCM, 16-bit mono at [`MIC_RATE`] (phone → PC).

use std::collections::HashMap;
use std::sync::{Arc, Mutex};

pub const DISPLAY_FRAME: u8 = 0x01;
pub const CAMERA_FRAME: u8 = 0x02;
pub const MIC_PCM: u8 = 0x04;

/// Sample rate of the phone's microphone stream.
pub const MIC_RATE: u32 = 44_100;

/// Largest camera frame the agent keeps (a 1080p JPEG is well below this).
const MAX_FRAME: usize = 4 * 1024 * 1024;

/// Prefixes a screen frame for the phone.
pub fn display_frame(jpeg: Vec<u8>) -> Vec<u8> {
    let mut out = Vec::with_capacity(jpeg.len() + 1);
    out.push(DISPLAY_FRAME);
    out.extend_from_slice(&jpeg);
    out
}

/// The latest camera picture of one phone; `seq` grows with each frame.
#[derive(Clone)]
pub struct CameraFrame {
    pub seq: u64,
    pub jpeg: Arc<Vec<u8>>,
}

/// Peak level (0..1) of a 16-bit little-endian PCM chunk.
pub fn peak_level(pcm: &[u8]) -> f32 {
    pcm.as_chunks::<2>()
        .0
        .iter()
        .map(|s| i16::from_le_bytes(*s).unsigned_abs())
        .max()
        .map_or(0.0, |p| f32::from(p) / 32768.0)
}

#[cfg(target_os = "windows")]
type Player = platform::audio_out::PcmPlayer;

/// Where the phone microphone is played on the PC.
///
/// The default is [`MicOutput::Off`]: playing a microphone on the speakers
/// next to it makes a loud feedback howl, so sound only reaches the PC once
/// the user picks an output, normally a virtual cable ("CABLE Input").
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum MicOutput {
    #[default]
    Off,
    /// Windows' default playback device.
    Default,
    /// A waveOut device id.
    Device(u32),
}

impl MicOutput {
    /// `off`, `default` or a device number.
    pub fn parse(s: &str) -> Option<Self> {
        match s {
            "off" => Some(Self::Off),
            "default" => Some(Self::Default),
            n => n.parse().ok().map(Self::Device),
        }
    }

    pub fn wire(self) -> String {
        match self {
            Self::Off => "off".into(),
            Self::Default => "default".into(),
            Self::Device(n) => n.to_string(),
        }
    }
}

/// The virtual cable input among the PC outputs, if one is installed.
pub fn cable_output(outputs: &[String]) -> Option<u32> {
    outputs
        .iter()
        .position(|o| o.to_lowercase().contains("cable input"))
        .and_then(|i| u32::try_from(i).ok())
}

/// Camera frames and microphone playback for every connected phone.
#[derive(Default)]
pub struct Peripherals {
    frames: Mutex<HashMap<u64, CameraFrame>>,
    levels: Mutex<HashMap<u64, f32>>,
    /// Where the phone microphone plays; None = not chosen yet.
    output: Mutex<Option<MicOutput>>,
    #[cfg(target_os = "windows")]
    player: Mutex<Option<Player>>,
    /// The phone camera as the PC's webcam (PORTHOLE Camera).
    webcam: crate::webcam::Webcam,
}

impl Peripherals {
    pub fn put_frame(&self, id: u64, jpeg: &[u8]) {
        if jpeg.is_empty() || jpeg.len() > MAX_FRAME {
            return;
        }
        let jpeg = Arc::new(jpeg.to_vec());
        self.webcam.push(jpeg.clone());
        if let Ok(mut frames) = self.frames.lock() {
            let seq = frames.get(&id).map_or(1, |f| f.seq + 1);
            frames.insert(id, CameraFrame { seq, jpeg });
        }
    }

    pub fn frame(&self, id: u64) -> Option<CameraFrame> {
        self.frames.lock().ok()?.get(&id).cloned()
    }

    pub fn clear_frame(&self, id: u64) {
        if let Ok(mut frames) = self.frames.lock() {
            frames.remove(&id);
        }
    }

    pub fn level(&self, id: u64) -> f32 {
        self.levels
            .lock()
            .ok()
            .and_then(|l| l.get(&id).copied())
            .unwrap_or(0.0)
    }

    /// The chosen output; until the user picks one, a virtual cable if
    /// installed, otherwise off.
    pub fn output(&self) -> MicOutput {
        if let Some(chosen) = self.output.lock().ok().and_then(|o| *o) {
            return chosen;
        }
        #[cfg(target_os = "windows")]
        if let Some(cable) = cable_output(&platform::audio_out::output_devices()) {
            return MicOutput::Device(cable);
        }
        MicOutput::Off
    }

    /// Picks the PC output the phone microphone plays on.
    pub fn set_output(&self, output: MicOutput) {
        if let Ok(mut o) = self.output.lock() {
            *o = Some(output);
        }
        self.stop_playback();
    }

    /// Plays one microphone chunk; opens the output on first use.
    pub fn play_mic(&self, id: u64, pcm: &[u8]) {
        if let Ok(mut levels) = self.levels.lock() {
            levels.insert(id, peak_level(pcm));
        }
        #[cfg(target_os = "windows")]
        {
            let Ok(mut player) = self.player.lock() else {
                return;
            };
            if player.is_none() {
                let device = match self.output() {
                    MicOutput::Off => return,
                    MicOutput::Default => None,
                    MicOutput::Device(n) => Some(n),
                };
                match Player::open(device, MIC_RATE) {
                    Ok(p) => *player = Some(p),
                    Err(e) => {
                        tracing::warn!("mic playback: {e}");
                        return;
                    }
                }
            }
            if let Some(p) = player.as_ref() {
                p.play(pcm);
            }
        }
    }

    pub fn mic_stopped(&self, id: u64) {
        if let Ok(mut levels) = self.levels.lock() {
            levels.remove(&id);
        }
    }

    /// Closes the output device; the next chunk reopens it.
    pub fn stop_playback(&self) {
        #[cfg(target_os = "windows")]
        if let Ok(mut player) = self.player.lock() {
            *player = None;
        }
    }

    pub fn forget(&self, id: u64) {
        self.clear_frame(id);
        self.mic_stopped(id);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn frames_are_prefixed() {
        assert_eq!(display_frame(vec![0xFF, 0xD8]), vec![0x01, 0xFF, 0xD8]);
    }

    #[test]
    fn camera_frames_count_up() {
        let p = Peripherals::default();
        assert!(p.frame(1).is_none());
        p.put_frame(1, &[1, 2, 3]);
        p.put_frame(1, &[4]);
        let f = p.frame(1).unwrap();
        assert_eq!(f.seq, 2);
        assert_eq!(*f.jpeg, vec![4]);
        p.put_frame(1, &[]);
        assert_eq!(p.frame(1).unwrap().seq, 2);
        p.forget(1);
        assert!(p.frame(1).is_none());
    }

    #[test]
    fn mic_output_is_off_until_chosen() {
        let p = Peripherals::default();
        // No virtual cable on CI machines; on a PC with one it is picked.
        if !matches!(p.output(), MicOutput::Device(_)) {
            assert_eq!(p.output(), MicOutput::Off);
        }
        p.set_output(MicOutput::Default);
        assert_eq!(p.output(), MicOutput::Default);
        assert_eq!(MicOutput::parse("3"), Some(MicOutput::Device(3)));
        assert_eq!(MicOutput::parse("off"), Some(MicOutput::Off));
        assert_eq!(MicOutput::parse("x"), None);
        assert_eq!(MicOutput::Device(2).wire(), "2");
    }

    #[test]
    fn finds_the_virtual_cable() {
        let outs = vec![
            "Speakers (Realtek)".to_string(),
            "CABLE Input (VB-Audio Virtual C".to_string(),
        ];
        assert_eq!(cable_output(&outs), Some(1));
        assert_eq!(cable_output(&outs[..1]), None);
    }

    #[test]
    fn peak_level_of_pcm() {
        assert_eq!(peak_level(&[]), 0.0);
        let loud = i16::MIN.to_le_bytes();
        assert!((peak_level(&[0, 0, loud[0], loud[1]]) - 1.0).abs() < 1e-6);
    }
}
