//! Bundled Virtual Display Driver (IddCx): lets Windows see the phone as a
//! real second monitor so Extend works. Files live in `drivers/vdd` and are
//! installed next to the agent as `vdd/`.

use std::path::{Path, PathBuf};

/// Exit code for "installed, Windows wants a restart" (like msiexec).
pub const REBOOT: i32 = 3010;

/// Marker so the agent offers the driver on its own only once.
const OFFERED: &str = "vdd-offered";

/// The `vdd` folder next to the installed agent executable.
pub fn default_dir() -> PathBuf {
    std::env::current_exe()
        .ok()
        .and_then(|e| e.parent().map(|p| p.join("vdd")))
        .unwrap_or_else(|| PathBuf::from("vdd"))
}

#[cfg(target_os = "windows")]
mod imp {
    use super::*;
    use platform::vdd;

    pub fn installed() -> bool {
        vdd::installed()
    }

    /// Installs, elevating through UAC when needed. Returns an exit code:
    /// 0 ok, [`REBOOT`] ok after a restart, anything else failed.
    pub fn install(dir: &Path) -> Result<i32, String> {
        if vdd::installed() {
            return Ok(0);
        }
        if !vdd::is_admin() {
            let exe = std::env::current_exe().map_err(|e| e.to_string())?;
            return vdd::install_elevated(&exe, dir)
                .map(|code| code as i32)
                .map_err(|e| e.to_string());
        }
        // Windows switches the new monitor on right away; keep the user's
        // desktop as it was until the phone actually asks for Extend.
        let before = platform::save_layout();
        let screens = platform::monitors().len();
        let reboot = vdd::install(dir).map_err(|e| format!("{e:#}"))?;
        if let Some(layout) = before {
            // Wait (≤5 s) for the virtual monitor to come up, then undo it.
            for _ in 0..20 {
                if platform::monitors().len() > screens {
                    break;
                }
                std::thread::sleep(std::time::Duration::from_millis(250));
            }
            let _ = platform::restore_layout(&layout);
        }
        Ok(if reboot { REBOOT } else { 0 })
    }
}

#[cfg(not(target_os = "windows"))]
mod imp {
    use super::*;

    pub fn installed() -> bool {
        false
    }

    pub fn install(_dir: &Path) -> Result<i32, String> {
        Err("sanal ekran sürücüsü yalnızca Windows'ta kurulur".into())
    }
}

pub use imp::{install, installed};

/// `--install-vdd [dir]` entry point; returns the process exit code.
pub fn cli(dir: Option<&str>) -> i32 {
    let dir = dir.map(PathBuf::from).unwrap_or_else(default_dir);
    match install(&dir) {
        Ok(code) => code,
        Err(e) => {
            eprintln!("PORTHOLE: {e}");
            1
        }
    }
}

/// First start without the driver: install it once (one UAC prompt).
/// Declining is remembered; the Ekran tab can still install it later.
pub fn offer_once(dir: PathBuf) {
    let marker = agent_core::pairing::data_dir().join(OFFERED);
    if installed() || marker.exists() {
        return;
    }
    if let Some(parent) = marker.parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    let _ = std::fs::write(&marker, b"1");
    std::thread::spawn(move || match install(&dir) {
        Ok(0) => tracing::info!("virtual display driver installed"),
        Ok(code) => tracing::info!("virtual display driver installed (code {code})"),
        Err(e) => tracing::warn!("virtual display driver not installed: {e}"),
    });
}
