# Phase 1 — offline preview (first slice)

Owner deferred Google Cloud VM and authenticated verification. This branch is intentionally limited to an offline mock workflow: no actual repository manipulation, AI request, device accessibility, credential access, or network connection. This is not the finished Android application.

## Upstream reuse strategy

A reproducible overlay is committed rather than duplicating 590 upstream build/source files. `scripts/phase1/materialize.sh` requires a clean checkout at the reviewed pinned SHA, then overlays AgentSetu source and changes app identity, launcher, manifest, credential key naming, and upstream identity assertions. Upstream original copyright/license is intact; AgentSetu's license is copied separately. The checkout is disposable; no upstream push. This keeps the exact source available for build, review, and later reuse without a copied history. Future direct import may be considered after owner review.

The Android application starts an independent Compose screen, not PhoneUseApp/AppGraph. It requests no network or accessibility permissions. Explicit manifest removals and a CI merged-manifest allowlist fail closed on package or component changes. Upstream code and dependencies are still compiled, including dormant noncoding classes, so this is a preview only; dependency pruning and licensing/asset review remain required before distribution.

## Implemented

- Independent app ID io.github.rsssss00123654_web.agentsetu, version 0.1.0-dev and original launcher icon.
- Validated project scope (owner/repository, branch, goal), fixed bounded mock task and attempt limits.
- One explicitly advanced deterministic workflow; synthetic receipts and evidence, correction and acceptance, local pause/resume/stop.
- File lock and atomic versioned snapshot with compare-and-swap transition, persisted intent before mock submission, fail-closed unknown submission and explicit restart recovery.
- Minimal project/run screen with mock labeling, progress and recent event history; storage exceptions block writes.
- Unit tests for normal completion, correction limits, pause/resume/stop, stale state, duplicate active workflow, and ambiguous submission. Mock evidence is never real coding evidence.
- CI builds/test all upstream sources and the overlay, checks the merged component and permission allowlist; no APK distribution.

## Local build

In a fresh disposable checkout with JDK 17 and Android 37.0:

```bash
git clone https://github.com/joungminsung/OpenPhoneUse.git baseline
git -C baseline checkout de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad
bash scripts/phase1/materialize.sh baseline
cd baseline
./gradlew testDebugUnitTest assembleDebug --console=plain
```

Do not run materialization on an upstream working copy containing changes. The app retains the upstream internal package namespace during this slice only.

## Limitations / next work

This is not a complete Phase 1 implementation. No live adapters, structured approvals, real evidence validation, cost metering, timeout policy, multi-run history, notification background services, automatic task advancement, or actual Android device acceptance. The current snapshot stores one run (new run replaces previous terminal run) and does not guarantee power-loss durability of the directory entry. The mock bridge is deliberately synchronous and local; live integration requires different receipt and reconciliation semantics. The Android UI is not device-tested. Local environment cannot build the Android app; CI results must be reviewed before claiming success. Pruning and full license/CVE review still open. Phase 2 must remain blocked until owner authorizes real account testing and direct-route proof.
