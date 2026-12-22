# Init

Sets up a new software project in an unpacked Setout release. Inputs: the owner profile (`.setout/profile.md`) and the answers below. New projects only: adopting an existing project isn't supported yet.

## Before starting

- The folder is an unpacked release (`.setout/setout.lock` present) and not a git repo yet.
- `gh auth status` shows the `workflow` scope (needed to push `.github/workflows/`).
- Docker running.
- Ask once, before block A: "Init needs your OK to create the private GitHub repo and push the skeleton to `main` once (step 6)". Permission checks block that push without an explicit OK in the conversation.

## Questionnaire

Owner profile first: empty fields of `.setout/profile.md` are asked in one round and written there; filled ones aren't asked.

One block per round: up to 4 questions, options with a recommended one first; product questions (A) may be open. A block with more items takes several rounds. `[default]`; `[!]` = required, no default. Each lens's Init questions (`lenses/*.md`) are asked inside the block they belong to, never twice.

- **A Product:** [!] problem and user · [!] out of scope for v1 · [!] v1.0 release criteria · product name [folder name] · repo name [profile pattern].
- **B Platforms:** [!] platforms · [!] target devices · design width [360 px; 320 px with strict accessibility] · offline [web no; mobile read-only] · languages [profile; `[!]` if it has none] · scale [100× seed] · where it can be developed [anywhere; local only, with the reason, if it needs an emulator, GPU or hardware].
- **C Data & security:** [!] auth model · [!] multi-tenant · [!] where data lives · [!] personal data and purpose · privacy law baseline [profile; `[!]` if it has none] (`security.md`, Privacy).
- **D Deploy & stack:** [!] deploy target and budget · prerequisites on that target (Docker, domain, HTTPS) · development hardware limits [owner profile; the ones that affect the project are recorded in `decisions.md`, since the profile isn't committed] · stack wishes or limits (open: something the user knows, wants or wants to avoid) · [!] Claude proposes 2–3 stacks that fit the answers so far and the user's wishes, each with its trade-offs and main dependencies; the user picks; recorded in `decisions.md` with the rejected options. Claude never picks for the user and never proposes from personal preferences the user didn't bring up. The chosen stack's dependencies are approved with it.
- **E Quality:** [!] critical flows for E2E · E2E in CI [on demand; testing lens] · performance targets [lens defaults] · accessibility mode [common; strict for a public or wide audience] (`ui-ux.md`, Accessibility).
- **F Design (UI only):** references the user likes, before proposing directions [none] · [!] visual direction (ui lens, Init) · themes [light + dark; initial = system; starting in light or dark is a project decision, not an exception] · text scaling [yes] · brand: logo or wordmark to show, if any [none; generic placeholder icon] · design skill [profile, else Claude's `frontend-design` plugin; another only if the user names one]; recorded in `decisions.md`.
- **G Ops & license:** environments [local + production] · monitoring [ops lens default] · license [proprietary; MIT if open source] · Setout release notice [on: every 14 days, `.setout/sync.sh check` reports a newer release; off] · merge [manual: the owner merges every PR; auto: Claude merges a change's PR through `.setout/merge.sh` once nothing waits on the owner (`process.md`, Merge)] · merge method [merge; squash or rebase], used by the owner too. Recorded in `CLAUDE.md` (Merge); auto also adds `Bash(.setout/merge.sh:*)` to `.claude/settings.json` allow (`gh pr merge` stays denied).
- **H Roadmap:** Claude drafts the v1 list from A–G; the user edits it → `setout-spec` writes changes 001…N with dependencies; undefined items go to Ideas.

Answers:

- After each block, write them into the draft `docs/` files, so a new session can resume from the repo.
- Defaults and recommendations come from the rule that sets them; name the rule. A default taken from the owner profile is cited as "from your profile". Never recommend against a rule without saying so.
- "Don't care" on a `[!]`: Claude recommends an answer and the user confirms it.
- "Not sure": goes to `product.md` `## Open`, with a check as an early step of the change that needs it.
- An answer that conflicts with a rule: say so and ask, with the rule's option recommended and the exception as the alternative; if the user keeps it, record it in `decisions.md` `## Exceptions`.
- A question the user asks inside an answer gets an explicit answer in the next reply, never resolved silently. A visual direction that mixes options is captured and shown for confirmation before it's recorded.

## Steps

1. Blocks A–D. Steps 2 and 3 come right after D, before block E.
2. New repo: `git init` (commits use the user's own git identity; if `user.name` or `user.email` is missing, ask the user to set it, never set it for them), `chmod +x .setout/hooks/* .setout/*.sh tools/*.sh` (a zip unpacked on Windows loses the bits), `git config core.hooksPath .setout/hooks`. Initial commit on `main` (the only direct commit to `main`): the release's files as unpacked (the owner profile is gitignored and never committed); the draft `docs/` stay uncommitted until the roadmap PR. The skeleton is already in place, so the hook runs before 001: `.gitignore`, `Dockerfile`, `compose.yaml` and `tools/check.sh` (gitleaks only; 001 replaces them with the full stack).
3. Managed files are already in place, hashed in `.setout/setout.lock`.
4. Blocks E–H.
5. Seed files: fill `CLAUDE.md` with the answers (and drop its "Not set up yet" line); mobile apps: the app id (`<prefix>.<app>`) in `decisions.md`; guides or templates the user provides, if any; `docs/` from `.setout/method/formats/`. `.claude/settings.json` is already in place. Release notice from G: `.setout/sync.sh updates on|off`. Design skill from F: give the user its install command (`/plugin install frontend-design@claude-plugins-official` by default); Claude doesn't install plugins.
6. Create the private repo and push over HTTPS, whatever gh's own git protocol is: `gh repo create <owner>/<repo> --private`; the repo variable from block E, before the first push (`gh variable set SETOUT_E2E --body <on-demand|every-pr|local>`); `git remote add origin https://github.com/<owner>/<repo>.git`; repo-local credential helper `git config credential.https://github.com.helper ''` then `git config --add credential.https://github.com.helper '!gh auth git-credential'`; `ALLOW_PUSH_TO_MAIN=1 git push -u origin main` (the initial commit from step 2), with the OK given before block A. This is the only use of `ALLOW_PUSH_TO_MAIN`; the managed `pre-push` hook rejects every other push to `main`.
7. GitHub: delete the default labels and create the method's set (`process.md`, Labels). Protect `main`; if the plan doesn't allow it (private repo without Pro), record that in `decisions.md`: the `pre-push` hook and the rule "never push to `main`" stand in for it.
8. Roadmap PR on branch `000-roadmap`: everything Init wrote after the initial commit (`CLAUDE.md`, `docs/` with every v1 change spec and `roadmap.md`, the release notice setting). It can't be labeled while any `[NEEDS CLARIFICATION]` remains. Tell the user that its `approval` check stays red until the label is added and the PR marked ready; that's expected, not an error. Once labeled, `setout-tracker` sets every v1 change to `approved` in that PR, before the merge. `setout-spec` never moves scope between changes without asking.
9. Change 001 (project setup) on its own branch and PR, through the normal phases (branched from `main` after the roadmap PR merges): Docker, `.gitignore` (the stack's template from `github/gitignore`, plus the skeleton's lines), test framework with one passing test, `tools/check.sh` (lint, format, typecheck, tests, and the skeleton's two gitleaks scans: staged changes and history), `tools/e2e.sh` when the project has critical flows, and `.setout/run-check.sh` passing, a failing check blocking a commit, CI green. Its reviewers review the files, since the diff is the whole project.

## Outputs

`docs/product.md`, `docs/security.md`, `docs/design-system.md` and its images in `docs/design/` (UI only), `docs/decisions.md`, `docs/roadmap.md`, one file per change in `docs/changes/`. The roadmap PR holds every v1 spec: labeling it `spec-approved` approves them all.

