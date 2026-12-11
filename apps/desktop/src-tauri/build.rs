fn main() {
    // The camera DLL is built by `npm run build:vcam` (part of `tauri build`) and bundled
    // from drivers/vcam. Plain cargo builds bundle an empty stand-in, which the agent
    // recognises and reports instead of registering.
    let dll = std::path::Path::new("drivers/vcam/porthole_vcam.dll");
    if !dll.exists() {
        let _ = std::fs::create_dir_all("drivers/vcam");
        let _ = std::fs::write(dll, b"");
    }
    tauri_build::build()
}
