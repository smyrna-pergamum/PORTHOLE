//! Lists the virtual display outputs and monitors (read-only).
fn main() {
    #[cfg(windows)]
    println!("driver monitor count: {:?}", platform::vdd::monitor_count());
    for o in platform::virtual_outputs() {
        println!("{} {:?}", o.name, o.monitor);
    }
    for m in platform::monitors() {
        println!("monitor {m:?}");
    }
}
