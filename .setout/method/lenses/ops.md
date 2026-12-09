# Lens: ops

## Applies when
Something deployed or running on a server · background jobs · configuration variables · logs · releases.

## Init
- [!] Where it runs and the budget (deploy target). Drives cost.
- Environments. [local + production; staging only when needed]
- Logs. [structured, no secrets or personal data]
- Error monitoring. [structured logs + health endpoint; a public or multi-user app adds an open-source self-hosted tool reviewed manually (e.g. GlitchTip); never third-party services]
- Releases. [SemVer tags, notes in the GitHub release; `versionCode` on Android]
- Rollback. [redeploy the previous version]
- Backups of server data: where they're stored. [off the server, encrypted]

## Spec
- New configuration variable? [validated at startup; `.env.example` updated]
- Background job? [idempotent, retried, logged]
- What gets logged? [errors with enough context, no personal data]
- Deploy steps? [scripted, no manual steps]
- Can it roll back? [the previous version runs on the new schema: expand first, contract in a later change]
- Monitoring tool in production? [admin-only access, sensitive fields filtered, automatic pruning (such tools can record full requests)]
- [!] New paid service or higher cost?

## AC patterns
- Missing <VARIABLE> → the app doesn't start and names it · test: integration.
- Health endpoint returns 200 when the app is ready · test: integration.
- Running <job> twice doesn't duplicate effects · test: integration.
- The previous version starts against the new schema · test: integration.

## Review
- Configuration validated; no secrets in code, logs or images.
- Scripts use `set -euo pipefail` and check their outputs.
- Written rollback plan when the change complicates it.

## Verify
- Start without a required variable → exits with a clear message.
- `docker compose up` healthy (health endpoint).
- Run the job twice and check the result.

## Escapes
