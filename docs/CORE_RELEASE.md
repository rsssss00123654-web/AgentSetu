# Core distribution and mobile automation review

AgentSetu Core is a genuinely reduced-capability build: it has no registered AccessibilityService, Termux command permission/receiver, notification listener, SMS or screen access. It reuses the existing mobile-test materializer, model settings, authorized direct AI chat, manual project relay and Codex/GitHub host. Live integration remains experimental and owner-verified; the offline mock remains available. The mobile agent screen is not offered in Core. It cannot automatically operate another phone app.

| Distribution | Package ID | Release tag/asset |
|---|---|---|
| Core | `io.github.rsssss00123654_web.agentsetu.core` | `core-v1.0.N`, AgentSetu-Core.apk |
| Existing Mobile Agent | `io.github.rsssss00123654_web.agentsetu.mobileagent` | `v1.0.N`, AgentSetu.apk |

The [core-v1.0.3 experimental test release](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/core-v1.0.3) is published. It is not a production or physical-device acceptance claim.

These are distinct apps with separate private settings and upgrade tracks; Core will not update or import Mobile Agent's private data automatically. Use existing explicit encrypted settings export/import where supported. Both use the existing permanent signing key and certificate verification. Do not rotate credentials, impersonate the upstream package, or disable Play Protect. Owner explicitly dispatches the Core release workflow with publish enabled on main after review. Preview uses an ephemeral CI key; publication requires signed artifact verification, API 34/35/36 emulated install and launch, upgrade within its own tag track, and a separate publish job. It is a prerelease, not a claim of Play Protect clearance. Real ARM64 install through the stock package installer with Play Protect enabled remains a separate acceptance gate.

## Security findings and scope

The existing signed Android package was rejected on an owner device with INSTALL_FAILED_VERIFICATION_FAILURE and a Play Protect sensitive-data warning. SHA-256 and signing cert matched the existing release; x86_64 ADB smoke tests passed. Those tests do not exercise consumer Package Installer or real-time verification, and cannot establish approval. The screenshot does not establish malware or identify an individual permission. Google documents protection against internet-sideloaded apps declaring high-risk permissions.

- Existing mobile agent service is exported for system binding and restricted by BIND_ACCESSIBILITY_SERVICE, with explicit target scope and local STOP. Termux callback receiver is non-exported. Do not weaken native restrictions or claim disability-tool status; general coding automation is not a disability assistance product.
- Core merged-manifest allowlist rejects added receiver/service/activity/provider, unexpected permission, cleartext traffic, backup or wrong package. Only the launcher and system-permission-protected WorkManager job service may be exported. Tests exercise negative fixtures; inspect actual merged release in CI.
- The full experimental agent now adds explicit accessibility data/sharing acknowledgment before opening accessibility settings, automatic relay configuration or starting supervised runs. Existing per-task consent remains required. This is not a completed comprehensive security or provider-policy review.
- Unnecessary phone automation is genuinely unavailable in Core; do not use alternate identifiers or misleading declarations to distribute the same blocked capabilities.

## Device acceptance and appeal preparation

1. On an owner-controlled Android ARM64 phone, with Play Protect enabled, download the exact signed Core artifact and confirm SHA-256 and signer. Use the normal Files/Package Installer; record release SHA, OS/OEM version, install result, error code and whether launch succeeds. Repeat upgrade from previous Core; verify settings migration/backup (do not expose keys).
2. Verify Core has no accessibility service, Termux permission or phone-agent controls; test direct host, provider consent/logout, pause/stop on non-sensitive disposable data. Treat all remote outputs as untrusted.
3. For Mobile Agent, audit actual accessibility behavior, transmitted data, supported provider terms and disclosures before an owner-operated official appeal. Preserve screenshots, source SHA, package name, signer hash, APK checksum, exact warning, purpose and a sanitized functionality demo. Do not upload keys, credentials or private records. Submit accurate scope only and await review; no approval guarantee.
4. Google references: https://support.google.com/work/android/answer/15162069 and https://support.google.com/googleplay/android-developer/answer/10964491 . Do not use a misleading accessibility-tool declaration; Play distribution of autonomous accessibility automation is subject to policy.

No claim of physical-device install, Play approval, live AI success or appeal submission is made by this change.

## Mobile Agent privacy hardening

The full Mobile Agent retains supervised phone control, the explicitly authorized ChatGPT/Codex relay, and the optional fixed Termux wrapper. No package identity, signing key, installer workaround or accessibility-tool classification is changed. The service no longer requests interactive-window enumeration; Android event delivery is narrowed to approved packages while a session runs and to AgentSetu itself when idle. This event filter is defense in depth, not an OS sandbox: active-root package, screen visibility, secure-window and action checks still gate the actual operations. Manual provider prompts omit editable contents; manual COPY cannot copy an editor. Automatic relay still inspects the configured composer locally for exact draft verification and reads the selected conversation response. Known system/security, authenticator and payment apps are denied; this is not an exhaustive classification of all sensitive apps. Revoking the accessibility acknowledgment stops any active local session.

The accessibility service remains declared. Google may therefore continue to block internet-sideloaded Mobile Agent APKs even after these improvements. This is a privacy/safety change, not a mechanism to bypass Play Protect. The separate Core APK is still a non-automation alternative, not a replacement for the Mobile Agent. For the Mobile Agent use the official developer review/appeal process where applicable; do not disable device security. The appeal must accurately describe both supervised and automatic behavior and data destinations. See [appeal preparation](PLAY_PROTECT_REVIEW.md).
