//! Pictures for PORTHOLE Camera: a phone frame, already scaled to fit, placed in the middle of
//! the camera's 1280 x 720 NV12 picture (BT.601, limited range) with black bars around it.

use crate::shared::{FRAME_BYTES, HEIGHT, WIDTH};

const BLACK_Y: u8 = 16;
const NEUTRAL_UV: u8 = 128;

/// The largest even size with the aspect ratio of `width` x `height` that fits the camera.
pub fn fit_size(width: usize, height: usize) -> (usize, usize) {
    if width == 0 || height == 0 {
        return (0, 0);
    }
    let (w, h) = if width * HEIGHT >= height * WIDTH {
        (WIDTH, height * WIDTH / width)
    } else {
        (width * HEIGHT / height, HEIGHT)
    };
    ((w & !1).max(2), (h & !1).max(2))
}

/// An all-black camera picture.
pub fn black() -> Vec<u8> {
    let mut frame = vec![NEUTRAL_UV; FRAME_BYTES];
    frame[..WIDTH * HEIGHT].fill(BLACK_Y);
    frame
}

/// What the camera shows while no phone streams to it.
pub fn placeholder() -> Vec<u8> {
    black()
}

fn luma(r: i32, g: i32, b: i32) -> u8 {
    (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16) as u8
}

fn chroma(r: i32, g: i32, b: i32) -> (u8, u8) {
    let u = ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128;
    let v = ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128;
    (u.clamp(0, 255) as u8, v.clamp(0, 255) as u8)
}

/// Writes the `width` x `height` RGB picture (as [`fit_size`] gives, so even and no larger
/// than the camera) centred into `out`, a [`FRAME_BYTES`] NV12 buffer. `mirror` flips it left
/// to right. Returns false, leaving `out` alone, when the sizes don't add up.
pub fn place_rgb(rgb: &[u8], width: usize, height: usize, mirror: bool, out: &mut [u8]) -> bool {
    let fits = width > 0
        && height > 0
        && width.is_multiple_of(2)
        && height.is_multiple_of(2)
        && width <= WIDTH
        && height <= HEIGHT;
    if !fits || rgb.len() != width * height * 3 || out.len() != FRAME_BYTES {
        return false;
    }
    let left = ((WIDTH - width) / 2) & !1;
    let top = ((HEIGHT - height) / 2) & !1;
    if width != WIDTH || height != HEIGHT {
        out[..WIDTH * HEIGHT].fill(BLACK_Y);
        out[WIDTH * HEIGHT..].fill(NEUTRAL_UV);
    }
    let pixel = |x: usize, y: usize| {
        let sx = if mirror { width - 1 - x } else { x };
        let i = (y * width + sx) * 3;
        (rgb[i] as i32, rgb[i + 1] as i32, rgb[i + 2] as i32)
    };
    for y in 0..height {
        let row = (top + y) * WIDTH + left;
        for x in 0..width {
            let (r, g, b) = pixel(x, y);
            out[row + x] = luma(r, g, b);
        }
    }
    let uv_plane = WIDTH * HEIGHT;
    for y in (0..height).step_by(2) {
        let row = uv_plane + ((top + y) / 2) * WIDTH + left;
        for x in (0..width).step_by(2) {
            let mut sum = (0, 0, 0);
            for (dx, dy) in [(0, 0), (1, 0), (0, 1), (1, 1)] {
                let (r, g, b) = pixel(x + dx, y + dy);
                sum = (sum.0 + r, sum.1 + g, sum.2 + b);
            }
            let (u, v) = chroma(sum.0 / 4, sum.1 / 4, sum.2 / 4);
            out[row + x] = u;
            out[row + x + 1] = v;
        }
    }
    true
}

#[cfg(test)]
mod tests {
    use super::*;

    fn solid(w: usize, h: usize, rgb: [u8; 3]) -> Vec<u8> {
        rgb.iter().copied().cycle().take(w * h * 3).collect()
    }

    #[test]
    fn a_4_by_3_phone_picture_fits_with_side_bars() {
        assert_eq!(fit_size(1280, 960), (960, 720));
        assert_eq!(fit_size(960, 1280), (540, 720));
        assert_eq!(fit_size(1920, 1080), (1280, 720));
        assert_eq!(fit_size(0, 10), (0, 0));
    }

    #[test]
    fn white_and_black_use_the_limited_range() {
        let mut out = vec![0; FRAME_BYTES];
        assert!(place_rgb(
            &solid(WIDTH, HEIGHT, [255; 3]),
            WIDTH,
            HEIGHT,
            false,
            &mut out
        ));
        assert_eq!(out[0], 235);
        assert_eq!(out[WIDTH * HEIGHT], 128);
        assert!(place_rgb(
            &solid(WIDTH, HEIGHT, [0; 3]),
            WIDTH,
            HEIGHT,
            false,
            &mut out
        ));
        assert_eq!(out[0], 16);
    }

    #[test]
    fn red_has_high_v_and_low_u() {
        let mut out = vec![0; FRAME_BYTES];
        assert!(place_rgb(
            &solid(WIDTH, HEIGHT, [255, 0, 0]),
            WIDTH,
            HEIGHT,
            false,
            &mut out
        ));
        let (u, v) = (out[WIDTH * HEIGHT], out[WIDTH * HEIGHT + 1]);
        assert!(v > 230 && u < 110, "u {u} v {v}");
    }

    #[test]
    fn a_narrow_picture_is_centred_between_black_bars() {
        let (w, h) = fit_size(1280, 960);
        let mut out = vec![0; FRAME_BYTES];
        assert!(place_rgb(&solid(w, h, [255; 3]), w, h, false, &mut out));
        let left = (WIDTH - w) / 2;
        assert_eq!(out[left - 1], 16, "bar");
        assert_eq!(out[left], 235, "picture");
        assert_eq!(out[left + w - 1], 235);
        assert_eq!(out[left + w], 16, "bar");
    }

    #[test]
    fn mirror_flips_left_and_right() {
        let mut rgb = solid(4, 2, [0; 3]);
        rgb[..3].copy_from_slice(&[255; 3]);
        let mut out = vec![0; FRAME_BYTES];
        assert!(place_rgb(&rgb, 4, 2, true, &mut out));
        let at = (((HEIGHT - 2) / 2) & !1) * WIDTH + (((WIDTH - 4) / 2) & !1);
        assert_eq!(&out[at..at + 4], &[16, 16, 16, 235]);
    }

    #[test]
    fn wrong_sizes_are_refused() {
        let mut out = vec![7; FRAME_BYTES];
        assert!(!place_rgb(&[0; 9], 3, 1, false, &mut out));
        assert!(!place_rgb(&[0; 12], 2, 2, false, &mut out[..10]));
        assert_eq!(out[0], 7);
    }
}
