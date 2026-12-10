"""Renders the PORTHOLE app icon (raster versions).

A brass ship porthole on an indigo-to-teal sea, with a live radar sweep,
a coral "phone found" blip and a glowing centre. The Android adaptive icon
and its animated splash use the same geometry as vector drawables.

    python docs/brand/render_icon.py
"""

from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SS = 2048  # supersampled render size


def hex_rgb(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[i : i + 2], 16) / 255 for i in (0, 2, 4)])


def ramp(t: np.ndarray, stops: list[tuple[float, str]]) -> np.ndarray:
    t = np.clip(t, 0, 1)
    out = np.zeros(t.shape + (3,))
    pos = [p for p, _ in stops]
    cols = [hex_rgb(c) for _, c in stops]
    for ch in range(3):
        out[..., ch] = np.interp(t, pos, [c[ch] for c in cols])
    return out


class Canvas:
    def __init__(self, n: int):
        self.n = n
        self.px = 1024 / n
        g = (np.arange(n) + 0.5) * self.px
        self.u, self.v = np.meshgrid(g, g)
        self.rgb = np.zeros((n, n, 3))
        self.a = np.zeros((n, n))

    def over(self, color, alpha):
        alpha = np.clip(alpha, 0, 1)
        color = np.broadcast_to(color, self.rgb.shape)
        out_a = alpha + self.a * (1 - alpha)
        safe = np.where(out_a > 0, out_a, 1)
        self.rgb = (color * alpha[..., None] + self.rgb * (self.a * (1 - alpha))[..., None]) / safe[..., None]
        self.a = out_a

    def disc(self, cx, cy, r):
        """Anti-aliased coverage of a filled circle."""
        d = np.hypot(self.u - cx, self.v - cy)
        return np.clip((r - d) / self.px + 0.5, 0, 1)

    def polar(self, cx=512, cy=512):
        return np.hypot(self.u - cx, self.v - cy), np.degrees(np.arctan2(self.v - cy, self.u - cx))

    def image(self, size: int) -> Image.Image:
        rgba = np.dstack([self.rgb, self.a])
        img = Image.fromarray((np.clip(rgba, 0, 1) * 255).astype(np.uint8), "RGBA")
        return img.resize((size, size), Image.LANCZOS)


def rounded_square(c: Canvas, inset: float, radius: float):
    lo, hi = inset, 1024 - inset
    qx = np.clip(c.u, lo + radius, hi - radius)
    qy = np.clip(c.v, lo + radius, hi - radius)
    d = np.hypot(c.u - qx, c.v - qy)
    return np.clip((radius - d) / c.px + 0.5, 0, 1)


