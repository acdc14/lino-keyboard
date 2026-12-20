# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 001 | Project setup | – | S | draft |

## v1.0 (release)
001–NNN

## Ideas
- <short-name>: <one line> (from NNN)

<!--
The only place with status: draft → needs-approval → approved → building → verify → review → done, plus `blocked: NNN`.
approved = the change's PR, or the roadmap or specs PR that contains it, has the `spec-approved` label; done = set in the change's PR before it's ready, true once the user merges.
Ideas have no number until promoted (the `setout-spec` agent assigns the next NNN and adds it to the table as draft); discarding one deletes the line.
The table's order is the build order: the queue takes the first approved change whose dependencies are done.
NNN is a number padded with zeros to 3 digits (007, 042), longer from 1000 on; compare them as numbers, never as text (1000 comes after 999).
Next free NNN: after `git fetch`, 1 + the highest number in the roadmap and `docs/changes/` (archive included) on `origin/main` and in the branches of every PR, open or closed (`gh pr list --state all --json headRefName`), and in the change files of open specs PRs (`specs-…`: their branch has no number; `gh pr diff <PR> --name-only`). A draft PR's spec isn't on main until it merges, and its number is still taken; never reuse one. The `approval` check fails a PR whose number another change already uses.
-->
