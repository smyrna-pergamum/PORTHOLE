//! OS-level controls the phone can trigger: audio, brightness, display
//! topology, monitors, processes and a few shell actions.
//!
//! Every function works on Windows; other platforms return an error
//! so the agent can tell the phone why an action did nothing.

mod processes;
#[cfg(target_os = "windows")]
mod windows;

use serde::Serialize;

pub use processes::{calculator_toggle, kill_process};

/// A monitor rectangle in virtual-desktop pixels.
#[derive(Debug, Clone, Copy, Serialize, PartialEq, Eq)]
pub struct Monitor {
    pub x: i32,
    pub y: i32,
    pub width: i32,
    pub height: i32,
    pub primary: bool,
}

/// Win+P projection modes.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Topology {
    PcScreenOnly,
    Duplicate,
    Extend,
    SecondScreenOnly,
}

impl Topology {
    pub fn parse(s: &str) -> Option<Self> {
        match s {
            "pc_only" => Some(Self::PcScreenOnly),
            "duplicate" => Some(Self::Duplicate),
            "extend" => Some(Self::Extend),
            "second_only" => Some(Self::SecondScreenOnly),
            _ => None,
        }
    }
}

#[cfg(target_os = "windows")]
pub use windows::{
    brightness, lock_workstation, master_volume, monitors, muted, set_brightness,
    set_master_volume, set_muted, set_topology,
};

#[cfg(not(target_os = "windows"))]
mod fallback {
    use super::{Monitor, Topology};
    use anyhow::{Result, bail};

    const MSG: &str = "bu işletim sisteminde desteklenmiyor";

    pub fn master_volume() -> Result<f32> {
        bail!(MSG)
    }
    pub fn set_master_volume(_level: f32) -> Result<()> {
        bail!(MSG)
    }
    pub fn muted() -> Result<bool> {
        bail!(MSG)
    }
    pub fn set_muted(_muted: bool) -> Result<()> {
        bail!(MSG)
    }
    pub fn brightness() -> Result<u8> {
        bail!(MSG)
    }
    pub fn set_brightness(_level: u8) -> Result<()> {
        bail!(MSG)
    }
    pub fn lock_workstation() -> Result<()> {
        bail!(MSG)
    }
    pub fn set_topology(_t: Topology) -> Result<()> {
        bail!(MSG)
    }
    pub fn monitors() -> Vec<Monitor> {
        Vec::new()
    }
}

#[cfg(not(target_os = "windows"))]
pub use fallback::{
    brightness, lock_workstation, master_volume, monitors, muted, set_brightness,
    set_master_volume, set_muted, set_topology,
};