def render(n: int, shape: str, k: float) -> Canvas:
    """shape: 'square' (rounded), 'circle' or 'full'; k scales the porthole."""
    c = Canvas(n)
    mask = {
        "square": lambda: rounded_square(c, 56, 210),
        "circle": lambda: c.disc(512, 512, 500),
        "full": lambda: np.ones_like(c.u),
    }[shape]()

    # ── Sea: indigo → royal blue → teal, with soft light ─────────────────
    t = (c.u * 0.45 + c.v * 0.55) / 1024
    c.over(ramp(t, [(0, "#3B0F8C"), (0.5, "#1D4ED8"), (1, "#0D9488")]), mask)
    r, ang = c.polar()
    c.over(hex_rgb("#22D3EE"), mask * 0.45 * np.clip(1 - r / (470 * k + 120), 0, 1) ** 2)
    hl = np.hypot(c.u - 260, c.v - 190)
    c.over(np.ones(3), mask * 0.16 * np.clip(1 - hl / 520, 0, 1) ** 2)

    ro, ri = 380 * k, 296 * k
    # Drop shadow of the ring.
    rs = np.hypot(c.u - 512, c.v - 512 - 16 * k)
    c.over(hex_rgb("#020617"), mask * 0.4 * np.clip(1 - (rs - ro) / (55 * k), 0, 1) ** 1.5)

    # ── Brass ring ────────────────────────────────────────────────────────
    ring = c.disc(512, 512, ro) * (1 - c.disc(512, 512, ri))
    tv = (c.v - (512 - ro)) / (2 * ro)
    c.over(ramp(tv, [(0, "#FEF3C7"), (0.35, "#FCD34D"), (0.7, "#F59E0B"), (1, "#9A3412")]), ring)
    c.over(np.ones(3), ring * 0.55 * np.clip(1 - np.abs(r - (ro - 14 * k)) / (6 * k), 0, 1) * (c.v < 512))
    c.over(hex_rgb("#7C2D12"), 0.7 * c.disc(512, 512, ri + 9 * k) * (1 - c.disc(512, 512, ri)))

    for i in range(8):
        a = np.radians(22.5 + 45 * i)
        x, y = 512 + 338 * k * np.cos(a), 512 + 338 * k * np.sin(a)
        c.over(hex_rgb("#7C2D12"), 0.6 * c.disc(x, y + 4 * k, 19 * k))
        tr = np.clip((c.v - (y - 17 * k)) / (34 * k), 0, 1)
        c.over(ramp(tr, [(0, "#FFFBEB"), (0.5, "#FBBF24"), (1, "#B45309")]), c.disc(x, y, 17 * k))

    # ── Glass: deep water with radar ──────────────────────────────────────
    glass = c.disc(512, 512, ri)
    gd = np.hypot(c.u - 470, c.v - 440) / (ri * 1.25)
    c.over(ramp(gd, [(0, "#0E4F7A"), (0.6, "#061B3A"), (1, "#020617")]), glass)
    for fr in (0.34, 0.67):
        c.over(hex_rgb("#5EEAD4"), glass * 0.28 * np.clip(1 - np.abs(r - ri * fr) / (2.5 * k), 0, 1))
    cross = (np.abs(c.u - 512) < 1.6 * k) | (np.abs(c.v - 512) < 1.6 * k)
    c.over(hex_rgb("#5EEAD4"), glass * 0.14 * cross)

    lead, trail = -48.0, 95.0
    d = np.mod(lead - ang, 360)
    sweep = np.clip(1 - d / trail, 0, 1) ** 1.3
    c.over(hex_rgb("#2DD4BF"), glass * 0.85 * sweep)
    edge = np.clip(1 - np.minimum(d, 360 - d) * np.radians(1) * r / (3 * k), 0, 1)
    c.over(hex_rgb("#CCFBF1"), glass * 0.9 * edge * (r > 30 * k))

    # Blips: the phone that was just found, and a fading echo.
    bx, by = 512 + ri * 0.62 * np.cos(np.radians(-64)), 512 + ri * 0.62 * np.sin(np.radians(-64))
    bd = np.hypot(c.u - bx, c.v - by)
    c.over(hex_rgb("#FB7185"), glass * 0.55 * np.clip(1 - bd / (58 * k), 0, 1) ** 2)
    c.over(hex_rgb("#FFE4E6"), c.disc(bx, by, 17 * k))
    c.over(hex_rgb("#FB7185"), c.disc(bx, by, 17 * k) * (1 - c.disc(bx, by, 9 * k)))
    ex, ey = 512 + ri * 0.4 * np.cos(np.radians(-150)), 512 + ri * 0.4 * np.sin(np.radians(-150))
    c.over(hex_rgb("#99F6E4"), 0.55 * c.disc(ex, ey, 10 * k))

    # Centre beacon.
    c.over(hex_rgb("#22D3EE"), glass * 0.7 * np.clip(1 - r / (80 * k), 0, 1) ** 2)
    c.over(hex_rgb("#ECFEFF"), c.disc(512, 512, 24 * k))

    # Glass reflection crescent.
    crescent = c.disc(512, 512, ri - 18 * k) * (1 - c.disc(512 + 46 * k, 512 + 58 * k, ri - 4 * k))
    c.over(np.ones(3), 0.24 * crescent)
    return c


def main():
    desktop = ROOT / "docs/brand/icon-1024.png"
    render(SS, "square", 1.0).image(1024).save(desktop)
    print("wrote", desktop.relative_to(ROOT))

    res = ROOT / "apps/android/app/src/main/res"
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    square = render(1024, "square", 1.08)
    circle = render(1024, "circle", 1.12)
    for density, px in sizes.items():
        square.image(px).save(res / f"mipmap-{density}/ic_launcher.png")
        circle.image(px).save(res / f"mipmap-{density}/ic_launcher_round.png")
    render(1024, "full", 1.0).image(512).save(ROOT / "docs/brand/play-store-512.png")
    print("wrote Android legacy mipmaps + play-store-512.png")


if __name__ == "__main__":
    main()
