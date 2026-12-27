# Upstream pin and attribution

AgentSetu reuses pinned Android infrastructure in a reproducible offline overlay from [OpenPhoneUse](https://github.com/joungminsung/OpenPhoneUse).

- Exact pinned commit: [de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad](https://github.com/joungminsung/OpenPhoneUse/commit/de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad)
- Commit author timestamp: 2026-12-16 14:36:42 +09:00
- Tree: `668c8fa5916920a9b33db121fd27285771a4badc`
- Upstream version: 0.0.10 (versionCode 10), from app/build.gradle.kts.
- License: MIT, Copyright (c) 2026 joungminsung; [pinned LICENSE](https://github.com/joungminsung/OpenPhoneUse/blob/de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad/LICENSE), blob `b4fc963df9ead64facdeb719ee1823105290267d`.
- Full 680-file upstream snapshot inventoried. The exact 592 build-required files (app/, Gradle wrapper/catalog and root build/license files) are vendored under `vendor/openphoneuse/` from this pin; build subtree Git SHA-1 `b35b65ceef4e45d49ee158990a6109dc06945445`. Unrelated upstream docs/bench/workflows are not vendored. The build source is verified and copied into a disposable working directory before the AgentSetu overlay is applied. See [offline build](docs/PHASE1_OFFLINE.md).
- Upstream CI [successful on pinned SHA](https://github.com/joungminsung/OpenPhoneUse/actions/runs/49727858819). Local build blocked before compile by Gradle distribution connectivity; local Android SDK absent. AgentSetu CI verified untouched baseline in run 50340414122 and initial offline overlay in run 50341046305.
- Read [REUSE_AUDIT.md](REUSE_AUDIT.md) and its evidence before implementation.

## Import protocol

1. Fetch exact commit in separate clean checkout; verify SHA and original license. Pin/upstream remote read-only (no upstream writes).
2. Preserve history where feasible or document snapshot import; use a dedicated baseline branch and commit before modifying.
3. Preserve original MIT permission/copyright notice, third-party notices and dependency/asset attribution. Keep AgentSetu's own license; review resolved dependency licenses and provenance before distribution.
4. Run pristine build/test/lint; complete unresolved gate. Never import upstream credentials, personal state or signing keys.
5. Retain namespace initially if beneficial but use unique app ID, independent brand, icons, OAuth registration and signing. Recheck hardcoded package identifiers.
6. Limit functionality to coding mode, verify tool allowlist and merged manifest before removing unrelated files; maintain upstream security fixes.
