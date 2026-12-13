# Decisions

| Date | Decision | Why | Rejected |
|---|---|---|---|
| 2026-12-09 | Android only, phones, minSdk 29 (Android 10) | Native system dark theme (default theme follows the system); ~90% device coverage; fewer compat paths | minSdk 26 (no system theme on 8–9); minSdk 31 (dynamic color everywhere, lower coverage) |
| 2026-12-09 | App id `io.github.acdc14.lino` | Prefix backed by a domain the owner controls (GitHub Pages); permanent once on Play | `com.acdc14` (implies owning a domain the owner doesn't) |
| 2026-12-09 | Stack: Kotlin, custom Canvas keyboard view, Compose Material 3 for settings, DataStore, Room, Gradle with dependency locking, Lint + ktlint, JUnit + Robolectric, UiAutomator | Lowest latency and memory while typing, which is the product's goal; Compose where it fits best (settings); all code MIT | All Compose (more memory, recomposition tuning, Compose lifecycle in the IME service); fork of FlorisBoard (large foreign codebase, against "lightweight", Apache notices); HeliBoard base (GPL-3, incompatible with MIT) |
| 2026-12-09 | No `INTERNET` permission | Makes zero telemetry verifiable | – |
| 2026-12-09 | Explicit language switch (globe key / swipe on space) | Simple and predictable; lighter | Simultaneous bilingual suggestions |
| 2026-12-09 | Utility gestures in v1, one toggle each: cursor on space on by default, delete words from delete off by default (like Gboard); glide typing to Ideas | Cheap and useful; word deletion by swipe surprises new users; glide needs a recognizer and bigger dictionaries | Both on; one shared toggle; glide in v1; no gestures |
| 2026-12-09 | Horizontal swipe on space: moves the cursor while that gesture is on, switches language while it's off. The globe key always switches; it's hidden while the language swipe is active (space widens), except with TalkBack on or a single language; then long-press on space opens the system keyboard picker | One gesture can't serve two actions; hiding the globe saves space without losing a non-swipe path | Both on the same swipe; globe always shown |
| 2026-12-09 | Repo goes public at v1.0: privacy notice on GitHub Pages (`acdc14.github.io`), APK downloadable from GitHub Releases, `SECURITY.md` via GitHub private vulnerability reporting, branch protection on `main` once public | Play needs a public privacy URL; public APK channel; private reporting needs a public repo | Private repo with email contact |
| 2026-12-09 | Changes 003 and 009 of the first draft split: keyboard view and layouts / key behaviors; dictionaries and engine / suggestion strip (v1 renumbered 001–015) | L changes are split (method) | Keep as L |
| 2026-12-09 | Word learning: local, off by default, viewable and deletable | Useful, but privacy first | Always on; not offered |
| 2026-12-09 | Reference device: emulator in Docker with KVM | Reproducible; `/dev/kvm` available on the WSL2 host | Phone over wireless ADB |
| 2026-12-09 | Distribution: Google Play + signed APK in GitHub Releases | Public reach plus a free channel | GitHub only; F-Droid (later, as an idea) |
| 2026-12-09 | Dynamic color (Android 12+) read from system color resources and passed to the Canvas paints; re-read when the keyboard is shown | Canvas has no limitation here; settings use Compose's dynamic schemes | – |
| 2026-12-09 | Visual direction "Lino" (linen surfaces, flax-flower blue accent, matte plates, subtle weave) | Own identity that matches the name; clear key plates for fast typing | "Sin teclas" (label-only keys), "Sistema" (dynamic tonal plates as the main look) |
| 2026-12-09 | Themes: light, dark, system (default); palettes Lino + dynamic + 3–4 extra | Owner wants a wider color range | Lino + dynamic only |
| 2026-12-09 | Text scaling: yes; key labels capped to fit the key | ui lens default; labels must not overflow keys | No scaling |
| 2026-12-09 | System font only, no bundled fonts | Keeps the APK small | Bundled typeface |
| 2026-12-09 | Brand: none; generic placeholder launcher icon | Owner has no brand assets | – |
| 2026-12-09 | Design skill: Claude's frontend-design plugin | From the owner profile | – |
| 2026-12-09 | Environments: local + production (Play internal testing → production, GitHub Releases) | No server; staging adds nothing | Open beta track (to Ideas) |
| 2026-12-09 | Monitoring: Android vitals (OS-level, user-controlled) + local logs + GitHub Issues | Zero telemetry and no `INTERNET` rule out in-app reporting | Self-hosted error tool (needs network) |
| 2026-12-09 | Setout release notice on | Owner's choice | Off |
| 2026-12-09 | `main` not protected on GitHub: the `pre-push` hook and the rule "never push to `main`" stand in for it; protect it when the repo goes public | Branch protection needs GitHub Pro on private repos | GitHub Pro |
| 2026-12-09 | Known limit: each dictionary ≤ 2 MB and the APK < 10 MB, so roughly 2–3 more languages fit; dictionaries can't be downloaded (no `INTERNET`). Decide when a new language is planned: raise the budget or shrink dictionaries | Keeps v1 lean; the trade-off only matters past es/en | Deciding now |
| 2026-12-09 | License MIT; repo private until the owner makes it public | Owner's choice | Proprietary |
| 2026-12-10 | Performance targets (product.md Quality) measured on the owner's physical phone, in one pass before the first release (016), with a release-like R8 build; feature changes keep only automatable design constraints. The Docker emulator stays the reference for functional tests, E2E and CI | Emulator performance says nothing about phones; one pass measures the finished keyboard instead of repeating manual numbers per change | Per-change measurement on the reference emulator |
| 2026-12-10 | A local-only Windows emulator (the owner's SDK on the Windows host, driven from WSL) may be used for manual visual checks and captures, with an AVD matching the reference profile (360 dp); never for E2E, CI or performance numbers | Owner's choice for local visual verification; the Docker emulator remains the reproducible reference | Docker emulator only for captures |
| 2026-12-10 | Performance reference device: the owner's phone (wireless debugging) | The owner's phone; 016 measures every target on it | – |
| 2026-12-10 | E2E in CI on demand (`SETOUT_E2E=on-demand`): label `e2e` on a PR, Run workflow, and always on the release PR; otherwise Verify runs `tools/e2e.sh` locally for changes that touch a critical flow | Private repo: each emulator run costs ~10 of 2000 free CI minutes a month; locally it takes under a minute | every-pr; local only |
| 2026-12-10 | Enter key shows only its action icon; the action name (typing/R7 "label") is its TalkBack label, not visible text | Owner's choice; matches common keyboards and keeps the key uncluttered at 360 dp | Icon plus visible text |
| 2026-12-11 | Preferences: our own versioned JSON store (`prefs/PrefsStore`: org.json, temp + rename, `.bak`, `version`, read synchronously at keyboard start, writes on a background thread) instead of DataStore | No new dependency; a synchronous read gives the first layout without waiting; `.bak` and validation as code.md asks | DataStore Preferences (new dependency, async-only reads, `.bak` by hand) |
| 2026-12-11 | Only one language enabled by default: the device language if supported, else en; others are enabled by hand in settings (008) | Cycling through every supported language would be impractical as more are added | All supported languages (es, en) enabled by default |
| 2026-12-10 | Icons: Material Symbols Rounded copied as vector drawables (020); 2026-12-12: 020 also migrates the icons of 006, 008 and 009 | One consistent set for keyboard and settings, Apache-2.0, no Gradle dependency | Hand-drawn paths (inconsistent); `material-icons-core`/`-extended` (Gradle dependency, filled style only in core) |
| 2026-12-12 | Dictionaries: AOSP LatinIME word lists for en and es (Apache-2.0), pinned at commit `127336e`, vendored in `app/dictionary-sources/`; offensive words kept as known but never suggested | Permissive license (attribution only), frequencies included, the format other open keyboards use; owner's choice (010) | Leipzig Wortschatz (CC BY 4.0, more work per corpus); FrequencyWords (CC BY-SA 4.0, share-alike) |
| 2026-12-12 | Learned words in Room 2.8 (`androidx.room`, KSP 2.3) with blocking DAO calls on the suggestion thread; not Room 3 (`androidx.room3`) | Room 2.8 is the stable, Android-only line the stack named; Room 3 needs a SQLite driver and coroutine-only DAOs for no gain here; moving to it is a major update for a later dependency review | Room 3.0; our own file store |

## Exceptions

Rules waived for this project, by the user only.

| Date | Rule | Exception | Why |
|---|---|---|---|
| 2026-12-09 | ui-ux.md: accessibility strict for a public audience | Accessibility mode common (base only, design width 360 px) | Owner's choice for a lightweight v1 |
| 2026-12-09 | ui-ux.md: touch targets ≥ 48 dp | Keyboard keys: width ≥ 32 dp, height ≥ 48 dp, with a press popup; the rest of the UI keeps 48 dp | 10 keys per row at 360 dp leave ~36 dp per key; 48 dp is not feasible |
| 2026-12-11 | ui-ux.md: touch targets ≥ 48 dp | Keyboard keys at the low height setting (024): hit height ≥ 44 dp; normal (default, landscape) and high keep 48 dp | Owner's choice: a compact option for users who want more room; opt-in only |
