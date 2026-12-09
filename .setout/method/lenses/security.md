# Lens: security

## Applies when
The change touches any of: auth or sessions · personal data · permissions or tenants · external input (forms, API, files, deep links) · network calls · secrets or crypto · new dependencies · mobile permissions. Each sub-area below is asked only when triggered.

## Init
- Threat model in `docs/security.md`: assets, attackers, trust boundaries.
- [!] Personal data inventory: what, why, retention, who can see it.
- Privacy law baseline: from the owner profile, else ask (flag legal questions, never sign off).
- [!] Auth model: none / own accounts / external provider. [!] Multi-tenant: yes / no.

## Spec

Auth and sessions
- Credential rules? [password 12–128, no composition rules, checked against a breached list]
- Failed attempts? [rate limit per account and IP, generic error message]
- Session lifetime and logout? [idle 30 min, absolute 7 d, logout invalidates server-side]
- Recovery flow? [with email: single-use token, 15 min, doesn't reveal whether the account exists; without email: owner reset from the server]

Permissions and tenants
- Who can do this action, on which data? [owner only, scoped to tenant, checked on the server]
- Forbidden request returns? [404 for other tenants' resources, 403 otherwise]

Input and output
- Which inputs cross a trust boundary? [each gets a schema: allowlist, size limits]
- Where is the data rendered? [encoded for its context, never as HTML]
- Files? [size and type limits checked on the server, stored outside the web root]

Personal data
- [!] New personal data? → purpose and retention in the inventory.
- Exported/deleted with the user's data? [yes]
- In logs, errors or analytics? [never]

Secrets, crypto, network
- New secret? [in `.env`, never in repo, logs or binary; `.env.example` updated]
- Crypto? [platform library only: AES-GCM, Argon2id, CSPRNG]
- New external call? [TLS only, timeout, failure handled, no secrets in URLs]

Dependencies
- [!] New dependency? [maintained, license OK, no known vulnerabilities; the user approves]

Deferred sub-areas (added when a project needs them): payments, user-generated content moderation.

## AC patterns
- Unauthenticated request to <endpoint> → 401, no data.
- User of tenant A requests tenant B's <resource> → 404.
- <N+1> failed logins in <window> → 429; message identical to a wrong password.
- Input over <limit> or outside schema → <ERROR_CODE>, nothing stored.
- <personal field> never appears in logs (test asserts on captured logs).

## Review (Opus)
- Every triggered question has an answer in the change or a decision in docs.
- Every applicable AC pattern exists and has a passing test.
- Server-side authorization on every new route/resolver; cross-tenant test present.
- No secrets, tokens or personal data in code, logs, errors or fixtures.
- Parameterized queries; no shell or SQL built from strings.
- Threat model and data inventory updated when the change alters them.
- Result has the `Security review:` line (the main session runs `/security-review` on the diff; subagents can't); findings resolved or justified.

## Verify
- `gitleaks` (in the check) and `osv-scanner` on lockfiles: official image `ghcr.io/google/osv-scanner` pinned by digest, in Docker (it needs network for its vulnerability database). Pre-approved tooling: run it without asking.
- Web/API: curl the negative ACs against the running container (401, 403/404, 429, oversized input); check security headers on one response.
- Mobile: release build minified and not debuggable.

## Escapes
