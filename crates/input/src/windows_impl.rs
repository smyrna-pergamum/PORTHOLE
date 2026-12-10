// Windows input injection via SendInput.
// Mouse moves are relative (MOUSEEVENTF_MOVE) scaled by a sensitivity factor.
// Keyboard uses virtual-key codes via MapVirtualKeyW.

use std::mem;
use windows::Win32::UI::Input::KeyboardAndMouse::*;

/// Client sends pointer deltas already scaled to desktop pixels.
const SENSITIVITY: f32 = 1.0;

fn send(inputs: &[INPUT]) {
    if inputs.is_empty() {
        return;
    }
    unsafe {
        SendInput(inputs, mem::size_of::<INPUT>() as i32);
    }
}

pub fn mouse_move(dx: f32, dy: f32) {
    let input = INPUT {
        r#type: INPUT_MOUSE,
        Anonymous: INPUT_0 {
            mi: MOUSEINPUT {
                dx: (dx * SENSITIVITY).round() as i32,
                dy: (dy * SENSITIVITY).round() as i32,
                dwFlags: MOUSEEVENTF_MOVE,
                ..Default::default()
            },
        },
    };
    send(&[input]);
}

pub fn mouse_click(button: &str, double_click: bool) {
    let (down, up) = match button {
        "right" => (MOUSEEVENTF_RIGHTDOWN, MOUSEEVENTF_RIGHTUP),
        _ => (MOUSEEVENTF_LEFTDOWN, MOUSEEVENTF_LEFTUP),
    };
    let clicks = if double_click { 2 } else { 1 };
    for _ in 0..clicks {
        send(&[
            INPUT {
                r#type: INPUT_MOUSE,
                Anonymous: INPUT_0 {
                    mi: MOUSEINPUT {
                        dwFlags: down,
                        ..Default::default()
                    },
                },
            },
            INPUT {
                r#type: INPUT_MOUSE,
                Anonymous: INPUT_0 {
                    mi: MOUSEINPUT {
                        dwFlags: up,
                        ..Default::default()
                    },
                },
            },
        ]);
    }
}

pub fn mouse_scroll(dx: f32, dy: f32) {
    if dy != 0.0 {
        send(&[INPUT {
            r#type: INPUT_MOUSE,
            Anonymous: INPUT_0 {
                mi: MOUSEINPUT {
                    dwFlags: MOUSEEVENTF_WHEEL,
                    // Signed wheel delta reinterpreted as u32 (WHEEL_DELTA = 120).
                    mouseData: ((-dy) * 120.0) as i32 as u32,
                    ..Default::default()
                },
            },
        }]);
    }
    if dx != 0.0 {
        send(&[INPUT {
            r#type: INPUT_MOUSE,
            Anonymous: INPUT_0 {
                mi: MOUSEINPUT {
                    dwFlags: MOUSEEVENTF_HWHEEL,
                    mouseData: (dx * 120.0) as i32 as u32,
                    ..Default::default()
                },
            },
        }]);
    }
}

pub fn key_press(key: &str) {
    let vk = key_to_vk(key);
    if vk == 0 {
        return;
    }
    send(&[
        INPUT {
            r#type: INPUT_KEYBOARD,
            Anonymous: INPUT_0 {
                ki: KEYBDINPUT {
                    wVk: VIRTUAL_KEY(vk),
                    ..Default::default()
                },
            },
        },
        INPUT {
            r#type: INPUT_KEYBOARD,
            Anonymous: INPUT_0 {
                ki: KEYBDINPUT {
                    wVk: VIRTUAL_KEY(vk),
                    dwFlags: KEYEVENTF_KEYUP,
                    ..Default::default()
                },
            },
        },
    ]);
}

pub fn button_action(action: &str) {
    match action {
        "media_play_pause" => key_press("media_play_pause"),
        "media_next" => key_press("media_next"),
        "media_prev" => key_press("media_prev"),
        "vol_up" => key_press("vol_up"),
        "vol_down" => key_press("vol_down"),
        "vol_mute" => key_press("vol_mute"),
        "screenshot" => {
            // Win + Shift + S
            send_combo(&[VK_LWIN.0, VK_SHIFT.0, 0x53]);
        }
        "lock_screen" => {
            send_combo(&[VK_LWIN.0, 0x4C]);
        }
        "open_terminal" => {
            send_combo(&[VK_LWIN.0, 0x52]); // Win+R — user can type wt
        }
        "copy" => send_combo(&[VK_CONTROL.0, 0x43]),
        "paste" => send_combo(&[VK_CONTROL.0, 0x56]),
        "alt_tab" => send_combo(&[VK_MENU.0, VK_TAB.0]),
        "show_desktop" => send_combo(&[VK_LWIN.0, 0x44]),
        _ => {}
    }
}

fn send_combo(vks: &[u16]) {
    let downs: Vec<INPUT> = vks
        .iter()
        .map(|&v| INPUT {
            r#type: INPUT_KEYBOARD,
            Anonymous: INPUT_0 {
                ki: KEYBDINPUT {
                    wVk: VIRTUAL_KEY(v),
                    ..Default::default()
                },
            },
        })
        .collect();
    let ups: Vec<INPUT> = vks
        .iter()
        .rev()
        .map(|&v| INPUT {
            r#type: INPUT_KEYBOARD,
            Anonymous: INPUT_0 {
                ki: KEYBDINPUT {
                    wVk: VIRTUAL_KEY(v),
                    dwFlags: KEYEVENTF_KEYUP,
                    ..Default::default()
                },
            },
        })
        .collect();
    send(&downs);
    send(&ups);
}

fn key_to_vk(key: &str) -> u16 {
    match key {
        "media_play_pause" => VK_MEDIA_PLAY_PAUSE.0,
        "media_next" => VK_MEDIA_NEXT_TRACK.0,
        "media_prev" => VK_MEDIA_PREV_TRACK.0,
        "vol_up" => VK_VOLUME_UP.0,
        "vol_down" => VK_VOLUME_DOWN.0,
        "vol_mute" => VK_VOLUME_MUTE.0,
        "escape" => VK_ESCAPE.0,
        "enter" => VK_RETURN.0,
        "space" => VK_SPACE.0,
        "tab" => VK_TAB.0,
        "backspace" => VK_BACK.0,
        "delete" => VK_DELETE.0,
        "left" => VK_LEFT.0,
        "right" => VK_RIGHT.0,
        "up" => VK_UP.0,
        "down" => VK_DOWN.0,
        _ => 0,
    }
}

/// Type arbitrary Unicode text (KEYEVENTF_UNICODE, layout independent).
pub fn type_text(text: &str) {
    let inputs: Vec<INPUT> = text
        .encode_utf16()
        .flat_map(|unit| {
            [KEYBD_EVENT_FLAGS(0), KEYEVENTF_KEYUP].map(|flag| INPUT {
                r#type: INPUT_KEYBOARD,
                Anonymous: INPUT_0 {
                    ki: KEYBDINPUT {
                        wScan: unit,
                        dwFlags: KEYEVENTF_UNICODE | flag,
                        ..Default::default()
                    },
                },
            })
        })
        .collect();
    if !inputs.is_empty() {
        send(&inputs);
    }
}
