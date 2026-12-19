# Android release installation gate

The Stable AgentSetu release workflow now checks installation and cold launch on clean x86_64 Android emulators (API 34, 35, 36). The build remains separate from the signing environment.

- Branch/PR and non-publishing dispatches sign with a disposable CI-only key, verify alignment, then test install, launch and reinstall. No production signing credentials are used.
- Publishing dispatches on main sign using the existing permanent environment credentials. The signed candidate is hashed and uploaded as an immutable workflow artifact. The three emulator jobs download that exact file, verify its hash and certificate, and perform a clean install and startup check. If an earlier versioned release exists, they verify its checksum and matching signer, install it, launch it and update to the candidate using adb install -r; first-install time must remain unchanged.
- The publish job is gated on all signed installation jobs, rechecks the artifact checksum and source SHA, and retains existing monotonic tag and main-head guards. Never publish an unsigned APK or bypass a failing test.
- Each emulator job collects install output, crash buffer and PackageManager/ActivityTaskManager diagnostics as CI artifacts. An infrastructure failure blocks publication too.

These are automated smoke tests, not verification on a real POCO/MIUI device. They do not prove OEM installer policy acceptance, ARM device runtime behavior, data migration of existing provider settings, accessibility actions, real AI/provider usage, or deployment. No real account or credentials are configured in emulators. The signed APK is staged in the repository's Actions artifacts before publication; protect repository Actions access appropriately. Keep the permanent key and package identity unchanged.
