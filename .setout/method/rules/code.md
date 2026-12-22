# Code

## Principles

- Third-party code and assets: check the license allows the intended use (including commercial) before adding; keep their license files and required attribution in the repo, and show the required notices in the distributed app (credits/about).
- Handle errors explicitly.
- Reuse covers UI too: shared components, composables and styles before one-offs; extract on the second real use, not in advance.
- Local saves: atomic write (temp + rename), keep a `.bak`, a `version` field with migrations, validate on load. Persisted references use stable ids, never file paths.
- Shell scripts fail fast (`set -euo pipefail`) and check that expected outputs exist.
- No magic numbers; colors and styles come from the theme.
- Debug tools and stats only in debug/test builds.
- Lists that can grow large use pagination.

## Design patterns

- Layers: UI → state (store, ViewModel) → domain (pure logic, no framework or IO imports) → data (repositories, API/DB adapters). Dependencies point inward; the domain never imports UI or data code.
- Side effects at the edges: inject clock, randomness, storage and network, so tests use fakes.
- Errors: typed errors or results in the domain; user-facing errors are codes, translated in the UI. Never swallow an error; one place maps errors to what the UI shows.
- Structure: folders by feature once an app has 3+ features; small files with one responsibility; composition over inheritance.
- Names follow the domain's language; when the domain is complex, `docs/glossary.md` defines the terms.
- Config is validated at startup; the app fails fast with a clear message.
- No commented-out code. A `TODO` names its change or idea: `TODO(012)`.
- Contracts: API changes are additive; deprecate before removing (GraphQL `@deprecated`, OpenAPI `deprecated`). DB migrations are forward-only, generated and reviewed.
- Decisions: `docs/decisions.md` in every project (date, decision, why).

## Tests

- Every project has automated tests from day one. Every feature and fix ships with tests; bug fixes include a regression test. No coverage percentage target: each change's acceptance criteria define the required tests.
- Tests wait for conditions (with a timeout), never fixed sleeps. A flaky test is a bug.
- Unit tests for the domain, integration tests for data and API, a few UI/E2E tests for critical flows.
- Web E2E: Playwright, run from the official pinned image (`mcr.microsoft.com/playwright:vX.Y.Z-<distro>`) as a compose service. UI projects have the service from 001, for captures; the E2E tests come with the first critical flow.
- Speed without losing coverage: while working, run only the tests for the changed area (the hook runs the full check); tests are independent so the runner can parallelize them, enabled where the stack supports it; dependency and build caches (npm, Gradle) persist in Docker volumes.
- When the check gets slow, fix the slowest tests from the runner's timing report. Never skip or drop tests to save time.

## Debugging

- A complex bug that isn't specific to this project (platform, framework or OS behavior: insets, lifecycle, rendering…) is researched before trying fixes: official docs and issue trackers, and how open-source projects of the same kind solved it. Prefer permissive licenses (MIT, Apache-2.0, BSD); code is copied only under a license compatible with the project's (Principles). Time-boxed, about 30 min.
- Then propose the fix the research supports, with its sources in Result, and apply it. Only if nothing fits, reproduce and try fixes locally (fix cap, `process.md`).

## Multi-client projects

- A client on a different stack (e.g. a native app for a web SaaS) is its own project: repo, roadmap, check, releases.
- The backend owns the API contract (GraphQL schema or OpenAPI document) and publishes it with each release; clients generate their types from it.

## Dependencies

- Before adding one: active maintenance, license (Principles above), known vulnerabilities, and size. Ask first (Autonomy).
- Lockfiles are committed (Gradle: dependency locking).
- Monthly `Maintenance review YYYY-MM` change per active project, created at the month's first session (`process.md`, Method updates), in order: `osv-scanner` (pinned) for vulnerabilities; patch and minor updates; deprecation warnings from the build, the tools and the platform, fixed or listed with the version that removes them; and `.setout/sync.sh check --now`, whose newer release is only reported (it's adopted through its own sync PR). Each major update gets its own change.
- A critical vulnerability in a used code path is fixed right away, outside the monthly review.
