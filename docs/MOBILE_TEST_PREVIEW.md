# AgentSetu mobile test preview

This follow-up adds a distinct test-only Android build. The normal offline preview still has the original restricted manifest and never constructs the provider client. No real provider or account was contacted for implementation/CI.

## Build and installation (owner's later verification)

Use a pristine checkout of pinned OpenPhoneUse commit `de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad` and the AgentSetu PR checkout. From AgentSetu:

```sh
bash scripts/mobiletest/materialize.sh /path/to/pristine/OpenPhoneUse
cd /path/to/pristine/OpenPhoneUse
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is under app/build/outputs/apk/debug. The separate application ID is `io.github.rsssss00123654_web.agentsetu.mobiletest`, display name AgentSetu Mobile Test; it does not replace the offline app or share its settings. CI builds/tests both variants, checks their merged permission/component allowlists, and records checksums without publicly distributing APKs. This is not a release. Do not install untrusted APKs.

## Later mobile acceptance checklist

1. Launch the test APK. Live networking remains opt-in for the Activity session. Tap Enable live AI test and open AI provider settings.
2. For ChatGPT, explicitly sign in with your own authorized account using the browser. Check scope/status, sign-out/reopen, refresh and revocation. Entitlement and dynamic registration support are not asserted. No token copying or account switching automation. For API providers add a trusted exact model/base URL and key, then validate and save. Never enter credentials in chat.
3. Discover models on a configured profile. Confirm a new model is added only by selection and save. Discovery uses current draft settings, not stale settings; credentials are sent only to their configured HTTPS destinations.
4. Return to Real AI chat, select one saved profile, type a harmless short prompt, check consent and send. Observe partial preview if the provider supports streaming, then completed response. Reopen and check saved conversation; send another message. At most three same-profile exchanges are included if the total input fits the bound. Clear local history and verify deletion. This does not delete provider-side records. History is Android Keystore encrypted; partial output and keys are not stored in chat history. Each explicitly approved send reserves one logical call in a separate durable usage journal; no automatic fallback or retry. Observed tokens are not a provider-side hard billing cap. Requests with unknown outcomes are recorded, never silently replayed.
5. Enable notifications (Android 13+ permission). Start a mock project, queue background mock test and go to Home. Do not manually advance while queued. Inspect notifications and return to check the durable workflow state. Verify STOP and approval; Android may delay work and process restart can safely pause/abort an interrupted run. No real AI requests run in WorkManager.
6. Check the normal offline APK still has no live controls, network permission, background worker registration or notifications.

## Boundaries

Project history remains local simulation history. Real AI chat has a separate local completed-exchange history. It is bounded, text-only advisory chat; no Codex CLI, shell, remote write, automated task execution, live multi-provider workflow routing or background real AI execution is activated. Existing planner/reviewer settings and offline fallback/parallel/combined simulation are preserved. Mobile and actual account/provider acceptance remain mandatory, including per-provider network/streaming behavior, lifecycle and notifications. No Google VM or verification required now.
