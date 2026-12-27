# Phase 4 — offline release preflight and acceptance gates

Phase 0 baseline and Phase 1 offline preview passed CI. Experimental host/model integration code exists, but repository evidence does not establish a verified end-to-end live coding loop. Signed Mobile Agent and Core test releases have been published; physical-device and live integration acceptance remain open.

## Automated checks

- Existing Android CI builds the checked-in pinned Android source and variant overlay, runs all JVM regression tests, lint and merged manifest checks.
- Resolve the debug, release and debug-unit-test dependency configurations using the existing Phase 0 inventory Gradle task; compare exact coordinates/configurations to the audited pin and fail on drift. Report any coordinates without recorded license metadata (the baseline currently has a test-only Hamcrest metadata gap). This is a drift gate, not vulnerability/asset/legal clearance.
- The separate Phase 4 preflight checks committed source blobs for common credential patterns, key file names, unexpected symlinks and oversized files. It prints rule names and paths, never matched credentials. It does not scan Git history, all binary contents, dependencies or every possible secret type; run a dedicated audited scanner and review before distribution.
- Record APK filename, size, source commit and SHA-256 in the CI evidence artifact. This is a debug build, not a release-approved or device-tested APK. PR builds use the GitHub merge-ref SHA. No APK is published or uploaded by this workflow; only test/metadata evidence.
- The fixture verifier now checks a bounded snapshot of all regular .git metadata before accepting the single expected fixture file. It invokes no Git commands after simulated execution. This is quiescent disposable-fixture evidence, not concurrent untrusted-host isolation or arbitrary repository test verification.
- Local Python test command: `python3 -m unittest discover -s scripts/phase2 -v` (78 tests), `python3 -m unittest discover -s scripts/phase4 -v` (14 tests) and `python3 -m unittest discover -s scripts/phase1 -v` (offline summary fixtures; no Gradle reports needed). The latter checks the report gate, not actual Android execution; the CI Android job still requires real JUnit reports.

## Owner-operated device smoke check (not run by CI)

Build from the checked-in pinned source and overlay as documented in [Phase 1](PHASE1_OFFLINE.md). On a fresh disposable Android 11+ emulator or authorized test phone, install platform-tools and the SDK build-tools. Choose the exact device serial. The script refuses to replace an existing AgentSetu installation.

```sh
bash scripts/phase4/device_smoke.sh --owner-authorized-disposable-device SERIAL /absolute/path/app-debug.apk
```

Record Android version, APK digest and actual result. Confirm launch, project creation, manual approval/deny, stale approval, pause/resume, STOP, app restart/recovery, scope/limits, no network or accessibility permission, screen lock/reboot behavior and no unexpected data access. Test at least one physical device if available. Do not treat the smoke script's launch as completed manual acceptance.

## Physical ARM64 acceptance of signed artifacts

After an owner-approved signed test candidate is published, manually install the exact APK through the stock Android Package Installer with Play Protect enabled. Do not disable security or overwrite private app data. On a trusted machine with Android platform/build tools and USB debugging explicitly authorized, run:

```sh
python3 scripts/phase4/device_acceptance.py --owner-authorized-device SERIAL \
  --variant mobileagent --apk AgentSetu.apk --cert-sha256 EXPECTED_CERT_SHA256 \
  --source-commit EXACT_SOURCE_COMMIT --record acceptance.json
```

Use `--variant core` with the distinct Core APK. The script checks the candidate signer against the independently supplied fingerprint, rejects emulators and non-ARM64 devices, and compares the actual installed base APK checksum to the candidate. It does not install, grant permissions, change Play Protect, open a provider session or collect account logs. The owner must exercise and truthfully attest each listed behavior; a failure or NOT_RUN produces INCOMPLETE. The resulting record distinguishes observed device facts from owner-attested outcomes and does not establish final security clearance. Keep it private or share only sanitized evidence.

## Signing and eventual release

Do not sign, upload a GitHub release or distribute the APK until the owner authorizes it and the release gate is passed. Use the project's own protected signing key (outside source and CI logs); follow the pinned Android Gradle release configuration only on a trusted machine. Verify a candidate signed APK using Android SDK `aapt` and `apksigner`, with the expected certificate fingerprint obtained independently from the trusted key:

```sh
bash scripts/phase4/verify_signed_apk.sh /absolute/path/app-release.apk EXPECTED_CERT_SHA256 EXACT_SOURCE_COMMIT
```

The supplied commit is an owner assertion, not cryptographic proof of provenance. Retain verified build/test/manifest and dependency reports, signed APK checksum and certificate evidence; approve version/tag and release notes before any upload. Never commit a keystore or password. No signing material has been requested.

## Release blockers

1. Actual authorized app-specific authentication and renewal; verify host/CLI/native sandbox/approval behavior.
2. Verify the existing experimental HTTPS/Bearer host transport, app-specific session identity/renewal and the real task/one correction/resume flow end to end; independent test/diff evidence and durable checkpoint must be demonstrated. Fixture or mock success alone does not satisfy this gate.
3. Actual native permission routing and provider-enforced spend/usage controls where supported. Do not activate real writes before sandbox and account verification.
4. Physical-device acceptance, signing approval for each new release, complete dependency/asset licensing, vulnerability checks and final security review. Dormant upstream features and dependencies remain in the overlay; review/prune them before distribution.
5. Phase 5 is optional after working MVP, not part of this release preflight.

See [privacy and usage](PRIVACY_AND_USAGE.md) for the current preview's behavior. No aspect of the preflight waives the deferred gates.
