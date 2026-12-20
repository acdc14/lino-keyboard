# Release

How this project publishes a version, in order. Rules: `.setout/method/rules/release.md`.

- Version: <the file that holds it> · <when major, minor and patch go up>
- Published to: <GitHub release, store, registry, server>
- Needs: <signing key, accounts, hardware; where their values are kept, never the values>

## Before the merge
1. <raise the version in …>
2. <notes: where, what they cover>
3. <docs, README, images to refresh>
4. <build: command> → <what it leaves and where>
5. <try it: what, on what; also updating from the previous version>
6. E2E: <label `e2e` | local: command>
7. Owner: <what only the owner can check>

## After the merge, with the owner's OK
1. <publish: command>
2. <check what was published: download, checksum, install>

## If it goes wrong
<how users go back, or why they can't; the fix is a new version>

<!--
Short: link to the project's scripts and specs, don't repeat them. Nothing that belongs to one version.
-->
