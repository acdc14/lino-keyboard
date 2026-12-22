# <Project>

Not set up yet: run Init (`.setout/method/init.md`). Init fills this file and removes this line.

<one-line goal>

Setout method (managed copy, never edit here; changes go upstream): @.setout/method/rules/core.md
Managed files (the check fails if edited): listed in `.setout/setout.lock`. Usage: `.setout/README.md`.

- Product: `docs/product.md` · status and plan: `docs/roadmap.md` · changes: `docs/changes/`
- Lenses: `.setout/method/lenses/` · formats: `.setout/method/formats/`
- Stack: <language/framework/db + versions>
- License: <license>
- Merge: <manual | auto> · method: <merge | squash | rebase> (`process.md`, Merge)
- Design (UI projects): `docs/design-system.md` · visual reference: `docs/design/`
- Check (pre-commit and CI), from the host: `.setout/run-check.sh` (runs `tools/check.sh` in the container)
- Release: `docs/release.md` (written with the first release) · order and rules: `.setout/method/rules/release.md`
- Run: `docker compose run --rm app <cmd>`
  - test: `<cmd>` · lint: `<cmd>` · typecheck: `<cmd>` · build: `<cmd>`

## Project-specific conventions
<only what differs from or adds to the shared rules; they win over the owner's personal preferences (core.md, Personal vs project)>
