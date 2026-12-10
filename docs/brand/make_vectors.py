"""Writes the Android vector icons from the same geometry as render_icon.py:

* adaptive launcher icon (background, foreground, themed monochrome)
* animated splash icon (Android 12+): the radar sweeps, the blip pulses

    python docs/brand/make_vectors.py
"""

from math import cos, radians, sin
from pathlib import Path

RES = Path(__file__).resolve().parents[2] / "apps/android/app/src/main/res"
C = 54.0  # centre of the 108 x 108 adaptive viewport
RO, RI = 30.0, 23.4  # ring outer / inner radius
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:aapt="http://schemas.android.com/aapt"'


def f(x: float) -> str:
    return f"{x:.2f}".rstrip("0").rstrip(".")


def circle(cx: float, cy: float, r: float) -> str:
    return f"M{f(cx - r)},{f(cy)}a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0Z"


def polar(angle: float, r: float) -> tuple[float, float]:
    return C + r * cos(radians(angle)), C + r * sin(radians(angle))


def path(d: str, fill: str = "", extra: str = "") -> str:
    fill_attr = f' android:fillColor="{fill}"' if fill and not fill.startswith("<") else ""
    body = f"\n        {fill}\n    " if fill.startswith("<") else ""
    end = f">{body}</path>" if body else " />"
    return f'    <path android:pathData="{d}"{fill_attr}{extra}{end}\n'


def gradient(kind: str, attrs: str, stops: list[tuple[float, str]]) -> str:
    items = "".join(f'<item android:offset="{o}" android:color="{c}"/>' for o, c in stops)
    return f'<aapt:attr name="android:fillColor"><gradient android:type="{kind}" {attrs}>{items}</gradient></aapt:attr>'


def sea_disc(r: float) -> str:
    """Indigo → teal sea, as a full square (r=0) or a disc."""
    d = "M0,0h108v108h-108Z" if r == 0 else circle(C, C, r)
    sea = gradient(
        "linear",
        'android:startX="0" android:startY="0" android:endX="108" android:endY="108"',
        [(0, "#FF3B0F8C"), (0.5, "#FF1D4ED8"), (1, "#FF0D9488")],
    )
    glow = gradient(
        "radial",
        f'android:centerX="{C}" android:centerY="{C}" android:gradientRadius="44"',
        [(0, "#7322D3EE"), (1, "#0022D3EE")],
    )
    return path(d, sea) + path(d, glow)


def sweep_group() -> str:
    lead, trail = -48.0, 95.0
    x1, y1 = polar(lead - trail, RI)
    x2, y2 = polar(lead, RI)
    wedge = f"M{C},{C}L{f(x1)},{f(y1)}A{RI},{RI} 0 0,1 {f(x2)},{f(y2)}Z"
    start, end = (360 + lead - trail) / 360, (360 + lead) / 360
    fill = gradient(
        "sweep",
        f'android:centerX="{C}" android:centerY="{C}"',
        [(0, "#002DD4BF"), (round(start, 3), "#002DD4BF"), (round(end - 0.002, 3), "#D92DD4BF"), (round(end, 3), "#002DD4BF"), (1, "#002DD4BF")],
    )
    edge = f'M{C},{C}L{f(x2)},{f(y2)}'
    return (
        f'    <group android:name="sweep" android:pivotX="{C}" android:pivotY="{C}">\n'
        + path(wedge, fill)
        + path(edge, "", ' android:strokeColor="#E6CCFBF1" android:strokeWidth="0.5" android:strokeLineCap="round"')
        + "    </group>\n"
    )


