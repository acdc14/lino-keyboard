# Core rules (all projects)

Project `CLAUDE.md` files add only what is specific to that project: stack, commands, conventions. Don't repeat these rules there.

Main rule: specify before assuming. Known best practices are recommendations; important decisions must be written down in the rules, the spec or the plan.

`main` in these rules and in the agents means the project's default branch: the `branch` line of `.setout/setout.lock`, or `main` without one (`.setout/sync.sh branch <name>` sets it).

## Topics

- Changes, approvals, agents: @process.md
- Docker, Git, checks: @workflow.md
- Code: @code.md
- Security: @security.md

Read before the matching work (not loaded by default):

- Any UI work (screens, UX, languages, themes, brand): `ui-ux.md`
- Releasing a version, store, first release: `release.md`, then the project's `docs/release.md`

Owner defaults (GitHub owner, app id prefix, host environment, default languages and privacy laws) come from the owner profile, `.setout/profile.md`: local, never committed, used by Init. The values a project uses are recorded in its docs (`product.md`, `decisions.md`). Brand and logos are asked at Init, never assumed.

A rule can be waived for a project only by the user: recorded in `docs/decisions.md` `## Exceptions` (rule, reason, date). That file holds only what applies today: a replaced decision or exception moves to `docs/decisions-archive.md` (`../formats/decisions.md`).

Personal vs project: the owner's personal preferences govern only their machine, the chat and their identity. Anything in the repo or shared is a project rule (`CLAUDE.md` conventions, `decisions.md`). For shared things, project > method > personal. When a project overrides a personal preference, say so once (e.g. "your preference X doesn't apply here: the project defines Y, decisions.md, date"); changing it is a normal change.

## Principles

- Small, focused changes. No edits outside the change's scope without saying why.
- Reuse what exists before creating something new. Avoid overengineering.
- No unnecessary dependencies.
- Simple but scalable structure: easy to extend without rework, no complexity before it's needed.
- Keep compatibility where it's required.
- Projects are independent: none references another's code, paths or changes. A client may reference only its API contract (schema version, endpoint).
- No machine-specific paths (home dirs, drive letters, local folders outside the repo) in shared artifacts: change files, commits, PRs, repo files (project `CLAUDE.md` included). Use repo-relative paths. Local locations go in Claude memory (secrets, backups, personal docs) or in a gitignored `.env` when tools need them.

## Brevity

Commits, PRs, change files, code comments and documentation are concise. Say what's needed, nothing more. Code, comments, docs, commits and change files preferably in English; a project states another language only when the user asks. The chat language is the user's choice.

- Commits: one-line subject. Add a body only to explain a non-obvious why.
- PRs: what changed and how to verify it, in a few bullets.
- Code comments: only for intent or non-obvious behavior, never to restate the code.
- Docs: short sections and lists. No filler, no repeating what the code already says.
- Project docs live only in the repo. Personal notes outside it never copy them: copies fall behind on every change.

## Ambiguity

Ask before implementing when a decision affects architecture, public API, persistence, security, cost, compatibility, UX, existing data or contracts between systems.

When several reasonable options exist: list them, explain the differences briefly, recommend one, and wait for confirmation if the decision is significant.

## Autonomy

- **Automatic:** read and search files, run tests/lint/typecheck/build in the container, inspect git, edit files within the change's scope, commit, amend or rebase unpushed commits on the change's own branch, push the change's branch and open or update its PR.
- **Ask first:** add dependencies (tooling too, even in gitignored folders; tools the method pins, like the osv-scanner and Playwright images, are pre-approved), change critical config or infrastructure, delete important files, change public APIs, run data migrations, create tags or releases, add the `spec-approved` label (already answered when the user approves that spec in the session: `process.md`, Approvals).
- **Never:** push to `main`, merge (except auto-merge through `.setout/merge.sh`, `process.md`), force-push, `git reset --hard`, delete branches you didn't create, rewrite pushed history, install on the host, commit secrets.
- **Plans:** run the whole approved plan without stopping between steps. Stop only when a step needs something that requires approval or a decision the plan doesn't cover.
- **Settings:** Claude may edit the project's `.claude/settings.json`; changes to `permissions` or `hooks` go through a PR the user reviews.

## Agents

- Work inline by default. Spawn subagents only for broad searches across many files or independent work that can run in parallel.
- Subagents run at medium effort unless the task needs deep reasoning.
- A delegated prompt names the on-demand rule files (Topics) that apply.

## Done

A change is done when the project's check command passes, its Result is filled in and the change closed in its PR (Process, Close), anything that needs a manual check has been listed, and the user merged its PR.

## Rules vs. spec vs. plan

- **Rules** (these files): how software is developed.
- **Spec** (`docs/changes/NNN-name.md`, applied to `docs/specs/` when done): what changes and its acceptance criteria.
- **Plan** (the change file's Plan): files, components, tests, risks, order.
- **Status:** only in `docs/roadmap.md`, which holds the changes not done yet; done = the spec is in `docs/changes/archive/`. To know where things stand, run `.setout/status.sh` (or `.setout/status.sh <NNN>`).
- **History:** archived change files, `docs/decisions-archive.md`, PRs and commits referencing them. It only grows: search it by number or word, never read it whole.
