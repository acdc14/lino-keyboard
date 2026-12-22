---
name: setout-update
description: Updates a project to another Setout release, or rolls it back. Use when the user asks to update, upgrade, sync or roll back Setout, or has unpacked a new Setout release.
---
# Update Setout

- Updating: the user unpacks the new release anywhere; on branch `sync-vX.Y.Z`, `.setout/sync.sh apply <folder>` and a PR `chore: update Setout vX.Y.Z` with label `sync`, its CHANGELOG notes and the seed suggestions. A migration step that the new check needs (the notes say so) goes in the same PR. No spec or number: it needs only the user's merge. An older release rolls back the same way. The unattended queue may prepare it when the user has unpacked it.
- In 0.x, a minor release may break things and ships migration notes, applied as a normal change unless they say otherwise.
