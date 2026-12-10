use crate::{Monitor, Topology};
use anyhow::{Context, Result, bail};
use std::os::windows::process::CommandExt;
use std::process::Command;
use windows::Win32::Devices::Display::{
    DestroyPhysicalMonitors, GetMonitorBrightness, GetNumberOfPhysicalMonitorsFromHMONITOR,
    GetPhysicalMonitorsFromHMONITOR, PHYSICAL_MONITOR, SDC_APPLY, SDC_TOPOLOGY_CLONE,
    SDC_TOPOLOGY_EXTEND, SDC_TOPOLOGY_EXTERNAL, SDC_TOPOLOGY_INTERNAL, SetDisplayConfig,
    SetMonitorBrightness,
};
use windows::Win32::Foundation::{BOOL, LPARAM, RECT};
use windows::Win32::Graphics::Gdi::{
    EnumDisplayMonitors, GetMonitorInfoW, HDC, HMONITOR, MONITORINFO,
};
use windows::Win32::Media::Audio::Endpoints::IAudioEndpointVolume;
use windows::Win32::Media::Audio::{IMMDeviceEnumerator, MMDeviceEnumerator, eConsole, eRender};
use windows::Win32::System::Com::{
    CLSCTX_ALL, COINIT_MULTITHREADED, CoCreateInstance, CoInitializeEx,
};
use windows::Win32::System::Shutdown::LockWorkStation;

const CREATE_NO_WINDOW: u32 = 0x0800_0000;

// ── Audio (Core Audio default render endpoint) ──────────────────────────────

fn endpoint_volume() -> Result<IAudioEndpointVolume> {
    unsafe {
        // Safe to call repeatedly; S_FALSE / RPC_E_CHANGED_MODE are fine here.
        let _ = CoInitializeEx(None, COINIT_MULTITHREADED);
        let enumerator: IMMDeviceEnumerator =
            CoCreateInstance(&MMDeviceEnumerator, None, CLSCTX_ALL)?;
        let device = enumerator.GetDefaultAudioEndpoint(eRender, eConsole)?;
        Ok(device.Activate::<IAudioEndpointVolume>(CLSCTX_ALL, None)?)
    }
}

/// Master volume, 0.0..=1.0.
pub fn master_volume() -> Result<f32> {
    unsafe { Ok(endpoint_volume()?.GetMasterVolumeLevelScalar()?) }
}

pub fn set_master_volume(level: f32) -> Result<()> {
    unsafe {
        endpoint_volume()?.SetMasterVolumeLevelScalar(level.clamp(0.0, 1.0), std::ptr::null())?;
    }
    Ok(())
}

pub fn muted() -> Result<bool> {
    unsafe { Ok(endpoint_volume()?.GetMute()?.as_bool()) }
}

pub fn set_muted(muted: bool) -> Result<()> {
    unsafe { endpoint_volume()?.SetMute(BOOL::from(muted), std::ptr::null())? };
    Ok(())
}

// ── Brightness: WMI for laptop panels, DDC/CI for external monitors ─────────

fn powershell(script: &str) -> Result<String> {
    let out = Command::new("powershell")
        .args(["-NoProfile", "-NonInteractive", "-Command", script])
        .creation_flags(CREATE_NO_WINDOW)
        .output()
        .context("powershell çalıştırılamadı")?;
    if !out.status.success() {
        bail!("{}", String::from_utf8_lossy(&out.stderr).trim());
    }
    Ok(String::from_utf8_lossy(&out.stdout).trim().to_string())
}

fn wmi_brightness() -> Result<u8> {
    let out = powershell(
        "(Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightness -ErrorAction Stop | Select-Object -First 1).CurrentBrightness",
    )?;
    out.parse::<u8>().context("WMI parlaklık yok")
}

fn wmi_set_brightness(level: u8) -> Result<()> {
    powershell(&format!(
        "Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightnessMethods -ErrorAction Stop | Invoke-CimMethod -MethodName WmiSetBrightness -Arguments @{{Timeout=1;Brightness={level}}} | Out-Null"
    ))
    .map(|_| ())
}

