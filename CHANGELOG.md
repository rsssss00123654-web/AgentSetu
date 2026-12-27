# Changelog

## Unreleased

- Replace obsolete feature-branch-only workflow triggers with PR path filters and include transitive materializer dependencies.
- Rename the production provider probe `ProviderHealth` and update references.
- Make the Phase 1 JUnit summary importable, cover the gate with offline fixtures, and run those fixtures independently in CI. Keep missing, failed and incomplete actual Android test reports fail-closed.
- Reconcile repository and release documentation with published experimental APKs and five provider routing modes.

- Vendor the pinned Android build subtree and verify its Git tree hash before local/CI materialization; no separate source checkout needed.
- Use owner-paired expiring HTTPS host sessions, explicit renewal/revocation and approved paths for manual/automatic coding; no automatic permission escalation.
- Recheck Android native permission state for mobile and Termux relay dispatch; add separate physical ARM64 acceptance recorder. Actual owner-device/provider acceptance still open.

## Published experimental prereleases

All entries below are existing GitHub prereleases, not production releases. The published assets include `BUILD.txt` and `SHA256SUMS.txt`; live provider/host/permission acceptance and physical-device security acceptance remain separate gates.

### [v1.0.16](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/v1.0.16) — 2026-12-21

- Signed Mobile Agent experimental test APK: `AgentSetu.apk`.
- Source: `756beadecb92f7bf45560ad1719754e46331efa9`.
- Release CI passed signing/certificate verification and emulated clean install, launch and signed update on APIs 34/35/36.
- Includes Mobile Agent privacy and accessibility session-scope hardening (PR #21).

### [v1.0.14](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/v1.0.14) — 2026-12-20

- Signed Mobile Agent experimental test APK: `AgentSetu.apk`.
- Source: `bc94be7b273e93c4748971b64b85b2d97f2d0910`.
- Includes VM-optional execution routes and bounded experimental coding runner (PR #20).

### [core-v1.0.3](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/core-v1.0.3) — 2026-12-20

- Signed reduced-permission Core test APK (no registered Android AccessibilityService or Termux command service): `AgentSetu-Core.apk`.
- Source: `6226e805567aed4c29200fa8f1e244c584dce19c`.
- Separate package and upgrade track (PR #19).

### [v1.0.8](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/v1.0.8) — 2026-12-19

- Signed Mobile Agent experimental test APK: `AgentSetu.apk`.
- Source: `752154dac19e2e550280a9dcfb55c6910821ae4f`.

### [v1.0.3](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/v1.0.3) — 2026-12-19

- Signed Mobile Agent experimental test APK: `AgentSetu.apk`.
- Source: `ef0d13825846efc2f94ce83773d36c88ece3eeb6`.

## Earlier development milestones (not assigned to a release tag)

- Establish project documentation, roadmap, MIT licensing, contribution/security guidelines and upstream attribution.
- Pin OpenPhoneUse; add file-level reuse audit, build blocker log, dependency inventory and isolated App Server handshake evidence.
- Verify pinned upstream build, lint and regression tests in CI; add the independent offline mock workflow, scoped policy, durable evidence, coroutine controller and bounded operation/time limits.
- Add gated model/App Server adapters, fixture-only scope and evidence checks, one-time approvals, durable STOP and observed usage limits.
- Add Phase 4 offline preflight, dependency drift and source credential checks, APK digest evidence, and device/signature scripts.
- Add encrypted providers, role routing and Single/Fallback/Smart Auto/Parallel/Combined advisory routing; mock paths remain available.
- Prepare gated sign-in/model discovery, durable provider reservations, scoped local reads, safe retry, project history, streaming and background preparation.
- Add experimental direct advisory, GitHub Actions, HTTPS Codex host, Mobile relay/Termux, Smart selection and Codex Cloud handoff routes. Live end-to-end acceptance remains open.
