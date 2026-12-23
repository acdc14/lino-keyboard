# NNN Title · capability · S|M|L

Goal: <one line>
Depends on: <capability/Rn, … | none>
Out of scope: <what this change won't do>
Verify: any | local (<needs: emulator, GPU, hardware…>)

## Requirements
ADDED <capability>/R<n> <requirement>
- AC1 <input or situation> → <expected result> · test: <file> "<test name>"
- AC2 <…> · manual: <evidence to capture>

## Security (when the security lens is triggered)
- <threat or control>

## Mockup (new screen or flow)
<ASCII sketch, or the path of a local HTML page>

## Lenses
security ✓|✗ <note> · ui ✓|✗ · data ✓|✗ · performance ✓|✗ · ops ✓|✗ · testing ✓

## Assumptions
- <lens question> → <default taken>

## Plan (the main session, at the start of Build)
1. <file or component: what changes>
- Tests: <which ACs, where>
- Risks: <…>
- Pending from <NNN>: <what that change left for this one> (only when there is; `process.md`, Close)

## Result
- Approved: in session, <date> (only when the spec was approved in a session, not by the user's own label; `process.md`, Approvals)
- Spec recheck: <date> · still right | <what changed, and who decided it>
- Check: <command> → pass
- Local CI: <commit> · <what ran> → pass · Actions didn't start (<reason>) (only then; the `setout-local-ci` skill)
- Security review: <n findings, resolved | justified> (`/security-review`, when the security lens is triggered)
- Reviews: <lens> PASS|CONCERNS|FAIL|WAIVED <note>
- Verify: <what was run for real and what it showed>
- Manual: <AC> → <evidence; media stays in `.evidence/NNN/`, not committed>
- Needs owner: <question or decision> · <options, recommended first> · <what was tried> (only when handed off; `process.md`, Owner hand-off)

<!--
Rules:
- Delta keywords: ADDED, MODIFIED, REMOVED + capability/Rn. Ids are never reused.
- Every AC ends with `· test: <file> "<name>"` or `· manual: <evidence>`; manual only for visual/feel.
- Open questions inline as [NEEDS CLARIFICATION: …]; none may remain when building starts.
- Size: S a few hours, M about a day, L several days (split an L).
-->