/// Runs `f` on every physical monitor that supports DDC/CI; returns how many accepted it.
fn for_each_physical(mut f: impl FnMut(&PHYSICAL_MONITOR) -> bool) -> usize {
    let mut handles: Vec<HMONITOR> = Vec::new();
    enum_monitors(|h, _| handles.push(h));
    let mut ok = 0;
    for h in handles {
        unsafe {
            let mut count = 0u32;
            if GetNumberOfPhysicalMonitorsFromHMONITOR(h, &mut count).is_err() || count == 0 {
                continue;
            }
            let mut list = vec![PHYSICAL_MONITOR::default(); count as usize];
            if GetPhysicalMonitorsFromHMONITOR(h, &mut list).is_err() {
                continue;
            }
            ok += list.iter().filter(|m| f(m)).count();
            let _ = DestroyPhysicalMonitors(&list);
        }
    }
    ok
}

fn ddc_brightness() -> Option<u8> {
    let mut value = None;
    for_each_physical(|m| unsafe {
        let (mut min, mut cur, mut max) = (0u32, 0u32, 0u32);
        if GetMonitorBrightness(m.hPhysicalMonitor, &mut min, &mut cur, &mut max) != 0 && max > min
        {
            value.get_or_insert(((cur - min) * 100 / (max - min)) as u8);
            true
        } else {
            false
        }
    });
    value
}

fn ddc_set_brightness(level: u8) -> bool {
    for_each_physical(|m| unsafe {
        let (mut min, mut cur, mut max) = (0u32, 0u32, 0u32);
        if GetMonitorBrightness(m.hPhysicalMonitor, &mut min, &mut cur, &mut max) == 0 || max <= min
        {
            return false;
        }
        let target = min + (max - min) * u32::from(level) / 100;
        SetMonitorBrightness(m.hPhysicalMonitor, target) != 0
    }) > 0
}

/// Screen brightness 0..=100.
pub fn brightness() -> Result<u8> {
    wmi_brightness()
        .ok()
        .or_else(ddc_brightness)
        .context("bu ekranın parlaklığı Windows üzerinden okunamıyor")
}

pub fn set_brightness(level: u8) -> Result<()> {
    let level = level.min(100);
    let wmi = wmi_set_brightness(level).is_ok();
    let ddc = ddc_set_brightness(level);
    if !wmi && !ddc {
        bail!("bu ekranın parlaklığı Windows üzerinden ayarlanamıyor (DDC/CI kapalı olabilir)");
    }
    Ok(())
}

// ── Session / display ───────────────────────────────────────────────────────

pub fn lock_workstation() -> Result<()> {
    unsafe { LockWorkStation()? };
    Ok(())
}

/// Same as choosing a mode in the Win+P panel.
pub fn set_topology(topology: Topology) -> Result<()> {
    let flag = match topology {
        Topology::PcScreenOnly => SDC_TOPOLOGY_INTERNAL,
        Topology::Duplicate => SDC_TOPOLOGY_CLONE,
        Topology::Extend => SDC_TOPOLOGY_EXTEND,
        Topology::SecondScreenOnly => SDC_TOPOLOGY_EXTERNAL,
    };
    let code = unsafe { SetDisplayConfig(None, None, SDC_APPLY | flag) };
    if code != 0 {
        bail!("ekran modu uygulanamadı (kod {code}) — ikinci ekran bağlı mı?");
    }
    Ok(())
}

fn enum_monitors(mut f: impl FnMut(HMONITOR, &MONITORINFO)) {
    unsafe extern "system" fn callback(h: HMONITOR, _: HDC, _: *mut RECT, data: LPARAM) -> BOOL {
        let f = unsafe { &mut *(data.0 as *mut &mut dyn FnMut(HMONITOR, &MONITORINFO)) };
        let mut info = MONITORINFO {
            cbSize: std::mem::size_of::<MONITORINFO>() as u32,
            ..Default::default()
        };
        if unsafe { GetMonitorInfoW(h, &mut info) }.as_bool() {
            f(h, &info);
        }
        BOOL::from(true)
    }
    let mut dyn_f: &mut dyn FnMut(HMONITOR, &MONITORINFO) = &mut f;
    let data = LPARAM(&mut dyn_f as *mut _ as isize);
    unsafe {
        let _ = EnumDisplayMonitors(None, None, Some(callback), data);
    }
}

/// Active monitors in virtual-desktop coordinates, primary first.
pub fn monitors() -> Vec<Monitor> {
    let mut list = Vec::new();
    enum_monitors(|_, info| {
        let r = info.rcMonitor;
        list.push(Monitor {
            x: r.left,
            y: r.top,
            width: r.right - r.left,
            height: r.bottom - r.top,
            // MONITORINFOF_PRIMARY = 1
            primary: info.dwFlags & 1 != 0,
        });
    });
    list.sort_by_key(|m| !m.primary);
    list
}
