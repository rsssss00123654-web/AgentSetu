# AgentSetu

**Connect. Plan. Code. Review. Repeat.**

AgentSetu is an open-source, Android-first project for coordinating AI-assisted software development. Its goal is to connect a planning/review agent with a coding agent so that developers can delegate bounded tasks, inspect evidence and continue development without repeatedly copying prompts and results.

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Status: experimental](https://img.shields.io/badge/status-experimental-orange)

> **Project status:** Offline preview, gated direct AI and coding host integrations, and experimental signed Mobile Agent releases are available. Physical-device and live integration acceptance remain open. A separate reduced-permission Core test APK has also been published; see [Core release and security review](docs/CORE_RELEASE.md).

## Planned workflow

1. Configure a repository, branch, goal, acceptance criteria and usage limits.
2. A planner proposes one bounded development task.
3. A coding bridge submits the task to the developer agent and observes its actual result.
4. A reviewer checks changed files, test evidence and scope; it accepts the task or requests corrections.
5. AgentSetu records a checkpoint and proceeds, pauses or stops according to the configured policy.

```mermaid
flowchart TD
    U[Developer configures goal and limits] --> O[Local workflow controller]
    O --> P[Planner]
    P --> D[Coding bridge]
    D --> E[Collect results and evidence]
    E --> R[Reviewer]
    R -->|Correction or next task| O
    R -->|Complete| C[Checkpoint and stop]
    O -->|Approval, pause or stop| U
```

## Intended MVP

- Android-first Kotlin and Jetpack Compose application.
- One repository, one active workflow and bounded task cycles.
- Persistent progress, pause/resume, cancellation and duplicate protection.
- Explicit approvals, scoped permissions and usage, time and cost limits.
- Prefer supported structured Codex integration on an eligible execution host; evaluate existing ChatGPT/Codex UI relay only if supported and permitted.
- Manual and mock bridges for safe testing and fallback.

AgentSetu will not bypass provider quotas, ingest credentials from other applications, automatically merge protected branches, or silently switch to paid APIs. Provider access may require an eligible account, explicit authorization, API billing or a supported host.

## Development roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Pin and audit upstream, verify license, build and integration feasibility | Static audit and baseline CI pass; live verification deferred |
| 1 | Minimal Android core, independent branding, local workflow and mock bridges | Offline core merged and CI verified |
| 2 | Implement and validate one real coding integration | Gated adapter code merged; live acceptance deferred |
| 3 | Safety, recovery, approvals and limits | Offline approval, STOP and guarded host probe merged; real routing deferred |
| 4 | Android tests, CI, documentation and signed release | Experimental signed APKs and emulator install/update CI verified; physical-device, live and final security acceptance pending |
| 5 | Additional integrations and features after a working MVP | Future |

## Getting started

Clone the repository:

```sh
git clone https://github.com/rsssss00123654-web/AgentSetu.git
cd AgentSetu
```

To build the offline preview from this repository alone, use JDK 17 and Android SDK 37.0 and run `bash scripts/build_android.sh offline baseline`. For the experimental mobile agent, use `bash scripts/build_android.sh mobileagent baseline-mobile` instead. The launcher checks and copies the committed pinned Android source, applies the variant overlay, and runs its Gradle wrapper. Gradle/SDK dependencies may still need network access; no external source checkout is required. See [Phase 1 build instructions](docs/PHASE1_OFFLINE.md). No account or paid service is needed to simulate a workflow. Experimental signed Mobile Agent APKs are published under [Releases](https://github.com/rsssss00123654-web/AgentSetu/releases); The separately signed [Core test release](https://github.com/rsssss00123654-web/AgentSetu/releases/tag/core-v1.0.3) is also available. These are experimental prereleases, not evidence of live integration or physical-device acceptance. The full pinned Android build source and wrapper are committed under `vendor/openphoneuse/`; the variant-specific `app/` and `gradlew` are generated in the new build directory rather than duplicated at the repository root.

Run the local Python regression suites without Android SDK or Gradle:

```sh
for suite in host mobileagent phase1 phase2 phase4 release runner; do
  python3 -m unittest discover -s "scripts/$suite" -v || exit 1
done
```

The Phase 1 Python tests use synthetic JUnit reports; actual Android unit tests still require a materialized Gradle build.

## Design and contributions

- [Blueprint](BLUEPRINT.txt) — original design specification; historical observations are subject to re-verification.
- [Phase 0 baseline results](docs/audit/phase0-results.md) — verified CI and dependency evidence.
- [Phase 2 adapters](docs/PHASE2_ADAPTERS.md) — gated integration code and live verification boundaries.
- [Advanced reuse (AS-01–AS-08)](docs/ADVANCED_REUSE.md) — gated auth/catalog, durable usage, scoped tools, automatic mock run, history and streaming/background preparation.
- [Execution modes (VM optional)](docs/EXECUTION_MODES.md) — explicit route selector and experimental CLI compatibility.
- [Multi-provider AI engine](docs/MULTI_PROVIDER.md) — offline profile settings, five advisory routing modes and deferred live activation.
- [Phase 4 release preflight](docs/PHASE4_RELEASE.md) — build evidence, dependency/secret checks and owner-operated device/release guidance.
- [Privacy and usage](docs/PRIVACY_AND_USAGE.md) — current offline behavior and provider limitations.
- [Phase 3 safety](docs/PHASE3_SAFETY.md) — approval and stop guarantees in the offline preview.
- [Phase 0 reuse audit](REUSE_AUDIT.md) — pinned source inventory, risks, build and integration evidence.
- [Upstream and attribution](UPSTREAM.md) — proposed reuse strategy and verification status.
- [Contributing](CONTRIBUTING.md) — development workflow and review expectations.
- [Agent instructions](AGENTS.md) — repository-specific guidance for coding assistants.
- [Security policy](SECURITY.md) — private vulnerability reporting.
- [Code of conduct](CODE_OF_CONDUCT.md) — community expectations.
- [Changelog](CHANGELOG.md) — project changes.

Ideas and non-sensitive bugs are welcome in [GitHub Issues](https://github.com/rsssss00123654-web/AgentSetu/issues). Please discuss major architectural changes before implementation.

## License and attribution

AgentSetu's original work is licensed under the [MIT License](LICENSE). The project plans to reuse relevant components from [OpenPhoneUse](https://github.com/joungminsung/OpenPhoneUse), licensed under MIT. The build-required upstream source is vendored at a fixed commit and its MIT license is preserved; see [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES).

AgentSetu is an independent community project and is not affiliated with or endorsed by OpenAI or OpenPhoneUse.

