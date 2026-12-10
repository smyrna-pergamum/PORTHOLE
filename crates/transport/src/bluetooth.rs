// Bluetooth HID transport — stub.
// Android side uses BluetoothHidDevice API (Android 9+).
// Windows side: not yet implemented.

pub struct BluetoothTransport;

impl BluetoothTransport {
    pub fn new() -> Self {
        Self
    }
}

impl Default for BluetoothTransport {
    fn default() -> Self {
        Self::new()
    }
}
