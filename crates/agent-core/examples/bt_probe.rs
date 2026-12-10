//! Starts only the Bluetooth bridge and prints the PC's address:
//! `cargo run -p agent-core --example bt_probe`
fn main() {
    tracing_subscriber::fmt().init();
    match agent_core::bluetooth::start(7437) {
        Ok(addr) => println!("Bluetooth ready: {addr}"),
        Err(e) => println!("Bluetooth unavailable: {e}"),
    }
}
