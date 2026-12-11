use crate::{Monitor, Topology, VirtualDisplay};
use anyhow::{Context, Result, bail};
use std::os::windows::process::CommandExt;
use std::process::Command;
use windows::Win32::Devices::Display::{
    DISPLAYCONFIG_MODE_INFO, DISPLAYCONFIG_PATH_INFO, DestroyPhysicalMonitors,
    GetDisplayConfigBufferSizes, GetMonitorBrightness, GetNumberOfPhysicalMonitorsFromHMONITOR,
    GetPhysicalMonitorsFromHMONITOR, PHYSICAL_MONITOR, QDC_ONLY_ACTIVE_PATHS, QueryDisplayConfig,
    SDC_ALLOW_CHANGES, SDC_APPLY, SDC_SAVE_TO_DATABASE, SDC_TOPOLOGY_CLONE, SDC_TOPOLOGY_EXTEND,
    SDC_TOPOLOGY_EXTERNAL, SDC_TOPOLOGY_INTERNAL, SDC_USE_SUPPLIED_DISPLAY_CONFIG,
    SetDisplayConfig, SetMonitorBrightness,
};
use windows::Win32::Foundation::{BOOL, LPARAM, RECT};
use windows::Win32::Graphics::Gdi::{
    DISPLAY_DEVICE_ATTACHED_TO_DESKTOP, DISPLAY_DEVICEW, EnumDisplayDevicesW, EnumDisplayMonitors,
    GetMonitorInfoW, HDC, HMONITOR, MONITORINFO,
};
use windows::Win32::Media::Audio::Endpoints::IAudioEndpointVolume;
use windows::Win32::Media::Audio::{IMMDeviceEnumerator, MMDeviceEnumerator, eConsole, eRender};
use windows::Win32::System::Com::{
    CLSCTX_ALL, COINIT_MULTITHREADED, CoCreateInstance, CoInitializeEx,
};
use windows::Win32::System::Shutdown::LockWorkStation;
use windows::core::PCWSTR;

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
    match code {
        0 => Ok(()),
        // ERROR_GEN_FAILURE: Windows has no second display to apply the mode to.
        31 => bail!(
            "Windows bu ekran modunu uygulayamadı (kod 31): PC'de ikinci bir ekran yok. \
             Telefonun gerçek ikinci ekran olması için sanal ekran sürücüsü (IddCx) kurun"
        ),
        // ERROR_ACCESS_DENIED: secure desktop (UAC / lock screen) is active.
        5 => bail!("ekran modu değiştirilemedi (kod 5): PC kilitli ya da UAC penceresi açık"),
        _ => bail!("ekran modu uygulanamadı (kod {code})"),
    }
}

/// The active monitors and their modes, to put back after the phone's
/// Extend session (so the virtual monitor does not linger on the desktop).
#[derive(Clone)]
pub struct DisplayLayout {
    paths: Vec<DISPLAYCONFIG_PATH_INFO>,
    modes: Vec<DISPLAYCONFIG_MODE_INFO>,
}

// Plain data (LUIDs, ids, rectangles) copied out of Windows.
unsafe impl Send for DisplayLayout {}
unsafe impl Sync for DisplayLayout {}

pub fn save_layout() -> Option<DisplayLayout> {
    unsafe {
        let (mut np, mut nm) = (0u32, 0u32);
        if GetDisplayConfigBufferSizes(QDC_ONLY_ACTIVE_PATHS, &mut np, &mut nm).0 != 0 {
            return None;
        }
        let mut paths = vec![DISPLAYCONFIG_PATH_INFO::default(); np as usize];
        let mut modes = vec![DISPLAYCONFIG_MODE_INFO::default(); nm as usize];
        let code = QueryDisplayConfig(
            QDC_ONLY_ACTIVE_PATHS,
            &mut np,
            paths.as_mut_ptr(),
            &mut nm,
            modes.as_mut_ptr(),
            None,
        );
        if code.0 != 0 {
            return None;
        }
        paths.truncate(np as usize);
        modes.truncate(nm as usize);
        Some(DisplayLayout { paths, modes })
    }
}

pub fn restore_layout(layout: &DisplayLayout) -> Result<()> {
    let flags =
        SDC_APPLY | SDC_USE_SUPPLIED_DISPLAY_CONFIG | SDC_ALLOW_CHANGES | SDC_SAVE_TO_DATABASE;
    let code = unsafe { SetDisplayConfig(Some(&layout.paths), Some(&layout.modes), flags) };
    if code != 0 {
        bail!("önceki ekran düzeni geri yüklenemedi (kod {code})");
    }
    Ok(())
}

fn wide(s: &[u16]) -> String {
    let len = s.iter().position(|&c| c == 0).unwrap_or(s.len());
    String::from_utf16_lossy(&s[..len])
}

/// Words that mark an IddCx / indirect display adapter rather than a GPU.
const VIRTUAL_MARKERS: [&str; 7] = [
    "virtual",
    "idd",
    "parsec",
    "spacedesk",
    "usbmmidd",
    "dummy",
    "indirect",
];

/// Virtual display adapters installed on this PC. Their monitor becomes a
/// real Windows display once the Extend topology is applied.
pub fn virtual_displays() -> Vec<VirtualDisplay> {
    let mut list = Vec::new();
    for index in 0..32 {
        let mut dev = DISPLAY_DEVICEW {
            cb: std::mem::size_of::<DISPLAY_DEVICEW>() as u32,
            ..Default::default()
        };
        if !unsafe { EnumDisplayDevicesW(PCWSTR::null(), index, &mut dev, 0) }.as_bool() {
            break;
        }
        let name = wide(&dev.DeviceString);
        let lower = name.to_lowercase();
        if VIRTUAL_MARKERS.iter().any(|m| lower.contains(m)) {
            let active = dev.StateFlags & DISPLAY_DEVICE_ATTACHED_TO_DESKTOP != 0;
            if !list
                .iter()
                .any(|v: &VirtualDisplay| v.name == name && v.active == active)
            {
                list.push(VirtualDisplay { name, active });
            }
        }
    }
    list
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
