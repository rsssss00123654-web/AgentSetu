# Phase 0 — OpenPhoneUse reuse audit

**Date:** 2026-12-18. **Status:** static inventory and targeted architecture audit completed; readiness gate conditional (local Android build, resolved dependencies and authenticated integration remain open).

## 1. Evidence and scope

- Target AgentSetu main verified at `6aa970d67e2ce47a2da295adf98c43d88c28f4fc`, documentation-only; this change contains reports, not imported application code.
- Checked out public upstream [OpenPhoneUse at de9fb5d](https://github.com/joungminsung/OpenPhoneUse/tree/de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad), full working tree with shallow Git history. Exact commit: `de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad` (2026-12-16 14:36:42 +09:00); Git tree `668c8fa5916920a9b33db121fd27285771a4badc`. No working-tree edits.
- All 680 tracked files were inventoried from Git and read for byte counts. Source files were mechanically scanned for physical/nonblank lines and internal import packages. Key implementation files, manifest, build settings, license, CI and architecture were manually examined. This is not a line-by-line security proof of every class.
- [File-level inventory](docs/audit/source-inventory.tsv) records each exact path, blob SHA, candidate disposition, rationale and package imports. [Reproduction script](docs/audit/inventory.py) reads a local checkout without modifying it. Candidate classifications are an engineering plan, not proof of compatible imports or completed reuse; internal imports omit same-package and dynamic dependencies.
- No credentials, real user data, APK signing keys or upstream code have been copied into AgentSetu. No claims that a new APK builds or works.

### Measured baseline

Counts: physical Kotlin lines include comments and blanks, measured by Python splitlines. No generated/vendor/build output included (only tracked source under main/test); do not interpret as function points.

| Production Kotlin disposition | Files | Physical lines |
|---|---:|---:|
| Retain candidate (minimal/no change expected) | 44 | 4,495 |
| Adapt (identity, lifecycle, scope, dependencies or UI) | 137 | 28,344 |
| Exclude from MVP reachable functionality | 136 | 19,797 |
| **Total** | **317** | **52,636** |

There are 201 Kotlin test files, 28,661 physical lines, and 1,894 lexical `@Test` annotations (not an executed-test count). The test tree also contains one other tracked fixture. All 680 tracked file dispositions: retain candidate 44; adapt 160; exclude from MVP 265; retain test 202; retain notice 2; metadata review 7. Exclusion is a proposed runtime/product scope, not a directive to delete source blindly. Retained lines after implementation and new AgentSetu lines must be remeasured after a verified import; presently zero upstream implementation lines have been imported. No percentage or duration guarantee.

## 2. Reusable components and actual boundaries

Root for Kotlin paths: `app/src/main/java/com/phoneuse/`. See inventory for every source path and dependencies.

| Existing files/classes | Observed role / integration decision |
| --- | --- |
| `app/ModelBackend.kt`, `ModelProviders.kt`, `SettingsStore.kt` | Backend factory exposes `client(options,http): ModelClient`; selected backend built from auth/settings. Retain factory and model selector; freeze provider, account/workspace and spend mode per run. |
| `model/ModelClient.kt`, `ModelTypes.kt`, `OpenAiResponsesClient.kt`, `ClaudeClient.kt`, `ChatCompletionsClient.kt`, `SseParser.kt` | Suspend `next(instructions,input,tools,onTextDelta)` returns ModelTurn. SSE, typed tools, result parsing; OpenAI sets store=false and stream=true, adapts rejected optional fields. Planner/reviewer use zero or narrowly defined tools and schema validation; no phone tools. Enforce total deadline independently (OpenAI streaming client disables total call timeout). |
| `auth/PlanAuth.kt`, `Pkce.kt`, `LoopbackServer.kt`, `LoopbackLogin.kt`, `JwtClaims.kt`, `ApiKeyAuth.kt` | Existing documented SIWC dynamic registration, persistent host ID, PKCE, nonce, state, ID-token checks, refresh mutex, revoke; no need to reimplement. Change agent identity, revalidate entitlement and account/workspace binding; issue fresh registration. Do not use upstream or another app's tokens. |
| `security/SecretBox.kt`, SettingsStore secret methods | AES-256-GCM Android Keystore, non-exportable key; reuse with independent app identity and alias, explicit failure handling, no raw secrets in workflow/event schema. |
| `app/AgentRunner.kt`, `RunSlot.kt`, `AgentLoop.kt`, `AgentPrompt.kt`, `ModelRetry.kt` | Runner resolves model, builds executor and prompt; AgentLoop streams model/tool turns with maxSteps=150 and terminal events. RunSlot synchronizes one in-process token; neither is durable after process death. Reuse only for bounded UI sub-runs. New deterministic coding controller owns task attempts and terminal evidence. |
| `agent/ToolModule.kt`, `ToolRegistry.kt`, `ToolExecutor.kt`, `UserModule.kt`, `ReplyModule.kt` | Registry injects screen, file, memory, phone, routine, messaging, controls, people, connector tools. Executor accepts a registry function, allowing a restricted list. Do not rely on hidden UI or prompt instructions; deny unsafe tool calls at dispatch and recheck identity before action. |
| `agent/DeviceController.kt`, `service/AccessibilityDeviceController.kt`, `AccessibilityTreeReader.kt`, `PhoneUseAccessibilityService.kt`, `IdleWaiter.kt`, `screen/TreeCompressor.kt`, `ScreenBusy.kt`, `agent/ScreenWatch.kt` | Android screen/gesture layer with live target rechecks and capture checks. Existing capability is not evidence that ChatGPT/Codex UI is readable. Reuse only in independently permitted, user-selected relay; allowlist package and conversation, preserve secure-window protection. |
| `risk/RiskGuard.kt`, `agent/RiskJudge.kt`, `PointRisk.kt`, `ConfirmPolicyGate.kt`, `UserGate.kt`, `app/ChatUserGate.kt` | Risk detection combines screen keywords and model declaration. SEND/CHANGE can skip under upstream policy and a narrowly described recoverable delete can skip upstream gate. Coding-specific structured policy must be stricter; never treat model text as permission. |
| `chat/ChatDb.kt`, `ChatDbSchema.kt`, `SqliteChatRepository.kt`, `app/AppGraph.kt`, `usage/UsageStore.kt` | SQLite chat/history, transactions, retention, usage counts. AppGraph initializes broad features. Add one minimal transactional workflow store following patterns; avoid a second general chat DB, add run state/version/idempotency and evidence records. Usage accounting is telemetry, not an enforceable workflow quota. |
| `notify/Notifier.kt`, `NotifyActionReceiver.kt`, `NotifyRoutes.kt`, `ui/theme/`, `ui/chat/`, `ui/settings/` | Existing progress, stop and confirmation UI, Compose styles and settings. Reuse selected presentation components; bind approval to run/attempt/action ID; no stale notification approval. New project/run/approval screens are narrow. |
| `app/src/test/.../agent/FakeDeviceController.kt`, `FakeUserGate.kt`, `AgentLoopTest.kt`, `ToolExecutorTest.kt`, `ScreenSafetyTest.kt`, `auth/PlanAuthTest.kt`, `model/PlanRouteTest.kt`, `OpenAiResponsesClientTest.kt`, `security/CipherCodecTest.kt` | Existing fake devices, mock clients, mocked network and safety tests provide baseline. Add simulated planner/developer/reviewer and crash/duplicate tests. Preserve baseline before pruning tests. |

Existing application uses Android, Kotlin/Compose, coroutines, serialization, OkHttp, DataStore and SQLite. No existing Codex app-server bridge identified in production source: search for Codex/app-server/thread/start/turn/start returned no hits. Do not mistake AgentLoop's phone loop for a coding orchestrator. Upstream has provider support for ChatGPT plan, OpenAI API key, Claude, Grok, Gemini and compatible endpoints; actual entitlement and model availability are untested.

## 3. Licensing and dependencies

Root MIT license copyright 2026 joungminsung; pinned [LICENSE](https://github.com/joungminsung/OpenPhoneUse/blob/de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad/LICENSE) and Git blob b4fc963df9ead64facdeb719ee1823105290267d. Preserve full upstream text and copyright in a separate upstream notice/license upon import, plus AgentSetu's own MIT. Do not replace copyright. Preserve history where feasible, store exact SHA as an upstream reference, never push upstream, separate baseline import from independent modifications. No proprietary branding, upstream promotional art, screenshots, videos or app identity in distributed AgentSetu.

[Dependency inventory](docs/audit/dependencies.md) contains exact declared coordinates from version catalog and preliminary disposition. Upstream AboutLibraries plugin generates runtime notices, `ui/settings/Licenses.kt` parses them; generated resolved notice list not present in clean clone. Full transitive dependency graph, SBOM, POM license and asset provenance review **not verified** until Gradle resolution works. Google Play Services location warrants separate terms review; omit location, maps, widgets, voice and other non-MVP dependencies only after reachability and regression checks. MIT root license does not independently clear third-party assets.

## 4. Toolchain and baseline build

- Gradle wrapper 9.9.4; AGP 9.5.3; Kotlin 2.5.0; Compose BOM 2026.09.00. JDK/source compatibility 17, upstream CI uses Temurin 17. SDK compile 37, target 36, minimum 30. Android application ID and namespace currently com.phoneuse; versionName 0.0.10.
- Local environment JDK 21.0.13.1 only; no Android SDK, adb, sdkmanager or system Gradle discovered. Wrapper SHA256: `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8` (observed, not independently signature-verified).
- Ran upstream CI's command on pristine checkout with isolated Gradle home: `./gradlew testDebugUnitTest lintDebug lintRelease assembleDebug --console=plain`. Exit 1 at Gradle distribution download, java.net.SocketException: Network is unreachable. No compilation, lint result or local unit tests executed. [Actual log](docs/audit/build-attempt.log).
- GitHub Actions reports [CI run 49727858819](https://github.com/joungminsung/OpenPhoneUse/actions/runs/49727858819) completed successfully on exact pinned SHA; its build job reports the combined unit tests, lint and debug build step succeeded. This is upstream evidence, not a local result or AgentSetu build.
- Reproduce on supported Linux/PC or CI with JDK17, Android platform 37, build tools and verified Gradle wrapper/dependency repositories. Run above command; capture JUnit XML totals, lint and APK checksum. Resolve dependencies, generate AboutLibraries/SBOM, and check merged manifest. Do not downgrade versions or weaken TLS just to pass.

## 5. Security and implementation readiness

| Priority | Observation (source or configuration) | Required response |
|---|---|---|
| P0 | Manifest includes broad storage, location, audio, calendar, alarm, device-state permissions; accessibility config requests all events, content, gestures and screenshots; exported voice/widget/notification components. | Direct mode requires no accessibility. Restrict reachable tool registry, feature initialization and exported components; remove unrelated permissions after import. Verify merged manifest and install on device. |
| P0 | `AppGraph` initializes broad phone notification/memory/connectors; `ToolRegistry` exposes noncoding modules; prompts alone cannot prevent action. | Separate coding-mode composition and hard allowlist; tests must show denied tools cannot be dispatched, including unknown/dynamic tools. |
| P0 | Upstream confirmation design can skip approved send/change or single recoverable deletion; keyword risk/AI hints are not repository policy. | Structured action scope (repo, branch, workspace, approval actor, expiry, action digest); AND coding and upstream gates; deny when ambiguous. No auto-main merge, release, deployment or sensitive credentials. |
| P0 | No persistent coding workflow, receipts or remote reconciliation found. RunSlot is process-local and chat history is not a queue. | Persist intent before send, receipt after submit, compare-and-swap transitions, one active run; on crash or ambiguous send pause/reconcile, never blindly retry. |
| P0 | ChatGPT plan auth uses upstream agent name and app ID; `AccessibilityTreeReader.OWN_PACKAGE` is hardcoded com.phoneuse; release signing path refers to upstream. | Rebrand independently; search all IDs, resources, links, OAuth/UA, notification and provider authorities; use own new registration/keystore, never read upstream signing configuration. |
| P1 | `OpenAiResponsesClient` streams without total timeout, retries optional fields; model lists not entitlement checks. | Deadline and cancellation around model call, record verified terminal state, handle 401/429 without fallback into paid/unapproved route, reserve usage budget before every attempt. |
| P1 | Network config HTTPS by default with local/emulator exceptions; compatible endpoints can vary. | No public cleartext host bridge; no raw app-server port exposed. Restrict approved host, authenticate channel, protect request/result data and tokens; independent review before remote bridge. |
| P1 | SecretBox protects credential storage; chat SQLite/history and debug evidence may contain sensitive project/account data. | Keep secrets out of event payloads, redact logs/export, define retention and wipe; verify crypto/store error paths; do not claim whole DB encryption. |
| P1 | Upstream assets and transitive dependency notices not yet audited; assets include upstream identity. | Replace own branding; audit notices, package provenance, distribution obligations and vulnerability scan after resolution. |
| P1 | No Android instrumented test directory in checkout; no live device available. | Add instrumented/replay tests, verify Android 11+ install, permissions and real selected UI if route B pursued. |

These are product adaptation risks and verification requirements, not claims of exploitable vulnerabilities in upstream.

## 6. Integration choice and proof

[Capability matrix and official documentation](docs/audit/integration-capabilities.md). Route A (direct planner/reviewer using ModelClient plus Codex app-server on supported trusted host) is preferred, conditional on actual entitlement and host integration. Isolated local stdio handshake succeeded on Codex CLI 0.172.0-alpha.2, but no authenticated request, thread/turn, code change, live approval or token refresh was attempted. Android support not established. Manual bridge and mock adapters are safe fallbacks. Existing ChatGPT conversation relay (Route B) is deferred until service permission, accessibility readability, account/conversation binding and complete terminal response can be independently demonstrated.

## 7. Smallest implementation plan (after owner reviews gate)

1. On separate branch, import pinned baseline with original license/history as feasible; independently verify pristine build and test. Preserve all existing reports.
2. Rebrand app identity, own assets and auth registration. Restrict coding mode composition/permissions first. Keep baseline tests and validate intentional removals.
3. Add minimal `coding/WorkflowModels.kt`, `WorkflowStore.kt`, `CodingBridge.kt`, `CodingOrchestrator.kt`, `CodingApprovalPolicy.kt`, `EvidenceValidator.kt`. Adapt existing model/auth, notify, Compose. New project/run/approval screens only.
4. Model state: Created -> Planning -> AwaitingApproval/ReadyToSubmit -> Submitting -> Running -> Collecting -> Reviewing -> Accepted/NeedsCorrection/Paused/Stopped/Failed. Every state transition transactional with expected version; unique workflow/task/attempt keys and immutable event record. A receipt, not the last model message, establishes remote identity. Unknown completion is distinct from success.
5. Implement mock/manual bridges and tests first: one normal task; rejection/correction; pause/stop; process restart; stale approval; duplicate submit; endpoint loss; budget exhaustion; failed/tests-not-run evidence; scope violation.
6. Validate supported-host app-server with a disposable repository and explicit authorization: initialize, thread/start, turn/start, review streamed results, terminal status, approval/cancel and resume. Capture commit/diff/test evidence separately; no automatic merge. Only then design minimal Android access to host. Keep provider key and process local; no new mandatory backend.
7. Phase 3 hardening and Phase 4 APK/CI/release gates as defined in BLUEPRINT. No feature source or release created by Phase 0.

**Gate:** static reuse audit and documented integration protocol feasibility PASS; pristine local build/dependency and Android device tests BLOCKED; real authorized SIWC + Codex task/refresh/approval NOT TESTED; overall phase is **conditional, not release-ready**. Next task: reproduce pristine baseline on JDK17/SDK37 host, audit resolved dependencies and perform one explicitly authorized disposable-project integration proof. No claims of finished app.

