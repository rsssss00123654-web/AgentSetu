# Phase 4 — offline release preflight and acceptance gates

Phase 0 baseline and Phase 1 offline preview passed CI. Experimental host/model integration code exists, but repository evidence does not establish a verified end-to-end live coding loop. Signed Mobile Agent and Core test releases have been published; physical-device and live integration acceptance remain open.

## Automated checks

- Existing Android CI builds the checked-in pinned Android source and variant overlay, runs all JVM regression tests, lint and merged manifest checks.
- Resolve the debug, release and debug-unit-test dependency configurations using the existing Phase 0 inventory Gradle task; compare exact coordinates/configurations against the audited pin with the explicitly planned osmdroid 6.1.20 and four Google Play Services coordinate removals, five Glance and one core-remoteviews coordinate removals, one downloadable Google Fonts coordinate removal, and Jackson/OpenTelemetry version upgrades, and fail on any other drift. Report any coordinates without recorded license metadata (the baseline has a test-only Hamcrest direct-POM metadata gap; [Maven Central](https://central.sonatype.com/artifact/org.hamcrest/hamcrest-core/1.3) records New BSD License for exact version 1.3 via parent metadata). This is a drift gate, not vulnerability/asset/legal clearance.
- The separate Phase 4 preflight checks committed source blobs for common credential patterns, key file names, unexpected symlinks and oversized files. It prints rule names and paths, never matched credentials. It does not scan Git history, all binary contents, dependencies or every possible secret type; run a dedicated audited scanner and review before distribution.
- Record APK filename, size, source commit and SHA-256 in the CI evidence artifact. This is a debug build, not a release-approved or device-tested APK. PR builds use the GitHub merge-ref SHA. No APK is published or uploaded by this workflow; only test/metadata evidence.
- The fixture verifier now checks a bounded snapshot of all regular .git metadata before accepting the single expected fixture file. It invokes no Git commands after simulated execution. This is quiescent disposable-fixture evidence, not concurrent untrusted-host isolation or arbitrary repository test verification.
- Local Python test command: `python3 -m unittest discover -s scripts/phase2 -v` (78 tests), `python3 -m unittest discover -s scripts/phase4 -v` (33 tests) and `python3 -m unittest discover -s scripts/phase1 -v` (offline summary fixtures; no Gradle reports needed). The latter checks the report gate, not actual Android execution; the CI Android job still requires real JUnit reports.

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
  --source-commit EXACT_SOURCE_COMMIT --build-info BUILD.txt --checksums SHA256SUMS.txt \
  --blocked-relay-ui-dump fixture-ui.xml --relay-ui-locale hi --record acceptance.json
```

Use `--variant core` with the distinct Core APK and omit the relay UI dump and locale arguments. Schema 4 requires matching signed CI metadata and, for Mobile Agent, a clean owner-supplied blocked-Start/visible-STOP observation in addition to all owner attestations before returning OWNER_ATTESTED_PASS. Missing evidence remains INCOMPLETE; the supplied UI tree is not cryptographically tied to the device. The script checks the candidate signer against the independently supplied fingerprint, rejects emulators and non-ARM64 devices, and compares the actual installed base APK checksum to the candidate. It does not install, grant permissions, change Play Protect, open a provider session or collect account logs. The owner must exercise and truthfully attest each listed behavior; a failure or NOT_RUN produces INCOMPLETE. The resulting record distinguishes observed device facts from owner-attested outcomes and does not establish final security clearance. Keep it private or share only sanitized evidence.

### Read-only relay safety observation

With a separately authorized, already installed Mobile Agent candidate, open
a clean synthetic relay setup (no real goal, credentials, conversations or
provider accounts). Leave activation consent unchecked. Scroll until Start is
visible while STOP remains fixed. On the owner's trusted machine, obtain a
local UI dump only of this non-sensitive fixture. Then verify the exact variant
and the selected language:

```sh
python3 scripts/release/check_execution_ui.py verify-blocked-relay \
  io.github.rsssss00123654_web.agentsetu.mobileagent fixture-ui.xml --locale hi
```

Supported observation locales are `en`, `hi`, `ar`, `ko`. The checker
rejects missing, duplicate, invalid-bounds and wrong-variant controls, checks
disabled ancestors, refuses password surfaces and prints only a fixed result.
Do not upload the raw UI tree; remove the local dump after verification.
This is limited to one supplied UI tree, not proof that STOP cancels remote
work, that permissions are revoked, that a signed candidate was installed or
that authenticated device acceptance passed. Record the exact APK separately
with the device acceptance helper above.

### Local storage and repeatable performance comparison

Execution mode includes a local, on-demand measurement of the app's own
Android-reported app/data/cache storage counters, without requesting usage
access to any other app. Data and cache are not summed. On the same idle
disposable physical device, repeat the existing performance recorder with
`--baseline-record previous.json --confirm-same-device-baseline`. It compares
three-sample medians and APK bytes only after matching variant, package, SDK,
ABI and signer and recomputing the prior median. The owner attests identical
device and conditions; neither this comparison nor local storage counters
demonstrate energy use or safe dependency removal.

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
4. Physical-device acceptance, signing approval for each new release, complete dependency/asset licensing, vulnerability checks and final security review. The generated AgentSetu variants now replace dormant embedded maps with text-only fallbacks and remove osmdroid from Gradle/R8. Place geofencing is unavailable in AgentSetu (all variants remove precise/background location); generated builds also remove Play Services Location and its exact three transitive Play Services modules, replacing the unused registration/receiver with an explicit unavailable routine API. App accessibility features are not changed. The expected graph must be verified in CI. The pinned vendor reference is unchanged. Generated variants additionally omit the unavailable home-screen widget UI, its background brief worker, widget synchronization and the Glance SDK (five Glance coordinates and core-remoteviews). Pure widget regression helpers/tests remain. Independent WorkManager functionality is retained; actual resolved graph and all variant builds must confirm this pruning. Generated variants also use local Android sans-serif and monospace families instead of the dormant upstream downloadable Google Fonts provider, removing the font SDK, its provider certificate resource and any implicit font-provider request. All other dormant upstream features and dependencies remain subject to scope and device review.
5. Phase 5 is optional after working MVP, not part of this release preflight.

See [privacy and usage](PRIVACY_AND_USAGE.md) for the current preview's behavior. No aspect of the preflight waives the deferred gates.

## Public dependency vulnerability advisory scan

Use the actual resolved TSV emitted by the candidate variant's CI/build, not just the historical baseline:

```sh
python3 scripts/phase4/dependency_vulnerabilities.py release-evidence/resolved.tsv \
  --allow-online-osv-query
```

This opt-in query transmits only public Maven coordinates and versions to the [OSV batch API](https://google.github.io/osv.dev/post-v1-querybatch/). It returns advisory IDs and the affected build configurations; incomplete/malformed/paginated-over-limit responses fail closed, and advisory matches return a nonzero exit code. A zero-match result is not security clearance: Google Maven repository coverage, native binaries, other Gradle/SDK configurations, assets and undisclosed issues still need independent review. The Phase 4 CI also queries the historical inventory for triage; a historical finding is expected and not candidate clearance. Phase 1 CI queries the actual resolved candidate inventory, retains the report alongside build evidence even when the scan fails, and fails on findings or incomplete results. The [historical CI scan](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52057467312/job/160962495850) queried 180 unique Maven coordinates and returned 17 advisory IDs across 3 coordinates: jackson-core 2.19.4 (4), jackson-databind 2.19.4 (12), and opentelemetry-api 1.62.0 (1). This is historical evidence, not the current candidate result.

The historical `jackson-databind:2.19.4` is in the affected range of [GHSA-cxp5-3px4-pw24](https://github.com/advisories/GHSA-cxp5-3px4-pw24) and [GHSA-wv8q-qhhj-9h54](https://github.com/advisories/GHSA-wv8q-qhhj-9h54). Candidate builds request the [Jackson 2.21.10 LTS BOM](https://github.com/FasterXML/jackson/wiki/Jackson-Release-2.21) to align the SDK's transitive Jackson dependencies; the upstream BOM uses annotations 2.21. The drift gate permits only these explicit exact replacements; the actual build and online scan must confirm the upgrade, and new-version license metadata still requires verification. The [OpenTelemetry upstream advisory GHSA-ccrj-gw8r-854m](https://github.com/open-telemetry/opentelemetry-java/security/advisories/GHSA-ccrj-gw8r-854m) identifies 1.67.0 as the patched version. The generated build aligns API, common and context at 1.67.0 with exact drift checks. No claim is made that every advisory is addressed until actual candidate scan and build are obtained. The historical inventory contains 180 unique modules, 173 in release runtime; the direct-POM Hamcrest 1.3 gap is test-only and Maven Central reports inherited New BSD License. This is recorded metadata, not legal clearance or a change to the audited baseline.


## Current dependency license evidence

Phase 1 CI collects exact-version direct and literal-parent POM license declarations from the resolved Gradle cache, with SHA-256 digests for each descriptor, and retains generated AboutLibraries JSON when present. It explicitly lists missing, conflicting and unresolved metadata, including release-runtime coordinates. No network request or credentials are used by this collector. The report does not treat POM declarations as license-text or distribution approval. The historical audit remains unchanged; release artifact notices and asset provenance still require review. The four Google Play Services coordinates are deliberately removed rather than treating their Android SDK licenses as open-source licenses.


## Build tool dependency audit

Phase 1 separately inventories the actual resolved root Gradle buildscript
classpath (the four Android build plugins are declared there), records
exact cached POM metadata and queries OSV with a distinct build-plugin scope.
The build tool report is not an APK runtime dependency report and a finding
must not be dismissed because it is build-only. The [actual 56481f7 report](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52059268162/artifacts/17956186564) covers 124 build coordinates with eight OSV advisory IDs across six coordinates; the generated build now requests the patched versions documented in [build-plugin remediation](audit/build-plugin-remediation.md). No final clearance is asserted until the new CI completes.

The same report contained exact or inherited POM license declarations for all 169 app coordinates, and 122/124 build coordinates. The two missing build-only declarations were AboutLibraries 15.3.0's implementation and Android plugin marker. The official [plugin portal](https://plugins.gradle.org/plugin/com.mikepenz.aboutlibraries.plugin.android/15.3.0) identifies the project, and the [exact source commit](https://github.com/mikepenz/AboutLibraries/tree/3f28e8115d0a52cbb089830d5e2812ab00106db7) at tag 15.3.0 contains its [Apache-2.0 license](https://github.com/mikepenz/AboutLibraries/blob/3f28e8115d0a52cbb089830d5e2812ab00106db7/LICENSE) (Git blob 044086cc30f1d9005ff8fab311cdfbe24269dfba) and [plugin definitions](https://github.com/mikepenz/AboutLibraries/blob/3f28e8115d0a52cbb089830d5e2812ab00106db7/plugin-build/plugin/build.gradle.kts). The collector records these as source cross-checks only for the exact observed POM SHA-256 values and NO_LICENSE_DECLARATION status; it never fills the missing POM fields artificially. Any additional unreviewed build-only gap, changed POM or version fails the build-plugin metadata gate. OSV runs separately even if licensing fails. This is metadata provenance, not proof of artifact licensing or legal clearance. Gradle itself and SDK binaries still
need separate review. The generated wrapper is fingerprinted against the
official Gradle 9.9.4 checksums before execution; a fresh ZIP download must match
its published SHA-256. Gradle artifact checksum verification metadata must be
independently reviewed before enabling it; do not treat blindly bootstrapped
checksums as trusted.

## Verified intermediate candidate and packaged release notices

[Phase 1 CI on 3cd6fd1](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52057956531/job/160964155545) passed JVM tests (2,018 discovered, 0 failures/errors, one skipped; 121 AgentSetu offline cases), lint, debug assembly, manifest policy and the exact dependency drift gate. Its actual candidate queried 175 Maven coordinates, with no OSV matches, and the downloaded evidence artifact showed 175/175 exact/inherited POM license declarations (zero missing). The debug generated AboutLibraries file listed 123 libraries with three license text records, no missing IDs or texts. These facts apply only to that intermediate revision, before further pruning and new release gates. They are not final security clearance.

The generated AgentSetu launcher now exposes both original MIT copyright/license texts, third-party attribution and build-generated library license text offline. CI checks exact emitted notice bytes in the APK even if resource paths are optimized. Stable and Core unsigned candidate jobs also resolve and compare their actual dependencies, collect current POM licenses, check for missing release-runtime declarations, query runtime and root buildscript OSV, and verify the packaged notices before staging a candidate for any owner-approved signing. Evidence is retained even on failure. Metadata and notice completeness checks do not constitute legal clearance or prove all actual packaged artifacts/assets are licensed.

### Candidate 0c30adf and transitive version correction

The [actual Phase 1 evidence](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52090990672/artifacts/17967919508) reports 2,026 JVM tests (zero failures/errors, one skipped; 129 AgentSetu offline cases), 168 app coordinates with complete POM metadata, and 125 root buildscript coordinates (all POM-reviewed, including the two exact AboutLibraries source cross-checks). OSV reported no matches in either inventory. Stable and Core built unsigned APKs and verified packaged notices, but release dependency gates failed because removing Google Fonts lowered AndroidX Core/Core-KTX from 1.19.0 to 1.18.0. Phase 1's dependency compare pipeline incorrectly hid this nonzero exit under `tee`. Generated builds now explicitly preserve the audited 1.19.0 versions, and preview CI propagates the dependency comparison exit. The exact drift gate has not been relaxed. New candidate CI is required. No physical-device acceptance, security clearance or publication is implied.
