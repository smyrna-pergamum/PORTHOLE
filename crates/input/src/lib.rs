// Cross-platform input injection.
// Windows: SendInput via the `windows` crate. Other platforms: no-ops.

#[cfg(target_os = "windows")]
mod windows_impl;

#[cfg(target_os = "windows")]
pub use windows_impl::{
    button_action, key_combo, key_press, mouse_click, mouse_move, mouse_scroll, pointer_abs,
    type_text,
};

#[cfg(not(target_os = "windows"))]
pub fn mouse_move(_dx: f32, _dy: f32) {}
#[cfg(not(target_os = "windows"))]
pub fn mouse_click(_button: &str, _double: bool) {}
#[cfg(not(target_os = "windows"))]
pub fn mouse_scroll(_dx: f32, _dy: f32) {}
#[cfg(not(target_os = "windows"))]
pub fn key_press(_key: &str) {}
#[cfg(not(target_os = "windows"))]
pub fn button_action(_action: &str) -> bool {
    false
}
#[cfg(not(target_os = "windows"))]
pub fn type_text(_text: &str) {}
#[cfg(not(target_os = "windows"))]
pub fn key_combo(_vks: &[u16]) {}
#[cfg(not(target_os = "windows"))]
pub fn pointer_abs(_x: i32, _y: i32, _action: &str) {}
