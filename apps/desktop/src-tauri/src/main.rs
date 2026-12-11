#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

fn main() {
    // `--install-vdd [dir]`: installs the bundled virtual display driver and
    // exits (used by the installer and by the agent's own elevated retry).
    let args: Vec<String> = std::env::args().collect();
    if let Some(i) = args.iter().position(|a| a == "--install-vdd") {
        std::process::exit(porthole_desktop_lib::install_vdd_cli(
            args.get(i + 1).map(String::as_str),
        ));
    }
    porthole_desktop_lib::run();
}
