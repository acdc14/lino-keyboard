# Changelog

Semver, 0.x while in beta: patch = wording and fixes · minor = additions, and may break things (with migration notes) · 1.0 once the format is stable.

## v0.7.2 (2026-12-22)

What closing the first real change built on v0.7.0 showed.

- The check's time limit in CI can be set per project: the repo variable `SETOUT_CHECK_TIMEOUT`, in minutes, 20 when unset. A large project may not fit in 20 starting from empty volumes.
- What a change leaves pending is copied, before archiving, to the Plan of the change that will do it (`- Pending from <NNN>:`) or to the roadmap's Ideas. It could stay only in an archived spec.
- An acceptance criterion whose test is the `e2e` workflow gets the label `e2e` before the PR is marked ready. If the E2E doesn't run, the criterion is pending.
- Fixes made in Review repeat the part of Verify they affect, or Result says what wasn't repeated and why.
- `setout-local-ci`: a server that refuses a download (429, 5xx) isn't a failure of the check. It's run again on the same volumes, up to 3 tries.
- Migration: nothing to do. If the check comes close to 20 minutes in CI: `gh variable set SETOUT_CHECK_TIMEOUT --body <minutes>`.

## v0.7.1 (2026-12-22)

Steps the rules let slip, found in the first real change built on v0.7.0 and in an audit of the instructions.

- `visual-review` is set when the PR opens if the spec has visible changes, and checked again in Verify and before marking the PR ready. Two rules contradicted each other and it could be missed; with auto-merge, such a PR would merge without the owner's `visual-ok`.
- `/security-review` runs in the Review step, before the reviewers: the security reviewer checks its line in Result.
- The spec recheck at the start of Build leaves a line in Result, `- Spec recheck:`.
- A spec approved in the session gets `spec-approved` without asking again; `core.md` said otherwise.
- The local run for CI that can't start is now the skill `setout-local-ci`, loaded when used. Repeated rules trimmed.
- Migration: nothing to do. In PRs already open with visible changes, check that they have `visual-review`.

## v0.7.0 (2026-12-22)

Fewer CI minutes, a recheck of the spec before building, and fixes from a review of the whole method.

- CI skips drafts: `check` and `approval` run once the PR is marked ready, and on every push from then on (`approval` also when the PR opens, so a number already in use shows early). Every PR opens as a draft with its labels in the same command, and the owner is told it's ready only once CI is green. `merge.sh` refuses until both have really run. Merging by hand, wait for the green checks: for a few seconds after a PR is marked ready, GitHub counts the skipped ones as passed.
- CI that can't start (no Actions minutes left, a failed payment): after confirming that no job ran, Claude runs the same checks on a clean local copy, records it in Result, and the owner merges, also with auto-merge (`workflow.md`).
- Build starts with two short steps: check that the approved spec still holds against the living specs, the decisions and what merged since, and write the change's Plan. Only a change to something approved, or an important decision, goes to the owner.
- Skills `setout-queue` ("run the queue") and `setout-update` (update or roll back Setout), loaded when used instead of in every session.
- The check removes the Docker Compose network it leaves behind, unless the project has containers: there was one per folder or worktree, and Docker runs out of them at about 30.
- Rules that contradicted each other:
  - A bug fix is a short change (Goal, the AC it restores, its regression test) and needs `spec-approved` like any other: the `approval` check never let it through without.
  - Pushed commits are never amended or rebased; a branch catches up by merging `main`.
  - `visual-review` goes on every change the user can see, not only new screens.
  - `/security-review` runs whenever the security lens is triggered, new dependencies included.
  - Motion lasts 100–400 ms, the long end only for full-screen transitions. UI projects have Playwright from 001 for captures; E2E tests come with the first critical flow. The captures of a UI change are listed only in the ui lens.
- No default frame rate target: a project that needs one sets it.
- Migration: nothing to do. PRs already open get the new CI behavior once they're updated from `main` after the update. Networks left by earlier checks: `docker network prune` removes the ones no container uses.

## v0.6.0 (2026-12-22)

UI projects keep their visual style as images, next to the written design system.

