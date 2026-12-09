# Lens: performance

## Applies when
Critical flows · large lists or volumes · startup · animations · heavy computation · new queries · dependencies that grow the app.

## Init
- Targets. [web: LCP < 2.5 s and INP < 200 ms on a mid-range phone; mobile: cold start < 2 s and 60 fps on the reference device; API: p95 < 300 ms]
- Size budget (web). [initial JS < 200 KB compressed]
- Reference data volume for tests. [100× the seed data; a project with a known scale states it at Init]

## Spec
- Touches a critical flow? [must meet the project targets; measured in Verify]
- How much data can it handle? [the reference volume]
- Long lists? [pagination or virtualization]
- Images? [declared size, lazy loading, modern format]
- Heavy work? [off the main thread]
- New queries? [indexed, no N+1]

## AC patterns
- <flow> meets LCP < 2.5 s with throttled network and CPU · test: E2E with a trace.
- A list at the reference volume scrolls without jank · manual: frame measurement.
- <endpoint> p95 < 300 ms at the reference volume · test: load.

## Review
- No N+1; indexes for new filters and sorts.
- Nothing blocks the main thread; no obvious list re-renders.
- Bundle or APK size delta justified.

## Verify
- Web: Playwright trace with throttled network and CPU; LCP and INP measured.
- Android: startup time (`am start -W`) and frames (`dumpsys gfxinfo`) on the emulator.
- API: a version-pinned load tool in a container, at the reference volume.
- Numbers go in Result's Verify line; archived change files keep the trend.

## Escapes
