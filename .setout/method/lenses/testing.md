# Lens: testing

## Applies when
Always. Sub-areas by what the change touches: logic · data/API · UI · mobile · CLI/scripts · bug fix.

## Init
- Pinned test tools: runner, E2E and captures (official Playwright image as a compose service, from 001 in UI projects), linter. [the chosen stack's standard]
- Check command (lint + format + types + tests + gitleaks), pre-commit hook and minimal CI running it.
- How to run the app for Verify. [`docker compose up app` + seed with generated fake data]
- Reference device or emulator (mobile). [the configured AVD]
- [!] Critical flows that get E2E tests, run by `tools/e2e.sh` (host, `docker compose`).
- E2E in CI. [on demand: label `e2e` on a PR, Run workflow, and always on the release PR; every PR only when the user asks for it; local only when CI can't run it at all] Recorded in `decisions.md` and in the repo variable `SETOUT_E2E` (`every-pr`, `on-demand`, `local`).

## Spec
- Test level per AC? [domain logic → unit; DB or API → integration; critical flow → E2E; visual or motion → manual with evidence]
- ACs that can't be automated? [only visual/feel ones, each with its evidence]
- Error cases? [each happy-path AC has at least one failure AC]
- Test data? [factories or fixtures with fake data, never real data]
- External services? [fakes in unit tests; real container in integration; never a real third party in the check]
- Time or randomness? [injected clock and seed]
- Verify scenario? [from the ACs: Playwright for UI, curl for API, emulator for mobile, real run for CLI]
- Can the development machine run it? [check the hardware limits in `decisions.md`: a Verify that needs what's missing (virtualization for an emulator, a GPU, RAM) is planned in the spec, as `Verify: local (<needs>)` for a machine that has it or as manual steps for the owner, not found at Verify]

Rules without a question:
- Bug fix → regression test that fails on the parent commit and passes after.
- Every AC ends with `· test: <file> "<name>"` or `· manual: <evidence>`.

## AC patterns
- <valid input> → <result> · test: unit.
- <invalid input> → <ERROR_CODE>, no side effects · test: unit.
- <operation> persists and reads back the same after restart · test: integration (real DB in a container).
- <critical flow> end to end at the smallest width · test: E2E.
- Regression of <bug>: <steps> → <correct behavior> · test: fails on the parent commit.

## Review
- Traceability: every AC references a test, and the test exists.
- The test asserts what the AC says, not just that the code runs.
- Spot check on the 1–2 logic ACs the main session names: break the code on purpose, confirm the test fails, revert. No other breaks.
- No fixed sleeps; independent tests; nothing skipped or disabled.
- Right level: no mocks for what integration should cover (e.g. the DB).
- Bug: evidence that the regression test fails on the parent commit.
- Full check passes.
- FAIL when any AC lacks a passing test (or evidence, if manual), including a test that still passes with the code broken. This blocks closing the change.

## Verify (run the real product)
- Start the app with fake seed data.
- Web UI: Playwright walks the AC scenarios; captures at the smallest width, light/dark, each supported language; short video of each new transition.
- API: curl or GraphQL, happy and error cases; compare status and body.
- Mobile: install on the emulator, adb captures, walk the ACs.
- Use the cheapest environment that shows the behavior (unit or browser < emulator < real device). A real device answers one question, whether a failure is an emulator artifact, and takes the owner's time: once answered, go back to the cheapest environment that reproduces it, and use the device again only to confirm the fix.
- A real device the session can reach (same network for wireless debugging, or USB) is driven over adb like the emulator; the owner only pairs it and handles what adb can't (re-enabling after a reboot, feel). When it can't be reached (e.g. the owner works remotely), the owner gets short manual steps, with the reason.
- CLI/scripts: run with real inputs; check outputs and exit codes.
- Result: verified · partial · failed. Say what couldn't be verified instead of assuming.
- Media stays local in a gitignored folder (`.evidence/NNN/`), deleted after the user confirms the visual review; text evidence (commands, output, verdict) goes in the change's Result.

## Escapes
