# Remediation tracker

Base commit 913b93bef07be763702861e72121bc6fc8a6be74. Audit findings are preliminary and each requires independent verification.

## Latest source/evidence continuation (2026-12-30)

Exact parent `106abd2b15dd1520d22678a0f61c59e065bd9179`: 10/10 applicable PR
workflows successful, including Stable/Core unsigned builds. Current report
commit introduces enforced dedicated-volume capacity checks, fail-closed
host/Termux dispatch, read-only host CLI scope and four-language provider
setup/readiness resources. Full 292 Python tests passed with one unsupported
native skip; affected final tests rerun. Latest exact-head CI, Android/native
build, owner storage/device compatibility and live evidence still required.
See [the complete 55-row re-audit](FINAL_VERIFICATION_REPORT.md#fresh-as-01as-55-disposition-latest).
Historical status lines below are superseded by the per-finding latest
re-audit line and the report's latest table. The report is not independent or
a release clearance.

## Provider matrix and setup localization follow-up

`77bcdb0` host/runner/Phase 2/Phase 4 checks passed at snapshot, including
the mandatory native scratch preflight. The following batch adds multi-model
three-role probes sharing one durable budget and stops the entire matrix
after uncertain usage, plus four-language provider setup and typed probe
status resources. No live or paid request was made; new Android CI pending.
See the fresh report for precise residual boundaries.

## Latest continuation (2026-12-30)

Exact parent `e9352164d7e451d5f61a8c28b713bf821a6fdd4b` **10/10 CI successful**,
including both unsigned release builds. New targeted source batch improves
all ten residual implementation/assurance findings; see the latest section
of [FINAL_VERIFICATION_REPORT.md](FINAL_VERIFICATION_REPORT.md). Local
288 passed, one unsupported native syscall skipped. New Android and native
CI required. Remaining independent trust, external contracts, provider and
physical acceptance are not treated as completed. AS-42 remains the narrow
historically verified finding.

## Latest fresh source and evidence status — 2026-12-30

See [FINAL_VERIFICATION_REPORT.md](FINAL_VERIFICATION_REPORT.md#fresh-as-01as-55-disposition) for the current complete 55-row audit. Latest reviewed code `7cf4f550e3574d37e6da5de42440489b1fef7bba`; subsequent report commit includes the offline blocked-Start/visible-STOP observer. 282 local Python passes, one unsupported native syscall skip; exact-head host/runner/Phase 2/Phase 4 passed at this snapshot. Android and unsigned release CI remain unresolved. Only AS-42 is narrowly historically verified. Earlier status/evidence lines below remain historical; the latest disposition and boundary line for each ID is authoritative. No mock result closes physical or live checks.

## Handover evidence snapshot

PR #24 was open and draft at the handover. All ten applicable PR workflows completed successfully on c6ebf2a: Phase 2 protocol fixtures (52595485444), Phase 4 release preflight (52595485399), AgentSetu runner contract (52595485451), Codex host fixture safety (52595485473), Phase 0 pinned upstream verification (52595485549), Mobile test preview (52595485411), Experimental mobile AI agent (52595485509), Stable AgentSetu release (52595485448), AgentSetu Core release (52595485537), and Phase 1 offline preview (52595485445). Signing, release installation and publication remain outside this unsigned PR evidence. Prior local Android JVM evidence: 2,084 passed and 1 skipped on the handover candidate. Commit 1731307 added artifact receipt/patch verification, Claude redirect refusal and an OpenSSL sandbox runtime mount.

Next host-only batch: 767183fd08d6 adds the AS-38 bounded owner-local enrollment operation-intent journal; 72 local host tests passed (including six new regressions). Relevant CI at the new commit is pending. No new Android build, physical device, live provider, signing or publication verification was performed.

All ten applicable PR workflows also completed successfully on 23f0cc7 (run IDs 52602108409, 52602108405, 52602108414, 52602108355, 52602108534, 52602108420, 52602108677, 52602108369, 52602108471, 52602108365). Relay safety/preview/recovery/privacy batch 5b9d75c3ae9c: all seven Python suites passed locally, 245 tests total (host 72, mobileagent 17, phase1 21, phase2 79, phase4 38, release 9, runner 9). Kotlin tests added but Android SDK/Gradle unavailable in this executor; new CI pending. No live integration, physical device, signing or publication results claimed.

Subsequent PR checks on 157f618: five workflows passed (Phase 0, Phase 2, Phase 4, host and runner); five Android workflows failed. The actual job logs (Phase 1 163032631086, Stable 163032630632, Core 163032630689, Mobile Agent 163032630756, Mobile Test 163032630672) unanimously identified the missing kotlinx.coroutines.launch import in AutomaticRelayScreen.kt. It was corrected in 55a79e405e9e; that commit also adds host native write scoping, Termux replay-safe retention and per-file limits, reviewed plugin-coordinate and APK comparisons, selected artifact hash evidence, and non-path-filtered required CI contexts. All seven Python suites ran locally: 256 passed, 1 native Landlock test skipped (host 77/1, mobileagent 20, phase1 21, phase2 79, phase4 41, release 9, runner 9). Bash syntax and Git whitespace checks passed. On 55a79e4, Phase 2 (52681183982), Phase 4 (52681184040), host (52681183988) and runner (52681184022) passed; other six workflows were still running at this snapshot. New Android, Gradle artifact inventory and real device evidence are pending.

714104675605 adds durable provider-response/owner-entered usage provenance and reusable, size-bounded usage staging with a crash-stale regression. Android tests must run in CI because the local executor has no Android SDK/Gradle. Owner-entered data is clearly not independent billing verification. All twelve earlier remaining-code IDs have now received code changes, but none are automatically closed by these changes: exact CI, independent re-audit, native owner-host, trusted provider, device, signing and repository settings verification remain separate. This tracker does not assert a final clean audit.

Fresh remediation code candidate 435729acb46dcc4ff9e1a49bf47a58f9ab303814 (parent cc6bdc7): the five Android workflows on 55a79e4 failed during Kotlin unit-test compilation, not production Kotlin compilation; actual failed job logs 163035394240, 163035394244, 163035394269, 163035394567 and 163035394288 identify absent termuxLoop/proof fixtures in AutomaticUiRelayTest. Restored both helpers and exact reviewedDigest in fixture replies, with no production gate relaxation. On cc6bdc7, Phase 0, Phase 2, Phase 4, host and runner succeeded; five Android runs were still in progress at the recorded snapshot. The candidate restores those tests and adds strict root buildscript locking from the reviewed 125 coordinates, explicit provider catalog coverage and request-shape switches, a live-ledger clock watermark, sampled Termux aggregate resource monitoring and hard-link/executable guards, artifact checksum comparison with a production publication gate, and an owner-operated device performance recorder. Local seven Python suites: 266 passed, one Landlock test skipped (host 77/1, mobileagent 24, phase1 21, phase2 79, phase4 47, release 9, runner 9). Phase 1 and Phase 4 repeated after their affected changes. Android/Gradle compiled tests and new artifact outputs remain pending. See FINAL_VERIFICATION_REPORT.md for a fresh 55-item source/CI audit; it is not a release clearance or independent audit.

Statuses refer to verified evidence. Physical and live claims provided by the owner are recorded as reported until tied to a build and test record.

## AS-01 — High

- Latest re-audit (R, 2026-12-30): Bounded per-model Planner comparison, unique role/challenge and shared durable budget; reproduce original Planner response with affected live account/device.
- Original problem and audit evidence: Automatic API relay में selected null होने पर per-attempt कारण खो जाता है। checkNotNull के बाद service generic blocked message दिखाती है। [A/AutomaticRelayScreen.kt:121](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L121) [A/MobileAgentService.kt:310](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L310)
- Proposed remediation: Redacted diagnostics में role, route, phase, timeout, provider status, usage certainty और safe next action दिखाएँ।
- Verification required: Code + Device + Live
- Current source verification: Saved roles use shared transport diagnostics. Provider Settings can compare all roles using the same model, synthetic prompt and the live usage ledger.
- Root cause: Investigation pending.
- Solution and changed files: Role-specific diagnostics and executor context shown in direct and automatic paths.
- Commit: cff0a14, 25d5611.
- Regression tests and results: Role comparison regression verifies one provider, identical synthetic input, and no Reviewer request after missing Developer usage.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Exact root cause of the original missing Planner response still requires the affected live account, profile and device or an owner-provided redacted diagnostic.

## AS-02 — High

- Latest re-audit (R, 2026-12-30): Explicit model selection and three-role comparison share one run budget; distinguish valid reply/adoption, stop on unknown usage. Original live failure still needs reproduction.
- Original problem and audit evidence: Planner/Developer silence के Candidate gates हैं। Empty route UI रोकती है, missing key/low allocation adapter unavailable करती है, missing usage reply को automation से हटा सकती है। Reviewer की route अलग है। [A/MobileTestChat.kt:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileTestChat.kt#L73) [A/ProviderAdapterFactory.kt:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L54) [A/MultiProviderEngine.kt:78](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L78)
- Proposed remediation: Start से पहले role readiness और capabilities दिखाएँ। Returned text और auto-adoption state अलग रखें।
- Verification required: Code + Live
- Current source verification: Developer advice and code execution are separate paths. The same-model role comparison includes Developer and reports the exact stalled stage.
- Root cause: Investigation pending.
- Solution and changed files: Readiness now checks routes, profile availability, credentials and allocation before dispatch.
- Commit: cff0a14, 25d5611.
- Regression tests and results: Same-provider role probe verifies Planner response, Developer usage-unknown handling and blocked subsequent dispatch.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: The original missing Developer reply requires reproduction against the affected owner device and provider.

## AS-03 — High

- Latest re-audit (R, 2026-12-30): 90s shared role deadline, bounded session/stream; real HTTP timing and cancellation pending.
- Original problem and audit evidence: Manual role test 90 s, default adapter 30 s और पाँच-stage advisory session 300 s है। अलग HTTP read timeout भी लागू है। [A/ProviderAdapterFactory.kt:14](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L14) [A/ProviderAdapterFactory.kt:38](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L38) [A/DirectAdvisoryScreen.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/DirectAdvisoryScreen.kt#L68)
- Proposed remediation: Shared deadline policy और stage clocks रखें। Slow SSE और partial response tests जोड़ें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Manual, direct, and relay API roles share a 90-second per-request deadline. Whole-session and UI exchange limits remain bounded.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Verify elapsed behavior and interrupted delivery on device and live providers.

## AS-04 — High

- Latest re-audit (R, 2026-12-30): API advice is not Developer execution in AutomaticRelayScreen/MobileAgentService; authenticate actual routes.
- Original problem and audit evidence: API Developer advice route optional है। Empty route skip होती है, configured hint 300 chars तक काटी जाती है। वास्तविक execution अलग Codex UI/Termux route पर है। [A/AutomaticRelayScreen.kt:114](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L114) [A/MobileAgentService.kt:282](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L282)
- Proposed remediation: Advice और executor की readiness अलग दिखाएँ। Skipped/truncated hint को स्पष्ट करें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: The relay identifies skipped advice or accepted advisory hints separately from executor dispatch.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Executor readiness and authenticated Codex and Termux verification remain open.

## AS-05 — High

- Latest re-audit (R, 2026-12-30): AutomaticUiRelay and Termux verify exact repo/branch/base/digest/test exit and bounded approved patch before continuation. Real authenticated loop/independent artifact review pending.
- Original problem and audit evidence: UI relay Developer PASSED और Reviewer ACCEPT के आधार पर अगला task लेता है। Independent patch, commit, test provenance और exact reviewed evidence अनुपस्थित हैं। Termux wrapper test exit जुटाता है पर Reviewer को actual patch नहीं मिलता। [A/AutomaticUiRelay.kt:65](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L65) [A/AutomaticUiRelay.kt:91](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L91) [scripts/mobileagent/termux_relay.py:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L98)
- Proposed remediation: Report को immutable digest, actual diff और independent test evidence से बाँधें। Insufficient evidence पर owner review रखें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Termux wrapper computes changed-path evidence and test exit status independently of model output. Android validates Termux-specific receipts and labels conversation claims as advisory. The host uses an external configured test runner behind the separate AS-19 boundary.
- Commit: edc1bfa, ee9efd7.
- Regression tests and results: 14 Termux fixtures passed. AutomaticUiRelayTest rejects a bare PASSED or a receipt with inconsistent test exit. Local integrated Android verified.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Actual supported provider/device Termux callback and evidence-bound automatic continuation remain external; owner must review larger changes on host.
- Incremental evidence (5b9d75c3ae9c): Conversation-only review stops for owner reconciliation even after ACCEPT/CORRECT. Updated Termux callback includes verified repo/branch, base, digest, test exit and a complete small textual Git patch when available. Independent consent, constant base, fresh digest and exact reviewer digest are required; larger/binary/missing patches stop for owner review. Local Python suites passed; new Android regression/CI pending.
- Incremental evidence: 435729acb46d repairs missing synthetic Termux loop/proof fixtures and reviewer digest echo. All five prior Android logs agree on the test-compilation cause. Actual Android regression and owner callback still pending.

## AS-06 — Medium

- Latest re-audit (R, 2026-12-30): AgentSetuActivity separates simulation/live routes; advisory claims cannot authorize next executor task. Real loop pending.
- Original problem and audit evidence: Default orchestrator fake bridges चलाता है। Live plan/review methods अलग हैं। Model-reported ACCEPT_TASK को engine BLOCKED बनाता है। Direct advisory भी execution नहीं करती। [A/CodingOrchestrator.kt:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/CodingOrchestrator.kt#L11) [A/MultiProviderEngine.kt:85](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L85) [A/DirectAdvisoryLoop.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/DirectAdvisoryLoop.kt#L19)
- Proposed remediation: Demo boundary स्पष्ट रखें। Live entry point को validated executor और evidence contract से जोड़ें।
- Verification required: Code + Live
- Current source verification: Live variants now expose simulation as a distinct entry. The user-facing plan/review flow remains advisory; evidence-backed execution is separate.
- Root cause: The default orchestrator used fake bridges while live API advice and executor flows had separate boundaries.
- Solution and changed files: AgentSetuActivity.kt labels offline simulation and MobileAgentService.kt surfaces interrupted live sessions; the workflow does not claim model advice executed code.
- Commit: cff0a14, 2d20dbb.
- Regression tests and results: Execution-mode and lifecycle regressions passed in the local Android JVM suite (2,084 passed, 1 skipped).
- CI evidence: Phase 0–4 and both release builds passed on 405b744.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Real provider-driven end-to-end execution remains external. Host and device acceptance required.
- Incremental evidence (5b9d75c3ae9c): Conversation-only and patchless Termux reviews no longer advance automatically. A bounded complete owner-authorized patch and matching reviewed digest are required for Termux continuation. Local Python suites passed; new Android regression/CI pending.

## AS-07 — Medium

- Latest re-audit (R, 2026-12-30): MultiProviderEngine and RoutingDiagnostics govern ordered fallback/typed decisions; actual providers untested.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live provider interoperability remains open.

## AS-08 — High

- Latest re-audit (X, 2026-12-30): HostExecutionScreen official UI handoff is explicit; no source-supported direct existing ChatGPT Project/Codex Cloud submission contract established.
- Original problem and audit evidence: ChatGPT Project relay owner copy/paste है। Codex Cloud की Android entry official UI खोलती है। Direct project/task binding उपलब्ध नहीं है। [A/HostExecutionScreen.kt:178](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L178) [A/HostExecutionScreen.kt:252](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L252) [A/ExecutionModeScreen.kt:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ExecutionModeScreen.kt#L73)
- Proposed remediation: Manual handoff स्पष्ट रखें। Official authorized interface मिलने पर account/project/workspace binding और receipts जोड़ें।
- Verification required: Code + Live
- Current source verification: The app opens official Codex Cloud UI and supports owner-reviewed manual ChatGPT conversation transfer. The direct route is absent.
- Root cause: The documented Sign in with ChatGPT preview cannot access persistent ChatGPT conversations and does not provide arbitrary Project access. Historical experimental CLI commands do not establish a supported Android integration contract.
- Solution and changed files: HostExecutionScreen.kt binds approval to each exact prompt and selected chat destination. Preserve official UI handoff until a documented authorized Projects or task submission API is available.
- Commit: ddcce9a.
- Regression tests and results: HostContractTest checks allowed conversation URLs and per-prompt consent; no live Project access tested.
- CI evidence: Pending.
- Code completion status: BLOCKED_EXTERNAL
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Direct integration requires a documented official API and owner authorization. Manual handoff still requires owner acceptance.

## AS-09 — High

- Latest re-audit (R, 2026-12-30): AuthorizedProviderServices scope/re-consent/refresh paths; owner OAuth and entitlement check last.
- Original problem and audit evidence: OAuth में dynamic registration, loopback, PKCE/state/nonce, ID-token checks, refresh और revocation paths हैं। Android browser redirect, plan grant, first model turn और logout के live evidence नहीं मिले। Local READY scopes और expiry पर आधारित है। [U/auth/PlanAuth.kt:39](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/PlanAuth.kt#L39) [U/auth/PlanAuth.kt:206](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/PlanAuth.kt#L206) [U/auth/LoopbackServer.kt:100](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/auth/LoopbackServer.kt#L100) [A/AuthorizedProviderServices.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L23)
- Proposed remediation: Browser → scope → model → refresh/revoke का redacted device acceptance करें। Sign-in, plan entitlement और model access अलग दिखाएँ।
- Verification required: Device + Live
- Current source verification: The app checks plan scope before and after a refresh. An identity-only grant now exposes an explicit same-registration re-consent action.
- Root cause: The previous AgentSetu UI treated an ordinary sign-in as the only recovery path after plan permission denial.
- Solution and changed files: AuthorizedProviderServices.kt and ProviderSettingsScreen.kt use the existing official prompt=consent path only on an explicit request, and recheck scope before releasing headers.
- Commit: 3fc00b7.
- Regression tests and results: PlanAccountBindingTest covers wrong account and withholding headers when refresh drops plan scope.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Owner-authorized browser/loopback, entitlement, model access, refresh and logout verification will be conducted last.

## AS-10 — Medium

- Latest re-audit (R, 2026-12-30): Profile fingerprint and subject/registration mutex binding; actual entitlement and account switching pending.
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

- Latest re-audit (R, 2026-12-30): device_auth.py / HostDeviceProof challenge/key possession; actual Android Keystore and TLS pairing pending; no hardware-attestation claim.
- Original problem and audit evidence: Host अनुरोध Keystore per-origin key, token और nonce से bind हैं। Hardware attestation/user presence policy नहीं है। First pairing bootstrap पर है और host restart पर pinned device memory से हटती है। [A/HostDeviceProof.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L19) [A/HostDeviceProof.kt:29](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L29) [scripts/host/device_auth.py:61](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L61)
- Proposed remediation: Explicit enrollment, persistent trusted-device state, revocation, fingerprint और rotation जोड़ें। यदि hardware assurance चाहिए तो अलग attestation policy तय करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: scripts/host/device_auth.py persists the enrolled public key in the private host state and requires the current fingerprint to clear enrollment. Bearers remain in memory.
- Commit: 6fec10e.
- Regression tests and results: 66 local host tests passed, including restart, wrong key, stale bearer and corrupt persisted pin.
- CI evidence: Host fixture run 52415355993 passed.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical Android Keystore and TLS pairing remain unverified. Key possession is not hardware attestation.

## AS-12 — Medium

- Latest re-audit (R, 2026-12-30): Encrypted HostRecoveryStore and explicit renewal/reconciliation; device process death and re-pair required.
- Original problem and audit evidence: Host client/session Compose remember में है। Process/navigation loss पर ongoing host job के लिए नया pairing/status recovery चाहिए। Keystore identity और screen/session lifecycle अलग हैं। [A/HostExecutionScreen.kt:31](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostExecutionScreen.kt#L31) [A/HostClient.kt:151](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostClient.kt#L151) [A/HostDeviceProof.kt:33](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/HostDeviceProof.kt#L33)
- Proposed remediation: Endpoint और receipt securely restore करें। Renewal/re-pair और ongoing job reconciliation दिखाएँ।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: HostRecoveryStore.kt stores only encrypted verified origin, scope and latest task ID. Reconnect compares scope and task, requires a fresh bearer and blocks silent adoption of a different host state.
- Commit: d4d7c0d.
- Regression tests and results: 13 targeted JVM tests passed for persisted metadata, clear operation and the host protocol contract.
- CI evidence: All ten applicable GitHub workflows passed on d4d7c0d. Stable 52415991795, Core 52415991865, experimental 52415991819.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical process-death and real owner-host re-pairing exercise.

## AS-13 — High

- Latest re-audit (P, 2026-12-30): Bounded selected-model by three-role matrix, exact challenges, per-model result and shared durable call/token budget; profile/account/limit changes invalidate evidence. Text-only API is deliberate; authenticated model matrix, tools/vision execution and capability evidence not established.
- Original problem and audit evidence: Provider list compatibility proof नहीं है। OpenAI/ChatGPT Responses, Claude SDK, Gemini/Grok endpoints और generic chat contracts अलग हैं। HTTPS gateway, provider parameters, usage और model capabilities अलग-अलग हैं। [A/ProviderProfiles.kt:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L8) [A/ProviderProfiles.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L50) [A/ProviderAdapterFactory.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L68)
- Proposed remediation: Provider/model/version capability matrix और authorization, catalog, SSE usage तथा role JSON के opt-in contract probes जोड़ें।
- Verification required: Code + Live
- Current source verification: Settings can exercise all three roles on the same selected profile through the same request and usage pipeline used by production routing.
- Root cause: Text-only connection probes could not detect a role-specific contract failure or establish provider capability.
- Solution and changed files: ProviderHealth.compareRoles and ProviderSettingsScreen.kt run a bounded JSON/usage probe with per-role diagnostics and no automatic retry.
- Commit: 25d5611.
- Regression tests and results: Full local Android JVM run recorded 2,079 passed and one skipped. The role probe fixture does not establish provider or model compatibility.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Authenticated compatibility matrix, provider-specific input/tool/vision contracts and real role results remain open.

## AS-14 — Medium

- Latest re-audit (P, 2026-12-30): Bounded catalog, exact compatible-provider IDs, Gemini-specific normalization, cancellation and continuation hints, Claude cursor walk; unknown provider pagination is explicitly partial/unknown. Authenticated pagination contracts remain absent.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Other provider-specific pagination contracts and authenticated catalogs remain unverified.
- Incremental evidence: 435729acb46d adds typed catalog coverage: provider-reported Anthropic end-of-pages, bounded partial results, and unknown pagination coverage for other contracts. Manual model ID remains. New JVM fixtures check five-page truncation and 500-result display limit; CI pending.

## AS-15 — High

- Latest re-audit (P, 2026-12-30): Counted/estimated/output/observed policies, ancillary HTTP attempts, cached tokens and same-destination UTC spend-limit refusal; no universal hard money cap or independent provider billing.
- Original problem and audit evidence: Universal hard spending cap नहीं है। OpenAI pre-count+output cap, Claude estimated input+output cap, कुछ chat providers पर output cap और OpenRouter optional key-limit metadata है। Host estimate बाद में जाँचता है और strict money config reject करता है। UI relay costs की अलग चेतावनी है। [A/ProviderAdapterFactory.kt:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L54) [M/AgentSetuOpenRouterSpend.kt:17](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/model/AgentSetuOpenRouterSpend.kt#L17) [scripts/host/automatic_loop.py:34](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L34) [scripts/host/automatic_loop.py:168](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L168) [A/AutomaticRelayScreen.kt:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L98)
- Proposed remediation: हर route पर enforced/estimated/unknown limit दिखाएँ। Hard budget केवल provider-backed enforcement के साथ allow करें। Ancillary HTTP calls और cached usage अलग track करें।
- Verification required: Code + Live
- Current source verification: Request assembly and displayed token coverage share one provider policy. OpenRouter cap checks remain opt-in.
- Root cause: The existing screen had a general summary but no per-profile distinction between request enforcement and observed accounting.
- Solution and changed files: ProviderLimitPolicy.kt supplies per-kind input count or estimate, output cap and observed-only behavior. Settings labels the effective profile policy.
- Commit: db7b48e.
- Regression tests and results: ProviderTokenCapTest checks the advertised coverage against provider kinds; existing HTTP cap tests remain in place.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Provider-specific billing enforcement, ancillary call accounting and authenticated cap verification remain open.

## AS-16 — High

- Latest re-audit (P, 2026-12-30): Durable shared ledger, exact destination, clock floor, cancellation to UNKNOWN and exact-attempt owner evidence digest with duplicate prevention. Owner-entered billing evidence is not independently authenticated.
- Original problem and audit evidence: Usage budget run-scoped है। Single chat हर send में नया UUID देती है और अलग live screens अलग journals लेती हैं। Fresh run पुराने pending/unknown rows से global block नहीं लेता। [A/MobileTestChat.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileTestChat.kt#L19) [A/AgentSetuActivity.kt:64](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L64) [A/ProviderUsageJournal.kt:52](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderUsageJournal.kt#L52)
- Proposed remediation: Atomic profile/account ledger, daily limits और unresolved-charge reconciliation जोड़ें। Per-run limits बनाए रखें।
- Verification required: Code + Live
- Current source verification: Live provider screens use a shared ledger. Offline simulations use separate state.
- Root cause: The old journal isolated each run and screen. The initial shared-usage fix still allowed fresh profile IDs to reset daily totals.
- Solution and changed files: ProviderUsageJournal.kt recovers orphaned usage, binds unresolved tickets to billing destination and enforces shared UTC-day limits. Unknown usage follows an aliased or replaced profile; missing legacy destination blocks conservatively until reconciliation.
- Commit: 6abd74c, a5df561, 3336f47, ea7eb00.
- Regression tests and results: AdvancedReuseTest covers recovery, exact-ticket reconciliation, UTC limits and unresolved usage after profile replacement. Full local JVM suite passed with one credential-gated skip.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining work: Trusted provider-side reconciliation and billing limits remain account-dependent. The local ledger accepts owner-entered usage and cannot establish provider charges.
- Incremental evidence: 714104675605 records owner-entered versus provider-response usage provenance and displays owner-entered totals and attempts separately; legacy source is unknown. It retains the same conservative budget accounting. New JVM fixture pending CI; independent provider-side billing reconciliation remains open.
- Incremental evidence: 435729acb46d persists a local live-ledger clock watermark before retention; backwards clock movement blocks new sends. Owner-entered reconciliation remains distinct from independent billing records. New JVM regression pending.

## AS-17 — Medium

- Latest re-audit (R, 2026-12-30): Settled-run retention, bounded reusable staging and clock rollback guard; long-term physical storage, tampering/power-loss acceptance unverified.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Long-term retention under high volume and physical-device storage measurements remain open.
- Incremental evidence: 714104675605 changes future writes to one reusable crash-stale staging slot and checks encoded size before publication; stale staging is never replayed. Legacy temporary files are not automatically deleted. JVM regression pending CI; high-volume and device storage behavior still requires acceptance.
- Incremental evidence: 435729acb46d guards clock rollback after retention with an atomic bounded staging slot for the watermark. Legacy records infer their initial floor from retained timestamps. Storage deletion/tamper and physical reboot are not proven safe by the fixture.

## AS-18 — Medium

- Latest re-audit (R, 2026-12-30): First-request reasoning/stream-usage switches and fixed limits; no new automatic retry. Authenticated provider interoperability pending.
- Original problem and audit evidence: Compatible client stream_options rejection पर option हटाकर फिर request भेज सकता है। Usable reply में usage गायब हो सकती है और engine automation रोक देता है। Fixed-provider capped path अलग है। [U/model/ChatCompletionsClient.kt:68](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L68) [U/model/ChatCompletionsClient.kt:380](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L380) [scripts/phase1/materialize.sh:133](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L133) [A/MultiProviderEngine.kt:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MultiProviderEngine.kt#L125)
- Proposed remediation: Capability-aware preflight, explicit transport-attempt accounting और supported usage source दिखाएँ।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Budgeted AgentSetu provider routes no longer resend after optional-parameter rejection.
- Commit: 781714a.
- Regression tests and results: 24 targeted JVM tests passed, including the one-request HTTP contract.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live provider compatibility matrix and explicit capability configuration remain open.
- Incremental evidence: 435729acb46d lets observed-only compatible/chat profiles explicitly configure reasoning_effort (default omitted) and request stream usage (default on); fixed capped routes cannot disable required usage settings. No parameter-drop retransmission, unknown usage remains blocking. Wire-request and policy JVM regressions pending.

## AS-19 — High

- Latest re-audit (R, 2026-12-30): Native isolated_tests and positive fixture on 106abd2 host/runner CI; new quota probe and configured owner host need verification.
- Original problem and audit evidence: Host configured tests workspace में host OS identity से चलाता है। Temporary HOME/env filesystem अथवा network isolation enforce नहीं करता। GitHub candidate verify job स्वतंत्र isolation step रखता है। [scripts/host/agentsetu_host.py:267](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L267) [.github/workflows/agentsetu-coding-candidate.yml:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-coding-candidate.yml#L74)
- Proposed remediation: Host startup पर isolation preflight अनिवार्य करें। Disposable identity/filesystem, credential-free env और network-denied test runner दें।
- Verification required: Code + native host
- Current source verification: Live startup probes OS isolation before opening TLS. Both hosted execution modes invoke the same test sandbox.
- Root cause: The old test subprocess retained host filesystem and network access even with an empty HOME.
- Solution and changed files: scripts/host/isolated_tests.py and agentsetu_host.py run the trusted runner in Bubblewrap namespaces with a read-only bounded Git snapshot, no host login or Git metadata, no network and bounded temporary storage.
- Commit: ee9efd7.
- Regression tests and results: 61 host fixtures passed locally. Tests exercise snapshot contents, ignored files, symlink rejection and preflight failure. Native launch in this workspace failed at UID map setup with a read-only filesystem.
- CI evidence: Host fixtures passed in run 52413251870.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Verify native execution and the owner test runner on a compatible dedicated Linux host. Fixtures do not establish native enforcement.

## AS-20 — High

- Latest re-audit (R, 2026-12-30): Termux read-only test snapshot, capped native scratch, network/PID/mount isolation, receipt, actual exit and new pre-dispatch persistent-volume requirement. Android native kernel and callbacks still external; ordinary Android user-data is not supported by the new quota gate.
- Original problem and audit evidence: Termux wrapper owner config, local workspace, CLI flags और test subprocess पर निर्भर है। Host जैसी explicit sanitized test environment और independently enforced per-file scope इस wrapper में नहीं है। [scripts/mobileagent/termux_relay.py:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L20) [scripts/mobileagent/termux_relay.py:53](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L53) [scripts/mobileagent/termux_relay.py:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L74) [scripts/mobileagent/termux_relay.py:98](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L98)
- Proposed remediation: Dedicated workspace/env, approved writable paths, test isolation और digest-bound receipts जोड़ें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: scripts/mobileagent/termux_relay.py enforces owner-configured paths, rejects no-op and ignored or staged changes, uses a reduced test environment, verifies unchanged evidence after tests and persists a nonce-bound result. Android requires the Termux receipt.
- Commit: edc1bfa.
- Regression tests and results: 14 Termux fixtures passed. JVM tests cover missing receipt, invalid test exit and advisory claims.
- CI evidence: Mobile Agent workflow 52415991819 passed.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Native test filesystem and network isolation in Termux, real CLI authorization and Android callback lifecycle are still open.
- Incremental evidence: 435729acb46d also refuses hard-linked changed files, CLI executables inside the mutable clone and overlapping private state/workspace. Termux suite 24/24 local; native same-UID test isolation is still external.

## AS-21 — High

- Latest re-audit (R, 2026-12-30): Host and Termux exact CLI checks, disposable native preflight, JSONL terminal handling; owner OS/version/credential-free preflight required.
- Original problem and audit evidence: Host और wrapper supported CLI versions तथा precise JSON events पर निर्भर हैं। CLI credentials host/Termux से आते हैं। Native sandbox और owner live scripts मौजूद हैं। Local host suite injected execution से behavior जाँचती है। Public main CI से native live role acceptance स्थापित नहीं हुई। [scripts/host/agentsetu_host.py:244](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L244) [scripts/host/automatic_loop.py:70](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L70) [scripts/host/native_sandbox_preflight.py:51](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/native_sandbox_preflight.py#L51) [scripts/host/live_acceptance.py:119](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/live_acceptance.py#L119) [scripts/host/test_agentsetu_host.py:1](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/test_agentsetu_host.py#L1)
- Proposed remediation: Supported OS/CLI matrix, credentials-free sandbox preflight और distinct opt-in live role contract चलाएँ।
- Verification required: Code + Live/native host
- Current source verification: Native Codex preflight exercises disposable filesystem and local-socket safety. Host and Termux check exact supported CLI version and JSONL terminal events.
- Root cause: Investigation pending.
- Solution and changed files: Keep live acceptance separate from fixture tests and use owner-supplied reviewed CLI builds and credentials.
- Commit: Pending.
- Regression tests and results: 66 host fixtures and 15 Termux fixtures passed. Native provider authorization and CLI execution remain unverified.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: OS/architecture and exact CLI version matrix, credential-free native checks on compatible hosts, and live account plus Android/Termux acceptance.

## AS-22 — High

- Latest re-audit (R, 2026-12-30): Landlock ABI 3+ and read-only bubblewrap plus metadata preflight; read-only advisory CLI now also scoped, no approved workspace writes. Prior positive host CI; exact new native CI and real owner kernel pending.
- Original problem and audit evidence: Host manual और automatic modes की scope guarantees अलग हैं। Automatic checks allowed path prefixes और unstaged evidence। Manual path workspace/branch और resulting digest पर निर्भर है। Git evidence standard ignored files शामिल नहीं करता। [scripts/host/agentsetu_host.py:167](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L167) [scripts/host/agentsetu_host.py:221](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L221) [scripts/host/agentsetu_host.py:283](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L283) [scripts/host/automatic_loop.py:110](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L110)
- Proposed remediation: दोनों paths में shared enforced write scope और generated-output policy दें। Diff से बाहर सुरक्षित execution state reconcile करें।
- Verification required: Code + native host
- Current source verification: Both modes share path checks and reject ignored output before review.
- Root cause: Git diff and the usual untracked-file listing omit ignored files. The CLI sandbox enforces workspace-level writes, while the narrower allow-list is checked after execution.
- Solution and changed files: scripts/host/agentsetu_host.py rejects ignored files during submit and evidence collection.
- Commit: 972abd3.
- Regression tests and results: 64 host tests passed locally, including existing ignored files and new ignored outputs in both modes.
- CI evidence: Host fixtures passed in run 52413590277.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Native per-path write enforcement and owner-host execution remain open. The host requires a dedicated clean clone.
- Incremental evidence: 55a79e405e9e requires Linux Landlock ABI 3+ at host startup and applies the same scope to manual and automatic developer dispatches, alongside the existing native Codex sandbox. Existing normal file/directory roots only; hard links, symlinks and unsafe descendants refused. Local host suite 77 passed/1 native skip; host CI 52681183988 passed. Exact file scopes cannot create or atomically replace files. Landlock does not mediate chmod/xattrs, reads or network. Combined real CLI and dedicated owner-host acceptance still pending.

## AS-23 — Medium

- Latest re-audit (R, 2026-12-30): GitHubExecution binds expected SHA, idempotent read-only recovery; live owner dispatch needed.
- Original problem and audit evidence: GitHub dispatch HTTP 200/run-ID response चाहता है। 204/ambiguous response पर manual run ID recovery है। Status repo/workflow/ref/title match करता है, SHA format देखता है। Expected immutable branch SHA intent में bind नहीं है। [A/GitHubExecution.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L50) [A/GitHubExecution.kt:92](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L92) [A/GitHubExecutionScreen.kt:90](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecutionScreen.kt#L90)
- Proposed remediation: Dispatch में expected SHA bind करें। Correlation ID से read-only status discovery और duplicate-safe reconciliation जोड़ें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: GitHub dispatch and status bind a reviewed SHA. Recovery performs a read-only correlation search on pending receipts and rechecks the matching run independently. Ambiguous or incomplete results require manual ID inspection.
- Commit: 5093f23, f455316.
- Regression tests and results: ExecutionModesTest rejects mixed, duplicate or incomplete run lists and SHA mismatch. Runner fixtures validate workflow source binding.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live dispatch against an owner-authorized repository and third-party configured workflows.

## AS-24 — High

- Latest re-audit (R, 2026-12-30): GitHubCandidateEvidence bounds ZIP and verifies actual receipt, reviewed SHA, run/attempt, candidate artifact and patch digests. New JVM tests and real authorized dispatch/artifact pending.
- Original problem and audit evidence: Live GitHub runner अलग Codex action secret/environment पर निर्भर है। Dispatch fixture bounded inputs का mock path है। Android client workflow status verify करता है, independently verified patch/test artifacts ingest नहीं करता। Public main runs में coding runner acceptance नहीं मिली। [.github/workflows/agentsetu-coding-runner.yml:48](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-coding-runner.yml#L48) [.github/workflows/agentsetu-runner-fixture.yml:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/agentsetu-runner-fixture.yml#L20) [A/GitHubExecution.kt:64](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/GitHubExecution.kt#L64)
- Proposed remediation: Owner-authorized test repo/ref में one-task run और app में SHA-bound evidence, verdict एवं terminal reason जोड़ें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Android validates a final receipt against reviewed source SHA, exact Actions run and attempt, candidate artifact ID, artifact digest, patch digest, reviewer decision and independent test exit.
- Root cause: Investigation pending.
- Solution and changed files: scripts/runner and bundled workflows publish the tested candidate receipt in a credential-free OS sandbox. GitHubExecution.kt and GitHubCandidateEvidence.kt verify bounded downloaded artifacts and expose patch digest/test evidence for owner inspection.
- Commit: 06de4f3, fac6e68, fe19f41, 30fd3c7, 1731307.
- Regression tests and results: 9 runner fixtures passed; Android artifact and receipt tests passed in local JVM run (2,084 passed, 1 skipped).
- CI evidence: Native runner contract 52458366447 passed on 30fd3c7; all ten applicable workflows passed on 405b744. Checks for 1731307 are queued.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: CI for 1731307 is pending. Actual owner-authorized dispatch and real artifact inspection remain unverified.

## AS-25 — Medium

- Latest re-audit (R, 2026-12-30): Host exact reviewed commit/ref and non-force publication reconciliation; no actual push tested by fixtures.
- Original problem and audit evidence: Host publication manual digest approval और feature branch पर gated है। Push failure पर UNKNOWN के समय local stage/commit रह सकता है। Local/remote reconciliation user पर है। [scripts/host/agentsetu_host.py:365](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L365) [scripts/host/agentsetu_host.py:376](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L376)
- Proposed remediation: Local commit ID और push intent durable करें। Read-only remote observation से outcome reconcile करें।
- Verification required: Code + Live, physical वैकल्पिक
- Current source verification: Host persists a reviewed commit before a single non-force push. Ambiguous push or restart uses read-only exact-ref reconciliation.
- Root cause: The original push selected HEAD and stored the commit only after success.
- Solution and changed files: scripts/host/agentsetu_host.py uses the reviewed commit as the refspec source and compares ls-remote to the exact ref. Unconfirmed outcomes stay UNKNOWN.
- Commit: 327b436.
- Regression tests and results: 59 host tests passed, including ambiguous push, restart, mismatch and no replay.
- CI evidence: Host fixtures passed in run 52412770691.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live remote reconciliation requires owner authorization. The fixture did not send a real push.

## AS-26 — High

- Latest re-audit (R, 2026-12-30): RelayUiTarget read-only selector preview and exact package/target state; real Accessibility trees, locale and OEM behavior pending.
- Original problem and audit evidence: Accessibility relay exact package/anchor/composer/send/busy selectors, fixed delays, capturable active window और stable node path पर निर्भर है। Valid JSON एक visible node में चाहिए और दो idle polls में समान होना चाहिए। Split or fenced JSON, locale, duplicates और secure screen Candidate failures हैं। [A/MobileAgentService.kt:325](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L325) [A/MobileAgentService.kt:345](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L345) [A/MobileAgentService.kt:354](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L354) [A/AutomaticUiRelay.kt:137](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L137)
- Proposed remediation: Read-only selector preview, typed errors और real accessibility-tree fixtures दें। Android package/version/locale matrix चलाएँ।
- Verification required: Code + Device + Live
- Current source verification: Host approval is bound to the reviewed prompt and chosen conversation. The local handover batch disables Claude SDK redirects for sync and async requests to prevent credentials from following a changed destination.
- Root cause: Investigation pending.
- Solution and changed files: RelayUiTarget.kt diagnoses missing and ambiguous anchors/composer/Send controls without exposing screen text. Existing capture, package, window and node checks stay enforced.
- Commit: 55792f6.
- Regression tests and results: RelayUiTargetTest covers wrong package and ambiguous or missing anchor and selectors. JVM fixture only.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical accessibility-tree locale/version fixtures, secure screens and OEM behavior remain unverified.
- Incremental evidence (5b9d75c3ae9c): Added explicit read-only local selector preview with typed anchor/composer/send/busy states; no text entry, Send, AI request or raw screen labels. Exact whole fenced JSON accepted; no stitching of ambiguous split nodes. Local Python suites passed; new Android regression/CI pending.

## AS-27 — High

- Latest re-audit (X, 2026-12-30): Termux receipt binds inspected Git target; UI conversation identity remains owner-confirmed, not trusted remote identity.
- Original problem and audit evidence: UI target identity package और visible anchor से तय होती है। Remote account, actual project/workspace और repo/branch का trusted binding अनुपस्थित है। Developer को repo/branch prompt में दिए जाते हैं। [A/AutomaticUiRelay.kt:10](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L10) [A/AutomaticUiRelay.kt:65](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticUiRelay.kt#L65) [A/MobileAgentService.kt:325](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L325)
- Proposed remediation: Trusted workspace receipt जोड़ें। Signal उपलब्ध न हो तो scope को user-confirmed और unverified दिखाएँ।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: AutomaticRelayScreen.kt distinguishes owner-confirmed conversation scope from independently inspected Termux Git evidence. RelayUiTarget.kt checks the exact configured app and unique anchor.
- Commit: 55792f6, edc1bfa.
- Regression tests and results: RelayUiTargetTest rejects another app. Termux fixture checks scope, base and changed path evidence.
- CI evidence: Pending.
- Code completion status: BLOCKED_EXTERNAL
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: No trusted remote conversation account/workspace identity API. Actual callback and trusted executor validation remain external.
- Incremental evidence (5b9d75c3ae9c): Termux checks both fetch and push origin, and callback now binds repository and branch explicitly. Android validates those values, constant base and fresh digest. Unverified conversation review stops for owner inspection. Local Python suites passed; new Android regression/CI pending.

## AS-28 — Medium

- Latest re-audit (R, 2026-12-30): NativePermissionRouter and TermuxRelay recheck permission/service; physical denial/revocation and builds.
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

- Latest re-audit (R, 2026-12-30): MobileVoiceControls Hindi/English dictation and STOP actions; real recognizer and STOP acceptance.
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

- Latest re-audit (R, 2026-12-30): Durable relay markers and distinct simulation/live screens; process death, reboot and OEM device behavior pending.
- Original problem and audit evidence: Real mobile loop interactive unlocked screen और shown overlay चाहता है। Unbind/destroy STOP करते हैं। WorkManager worker केवल simulation और preview package gate पर है। Real automation का process-death/reboot background support अनुपस्थित है। [A/MobileAgentService.kt:58](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L58) [A/MobileAgentService.kt:82](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L82) [A/BackgroundMockExecution.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L23) [A/BackgroundMockExecution.kt:59](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L59)
- Proposed remediation: Interactive lifecycle स्पष्ट करें। Durable jobs remote executor में रखें और Android में reconnect/status path दें।
- Verification required: Code + Device
- Current source verification: Live execution is distinguished from offline simulation; interrupted session state is surfaced and durable relay state is refreshed after reconnect.
- Root cause: Interactive Accessibility automation was conflated with WorkManager simulation; Android process death and reboot cannot safely resume UI automation as a headless worker.
- Solution and changed files: AgentSetuActivity.kt and MobileAgentService.kt mark simulation separately and recover/display durable stop state. No unattended UI automation is asserted.
- Commit: 2d20dbb.
- Regression tests and results: Execution-mode and lifecycle tests passed in the local Android JVM suite (2,084 passed, 1 skipped).
- CI evidence: Phase 0–4 and both release builds passed on 405b744.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical Android process death, reboot, foreground-service and OEM behavior acceptance.

## AS-31 — High

- Latest re-audit (X, 2026-12-30): Local STOP and supported host/GitHub cancel, ambiguous Termux/UI outcome unreconciled; no supported remote cancel established.
- Original problem and audit evidence: STOP local wait/work रोकता है। Already-sent UI task या running Termux process की remote cancellation नहीं है। Termux callback map memory-only है। Host pause safe boundary पर है और wall deadline चलती है। [A/MobileAgentService.kt:398](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L398) [A/TermuxRelay.kt:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L20) [A/TermuxRelay.kt:45](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L45) [scripts/host/automatic_loop.py:93](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L93) [scripts/host/automatic_loop.py:119](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L119)
- Proposed remediation: Requested, local stopped, remote cancelled और unknown states दिखाएँ। Supported executors के लिए cancel receipt जोड़ें।
- Verification required: Code + Device + Live
- Current source verification: Host and GitHub expose supported STOP/cancel operations. Android local STOP suppresses future actions and preserves the last Termux nonce.
- Root cause: Investigation pending.
- Solution and changed files: The updated Termux wrapper persists test evidence for owner reconciliation, and Android shows the interrupted request nonce without replaying it.
- Commit: 55792f6, edc1bfa.
- Regression tests and results: 15 Termux fixtures include crash-before-publication evidence and duplicate blocking. Android marker tests include STOP and preserved nonce.
- CI evidence: Pending.
- Code completion status: BLOCKED_EXTERNAL
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Termux callback process lifetime and physical STOP remain open. No official remote cancellation for Accessibility or Termux RUN_COMMAND was established.

## AS-32 — High

- Latest re-audit (R, 2026-12-30): Bounded durable per-run/per-nonce intent and accepted evidence, full digest/base/exit in recovery, contiguous run/nonce validation, corrupt acknowledgement blocked. No automatic resend or continuation from ambiguous remote outcome; device recovery pending.
- Original problem and audit evidence: Android AtomicFile आखिरी marker overwrite करता है। Fresh start नया marker लिखता है। Startup reader/checkpoint recovery नहीं है। STOP marker में request identity खाली हो सकती है। Host restart interrupted work UNKNOWN करता है और manual relay request memory में खोती है। [A/MobileAgentService.kt:245](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L245) [A/MobileAgentService.kt:255](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L255) [A/MobileAgentService.kt:398](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L398) [scripts/host/agentsetu_host.py:130](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L130) [scripts/host/automatic_loop.py:146](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L146)
- Proposed remediation: Durable per-run intent/receipt, last checkpoint और read-only reconciliation दें। Ambiguous काम का automatic resend निषिद्ध रखें।
- Verification required: Code + Device
- Current source verification: Interrupted runs block a fresh start until the operator acknowledges the durable marker.
- Root cause: Startup previously did not consult the last persisted marker.
- Solution and changed files: Automatic relay startup blocks over unresolved markers. The marker is assigned a run ID before dispatch. Recovery shows the prior nonce and preserves identity after explicit acknowledgment.
- Commit: 93867b7, 55792f6.
- Regression tests and results: AutomaticUiRelayTest covers interrupted, corrupt, terminal and acknowledged records. Termux receipts persist independently after callback loss.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Process-death/reboot acceptance and full per-attempt checkpoint recovery remain open.
- Incremental evidence (5b9d75c3ae9c): Archive last 32 terminal/reconciled run markers before replacement; prior marker remains authoritative until new STARTED intent is durable. Archive is bounded, idempotent, UUID-only, and shown locally. No auto-resend. Local Python suites passed; new Android regression/CI pending.

## AS-33 — Medium

- Latest re-audit (R, 2026-12-30): Bounded watchdog and visible phase/terminal reason; physical lifecycle and pause expiry.
- Original problem and audit evidence: 15-minute watchdog, 180 s UI exchange, 240 s Termux wait और API deadlines एक साथ हैं। Watchdog STOP करके overlay हटा सकता है। Generic block cause देता है। [A/MobileAgentService.kt:263](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L263) [A/MobileAgentService.kt:269](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L269) [A/MobileAgentService.kt:310](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L310) [A/MobileAgentService.kt:354](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L354) [A/TermuxRelay.kt:45](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/TermuxRelay.kt#L45)
- Proposed remediation: Deadline hierarchy, persisted terminal state, phase timer और typed reason दें। Pause expiry स्पष्ट करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Relay watchdog distinguishes deadline expiry and retains terminal diagnostics. The operator can inspect the phase before STOP.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical lifecycle and persisted terminal recovery remain open.

## AS-34 — Medium

- Latest re-audit (R, 2026-12-30): RelaySetupStore encrypts owner-saved route/repo/branch only, activation not persisted; real Keystore and rotation needed.
- Original problem and audit evidence: Launcher और route forms में Compose remember state बहुत है। Exact selectors manually दर्ज करने पड़ते हैं। Navigation/process recreation के बाद setup और run state खो सकती है। [A/AgentSetuActivity.kt:34](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L34) [A/ExecutionModeScreen.kt:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ExecutionModeScreen.kt#L32) [A/AutomaticRelayScreen.kt:23](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L23) [A/AutomaticRelayScreen.kt:153](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AutomaticRelayScreen.kt#L153)
- Proposed remediation: Non-secret setup persist करें। Integrated readiness screen, run restoration और selector verification दें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: AgentSetuActivity.kt saves the navigation destination while keeping live opt-in in memory across activity recreation. Restored routes are checked against the app variant and current authorization.
- Commit: de44a17.
- Regression tests and results: AgentSetuPageTest passed.
- CI evidence: Stable workflow 52415991795 and Core 52415991865 passed.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Device rotation/process death and real Keystore acceptance remain open; goals and conversation identity are deliberately not persisted.
- Incremental evidence (5b9d75c3ae9c): Added explicit encrypted save/restore/clear of repository, feature branch and route choices; restore clears goal, destination identities, patch opt-in and execution consent. Route navigation choices survive activity recreation. Local Python suites passed; new Android regression/CI pending.

## AS-35 — Medium

- Latest re-audit (P, 2026-12-30): Resource-ID provider setup statuses, safety copy, credential consent, route labels, catalog quantities, typed readiness/reason/mode in en/hi/ar/ko. Detailed result/simulation, role matrix, billing and other experimental diagnostics still include English; device TalkBack/font/IME/small-screen instrumentation not fully verified.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Remaining diagnostics localization, TalkBack, font scaling, small-screen and IME acceptance remain open.
- Incremental evidence (5b9d75c3ae9c): Localized primary relay form labels and consent in English, Hindi, Arabic and Korean; full-width input, IME padding and next action on short fields. Local Python suites passed; new Android regression/CI pending.

## AS-36 — Medium

- Latest re-audit (R, 2026-12-30): Encrypted ProviderSettingsStore, backup keys off, per-profile replacement; device invalidation and remote revoked session behavior.
- Original problem and audit evidence: API settings और chat history encrypted हैं। OAuth storage Keystore-backed है। Portable export optionally API keys रखती है। Active keys text/String और provider client memory में रहती हैं। Audit में physical Keystore invalidation/restore, backup migration और deletion lifecycle का acceptance नहीं मिला। [A/ProviderSettingsStore.kt:19](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderSettingsStore.kt#L19) [A/MobileChatHistory.kt:18](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileChatHistory.kt#L18) [A/AuthorizedProviderServices.kt:75](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L75) [A/ProviderBackup.kt:28](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderBackup.kt#L28) [A/ProviderAdapterFactory.kt:37](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L37)
- Proposed remediation: Backup default keys-off रखें, credentials की lifecycle और explicit clear/revoke UI दें। Device restore/invalidation और degraded storage cases verify करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: ProviderSettingsScreen.kt can stage per-profile API key replacement or removal without recreating roles. Configuration is encrypted; replacement text stays transient and prior health is cleared.
- Commit: 3fc00b7.
- Regression tests and results: AdvancedReuseTest verifies key replacement and removal preserve unrelated keys and configured roles.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Device Keystore invalidation/restore and provider-side revocation or replacement of already active sessions remain open.

## AS-37 — High

- Latest re-audit (P, 2026-12-30): Credential destination and account binding, re-consent, redirects denied, sensitive view/raw credential filtering and bounded fixed prior outcomes; real clipboard, provider and Android privacy acceptance pending.
- Original problem and audit evidence: Provider keys और project context user-selected compatible HTTPS destination भेज सकता है। HTTPS validation और no redirect मौजूद हैं। Host manual Project relay में वास्तविक patch भी भेजा जा सकता है। Credential labels और actual content/destination boundary की review consent पर निर्भर है। [A/ProviderProfiles.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L50) [A/ProviderAdapterFactory.kt:38](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L38) [A/ProviderAdapterFactory.kt:82](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderAdapterFactory.kt#L82) [scripts/host/automatic_loop.py:131](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L131) [scripts/host/automatic_loop.py:203](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/automatic_loop.py#L203)
- Proposed remediation: Approved origin पर credentials bind करें। External relay से पहले scoped redacted payload preview और explicit approval दें। Per-destination policies enforce करें।
- Verification required: Code + Live
- Current source verification: Host approval binds exact prompt and destination. Claude SDK sync and async calls refuse redirects to prevent sending credentials to a redirected endpoint.
- Root cause: Investigation pending.
- Solution and changed files: HostExecutionScreen.kt scopes consent and clipboard sensitivity; AgentSetuClaudeClient.kt disables sync/async redirects.
- Commit: ddcce9a, 1731307.
- Regression tests and results: HostContractTest and MockWebServer redirect tests passed; local Android JVM suite recorded 2,084 passed, 1 skipped.
- CI evidence: Stable workflow 52415991795 passed the existing host consent fixtures; checks for redirect change 1731307 are queued.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Provider credential origin binding, device clipboard verification and private-content redaction policy remain open.

## AS-38 — Medium

- Latest re-audit (R, 2026-12-30): Enrollment state and sanitized bounded owner-local operation intents; physical rotation/unpair and UI walkthrough.
- Original problem and audit evidence: Host एक owner/device और in-memory enrollment रखता है। Session revoke pairing key नहीं हटाता। Host launch और external deployment की assurance bootstrap protection, trusted TLS और owner configuration पर निर्भर है। [scripts/host/device_auth.py:74](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L74) [scripts/host/device_auth.py:106](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/device_auth.py#L106) [scripts/host/agentsetu_host.py:466](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L466) [scripts/host/agentsetu_host.py:504](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/host/agentsetu_host.py#L504)
- Proposed remediation: Documented key rollover और unpair UI, durable enrollment तथा operations का sanitized audit trail दें।
- Verification required: Code + Device
- Current source verification: Owner-local enrollment and authorized lifecycle operation intents now persist in the host private state directory.
- Root cause: Investigation pending.
- Solution and changed files: Host retains the enrolled key across restarts, retains session-only revocation and requires the old public-key fingerprint for local replacement. enrollment_audit.py adds atomic mode-0600 storage retaining the most recent 256 operation intents, with strict schema and byte bounds; device_auth.py records authorized enroll/recover/renew/revoke/clear operations before mutation. Failed writes block pairing/renewal/clearing; revocation still invalidates the bearer. The journal contains only sequence, time, operation and public-key fingerprint, not credentials or request bodies.
- Commit: 6fec10e, 767183fd08d6.
- Regression tests and results: 72 host tests passed locally (python3 -m unittest discover -s scripts/host -v); six added regressions cover authorization-only intents, rotation, restart, unsafe/corrupt files, staging failure and safe revocation on audit failure.
- CI evidence: Host fixture run 52595485473 passed on c6ebf2a; new host audit batch CI pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Device rotation walkthrough, enrollment UI and physical acceptance remain.
- Incremental evidence (5b9d75c3ae9c): Enrollment audit batch confirmed by 23f0cc7 full PR CI, including host fixture 52602108365. Prior host audit CI verified.

## AS-39 — Medium

- Latest re-audit (P, 2026-12-30): Reviewed strict runtime/root plugin locks, selected artifacts and per-component POM/module checksums, cross-config identity, SBOM/license/OSV. Independent trusted hashes and full licensing acceptance still owner-dependent.
- Original problem and audit evidence: App और build-plugin dependencies के लिए resolved inventory, OSV और APK notices gate हैं। OSV resolved inventory snapshot है। Dependency lock/verification metadata नहीं मिला। POM coverage checks और notices license obligations की पूर्ण legal समीक्षा साबित नहीं करते। [scripts/phase4/audit_release_candidate.sh:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/audit_release_candidate.sh#L11) [scripts/phase4/audit_release_candidate.sh:32](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/audit_release_candidate.sh#L32) [scripts/phase4/dependency_vulnerabilities.py:105](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase4/dependency_vulnerabilities.py#L105) [scripts/phase1/materialize.sh:22](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L22)
- Proposed remediation: Gradle dependency locking/checksum verification, SBOM, explicit license policy और recurring advisory review जोड़ें। Current resolved artifacts और historical inventory की findings अलग रखें।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: CycloneDX inventories bind exact resolved app and plugin components. Gradle enforces strict locks for debug, release and debug-test runtime classpaths in all materialized variants.
- Commit: 7ae50a9, 789e70b.
- Regression tests and results: 21 Phase 1 and 37 Phase 4 tests passed. Gradle verified the positive lock and rejected deletion of a resolved entry. OSV reported no matches for 168 app and 125 build-plugin coordinates; POM checks found no missing reviewed release/license entries.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Independent Maven artifact checksums, build-plugin locking and full license/asset clearance remain open.
- Incremental evidence: 55a79e405e9e compares resolved build-plugin coordinates against the exact identical 125-coordinate inventory recovered from two digest-verified prior unsigned CI evidence artifacts. The release audit records SHA-256 of selected external artifact bytes. The coordinate check follows resolution, not cryptographic enforcement before plugin execution. Phase 4 fixture CI 52681184040 passed; new Gradle/Android run pending. Independent publisher checksums, strict build-plugin dependency locking before resolution and full license clearance remain open.
- Incremental evidence: 435729acb46d activates strict root buildscript dependency locking from 125 digest-verified reviewed coordinates and adds exact selected-artifact checksum-manifest comparison. Phase 1 (21) and Phase 4 (47) local fixture tests passed. Actual Gradle resolution pending. Unsigned evidence may be unreviewed; production publication dispatch requires a separately reviewed trusted variant manifest, deliberately absent. Publisher hashes/Gradle metadata authenticity and license clearance remain open.

## AS-40 — Medium

- Latest re-audit (P, 2026-12-30): R8 usage/mapping attribution, exact installed APK and on-demand own-package storage counters, owner baseline comparison with device/variant/signer and recomputed medians. Cannot establish real device performance/energy or safe pruning without measurement.
- Original problem and audit evidence: Vendor baseline लगभग पूरा upstream build subtree है। Generated variant में maps, location SDK और remote fonts हटाए गए हैं। Manifest deactivation से पूरा dormant upstream source/tests/dependencies नहीं हटते। Generated stable tree में 358 production Kotlin files और 212 *Test.kt files हैं। Glance, Work और retained libraries का size/CPU attribution मापा नहीं गया है। [scripts/phase1/vendored_baseline.py:11](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/vendored_baseline.py#L11) [scripts/phase1/materialize.sh:163](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L163) [scripts/phase1/materialize.sh:194](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L194) [scripts/phase1/materialize.sh:318](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L318) [vendor/openphoneuse/app/build.gradle.kts:73](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/build.gradle.kts#L73)
- Proposed remediation: Source provenance preserve करें। Per-variant dependency reachability, R8/Dex/APK size और startup baseline मापकर redundant modules prune करें।
- Verification required: Code + Device
- Current source verification: Unsigned release CI records APK size and component evidence bound to source SHA. The vendored tree still contains dormant upstream modules; no device performance baseline exists.
- Root cause: Variant deactivation leaves dormant code/dependencies and retained library startup/resource cost has not been attributed.
- Solution and changed files: Release evidence was added in scripts/release and Phase 4 fixtures; code pruning awaits dependency reachability and regression evidence.
- Commit: 405b744.
- Regression tests and results: Phase 4 release preflight passed in 52459129671.
- CI evidence: Stable/Core unsigned builds passed in 52459129703 and 52459129715.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Measure reproducible startup/memory/installed size and audit dependency reachability before pruning.
- Incremental evidence: 55a79e405e9e adds digest-verified Stable/Core unsigned APK baselines (5,405,285 and 5,402,241 bytes; prior merge source 7b070f5), ZIP group deltas and a reviewed static size gate (larger of 1 MiB or 20% growth). Phase 4 fixtures passed, actual candidate measurements pending. Device startup, memory, installed size and dependency attribution/reachability must precede pruning.
- Incremental evidence: 435729acb46d adds a verified-APK physical-device performance recorder for three owner-authorized force-stop/start and PSS samples. Static local parser/command fixtures passed; no signed APK, installed-device or reachability measurement performed.

## AS-41 — Medium

- Latest re-audit (R, 2026-12-30): Adaptive polling/capture counters; real long-thread CPU/energy baseline pending.
- Original problem and audit evidence: Mobile relay प्रत्येक checked read के लिए full screenshot capability probe और accessibility tree walk करता है। Reply polling 1.6 s है। Pixels तुरंत discard होते हैं। UI service overhead, long-thread behavior और energy cost मापे नहीं गए। [A/MobileAgentService.kt:97](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L97) [A/MobileAgentService.kt:120](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L120) [A/MobileAgentService.kt:345](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L345) [A/MobileAgentService.kt:383](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentService.kt#L383)
- Proposed remediation: Timing/capture counters instrument करें। Idle polling और capture की frequency prudently घटाएँ, secure-window safety checks बरकरार रखें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Android relay backs off empty polls, keeps fast confirmation when a candidate appears, and reports capture-check count/time without screen contents.
- Commit: 55792f6.
- Regression tests and results: AutomaticUiRelayTest covers bounded backoff and immediate confirmation cadence. Existing secure-screen capture guards remain.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Real device overhead, startup/memory and long-thread energy baseline.

## AS-42 — Low

- Latest re-audit (V, 2026-12-30): set_release_identity centralizes narrow release identity with prior verified CI; no new acceptance claim.
- Original problem and audit evidence: Generated app अनेक exact string rewrites और variant-specific mutation scripts पर बनती है। Assertions upstream drift पर build रोकती हैं, पर maintenance cost और generated/source mapping बढ़ता है। [scripts/phase1/materialize.sh:15](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L15) [scripts/phase1/materialize.sh:57](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase1/materialize.sh#L57) [scripts/mobiletest/materialize.sh:6](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobiletest/materialize.sh#L6) [scripts/mobileagent/materialize.sh:6](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/materialize.sh#L6) [scripts/release/materialize.sh:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/release/materialize.sh#L8)
- Proposed remediation: Keep pin/checks। Reusable Gradle convention/variant configuration और versioned patches की ओर migrate करें।
- Verification required: Code + CI
- Current source verification: Stable and Core release identity use one validated helper for version and artifact/service identity.
- Root cause: Duplicated release scripts could drift in version validation and artifact identity.
- Solution and changed files: scripts/release/release_identity.py centralizes stable/Core identity checks.
- Commit: b8ef6f4.
- Regression tests and results: 9 release fixtures passed; Phase 1 and both release workflows passed on 405b744.
- CI evidence: Stable/Core builds passed in 52459129703 and 52459129715.
- Code completion status: CI_VERIFIED
- Physical/live verification status: NOT_STARTED
- Remaining blocker: None known for this narrow finding; broader signing and provenance remain AS-48/49.

## AS-43 — High

- Latest re-audit (P, 2026-12-30): Schema 4 owner acceptance, exact signed artifact identity, localized variant activation and supplied clean UI observer; actual API30–36 signed emulator/device, Accessibility/voice/STOP/Termux/coding results NOT_RUN.
- Original problem and audit evidence: Stable CI JVM tests, lint, unsigned build, dependency audit और emulator install/launch/update चलाता है। Smoke script foreground/activity/crash buffer verify करती है। Activity से provider workflow, accessibility, Termux, voice या host pairing चलाने के instrumentation steps नहीं हैं। [.github/workflows/stable-release.yml:54](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L54) [.github/workflows/stable-release.yml:159](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L159) [scripts/release/install_smoke.sh:106](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/release/install_smoke.sh#L106)
- Proposed remediation: Route-specific instrumentation और versioned physical acceptance evidence जोड़ें। Fixture, emulator और authenticated sandbox results अलग publish करें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Authorized emulator install smoke now navigates to execution mode, confirms chat activation gating and checks stable/Core route exposure. Schema 2 distinguishes operator attestation of voice, Termux and role checks.
- Commit: 5626d69, b1d4fc2.
- Regression tests and results: 8 release tests and 37 Phase 4 tests passed. UI parser fixtures exercise disabled chat and variant differences.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Authorized emulator installation and physical test runs. Instrumentation for actual authenticated workflow, Accessibility, speech and Termux remains open.

## AS-44 — Medium

- Latest re-audit (R, 2026-12-30): Both workflows define API30–36 emulator matrix, explicit signing authorization required; OEM test pending.
- Original problem and audit evidence: Stable और Core smoke matrices API 34–36 हैं। Vendored app minSdk 30 है। API 30–33 और OEM lifecycle का evidence इन jobs से नहीं मिलता। [vendor/openphoneuse/app/build.gradle.kts:12](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/build.gradle.kts#L12) [.github/workflows/stable-release.yml:164](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L164) [.github/workflows/stable-release.yml:213](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L213)
- Proposed remediation: Minimum supported API और कम से कम एक OEM device को release compatibility gate में रखें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Both Stable and Core workflows define API 30–36 coverage, and the smoke script accepts the complete range.
- Commit: 203324a, b7b007f, b1d4fc2.
- Regression tests and results: actionlint, shell syntax and the 8 release fixtures passed.
- CI evidence: Phase 2 and Phase 4 checks passed on 203324a. Android builds were in progress at last check.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: The expanded emulator matrix requires owner-authorized APK signing. Physical OEM compatibility remains open.

## AS-45 — Medium

- Latest re-audit (X, 2026-12-30): Explicit workflow dispatch/environment/signer gate; actual required reviewer and repository settings owner-dependent, not altered.
- Original problem and audit evidence: Stable owner signing और publish workflow protected environment नाम से guarded है। Workflow verifies checksum, expected certificate, version, previous upgrade और tested artifact। Actual environment protection/reviewer settings और required branch checks public job evidence से establish नहीं हुए। [.github/workflows/stable-release.yml:97](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L97) [.github/workflows/stable-release.yml:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L125) [.github/workflows/stable-release.yml:232](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L232) [.github/workflows/stable-release.yml:275](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L275)
- Proposed remediation: Maintain signed artifact validation। Release environment authorization और required checks की auditable settings/attestation जोड़ें।
- Verification required: Code + CI/owner configuration
- Current source verification: The release workflow requires an explicit dispatch and protected environment. Public GitHub metadata reports that the environment is limited to main, lists no required reviewer rule and permits administrator bypass. main was reported unprotected; detailed settings returned HTTP 403.
- Root cause: Investigation pending.
- Solution and changed files: Retain CI artifact identity, checksum and signer gates. Repository rules and required reviewer enforcement require owner access and approval.
- Commit: Pending.
- Regression tests and results: Pending.
- CI evidence: Pending.
- Code completion status: BLOCKED_EXTERNAL
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Owner must verify/elect branch protection and required release environment reviewers. No settings changed.

## AS-46 — Medium

- Latest re-audit (X, 2026-12-30): Ten unconditional PR/main workflows; 12 unique proposed required contexts. Actual ruleset and main-push CI require owner configuration and merge decision.
- Original problem and audit evidence: Public main इतिहास में दिखे runs manual release dispatch हैं। कई workflows PR/path-filter या dispatch पर हैं। Main merge पर changed component के consolidated required status का proof नहीं मिला। [.github/workflows/stable-release.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/stable-release.yml#L4) [.github/workflows/host-fixtures.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/host-fixtures.yml#L4) [.github/workflows/phase4-preflight.yml:4](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/.github/workflows/phase4-preflight.yml#L4)
- Proposed remediation: PR और merge SHA पर applicable checks का consolidated required gate रखें। Exact SHA पर test counts, lint और provenance artifacts publish करें।
- Verification required: Code + CI
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Stable/Core plus eight fixture, preview and preflight workflows now run relevant unsigned checks on main pushes. Original PR checks are retained.
- Commit: 203324a, 60c54ff.
- Regression tests and results: actionlint passed for all workflows and Python host, mobile, Phase 1/2/4 and runner tests passed.
- CI evidence: Phase 2 and Phase 4 checks passed on 203324a. Android builds were in progress at last check.
- Code completion status: BLOCKED_EXTERNAL
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Required consolidated branch rule and actual main-push CI are owner-dependent. This PR has not merged.
- Incremental evidence: 55a79e405e9e removes path exclusions from the ten applicable PR/main-push workflows, makes Stable/Core unsigned build contexts distinct, and records the twelve proposed required job contexts in docs/audit/evidence/required-ci-checks.json with a regression fixture. Phase 4 CI passed. This intentionally runs all ten even for documentation changes; GitHub ruleset/required reviews and actual main-push verification remain owner-dependent, not changed.

## AS-47 — Medium

- Latest re-audit (R, 2026-12-30): Fixture readiness/exchange separate deadlines and redacted diagnostics. Historical intermittent failure cause remains unproven.
- Original problem and audit evidence: Phase 2 local fixtures कभी-कभी BLOCKED हुए और isolated retry में pass हुए। Child process bootstrap और protocol exchange shared 2 s default deadline पर हैं, stderr discarded है। First-run छह failures के exact cause का proof नहीं मिला। [scripts/phase2/fixture_runner.py:10](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_runner.py#L10) [scripts/phase2/fixture_runner.py:25](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_runner.py#L25) [scripts/phase2/fixture_transport.py:18](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/phase2/fixture_transport.py#L18)
- Proposed remediation: Fixture boot versus protocol timeout अलग करें, redacted failure evidence दें और slow CI timing पर deterministic regression रखें।
- Verification required: Code
- Current source verification: The synthetic fixture now reports readiness before any protocol write. Separate bounded startup and exchange deadlines are recorded in the journal.
- Root cause: Historical failure cause remains unconfirmed.
- Solution and changed files: fixture_runner.py, fixture_server.py, fixture_transport.py and protocol_session.py report boot timeout separately from a timeout after dispatch.
- Commit: fee4a16, 01b2310.
- Regression tests and results: 79 Phase 2 tests passed, including a real child fixture deliberately withholding readiness and a separate exchange timeout case.
- CI evidence: Phase 2 52415991814 and Phase 4 52415991825 passed.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Historical failure cause remains unconfirmed.

## AS-48 — Medium

- Latest re-audit (R, 2026-12-30): device_acceptance verifies exact APK/cert/source metadata and owner attestations separately; trusted artifact retrieval/device needed.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical acceptance and independently authenticated artifact retrieval remain open.

## AS-49 — Medium

- Latest re-audit (R, 2026-12-30): Parent 106abd2 Stable/Core unsigned workflows successful; independently reviewed checksum and explicit signing/install/publication gates. New exact-head checks and any signed result pending.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Exact-commit CI is running.

## AS-50 — Medium

- Latest re-audit (R, 2026-12-30): Bounded decoded body/SSE units and Claude redirect guard; real provider oversized/partial responses pending.
- Original problem and audit evidence: Stream preview 8,000 chars पर bounded है, पर upstream SSE reader/parser और chat text/reasoning accumulation पर equivalent byte/event caps नहीं दिखते। Final adapter limit network से सामग्री पढ़ने के बाद लगती है। Untrusted compatible endpoint की oversized response से memory pressure या app termination संभव है। [A/ModelStreamPreview.kt:8](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ModelStreamPreview.kt#L8) [A/Phase2ModelAdapter.kt:125](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/Phase2ModelAdapter.kt#L125) [U/model/SseParser.kt:12](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/SseParser.kt#L12) [U/model/ChatCompletionsClient.kt:248](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L248) [U/model/ChatCompletionsClient.kt:280](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L280)
- Proposed remediation: HTTP body, line, event, aggregate output और reasoning पर streaming limits enforce करें। Oversize response पर cancellation और uncertain usage दर्ज करें।
- Verification required: Code
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: OpenAI and compatible SSE lines, events and aggregate decoded bytes are capped. Claude SDK sync/async requests have a decoded-body cap before JSON or SSE parsing.
- Commit: 3ebe74c, 8170e7e.
- Regression tests and results: BoundedModelStreamTest and AgentSetuClaudeClientTest passed locally, including real loopback HTTP response limits and both SDK execution paths.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live provider interoperability and release CI for the latest revision remain unverified.

## AS-51 — Medium

- Latest re-audit (R, 2026-12-30): Replay-safe ledger rotation, capped test/developer scratch (128 MiB), kernel total persistent volume cap of 2 GiB each for workspace, CLI state and host/Termux state with 32 MiB admission reserve; deny system/ambiguous/nested/subdir bind mounts, recheck before CLI and within developer namespace. Owner must provision supported volumes and verify actual native capacity/ENOSPC/reboot; no universal phone quota or live claim.
- Original problem and audit evidence: Termux subprocess temporary files में stdout/stderr लिखता है और size process exit के बाद जाँचता है। Disk bytes चलते समय bound नहीं हैं। Durable nonce ledger 1,000 intents पर रुकता है, rotation path नहीं दिखता। [scripts/mobileagent/termux_relay.py:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L20) [scripts/mobileagent/termux_relay.py:69](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/scripts/mobileagent/termux_relay.py#L69)
- Proposed remediation: Streaming output quota और private temp space limits दें। Replay-safe ledger retention/compaction जोड़ें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Termux enforces bounded subprocess output, a finite replay ledger and one crash-stale result staging path. Ambiguous intent records are retained.
- Commit: 3afe264, edc1bfa, 689592e.
- Regression tests and results: 15 Termux tests passed including two simulated process deaths before receipt publication and no replay.
- CI evidence: Pending.
- Code completion status: IN_PROGRESS
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining work: Replay-safe rotation, disk limits for test writes and physical Termux behavior are open.
- Incremental evidence: 55a79e405e9e uses UUIDv7 timestamp-bound v2 requests with five-minute expiry, bounded future tolerance, durable monotonic wall-clock high-water and seven-day rotation. Legacy v4 requests refused; legacy records preserved. Tests: Termux 20/20, Android nonce fixture pending. Test subprocess per-file limit 16 MiB, core dumps disabled; no aggregate device disk quota. Real Termux kernel, callback, upgrade and reboot remain unverified.
- Incremental evidence: 435729acb46d adds sampled combined workspace/temporary growth, entry-count and free-space guards during tests, including after output streams close, alongside the per-file hard limit. Four incremental local fixtures and full 24/24 Termux suite passed. Not a kernel aggregate quota; transient or outside-root writes and actual Android process/kernel behavior remain unverified.

## AS-52 — Medium

- Latest re-audit (R, 2026-12-30): Generic supervision labels, separate patch consent and no raw recovery prompts/patches. Real screen and destination redaction assessment pending.
- Original problem and audit evidence: Sensitive screen detection keyword regex पर आधारित है। Non-editable visible labels supervised action prompt में जाते हैं। Arbitrary private values या localized content के लिए regex complete data boundary नहीं देती। [A/MobileAgentPolicy.kt:20](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L20) [A/MobileAgentPolicy.kt:50](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L50) [A/MobileAgentPolicy.kt:67](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/MobileAgentPolicy.kt#L67)
- Proposed remediation: Minimize screen payload, field-level confirmation/redaction, supported app policy और typed controls रखें।
- Verification required: Code + Device + Live
- Current source verification: Audited commit matches current main. Further investigation pending.
- Root cause: Investigation pending.
- Solution and changed files: Supervised prompts omit passive and disabled nodes, preserve original node indices, suppress editable text, and bound control labels.
- Commit: cff0a14.
- Regression tests and results: Integrated Android JVM suite: 2050 passed, 1 skipped. Local Python suites: 214 passed.
- CI evidence: Pending.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Physical data-sharing verification and the distinct explicitly authorized conversation/Termux payload remain external.
- Incremental evidence (5b9d75c3ae9c): Supervised prompts send only fixed generic control names and node/action types; unknown clickable labels, editable values, raw resource IDs and passive labels are withheld. COPY is restricted to visible clickable non-editable controls and still requires local human approval. Local Python suites passed; new Android regression/CI pending.

## AS-53 — Medium

- Latest re-audit (R, 2026-12-30): Mock background capability restricted to supported mobiletest variant; parent 106abd2 mobiletest/mobileagent passed. Device acceptance and exact new CI pending.
- Original problem and audit evidence: Core और stable Mobile Agent में live toggle के बाद active simulation की eligible state में background mock queue button दिखता है। Enqueue केवल पुराने mobiletest package को स्वीकार करता है और उसी click पर Queue unavailable देता है। Variant gate UI और worker में अलग है। [A/AgentSetuActivity.kt:112](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L112) [A/AgentSetuActivity.kt:259](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AgentSetuActivity.kt#L259) [A/BackgroundMockExecution.kt:24](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/BackgroundMockExecution.kt#L24)
- Proposed remediation: Worker और UI में shared variant capability flag लगाएँ और supported variant पर queue/observe flow verify करें।
- Verification required: Code + Device
- Current source verification: Audited commit matches current main. Confirmed source defect.
- Root cause: Confirmed by source and audit evidence.
- Solution and changed files: The background mock queue is offered only for the mobiletest package supported by the worker. Physical-device validation remains pending.
- Commit: 096686342c7584fac70f3ac7570a813033de5d33.
- Regression tests and results: stable and mobile agent CI builds passed on 0966863. The follow-up shared package predicate is covered by ExecutionModesTest (6/6 passed locally). Physical UI verification pending.
- CI evidence: PR workflows on 0966863 completed successfully, including stable and mobile agent builds.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Regression and external verification pending.

## AS-54 — Medium

- Latest re-audit (R, 2026-12-30): Pre-launch role/parallel minimum/worst-case call budget; live calls depend on account and usage.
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
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Live routes remain unverified.

## AS-55 — High

- Latest re-audit (R, 2026-12-30): Fixed Mistral /v1/ endpoints and local request fixtures; actual Mistral inference requires owner-authorized account.
- Original problem and audit evidence: Mistral का fixed base https://api.mistral.ai/openai/v1/ है। Compatible loader उसी base के साथ models request बनाता है। Unauthenticated GET में configured /openai/v1/models ने 404 दिया और documented /v1/models ने 401 दिया। इससे route mismatch का प्रमाण मिलता है। Authenticated generation अभी verify नहीं हुई। [A/ProviderProfiles.kt:17](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/ProviderProfiles.kt#L17) [A/AuthorizedProviderServices.kt:121](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/phase1/overlay/app/src/main/java/com/phoneuse/coding/AuthorizedProviderServices.kt#L121) [U/model/ChatCompletionsClient.kt:384](https://github.com/rsssss00123654-web/AgentSetu/blob/913b93bef07be763702861e72121bc6fc8a6be74/vendor/openphoneuse/app/src/main/java/com/phoneuse/model/ChatCompletionsClient.kt#L384) [Mistral Models API](https://docs.mistral.ai/api/endpoint/models)
- Proposed remediation: Fixed base /v1/ करें और catalog/chat URL contract test जोड़ें। Mistral role चुना हो तो authorized smoke test से पुष्टि करें।
- Verification required: Code + Live
- Current source verification: Audited commit matches current main. Confirmed source defect.
- Root cause: Confirmed by source and audit evidence.
- Solution and changed files: Mistral base changed to /v1/ and an endpoint contract regression test added. Authenticated inference remains unverified.
- Commit: 096686342c7584fac70f3ac7570a813033de5d33.
- Regression tests and results: MultiProviderEngineTest local run passed; authenticated Mistral contract remains pending.
- CI evidence: PR workflows on 0966863 completed successfully, including stable and mobile agent builds.
- Code completion status: CODE_FIXED
- Physical/live verification status: BLOCKED_EXTERNAL
- Remaining blocker: Regression and external verification pending.

### CI follow-up — selector preview (AS-26)

On audit head `432817c4246baae4cb56330d83b6dc9f32faa03c`, Mobiletest run 52683037765/job 163041502048 compiled and executed 2,098 JVM tests (2,096 passed, 1 failed, 1 skipped). The sole failure was the selector preview's empty-composer fixture (line 27); it incorrectly represented a placeholder as actual draft text. The follow-up marks the fixture as a visible hint, retaining the separate real-draft test and production fail-closed detection. Phase 2, Phase 4, host and native runner checks on that head succeeded; exact-follow-up CI and actual device acceptance remain pending.

### Targeted continuation (AS-13/14/15/16/20/22/32/35/37/39/40/43/51)

First code head `b35e0cc261ba57438e944c396295cdb6c78f579e`, following
all-green baseline `519cc0e25643a6d39ebf4e91eb6fa701de5826fa`.
See [FINAL_VERIFICATION_REPORT.md](FINAL_VERIFICATION_REPORT.md#targeted-continuation--as-13-14-15-16-20-22-32-35-37-39-40-43-51)
for each finding, changed boundaries and residual verification. Code and fixture
evidence do not close live findings. First continuation host native fixture
failed; diagnostic follow-up requires fresh CI. Existing 55 IDs and their
external states remain intact; do not promote them using prior SHA evidence.