- `docs/design/`: `foundations.png` (color, type, spacing, shape) and `screens.png` (1–3 key screens) from Init, `components.png` with the first UI change, all captured from `guide.html` in the same folder. Every theme, invented data, only the current style.
- `docs/design-system.md` links the images and wins over them; each screen's spec decides its content.
- Init asks for references the user likes before proposing visual directions. They are inspiration only: third-party images are never committed.
- UI lens: the review compares captures with the images, and a change to the style or the components updates the text, `guide.html` and the images in the same PR.
- Migration: nothing to do when updating. A project adds `docs/design/` the next time its style changes; one that already has it keeps only the current style there and adds `guide.html` then. Optional: the `Design` line of `CLAUDE.md` names the folder (seed suggestion).

## v0.5.0 (2026-12-20)

Files that agents read whole no longer grow with the project's history, and a guide to publish versions.

- `docs/roadmap.md` holds only what isn't done. Closing a change deletes its row and archives its spec: that is what done means now. No more lists of changes per version: a version's changes are in its tag, its GitHub release and its release change.
- `.setout/status.sh`: what is in progress, ready to build and waiting; `.setout/status.sh <NNN>` for one change.
- The check (hook and CI) fails when the roadmap and the specs don't agree: a row with no spec, a spec with no row, a done change that still has its row, a repeated number.
- `docs/decisions.md` holds only what applies today: a replaced decision or exception moves to `docs/decisions-archive.md`.
- Releases: `release.md` has the order to publish a version, and each project keeps its own steps in `docs/release.md`, written with its next release. Publishing after the merge no longer needs an exception; it always needs the owner's explicit OK.
- The E2E is required in a release. With auto-merge, `merge.sh` refuses a release change (capability `release` in its spec's title) until its E2E has passed, also without the label `e2e`, unless `SETOUT_E2E` is `local` or the project has no `tools/e2e.sh`. Before publishing it's checked again, which covers merges by hand.
- Migration, in the update PR itself, or its check fails:
  1. Before updating, finish or merge the open PRs you can: their roadmap rows will conflict.
  2. After `sync.sh apply`: `.setout/status.sh migrate`. It deletes the rows of done changes whose spec is archived and the lists per version, and names what it can't decide. Then `.setout/status.sh check`.
  3. Move the replaced decisions and exceptions to `docs/decisions-archive.md`. An exception only to publish after the merge can go too.
  4. Add the `Release:` line to `CLAUDE.md` and `Bash(.setout/status.sh:*)` to the allowed commands in `.claude/settings.json` (seed suggestions).
  5. PRs still open: update them from `main` after merging the update, and keep only the rows of changes not done.

## v0.4.3 (2026-12-20)

Quieter PRs, and several specs can be approved in one PR.

- A spec approved in a session is recorded in the change's Result (`- Approved: in session, <date>`), no longer in a PR comment. The `needs-owner` comment stays.
- Manual evidence is only mentioned in the PR as ready to review, with no local paths; the session gives the owner the full path.
- Specs PR: the specs of several changes can go together on a `specs-<topic>` branch (docs only), approved with one `spec-approved` label and always merged by the owner, also with auto-merge. Each change is then built on its own branch and PR.
- The queue follows the order of the roadmap table. Reordering it rides along with the next commit.
- The next free change number also counts the specs in open specs PRs.
- Migration: nothing to do.

## v0.4.2 (2026-12-20)

A PR opened with labels could stay blocked by a cancelled `approval` run, although another one had passed.

- `setout-approval.yml`: runs no longer cancel each other (no concurrency group; the check takes seconds), and each one reads the PR's labels as they are now, so runs started at once agree.
- Re-running a failed `approval` sees the labels added since. If the labels can't be read, the check fails.
- Migration: nothing to do. Update open PRs from `main` after merging the update.

## v0.4.1 (2026-12-19)

A PR with the label `e2e` could be merged without its E2E.

- `setout-e2e.yml`: a run that skips the E2E (another label, or a push right before the label `e2e`) no longer cancels one that is running: the concurrency group is now on the job. A new push still cancels the previous E2E.
- With auto-merge, `merge.sh` refuses a PR with the label `e2e` until its E2E has run and passed on the last commit, unless `SETOUT_E2E` is `local`. An E2E started by hand (Run workflow) counts.
- `merge.sh` judges each check by its last run that wasn't skipped: an old cancelled run no longer blocks the merge, and a skipped one no longer hides a failure.
- A merge by hand on GitHub isn't covered: GitHub counts a skipped check as passed, so look at the E2E before merging a release PR.
- Migration: nothing to do. Update open PRs from `main` after merging the update, so they get the new `merge.sh`.

## v0.4.0 (2026-12-18)

Groundwork for adopting existing projects, which isn't supported yet: Init is still for new projects only. Without the new settings, everything works as before.

- The managed workflows are now `setout-check.yml`, `setout-e2e.yml` and `setout-approval.yml`, so they don't collide with a project's own. Workflow and check names stay (`check`, `e2e`, `approval`), so branch protection keeps working.
- The default branch can have any name: `.setout/sync.sh branch <name>`, used by `pre-push`, `sync.sh apply` and the workflows.
- The check can run in its own container: the service `check` of `compose.check.yaml`, when the project has that file; else the service `app`, as before.
- A project's own git hooks can run after Setout's: `.setout/sync.sh hooks <folder>`.
- An update keeps every project setting in `setout.lock`, not only the release notice.
- Migration: `sync.sh apply` renames the workflows. If something in the project names the old files (a badge, a script, docs), point it to the new ones. Update open PRs from `main` after merging the update.

## v0.3.1 (2026-12-18)

- A spec the user approves in a session gets `spec-approved` from Claude without asking again, with a PR comment saying where it was approved; two rules disagreed. The approval must be explicit and about that spec.
- The label goes on before any code is pushed, so the `approval` check doesn't fail on a change that is already approved. With auto-merge, `.setout/merge.sh` runs without asking again.
- Setout supports Linux and Windows with WSL2 only: macOS was never tested, and `sync.sh` drops its `shasum` fallback.
- Migration: nothing to do.

## v0.3.0 (2026-12-18)

- Setout's license changes from MIT to Apache-2.0, with a new managed file, `.setout/NOTICE`. Releases up to v0.2.5 stay MIT. It covers Setout only: a project keeps its own license, and the seed files and `docs/` Setout starts in it can be used under any terms (`README.md`, License).
- Change numbers can pass 999: `approval.sh` and `merge.sh` only took 3 digits, so change `1000` lost its roadmap approval, its duplicate check and auto-merge. Numbers keep their zeros up to 3 digits (`007`) and are compared as numbers.
- `README.md` says which release files to download: the "Source code" archives can't be installed.
- Migration: nothing to do.

## v0.2.5 (2026-12-18)

- Documentation only. `README.md`: logo, badges, how it works, roadmap, contributing and how to report a vulnerability. `LICENSE` names the copyright holder, and the v0.1.x changelog entries have their dates. Migration: nothing to do.

## v0.2.4 (2026-12-14)

- `e2e` gets the same skip as `check` (v0.2.3): with `SETOUT_E2E=every-pr`, a push to `main` already checked on its PR skips e2e. The logic moves to a new managed script, `.setout/ci-checked.sh`, used by both workflows; a run that skipped itself (any label fires `e2e`) no longer counts as the job's result. `e2e.yml` gains `pull-requests: read` and `checks: read`.
- With `every-pr`, the `e2e` label no longer reruns e2e on a PR that already ran them.
- Migration: nothing to do.

## v0.2.3 (2026-12-14)

- CI no longer runs `check` twice per change: a push to `main` whose tree is the merged PR's head, whose check passed, on a `main` whose check passed, skips the check (it was already checked on the PR). A merge onto a `main` that moved under the PR is checked again. The managed `check.yml` gains `pull-requests: read` and `checks: read`. Migration: nothing to do.

## v0.2.2 (2026-12-14)

- Development hardware limits are now used after Init: Init records the ones that affect the project in `decisions.md` (the profile isn't committed), and the testing lens's Spec checks them, so a Verify the machine can't run (no virtualization for an emulator, no GPU) is planned in the spec as `Verify: local` or manual steps instead of found at Verify.

## v0.2.1 (2026-12-14)

- Owner profile: new field "Development hardware limits", which Init's block D already took from the profile but which didn't exist, so it was asked apart. Existing profiles get it as a seed suggestion; while empty, Init asks once and writes it.

## v0.2.0 (2026-12-14)

- Opt-in auto-merge: Init asks merge [manual; auto] and the merge method [merge; squash, rebase], recorded in `CLAUDE.md`. With auto, the main session merges a change's PR through the new managed `.setout/merge.sh`, which refuses drafts, the roadmap and Setout updates, `needs-owner`, failed checks, and a `visual-review` PR without the new `visual-ok` label (set by the owner only). Migration: manual stays the default; to opt in, create the `visual-ok` label, add the Merge line to `CLAUDE.md` and allow `Bash(.setout/merge.sh:*)` in `.claude/settings.json`.
- An approved spec edited only to apply a later owner decision (hand-off answer, review remark) keeps `spec-approved`, with a `- Owner decision:` line in Result citing where it was made. Edits Claude initiates still need the label again.
- The monthly `Dependency review YYYY-MM` becomes `Maintenance review YYYY-MM`: vulnerabilities, patch and minor updates, deprecations, and a report of a newer Setout release. It isn't created in the month of Init. Migration: nothing to do; a month that already has a `Dependency review` doesn't get a second review.
- UI lens, Spec: dense or overflowing surfaces (popups, rows, grids, menus) get their layout for the largest content in the spec, as an AC or mockup line; a layout the design system doesn't settle goes to the owner as `[!]`. New AC pattern for it.
- Close: the PR body is rewritten from the change file before the PR is marked ready or handed to the owner, so it never shows as pending what Result has done.
- Change numbers stay unique: the next NNN also counts change files on `main` and every PR's branch, open or closed (a draft PR's number is taken before it merges). A change's branch is its change file's name. The `approval` check fails, whatever the labels, a PR whose number another change already uses (a change file on the base with another name, or another open PR's branch); the workflow now needs `pull-requests: read`.
- Fixed: the pristine copy of the seed `.gitignore` sat in `.setout/templates/`, where git applied it and ignored the managed `.setout/templates/.setout/profile.md`, so a new project's first commit failed `managed-files`. It's now `.setout/templates/gitignore`; updating removes the old copy (a project that added the profile copy with `git add -f` needs nothing else). The update's seed suggestions show it once as a rename.

## v0.1.8 (2026-12-10)

- New rule, Debugging (`code.md`): a complex bug that isn't project-specific (platform, framework or OS behavior) is researched first (docs, issue trackers, open-source projects of the same kind, about 30 min); the fix it supports is proposed with sources in Result, and local trial and error comes only if nothing fits.

## v0.1.7 (2026-12-10)

- Testing lens, Verify: use the cheapest environment that shows the behavior; a real device only tells an emulator artifact from a real failure and confirms the fix, since it takes the owner's time.
- Testing lens, Verify: a reachable real device is driven over adb like the emulator; an unreachable one (the owner working remotely) gets short manual steps with the reason.

## v0.1.6 (2026-12-10)

- CI skips `tools/check.sh` on a PR whose changes are all under `docs/` (a spec, the roadmap) and runs gitleaks in the app container instead; `.setout/run-check.sh --base <commit>` decides from the PR's diff. Sync PRs and pushes to `main` keep the full check.

## v0.1.5 (2026-12-10)

- The `approval` workflow cancels an older run on the same PR, so a PR opened with a label (`sync`, `spec-approved`) no longer shows a failed run from before the label was added.

## v0.1.4 (2026-12-10)

- The E2E in CI defaults to `on-demand`: without the `SETOUT_E2E` variable it runs only with the label `e2e`, from Run workflow, or on the release PR. `every-pr` must be set explicitly.
- Init sets `SETOUT_E2E` right after creating the repo, before the first push.
- Existing projects: set the variable before opening the sync PR; projects that want `every-pr` must set it now.
- The check no longer warns that git hooks are off when `core.hooksPath` points to `.setout/hooks` by an absolute path.
- New rule, Waiting (`workflow.md`): long commands are awaited by completion notice or PID with a time limit, never by polling process names; the reviewer follows it for test runs.
- The testing reviewer breaks only the 1–2 logic ACs the main session names in its prompt, and reports each break; the main session checks it broke nothing else.
- Fix cap: every fix loop (Build, Verify, Review, CI) stops after 3 attempts that leave the same failure; the PR gets `needs-owner`, so the queue skips it and moves on instead of retrying it every run.
- Owner hand-off (`process.md`): when a change needs the owner, the PR gets `needs-owner`, the question goes in Result (`Needs owner:`) and as a PR comment, and the owner answers there and removes the label; new design decisions in the queue use it too.

## v0.1.3 (2026-12-09)

- When the E2E runs in CI is a project choice (testing lens, Init block E), kept in the repo variable `SETOUT_E2E`: `every-pr` (default when unset), `on-demand` (label `e2e` on a PR, Run workflow, always on the release PR) or `local`. Recommended `on-demand` when the E2E needs an emulator or hardware. It moves to its own `e2e` workflow; `check` no longer runs it. When it isn't on every PR, Verify runs `tools/e2e.sh` for changes that touch a critical flow.
- Existing projects: create the `e2e` label, set the variable (`gh variable set SETOUT_E2E --body on-demand`, for example) and record the choice in `docs/decisions.md`; without the variable the E2E keeps running on every PR.

## v0.1.2 (2026-12-09)

- The `approval` check accepts a change already approved in `docs/roadmap.md` on the base branch (branch `<NNN>-…`), so v1 changes approved through the roadmap PR don't need the label again on their own PRs. The workflow passes the PR branch to `.setout/approval.sh`.

## v0.1.1 (2026-12-09)

- The owner profile (`.setout/profile.md`) is no longer committed: the template `.gitignore` ignores it, and Init records the values a project uses in its docs (mobile app id in `decisions.md`). Existing projects: add `.setout/profile.md` to `.gitignore` and run `git rm --cached .setout/profile.md`.
- UI: controls fit how the option set can grow (fixed sets of up to 4 inline; growable sets get their own screen with a list); the ui lens asks it in every spec.
- Init tells the user that the roadmap PR's `approval` check stays red until it's labeled.
- Approving: the README says to tell the session (it labels after confirming, sets the statuses and marks the PR ready); at session start Claude also catches PRs labeled on GitHub whose statuses are still pending.
- Project `CLAUDE.md` template: no `Owner` section (core rules already point to the profile).

## v0.1.0 (2026-12-09)

First release of Setout.

- Releases ship as a new-project folder (`.zip`, `.tar.gz`): unpack, open Claude, run Init.
- Init: owner profile in `.setout/profile.md`; questionnaire in blocks A–H with lens questions; Claude proposes 2–3 stacks from the answers, the user picks; gitleaks-only skeleton before the first commit; private GitHub repo over HTTPS; label set; roadmap PR with every v1 spec; change 001 sets the project up.
- Changes as spec files (`docs/changes/NNN-*.md`) approved with the `spec-approved` label and an owner merge; phases Spec → Build → Verify → Review → Close; living specs in `docs/specs/`.
- Lenses: security, ui, data, performance, testing, ops; one reviewer per triggered lens (PASS / CONCERNS / FAIL).
- Agents `setout-spec`, `setout-reviewer`, `setout-tracker`. UI work uses Claude's `frontend-design` plugin unless the project names another design skill.
- One check for hook and CI (`.setout/run-check.sh`): managed-file hashes, the project's `tools/check.sh` in its container, and `tools/e2e.sh` in CI. `pre-push` hook rejects pushes to `main`. An `approval` workflow fails PRs that change code without `spec-approved`.
- `.setout/sync.sh`: verify, apply a release folder (update or rollback), optional release notice.
