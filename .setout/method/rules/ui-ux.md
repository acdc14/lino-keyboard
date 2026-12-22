# UI, languages, themes, brand

## Design process

- A new screen or flow gets a low-fi mockup (ASCII or a quick HTML page) and its states in the spec, agreed before code. Small UI changes skip it.
- Before its PR is ready, a UI change lists screenshots to check as manual checks: smallest width, light and dark, each supported language, and 200% text with strict accessibility.

## Design direction

- UI work (new screens, redesigns, polish), web and apps, uses the design skill recorded at Init (`decisions.md`; Claude's `frontend-design` plugin by default), within the project palette, theme tokens and these rules (they win on conflict).
- The skill reads our files: product context = `docs/product.md`, design system = `docs/design-system.md`. Skip its own interview (Init and the spec already answered it).
- A skill with its own reviewer runs it on every new screen or flow, from fresh captures, before the lens reviews.
- Owner decisions beat the skill's guidance; record the override in `decisions.md`.
- Apps (Compose): Material 3 components and canonical layouts. The skill shapes them through the theme (color, type, shape, spacing, motion) and composition, never by replacing M3 components.

## Visual reference

`docs/design/` holds the project's style as images, linked from the section of `docs/design-system.md` they illustrate:

- `foundations.png` (color, type, spacing, shape) and `screens.png` (1–3 key screens), from Init; `components.png` (each component with its states), added by the first UI change. Every theme in each.
- `guide.html`: the page the images are captured from, committed with them. No other source.
- Only the current style, never a before and after: the previous one is in git history. Invented data only.
- `design-system.md` wins over the images, and each screen's spec decides its content.
- Look at them before building or changing a screen. A change to the style or the components updates the text, `guide.html` and the images in the same PR.
- Images the user brings as inspiration are not this reference: take the traits they like, don't copy the design, and never commit third-party images.
- A project from before this rule adds the folder the next time its style changes.

## Motion

- Motion explains change: navigation, show/hide, list add/remove/reorder, state and progress. No purely decorative motion.
- Durations and easing are theme tokens (M3 motion tokens on apps); no hardcoded values.
- Short (about 100–300 ms) and never blocks input.
- Respect the reduced-motion setting: use a fade or no animation.

## Layout

- One main goal and one primary action per screen; secondary content and actions are visually quieter.
- Short focused flows (login, sign-up, confirmation) use a single centered column with a max width.
- Content screens use standard responsive layouts (on apps, M3 canonical layouts: list-detail, feed, supporting pane).

## UI

- Mobile apps: respect safe areas/insets; measure performance early on a low-end reference device.
- Every screen handles its states: loading, empty (says what to do next), error (with retry), success, and offline or permission denied where they apply.
- Spacing, type scale, radius and elevation are theme tokens, like colors. Reuse components before making one-offs.
- Controls fit how the option set can grow. A fixed, small set (up to 4) can sit inline: switch, radio, segmented button. A set that can grow (languages, themes, accounts…) gets a summary row that opens its own screen with a list, plus search once it can pass ~15 items. A screen's size never depends on how many items exist.
- Platform conventions: system back behavior on Android. Web is mobile-first and usable at the smallest width (Accessibility); the URL reflects the state, and the browser back button works.
- Android: state survives rotation and process death.
- Performance targets: the performance lens (`lenses/performance.md`).

## UX

- Every action gives visible feedback within 100 ms; long operations show progress.
- Forms: validate on blur; messages say how to fix the problem; input is kept on error; submit is disabled only while submitting.
- Destructive actions: prefer undo; confirm only when undo isn't possible.
- Text: plain language. Errors say what happened and what to do next. No technical jargon.
- No implementation-status wording in user-facing text ("not implemented yet", "stub", "TODO", "debug"). "Coming soon" is fine as a deliberate product message.
- Dates, numbers and currency use the locale's formatting API; plurals use i18n plural rules. Layouts fit text ~40% longer than English.
- No dark patterns: no pre-checked consent, cancel and delete as easy as sign-up, no fake urgency.

## Keyboard shortcuts

Recommended, not required: add them where the project type fits (web apps, desktop) for frequent actions.

- Never override OS or browser shortcuts (copy/paste, new tab, close, reload, find…).
- User-configurable when practical; custom bindings persist.
- Discoverable: shown in tooltips/menus and in a shortcuts list.
- Don't fire while typing in a text field. Single-key shortcuts can be turned off or remapped (WCAG 2.1.4).

## Accessibility

Two modes, chosen at Init and recorded in `decisions.md`:

- **common** (default): standard responsive layouts at the design width (360 px), plus the base below. Smallest width = the design width; 320 px reflow and 200% text are not required or captured.
- **strict** (public or wide audience): full WCAG 2.2 AA. Smallest width = 320 px (reflow, 1.4.10); text scales to 200% without clipping or overlap; captures of both.

Base, both modes:

- Apps and web: every interactive element and meaningful image has a screen-reader label.
- Touch targets at least 48dp on Android, 44pt on iOS, 24px on web.
- Text/surface pairs meet AA contrast (theme test).
- Web: full keyboard navigation with a visible focus indicator.
- Color is never the only signal. Reduced motion: see Motion.
- Automated accessibility checks where the stack has a standard tool (axe on web, Compose accessibility checks on Android). Apps and web: a screen-reader pass (TalkBack, NVDA) before each release.
- Read aloud: where text matters (long content), offer an in-app read-aloud option using the platform's TTS, with its own setting that persists. It complements screen readers; it doesn't replace them.

## Languages

- User-facing text (UI, messages, notifications, emails) is localized from day one: no hardcoded strings, all text in translation files.
- The languages chosen at Init (`docs/product.md`) are supported. Adding a language means adding a translation file, with no code changes.
- Initial language: the system setting if supported, otherwise the first listed language. The user can pick system or a specific language, and the choice persists.
- Keys: `SCREAMING_SNAKE` with an area prefix (`MENU_`, `OPTIONS_`, `ERROR_`…); `COMMON_` for words shared by several screens.
- A language picker shows each language's name in that language (a `LANGUAGE_NAME` key per translation file).
- Tests check that every translation key exists in every supported language, and that code has no user-facing literals (at least: no letters outside ASCII in code strings when a supported language uses them).

## Themes

Web and mobile apps.

- Colors are semantic tokens (`primary`, `secondary`, `surface`, `text`, `error`…), never raw values in components.
- Each app has its own palette, at least `primary` and `secondary`: Claude proposes 2-3 palettes with reasons at setup, the user picks, and `docs/design-system.md` records it. The owner's brand colors are not an app palette.
- Light and dark at minimum. Initial theme: the system setting; starting in light or dark is a project decision (`decisions.md`), not an exception. The user can pick system or a named theme, and the choice persists.
- Adding a theme means adding one token set (file), with no code changes; the theme picker lists the available themes.
- Tests check that every theme defines every token and that text/surface pairs meet WCAG AA.
- A logo chosen at Init has a dark-theme variant.

## Brand

- Brand and logos are decided at Init (ui lens); without an answer, none, and a generic placeholder launcher icon. Each app has its own launcher icon; the owner's brand icon is never one.
