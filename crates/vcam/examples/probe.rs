//! Loads a built porthole_vcam.dll in this process, the way the Windows camera service does,
//! and reads a few pictures from it. No registration or administrator rights needed:
//!
//! cargo build --release -p porthole-vcam --features dll
//! cargo run -p porthole-vcam --example probe -- target/release/porthole_vcam.dll

#[cfg(windows)]
fn main() -> windows::core::Result<()> {
    use std::ffi::c_void;
    use windows::Win32::Media::MediaFoundation::*;
    use windows::Win32::System::Com::{COINIT_MULTITHREADED, CoInitializeEx, IClassFactory};
    use windows::Win32::System::LibraryLoader::{GetProcAddress, LoadLibraryW};
    use windows::core::{GUID, HRESULT, HSTRING, Interface, s};

    type GetClassObject =
        unsafe extern "system" fn(*const GUID, *const GUID, *mut *mut c_void) -> HRESULT;

    let dll = std::env::args()
        .nth(1)
        .unwrap_or_else(|| "target/release/porthole_vcam.dll".into());
    unsafe {
        CoInitializeEx(None, COINIT_MULTITHREADED).ok()?;
        MFStartup(MF_VERSION, MFSTARTUP_FULL)?;
        let lib = LoadLibraryW(&HSTRING::from(dll.as_str()))?;
        let get: GetClassObject = std::mem::transmute(
            GetProcAddress(lib, s!("DllGetClassObject")).expect("DllGetClassObject export"),
        );
        let mut raw = std::ptr::null_mut();
        get(
            &GUID::from_u128(porthole_vcam::CLSID),
            &IClassFactory::IID,
            &mut raw,
        )
        .ok()?;
        let factory = IClassFactory::from_raw(raw);
        let activate: IMFActivate = factory.CreateInstance(None)?;
        let source: IMFMediaSource = activate.ActivateObject()?;
        let reader = MFCreateSourceReaderFromMediaSource(&source, None)?;
        let media_type =
            reader.GetCurrentMediaType(MF_SOURCE_READER_FIRST_VIDEO_STREAM.0 as u32)?;
        let size = media_type.GetUINT64(&MF_MT_FRAME_SIZE)?;
        println!("format {}x{}", size >> 32, size & 0xFFFF_FFFF);
        // What the agent does: open the camera's ring and write a picture into it.
        let white = {
            let mut f = porthole_vcam::frame::black();
            let (w, h) = (porthole_vcam::shared::WIDTH, porthole_vcam::shared::HEIGHT);
            let rgb = vec![255u8; w * h * 3];
            porthole_vcam::frame::place_rgb(&rgb, w, h, false, &mut f);
            f
        };
        for i in 0..5 {
            if i == 2 {
                match porthole_vcam::shared::Mapping::open() {
                    Some(m) => {
                        m.ring.write(&white, porthole_vcam::shared::now_ms());
                        println!("wrote a white picture into the ring");
                    }
                    None => println!("ring not reachable (Global\\ needs a service or admin)"),
                }
            }
            let mut flags = 0u32;
            let mut sample = None;
            reader.ReadSample(
                MF_SOURCE_READER_FIRST_VIDEO_STREAM.0 as u32,
                0,
                None,
                Some(&mut flags),
                None,
                Some(&mut sample),
            )?;
            let Some(sample) = sample else {
                println!("frame {i}: none (flags {flags:#x})");
                continue;
            };
            let buffer = sample.ConvertToContiguousBuffer()?;
            let mut data = std::ptr::null_mut();
            let mut len = 0u32;
            buffer.Lock(&mut data, None, Some(&mut len))?;
            let first = *data;
            buffer.Unlock()?;
            println!("frame {i}: {len} bytes, first luma {first}");
        }
        activate.ShutdownObject()?;
        let _ = MFShutdown();
    }
    Ok(())
}

#[cfg(not(windows))]
fn main() {}
