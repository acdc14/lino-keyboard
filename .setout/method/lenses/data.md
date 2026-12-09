# Lens: data

## Applies when
Persistence (database, local files, cache) · API or schema contracts · migrations · import/export · sync.

## Init
- [!] Where data lives: device only / own server / cloud provider. Drives architecture and cost.
- Engine and ORM. [the stack chosen at Init]
- IDs. [stable (UUIDv7), never file paths or positions]
- Server data backups. [daily, 14 days; restore tested once when set up]
- Contract owner. [the backend publishes the schema; clients generate types from it]

## Spec
- New or changed entity? [fields, required, constraints; validation schema at the boundary]
- Migration? [forward-only, generated and reviewed; tested on seed data]
- [!] Does the change delete or transform existing data? (dropping columns, converting formats)
- API change? [additive; deprecate before removing]
- Local saves? [atomic write (temp + rename), `.bak`, `version` field with migrations, validated on load]
- Growing lists? [pagination]
- Concurrent edits? [optimistic locking with a version; conflict → clear error, nothing overwritten]
- Dates and times? [stored in UTC, shown in local time; date-only values at 12:00]

## AC patterns
- Migration on the seed DB keeps every record and relation · test: integration.
- A previous-version client still works with the new API · test: contract.
- Corrupt save → recovered from `.bak`, user told · test: integration.
- List over one page → paginates without repeating or skipping records · test: integration.
- Two simultaneous edits → the second gets CONFLICT, nothing lost · test: integration.

## Review
- Forward-only, reviewed migrations; no unapproved destructive change.
- Additive API; deprecations marked.
- Transactions around multi-write operations; indexes for new queries.
- Atomic, versioned local saves; references by id.

## Verify
- Run the migration in the container on seed data; compare counts before and after.
- Restart the app and confirm saved data is still there.
- API: a previous-version query against the new server.

## Escapes
