# Execution modes — experimental VM-optional routes

AgentSetu offers explicit navigation in Core, Mobile Test and Mobile Agent.
Choosing a route does not submit a task. The offline preview is unchanged.

| Route | Implementation | Host requirement |
| --- | --- | --- |
| Direct advisory | Five bounded Planner → Developer draft → Reviewer → revision → final review stages with the existing provider routes | No coding host |
| GitHub Actions | Dispatch one approved workflow, durable receipt, reconcile status and cancel | GitHub runner, no personal VM |
| HTTPS Codex host | Existing manual and automatic coding loop, two supported CLI version candidates | Compatible isolated Linux host, not necessarily VM |
| Mobile relay / Termux | Existing Mobile Agent wrapper with version, JSONL and process guards | Compatible Termux/CLI; no personal VM |
| Smart selection | Fixed priority among available setup screens; preflight fallback policy never downgrades actual execution to advice | Depends on chosen route |
| Codex Cloud | Feasibility assessment; direct subscription-authenticated mobile task dispatch not verified | Official Codex UI separately |

No new package IDs, signing changes, Android permissions or automatic
publication. Core does not expose local mobile relay controls. No automatic
cross-engine fallback after an external task was dispatched, even if the
result is unknown. A model draft or runner conclusion alone is not verified
code evidence. Existing manual and automatic host modes remain available.

## Direct AI advisory

Set all three role routes in AI provider settings and select Enable live AI.
Open Execution mode → Automatic advisory loop. Review all destinations,
including configured FALLBACK, SMART_AUTO, PARALLEL or COMBINED routes.
Authorize the bounded goal; up to five stages run in sequence with at most
one revision. Prior output is forwarded as untrusted context to the approved
roles. The existing durable provider journal records attempts and observed
tokens, not prompt/response text. One in-flight role stage may exceed the
remaining token threshold. Unknown usage or ambiguous results stop. Pause
waits at a role boundary; STOP cancels local waiting/calls, not guaranteed
provider cancellation. A five-minute deadline includes pause time. Drafts
are session-only, never applied, executed or marked accepted by this route.
There is no automatic replay after app death. To start a new run explicitly
inspect and reconcile any prior uncertain operation.

## GitHub Actions (no personal VM)

1. In a disposable repository, prepare an owner-reviewed workflow on the
   default branch with workflow_dispatch string inputs named
   agentsetu_request_id and goal and run-name set to AgentSetu followed by a
   space and the request ID. The selected feature branch's workflow and
   checked-out code must also be reviewed. Do not supply secrets as inputs.
   The included agentsetu-runner-fixture.yml is a starter test-only workflow:
   it runs fixed Host and Termux fixtures without models, credentials or
   code changes. It becomes dispatchable when present on the default
   branch; review and merge separately. Obtain the numeric workflow ID
   from the GitHub workflow list or REST API.
2. Use an owner-created fine-grained GitHub token scoped to the test
   repository, Actions write (includes read). Enter it on the phone only.
   AgentSetu does not store it in settings, send it to AI, or expose it in
   logs. Requests go exclusively to api.github.com (TLS platform trust,
   no redirects or automatic retries).
3. In Execution mode → GitHub Actions runner enter exact repo, numeric
   workflow ID, feature branch and a non-sensitive bounded goal. Authorize
   one dispatch. The app persists intent before POST, then stores the
   returned numeric run ID using API version 2026-03-10 and
   return_run_details. A 204, unexpected body, timeout or lost response is
   uncertain and must never be blindly retried.
4. Refresh/reconcile status. If no ID came back, obtain one from GitHub's
   Actions UI using the displayed request title; enter it manually.
   The run's ID, repo, workflow, branch, event and title must match.
   View commit SHA, status and conclusion. A cancellation request is not
   proof of cancellation; refresh until GitHub reports a terminal state.
   Only a verified completed run can clear the receipt. If no run can be
   identified, the app remains blocked rather than silently retrying.
5. Inspect the actual run's logs, artifacts and Git changes independently.
   The provided fixture is test-only. For real coding, separately install
   and authorize a trusted coding-agent workflow on a disposable branch,
   with its own scoped credentials, environment isolation, bounded goal
   handling and test/evidence policy. Never interpolate prompts into shell
   source, expose secrets to repository scripts or auto-merge. AgentSetu
   cannot certify arbitrary workflow behavior or enforce its billing cap.

The Android dispatcher is not itself a hosted Codex execution engine. It
does not install a workflow into another repository, download artifacts,
apply patches or implement an automatic reviewer-driven runner loop.
GitHub Actions does not support actual pause/resume of a running job via
this adapter; STOP requests cancellation and status reconciliation.
Official API documentation:
https://docs.github.com/en/rest/actions/workflows?apiVersion=2026-03-10
https://docs.github.com/en/rest/actions/workflow-runs?apiVersion=2026-03-10

## Codex CLI / Termux compatibility

Both host modes use the same command builder. Exact versions
0.172.0-alpha.2 and experimental 0.177.4 are recognized; strict config
on the latter retains sandbox/approval settings. The Termux wrapper uses
the same version policy, refuses unknown or mixed final-message phases,
and kills its local process group after completion/timeout. The old
untagged single-message response contract remains supported.
Owner's read-only VM smoke test is not proof of workspace-write security,
Termux compatibility, real provider cancellation or Android operation.

The user's inspected CLI advertises exec --cloud and --env. This does
not prove a direct Android subscription-authenticated task-submit/status/
cancel API or the cloud environment's safety policy. The public Agents API
is a different credentialed integration, not an automatic entitlement to
ChatGPT Codex Cloud. No private endpoint, tokens from another app, or
unverified cloud CLI sandbox assumptions are introduced. Use the official
Codex interface for cloud tasks until a supported integration, explicit
data consent and real environment-specific approval/evidence contract
can be reviewed.

## Validation

```sh
python3 -m unittest discover -s scripts/host -v       # 32 passed
python3 -m unittest discover -s scripts/mobileagent -v # 7 passed
python3 -m py_compile scripts/host/*.py scripts/mobileagent/*.py
```

39 offline Python fixtures passed locally. Added Android unit tests for
route selection, GitHub receipt identity, bounded advisory sequencing and
ambiguous result rejection; Android SDK/Gradle unavailable locally, so
compilation and these JVM tests require CI. No credentials or actual
provider/GitHub runner calls used in local tests. No APK or release made.

Remaining gates: Android CI, real disposable GitHub workflow dispatch and
cancel/recovery, actual model/advisory stage and token reporting test,
real Termux/native CLI sandbox, live host, direct Codex Cloud integration
if supported, and genuine end-to-end coding runner loop. Hard provider-side
currency cap and safe remote cancellation are not claimed.
