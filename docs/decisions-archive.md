# Decisions archive

Replaced decisions and exceptions, as they were. History: search it, never read it whole. What applies today: `decisions.md`.

| Date | Decision | Why | Rejected |
|---|---|---|---|
| 2026-12-09 | Stack: Kotlin, custom Canvas keyboard view, Compose Material 3 for settings, DataStore, Room, Gradle with dependency locking, Lint + ktlint, JUnit + Robolectric, UiAutomator | Lowest latency and memory while typing, which is the product's goal; Compose where it fits best (settings); all code MIT | All Compose (more memory, recomposition tuning, Compose lifecycle in the IME service); fork of FlorisBoard (large foreign codebase, against "lightweight", Apache notices); HeliBoard base (GPL-3, incompatible with MIT) |
| 2026-12-09 | Explicit language switch (~~globe key~~ comma's menu / swipe on space; changed 2026-12-19, 037) | Simple and predictable; lighter | Simultaneous bilingual suggestions |
| 2026-12-09 | ~~Horizontal swipe on space: moves the cursor while that gesture is on, switches language while it's off. The globe key always switches; it's hidden while the language swipe is active (space widens), except with TalkBack on or a single language; then long-press on space opens the system keyboard picker~~ (superseded 2026-12-19: no globe key, 037) | One gesture can't serve two actions; hiding the globe saves space without losing a non-swipe path | Both on the same swipe; globe always shown |
| 2026-12-09 | ~~Repo goes public at v1.0: privacy notice on GitHub Pages (`acdc14.github.io`), APK downloadable from GitHub Releases, `SECURITY.md` via GitHub private vulnerability reporting, branch protection on `main` once public~~ (superseded 2026-12-15: public with the first beta, 015) | Play needs a public privacy URL; public APK channel; private reporting needs a public repo | Private repo with email contact |
| 2026-12-09 | ~~Distribution: Google Play + signed APK in GitHub Releases~~ (superseded 2026-12-15: GitHub Releases only, 015) | Public reach plus a free channel | GitHub only; F-Droid (later, as an idea) |
| 2026-12-09 | ~~Brand: none; generic placeholder launcher icon~~ (superseded 2026-12-13 by the flax-flower logo, 021) | Owner has no brand assets | – |
| 2026-12-09 | ~~Environments: local + production (Play internal testing → production, GitHub Releases)~~ (superseded 2026-12-15: local + GitHub Releases, 015) | No server; staging adds nothing | Open beta track (to Ideas) |
| 2026-12-09 | ~~Monitoring: Android vitals (OS-level, user-controlled) + local logs + GitHub Issues~~ (superseded 2026-12-15: no vitals without Play, 015) | Zero telemetry and no `INTERNET` rule out in-app reporting | Self-hosted error tool (needs network) |
| 2026-12-09 | ~~`main` not protected on GitHub: the `pre-push` hook and the rule "never push to `main`" stand in for it; protect it when the repo goes public~~ (superseded 2026-12-18: public and protected) | Branch protection needs GitHub Pro on private repos | GitHub Pro |
| 2026-12-09 | ~~License MIT; repo private until the owner makes it public~~ (superseded 2026-12-15: public with the first beta, 015) | Owner's choice | Proprietary |
| 2026-12-09 | Utility gestures in v1, one toggle each: cursor on space on by default, delete words from delete off by default (like Gboard); ~~glide typing to Ideas~~ (superseded 2026-12-24: shipped, on by default, 061) | Cheap and useful; word deletion by swipe surprises new users; glide needs a recognizer and bigger dictionaries | Both on; one shared toggle; glide in v1; no gestures |
| 2026-12-15 | ~~MIT with a `LICENSE` file~~ (superseded 2026-12-18: Apache-2.0); the author is credited as `acdc14` in About | Owner wants "modifiable with credit", which MIT's notice requires | Copyleft |

## Exceptions

| Date | Rule | Exception | Why |
|---|---|---|---|
| 2026-12-11 | ~~ui-ux.md: touch targets ≥ 48 dp~~ | ~~Keyboard keys at the low height setting (024): hit height ≥ 44 dp; normal (default, landscape) and high keep 48 dp~~ (superseded 2026-12-18: every height is ≥ 48 dp, 035) | Owner's choice: a compact option for users who want more room; opt-in only |
| 2026-12-16 | process.md, Close: nothing is left for after the merge | Release changes publish after it: `tools/release.sh <tag> --publish` on `main`, by the main session with the owner's OK | The tag must be on `main` (owner) |
| 2026-12-18 | ~~design-system.md: text contrast 4.5:1; release/R9: Accessibility Scanner with no errors~~ | ~~v0.1.0 ships with two text pairs at 4.29:1 (Lino dark dialog options, Slate light section titles) and without the scanner pass; both in a later beta (idea `contrast-gaps`)~~ (superseded 2026-12-19: both fixed, and the Accessibility Test Framework checks in Lino dark and Slate light replace the scanner pass, 036) | Minor and readable; not worth holding the first beta (owner) |
