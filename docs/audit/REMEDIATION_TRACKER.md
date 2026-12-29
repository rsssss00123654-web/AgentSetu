# Remediation tracker

Base commit 913b93bef07be763702861e72121bc6fc8a6be74. Audit findings are preliminary and each requires independent verification.

Statuses refer to verified evidence. Physical and live claims provided by the owner are recorded as reported until tied to a build and test record.

## AS-01 — High

- Original problem and audit evidence: Automatic API relay में selected null होने पर per-attempt कारण खो जाता है। checkNotNull के बाद service generic blocked message दिखाती है। [A/AutomaticRelayScreen.kt:121](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L121) [A/MobileAgentService.kt:310](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L310)
- Proposed remediation: Redacted diagnostics में role, route, phase, timeout, provider status, usage certainty और safe next action दिखाएँ।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Role-specific diagnostics and executor context shown in direct and automatic paths.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live Planner/Developer diagnosis still open.

## AS-02 — High

- Original problem and audit evidence: Planner/Developer silence के Candidate gates हैं। Empty route UI रोकती है, missing key/low allocation adapter unavailable करती है, missing usage reply को automation से हटा सकती है। Reviewer की route अलग है। [A/MobileTestChat.kt:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileTestChat.kt#L73) [A/ProviderAdapterFactory.kt:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L54) [A/MultiProviderEngine.kt:78](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L78)
- Proposed remediation: Start से पहले role readiness और capabilities दिखाएँ। Returned text और auto-adoption state अलग रखें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Readiness now checks routes, profile availability, credentials and allocation before dispatch.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live provider readiness and actual affected configuration remain unverified.

## AS-03 — High

- Original problem and audit evidence: Manual role test 90 s, default adapter 30 s और पाँच-stage advisory session 300 s है। अलग HTTP read timeout भी लागू है। [A/ProviderAdapterFactory.kt:14](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L14) [A/ProviderAdapterFactory.kt:38](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L38) [A/DirectAdvisoryScreen.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/DirectAdvisoryScreen.kt#L68)
- Proposed remediation: Shared deadline policy और stage clocks रखें। Slow SSE और partial response tests जोड़ें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Manual, direct, and relay API roles share a 90-second per-request deadline. Whole-session and UI exchange limits remain bounded.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Verify elapsed behavior and interrupted delivery on device and live providers.

## AS-04 — High

- Original problem and audit evidence: API Developer advice route optional है। Empty route skip होती है, configured hint 300 chars तक काटी जाती है। वास्तविक execution अलग Codex UI/Termux route पर है। [A/AutomaticRelayScreen.kt:114](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L114) [A/MobileAgentService.kt:282](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L282)
- Proposed remediation: Advice और executor की readiness अलग दिखाएँ। Skipped/truncated hint को स्पष्ट करें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: The relay identifies skipped advice or accepted advisory hints separately from executor dispatch.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Executor readiness and authenticated Codex and Termux verification remain open.

## AS-05 — High

- Original problem and audit evidence: UI relay Developer PASSED और Reviewer ACCEPT के आधार पर अगला task लेता है। Independent patch, commit, test provenance और exact reviewed evidence अनुपस्थित हैं। Termux wrapper test exit जुटाता है पर Reviewer को actual patch नहीं मिलता। [A/AutomaticUiRelay.kt:65](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L65) [A/AutomaticUiRelay.kt:91](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L91) [scripts/mobileagent/termux_relay.py:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L98)
- Proposed remediation: Report को immutable digest, actual diff और independent test evidence से बाँधें। Insufficient evidence पर owner review रखें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Termux wrapper computes changed-path evidence and test exit status independently of model output. Android validates Termux-specific receipts and labels conversation claims as advisory. The host uses an external configured test runner behind the separate AS-19 boundary.
- Commit: edc1bfa, ee9efd7.
- Regression tests and results: 14 Termux fixtures passed. AutomaticUiRelayTest rejects a bare PASSED or a receipt with inconsistent test exit. Local integrated Android verified.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Actual provider-driven automatic completion, device relay and user acceptance remain open.

## AS-06 — Medium

- Original problem and audit evidence: Default orchestrator fake bridges चलाता है। Live plan/review methods अलग हैं। Model-reported ACCEPT_TASK को engine BLOCKED बनाता है। Direct advisory भी execution नहीं करती। [A/CodingOrchestrator.kt:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/CodingOrchestrator.kt#L11) [A/MultiProviderEngine.kt:85](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L85) [A/DirectAdvisoryLoop.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/DirectAdvisoryLoop.kt#L19)
- Proposed remediation: Demo boundary स्पष्ट रखें। Live entry point को validated executor और evidence contract से जोड़ें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-07 — Medium

- Original problem and audit evidence: SMART_AUTO और FALLBACK उसी ordered branch में हैं। COMBINED पूरा output समान चाहता है। Free-form replies valid होने पर भी automatic selection null हो सकता है। [A/MultiProviderEngine.kt:166](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L166) [A/MultiProviderEngine.kt:216](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L216)
- Proposed remediation: Mode labels में वास्तविक behavior दें। Consensus में typed verdict और per-candidate status इस्तेमाल करें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Ordered fallback labels describe actual behavior. Structured relay consensus compares parsed decisions and parallel routing can select a later eligible response.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live provider interoperability remains open.

## AS-08 — High

- Original problem and audit evidence: ChatGPT Project relay owner copy/paste है। Codex Cloud की Android entry official UI खोलती है। Direct project/task binding उपलब्ध नहीं है। [A/HostExecutionScreen.kt:178](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L178) [A/HostExecutionScreen.kt:252](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L252) [A/ExecutionModeScreen.kt:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ExecutionModeScreen.kt#L73)
- Proposed remediation: Manual handoff स्पष्ट रखें। Official authorized interface मिलने पर account/project/workspace binding और receipts जोड़ें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-09 — High

- Original problem and audit evidence: OAuth में dynamic registration, loopback, PKCE/state/nonce, ID-token checks, refresh और revocation paths हैं। Android browser redirect, plan grant, first model turn और logout के live evidence नहीं मिले। Local READY scopes और expiry पर आधारित है। [U/auth/PlanAuth.kt:39](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/PlanAuth.kt#L39) [U/auth/PlanAuth.kt:206](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/PlanAuth.kt#L206) [U/auth/LoopbackServer.kt:100](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/LoopbackServer.kt#L100) [A/AuthorizedProviderServices.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L23)
- Proposed remediation: Browser → scope → model → refresh/revoke का redacted device acceptance करें। Sign-in, plan entitlement और model access अलग दिखाएँ।
- Verification required: Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-10 — Medium

- Original problem and audit evidence: सभी ChatGPT profiles एक current PlanAuth session साझा करते हैं। Account labels Registered account N हैं। Role/profile का intended account स्थिर रूप से bound नहीं दिखता। [A/AuthorizedProviderServices.kt:35](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L35) [A/AuthorizedProviderServices.kt:75](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L75) [A/ProviderAdapterFactory.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L68)
- Proposed remediation: Redacted account identity दिखाएँ। Account change पर consents और health invalidate करें या profiles को explicit account से बाँधें।
- Verification required: Code + Device + Live
- Current source verification: ChatGPT profiles have a redacted fingerprint binding to the validated subject and registration. Credential headers and refresh are checked under the account-switch mutex.
- Root cause: All ChatGPT profiles previously shared the active credentials even after a different account signed in.
- Solution and changed files: AuthorizedProviderServices.kt, ProviderProfiles.kt, ProviderSettingsScreen.kt and the routing adapters bind and enforce profile-account identity. Older profiles require explicit binding in Settings. Account changes clear transient health and consent state.
- Commit: 98c10cc.
- Regression tests and results: PlanAccountBindingTest covers refresh-stable identity and refuses headers or refresh for another account. Integrated local Android suite: 2,067 passed, one skipped, lint and unsigned debug build succeeded.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Owner-authorized ChatGPT sign-in, entitlement, refresh and logout acceptance remain scheduled last.

## AS-11 — High

- Original problem and audit evidence: Host अनुरोध Keystore per-origin key, token और nonce से bind हैं। Hardware attestation/user presence policy नहीं है। First pairing bootstrap पर है और host restart पर pinned device memory से हटती है। [A/HostDeviceProof.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L19) [A/HostDeviceProof.kt:29](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L29) [scripts/host/device_auth.py:61](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L61)
- Proposed remediation: Explicit enrollment, persistent trusted-device state, revocation, fingerprint और rotation जोड़ें। यदि hardware assurance चाहिए तो अलग attestation policy तय करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: scripts/host/device_auth.py persists the enrolled public key in the private host state and requires the current fingerprint to clear enrollment. Bearers remain in memory.
- Commit: 6fec10e.
- Regression tests and results: 66 local host tests passed, including restart, wrong key, stale bearer and corrupt persisted pin.
- CI evidence: Host fixture run 52415355993 passed.
- Code completion status: CI_VERIFIED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical Android Keystore and TLS pairing remain unverified. Key possession is not hardware attestation.

## AS-12 — Medium

- Original problem and audit evidence: Host client/session Compose remember में है। Process/navigation loss पर ongoing host job के लिए नया pairing/status recovery चाहिए। Keystore identity और screen/session lifecycle अलग हैं। [A/HostExecutionScreen.kt:31](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L31) [A/HostClient.kt:151](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostClient.kt#L151) [A/HostDeviceProof.kt:33](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L33)
- Proposed remediation: Endpoint और receipt securely restore करें। Renewal/re-pair और ongoing job reconciliation दिखाएँ।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: HostRecoveryStore.kt stores only encrypted verified origin, scope and latest task ID. Reconnect compares scope and task, requires a fresh bearer and blocks silent adoption of a different host state.
- Commit: d4d7c0d.
- Regression tests and results: 13 targeted JVM tests passed for persisted metadata, clear operation and the host protocol contract.
- CI evidence: All ten applicable GitHub workflows passed on d4d7c0d. Stable 52415991795, Core 52415991865, experimental 52415991819.
- Code completion status: CI_VERIFIED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical process-death and real owner-host re-pairing exercise.

## AS-13 — High

- Original problem and audit evidence: Provider list compatibility proof नहीं है। OpenAI/ChatGPT Responses, Claude SDK, Gemini/Grok endpoints और generic chat contracts अलग हैं। HTTPS gateway, provider parameters, usage और model capabilities अलग-अलग हैं। [A/ProviderProfiles.kt:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L8) [A/ProviderProfiles.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L50) [A/ProviderAdapterFactory.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L68)
- Proposed remediation: Provider/model/version capability matrix और authorization, catalog, SSE usage तथा role JSON के opt-in contract probes जोड़ें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-14 — Medium

- Original problem and audit evidence: Catalog heuristic filter, ID regex और 500-entry सीमा लगाता है। Compatible loader body पूरी पढ़ता है। Large catalog, pagination और alternative model IDs की handling सीमित है। [A/AuthorizedProviderServices.kt:93](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L93) [U/model/ChatCompletionsClient.kt:384](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L384) [U/app/ModelProviders.kt:131](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/app/ModelProviders.kt#L131)
- Proposed remediation: Bounded decoding, pagination/cursor और truncation/capability status दें। Manual ID path रखें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Bounded decoded catalog responses cover compatible and OpenAI/ChatGPT routes. ClaudeModelCatalog.kt walks up to five fixed-origin Anthropic cursor pages and rejects malformed or repeating cursors.
- Commit: 855b3d2, 407310d.
- Regression tests and results: 23 earlier targeted tests plus 2 Anthropic MockWebServer pagination and size tests passed.
- CI evidence: Stable workflow 52415991795 passed, including the catalog tests.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Other provider-specific pagination contracts and authenticated catalogs remain unverified.

## AS-15 — High

- Original problem and audit evidence: Universal hard spending cap नहीं है। OpenAI pre-count+output cap, Claude estimated input+output cap, कुछ chat providers पर output cap और OpenRouter optional key-limit metadata है। Host estimate बाद में जाँचता है और strict money config reject करता है। UI relay costs की अलग चेतावनी है। [A/ProviderAdapterFactory.kt:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L54) [M/AgentSetuOpenRouterSpend.kt:17](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/model/AgentSetuOpenRouterSpend.kt#L17) [scripts/host/automatic_loop.py:34](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L34) [scripts/host/automatic_loop.py:168](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L168) [A/AutomaticRelayScreen.kt:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L98)
- Proposed remediation: हर route पर enforced/estimated/unknown limit दिखाएँ। Hard budget केवल provider-backed enforcement के साथ allow करें। Ancillary HTTP calls और cached usage अलग track करें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-16 — High

- Original problem and audit evidence: Usage budget run-scoped है। Single chat हर send में नया UUID देती है और अलग live screens अलग journals लेती हैं। Fresh run पुराने pending/unknown rows से global block नहीं लेता। [A/MobileTestChat.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileTestChat.kt#L19) [A/AgentSetuActivity.kt:64](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L64) [A/ProviderUsageJournal.kt:52](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderUsageJournal.kt#L52)
- Proposed remediation: Atomic profile/account ledger, daily limits और unresolved-charge reconciliation जोड़ें। Per-run limits बनाए रखें।
- Verification required: Code + Live
- Current source verification: Live provider screens use a shared ledger. Offline simulations use separate state.
- Root cause: The old journal isolated each run and screen. The initial shared-usage fix still allowed fresh profile IDs to reset daily totals.
- Solution and changed files: ProviderUsageJournal.kt recovers abandoned reservations and reconciles one ticket atomically. All profiles share the installation-wide UTC-day ceiling of 100 attempts or 1,000,000 observed tokens. ProviderSettingsScreen.kt displays the limits.
- Commit: 6abd74c, a5df561, 3336f47.
- Regression tests and results: AdvancedReuseTest covers restart recovery, exact-ticket reconciliation, cross-profile caps, atomic batch capacity, UTC rollover and retention. Local JVM run on the updated sources recorded 2,056 passed and one credential-gated skip.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining work: Account-wide reconciliation needs authenticated provider usage data. A new profile can bypass the specific unresolved-usage block for an old profile but shares the daily ceilings. Observed usage does not cap provider charges.

## AS-17 — Medium

- Original problem and audit evidence: 1,000-row journal सीमा है और इस class में rotation नहीं है। भरने पर बाद के sends block हो सकते हैं। हर reservation/finish पूरी JSON file पढ़ता/लिखता है। [A/ProviderUsageJournal.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderUsageJournal.kt#L23) [A/ProviderUsageJournal.kt:29](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderUsageJournal.kt#L29) [A/ProviderUsageJournal.kt:52](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderUsageJournal.kt#L52)
- Proposed remediation: Bounded compaction या indexed transactional ledger दें। Pending intents और billing totals preserve करें।
- Verification required: Code
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: ProviderUsageJournal.kt prunes entire settled runs older than 30 days on a successful live reservation. Unresolved entries and all rows from their runs remain. The journal still fails closed at its bounded capacity.
- Commit: a5df561.
- Regression tests and results: 53 targeted JVM tests passed. AdvancedReuseTest covers orphan recovery, active ownership, single reconciliation, UTC rollover and retention.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Long-term retention under high volume and physical-device storage measurements remain open.

## AS-18 — Medium

- Original problem and audit evidence: Compatible client stream_options rejection पर option हटाकर फिर request भेज सकता है। Usable reply में usage गायब हो सकती है और engine automation रोक देता है। Fixed-provider capped path अलग है। [U/model/ChatCompletionsClient.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L68) [U/model/ChatCompletionsClient.kt:380](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L380) [scripts/phase1/materialize.sh:133](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L133) [A/MultiProviderEngine.kt:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L125)
- Proposed remediation: Capability-aware preflight, explicit transport-attempt accounting और supported usage source दिखाएँ।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Budgeted AgentSetu provider routes no longer resend after optional-parameter rejection.
- Commit: 781714a.
- Regression tests and results: 24 targeted JVM tests passed, including the one-request HTTP contract.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live provider compatibility matrix and explicit capability configuration remain open.

## AS-19 — High

- Original problem and audit evidence: Host configured tests workspace में host OS identity से चलाता है। Temporary HOME/env filesystem अथवा network isolation enforce नहीं करता। GitHub candidate verify job स्वतंत्र isolation step रखता है। [scripts/host/agentsetu_host.py:267](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L267) [.github/workflows/agentsetu-coding-candidate.yml:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-coding-candidate.yml#L74)
- Proposed remediation: Host startup पर isolation preflight अनिवार्य करें। Disposable identity/filesystem, credential-free env और network-denied test runner दें।
- Verification required: Code + native host
- Current source verification: Live startup probes OS isolation before opening TLS. Both hosted execution modes invoke the same test sandbox.
- Root cause: The old test subprocess retained host filesystem and network access even with an empty HOME.
- Solution and changed files: scripts/host/isolated_tests.py and agentsetu_host.py run the trusted runner in Bubblewrap namespaces with a read-only bounded Git snapshot, no host login or Git metadata, no network and bounded temporary storage.
- Commit: ee9efd7.
- Regression tests and results: 61 host fixtures passed locally. Tests exercise snapshot contents, ignored files, symlink rejection and preflight failure. Native launch in this workspace failed at UID map setup with a read-only filesystem.
- CI evidence: Host fixtures passed in run 52413251870.
- Code completion status: CI_VERIFIED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Verify native execution and the owner test runner on a compatible dedicated Linux host. Fixtures do not establish native enforcement.

## AS-20 — High

- Original problem and audit evidence: Termux wrapper owner config, local workspace, CLI flags और test subprocess पर निर्भर है। Host जैसी explicit sanitized test environment और independently enforced per-file scope इस wrapper में नहीं है। [scripts/mobileagent/termux_relay.py:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L20) [scripts/mobileagent/termux_relay.py:53](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L53) [scripts/mobileagent/termux_relay.py:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L74) [scripts/mobileagent/termux_relay.py:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L98)
- Proposed remediation: Dedicated workspace/env, approved writable paths, test isolation और digest-bound receipts जोड़ें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: scripts/mobileagent/termux_relay.py enforces owner-configured paths, rejects no-op and ignored or staged changes, uses a reduced test environment, verifies unchanged evidence after tests and persists a nonce-bound result. Android requires the Termux receipt.
- Commit: edc1bfa.
- Regression tests and results: 14 Termux fixtures passed. JVM tests cover missing receipt, invalid test exit and advisory claims.
- CI evidence: Mobile Agent workflow 52415991819 passed.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Native test filesystem and network isolation in Termux, real CLI authorization and Android callback lifecycle are still open.

## AS-21 — High

- Original problem and audit evidence: Host और wrapper supported CLI versions तथा precise JSON events पर निर्भर हैं। CLI credentials host/Termux से आते हैं। Native sandbox और owner live scripts मौजूद हैं। Local host suite injected execution से behavior जाँचती है। Public main CI से native live role acceptance स्थापित नहीं हुई। [scripts/host/agentsetu_host.py:244](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L244) [scripts/host/automatic_loop.py:70](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L70) [scripts/host/native_sandbox_preflight.py:51](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/native_sandbox_preflight.py#L51) [scripts/host/live_acceptance.py:119](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/live_acceptance.py#L119) [scripts/host/test_agentsetu_host.py:1](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/test_agentsetu_host.py#L1)
- Proposed remediation: Supported OS/CLI matrix, credentials-free sandbox preflight और distinct opt-in live role contract चलाएँ।
- Verification required: Code + Live/native host
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-22 — High

- Original problem and audit evidence: Host manual और automatic modes की scope guarantees अलग हैं। Automatic checks allowed path prefixes और unstaged evidence। Manual path workspace/branch और resulting digest पर निर्भर है। Git evidence standard ignored files शामिल नहीं करता। [scripts/host/agentsetu_host.py:167](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L167) [scripts/host/agentsetu_host.py:221](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L221) [scripts/host/agentsetu_host.py:283](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L283) [scripts/host/automatic_loop.py:110](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L110)
- Proposed remediation: दोनों paths में shared enforced write scope और generated-output policy दें। Diff से बाहर सुरक्षित execution state reconcile करें।
- Verification required: Code + native host
- Current source verification: Both modes share path checks and reject ignored output before review.
- Root cause: Git diff and the usual untracked-file listing omit ignored files. The CLI sandbox enforces workspace-level writes, while the narrower allow-list is checked after execution.
- Solution and changed files: scripts/host/agentsetu_host.py rejects ignored files during submit and evidence collection.
- Commit: 972abd3.
- Regression tests and results: 64 host tests passed locally, including existing ignored files and new ignored outputs in both modes.
- CI evidence: Host fixtures passed in run 52413590277.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Native per-path write enforcement and owner-host execution remain open. The host requires a dedicated clean clone.

## AS-23 — Medium

- Original problem and audit evidence: GitHub dispatch HTTP 200/run-ID response चाहता है। 204/ambiguous response पर manual run ID recovery है। Status repo/workflow/ref/title match करता है, SHA format देखता है। Expected immutable branch SHA intent में bind नहीं है। [A/GitHubExecution.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L50) [A/GitHubExecution.kt:92](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L92) [A/GitHubExecutionScreen.kt:90](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecutionScreen.kt#L90)
- Proposed remediation: Dispatch में expected SHA bind करें। Correlation ID से read-only status discovery और duplicate-safe reconciliation जोड़ें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Android receipts bind a reviewed SHA. Both supplied GitHub workflows check the expected SHA before executing, and status verification rejects a mismatch.
- Commit: 5093f23.
- Regression tests and results: 7 runner tests and the full local JVM suite passed. GitHub runner contract workflow 52411933756 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live dispatch and existing third-party workflow upgrades remain open.

## AS-24 — High

- Original problem and audit evidence: Live GitHub runner अलग Codex action secret/environment पर निर्भर है। Dispatch fixture bounded inputs का mock path है। Android client workflow status verify करता है, independently verified patch/test artifacts ingest नहीं करता। Public main runs में coding runner acceptance नहीं मिली। [.github/workflows/agentsetu-coding-runner.yml:48](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-coding-runner.yml#L48) [.github/workflows/agentsetu-runner-fixture.yml:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-runner-fixture.yml#L20) [A/GitHubExecution.kt:64](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L64)
- Proposed remediation: Owner-authorized test repo/ref में one-task run और app में SHA-bound evidence, verdict एवं terminal reason जोड़ें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-25 — Medium

- Original problem and audit evidence: Host publication manual digest approval और feature branch पर gated है। Push failure पर UNKNOWN के समय local stage/commit रह सकता है। Local/remote reconciliation user पर है। [scripts/host/agentsetu_host.py:365](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L365) [scripts/host/agentsetu_host.py:376](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L376)
- Proposed remediation: Local commit ID और push intent durable करें। Read-only remote observation से outcome reconcile करें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Host persists a reviewed commit before a single non-force push. Ambiguous push or restart uses read-only exact-ref reconciliation.
- Root cause: The original push selected HEAD and stored the commit only after success.
- Solution and changed files: scripts/host/agentsetu_host.py uses the reviewed commit as the refspec source and compares ls-remote to the exact ref. Unconfirmed outcomes stay UNKNOWN.
- Commit: 327b436.
- Regression tests and results: 59 host tests passed, including ambiguous push, restart, mismatch and no replay.
- CI evidence: Host fixtures passed in run 52412770691.
- Code completion status: CI_VERIFIED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live remote reconciliation requires owner authorization. The fixture did not send a real push.

## AS-26 — High

- Original problem and audit evidence: Accessibility relay exact package/anchor/composer/send/busy selectors, fixed delays, capturable active window और stable node path पर निर्भर है। Valid JSON एक visible node में चाहिए और दो idle polls में समान होना चाहिए। Split or fenced JSON, locale, duplicates और secure screen Candidate failures हैं। [A/MobileAgentService.kt:325](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L325) [A/MobileAgentService.kt:345](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L345) [A/MobileAgentService.kt:354](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L354) [A/AutomaticUiRelay.kt:137](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L137)
- Proposed remediation: Read-only selector preview, typed errors और real accessibility-tree fixtures दें। Android package/version/locale matrix चलाएँ।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-27 — High

- Original problem and audit evidence: UI target identity package और visible anchor से तय होती है। Remote account, actual project/workspace और repo/branch का trusted binding अनुपस्थित है। Developer को repo/branch prompt में दिए जाते हैं। [A/AutomaticUiRelay.kt:10](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L10) [A/AutomaticUiRelay.kt:65](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L65) [A/MobileAgentService.kt:325](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L325)
- Proposed remediation: Trusted workspace receipt जोड़ें। Signal उपलब्ध न हो तो scope को user-confirmed और unverified दिखाएँ।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-28 — Medium

- Original problem and audit evidence: Stable manifest Accessibility service और Termux RUN_COMMAND इस्तेमाल करता है। Runtime permission checks मौजूद हैं। Revoke, screen lock, secure windows, OEM restrictions और Termux background dispatch का physical evidence नहीं मिला। [scripts/mobileagent/materialize.sh:15](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/materialize.sh#L15) [A/NativePermissionRouter.kt:1](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/NativePermissionRouter.kt#L1) [A/MobileAgentService.kt:47](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L47) [A/MobileAgentService.kt:82](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L82) [A/TermuxRelay.kt:36](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L36)
- Proposed remediation: Route-specific permission walkthrough, denied/revoked cases और supported Termux builds की device matrix।
- Verification required: Code + Device
- Current source verification: Termux dispatch rechecks permission and requires the enabled, exported RUN_COMMAND service with the expected package-owned permission.
- Root cause: A granted permission was used as a proxy for the Termux service being available.
- Solution and changed files: TermuxRelay.kt and NativePermissionRouter.kt block missing or incompatible services before dispatch. AutomaticRelayScreen.kt gives a specific explanation and clears consent on a permission change.
- Commit: 98c10cc.
- Regression tests and results: NativePermissionRouterTest covers service missing and revocation. Integrated Android JVM suite, lint and unsigned debug build passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Actual Termux builds, OEM permission and callback behavior require physical-device testing.

## AS-29 — Medium

- Original problem and audit evidence: Hindi recognizer से goal भरता है। Voice action router, voice STOP, language setting और offline recognizer acceptance उपलब्ध नहीं हैं। [A/MobileAgentScreen.kt:55](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentScreen.kt#L55) [A/MobileAgentScreen.kt:99](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentScreen.kt#L99) [A/AutomaticRelayScreen.kt:49](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L49) [A/AutomaticRelayScreen.kt:62](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L62)
- Proposed remediation: Dictation status सटीक रखें। Product scope में voice control हो तो supported commands, confirmation और locale/absence cases जोड़ें।
- Verification required: Code + Device
- Current source verification: Both Android mobile screens share separate dictation and explicit STOP modes.
- Root cause: Speech recognition previously filled Hindi goal text and did not inspect the activity result code.
- Solution and changed files: MobileVoiceControls.kt adds English and Hindi recognition with an exact command allow-list in STOP mode. The screen stops local actions and clears active consent.
- Commit: 68c2546.
- Regression tests and results: Two MobileVoiceControlsTest cases passed, covering phrase matching, negation, dictation bounds and unsolicited transcription.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Check recognizer availability, permission, offline preference and local STOP on Android. System recognition may use a network service.

## AS-30 — High

- Original problem and audit evidence: Real mobile loop interactive unlocked screen और shown overlay चाहता है। Unbind/destroy STOP करते हैं। WorkManager worker केवल simulation और preview package gate पर है। Real automation का process-death/reboot background support अनुपस्थित है। [A/MobileAgentService.kt:58](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L58) [A/MobileAgentService.kt:82](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L82) [A/BackgroundMockExecution.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L23) [A/BackgroundMockExecution.kt:59](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L59)
- Proposed remediation: Interactive lifecycle स्पष्ट करें। Durable jobs remote executor में रखें और Android में reconnect/status path दें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-31 — High

- Original problem and audit evidence: STOP local wait/work रोकता है। Already-sent UI task या running Termux process की remote cancellation नहीं है। Termux callback map memory-only है। Host pause safe boundary पर है और wall deadline चलती है। [A/MobileAgentService.kt:398](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L398) [A/TermuxRelay.kt:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L20) [A/TermuxRelay.kt:45](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L45) [scripts/host/automatic_loop.py:93](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L93) [scripts/host/automatic_loop.py:119](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L119)
- Proposed remediation: Requested, local stopped, remote cancelled और unknown states दिखाएँ। Supported executors के लिए cancel receipt जोड़ें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-32 — High

- Original problem and audit evidence: Android AtomicFile आखिरी marker overwrite करता है। Fresh start नया marker लिखता है। Startup reader/checkpoint recovery नहीं है। STOP marker में request identity खाली हो सकती है। Host restart interrupted work UNKNOWN करता है और manual relay request memory में खोती है। [A/MobileAgentService.kt:245](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L245) [A/MobileAgentService.kt:255](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L255) [A/MobileAgentService.kt:398](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L398) [scripts/host/agentsetu_host.py:130](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L130) [scripts/host/automatic_loop.py:146](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L146)
- Proposed remediation: Durable per-run intent/receipt, last checkpoint और read-only reconciliation दें। Ambiguous काम का automatic resend निषिद्ध रखें।
- Verification required: Code + Device
- Current source verification: Interrupted runs block a fresh start until the operator acknowledges the durable marker.
- Root cause: Startup previously did not consult the last persisted marker.
- Solution and changed files: Automatic relay checks the prior AtomicFile marker at startup, preserves the last request identity on STOP, and requires owner acknowledgment before overwriting uncertain work.
- Commit: 93867b7.
- Regression tests and results: 2053 JVM tests passed, 1 skipped. AutomaticUiRelayTest covers interrupted, terminal, owner-reconciled and malformed records.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: No automatic process-death resume. Multi-run receipt retention and physical process-death verification remain open.

## AS-33 — Medium

- Original problem and audit evidence: 15-minute watchdog, 180 s UI exchange, 240 s Termux wait और API deadlines एक साथ हैं। Watchdog STOP करके overlay हटा सकता है। Generic block cause देता है। [A/MobileAgentService.kt:263](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L263) [A/MobileAgentService.kt:269](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L269) [A/MobileAgentService.kt:310](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L310) [A/MobileAgentService.kt:354](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L354) [A/TermuxRelay.kt:45](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L45)
- Proposed remediation: Deadline hierarchy, persisted terminal state, phase timer और typed reason दें। Pause expiry स्पष्ट करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Relay watchdog distinguishes deadline expiry and retains terminal diagnostics. The operator can inspect the phase before STOP.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Physical lifecycle and persisted terminal recovery remain open.

## AS-34 — Medium

- Original problem and audit evidence: Launcher और route forms में Compose remember state बहुत है। Exact selectors manually दर्ज करने पड़ते हैं। Navigation/process recreation के बाद setup और run state खो सकती है। [A/AgentSetuActivity.kt:34](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L34) [A/ExecutionModeScreen.kt:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ExecutionModeScreen.kt#L32) [A/AutomaticRelayScreen.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L23) [A/AutomaticRelayScreen.kt:153](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L153)
- Proposed remediation: Non-secret setup persist करें। Integrated readiness screen, run restoration और selector verification दें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: AgentSetuActivity.kt saves the navigation destination while keeping live opt-in in memory across activity recreation. Restored routes are checked against the app variant and current authorization.
- Commit: de44a17.
- Regression tests and results: AgentSetuPageTest passed.
- CI evidence: Stable workflow 52415991795 and Core 52415991865 passed.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Setup field persistence and physical rotation/process death walkthroughs.

## AS-35 — Medium

- Original problem and audit evidence: Hindi dictation के साथ भी मुख्य route/setup/diagnostic copy English literals है। Long forms, TalkBack, font scaling, IME और small screen की UI evidence नहीं है। [A/AutomaticRelayScreen.kt:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L54) [A/ExecutionModeScreen.kt:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ExecutionModeScreen.kt#L32) [A/ProviderSettingsScreen.kt:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderSettingsScreen.kt#L125)
- Proposed remediation: Android string resources और Hindi localization, semantics, focus/IME flows तथा UI instrumentation जोड़ें।
- Verification required: Code + Device
- Current source verification: The shared voice control has Hindi and English resource files. Other routes still contain untranslated literals.
- Root cause: UI strings are inline across experimental screens.
- Solution and changed files: MobileVoiceControls.kt uses locale-specific resources for voice actions, disclosures and errors.
- Commit: 68c2546, a9a38ed.
- Regression tests and results: Local Android lint and build passed after adding missing Hindi resources and Arabic/Korean voice translations. Two voice policy JVM tests passed.
- CI evidence: Stable workflow 52415991795 passed.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Localize remaining routes and verify small screens, IME, TalkBack and font scaling on Android.

## AS-36 — Medium

- Original problem and audit evidence: API settings और chat history encrypted हैं। OAuth storage Keystore-backed है। Portable export optionally API keys रखती है। Active keys text/String और provider client memory में रहती हैं। Audit में physical Keystore invalidation/restore, backup migration और deletion lifecycle का acceptance नहीं मिला। [A/ProviderSettingsStore.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderSettingsStore.kt#L19) [A/MobileChatHistory.kt:18](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileChatHistory.kt#L18) [A/AuthorizedProviderServices.kt:75](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L75) [A/ProviderBackup.kt:28](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderBackup.kt#L28) [A/ProviderAdapterFactory.kt:37](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L37)
- Proposed remediation: Backup default keys-off रखें, credentials की lifecycle और explicit clear/revoke UI दें। Device restore/invalidation और degraded storage cases verify करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-37 — High

- Original problem and audit evidence: Provider keys और project context user-selected compatible HTTPS destination भेज सकता है। HTTPS validation और no redirect मौजूद हैं। Host manual Project relay में वास्तविक patch भी भेजा जा सकता है। Credential labels और actual content/destination boundary की review consent पर निर्भर है। [A/ProviderProfiles.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L50) [A/ProviderAdapterFactory.kt:38](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L38) [A/ProviderAdapterFactory.kt:82](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L82) [scripts/host/automatic_loop.py:131](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L131) [scripts/host/automatic_loop.py:203](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L203)
- Proposed remediation: Approved origin पर credentials bind करें। External relay से पहले scoped redacted payload preview और explicit approval दें। Per-destination policies enforce करें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: HostExecutionScreen.kt scopes consent to the reviewed prompt and chosen conversation, checks the destination before copying and marks the clipboard payload sensitive.
- Commit: ddcce9a.
- Regression tests and results: HostContractTest checks approval, invalid destination, busy and uncertain state.
- CI evidence: Stable workflow 52415991795 passed.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Provider credential destination binding, device clipboard verification and payload redaction policy remain open.

## AS-38 — Medium

- Original problem and audit evidence: Host एक owner/device और in-memory enrollment रखता है। Session revoke pairing key नहीं हटाता। Host launch और external deployment की assurance bootstrap protection, trusted TLS और owner configuration पर निर्भर है। [scripts/host/device_auth.py:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L74) [scripts/host/device_auth.py:106](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L106) [scripts/host/agentsetu_host.py:466](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L466) [scripts/host/agentsetu_host.py:504](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L504)
- Proposed remediation: Documented key rollover और unpair UI, durable enrollment तथा operations का sanitized audit trail दें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Host retains the enrolled key across restarts, retains session-only revocation, and requires the old public-key fingerprint for local replacement.
- Commit: 6fec10e.
- Regression tests and results: 66 host tests passed locally.
- CI evidence: Host fixture run 52415355993 passed.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Device rotation walkthrough, enrollment UI and sanitized operation audit trail remain.

## AS-39 — Medium

- Original problem and audit evidence: App और build-plugin dependencies के लिए resolved inventory, OSV और APK notices gate हैं। OSV resolved inventory snapshot है। Dependency lock/verification metadata नहीं मिला। POM coverage checks और notices license obligations की पूर्ण legal समीक्षा साबित नहीं करते। [scripts/phase4/audit_release_candidate.sh:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/audit_release_candidate.sh#L11) [scripts/phase4/audit_release_candidate.sh:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/audit_release_candidate.sh#L32) [scripts/phase4/dependency_vulnerabilities.py:105](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/dependency_vulnerabilities.py#L105) [scripts/phase1/materialize.sh:22](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L22)
- Proposed remediation: Gradle dependency locking/checksum verification, SBOM, explicit license policy और recurring advisory review जोड़ें। Current resolved artifacts और historical inventory की findings अलग रखें।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: scripts/phase4/dependency_sbom.py emits app and build-plugin CycloneDX component inventories bound to the source commit and resolved inventory hash. Candidate audit uploads the files alongside its existing license and advisory evidence.
- Commit: 7ae50a9.
- Regression tests and results: 37 Phase 4 tests passed and shell syntax passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Gradle lockfiles, independent artifact checksum review and source notice/asset provenance are still open.

## AS-40 — Medium

- Original problem and audit evidence: Vendor baseline लगभग पूरा upstream build subtree है। Generated variant में maps, location SDK और remote fonts हटाए गए हैं। Manifest deactivation से पूरा dormant upstream source/tests/dependencies नहीं हटते। Generated stable tree में 358 production Kotlin files और 212 *Test.kt files हैं। Glance, Work और retained libraries का size/CPU attribution मापा नहीं गया है। [scripts/phase1/vendored_baseline.py:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/vendored_baseline.py#L11) [scripts/phase1/materialize.sh:163](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L163) [scripts/phase1/materialize.sh:194](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L194) [scripts/phase1/materialize.sh:318](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L318) [vendor/openphoneuse/app/build.gradle.kts:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/build.gradle.kts#L73)
- Proposed remediation: Source provenance preserve करें। Per-variant dependency reachability, R8/Dex/APK size और startup baseline मापकर redundant modules prune करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-41 — Medium

- Original problem and audit evidence: Mobile relay प्रत्येक checked read के लिए full screenshot capability probe और accessibility tree walk करता है। Reply polling 1.6 s है। Pixels तुरंत discard होते हैं। UI service overhead, long-thread behavior और energy cost मापे नहीं गए। [A/MobileAgentService.kt:97](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L97) [A/MobileAgentService.kt:120](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L120) [A/MobileAgentService.kt:345](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L345) [A/MobileAgentService.kt:383](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L383)
- Proposed remediation: Timing/capture counters instrument करें। Idle polling और capture की frequency prudently घटाएँ, secure-window safety checks बरकरार रखें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-42 — Low

- Original problem and audit evidence: Generated app अनेक exact string rewrites और variant-specific mutation scripts पर बनती है। Assertions upstream drift पर build रोकती हैं, पर maintenance cost और generated/source mapping बढ़ता है। [scripts/phase1/materialize.sh:15](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L15) [scripts/phase1/materialize.sh:57](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L57) [scripts/mobiletest/materialize.sh:6](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobiletest/materialize.sh#L6) [scripts/mobileagent/materialize.sh:6](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/materialize.sh#L6) [scripts/release/materialize.sh:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/release/materialize.sh#L8)
- Proposed remediation: Keep pin/checks। Reusable Gradle convention/variant configuration और versioned patches की ओर migrate करें।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-43 — High

- Original problem and audit evidence: Stable CI JVM tests, lint, unsigned build, dependency audit और emulator install/launch/update चलाता है। Smoke script foreground/activity/crash buffer verify करती है। Activity से provider workflow, accessibility, Termux, voice या host pairing चलाने के instrumentation steps नहीं हैं। [.github/workflows/stable-release.yml:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L54) [.github/workflows/stable-release.yml:159](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L159) [scripts/release/install_smoke.sh:106](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/release/install_smoke.sh#L106)
- Proposed remediation: Route-specific instrumentation और versioned physical acceptance evidence जोड़ें। Fixture, emulator और authenticated sandbox results अलग publish करें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-44 — Medium

- Original problem and audit evidence: Stable और Core smoke matrices API 34–36 हैं। Vendored app minSdk 30 है। API 30–33 और OEM lifecycle का evidence इन jobs से नहीं मिलता। [vendor/openphoneuse/app/build.gradle.kts:12](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/build.gradle.kts#L12) [.github/workflows/stable-release.yml:164](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L164) [.github/workflows/stable-release.yml:213](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L213)
- Proposed remediation: Minimum supported API और कम से कम एक OEM device को release compatibility gate में रखें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Explicit emulator preview workflow covers API 30 and 34 through 36.
- Commit: 203324a.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Phase 2 and Phase 4 checks passed on 203324a. Android builds were in progress at last check.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Running the signed emulator matrix requires approval.

## AS-45 — Medium

- Original problem and audit evidence: Stable owner signing और publish workflow protected environment नाम से guarded है। Workflow verifies checksum, expected certificate, version, previous upgrade और tested artifact। Actual environment protection/reviewer settings और required branch checks public job evidence से establish नहीं हुए। [.github/workflows/stable-release.yml:97](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L97) [.github/workflows/stable-release.yml:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L125) [.github/workflows/stable-release.yml:232](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L232) [.github/workflows/stable-release.yml:275](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L275)
- Proposed remediation: Maintain signed artifact validation। Release environment authorization और required checks की auditable settings/attestation जोड़ें।
- Verification required: Code + CI/owner configuration
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Pending.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: NOT_STARTED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Investigation pending.

## AS-46 — Medium

- Original problem and audit evidence: Public main इतिहास में दिखे runs manual release dispatch हैं। कई workflows PR/path-filter या dispatch पर हैं। Main merge पर changed component के consolidated required status का proof नहीं मिला। [.github/workflows/stable-release.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L4) [.github/workflows/host-fixtures.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/host-fixtures.yml#L4) [.github/workflows/phase4-preflight.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/phase4-preflight.yml#L4)
- Proposed remediation: PR और merge SHA पर applicable checks का consolidated required gate रखें। Exact SHA पर test counts, lint और provenance artifacts publish करें।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Stable and Core path filters now also run applicable checks on main pushes.
- Commit: 203324a.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Phase 2 and Phase 4 checks passed on 203324a. Android builds were in progress at last check.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Required branch checks and consolidated status still need verification.

## AS-47 — Medium

- Original problem and audit evidence: Phase 2 local fixtures कभी-कभी BLOCKED हुए और isolated retry में pass हुए। Child process bootstrap और protocol exchange shared 2 s default deadline पर हैं, stderr discarded है। First-run छह failures के exact cause का proof नहीं मिला। [scripts/phase2/fixture_runner.py:10](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_runner.py#L10) [scripts/phase2/fixture_runner.py:25](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_runner.py#L25) [scripts/phase2/fixture_transport.py:18](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_transport.py#L18)
- Proposed remediation: Fixture boot versus protocol timeout अलग करें, redacted failure evidence दें और slow CI timing पर deterministic regression रखें।
- Verification required: Code
- Current source verification: The synthetic fixture now reports readiness before any protocol write. Separate bounded startup and exchange deadlines are recorded in the journal.
- Root cause: Historical failure cause remains unconfirmed.
- Solution and changed files: fixture_runner.py, fixture_server.py, fixture_transport.py and protocol_session.py report boot timeout separately from a timeout after dispatch.
- Commit: fee4a16, 01b2310.
- Regression tests and results: 79 Phase 2 tests passed, including a real child fixture deliberately withholding readiness and a separate exchange timeout case.
- CI evidence: Phase 2 52415991814 and Phase 4 52415991825 passed.
- Code completion status: CI_VERIFIED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Historical failure cause remains unconfirmed.

## AS-48 — Medium

- Original problem and audit evidence: Physical acceptance helper APK hash और signer compare करता है। Functional outcomes owner manually PASS/FAIL भरता है और source commit owner input है। इस gate से workflow actions या source-to-APK provenance अपने आप establish नहीं होती। [scripts/phase4/device_acceptance.py:58](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/device_acceptance.py#L58) [scripts/phase4/device_acceptance.py:75](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/device_acceptance.py#L75) [scripts/phase4/device_acceptance.py:110](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/device_acceptance.py#L110)
- Proposed remediation: Device commands/observations और CI artifact digest को एक versioned acceptance record में bind करें। Human-only observations अलग रखें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Device acceptance can compare supplied CI BUILD.txt and SHA256SUMS.txt against the observed APK version, signer, hash and expected source. Owner attestations remain separate.
- Commit: a2da6c6.
- Regression tests and results: 36 Phase 4 tests passed, including a mismatched source, version, checksum or signer.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Physical acceptance and independently authenticated artifact retrieval remain open.

## AS-49 — Medium

- Original problem and audit evidence: Generated Gradle release build local keystore.properties या RELEASE_* inputs मिलने पर sign कर सकता है। CI का unsigned stage बाद में unsigned glob verify करता है। Unsigned intent Gradle variant/config में express नहीं है। [vendor/openphoneuse/app/build.gradle.kts:22](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/build.gradle.kts#L22) [scripts/phase1/materialize.sh:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L32) [.github/workflows/stable-release.yml:60](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L60) [.github/workflows/stable-release.yml:67](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L67)
- Proposed remediation: Repository का build command default unsigned रखें। Signing केवल dedicated explicit job/config में allow हो।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Generated release builds omit credential loading and signing configuration. PR previews build unsigned artifacts. Emulator APK signing and release signing require explicit dispatch.
- Commit: 203324a.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Phase 2 and Phase 4 checks passed on 203324a. Android builds were in progress at last check.
- Code completion status: CODE_FIXED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Exact-commit CI is running.

## AS-50 — Medium

- Original problem and audit evidence: Stream preview 8,000 chars पर bounded है, पर upstream SSE reader/parser और chat text/reasoning accumulation पर equivalent byte/event caps नहीं दिखते। Final adapter limit network से सामग्री पढ़ने के बाद लगती है। Untrusted compatible endpoint की oversized response से memory pressure या app termination संभव है। [A/ModelStreamPreview.kt:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ModelStreamPreview.kt#L8) [A/Phase2ModelAdapter.kt:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/Phase2ModelAdapter.kt#L125) [U/model/SseParser.kt:12](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/SseParser.kt#L12) [U/model/ChatCompletionsClient.kt:248](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L248) [U/model/ChatCompletionsClient.kt:280](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L280)
- Proposed remediation: HTTP body, line, event, aggregate output और reasoning पर streaming limits enforce करें। Oversize response पर cancellation और uncertain usage दर्ज करें।
- Verification required: Code
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Generated Chat Completions and Responses HTTP streams enforce a decoded 2 MiB body limit and 16 KiB error read limit.
- Commit: 3ebe74c.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Other provider transports and smaller event-specific limits remain open.

## AS-51 — Medium

- Original problem and audit evidence: Termux subprocess temporary files में stdout/stderr लिखता है और size process exit के बाद जाँचता है। Disk bytes चलते समय bound नहीं हैं। Durable nonce ledger 1,000 intents पर रुकता है, rotation path नहीं दिखता। [scripts/mobileagent/termux_relay.py:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L20) [scripts/mobileagent/termux_relay.py:69](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L69)
- Proposed remediation: Streaming output quota और private temp space limits दें। Replay-safe ledger retention/compaction जोड़ें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: termux_relay.py drains nonblocking pipes with independent stdout and stderr byte limits. Timeout and overflow stop the process group. Replay receipts and their directory are synchronized before dispatch.
- Commit: 3afe264.
- Regression tests and results: 12/12 Termux relay tests passed, including both stream overflows and fail-closed receipt capacity.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining work: Safe receipt rotation requires an enforceable request expiry protocol. Physical Termux validation remains open.

## AS-52 — Medium

- Original problem and audit evidence: Sensitive screen detection keyword regex पर आधारित है। Non-editable visible labels supervised action prompt में जाते हैं। Arbitrary private values या localized content के लिए regex complete data boundary नहीं देती। [A/MobileAgentPolicy.kt:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L20) [A/MobileAgentPolicy.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L50) [A/MobileAgentPolicy.kt:67](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L67)
- Proposed remediation: Minimize screen payload, field-level confirmation/redaction, supported app policy और typed controls रखें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Supervised prompts omit passive and disabled nodes, preserve original node indices, suppress editable text, and bound control labels.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Clickable labels can still contain private content. Physical data-sharing review remains open.

## AS-53 — Medium

- Original problem and audit evidence: Core और stable Mobile Agent में live toggle के बाद active simulation की eligible state में background mock queue button दिखता है। Enqueue केवल पुराने mobiletest package को स्वीकार करता है और उसी click पर Queue unavailable देता है। Variant gate UI और worker में अलग है। [A/AgentSetuActivity.kt:112](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L112) [A/AgentSetuActivity.kt:259](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L259) [A/BackgroundMockExecution.kt:24](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L24)
- Proposed remediation: Worker और UI में shared variant capability flag लगाएँ और supported variant पर queue/observe flow verify करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Confirmed source defect.
- Root cause: Confirmed by source and audit evidence.
- Solution and changed files: The background mock queue is offered only for the mobiletest package supported by the worker. Physical-device validation remains pending.
- Commit: 096686342c7584fac70f3ac7570a813033de5d33.
- Regression tests and results: stable and mobile agent CI builds passed on 0966863. The follow-up shared package predicate is covered by ExecutionModesTest (6/6 passed locally). Physical UI verification pending.
- CI evidence: PR workflows on 0966863 completed successfully, including stable and mobile agent builds.
- Code completion status: CI_VERIFIED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Regression and external verification pending.

## AS-54 — Medium

- Original problem and audit evidence: Provider maxCalls default 8 है। Direct advisory पाँच stages चलाती है। सभी roles दो-profile PARALLEL में हों तो कम से कम दस reservations चाहिए और default में final stage block होती है। Automatic relay में correction और optional advice भी साझा engine budget लेती है। [A/ProviderProfiles.kt:88](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L88) [A/DirectAdvisoryLoop.kt:26](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/DirectAdvisoryLoop.kt#L26) [A/MultiProviderEngine.kt:195](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L195) [A/AutomaticRelayScreen.kt:119](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L119)
- Proposed remediation: Run start से पहले minimum/worst-case budget feasibility दिखाएँ और user से bounded limits चुनवाएँ।
- Verification required: Code
- Current source verification: Advisory workflow has five stages and parallel routes reserve every destination.
- Root cause: Start action did not compare configured attempt limit to minimum required attempts.
- Solution and changed files: Direct advisory and relay paths calculate provider attempt bounds and gate launch on the minimum.
- Commit: fd07d19.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Live routes remain unverified.

## AS-55 — High

- Original problem and audit evidence: Mistral का fixed base https://api.mistral.ai/openai/v1/ है। Compatible loader उसी base के साथ models request बनाता है। Unauthenticated GET में configured /openai/v1/models ने 404 दिया और documented /v1/models ने 401 दिया। इससे route mismatch का प्रमाण मिलता है। Authenticated generation अभी verify नहीं हुई। [A/ProviderProfiles.kt:17](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L17) [A/AuthorizedProviderServices.kt:121](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L121) [U/model/ChatCompletionsClient.kt:384](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L384) [Mistral Models API](https://docs.mistral.ai/api/endpoint/models)
- Proposed remediation: Fixed base /v1/ करें और catalog/chat URL contract test जोड़ें। Mistral role चुना हो तो authorized smoke test से पुष्टि करें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Confirmed source defect.
- Root cause: Confirmed by source and audit evidence.
- Solution and changed files: Mistral base changed to /v1/ and an endpoint contract regression test added. Authenticated inference remains unverified.
- Commit: 096686342c7584fac70f3ac7570a813033de5d33.
- Regression tests and results: MultiProviderEngineTest local run passed; authenticated Mistral contract remains pending.
- CI evidence: PR workflows on 0966863 completed successfully, including stable and mobile agent builds.
- Code completion status: CI_VERIFIED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: Regression and external verification pending.
