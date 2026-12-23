# Process: changes, approvals, agents

## Phases per change

Spec ✋ → Build → Verify → Review → Close → ✋ merge.

1. **Spec:** the `setout-spec` agent writes `docs/changes/NNN-name.md` (format in `../formats/change.md`); the main session commits it on the change's branch and opens its draft PR with its labels (Labels). The user approves with the `spec-approved` label. Several specs can go together in a specs PR (Approvals).
2. **Build:** two short steps before any code, in the main session:
   - **Is the spec still right?** Check it against the living specs it touches, `decisions.md` and what merged since it was approved. Write the outcome in Result (`- Spec recheck:`). If something approved has to change, it goes to the owner (Owner hand-off).
   - **Plan:** fill the change file's Plan, keeping any `Pending from` line (Close). It needs no approval, but an important decision it brings up is asked (`core.md`, Ambiguity).

   Then it builds on the change's branch until the tests and the check pass.
3. **Verify:** run the real product (Playwright, curl, emulator) per each triggered lens's Verify section; when the E2E doesn't run in CI on every PR, a change that touches a critical flow runs `tools/e2e.sh` here; text evidence goes in Result, media in `.evidence/NNN/` (gitignored). Before handing captures to a reviewer, check they are newer than the last code commit.
4. **Review:** UI changes with new screens first get the design skill's reviewer, if it has one (`ui-ux.md`). With the security lens, the main session runs `/security-review` on the diff and writes its line in Result, which that lens's reviewer checks. Then one `setout-reviewer` per triggered lens, in parallel, and testing always, after the others (it breaks code on purpose): its prompt names the 1–2 logic ACs to break, or says there are none. Once it returns, the main session checks `git status` is clean, restores any file it left changed, and checks it broke only the named ACs; any extra break goes in Result as out of scope. Each reviewer returns one line and the main session writes them into Result. FAIL → fix → review again, up to the fix cap. When fixes made in Review change code, repeat the part of Verify they affect, on every device or system it covered, or write in Result what wasn't repeated and why.
5. **Close:** before marking the PR ready, the `setout-tracker` closes the change in the same PR: applies the delta to `docs/specs/`, archives the change file and deletes its row from the roadmap (that makes it done, true once merged). Nothing is left for after the merge, except publishing a release (`release.md`) and what Result leaves pending: before archiving, the main session copies each pending item to the Plan of the change that will do it, `- Pending from <NNN>: <what>` (not a spec edit: it keeps its approval), or to the roadmap's Ideas if none fits. An AC whose test is the `e2e` workflow needs it to run on this PR: add the label `e2e` before marking it ready (`SETOUT_E2E` on-demand). If neither it nor its local run (`setout-local-ci`, or `SETOUT_E2E` `local`) happens, the AC is pending, and the PR body gives the real reason. Then the PR body is rewritten from the change file (what changed, Verify and review lines from Result), with nothing left as pending that Result shows as done; the same before any hand-off that asks the owner to look at the PR. In the PR (body and comments), manual evidence is only mentioned as ready to review, with no local paths; the session gives the owner the full path. Check that a change with visible changes has `visual-review`. Then mark the PR ready, which starts CI (it doesn't run on drafts), and wait for it: it starts from empty dependency volumes and catches what local caches hide. Tell the owner the PR is ready only once CI is green on its last commit (only exception: CI that can't start, the `setout-local-ci` skill); red → fix and push.
6. **Merge:** the user merges, unless the project chose auto-merge at Init (its `CLAUDE.md`, Merge): then the main session runs `.setout/merge.sh <PR> <method>` once CI is green, without asking again, which merges only when nothing waits on the owner (no `needs-owner`, `visual-ok` when it has `visual-review`, every check passed, and with the label `e2e`, or in a release change, the E2E too, not skipped). The roadmap PR, specs PRs and Setout updates are always the user's merge. `.evidence/NNN/` is deleted only after the user confirms the visual review (with auto-merge, the `visual-ok` label).

Fix cap: every fix loop (failing tests or check in Build, a failed Verify, a reviewer FAIL, red CI) stops after 3 fix attempts that leave the same failure. Then the main session hands the change to the owner (Owner hand-off), with what fails and what was tried, and stops work on it.

Roadmap status updates ride along with the change's next commit; a commit of their own only when nothing else is pending. Reordering the roadmap is the same; the reason goes in `decisions.md` only when it's worth keeping.

## Approvals

GitHub doesn't let a PR's author approve it, so approvals are signals:

- Spec = label `spec-approved` on the PR. The user adds it, or approves the spec in a session: Claude then adds it without asking again, and records it in the Result of each change approved, `- Approved: in session, <date>`, with no PR comment. The approval must be explicit and about that spec; a yes to something else doesn't count, and when in doubt Claude asks. Never on its own.
- The label goes on before any code is pushed: when the PR is opened, if the spec is already approved by then. Otherwise the `approval` check fails once the PR is ready, until it's added.
- At session start, Claude checks the open PRs with `spec-approved` whose changes aren't `approved` in `roadmap.md` yet (labeled on GitHub without telling the session) and brings their statuses up to date in those PRs.
- Final = the user's merge. Claude never merges, except through `.setout/merge.sh` in a project with auto-merge (Merge): there the final approvals are `spec-approved` and, for UI changes, `visual-ok`.
- CI enforces it, when the PR opens and from the moment it's ready (not on a draft, which can't be merged): the `approval` workflow fails a PR that changes anything outside `docs/` unless it has `spec-approved` or its change (branch `<NNN>-…`) is already `approved` or later on the base branch (`docs/roadmap.md`, or archived), as the roadmap PR leaves every v1 change. Setout update PRs (label `sync`) are exempt. Whatever the labels, it also fails a change whose number another change already uses: renumber the newer one.
- A spec edited after approval loses the label and needs it again. Only Goal, Out of scope, requirements and the meaning of an AC count as edits; status, Plan, Result and an AC's `test:` target don't.
- Except an edit that only applies a decision the owner made after approval (an answer to a hand-off, a review remark): it keeps the label when Result cites it, `- Owner decision: <what> · <where: PR comment link, or session and date>`. An edit Claude initiates, or one that widens Goal or narrows Out of scope beyond what the owner decided, still needs the label again.
- The roadmap status `approved` is set in the PR that carries the label: the change's own PR, or, for all its changes at once and before its merge, Init's roadmap PR or a specs PR. If that PR loses the label, its changes go back to `needs-approval`.
- Specs PR: the specs of several changes on one branch `specs-<topic>`, docs only, with their roadmap rows in the order to build them; useful before running the queue. One `spec-approved` label approves them all, so it can't be labeled while any `[NEEDS CLARIFICATION]` remains, and the user merges it before any of them is built.
- Each change approved through the roadmap PR or a specs PR is then built on its own branch and PR, and needs only the merge of that PR.
- CONCERNS never block; they are listed in the PR.

