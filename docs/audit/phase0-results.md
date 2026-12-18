# Phase 0 baseline verification results — 2026-12-18

The owner elected to postpone Google Cloud VM and live account verification. Offline Phase 1 may proceed with fake bridges only; neither live provider eligibility nor an Android device run is claimed.

## Build and test evidence

[AgentSetu CI run 50336701059](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/50336701059), verified pinned upstream de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad on JDK 17, platform 37.0. Both Gradle invocations returned 0. The pristine baseline build, lintDebug, lintRelease, unit tests and assembleDebug succeeded. Artifact ID 17245596010 is [available on the run](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/50336701059); selected machine-readable evidence is preserved below.

- JUnit: 196 report files, 1,894 tests, 0 failures, 0 errors, 1 skipped (1,893 passed).
- Resolved debug/release/test dependency union: 180 unique modules.
- Debug APK SHA-256: 2c4a0442edee7a711b699ae4e5d9d6e9ddbd0ca382cdf1a06a60ff3520a5da26. This is upstream APK evidence only, not an AgentSetu release.
- See [status](evidence/status.txt), [summary](evidence/summary.json), [environment](evidence/environment.txt), [checksum](evidence/apk-checksums.txt), [resolved graph inventory](evidence/resolved-dependencies.tsv) and [POM license inventory](evidence/pom-license-inventory.json).

## License metadata review

171 of 180 unique modules had explicit POM license declarations; 9 did not. Cross-check against the generated AboutLibraries release data resolved metadata for 8 of the 9 (seven Apache-2.0, one MIT). The remaining hamcrest-core 1.3 is a test dependency and absent from release notices; its POM/license remains independently unverified here. See [cross-check](evidence/missing-pom-crosscheck.json).

Four Google Play Services modules declare the Android SDK license rather than an OSS license; they must not be treated as MIT. The release AboutLibraries notices list 128 libraries and four license identifiers (Apache-2.0, MIT, BSD-3-Clause, Android SDK License). Some license texts are links only. Preserve required notices, review exact artifact/asset provenance, ensure applicable distribution terms, and remove unrelated features/dependencies before any release. No full legal clearance or CVE scan is claimed.

## Gate decisions

- Pristine upstream build and test: PASS (CI).
- Dependency graph and license metadata inventory: PASS; full distribution/asset and vulnerability verification OPEN.
- Offline Codex initialize: PASS; thread/start sandbox failed locally, no inference run.
- Google Cloud VM / authenticated Codex / application-specific SIWC: DEFERRED by owner.
- Android device acceptance: OPEN.
- Phase 1 offline-only mock core may proceed without live account or network permissions. Do not assume the live path works; no production APK distribution.
