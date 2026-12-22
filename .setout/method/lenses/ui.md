# Lens: ui

## Applies when
The change creates or modifies something the user sees or operates: screens, components, navigation, copy, themes, motion.

## Init
- References the user likes? [none; up to 3 images, sites or apps, with what they like and don't like in each; they feed the directions below] Local only (`ui-ux.md`, Visual reference).
- [!] Visual direction: Claude renders 2–3 directions (with palettes) as local pages, captures them with Playwright into `.evidence/init/`, and the user picks. A mix of directions is captured and confirmed before it's recorded. Colors recorded as hex or oklch. The chosen one becomes the visual reference in `docs/design/` (`ui-ux.md`): `guide.html`, `foundations.png`, `screens.png`.
- [!] Target devices. Design width. [360 px; 320 px with strict accessibility]
- Accessibility mode. [common; strict for a public or wide audience] (`ui-ux.md`, Accessibility)
- Languages. [from the profile, else ask; device language, first listed as fallback]
- Themes. [light + dark; initial = system (a light or dark start is a project decision); user choice persists]
- Text scaling. [yes]
- Design system in `docs/design-system.md`: direction, tokens (color, type, spacing, radius, elevation, motion), components with states, patterns. Built in the first UI change, before any feature screen.
- Motion tokens. [short 150 ms · medium 250 ms · long 400 ms (full-screen transitions); standard, enter and exit easings; exits faster than entries]
- Brand: logo or wordmark to show, if any. [none; generic placeholder launcher icon]

## Surface modes
- **Operate** (app UI, dashboards, admin, settings): standard controls, scanability and consistency first; the visual world only lends type, palette, density and one signature move.
- **Persuade** (landing, marketing): bolder, committed direction.
- **Read** (docs, help): structure for comprehension.

## Spec
- Screens and states? [loading, empty (says what to do), error with retry, success; offline and permission denied where they apply]
- Mockup? [new screen or flow: ASCII sketch in the change file; a quick local HTML page for complex layouts; small changes skip it]
- Components? [the design system's; if one is missing, this change adds it to the system first]
- Dense or overflowing surfaces (popups, rows of keys or chips, grids, menus)? [layout for the largest expected content: items per row, number of rows, wrapping, behavior at the screen edges; written as an AC or a mockup line; a layout the design system doesn't settle is a new visual decision: `[!]` for the owner]
- Option sets that can grow? [summary row + own screen with a list (`ui-ux.md`, UI); inline only for fixed sets of up to 4]
- What animates, with which pattern? [the system's patterns; "none" needs a reason]
- Navigation? [system back on Android; on web the URL reflects state and back works]
- Forms? [validate on blur and submit; error next to the field; input never lost]
- Copy? [translation keys in every language; no literals in code]
- Layout? [mobile-first; works at the smallest width without horizontal scroll; safe areas]
- Accessibility? [per the project's mode: labels, touch target sizes, contrast, focus; 200 % text with strict]

## AC patterns
- <screen> without data → empty state with <suggested action> · test: UI.
- <screen> on network error → message + retry; retry loads · test: UI.
- At <smallest width>, <screen> has no overflow or horizontal scroll · manual: capture.
- Every new key exists in every language · test: i18n.
- Components read duration and easing from tokens · test: theme.
- With reduced motion on, <transition> is a fade or nothing · test: UI.
- <screen> is fully operable by keyboard · test: E2E or manual.
- <popup or row> with its largest content → at most <K> items per row, inside the screen edges · manual: capture.

## Review
- Follows the design system: no loose styles, colors, sizes or animations; everything from tokens and components.
- Captures match the style of the images in `docs/design/`, if the project has them; the text of `design-system.md` and the spec win.
- A change to the style, or to the design system's components, updates `design-system.md`, `guide.html` and the images.
- Every state in the spec exists; matches the agreed mockup.
- No literal copy; keys in every language.
- Accessibility checks for the project's mode.
- Motion as specified; missing motion is `missing`.
- Theme test passes (every theme defines every token; AA contrast).
- New screens: the design skill's reviewer, if it has one, passes; its findings resolved or listed.

## Verify
- Captures: smallest width, each theme, each supported language, 200 % text with strict; mandatory, since layout bugs show up only in captures. They use the project's fonts (served by the app or installed in the capture image): the Playwright image lacks most weights.
- Short video of each new transition.
- Keyboard walkthrough (web).
- Automated accessibility checks (axe on web; Android accessibility checks). Screen-reader pass before each release, not per change.
- Changes that alter what the user sees (new screens or visible changes, not internal UI fixes): the main session adds the `visual-review` label if the PR doesn't have it yet (the user checks the captures on PC before merging) and describes each capture in Result, since media stays local.

## Escapes
- 2026-12 · a long-press popup · its layout for the largest content was left to the build and changed at review · Spec question on dense or overflowing surfaces, AC pattern.
