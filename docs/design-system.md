# Design system

## Direction
"Lino" (chosen at Init, 2026-12-09; capture `.evidence/init/1-lino.png`): undyed linen surfaces with the blue of the flax flower as the only accent. Matte key plates with a soft bottom edge; a barely visible linen weave on the keyboard background is the one signature move. Surface mode: operate. Keyboard and settings use the system font (no bundled fonts); settings headings use the system serif.

## Tokens
- Color (Lino palette):

| Token | Light | Dark |
|---|---|---|
| keyboard background | #D8DBD7 | #1B2124 |
| key | #F1F2EE | #2B3236 |
| function key | #C5CAC6 | #232A2D |
| text | #22302A | #E4E8E3 |
| secondary text | #5A6660 | #9AA5A0 |
| accent (Enter, toggles, cursor) | #3F63A8 | #8EA9E3 |
| on accent | #FFFFFF | #10203F |
| app background | #ECEDE9 | #14191B |
| card | #F7F8F5 | #1F2629 |

- Palettes: Lino (default), dynamic color (Android 12+), plus 3–4 extra palettes defined in the design-system change; every pair must pass AA contrast.
- Type: system font; key labels follow system font scale up to a cap that keeps them inside the key; settings scale without a cap.
- Keys: height 48 dp, width ≥ 32 dp, radius 7 dp, gap 6 dp, press popup (exception, `decisions.md`).
- Spacing, radius, elevation: <defined in the design-system change>
- Motion: short 150 ms · medium 250 ms · long 400 ms; standard, enter and exit easings; exits faster than entries (ui lens defaults).

## Components
- <defined in the design-system change>

## Patterns
- <defined in the design-system change>
