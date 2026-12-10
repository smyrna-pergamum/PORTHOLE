// Cross-platform input injection.
// Windows: uses the `windows` crate SendInput API.
// Linux/macOS: uses enigo (feature-gated; not wired yet).

#[cfg(target_os = "windows")]
mod windows_impl;

#[cfg(target_os = "windows")]
pub use windows_impl::{
    button_action, key_press, mouse_click, mouse_move, mouse_scroll, type_text,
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
pub fn button_action(_action: &str) {}
#[cfg(not(target_os = "windows"))]
pub fn type_text(_text: &str) {}
