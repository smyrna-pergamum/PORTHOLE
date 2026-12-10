//! Read-only probe of the platform controls: `cargo run -p platform --example probe`
fn main() {
    println!("monitors   = {:?}", platform::monitors());
    println!("volume     = {:?}", platform::master_volume());
    println!("muted      = {:?}", platform::muted());
    println!("brightness = {:?}", platform::brightness());
}
