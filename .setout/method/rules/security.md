# Security

## Per project

- Threat model in `docs/security.md`: assets, attackers, trust boundaries, and a personal data inventory (what, why, retention). Written at setup; updated when the scope changes.
- A change that triggers the security lens (`../lenses/security.md`, Applies when) has a **Security** bullet list, and the main session runs `/security-review` before its reviewers (`process.md`, Review).
- Before the first public release: `SECURITY.md` with a private way to report vulnerabilities.

## Secrets

- Never in the repo, logs, change files, PRs, error messages or the app binary. `.env` is gitignored, with a committed `.env.example`.
- The check command runs `gitleaks` (pinned binary verified with a checksum) on the staged changes and the history.
- A leaked secret is compromised: rotate it first, then add the fingerprint gitleaks prints to `.gitleaksignore` (history is never rewritten).

## Code

- Validate external input at trust boundaries with a schema (allowlists, not blocklists).
- Queries are parameterized only; never build SQL or shell commands from strings.
- Encode output for its context; never render user data as HTML (`v-html`, `innerHTML`).
- Uploads: size and type limits, checked on the server.
- Crypto: standard or platform libraries only, never custom. AES-GCM for encryption, Argon2id for passwords and key derivation, a CSPRNG for randomness.
- Logs never contain secrets, tokens or personal data.

## Backend and web

- Deny by default. Authorization is checked on the server for every request; multi-tenant projects scope it to the tenant and every resource has a cross-tenant access test.
- With accounts: passwords hashed with Argon2id; session cookies `HttpOnly`, `Secure`, `SameSite`; rate limits and generic error messages on auth endpoints. Email-based flows (recovery, verification) only when the project has email.
- Headers: CSP, HSTS, `X-Content-Type-Options: nosniff`, `frame-ancestors`. CORS allowlist; CSRF protection when auth uses cookies.
- No stack traces in responses. GraphQL: depth and complexity limits, introspection off in production.
- Audit log for security-relevant actions (login, permission and data changes) when there are several users or roles.

## Mobile

- Minimal permissions, requested in context with an explanation.
- TLS only (no cleartext traffic). Keys in Keystore/Keychain.
- Sensitive data excluded from system backups.
- Release builds minified (R8), not debuggable, no debug tooling.

## Privacy

Baseline: the privacy laws chosen at Init (`docs/product.md`). Claude flags legal questions; it never gives legal sign-off.

- Collect only the personal data a feature needs, and record it in the data inventory.
- Encrypted in transit and, when sensitive, at rest. Backups too.
- Users can export and delete their data (in a SaaS, through the company admin where it applies). Accepted risks go in `docs/security.md`, approved by the user.
- Retention defined per data type; expired data is deleted by a job. Content the user creates is kept until the user deletes it.
- No analytics or telemetry by default. If ever added: opt-in, documented, in the inventory.
- Privacy notice before the first public release (and the Google Play data safety form).
- Fixtures, seeds and dev databases use fake data, never real personal data.
