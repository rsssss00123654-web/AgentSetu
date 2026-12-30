# Execution modes — experimental VM-optional routes

AgentSetu offers explicit navigation in Core, Mobile Test and Mobile Agent.
Choosing a route does not submit a task. The offline preview is unchanged.

| Route | Implementation | Host requirement |
| --- | --- | --- |
| Direct advisory | Five bounded Planner → Developer draft → Reviewer → revision → final review stages with the existing provider routes | No coding host |
| GitHub Actions | Dispatch approved workflow, durable receipt, status/watch/cancel; bounded experimental coding runner included | GitHub runner, no personal VM |
| HTTPS Codex host | Existing manual and automatic coding loop, two supported CLI version candidates | Compatible isolated Linux host, not necessarily VM |
| Mobile relay / Termux | Existing Mobile Agent wrapper with version, JSONL and process guards | Compatible Termux/CLI; no personal VM |
| Smart selection | Fixed priority among available setup screens; preflight fallback policy never downgrades actual execution to advice | Depends on chosen route |
| Codex Cloud | Official UI handoff; direct subscription-authenticated mobile task dispatch not verified | Official Codex UI separately |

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
   agentsetu_request_id, expected_sha and goal. Set run-name to AgentSetu followed by a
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
   workflow ID, feature branch, full reviewed commit SHA and a non-sensitive bounded goal. Authorize
   one dispatch. The app persists intent before POST, then stores the
   returned numeric run ID using API version 2026-03-10 and
   return_run_details. A 204, unexpected body, timeout or lost response is
   uncertain and must never be blindly retried.
4. Refresh/reconcile status. If no ID came back, obtain one from GitHub's
   Actions UI using the displayed request title; enter it manually.
   The run's ID, repo, workflow, branch, event, title and reviewed commit must match. The included workflows compare expected_sha to github.sha before checkout or model execution.
   View commit SHA, status and conclusion. A cancellation request is not
   proof of cancellation; refresh until GitHub reports a terminal state.
   Only a verified completed run can clear the receipt. If no run can be
   identified, the app remains blocked rather than silently retrying.
5. Inspect the actual run's logs, artifacts and Git changes independently.
   The fixture is test-only. The separate experimental coding runner
   described below proposes real constrained source patches and independently
   runs existing tests. AgentSetu cannot certify arbitrary workflow behavior
   or enforce its billing cap. The mobile screen offers an explicit five-second
   status watcher and link to the exact run/artifacts. Watch pause does not
   pause a remote GitHub job; STOP requests cancellation and status reconciliation.

The Android dispatcher does not itself install workflows in another repo,
apply candidate patches, automatically publish or grant credentials. This
is a controlled runner implementation for AgentSetu's Python source fixtures,
not an arbitrary Android or multi-repo coding engine.
Official API documentation:
https://docs.github.com/en/rest/actions/workflows?apiVersion=2026-03-10
https://docs.github.com/en/rest/actions/workflow-runs?apiVersion=2026-03-10

## Experimental coding runner (owner setup; no personal VM)

The workflow agentsetu-coding-runner.yml and internal reusable
agentsetu-coding-candidate.yml provide a real bounded plan → developer →
independent tests → reviewer loop. The developer proposes a structured
replacement of one to four existing tracked Python source files under
scripts/host or scripts/mobileagent, excluding tests. The verifier validates
exact base SHA and paths, rejects symlinks, duplicate keys/files, unchanged
content, malformed or oversized output, and checks syntax. It applies
candidate source and creates a Git patch/digest on a fresh runner. The tests
run in a copy under the unprivileged nobody UID in a separate network
namespace with only loopback enabled, no API key and a minimal environment.
Failure or missing evidence cannot be accepted. Reviewer may request one
correction; a second independent candidate/test/review round starts from
the same base. Final success requires an evidence-bound ACCEPT and passing
tests. The patch and evidence JSON are short-lived artifacts, not a commit.
This is not proof of semantic correctness or a general defense against
malicious code; inspect source and artifacts on a disposable repo only.

Setup after review/merge:
- First use a disposable repository with these exact reviewed workflows
  and trusted fixture source. Dispatch a reviewed feat/ or test/ branch.
  Only the repository owner (initial actor and triggering actor) is allowed.
  Organization ownership currently requires adapting that guard explicitly.
- Create the GitHub Actions environment named agentsetu-coding, restrict
  deployment branches to reviewed feature/test branches and configure
  appropriate required reviewers or explicit owner-only access. Add an
  environment secret AGENTSETU_CODING_API_KEY, your own scoped OpenAI API key
  with a provider-enforced budget. Never enter it in the phone, goal or Git.
  This route uses API billing; a ChatGPT subscription is not that API key.
- Model jobs use the pinned official openai/codex-action with drop-sudo
  and the built-in read-only permission profile. Each model action is the
  last step of its separate ephemeral job, with the API key scoped to the
  action, no write/PR permissions, and no persisted checkout credentials.
  The verifier and gate have no model secret. Third-party action and
  native runner isolation must be confirmed during disposable acceptance.
- Dispatch the numeric coding workflow ID from AgentSetu. Inspect each
  candidate-attempt-N artifact and the workflow final gate. Failed or blocked
  candidates may still have artifacts; do NOT use without review. No secret,
  confidential task or private data in public run inputs, outputs or logs.
- No auto-PR, force push, merge, deployment, shell input or arbitrary
  test-command dispatch. Actual API billing and runner isolation are not
  tested here. At most five model invocations and two candidates; job
  deadlines apply. The action's own transport may make multiple requests.

Reference: https://github.com/openai/codex-action/blob/72a8252ca7bc8723ad872daa57b92783c378dc11/README.md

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

39 existing offline Python fixtures and six new runner contract tests passed locally (45 total). Added Android unit tests for
route selection, GitHub receipt identity, bounded advisory sequencing and
ambiguous result rejection; Android SDK/Gradle unavailable locally, so
compilation and these JVM tests require CI. No credentials or actual
provider/GitHub runner calls used in local tests. No APK or release made.

Remaining gates: Android CI, real disposable GitHub workflow dispatch and
cancel/recovery, actual model/advisory stage and token reporting test,
real Termux/native CLI sandbox, live host, direct Codex Cloud integration
if supported, and live acceptance of the bounded coding runner loop. General-purpose coding runner scopes require separate design. Hard provider-side
currency cap and safe remote cancellation are not claimed.
