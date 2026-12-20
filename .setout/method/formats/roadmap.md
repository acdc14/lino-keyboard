# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 001 | Project setup | – | S | draft |

## Ideas
- <short-name>: <one line> (from NNN)

<!--
Only what isn't done: one row per change, each with its spec in `docs/changes/`. Closing a change deletes its row and archives its spec: that is what done means. `.setout/status.sh` shows the state, `.setout/status.sh <NNN>` one change's; the check fails when rows and specs don't agree.
The only place with status: draft → needs-approval → approved → building → verify → review, plus `blocked: NNN`.
No lists of changes per version: a version's changes are in its tag, its GitHub release and its release change.
approved = the change's PR, or the roadmap or specs PR that contains it, has the `spec-approved` label.
Ideas have no number until promoted (the `setout-spec` agent assigns the next NNN and adds it to the table as draft); discarding one deletes the line.
The table's order is the build order: the queue takes the first approved change whose dependencies are done.
NNN is a number padded with zeros to 3 digits (007, 042), longer from 1000 on; compare them as numbers, never as text (1000 comes after 999).
Next free NNN: after `git fetch`, 1 + the highest number in the roadmap and `docs/changes/` (archive included) on `origin/main` and in the branches of every PR, open or closed (`gh pr list --state all --json headRefName`), and in the change files of open specs PRs (`specs-…`: their branch has no number; `gh pr diff <PR> --name-only`). A draft PR's spec isn't on main until it merges, and its number is still taken; never reuse one. The `approval` check fails a PR whose number another change already uses.
-->
