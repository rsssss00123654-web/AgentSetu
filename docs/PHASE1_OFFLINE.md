# Phase 1 — offline workflow core

Google Cloud VM and authenticated verification are deferred by the owner. This is an offline mock application, not a working Codex integration. No actual repository manipulation, AI requests, device accessibility, credential access or network connection.

## Upstream reuse

The complete pinned Android build subtree is vendored under `vendor/openphoneuse/`. A local verifier hashes every Git tree entry and rejects tampered content, modes, or nonregular entries before copying to a new build directory. Materialization overlays AgentSetu source and changes app identity, launcher, manifest, credential key naming and upstream identity assertions. Upstream copyright/license remains intact; AgentSetu's license is copied separately. The generated checkout is disposable; no upstream push. A pristine external checkout at the historical exact pin remains supported for baseline audit.

The independent Compose launcher does not initialize PhoneUseApp/AppGraph. It requests no network or accessibility permissions. Explicit manifest removals and a CI merged-manifest allowlist fail closed on unexpected permissions or components. Dormant upstream code/dependencies still compile; pruning and full dependency/asset/security review are required before distribution.

## Gate checklist

| Phase 1 requirement | Implementation |
|---|---|
| Pinned reuse and identity | reproducible upstream overlay, distinct package and icon, notices |
| Reduced permissions | restricted manifest + automated merged-manifest check |
| Workflow model and state store | durable single active run, versioned compare-and-swap, receipts, intent and synthetic checkpoints |
| Coroutine controller | serialized foreground calls; file/bridge operations off the UI thread |
| Fake bridges | distinct deterministic planner, developer and reviewer; structured proposal and review |
| Scope and policy | exact repository/branch/run/task binding, deny all non-simulation actions |
| Limits | task, attempt, duration and operation ceilings; persisted charges before calls; no paid fallback |
| Project/run UI | editable scope and limits, progress, checkpoint and recent history, explicit advance/pause/resume/stop |
| Regression and offline tests | 9 original overlay cases + 9 additional policy/coroutine/evidence/limit cases, upstream suite, lint, debug build, merged manifest, JUnit totals and APK checksum in CI |

Review CI on the exact PR head before treating the gate as passed. The first slice (PR #3) passed run 50341046305, including build and manifest checks. This follow-up's CI is independent.

## Build

In a fresh disposable checkout with JDK 17 / Android 37.0:

```bash
bash scripts/build_android.sh offline baseline
# Or choose mobiletest or mobileagent instead of offline and a fresh build directory.
# The generated Gradle project contains app/ and gradlew.
```

Run the report-gate fixtures without the Android toolchain (from the AgentSetu repository root):

```bash
python3 -m unittest discover -s scripts/phase1 -v
```

These synthetic XML fixtures test the report validator. To verify actual Gradle test results after building, run from the AgentSetu root:

```bash
python3 scripts/phase1/test_summary.py baseline/app/build/test-results/testDebugUnitTest
```

Missing reports, incomplete executed suites or failed tests remain a hard failure. Fixtures do not substitute for real reports.

Do not materialize over a changed upstream working copy, the vendored source, or an existing generated checkout. Gradle distribution, Android SDK and dependencies may still need downloading; self-contained source does not mean an offline dependency cache. Internal upstream package namespace is retained for reuse. The app does not distribute APKs in CI.

## Boundaries

Every result and checkpoint is synthetic, not evidence of a real coding action. Operation budget counts mock invocations/reservations, not tokens or currency. Deadline is checked at phase boundaries; it is not a live transport timeout. Wall-clock rollback detected relative to start blocks advancement. Unknown submit is blocked rather than resent. Collection errors require explicit resume. Exhausted limits terminate the mock run; start another run explicitly. Runs are foreground and manually advanced, not background services. The snapshot keeps current run and up to 500 events, replacing a terminal run when another starts. Schema 2 is intentionally incompatible with earlier unreleased mock snapshots: older state fails closed and is not silently overwritten. No live approval, real authentication, provider spend, polling, remote cancel, device acceptance, complete license clearance or automatic distribution. Phase 2 live evidence is separately gated.

### CI dependency resolution

The pinned upstream Kotlin/Compose version remains 2.5.0. PR #14 had two
Phase 1 jobs fail before compilation because the Compose plugin marker could
not be resolved; the same revision's clean Mobile Test job succeeded.
Both Android CI jobs first run `gradlew help` through the bounded plugin
preflight. Only the exact reviewed Compose marker resolution error is retried
(up to four attempts, refresh dependencies after the first, bounded backoff).
An unrelated configuration failure or persistent missing marker fails closed.
The full unit tests, lint, APK build, manifest check and dependency inventory
remain unchanged and must pass independently. No plugin version, repository,
upstream pin, test, or permission was changed. The retry behavior itself has
four offline fake-Gradle fixture tests in Phase 4 preflight.


Repeated CI Compose plugin marker resolution failures motivated an exact Gradle
`pluginManagement.resolutionStrategy` mapping from the pinned plugin ID/version
2.5.0 to [the official implementation artifact](https://central.sonatype.com/artifact/org.jetbrains.kotlin/compose-compiler-gradle-plugin/2.5.0).
No version or repository is changed, and the narrowly scoped preflight retry still
fails closed when the implementation cannot resolve. This mapping uses the
[documented Gradle plugin resolution mechanism](https://docs.gradle.org/current/userguide/publishing_gradle_plugins.html).


Generated builds verify the pinned 9.9.4 wrapper JAR SHA-256 against
[Gradle's independent release checksum list](https://gradle.org/release-checksums/)
and set the official distribution ZIP SHA-256 in wrapper properties. This
protects fresh downloads; Gradle does not reverify an already unpacked
distribution. Use an isolated trusted Gradle home. The historical vendor tree
remains byte-identical.

Gradle plugin preflight retries only the exact pinned Compose resolution failure, with refreshed dependencies, a fresh daemon process and informational repository diagnostics. Generated settings exclude Kotlin compiler-plugin coordinates from Google Maven while retaining the canonical official Maven Central and Gradle Plugin Portal; no untrusted mirror, version substitution or checksum bypass is used. A failed resolution is not a successful build.
