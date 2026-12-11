//! Opens "PORTHOLE Camera" the way any app does (through the Windows camera service), reads
//! pictures and saves the last one as a greyscale BMP. Needs the camera installed; run the
//! agent with a phone streaming to see its picture:
//!
//! cargo run -p porthole-vcam --example capture -- out.bmp

#[cfg(windows)]
fn main() -> windows::core::Result<()> {
    use windows::Win32::Media::MediaFoundation::*;
    use windows::Win32::System::Com::{COINIT_MULTITHREADED, CoInitializeEx, CoTaskMemFree};
    use windows::core::PWSTR;

    let out = std::env::args()
        .nth(1)
        .unwrap_or_else(|| "capture.bmp".into());
    unsafe {
        CoInitializeEx(None, COINIT_MULTITHREADED).ok()?;
        MFStartup(MF_VERSION, MFSTARTUP_FULL)?;
        let mut attrs = None;
        MFCreateAttributes(&mut attrs, 1)?;
        let attrs = attrs.unwrap();
        attrs.SetGUID(
            &MF_DEVSOURCE_ATTRIBUTE_SOURCE_TYPE,
            &MF_DEVSOURCE_ATTRIBUTE_SOURCE_TYPE_VIDCAP_GUID,
        )?;
        let mut list = std::ptr::null_mut();
        let mut count = 0u32;
        MFEnumDeviceSources(&attrs, &mut list, &mut count)?;
        let devices = std::slice::from_raw_parts(list, count as usize);
        let mut found = None;
        for d in devices.iter().flatten() {
            let mut name = PWSTR::null();
            let mut len = 0;
            d.GetAllocatedString(&MF_DEVSOURCE_ATTRIBUTE_FRIENDLY_NAME, &mut name, &mut len)?;
            let text = name.to_string().unwrap_or_default();
            CoTaskMemFree(Some(name.0 as _));
            println!("camera: {text}");
            if text.starts_with(porthole_vcam::FRIENDLY_NAME) {
                found = Some(d.clone());
            }
        }
        let Some(device) = found else {
            println!("PORTHOLE Camera not listed");
            return Ok(());
        };
        let source: IMFMediaSource = device.ActivateObject()?;
        let reader = MFCreateSourceReaderFromMediaSource(&source, None)?;
        let mut last = Vec::new();
        for i in 0..150 {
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
            let Some(sample) = sample else { continue };
            let buffer = sample.ConvertToContiguousBuffer()?;
            let mut data = std::ptr::null_mut();
            let mut len = 0u32;
            buffer.Lock(&mut data, None, Some(&mut len))?;
            last = std::slice::from_raw_parts(data, len as usize).to_vec();
            buffer.Unlock()?;
            if i % 30 == 0 {
                let y = &last[..porthole_vcam::shared::WIDTH * porthole_vcam::shared::HEIGHT];
                let mean = y.iter().map(|&v| v as u64).sum::<u64>() / y.len() as u64;
                println!("frame {i}: {len} bytes, mean luma {mean}");
            }
        }
        device.ShutdownObject()?;
        write_bmp(&out, &last);
        println!("saved {out}");
    }
    Ok(())
}

#[cfg(windows)]
fn write_bmp(path: &str, nv12: &[u8]) {
    use porthole_vcam::shared::{HEIGHT, WIDTH};
    let row = WIDTH * 3;
    let mut out = Vec::with_capacity(54 + row * HEIGHT);
    let size = (54 + row * HEIGHT) as u32;
    out.extend_from_slice(b"BM");
    out.extend_from_slice(&size.to_le_bytes());
    out.extend_from_slice(&[0; 4]);
    out.extend_from_slice(&54u32.to_le_bytes());
    out.extend_from_slice(&40u32.to_le_bytes());
    out.extend_from_slice(&(WIDTH as i32).to_le_bytes());
    out.extend_from_slice(&(-(HEIGHT as i32)).to_le_bytes());
    out.extend_from_slice(&1u16.to_le_bytes());
    out.extend_from_slice(&24u16.to_le_bytes());
    out.extend_from_slice(&[0; 24]);
    for y in 0..HEIGHT {
        for x in 0..WIDTH {
            let v = nv12.get(y * WIDTH + x).copied().unwrap_or(0);
            out.extend_from_slice(&[v, v, v]);
        }
    }
    let _ = std::fs::write(path, out);
}

#[cfg(not(windows))]
fn main() {}
