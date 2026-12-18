# Phase 0 verification follow-up

PR #1 audit merged as 76d68f46b12e49a17778f07d169d5d2bdd76cc07. The baseline stays pinned to OpenPhoneUse de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad. No feature implementation or upstream source import has occurred.

## Build and dependency verification

The first AgentSetu CI run [50335970300](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/50335970300) checked out the pinned source and JDK 17 successfully, but failed before Gradle ran: Ubuntu 26.04 runner did not have sdkmanager on PATH. The workflow is corrected to use Ubuntu 24.04 and the pinned android-actions/setup-android v4.0.4 commit be39fa834029ff78f1a44aa3bb0819b8fc2bd8fd with platform 37. The second run [50336465721](https://github.com/rsssss00123654-web/AgentSetu/actions/runs/50336465721) reached SDK provisioning but failed because the package is published as platforms;android-37.0, not platforms;android-37. Corrected to the minor-qualified package name; see [runner image issue 13859](https://github.com/actions/runner-images/issues/13859). The replacement run must be inspected before recording a pass.

The verification scripts capture Gradle build logs, JUnit XML, lint, resolved debug/release/test dependency component coordinates, POM license declarations, available AboutLibraries notices, merged manifests and APK checksums. POM declarations and generated metadata are not a full license clearance or vulnerability scan. Review missing/inherited declarations, transitive licenses and assets before distribution. No personal credentials are passed to CI, and upstream remains untouched.

## Additional Codex protocol verification

Generated the installed app-server JSON schemas from Codex CLI 0.172.0-alpha.2 successfully. The offline probe verified initialize but thread/start failed in this restricted environment while the sandbox tried to create a loopback network namespace (bwrap NETLINK_ROUTE operation not permitted). See [offline-protocol-followup.log](offline-protocol-followup.log). Do not disable sandbox or change OS security settings as a shortcut.

The next test is on an owner-controlled supported Linux host (e.g. the user's Google Cloud VM), using a dedicated Codex home and explicit user login. This validates one actual bounded coding task using normal CLI authentication; it is not proof of AgentSetu's own SIWC registration or existing ChatGPT conversation access.

## VM instructions

Use the existing VM SSH access. The official Codex CLI must already be installed on the VM. Check `codex --version`; if missing, follow [OpenAI's installation documentation](https://developers.openai.com/codex/cli/). Do not install unofficial packages or copy tokens from another app.

```bash
mkdir -p ~/projects
cd ~/projects
git clone --branch ci/phase-0-verification https://github.com/rsssss00123654-web/AgentSetu.git AgentSetu-phase0
cd AgentSetu-phase0
python3 scripts/phase0/probe_app_server.py
```

The offline run must report both initialize and thread_start PASS. If the Linux sandbox fails, stop and investigate the supported environment; do not use danger-full-access.

Then make a new dedicated Codex authentication directory with restricted permissions (avoid reusing existing project's configuration or MCP tools):

```bash
install -d -m 700 "$HOME/.agentsetu-codex-smoke"
export CODEX_HOME="$HOME/.agentsetu-codex-smoke"
codex login --device-auth
codex login status
python3 scripts/phase0/probe_app_server.py --live | tee phase0-probe-result.txt
```

Complete device authorization yourself in the official login flow. This uses one actual model task, can consume plan usage, and creates only a temporary test repository and a synthetic smoke.txt file. The test will stop without approving any escalation. Send only the short output, not token files or credentials. Expected success indicators: initialize=PASS, thread_start=PASS, turn_status=completed, file_evidence=PASS, live_coding_smoke=PASS. The temporary repository is removed after the test.

Remaining gates: Android device install/permissions; actual app-specific SIWC flow, account/plan entitlement, token renewal, and structured turn/correction/approval/resume. These require authorization and a subsequent minimal app integration proof. A successful CLI probe is not a substitute for those gates.
