//! PORTHOLE Camera on Windows 11: a Media Foundation media source that the Windows camera
//! service loads for every app (Camera, Teams, Zoom, OBS, browsers), serving the phone pictures
//! the PORTHOLE agent writes into a shared frame ring, or a black picture when there are none.
//!
//! Adapted from OwlMic's `owlmic-vcam` crate (MIT, Copyright (c) 2026 Divesh Patil; see
//! LICENSE-OWLMIC), https://github.com/diveshpatil9104/owlmic.

// The COM entry points are exported by name for the camera service; link.exe asks for them
// to be PRIVATE, which only matters to import libraries nobody uses.
#![cfg_attr(feature = "dll", allow(linker_messages))]

pub mod frame;
pub mod shared;

#[cfg(all(windows, feature = "dll"))]
mod activate;
#[cfg(windows)]
pub mod register;
#[cfg(all(windows, feature = "dll"))]
mod source;
#[cfg(all(windows, feature = "dll"))]
mod stream;

/// The media source's class id, registered under HKLM and given to `MFCreateVirtualCamera`.
pub const CLSID: u128 = 0x5d917293_f9aa_4d15_bcb2_b7d93ab94f00;

/// The name apps list the camera under.
pub const FRIENDLY_NAME: &str = "PORTHOLE Camera";

/// The DLL the camera service loads.
pub const DLL_NAME: &str = "porthole_vcam.dll";

#[cfg(all(windows, feature = "dll"))]
mod exports {
    use crate::activate::Factory;
    use std::ffi::c_void;
    use std::sync::atomic::{AtomicIsize, Ordering};
    use windows::Win32::Foundation::{
        CLASS_E_CLASSNOTAVAILABLE, E_FAIL, E_POINTER, HMODULE, S_FALSE, S_OK,
    };
    use windows::Win32::System::Com::IClassFactory;
    use windows::Win32::System::LibraryLoader::{
        GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS, GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
        GetModuleFileNameW, GetModuleHandleExW,
    };
    use windows::core::{GUID, HRESULT, Interface, PCWSTR};

    /// Objects alive in this DLL; the camera service unloads it only at zero.
    pub(crate) static LIVE: AtomicIsize = AtomicIsize::new(0);

    #[unsafe(no_mangle)]
    extern "system" fn DllGetClassObject(
        clsid: *const GUID,
        iid: *const GUID,
        out: *mut *mut c_void,
    ) -> HRESULT {
        if out.is_null() || clsid.is_null() || iid.is_null() {
            return E_POINTER;
        }
        unsafe { *out = std::ptr::null_mut() };
        if unsafe { *clsid } != GUID::from_u128(crate::CLSID) {
            return CLASS_E_CLASSNOTAVAILABLE;
        }
        let factory: IClassFactory = Factory.into();
        unsafe { factory.query(iid, out) }
    }

    #[unsafe(no_mangle)]
    extern "system" fn DllCanUnloadNow() -> HRESULT {
        if LIVE.load(Ordering::Acquire) == 0 {
            S_OK
        } else {
            S_FALSE
        }
    }

    /// This DLL's own path, found from one of its functions.
    fn own_path() -> Option<std::path::PathBuf> {
        let mut module = HMODULE::default();
        let mut buf = [0u16; 1024];
        unsafe {
            GetModuleHandleExW(
                GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS
                    | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
                PCWSTR(own_path as *const u16),
                &mut module,
            )
            .ok()?;
            let n = GetModuleFileNameW(Some(module), &mut buf) as usize;
            (n > 0).then(|| String::from_utf16_lossy(&buf[..n]).into())
        }
    }

    /// For regsvr32: the COM class only. The camera itself is created by
    /// the agent.
    #[unsafe(no_mangle)]
    extern "system" fn DllRegisterServer() -> HRESULT {
        match own_path().map(|p| crate::register::register_class(&p)) {
            Some(Ok(())) => S_OK,
            Some(Err(e)) => e.code(),
            None => E_FAIL,
        }
    }

    #[unsafe(no_mangle)]
    extern "system" fn DllUnregisterServer() -> HRESULT {
        crate::register::unregister_class().map_or_else(|e| e.code(), |()| S_OK)
    }
}
