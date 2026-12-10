# PORTHOLE Design Language — Dark Neumorphism

## Philosophy

PORTHOLE's visual language is **dark neumorphism** — a tactile design system where interface
elements emerge from and recede into a shared material surface. Every control communicates its
state through soft light and shadow alone, without borders, gradients, or decorative layers.

The core metaphor: a physical control panel aboard a vessel. Buttons have weight. Dials have
depth. The porthole window is carved into something real. When you press a control deck button,
it pushes in. When a system gauge is idle, it rests flush. The interface never lies about its
physical nature.

## Why Neumorphism for PORTHOLE?

PORTHOLE is a physical bridge between devices. The UI should feel like hardware:

- **Control Deck** buttons that visibly press inward on tap
- **System Health** gauges that look analog — dials you could almost turn
- **Touchpad** surface you can sense before touching
- **Porthole window** with real optical depth

Flat UI says *tap here.* Neumorphism says *press this.*

---

## Color Tokens

| Token | Value | Usage |
|---|---|---|
| `--surface` | `#1c2d3e` | Base — every element shares this exact color |
| `--shadow-dark` | `#0e1a24` | Drop shadow (bottom-right, away from light) |
| `--shadow-light` | `#2d4a60` | Highlight (top-left, toward light source) |
| `--accent` | `#00c4b4` | Active / pressed indicator only |
| `--accent-dim` | `#00c4b4` at 30 % | Idle ring, subtle glow |
| `--text-primary` | `#c8dce8` | Main text, values |
| `--text-secondary` | `#6a8fa6` | Labels, units, captions |
| `--text-dim` | `#3a5570` | Watermarks, tech stack line |

**Light source: top-left at 45°.** All shadows are derived from this single source. Never
introduce a second light direction.

---

## Shadow Formula

### Raised (default — element sits on the surface)

```
light highlight:  dx=−6   dy=−6   blur=12  color=shadow-light  opacity=0.9
dark drop:        dx=+6   dy=+6   blur=12  color=shadow-dark   opacity=0.9
```

Shadow radius must be ≥ offset × 1.5. Soft always beats hard.

### Flat (hover / keyboard focus)

Both shadows at 50 % opacity. No position change, no color change.

### Concave (pressed / active — element sinks into the surface)

Shadows invert: light goes bottom-right, dark goes top-left (inset effect via clip-path trick).
Add a thin teal ring on the element's edge to confirm the active state.

### Accent ring (active indicator)

```
stroke: --accent   stroke-width: 2 px   filter: glow pass (blur 3) + sharp pass (merge)
```

---

## Element Vocabulary

| Element | Shape | Default state | Active state |
|---|---|---|---|
| Button | Rounded rect, r=16 dp | Raised | Concave + teal ring |
| Gauge body | Circle | Raised disc | Arc fills with teal |
| Card / panel | Rounded rect | Raised | — |
| Touchpad | Rounded rect | Concave well (always) | Ripple on touch |
| Toggle | Pill | Raised oval, gray | Pressed oval, teal glow |
| Text input | Rounded rect | Concave well (always) | Teal border ring |
| Icon inside element | Line art, 1.5–2 px stroke | `--text-secondary` | `--accent` |

---

## Per-Mode Visual Language

| Mode | Primary surface | Idle | Active |
|---|---|---|---|
| Display | Monitor frame | Raised panel | Pressed + teal ring |
| System Health | Circular gauge | Raised disc, `--text-dim` arc | Teal arc fills by value |
| Remote Input | Touchpad area | Concave well | Ripple on touch center |
| Control Deck | Button grid | Raised squares | Concave + teal glow |
| Developer | Terminal panel | Concave well, monospace | Green-tinted text on press |
| Automation | Toggle switches | Raised oval | Concave, teal fill |
| Dashboard | Widget cards | Raised panels | — |

---

## Rules

1. **No borders.** Depth comes only from shadow.
2. **No pure black or white.** `--shadow-dark` and `--shadow-light` are tinted, never neutral.
3. **Accent teal is reserved for active/pressed states.** Idle elements are fully monochromatic.
4. **All elements use `--surface` as their fill.** This is what makes them emerge from the page.
5. **Shadow radius ≥ offset × 1.5.**
6. **Icons inside elements: line art, 1.5–2 px stroke, `--text-secondary`.** No filled shapes.
7. **No gradients on UI elements.** Lighting illusion comes from shadows only.
8. **Typography weight comes from layout, not font-weight.** `font-weight: 400` for labels,
   `500` maximum for values. No bold headers in the UI chrome.

---

## Android (Jetpack Compose) Implementation

```kotlin
// Surface token
val Surface = Color(0xFF1C2D3E)
val ShadowDark = Color(0xFF0E1A24)
val ShadowLight = Color(0xFF2D4A60)
val Accent = Color(0xFF00C4B4)
val TextPrimary = Color(0xFFC8DCE8)
val TextSecondary = Color(0xFF6A8FA6)

// Raised modifier (approximation — Compose does not support dual drop shadows natively)
fun Modifier.neuRaised(): Modifier = this
    .background(Surface, RoundedCornerShape(16.dp))
    .shadow(
        elevation = 6.dp,
        shape = RoundedCornerShape(16.dp),
        ambientColor = ShadowDark,
        spotColor = ShadowDark
    )

// Concave: use Canvas to draw inner shadows manually
```

---

## SVG / Web Filter Reference

```xml
<filter id="neu-raised" x="-40%" y="-40%" width="180%" height="180%">
  <feGaussianBlur in="SourceAlpha" stdDeviation="12" result="blur"/>
  <!-- Dark shadow bottom-right -->
  <feOffset in="blur" dx="8" dy="8" result="d-blur"/>
  <feFlood flood-color="#0e1a24" result="d-col"/>
  <feComposite in="d-col" in2="d-blur" operator="in" result="d-shadow"/>
  <!-- Light highlight top-left -->
  <feOffset in="blur" dx="-8" dy="-8" result="l-blur"/>
  <feFlood flood-color="#2d4a60" result="l-col"/>
  <feComposite in="l-col" in2="l-blur" operator="in" result="l-shadow"/>
  <feMerge>
    <feMergeNode in="l-shadow"/>
    <feMergeNode in="d-shadow"/>
    <feMergeNode in="SourceGraphic"/>
  </feMerge>
</filter>
```

Inset (concave) shadows: clip-path the element, then place two offset-blurred circles inside —
dark circle offset top-left, light circle offset bottom-right, both blurred and low opacity.

---

## References

- Michal Malewicz — *Neumorphism in User Interfaces* (2020)
- CSS-Tricks — *Neumorphism and CSS* (2020)
- Material You dark surface tones — color distance reference only
