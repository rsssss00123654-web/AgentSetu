# AgentSetu — AS-01–55 latest source/evidence re-audit (release NOT cleared)

**Date:** 2026-12-30 IST · **PR:** [#24](https://github.com/rsssss00123654-web/AgentSetu/pull/24), draft · **Branch:** `feat/complete-audit-remediation`.

## Exact parent CI

Verified parent `106abd2b15dd1520d22678a0f61c59e065bd9179`: **10/10 applicable PR workflows successful**.

| Workflow | Run ID |
| --- | ---: |
| Phase 0 | 52741645235 |
| Phase 1 | 52741645189 |
| Phase 2 | 52741645176 |
| Phase 4 | 52741645217 |
| Host | 52741645302 |
| Isolated runner | 52741645223 |
| Mobile test | 52741645225 |
| Mobile agent | 52741645218 |
| Stable unsigned | 52741645213 |
| Core unsigned | 52741645248 |

Parent CI is not new-candidate CI. Signing, release install and publication
are outside unsigned PR verification.

## Current source changes

- AS-51: replace sampled-only persistent storage admission with a mandatory
  kernel filesystem total capacity limit for workspace, CLI home and private
  host/Termux state. Require an owner-provisioned dedicated ext4/XFS or
  disposable tmpfs mount, at most 2 GiB with 32 MiB available at admission;
  reject ordinary system volumes, ambiguous mount records, nested mounts and
  subdirectory bind mounts. Recheck at CLI invocation and inside scoped
  execution. Read-only host advisory CLI now gets read-only workspace mounts,
  dedicated capped scratch and Landlock too. The production helper does not
  create mounts, grant privileges, resize filesystems, or certify native
  device support. Existing 128 MiB scratch preflight now checks quota policy.
- AS-35: 76 localized provider detail resources and 16 typed route readiness
  and mode resources across English, Hindi, Arabic and Korean. Fixed status
  uses resource IDs resolved in current composition. Readiness reasons are
  typed and separate from provider labels and internal English diagnostics.
  Tests check complete key coverage, format slots and renderer wiring. Some
  detailed live outcome, simulation and billing diagnostics remain English.
- AS-22: extend outer native mount/write boundary to read-only host
  planner/reviewer CLI as well as Developer.

## Local regression evidence

Full seven Python suites ran on the candidate during the batch, all exit 0:
host 81 passed + 1 unsupported local Landlock skip, Termux 30, Phase 1 25,
Phase 2 79, Phase 4 54, release 14, runner 9 (**292 passed**).
After final scope edits the host-specific 49/49 and scoped writes 6/6
(+1 unsupported native skip), Termux native 4/4, and the complete Phase 1 suite 26/26
were rerun (including the new typed routing localization test). Distinct
current-suite tests total 294 passed and one unsupported native skip,
combining the full runs with the affected reruns. New Kotlin/JVM, lint, native positive CI and unsigned artifacts
are exact-head CI-dependent. The current environment lacks the native
capability and Android build toolchain; this is not independent security,
native owner host, provider or device acceptance. No mock is promoted to live
evidence. No account login, paid call, signing, installation, merge,
publication or settings mutation was performed.

## Fresh AS-01–AS-55 disposition (latest)

R = remediation code present, verification remains; P = implementation
or assurance boundary still open; X = external contract/authority required;
V = narrow historical verification only. These are disjoint and exhaustive.

**Counts: 40 R, 9 P, 5 X, 1 V.**

| ID | Disposition | Current source/evidence and unresolved boundary |
| --- | --- | --- |
| AS-01 | R | Bounded per-model Planner comparison, unique role/challenge and shared durable budget; reproduce original Planner response with affected live account/device. |
| AS-02 | R | Explicit model selection and three-role comparison share one run budget; distinguish valid reply/adoption, stop on unknown usage. Original live failure still needs reproduction. |
| AS-03 | R | 90s shared role deadline, bounded session/stream; real HTTP timing and cancellation pending. |
| AS-04 | R | API advice is not Developer execution in AutomaticRelayScreen/MobileAgentService; authenticate actual routes. |
| AS-05 | R | AutomaticUiRelay and Termux verify exact repo/branch/base/digest/test exit and bounded approved patch before continuation. Real authenticated loop/independent artifact review pending. |
| AS-06 | R | AgentSetuActivity separates simulation/live routes; advisory claims cannot authorize next executor task. Real loop pending. |
| AS-07 | R | MultiProviderEngine and RoutingDiagnostics govern ordered fallback/typed decisions; actual providers untested. |
| AS-08 | X | HostExecutionScreen official UI handoff is explicit; no source-supported direct existing ChatGPT Project/Codex Cloud submission contract established. |
| AS-09 | R | AuthorizedProviderServices scope/re-consent/refresh paths; owner OAuth and entitlement check last. |
| AS-10 | R | Profile fingerprint and subject/registration mutex binding; actual entitlement and account switching pending. |
| AS-11 | R | device_auth.py / HostDeviceProof challenge/key possession; actual Android Keystore and TLS pairing pending; no hardware-attestation claim. |
| AS-12 | R | Encrypted HostRecoveryStore and explicit renewal/reconciliation; device process death and re-pair required. |
| AS-13 | P | Bounded selected-model by three-role matrix, exact challenges, per-model result and shared durable call/token budget; profile/account/limit changes invalidate evidence. Text-only API is deliberate; authenticated model matrix, tools/vision execution and capability evidence not established. |
| AS-14 | P | Bounded catalog, exact compatible-provider IDs, Gemini-specific normalization, cancellation and continuation hints, Claude cursor walk; unknown provider pagination is explicitly partial/unknown. Authenticated pagination contracts remain absent. |
| AS-15 | P | Counted/estimated/output/observed policies, ancillary HTTP attempts, cached tokens and same-destination UTC spend-limit refusal; no universal hard money cap or independent provider billing. |
| AS-16 | P | Durable shared ledger, exact destination, clock floor, cancellation to UNKNOWN and exact-attempt owner evidence digest with duplicate prevention. Owner-entered billing evidence is not independently authenticated. |
| AS-17 | R | Settled-run retention, bounded reusable staging and clock rollback guard; long-term physical storage, tampering/power-loss acceptance unverified. |
| AS-18 | R | First-request reasoning/stream-usage switches and fixed limits; no new automatic retry. Authenticated provider interoperability pending. |
| AS-19 | R | Native isolated_tests and positive fixture on 106abd2 host/runner CI; new quota probe and configured owner host need verification. |
| AS-20 | R | Termux read-only test snapshot, capped native scratch, network/PID/mount isolation, receipt, actual exit and new pre-dispatch persistent-volume requirement. Android native kernel and callbacks still external; ordinary Android user-data is not supported by the new quota gate. |
| AS-21 | R | Host and Termux exact CLI checks, disposable native preflight, JSONL terminal handling; owner OS/version/credential-free preflight required. |
| AS-22 | R | Landlock ABI 3+ and read-only bubblewrap plus metadata preflight; read-only advisory CLI now also scoped, no approved workspace writes. Prior positive host CI; exact new native CI and real owner kernel pending. |
| AS-23 | R | GitHubExecution binds expected SHA, idempotent read-only recovery; live owner dispatch needed. |
| AS-24 | R | GitHubCandidateEvidence bounds ZIP and verifies actual receipt, reviewed SHA, run/attempt, candidate artifact and patch digests. New JVM tests and real authorized dispatch/artifact pending. |
| AS-25 | R | Host exact reviewed commit/ref and non-force publication reconciliation; no actual push tested by fixtures. |
| AS-26 | R | RelayUiTarget read-only selector preview and exact package/target state; real Accessibility trees, locale and OEM behavior pending. |
| AS-27 | X | Termux receipt binds inspected Git target; UI conversation identity remains owner-confirmed, not trusted remote identity. |
| AS-28 | R | NativePermissionRouter and TermuxRelay recheck permission/service; physical denial/revocation and builds. |
| AS-29 | R | MobileVoiceControls Hindi/English dictation and STOP actions; real recognizer and STOP acceptance. |
| AS-30 | R | Durable relay markers and distinct simulation/live screens; process death, reboot and OEM device behavior pending. |
| AS-31 | X | Local STOP and supported host/GitHub cancel, ambiguous Termux/UI outcome unreconciled; no supported remote cancel established. |
| AS-32 | R | Bounded durable per-run/per-nonce intent and accepted evidence, full digest/base/exit in recovery, contiguous run/nonce validation, corrupt acknowledgement blocked. No automatic resend or continuation from ambiguous remote outcome; device recovery pending. |
| AS-33 | R | Bounded watchdog and visible phase/terminal reason; physical lifecycle and pause expiry. |
| AS-34 | R | RelaySetupStore encrypts owner-saved route/repo/branch only, activation not persisted; real Keystore and rotation needed. |
| AS-35 | P | Resource-ID provider setup statuses, safety copy, credential consent, route labels, catalog quantities, typed readiness/reason/mode in en/hi/ar/ko. Detailed result/simulation, role matrix, billing and other experimental diagnostics still include English; device TalkBack/font/IME/small-screen instrumentation not fully verified. |
| AS-36 | R | Encrypted ProviderSettingsStore, backup keys off, per-profile replacement; device invalidation and remote revoked session behavior. |
| AS-37 | P | Credential destination and account binding, re-consent, redirects denied, sensitive view/raw credential filtering and bounded fixed prior outcomes; real clipboard, provider and Android privacy acceptance pending. |
| AS-38 | R | Enrollment state and sanitized bounded owner-local operation intents; physical rotation/unpair and UI walkthrough. |
| AS-39 | P | Reviewed strict runtime/root plugin locks, selected artifacts and per-component POM/module checksums, cross-config identity, SBOM/license/OSV. Independent trusted hashes and full licensing acceptance still owner-dependent. |
| AS-40 | P | R8 usage/mapping attribution, exact installed APK and on-demand own-package storage counters, owner baseline comparison with device/variant/signer and recomputed medians. Cannot establish real device performance/energy or safe pruning without measurement. |
| AS-41 | R | Adaptive polling/capture counters; real long-thread CPU/energy baseline pending. |
| AS-42 | V | set_release_identity centralizes narrow release identity with prior verified CI; no new acceptance claim. |
| AS-43 | P | Schema 4 owner acceptance, exact signed artifact identity, localized variant activation and supplied clean UI observer; actual API30–36 signed emulator/device, Accessibility/voice/STOP/Termux/coding results NOT_RUN. |
| AS-44 | R | Both workflows define API30–36 emulator matrix, explicit signing authorization required; OEM test pending. |
| AS-45 | X | Explicit workflow dispatch/environment/signer gate; actual required reviewer and repository settings owner-dependent, not altered. |
| AS-46 | X | Ten unconditional PR/main workflows; 12 unique proposed required contexts. Actual ruleset and main-push CI require owner configuration and merge decision. |
| AS-47 | R | Fixture readiness/exchange separate deadlines and redacted diagnostics. Historical intermittent failure cause remains unproven. |
| AS-48 | R | device_acceptance verifies exact APK/cert/source metadata and owner attestations separately; trusted artifact retrieval/device needed. |
| AS-49 | R | Parent 106abd2 Stable/Core unsigned workflows successful; independently reviewed checksum and explicit signing/install/publication gates. New exact-head checks and any signed result pending. |
| AS-50 | R | Bounded decoded body/SSE units and Claude redirect guard; real provider oversized/partial responses pending. |
| AS-51 | R | Replay-safe ledger rotation, capped test/developer scratch (128 MiB), kernel total persistent volume cap of 2 GiB each for workspace, CLI state and host/Termux state with 32 MiB admission reserve; deny system/ambiguous/nested/subdir bind mounts, recheck before CLI and within developer namespace. Owner must provision supported volumes and verify actual native capacity/ENOSPC/reboot; no universal phone quota or live claim. |
| AS-52 | R | Generic supervision labels, separate patch consent and no raw recovery prompts/patches. Real screen and destination redaction assessment pending. |
| AS-53 | R | Mock background capability restricted to supported mobiletest variant; parent 106abd2 mobiletest/mobileagent passed. Device acceptance and exact new CI pending. |
| AS-54 | R | Pre-launch role/parallel minimum/worst-case call budget; live calls depend on account and usage. |
| AS-55 | R | Fixed Mistral /v1/ endpoints and local request fixtures; actual Mistral inference requires owner-authorized account. |

**Release decision:** not cleared. Remaining P items are not falsely closed; unsupported external contracts, independent provider billing/trust, residual translation and device verification require additional evidence or implementation. Owner provisioning is a new prerequisite; ordinary Android storage cannot be assumed compatible. Exact new-head checks still required.

---

# AgentSetu — continuation of AS-01–55 remediation (release not cleared)

**Date:** 2026-12-30 IST. **PR:** [#24](https://github.com/rsssss00123654-web/AgentSetu/pull/24).
Verified parent `e9352164d7e451d5f61a8c28b713bf821a6fdd4b`: all ten pull-request
workflows passed, including Stable/Core unsigned builds, Phase 1 and both
mobile variants. Run IDs: Phase 0 52734260886, Phase 1 52734260830, Phase 2
52734260866, Phase 4 52734261072, host 52734260914, runner 52734260900,
mobiletest 52734260838, mobileagent 52734260916, Stable 52734260822, Core
52734260915. Parent success does not certify this new source batch.

## Follow-up model matrix and provider localization

Commit `77bcdb036b012a677d046694ef22c3ee1830da90` was pushed with the
ten-finding batch below. Its Phase 2 (52741207069), Phase 4 (52741207007),
host (52741206975) and runner (52741207074) passed, including mandatory
positive native scratch preflight in the host job; six other checks were
still running at this snapshot. Additional AS-13 code now compares all
explicitly selected models in one bounded three-role matrix, one shared
durable run/call/token budget, stopping across models at unknown usage or
limits. Tests cover exact selected order, six-request success, insufficient
budget and stopping before other profiles. Text-only capability remains an
explicit design limit; this is not live tool/vision evidence. Additional
AS-35 safety/consent, model selection, API-key setup and 17 typed health
statuses plus two formatted messages use Android resources in en/hi/ar/ko.
The localization fixture now checks every new resource and format slot.
Phase 1 localization suite 4/4; exact new Android CI required. Other
detailed diagnostics remain untranslated and actual TalkBack/IME/font
behavior is still external.

## Latest code remediation and remaining verification

| Finding | New source change and regression | Boundary still open |
| --- | --- | --- |
| AS-13 | Expire synthetic capability/role comparison and catalog evidence when profile, credentials, plan account or limits change. | Authenticated per-model capabilities still need owner-authorized accounts; no tools/vision support inferred from text. |
| AS-14 | Keep exact compatible provider IDs, normalize Gemini only; deduplicate, detect body and HTTP continuation hints, cancel catalog HTTP call on coroutine cancellation. | Unknown pagination contracts are reported partial/unknown; never follow server URLs or guess cursor protocol. |
| AS-15 | Same-destination provider spend-limit refusal across profile/run replacement for current UTC day; next-day admission still requires fresh explicit authorization. | Universal hard dollar cap and provider-side billing guarantees are not available. |
| AS-16 | Live owner reconciliation requires a distinct exact-attempt record digest, explicit confirmation and destination fingerprint; duplicate digest within retained ledger rejected. | Owner evidence is not independently authenticated, no universal per-attempt billing API proven. |
| AS-35 | 35 localized execution-route/storage resources in English, Hindi, Arabic, Korean; radio semantics and minimum touch target. | Other experimental provider/diagnostic literals and actual small-screen, TalkBack, font and IME testing remain. |
| AS-37 | Credential-shaped raw values and sensitive view IDs block supervised prompts and actions; prior action result must be a fixed local outcome. | Actual platform clipboard/account/provider privacy verification remains external. |
| AS-39 | Per-reviewed-component POM/module checksum required before Gradle, inconsistent cross-configuration binary identity rejected. | Independently reviewed artifact and metadata hashes and licensing evidence must be supplied; do not self-certify candidate output. |
| AS-40 | Own-package Android storage counters on demand without extra usage access; owner performance baseline comparison validates variant/device fields/signer and recomputes medians. | Actual signed device storage/startup/PSS/energy and dependency reachability acceptance remain NOT_RUN. |
| AS-43 | Localized activation-boundary observer rejects duplicate routes and Core mobile route; schema 4 owner acceptance requires exact supplied signed artifact metadata and Mobile Agent clean UI tree observation. | Owner-supplied XML is not independently tied to hardware; actual voice, Accessibility, live coding/Termux, STOP and API 30–36 device tests remain NOT_RUN. |
| AS-51 | Host and Termux disposable developer scratch use 128 MiB kernel-backed tmpfs, mandatory native preflight proves size and non-persistence. Termux sampled growth includes CLI auth state and uses FD-based no-follow traversal. | Persistent developer workspace and CLI state use sampled aggregate guards, not an instantaneous hard filesystem quota; owner kernel/device must support native isolation. |

AS-08/27/31 still lack supported authenticated direct remote task identity or
cancellation contracts; explicit official UI handoff and read-only recovery
remain fail-closed. AS-45/46 require owner repository settings verification.
No changes to branch protections were made. Latest code retains the distinct
AS-01–55 classifications below; only AS-42 narrowly historically verified.
No signing, installation, live requests, provider account access, publishing
or merge was performed.

## Regression evidence

Local suites: host 78 passed / 1 unsupported Landlock skip; mobileagent 30;
Phase 1 24; Phase 2 79; Phase 4 54; release 14; runner 9. Total 288 passed,
1 skipped. Targeted Phase 4 performance and device acceptance reruns passed
4/4 each after final edits. Git whitespace checks clean. The new Kotlin code
and mandatory positive tmpfs probe require exact new CI; local Android SDK,
Gradle and native Landlock are unavailable. This is not independent security
testing. The following previous detailed 55-row audit is historical; the
ten rows above supersede its statements for changed findings.

---

# AgentSetu — fresh verification report (release not cleared)

**Audit date:** 2026-12-30 (IST). **PR:** [#24](https://github.com/rsssss00123654-web/AgentSetu/pull/24), draft, branch `feat/complete-audit-remediation`.
**Latest reviewed Android/code commit:** `7cf4f550e3574d37e6da5de42440489b1fef7bba`. This report also covers subsequent offline relay UI observer, its tests and documentation in the same report commit. The original audit base is `913b93bef07be763702861e72121bc6fc8a6be74`. Git history and the earlier report below preserve prior evidence.

This is a fresh **same-reviewer source/evidence re-audit**, not independent security testing, live acceptance or a merge/release approval. All 55 findings were reclassified against the current sources, added changes, historical evidence and the exact-head CI snapshot. No provider/account login, paid requests, real remote execution, device access, signing, publication, settings change or merge occurred.

## Latest CI and corrections

| Reviewed PR head | Observed checks | Disposition |
| --- | --- | --- |
| 519cc0e | Ten applicable workflows passed | Historical all-green baseline, not the new head |
| 5a5918d | Host positive native benchmark fixture could not traverse reviewed helper directory; Android missing translations | Fixed private root staging and translated resource coverage; no suppressed lint |
| 7a59f26 | Five successful: Phase 0 52731371970; Phase 2 52731371906; Phase 4 52731371926; host 52731371979; isolated runner 52731371887. Three failed: Phase 1 52731371797, mobiletest 52731371899, mobileagent 52731371877. Core 52731371829 and Stable 52731371894 still in progress when checked. | Positive native scope fixture passed. Phase 1 job 163205849625 specifically reports MissingTranslation in ar/ko for relay_safety.xml. |
| 7cf4f55 | Phase 2 52733850017, Phase 4 52733849913, host 52733849994, isolated runner 52733849924 passed; Phase 0 52733850204, Phase 1 52733849922, mobileagent 52733849919, mobiletest 52733850076 in progress; Core 52733849944 and Stable 52733850262 pending at this snapshot | Exact new Android and unsigned release CI not yet confirmed. Do not count pending as pass. |

New code fixes: 44 Arabic and 44 Korean localized safety resources; role probe binds role and unique challenge, distinguishes a structurally valid reply from adoption; interrupted reservations settle conservatively as UNKNOWN for manual reconciliation, not as free/failed or eligible for retry; cached input and wire counters also reported for in-memory fixtures; multi-run event order and globally unique nonce checked, corrupt history cannot be acknowledged and digest/base identity is visible. The offline relay tree observer is limited to one owner-supplied clean fixture, exact Mobile Agent package, disabled Start and enabled visible STOP, and checks all four supported locales. It does not perform or verify actual remote STOP or Android permissions.

## Local regression evidence (latest reviewed sources)

All seven Python suites ran via `python -m unittest discover -s scripts/<suite> -p 'test_*.py'` with exit 0.

| Suite | Passed | Skipped |
| --- | ---: | ---: |
| host | 77 | 1 |
| mobileagent | 29 | 0 |
| phase1 | 23 | 0 |
| phase2 | 79 | 0 |
| phase4 | 52 | 0 |
| release | 13 | 0 |
| runner | 9 | 0 |
| **Total** | **282** | **1** |

Host skip is the unsupported local Landlock syscall; the mandatory positive native CI on 7a59f26 and 7cf4f55 is separate. The release observer suite additionally reran 13/13. New Kotlin regressions were added but local Android SDK/Gradle are absent; new compiler, JVM, lint and unsigned artifact results are CI-dependent. Git whitespace checks passed. No fixture evidence is promoted to an authenticated result.

## Fresh AS-01–AS-55 disposition

**R** = remediation code present, exact CI and/or external verification still required; **P** = residual implementation/assurance or missing trust/evidence, not closed; **X** = external contract/authority/configuration required; **V** = narrow historical finding verified, exact latest CI still required. These are disjoint and cover all 55 IDs.

Counts: **39 R, 10 P, 5 X, 1 V**.

| ID | Disposition | Current source/evidence and unresolved boundary |
| --- | --- | --- |
| AS-01 | R | ProviderHealth unique role/challenge probe, RoutingDiagnostics and durable usage; original missing Planner response needs affected live account/device. |
| AS-02 | R | Role readiness plus distinct valid reply/eligible adoption states; same-model unique Developer challenge, usage-unknown blocks Reviewer. Reproduce original live failure. |
| AS-03 | R | 90s shared role deadline, bounded session/stream; real HTTP timing and cancellation pending. |
| AS-04 | R | API advice is not Developer execution in AutomaticRelayScreen/MobileAgentService; authenticate actual routes. |
| AS-05 | R | AutomaticUiRelay and Termux verify exact repo/branch/base/digest/test exit and bounded approved patch before continuation. Real authenticated loop/independent artifact review pending. |
| AS-06 | R | AgentSetuActivity separates simulation/live routes; advisory claims cannot authorize next executor task. Real loop pending. |
| AS-07 | R | MultiProviderEngine and RoutingDiagnostics govern ordered fallback/typed decisions; actual providers untested. |
| AS-08 | X | HostExecutionScreen official UI handoff is explicit; no source-supported direct existing ChatGPT Project/Codex Cloud submission contract established. |
| AS-09 | R | AuthorizedProviderServices scope/re-consent/refresh paths; owner OAuth and entitlement check last. |
| AS-10 | R | Profile fingerprint and subject/registration mutex binding; actual entitlement and account switching pending. |
| AS-11 | R | device_auth.py / HostDeviceProof challenge/key possession; actual Android Keystore and TLS pairing pending; no hardware-attestation claim. |
| AS-12 | R | Encrypted HostRecoveryStore and explicit renewal/reconciliation; device process death and re-pair required. |
| AS-13 | P | Same-profile unique per-role JSON challenge rejects wrong-role/stale responses; text-only role contract and meter tests. Authenticated model/capability matrix and supported tool/vision tests remain absent. |
| AS-14 | P | Claude bounded cursor walk partial/end; other typed catalogs and manual ID report unknown coverage. Provider-specific pagination completeness is not established against real endpoints. |
| AS-15 | P | ProviderLimitPolicy and bounded transport meter distinguish generation/ancillary/unclassified attempts and cached tokens; missing usage blocks dispatch. Universal hard money cap and actual provider billing are not established. |
| AS-16 | P | Shared usage ledger, exact destination, clock floor, provenance and cancellation-to-UNKNOWN; owner-entered evidence digest is not independent authenticated billing reconciliation. |
| AS-17 | R | Settled-run retention, bounded reusable staging and clock rollback guard; long-term physical storage, tampering/power-loss acceptance unverified. |
| AS-18 | R | First-request reasoning/stream-usage switches and fixed limits; no new automatic retry. Authenticated provider interoperability pending. |
| AS-19 | R | isolated_tests sandbox startup preflight, mandatory positive native CI on 7a59f26 and 7cf4f55 host; dedicated configured owner host not exercised. |
| AS-20 | R | Termux native boundary, read-only test candidate, capped tmpfs, network/PID/mount isolation, actual exit/receipt and native preflight. Android compatibility, CLI and callback still external. |
| AS-21 | R | Host and Termux exact CLI checks, disposable native preflight, JSONL terminal handling; owner OS/version/credential-free preflight required. |
| AS-22 | R | Landlock write rules plus read-only bubblewrap mount namespace, metadata and native preflight. Mandatory positive host CI passed; local syscall skipped, Termux/owner native and filesystem compatibility external. |
| AS-23 | R | GitHubExecution binds expected SHA, idempotent read-only recovery; live owner dispatch needed. |
| AS-24 | R | GitHubCandidateEvidence bounds ZIP and verifies actual receipt, reviewed SHA, run/attempt, candidate artifact and patch digests. New JVM tests and real authorized dispatch/artifact pending. |
| AS-25 | R | Host exact reviewed commit/ref and non-force publication reconciliation; no actual push tested by fixtures. |
| AS-26 | R | RelayUiTarget read-only selector preview and exact package/target state; real Accessibility trees, locale and OEM behavior pending. |
| AS-27 | X | Termux receipt binds inspected Git target; UI conversation identity remains owner-confirmed, not trusted remote identity. |
| AS-28 | R | NativePermissionRouter and TermuxRelay recheck permission/service; physical denial/revocation and builds. |
| AS-29 | R | MobileVoiceControls Hindi/English dictation and STOP actions; real recognizer and STOP acceptance. |
| AS-30 | R | Durable relay markers and distinct simulation/live screens; process death, reboot and OEM device behavior pending. |
| AS-31 | X | Local STOP and supported host/GitHub cancel, ambiguous Termux/UI outcome unreconciled; no supported remote cancel established. |
| AS-32 | R | Bounded durable per-run/per-nonce intent and accepted evidence, full digest/base/exit in recovery, contiguous run/nonce validation, corrupt acknowledgement blocked. No automatic resend or continuation from ambiguous remote outcome; device recovery pending. |
| AS-33 | R | Bounded watchdog and visible phase/terminal reason; physical lifecycle and pause expiry. |
| AS-34 | R | RelaySetupStore encrypts owner-saved route/repo/branch only, activation not persisted; real Keystore and rotation needed. |
| AS-35 | P | All 44 relay safety strings in en/hi/ar/ko with exact format slots, resource-ID recomposition, Next focus and fixed STOP. Other provider/diagnostic literals and complete TalkBack/font/IME/device acceptance remain. |
| AS-36 | R | Encrypted ProviderSettingsStore, backup keys off, per-profile replacement; device invalidation and remote revoked session behavior. |
| AS-37 | P | Destination/registration binding and exact consent, Claude redirects blocked, minimized labels, explicit re-consent. Real private clipboard/content redaction and broader cross-provider credential behavior remain unverified. |
| AS-38 | R | Enrollment state and sanitized bounded owner-local operation intents; physical rotation/unpair and UI walkthrough. |
| AS-39 | P | Strict runtime and root buildscript locks, reviewed coordinates, SBOM/license/OSV and trust-gated metadata/selected artifact hashes. Independent owner-reviewed checksums, complete license/asset clearance and exact release CI needed. |
| AS-40 | P | APK size/inventory, bounded streamed per-artifact R8 mapping/usage attribution and verified installed-base recorder; total device size, startup/PSS/energy and reachability evidence pending. No speculative pruning. |
| AS-41 | R | Adaptive polling/capture counters; real long-thread CPU/energy baseline pending. |
| AS-42 | V | set_release_identity centralizes narrow release identity with prior verified CI; no new acceptance claim. |
| AS-43 | P | Variant activation and supplied clean relay UI tree checks (all four locales), exact signer/APK identity and schema 3 physical owner scenarios. Actual authenticated workflow, Accessibility, speech, Termux and signed device runs remain NOT_RUN. |
| AS-44 | R | Both workflows define API30–36 emulator matrix, explicit signing authorization required; OEM test pending. |
| AS-45 | X | Explicit workflow dispatch/environment/signer gate; actual required reviewer and repository settings owner-dependent, not altered. |
| AS-46 | X | Ten unconditional PR/main workflows; 12 unique proposed required contexts. Actual ruleset and main-push CI require owner configuration and merge decision. |
| AS-47 | R | Fixture readiness/exchange separate deadlines and redacted diagnostics. Historical intermittent failure cause remains unproven. |
| AS-48 | R | device_acceptance verifies exact APK/cert/source metadata and owner attestations separately; trusted artifact retrieval/device needed. |
| AS-49 | R | Unsigned PR gates, explicit signing/install/publication authorization and verified independent checksum input; latest release CI pending. |
| AS-50 | R | Bounded decoded body/SSE units and Claude redirect guard; real provider oversized/partial responses pending. |
| AS-51 | P | Bounded ledger retention and staging, hard per-file and native test tmpfs bounds; sampled aggregate developer workspace/scratch guard is not instantaneous kernel quota. Owner device/storage measurements and enforceable aggregate quota remain. |
| AS-52 | R | Generic supervision labels, separate patch consent and no raw recovery prompts/patches. Real screen and destination redaction assessment pending. |
| AS-53 | R | Mock background capability confined to mobiletest; current variant Android CI/device verification pending. |
| AS-54 | R | Pre-launch role/parallel minimum/worst-case call budget; live calls depend on account and usage. |
| AS-55 | R | Fixed Mistral /v1/ endpoints and local request fixtures; actual Mistral inference requires owner-authorized account. |

## Release decision and next evidence

Release not cleared. In particular AS-13/14/15/16/35/37/39/40/43/51 still have explicit assurance or implementation limits, and AS-08/27/31/45/46 require supported external contracts or owner settings. AS-42 is narrowly verified only. Do not auto-continue unknown remote work, weaken sandbox preflight, self-certify trusted checksums, fake provider billing, or suppress lint. Exact-head Android and Stable/Core unsigned artifact CI must finish before considering release. Owner-authorized next steps: native Termux preflight on the actual device, trusted dependency metadata review, real GitHub artifact workflow and provider/billing matrix, API 30–36 and physical device acceptance (including process death, Accessibility, TalkBack/voice, STOP and redaction), independently verified branch/release protection, and ChatGPT OAuth login last. Signing, installation of a signed release, publication and merge require separate owner authorization.

---

## Historical verification snapshots (not current-head results)

# AgentSetu — fresh verification report (release not cleared)

**Audit date:** 2026-12-30 (IST). **PR:** [#24](https://github.com/rsssss00123654-web/AgentSetu/pull/24), draft, feature branch `feat/complete-audit-remediation`.
**Code candidate:** `435729acb46dcc4ff9e1a49bf47a58f9ab303814`,
tree `0494a0d48a70bc0c706539e146b231d23f970abf`, parent
`cc6bdc72fd03849b83cf42bb62c32a90496bdc83`. Original audit base:
`913b93bef07be763702861e72121bc6fc8a6be74`.

This is a fresh **same-reviewer source and evidence re-audit**, not independent
penetration testing or final live acceptance. The candidate includes 26 changed
files in this batch. The review cross-checked all 55 unique tracker IDs with the
current routing, authentication, ledger, host, relay, variant and CI boundaries;
examined failed job logs; ran seven offline Python suites and checked generated
variant source. The local executor lacks Gradle/Android SDK; it cannot run new
Android JVM tests, lint or builds. Do not interpret a fixture, a source claim,
a prior SHA's run or a pending workflow as a passing result on this candidate.
No sensitive credentials, paid/live requests, physical device operations,
signing, publication, repository settings mutation or merge were performed.

## CI evidence and defect correction

| PR head | Direct evidence | Result |
| --- | --- | --- |
| 23f0cc7 | Ten applicable workflows, see tracker | All ten passed on that historical head |
| 157f618 | Five Android jobs, see tracker | Missing coroutine launch import; corrected 55a79e4 |
| 55a79e4 | [Stable 52681184010](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52681184010), [Core 52681183998](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52681183998), [Phase1 52681183993](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52681183993), [Mobiletest 52681183986](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52681183986), [Mobileagent 52681183970](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52681183970) | All five failed compiling JVM tests, actual logs agree on unresolved termuxLoop and proof helpers. Phase2/4, host, runner passed. Phase0 cancelled on superseding head. |
| cc6bdc7 | Phase0 52681441293; Phase2 52681441301; Phase4 52681441284; host 52681441286; runner 52681441290 | Five successful; five Android runs in progress at audit snapshot |
| 435729a | Source candidate including restored helpers, exact reviewer digest and additional code fixes | New exact-commit CI pending; not a successful build claim |

On 55a79e4 the compiler diagnostics were found independently in all five
failed job logs (163035394240, 163035394244, 163035394269, 163035394567,
163035394288). The source test repair adds typed bounded Termux receipts and
review responses that echo the reviewed digest; the production receipt and
scope guards are not weakened.

## Local evidence

Command: `python3 -m unittest discover -s scripts/<suite> -v` separately for the
seven suites. Actual results:

| Suite | Passed | Skipped |
| --- | ---: | ---: |
| host | 77 | 1 |
| mobileagent | 24 | 0 |
| phase1 | 21 | 0 |
| phase2 | 79 | 0 |
| phase4 | 47 | 0 |
| release | 9 | 0 |
| runner | 9 | 0 |
| **Total** | **266** | **1** |

The host native Landlock test skipped on this executor's unsupported syscall;
fixtures still exercise input policy and fail-closed behavior. Phase 1 and
Phase 4 reran after their changed sources; shell syntax and Git whitespace
checks passed. A source check found all 55 tracker IDs unique and ordered and
all ten required PR/main workflows without path filters. The release fixture
checks that publication requires reviewed artifact hashes, but no such trusted
manifest is supplied. No test was removed to obtain a passing count.

## AS-01–55 re-audit

Disposition: **R** = remediation code path present, exact-commit CI and/or
stated external acceptance still required; **P** = remaining code/assurance
gap, not closed; **X** = requires an external authority, supported contract or
owner configuration; **V** = the narrow historical finding was verified on
prior applicable CI, new exact-commit CI still required. This categorization
does not promote a source implementation to complete product acceptance.

| ID | Disposition | Rechecked source/evidence and remaining boundary |
| --- | --- | --- |
| AS-01 | R | RoutingDiagnostics/ProviderHealth expose role state; reproduce missing Planner response with affected account/device. |
| AS-02 | R | Role readiness and shared usage route gate in AutomaticRelayScreen/ProviderProfiles; missing Developer response requires live reproduction. |
| AS-03 | R | 90s shared role deadline, bounded session/stream; real HTTP timing and cancellation pending. |
| AS-04 | R | API advice is not Developer execution in AutomaticRelayScreen/MobileAgentService; authenticate actual routes. |
| AS-05 | R | AutomaticUiRelay and Termux evidence require matching repo/branch/base/digest/test exit and complete authorized patch for continuation; fixed JVM fixture compilation, result pending. |
| AS-06 | R | AgentSetuActivity separates simulation/live routes; advisory claims cannot authorize next executor task. Real loop pending. |
| AS-07 | R | MultiProviderEngine and RoutingDiagnostics govern ordered fallback/typed decisions; actual providers untested. |
| AS-08 | X | HostExecutionScreen official UI handoff is explicit; no source-supported direct existing ChatGPT Project/Codex Cloud submission contract established. |
| AS-09 | X | AuthorizedProviderServices scope/re-consent/refresh paths exist; owner OAuth login last. |
| AS-10 | X | Profile fingerprint matches subject/registration under mutex; account entitlement and switching live verification. |
| AS-11 | X | device_auth.py and HostDeviceProof key possession; no hardware attestation or actual device TLS pairing. |
| AS-12 | R | Encrypted HostRecoveryStore and explicit renewal/reconciliation; device process death and re-pair required. |
| AS-13 | P | Same-profile text/JSON/usage role probe exists; no authenticated per-model tool/vision/capability matrix, text only by design. |
| AS-14 | P | Claude bounded cursor walk now reports partial/end; ModelDiscovery flags unknown generic coverage and manual ID. Other provider-specific pagination contracts not established. |
| AS-15 | P | ProviderLimitPolicy distinguishes counted/estimated/output/observed; no universal hard money cap or independent ancillary billing accounting. |
| AS-16 | P | Shared ledger, destination binding, usage provenance, durable clock-floor gate; trusted billing remains owner/provider dependent. |
| AS-17 | R | Settled-run retention, bounded reusable staging and clock rollback guard; long-term physical storage, tampering/power-loss acceptance unverified. |
| AS-18 | R | Explicit first-request reasoning/stream-usage switches for observed-only chat, no automatic retry; fixed caps cannot be weakened. Authenticated compatibility pending. |
| AS-19 | R | Bubblewrap isolated_tests plus startup probe; real configured Linux host/runner needed. |
| AS-20 | P | Termux scope, actual exit status, hard-link/executable refusal, bounded resource checks; same-UID native test FS/network isolation unproved. |
| AS-21 | R | Host native_sandbox_preflight, exact CLI versions, authorized live_acceptance; compatible owner environment needed. |
| AS-22 | P | scoped_writes Landlock ABI3+ on both developer paths plus existing sandbox; native syscall skipped locally, metadata/read/network not mediated by Landlock. |
| AS-23 | R | GitHubExecution binds expected SHA, idempotent read-only recovery; live owner dispatch needed. |
| AS-24 | R | GitHubCandidateEvidence artifact/receipt/patch digest and independent runner contract; real authorized candidate verification needed. |
| AS-25 | R | Host exact reviewed commit/ref and non-force publication reconciliation; no actual push tested by fixtures. |
| AS-26 | R | RelayUiTarget local read-only preview and typed target states; actual Accessibility trees, locale, OEM needed. |
| AS-27 | X | Termux receipt binds inspected Git target; UI conversation identity remains owner-confirmed, not trusted remote identity. |
| AS-28 | R | NativePermissionRouter and TermuxRelay recheck permission/service; physical denial/revocation and builds. |
| AS-29 | R | MobileVoiceControls Hindi/English dictation and STOP actions; real recognizer and STOP acceptance. |
| AS-30 | R | Service markers, distinct simulation, reconnect/status; actual Android process death/reboot. |
| AS-31 | X | Local STOP and supported host/GitHub cancel, ambiguous Termux/UI outcome unreconciled; no supported remote cancel established. |
| AS-32 | P | History archives 32 terminal/reconciled runs, nonce and marker preserved, no replay; full safe per-attempt durable checkpoint restoration remains incomplete. |
| AS-33 | R | Bounded watchdog and visible phase/terminal reason; physical lifecycle and pause expiry. |
| AS-34 | R | RelaySetupStore encrypts owner-saved route/repo/branch only, activation not persisted; real Keystore and rotation needed. |
| AS-35 | P | Hindi/Arabic/Korean/English relay resource coverage and IME layout improved, other English diagnostics and TalkBack/font/small-screen instrumentation not comprehensive. |
| AS-36 | R | Encrypted ProviderSettingsStore, backup keys off, per-profile replacement; device invalidation and remote revoked session behavior. |
| AS-37 | P | Exact consent scope, redirects disabled, transient keys and redaction; independent credential-origin binding across imported/changed configurations and physical clipboard/privacy review remain incomplete. |
| AS-38 | R | Enrollment state and sanitized bounded owner-local operation intents; physical rotation/unpair and UI walkthrough. |
| AS-39 | P | Runtime and root plugin strict locks, reviewed coordinates, artifact checksums, SBOM/license/OSV; independent trusted artifact manifests, pre-execution metadata authenticity, actual Gradle CI and license clearance missing. |
| AS-40 | P | Stable/Core baseline, archive group deltas, R8/shrinking, new owner physical startup/PSS recorder; actual device and dependency attribution/reachability needed before pruning. |
| AS-41 | R | Adaptive polling/capture counters; real long-thread CPU/energy baseline pending. |
| AS-42 | V | set_release_identity centralizes narrow release identity with prior verified CI; no new acceptance claim. |
| AS-43 | P | Emulator smoke and versioned owner physical acceptance; authenticated interaction/Accessibility/voice/Termux instrumentation remains incomplete. |
| AS-44 | R | Both workflows define API30–36 emulator matrix, explicit signing authorization required; OEM test pending. |
| AS-45 | X | Explicit workflow dispatch/environment/signer gate; actual required reviewer and repository settings owner-dependent, not altered. |
| AS-46 | X | Ten unconditional workflows and 12 unique proposed required contexts; owner ruleset/actual post-merge main evidence pending. |
| AS-47 | R | Fixture readiness vs exchange deadline, redacted errors; historical six failures/empty-log cause not established. |
| AS-48 | R | device_acceptance verifies exact APK/cert/source metadata and owner attestations separately; trusted artifact retrieval/device needed. |
| AS-49 | R | Build default unsigned, separate dispatch/sign/install gates and new trusted checksum gate for publication; new unsigned CI pending. |
| AS-50 | R | Bounded decoded body/SSE units and Claude redirect guard; real provider oversized/partial responses pending. |
| AS-51 | P | Timestamped v2 replay ledger, high-water clock, bounded per-file output and sampled aggregate resource guard; sampling not hard kernel quota or same-UID isolation. |
| AS-52 | R | Supervised control labels minimized, separate patch-sharing consent; real UI/payload redaction verification pending. |
| AS-53 | R | Background mock capability restricted to supported mobiletest variant; exact CI/device verification pending. |
| AS-54 | R | Pre-launch role/parallel minimum/worst-case call budget; live calls depend on account and usage. |
| AS-55 | R | Fixed Mistral /v1/ endpoint and contract fixtures; actual Mistral inference requires explicit owner authorization. |

## New issues or design decisions

- Missing test helpers were a real regression; all five Android failures were
  attributable to it on 55a79e4. New fixtures do not substitute a mock for actual
  native or authenticated execution.
- Root buildscript lock uses the verified coordinate inventory from two
  successful historical unsigned artifacts; the strict Gradle configuration is
  new and not yet runtime-proven on this candidate. Actual selected binary
  hashes are compared to separately reviewed manifests when supplied. A
  production publication dispatch deliberately fails closed with no reviewed
  manifest; the unsigned PR can collect evidence. SHA-256 matching is not
  an independent signature/publisher verification or full license audit.
- Termux samples workspace and temp-space growth while tests run. It refuses
  low free space/too many entries and kills the process group on violation, but
  cannot guarantee an instantaneous filesystem quota or prevent a same-UID
  process writing elsewhere. Do not run with unrelated secrets.
- Ledger clock rollback blocks new admission, not read/reconciliation. A
  manually cleared or restored ledger is not a trusted provider billing record.
- The device performance tool requires exact already-installed signed APK
  identity and explicit owner permission to restart an idle disposable device.
  Its fixture proves parsing and command selection, not actual startup/PSS.

## Release gate / next actions

**NOT READY FOR MERGE OR RELEASE.** First verify all ten workflows against the
new PR head, including Android JVM tests, strict Gradle lock resolution, lint,
unsigned package and manifest checks, selected artifact checksum report and APK
metrics. Correct failures from real logs. Then address the remaining P items
where safe source changes are possible and record independent publisher
metadata, native isolation and dependency reachability evidence. Actual owner
GitHub ruleset/required reviewer settings and main-push verification cannot be
satisfied by the workflow files alone. Authenticate provider/model/account and
billing checks and perform owner-authorized physical/emulator/device tests last.
Do not merge, sign, publish or invoke owner credentials without explicit
authorization. This is an evidence snapshot, not a claim AS-01–55 are closed.

### Follow-up CI verification

The initial published audit head `432817c4246baae4cb56330d83b6dc9f32faa03c` resolved the pinned Gradle plugins and compiled the Android test suite successfully. [Mobiletest run 52683037765](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/52683037765), failed job 163041502048, reported 2,098 tests completed: 2,096 passed, one failed and one skipped. The sole failure was `RelayUiTargetTest.previewReportsReadinessWithoutPrivateScreenLabels` at line 27. The fixture supplied placeholder text as actual composer text because its `hint` flag defaulted to false. The follow-up sets the empty composer's hint flag explicitly and keeps the real-draft case false; production draft detection is unchanged. At this snapshot Phase 2, Phase 4, host and native runner workflows passed. The other five workflows were running. The follow-up commit requires fresh exact-head CI; no merge or release clearance is inferred.

## Targeted continuation — AS-13, 14, 15, 16, 20, 22, 32, 35, 37, 39, 40, 43, 51

Baseline PR head `519cc0e25643a6d39ebf4e91eb6fa701de5826fa`: all ten
applicable pull-request workflows passed (Phase 0 52683936540, host 52683936575,
mobiletest 52683936543, Phase 2 52683936626, Phase 4 52683936518,
runner 52683936786, mobileagent 52683936562, Phase 1 52683936594,
Stable 52683936556 and Core 52683936560). This is historical baseline evidence,
not evidence for the new changes. First continuation code head:
`b35e0cc261ba57438e944c396295cdb6c78f579e`.

| Finding | New implementation and evidence boundary |
| --- | --- |
| AS-13 | Typed catalog contracts and role diagnostics; provider-specific authenticated matrix remains external. |
| AS-14 | Bounded catalog parsing, pagination/coverage and manual model path; unknown provider pagination is labeled unknown, not inferred complete. |
| AS-15 | Per-attempt transport dispatch accounting distinguishes generation, ancillary and unclassified requests; cached input is recorded. HTTP attempts are not provider billing. No universal money cap claimed. |
| AS-16 | Shared durable ledger records the new usage provenance; optional owner-supplied SHA-256 of a privately retained billing record does not authenticate that record or reconcile provider invoices independently. |
| AS-20 | Termux read-only candidate snapshot, network/PID/mount isolation, bounded test scratch and fail-closed native capability preflight. Real Android CLI authorization, callback and native compatibility remain external. |
| AS-22 | Add read-only mount namespace around Landlock content restrictions and require native preflight for metadata changes; Termux developer and test isolation are fail-closed. CI host native fixture failed on first continuation; diagnostics added to the disposable fixture only. |
| AS-32 | Bounded durable per-run and per-attempt intents/accepted reply checkpoints; read-only recovery and no automatic resend of ambiguous work; process death and remote state verification remain external. |
| AS-35 | English/Hindi relay safety disclosures, recovery statuses, setup controls and fixed STOP; explicit Next focus; Arabic/Korean existing strings remain, newer diagnostics may fall back to English. Device font, TalkBack and IME behavior are unverified. |
| AS-37 | Bounded account/credential-destination metadata and re-consent rather than silently attaching credentials to a different endpoint; private clipboard and destination behavior are not proven by local fixtures. |
| AS-39 | Exact Gradle verification metadata gate before publication and selected artifact SHA-256 cross-check. No independent trusted metadata/hash material generated by self-attestation; signing remains blocked until reviewed inputs. |
| AS-40 | Checksum-bound per-artifact R8 mapping and usage attribution with explicit ambiguous/unattributed classes; no safe removal claim. Existing physical startup/PSS recorder also records exact installed base APK bytes. Real runtime/energy and total installed storage measurements remain open. |
| AS-43 | Offline variant and activation-boundary assertions plus schema 3 owner physical acceptance of role, credential, selector, sandbox, large-font/IME/TalkBack, and recovery scenarios. Owner/device results remain NOT_RUN. |
| AS-51 | Native test scratch tmpfs size and read-only candidate, bounded snapshot, stream/file limits and replay-safe ledger rotation; developer aggregate workspace/scratch limit remains sampled, not an instantaneous kernel quota. Termux compatibility and CLI behavior remain external. |

Regression coverage is included in the Kotlin and Python source. The local host
does not implement the Landlock syscall; its native test is skipped rather
than reported passed. On first continuation, Phase 2 (52692090913) and Phase 4
(52692090926) completed successfully. Host fixture 52692090950 failed the native
scope preflight (job 163071023139); original failure did not include underlying
stderr, so its root cause is not established. New disposable test diagnostics
expose only bounded fixture stderr; no production diagnostic is expanded.
The actual native check remains mandatory. All other first-continuation runs
were in progress when this addition was prepared. New exact-head CI and
independent device/provider verification are necessary. No merge, sign, publish,
live authentication or external task execution performed.

### Next exact-head CI correction — December 30, 2026

At `4e4d50c2ea31dcc11c4bfb5bc91a226b9c66a0a7`, Phase 0, Phase 2 and
Phase 4 passed; the other seven workflows failed. All five Android jobs
(Core 52692581839, Stable 52692582117, Phase 1 52692581916, mobiletest
52692581962, mobileagent 52692581814) reached lint and failed the same
`LocalContextGetResourceValueCall` rule. Relay UI now uses configuration-aware
`stringResource` and stores message resource IDs rather than stale resolved
strings; dynamic voice status remains separate. No lint suppression.

Host run 52692581876, job 163072615114, reported
`bwrap: setting up uid map: Permission denied`. Production continues to block
when native capability is unavailable. CI tests this negative case explicitly,
and separately requires a successful real native metadata/content probe with
a root-launched bubblewrap on an ephemeral GitHub runner, all effective
capabilities dropped and no-new-privileges checked in the inner process.
This is not a claim of unprivileged owner-host support, nor an alternative
to the user's own preflight. The isolated candidate runner (52692581945)
uses a deliberately nested-user-namespace-disabled environment; the scoped
fixture now checks that nested isolation fails closed there, while the separate
host job retains the mandatory positive probe. Runner logs only the exit code,
not untrusted child output.

Earlier unsigned release runs at `b35e0cc` (Stable 52692090960, Core
52692091033) reached the dependency audit and failed on `Invalid R8 report`
while opening mapping, without reporting the reason. Valid ordinary reports
are now streamed up to 512 MiB, with a 1 MiB line ceiling, a class count
ceiling, byte-count validation and reason-specific errors; symlinks are refused
and mapping/usage byte counts recorded. This addresses the likely too-small
64 MiB bound; new CI must establish the actual outcome.

Local follow-up: Phase 1 23/23, Phase 4 52/52, runner 9/9, host 77/78
(one Landlock ABI test skipped on the current executor); `git diff --check`
clean. New Android JVM tests, lint/builds, the mandatory positive native
fixture and complete release evidence still require exact-head CI. No live
provider/account, phone, signing, publication or merge performed.

### Native check follow-up

At `5a5918d541a8abb1b32ba45b803b78b134c66632`, Phase 2
(52731024762), Phase 4 (52731024843), and the isolated native runner contract
(52731024837) passed. The ordinary host fixture suite passed with a single
explicit unprivileged-UID-map skip; the separate mandatory positive probe
(52731024749, job 163200333130) then failed because its capability-dropped
Python process could not traverse the runner-owned checkout to read the
helper. The follow-up stages the byte-identical reviewed helper in a
root-owned private disposable fixture before launching; it does not change
checkout permissions, skip the positive check or alter production UID policy.
All other checks on that head were still running at the time of follow-up.

The Termux wrapper now exposes an explicit local `--check-native` command:
temporary fixtures only, no provider/CLI/config/repository access or replay
ledger changes. The three-file installation/upgrade requirement and fail-closed
native capability checks are documented; unsupported Android kernels should
use the authorized Linux host route. This does not verify the owner's actual
device or CLI sandbox. New Termux fixture covers successful return and failing
preflight without residual files or nonce consumption.