def porthole() -> str:
    out = path(circle(C, C + 1.3, RO + 0.6), "#66020617")
    ring = circle(C, C, RO) + circle(C, C, RI)
    brass = gradient(
        "linear",
        f'android:startX="{C}" android:startY="{C - RO}" android:endX="{C}" android:endY="{C + RO}"',
        [(0, "#FFFEF3C7"), (0.35, "#FFFCD34D"), (0.7, "#FFF59E0B"), (1, "#FF9A3412")],
    )
    out += path(ring, brass, ' android:fillType="evenOdd"')
    out += path(circle(C, C, RI + 0.7) + circle(C, C, RI), "#B37C2D12", ' android:fillType="evenOdd"')
    for i in range(8):
        x, y = polar(22.5 + 45 * i, 26.7)
        out += path(circle(x, y + 0.3, 1.5), "#997C2D12")
        rivet = gradient(
            "linear",
            f'android:startX="{f(x)}" android:startY="{f(y - 1.35)}" android:endX="{f(x)}" android:endY="{f(y + 1.35)}"',
            [(0, "#FFFFFBEB"), (0.5, "#FFFBBF24"), (1, "#FFB45309")],
        )
        out += path(circle(x, y, 1.35), rivet)

    water = gradient(
        "radial",
        f'android:centerX="50.7" android:centerY="51" android:gradientRadius="{RI * 1.25}"',
        [(0, "#FF0E4F7A"), (0.6, "#FF061B3A"), (1, "#FF020617")],
    )
    out += path(circle(C, C, RI), water)
    grid = ' android:strokeColor="#475EEAD4" android:strokeWidth="0.25"'
    out += path(circle(C, C, RI * 0.34), "", grid)
    out += path(circle(C, C, RI * 0.67), "", grid)
    out += path(f"M{C - RI},{C}h{RI * 2}M{C},{C - RI}v{RI * 2}", "", ' android:strokeColor="#245EEAD4" android:strokeWidth="0.25"')
    out += sweep_group()

    bx, by = polar(-64, RI * 0.62)
    halo = gradient("radial", f'android:centerX="{f(bx)}" android:centerY="{f(by)}" android:gradientRadius="4.6"', [(0, "#99FB7185"), (1, "#00FB7185")])
    out += f'    <group android:name="blip" android:pivotX="{f(bx)}" android:pivotY="{f(by)}">\n'
    out += path(circle(bx, by, 4.6), halo)
    out += path(circle(bx, by, 1.35), "#FFFFE4E6", ' android:strokeColor="#FFFB7185" android:strokeWidth="0.6"')
    out += "    </group>\n"
    ex, ey = polar(-150, RI * 0.4)
    out += path(circle(ex, ey, 0.8), "#8C99F6E4")

    beacon = gradient("radial", f'android:centerX="{C}" android:centerY="{C}" android:gradientRadius="6.3"', [(0, "#B322D3EE"), (1, "#0022D3EE")])
    out += path(circle(C, C, 6.3), beacon)
    out += path(circle(C, C, 1.9), "#FFECFEFF")
    # Glass reflection: (circle A) minus (circle B), clipped to A.
    a = circle(C, C, RI - 1.4)
    out += f'    <group>\n        <clip-path android:pathData="{a}" />\n'
    out += "    " + path(a + circle(C + 3.6, C + 4.6, RI - 0.3), "#3DFFFFFF", ' android:fillType="evenOdd"')
    out += "    </group>\n"
    return out


def vector(body: str) -> str:
    return (
        HEAD
        + f'<vector {NS}\n    android:width="108dp" android:height="108dp"\n'
        + '    android:viewportWidth="108" android:viewportHeight="108">\n'
        + body
        + "</vector>\n"
    )


def monochrome() -> str:
    ring = circle(C, C, RO) + circle(C, C, RI)
    body = path(ring, "#FFFFFFFF", ' android:fillType="evenOdd"')
    x1, y1 = polar(-143, RI - 3)
    x2, y2 = polar(-48, RI - 3)
    body += path(f"M{C},{C}L{f(x1)},{f(y1)}A{RI - 3},{RI - 3} 0 0,1 {f(x2)},{f(y2)}Z", "#99FFFFFF")
    body += path(circle(C, C, 2.4), "#FFFFFFFF")
    bx, by = polar(-64, RI * 0.62)
    body += path(circle(bx, by, 1.8), "#FFFFFFFF")
    return vector(body)


SPLASH_ANIM = HEAD + """<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:drawable="@drawable/splash_icon">
    <target android:name="sweep">
        <aapt:attr name="android:animation">
            <objectAnimator android:propertyName="rotation" android:valueFrom="-120"
                android:valueTo="240" android:duration="1100"
                android:interpolator="@android:interpolator/fast_out_slow_in" />
        </aapt:attr>
    </target>
    <target android:name="blip">
        <aapt:attr name="android:animation">
            <set>
                <objectAnimator android:propertyName="scaleX" android:valueFrom="0.2"
                    android:valueTo="1.4" android:duration="550" android:startOffset="550"
                    android:repeatCount="1" android:repeatMode="reverse" />
                <objectAnimator android:propertyName="scaleY" android:valueFrom="0.2"
                    android:valueTo="1.4" android:duration="550" android:startOffset="550"
                    android:repeatCount="1" android:repeatMode="reverse" />
            </set>
        </aapt:attr>
    </target>
</animated-vector>
"""

ADAPTIVE = HEAD + """<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""


def main():
    drawable = RES / "drawable"
    drawable.mkdir(exist_ok=True)
    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(exist_ok=True)
    files = {
        drawable / "ic_launcher_background.xml": vector(sea_disc(0)),
        drawable / "ic_launcher_foreground.xml": vector(porthole()),
        drawable / "ic_launcher_monochrome.xml": monochrome(),
        drawable / "splash_icon.xml": vector(sea_disc(35.5) + porthole()),
        drawable / "splash_animated.xml": SPLASH_ANIM,
        anydpi / "ic_launcher.xml": ADAPTIVE,
        anydpi / "ic_launcher_round.xml": ADAPTIVE,
    }
    for p, text in files.items():
        p.write_text(text, encoding="utf-8", newline="\n")
        print("wrote", p.relative_to(RES))


if __name__ == "__main__":
    main()