## Labels

Labels help the user filter PRs and see what needs them. Status stays in `roadmap.md`, size in the spec, type in the PR title.

| Label | Set by | Meaning |
|---|---|---|
| `spec-approved` | the user (or Claude once the user approves the spec in a session) | the spec is approved (Approvals) |
| `visual-review` | main session | the change alters what the user sees (new screens or visible changes, not internal UI fixes): they check the captures before merging. Set when the PR opens if the spec has visible changes; Verify adds it if they came up later |
| `visual-ok` | the user only | the captures are checked; with auto-merge, it lets a `visual-review` PR merge |
| `needs-owner` | main session | the PR waits on a user answer or decision (Owner hand-off); the user removes it once answered |
| `security`, `ui`, `data`, `performance`, `ops` | main session | lenses triggered by the change (its Lenses line); set when the PR opens |
| `sync` | main session | Setout update PR (`.setout/sync.sh apply`) |
| `e2e` | main session or the user | run the E2E in CI on this PR (projects with `SETOUT_E2E` on-demand, the default; always on the release PR) |

Every PR opens as a draft, with the labels it needs in the same `gh pr create --draft --label …`. One that turns out to be needed later is added with `gh api` (Workflow), while the PR is still a draft when possible: on a ready PR each label is one more CI run. The unattended queue skips a change whose PR has `needs-owner` and leaves it in its summary.

