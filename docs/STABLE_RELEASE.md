# Stable AgentSetu distribution (experimental)
 
One permanent install identity: `io.github.rsssss00123654_web.agentsetu.mobileagent`. The app exposes the existing authorized mobile agent, direct chat, provider engine and host features. Offline/test/debug identities remain development-only. This distinct ID avoids overwriting either legacy APK on the owner's phone. They will coexist initially; do not uninstall them until settings have been transferred and checked. The first stable install cannot automatically import Android-protected storage from old packages, and old debug builds without the backup screen cannot export through this new feature. Reconfigure those manually; keep the old apps until verified. Subsequent releases use this same package and certificate.

## Owner-controlled permanent signing key (once only)

Never send the key or passwords to chat or commit them, and never generate a new key for each build. On a trusted private workstation with JDK, outside any Git checkout, run:

    keytool -genkeypair -keystore agentsetu-release.p12 -storetype PKCS12 -alias agentsetu -keyalg RSA -keysize 3072 -validity 10000

Choose a strong unique password and protect the file with restrictive permissions. Keep two encrypted offline copies and the passwords in a password manager. Export the public certificate fingerprint with:

    keytool -list -v -keystore agentsetu-release.p12 -alias agentsetu

In repository Settings > Environments, create `agentsetu-release`. Restrict deployment branches to protected main and require an appropriate approval reviewer, where the account supports it. Configure environment secrets **AGENTSETU_KEYSTORE_B64** (base64 of this private file), **AGENTSETU_STORE_PASSWORD**, **AGENTSETU_KEY_ALIAS**, **AGENTSETU_KEY_PASSWORD** (PKCS12 generally the same as the store password). Set the environment variable **AGENTSETU_CERT_SHA256** to the certificate SHA-256 independently obtained above. Key and passwords must remain owner-controlled; this branch has no signing material. Do not enable publication until device and security review is complete.

## CI and publishing

The **Stable AgentSetu release** workflow builds an unsigned candidate with the pinned upstream, JVM tests, lintDebug, lintRelease, and release manifest verification. Version code is 10000 + the single stable workflow's GitHub run number, version name 1.0.<run number>. Preserve that workflow's identity; a rerun cannot overwrite an existing release. The unsigned artifact is **not installable**. It is separate from the existing debug artifact workflow.

After review and merge, run the stable workflow manually from main with publish=true. The separate signing job requires the designated environment, verifies the source checksum, stable application ID, version and configured certificate fingerprint, and cleans temporary signing material. It publishes a GitHub **prerelease** with AgentSetu.apk, SHA256SUMS.txt and BUILD.txt. The release is not a claim of production safety. No automatic publish from PRs or feature branches. Signed experimental releases have been published; [v1.0.16](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/v1.0.16) was built from `756beadecb92f7bf45560ad1719754e46331efa9` in [successful release CI](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/50716167810), including certificate verification and API 34/35/36 emulated install and update. This does not establish physical-device installation or live integration acceptance. Use GitHub Releases in the stable app or https://github.com/rsssss00123654-web/AgentSetu/releases to find approved test releases. Verify the downloaded checksum and certificate before installing. Android security permissions still apply; no automatic installation or security bypass.

## Portable backup and restore

In AI provider settings, save settings and open Settings backup / restore. Export to a user-selected file with a password (12–256 characters); keep the password separate. Provider/model IDs, endpoints, three role routes, enable flags, fallback mode and call/token limits are exported. API keys are excluded by default; opt in if necessary. All backups are AES-256-GCM authenticated encrypted with random salts and IVs and PBKDF2-HMAC-SHA256 (600,000 iterations). Do not share a backup with keys publicly. Import reads at most 256 KB, authenticates and validates the entire file, previews destinations, and requires explicit replacement confirmation before writing the existing encrypted store. Wrong passwords, tampering and malformed settings fail closed. Restoring does not send data to providers.

No account sessions, ChatGPT OAuth tokens, host secrets, project/chat history, usage ledgers, active task checkpoints or permissions are transferred. Reauthorize app sessions and permissions manually. Existing same-ID/same-signer updates should retain local data, but actual device upgrade tests remain required. Never uninstall a previous app merely to resolve a signature conflict before backing up or transferring its settings.

## Acceptance for each new candidate

1. Verify exact-CI head; unsigned release compile/lint, tests and manifest.
2. Verify owner-generated key fingerprint, signing and release link on main only.
3. Install on disposable authorized Android 11+ device, import a synthetic settings backup, test no-key and opt-in key paths, verify wrong-password rejection.
4. Upgrade from one signed stable version to a higher version using the same certificate; check persisted data; reject mismatched signer.
5. Actual provider/account/host, permissions, accessibility, security and billing acceptance remain pending. No live account requests, deployment or automatic merge are added by this release setup.