## Owner hand-off

When a change can't go on without the owner (fix cap, a new design decision, a FAIL only the user can waive, a question that comes up after approval), the main session:

1. Adds `needs-owner` to the PR.
2. Adds to the change's Result `- Needs owner: <question or decision> · <options, recommended first> · <what was tried>` (committed and pushed), and posts the same text as a PR comment (GitHub notifies the owner).
3. Stops work on the change; in an interactive session it also asks there.

The owner answers in the PR and removes the label, or answers in the session and the main session removes it. The next session or queue run reads the answer, marks the Result line answered, and continues from the change's state; a spec edit that only applies the answer keeps `spec-approved` (Approvals).

Applying an existing rule, token or contract (e.g. a minimum target size) is done and reported; a new visual decision goes to the owner.

## Escaped defects

When work finds a discrepancy with an earlier change, it gets classified (the main session may classify an obvious bug; anything else goes to `setout-spec`):

| Type | Example | Approval |
|---|---|---|
| Bug | spec says min 12, code accepts 8 | a short change: Goal, the AC it restores and its regression test, no new requirements; its PR needs `spec-approved` like any other |
| Spec gap | no password policy was ever defined | correction spec with a recommended answer, `needs-approval` |
| Requirement change | the user wants something else | new spec, user decides |

Only changes that depend on it are blocked. Every escape proposes one line for the matching lens's Escapes section, upstream.

## Agents

- Main session: orchestrates, plans, builds, runs Verify and writes the review lines into Result. It never approves its own work or adds `visual-ok`, and merges only through `.setout/merge.sh`, with auto-merge.
- `setout-spec`, `setout-reviewer` and `setout-tracker`: each one's description says when to use it. A reviewer never fixes code or reviews what it wrote.

Subagents report back when they finish: wait for the notification, never poll. Reviewers run locally and read captures from the paths the prompt gives them.

## Sessions

- Nothing stays local: a change in progress is a pushed branch + draft PR with its progress in Result. The open PR is the lock, so local and cloud sessions can alternate.
- `Verify: local` changes: a session without the needed hardware (e.g. cloud) builds and tests them, pushes, and leaves them in `verify` for a local session.
- Long jobs: check free resources before starting, and leave resumable state if they can be interrupted.
- Interrupted run (usage limit, error): the next session or queue run first checks the state (branch, PR, check, Result) and continues from there; it never redoes finished steps.

## Method updates

- Managed files (`.setout/` except `profile.md`, the agents, the skills, the CI workflows) are listed with their hashes in `.setout/setout.lock` and replaced on update. Seed files (`CLAUDE.md`, `.claude/settings.json`, `.setout/profile.md`, `docs/`, Dockerfile, compose, `tools/check.sh`) belong to the project: updates never touch them and only print the upstream changes as suggestions.
- At session start, once 001 is done, if no spec in `docs/changes/`, archive included, is titled `Maintenance review YYYY-MM` (or the older `Dependency review YYYY-MM`) for the current month (`grep -rlE "^# [0-9]+ (Maintenance|Dependency) review YYYY-MM" docs/changes`), `setout-spec` adds it with the next NNN (`code.md`, Dependencies). Not in the month the roadmap PR merged: a new project's dependencies are current.
- Updating or rolling back: the `setout-update` skill.

## Upstream

The shared rules, lenses, formats and agents are a managed copy: never edited in the project (the check fails). A generic improvement becomes a PR to the Setout repo, neutral wording, no project names; if needed now, a temporary note in the project's `CLAUDE.md` marked `TODO(upstream #N)`.
