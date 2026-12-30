# Codex / GitHub host (experimental Android variants)

The Mobile Test, Mobile Agent and Core test builds have an optional **Codex / GitHub execution host** screen. It connects to a single owner-operated HTTPS host and shows the preconfigured repository, feature branch, model, task identity, changed paths, evidence fingerprint and test exit status. The owner can submit a task, refresh the durable host status after reconnect, stop a running process, read a bounded diff preview, request one correction for reviewed evidence or approve a feature-branch commit and push. No main-branch write, force-push, automatic pull request merge, deployment, generic shell RPC or account-token transfer is implemented. All real write requests require explicit scoped approval, and the host rejects unstaged-change evidence outside approved paths or unexpected staging. A correction cannot expand the prior approved scope.

This is a noninteractive Codex CLI route (separate supported host login), not the app-server probe. It recognizes exactly `codex-cli 0.172.0-alpha.2` and the experimental compatibility candidate `codex-cli 0.177.4`; all other versions are blocked. The newer route uses `--strict-config` and retains the existing sandbox/approval restrictions. The owner supplied a successful read-only JSONL smoke test with a tagged final answer and usage counters; this does not verify workspace-write, legacy security settings or end-to-end host operation. Before live coding, confirm the installed version and native sandbox behavior on a disposable host. If strict configuration fails, stop; do not bypass it. See [Codex noninteractive mode](https://developers.openai.com/codex/noninteractive) and [authentication](https://developers.openai.com/codex/auth). The CLI, real account entitlement and sandbox behavior have not been verified on the owner's host. All tests here use fake CLI output and fake remote push; Git checkout/status/diff/staging/commit are exercised in disposable local fixtures.

## Owner setup, deferred until later acceptance

1. Use a dedicated compatible Linux computer or VM with no unrelated data or secrets. Neither a VM nor this host is needed for direct AI chat. Create a dedicated host user, a disposable Git clone and an existing feature branch (prefix feat/, fix/, chore/, docs/ or test/). Verify the origin is exactly `https://github.com/OWNER/REPO.git` for fetch and push; no embedded credentials or alternate push URL. Start from a clean workspace. Do not use a production repo for the first live test.
2. Install the reviewed Codex CLI and separately sign in as the owner with its supported host login. Use a private, dedicated CODEX_HOME outside the workspace. For example, run `CODEX_HOME=/absolute/private/codex-home codex login --device-auth` if the installed version and account permit it. No Android account tokens are copied to the host. Review native workspace-write/no-network sandbox enforcement before executing any real task.
3. Install Bubblewrap at `/usr/bin/bwrap` on a merged-`/usr` Linux host that supports unprivileged user namespaces. Configure an absolute, trusted test runner outside the repo. The host starts the runner in separate user, mount, process and network namespaces with an empty environment and no access to the host login, Git metadata or provider credentials. The candidate snapshot at `/candidate` contains tracked and non-ignored untracked files. It is read-only and rejects symlinks and special files. For tests that need write access, copy the inputs into the disposable 512 MiB `/tmp` inside the sandbox. Use tools and offline dependencies provisioned in the system `/usr` tree. Startup checks isolation before opening the HTTPS listener.
4. Prepare a trusted TLS certificate/key for the host origin (Android platform trust, HTTPS only; no certificate bypass), use a private network/tunnel and firewall. Default bind is 127.0.0.1; connect via a trusted owner-managed tunnel or explicitly choose a permitted private interface. Never expose this preview service publicly. Generate a random owner pairing token of at least 32 bytes locally, set `AGENTSETU_HOST_TOKEN` in the service environment without committing or logging it, and enter it on the phone. The bootstrap token can only pair at `POST /v1/session`, not read or mutate tasks. The first valid pairing persists the client's P-256 public key in the private host state directory, and issues a random 15-minute bearer held in memory. Later pairing can replace a session only for that exact key; a bootstrap alone cannot enrol another device. Android creates a per-origin app-specific key in Android Keystore; all requests sign method, exact path, token hash, fresh nonce and body hash. A bearer alone cannot authorize a request. The host rejects replayed nonces and mismatched keys, and rotation preserves the bound key. Renew rotates it explicitly; disconnect revokes it if the server confirms. Re-pair the same device after expiry or uncertain rotation. To replace the enrolled device, stop the host and start it with a fresh bootstrap and `--clear-device-fingerprint` set to the existing public-key SHA-256 printed at startup. Confirm the new enrollment on the intended device. The host removes the owner token from its subprocess environment. Auth and Git credential isolation still depend on the OS boundary; do not put other secrets on the VM.
5. Launch the preview manually; placeholders below must be replaced on the trusted VM (do not send credentials via chat or GitHub). Keep `--allow-push` absent for the first execution test.

```sh
python3 scripts/host/agentsetu_host.py \
  --enable-live-host --ack-isolated-host \
  --workspace /absolute/disposable/repo \
  --repo OWNER/REPO --branch feat/mobile-acceptance \
  --codex /absolute/path/to/codex --codex-home /absolute/private/codex-home \
  --model EXACT_ELIGIBLE_MODEL --state-dir /absolute/private/host-state \
  --test-argv '["/absolute/trusted/isolated-test-runner"]' \
  --cert /absolute/private/host-cert.pem --key /absolute/private/host-key.pem
```

6. In a supported Mobile Test, Mobile Agent or Core build, open Execution mode → Connect to host, enter the trusted HTTPS origin and owner pairing token, and verify exact scope/model. Use the matching updated Android APK and host script; old direct-bearer clients are intentionally refused. Submit a harmless bounded task with explicit approved file/directory prefixes (manual and automatic routes). Confirm Codex completion, changed files and test status. View diff preview and compare full diff on host (`git diff HEAD` plus new files); if test fails or correction is needed, approve one correction. Check STOP, reconnect and duplicate/restart handling. A stopped process does not prove provider-side cancellation.
7. After reviewing native sandbox, tests, TLS and actual evidence, restart with explicit `--allow-push` only if the owner wants feature-branch publishing. Configure the host user's ordinary Git credential helper with minimal repo permission; no token is passed from the phone or given as an argument. Review the full diff, load the mobile preview and explicitly approve push. The host rechecks evidence, stages only reviewed paths, creates a commit and pushes a single non-force refspec to the configured feature branch. Check the remote on GitHub. The code does not open/merge PRs; the owner can open one on GitHub. For an ambiguous push or restart with a recorded push intent, the host checks the remote ref once. If it cannot confirm the exact commit, inspect the remote and workspace manually.

## Required persistent storage quota (AS-51)

Before enabling live execution, the owner must provision private, dedicated mounted
ext4/XFS filesystems (for durable data) or explicitly disposable tmpfs volumes
with total capacity at most 2 GiB per volume and at least 32 MiB free. The
workspace, Codex home and host state may be separate directories on one volume
or on separate bounded volumes; ordinary directories on the system volume,
subdirectory bind mounts, overlapping/nested mounts or ambiguous mount
identities are rejected. Use durable volumes for credentials and recovery
journals if they must survive reboot. Do not copy secrets into a shared volume.
Adjust the owner-provisioned paths in the launch arguments above, then check:

```sh
python3 -I scripts/host/scoped_writes.py --check-quota /absolute/workspace /absolute/private/codex-home /absolute/private/host-state
```

The check is read-only; it does not create or resize mounts. Both read-only and
developer CLI dispatch recheck storage, and developer scope rechecks capacity
inside its mount namespace. Scratch has a separate 128 MiB kernel tmpfs cap;
native tests have an isolated read-only candidate and capped scratch. The
volume limits apply to aggregate filesystem usage, not per-job byte accounting,
and the reserve is admission-time rather than guaranteed free space throughout
a run. On unsupported hosts the real route fails closed; do not bypass the check.

## Boundaries and recovery

- TLS 1.2+ with bounded per-connection handshake workers (stalled TCP peers do not block the listener), short-lived paired bearer, strict fixed routes and bounded JSON, no redirects/retries on mobile, no raw shell/API-token forwarding. Credentials are memory-only; the host stores a hash of the active bearer. Revocation or expiry denies new requests but does not cancel an already-authorized running task. This is owner-paired, app-key-bound host authentication, not provider OAuth or hardware attestation. Android Keystore may be software-backed. The bootstrap is still a first-enrollment secret and must not be shared; after enrollment even a valid bootstrap cannot replace the pinned key. Revocation does not unpin the key. Host restart retains device enrollment and drops sessions and in-memory replay history. Generate a fresh bootstrap each time the host starts. No real-mobile verification or host deployment was performed during implementation.
- The private host state directory also contains `enrollment-audit.json`, a bounded owner-local journal of the last 256 **authorized operation intents** (enroll, same-key recovery, renew, revoke, and local fingerprint-confirmed clear). It stores a sequence, Unix timestamp, operation name and the public-key SHA-256 only; no bearer, signed nonce, signature, request body, IP or provider information. An entry is not proof of subsequent completion: verify the current enrollment and session independently after an interruption. The file is atomically replaced with mode 0600; unsafe or corrupt existing contents prevent startup, and a write failure blocks pairing/renewal/clearing. Revocation still invalidates the bearer if journal writing fails, but the request reports failure rather than claiming an audited result. Older entries rotate out; this is not a tamper-proof or complete forensic record and does not replace owner-controlled host backups. Do not upload this file with real device fingerprints to GitHub.
- One active job, durable SQLite submit/publish intent, UUID duplicate detection, up to 100 records, bounded output/time and max one correction tied to prior evidence. A host restart in active or stop state becomes UNKNOWN. A recorded publication intent is reconciled against the exact remote ref, with UNKNOWN retained if confirmation fails. No automatic retries/resume or silent recovery; reconcile the disposable workspace and actual remote, preserve journal for audit, then explicitly start another owner-controlled session if needed.
- Host collects changed tracked/untracked file paths and a base/content/mode SHA-256, confirms unchanged HEAD/scope and checks test exit separately from Codex's JSONL completion event. This is not a guarantee of correctness. Diff preview is explicitly fetched, may omit full binary details or be truncated, and is not stored on Android. Never include unrelated confidential files in the worktree.
- STOP terminates the local process group and disables subsequent automatic work; orphan processes, remote completion, native sandbox, authentication and OS isolation need real acceptance. Repository tests run inside the startup-verified Bubblewrap policy. The optional automatic loop below is separately owner-started on the host; the normal offline preview and real AI chat remain separate.
- Git branch publication is a distinct approval; no force, no automatic merge. No PR/CI automation in the host at this stage.

## Offline tests

```sh
python3 -m unittest discover -s scripts/host -v
```

CI runs fixture tests without provider/GitHub secrets. Android contract tests run in the supported Android variants; the host UI is reachable under Mobile Test, Mobile Agent and Core app identities, not the offline-only preview.



## Automatic Planner → Developer → Reviewer (experimental)

In the mobile-test host screen, connect and verify the repository/feature branch.
Select **Automatic planner → developer → reviewer**, enter the bounded goal,
explicit completion criteria and allowed file/directory prefixes, then consent.
The existing manual task route remains available. No extra server is required.

The host uses fresh ephemeral CLI turns with its pinned, owner-selected model:
planner and reviewer are read-only; developer is workspace-write with network
disabled and approval escalation forbidden. This is the supported host-model
route, NOT orchestration of an existing ChatGPT Project/conversation or arbitrary
provider fallback. Live CLI event shape, entitlement and native sandbox enforcement
must be confirmed in the disposable mobile acceptance test.

### Optional owner-pasted context (automatic host model, not ChatGPT Projects)

An owner may explicitly choose **Supply my own project context to the automatic
host planner/reviewer**, paste a bounded excerpt of project instructions they
are authorized to share (3,000 characters / 6,000 UTF-8 bytes), and approve
execution. The host rejects it without explicit context consent or when manual
Project relay is selected. It includes the raw excerpt only as untrusted data
in read-only planner/reviewer prompts and does not directly include it in
developer prompts. The planner's derived task can carry relevant information,
so do not include private records, secrets or content the model should not see.
The host journal records only the SHA-256 fingerprint and request hash, not the
raw excerpt; the model/provider may process it according to its own retention
terms. The excerpt is memory-only on the phone and host, and not replayed after
a restart. The old manual Project relay and ordinary host mode remain intact.
This is not a live official Project connection, conversation synchronization,
or access to ChatGPT Project history.

The supervisor reserves call intent before each turn and verifies the actual
repository, unchanged branch/HEAD, clean index, allowed changed paths and
content digest at phase boundaries. It rejects duplicate normalized objectives,
incorrect task/attempt/run IDs, wrong evidence digests, malformed output,
unconfirmed completion, repeated identical evidence and review acceptance
of failed configured tests. The reviewer may request one correction for a task.
Checkpoints are durable cumulative diff hashes, not commits; prior accepted
work remains in the worktree for the next task. On explicit planner completion,
the trusted test runner runs again and a separate final read-only reviewer must
accept project criteria on the same evidence. The owner still reviews the full
cumulative diff and separately approves commit/push, if enabled. No automatic
PR creation, merge, release or deployment.

Limits: 1–3 tasks, one correction each, max 17 reserved model calls, 30-minute
loop deadline checked at each boundary (process cleanup/Git checks may extend it).
Calls may incur provider charges; this is a request-count limit, not a token or
currency spend guarantee. Code review is advisory AI assessment plus actual
Git/test evidence, not proof of correctness. Path prefixes constrain observable
changes; they are not an OS-level access sandbox and cannot detect transient or
ignored-file writes. Dedicated disposable host, native sandbox and isolated
trusted test runner remain mandatory. No unrelated secrets or data on the host.

The loop continues on the host when the phone disconnects. Status includes phase,
task, reserved call count and accepted evidence hashes. STOP prevents new calls
and interrupts local processes; it does not prove provider cancellation. A lost
host process or ambiguous result becomes UNKNOWN and requires owner inspection;
no automatic restart or retry. A blocked or stopped run preserves its worktree.
The follow-up adds safe-boundary pause/resume, user-confirmed existing-chat relay and reported usage limits, below. Arbitrary provider selection and physical-device/account verification remain open; do not claim full production readiness. For live acceptance start on a new disposable feature
branch with push disabled, test two tasks, a correction, completion, STOP and
reconnect, then verify host evidence and mobile display before enabling publishing.

Fixture verification: python3 -m unittest discover -s scripts/host -v



### Existing ChatGPT Project, pause/resume and usage guards

- **Existing Project route:** choose PROJECT_RELAY in automatic mode. The
  host pauses for each planner/reviewer reply; it sends no request to ChatGPT.
  Load and inspect the exact bounded prompt/diff on the phone, copy it, open
  the owner's existing chatgpt.com conversation in the official UI, paste it,
  wait for final JSON, then paste the reply and confirm. No private chat API,
  token or cookie extraction, or automated UI operation. A unique relay ID,
  run/task/attempt and evidence digest bind each reply; stale/duplicate or
  malformed output stops or is refused. Binary/oversized diff blocks the relay.
  Prompt and response remain in memory on the host until consumed; only relay
  ID and workflow state are journaled. The owner's clipboard and ChatGPT
  conversation retain data according to their platform behavior—do not use
  sensitive repositories in this preview. The conversation URL is a validated
  navigation shortcut, not proof of account, conversation identity or generation
  completion. This is deliberately **manual assisted relay**, not automatic
  access to an existing ChatGPT Project or its entire history.
- **Pause / Resume:** an owner can request pause while a model/test call is
  active. The in-flight operation can finish; no subsequent external call
  starts after a pause boundary. The supervisor confirms the exact workspace
  evidence before continuing. STOP remains available while paused. The 30
  minute deadline includes paused and manual-relay time. On phone disconnect
  the host retains the active state; on host crash, active/paused work is
  UNKNOWN and never resumed/replayed automatically. The durable journal
  records pause and call intent, not a resumable in-flight process.
- **Usage budget:** every completed Codex CLI turn must expose validated
  reported input, cached-input and output token counters. The host reserves a
  call intent before execution, sets usage unknown until accounted, and
  persists cumulative input/output tokens. Missing usage blocks the run.
  Configure a token limit (default 500,000). If desired, enter a USD estimate
  cap in microdollars (1 USD = 1,000,000 microdollars) and model input/output
  rates in microdollars per million tokens. Cached input is conservatively
  charged at the supplied full input rate. Once usage or estimate reaches
  the limit, no more turns are sent; if a completed turn crosses the limit,
  the host blocks rather than claiming completion. One ongoing CLI turn may
  exceed the remaining budget because the pinned CLI does not expose a
  verified provider-side hard token/currency limit for these calls. Manual
  ChatGPT replies have separate usage invisible to this ledger. These are
  reported usage and owner-rate estimates, not actual billed dollars.
- **Hard money cap:** strict-money requests are refused before any model turn
  because no verified per-run provider monetary ceiling or billing receipt
  is available through this route. Use the provider/workspace's own spending
  controls before live activation; the app cannot promise a dollar ceiling.
  See [Codex plan usage](https://help.openai.com/en/articles/11369540-using-codex-with-your-chatgpt-plan)
  and [ChatGPT Projects](https://help.openai.com/en/articles/10169521-projects-in-chatgpt).
  Provider account, rate, usage event shape, and device behavior remain
  acceptance gates; no actual account or external model calls in fixture tests.


### Owner-run live acceptance receipt (no publish)

After completing setup above on a disposable host with a fresh journal and push
disabled, run from a separate trusted checkout of AgentSetu (not the disposable
target worktree):

```sh
python3 scripts/host/live_acceptance.py \
  --origin https://YOUR_TRUSTED_HOST --repo OWNER/DISPOSABLE_REPO \
  --branch feat/mobile-acceptance --model EXACT_ELIGIBLE_MODEL \
  --goal "Add a small owner-approved text document in notes/acceptance.txt" \
  --criteria "Document exists and contains an explanation of the acceptance test" \
  --allow-path notes --max-tasks 2 --token-budget 100000 \
  --owner-authorized-live
```

The explicit flag authorizes provider calls that may consume paid usage. The
pairing token is prompted privately. Start a fresh disposable host with a new bootstrap for this probe; it cannot replace an existing phone key. The owner probe uses an ephemeral P-256 key, not an Android device attestation. Afterward restart the host with another fresh bootstrap before enrolling the actual phone.
The probe requires exact host scope, observes bounded automatic completion,
known usage, successful tests, scoped checkpoints and a fresh matching review
response. It never publishes or retries an ambiguous request; inspect the host
journal and actual worktree if interrupted. It rotates and revokes its session.
A HOST_EVIDENCE_VERIFIED receipt is not independent proof of provider identity
or native sandbox enforcement: the owner must confirm the official installed
CLI, owner account and sandbox, and manually review actual changed content.
Correction is recorded only when observed; pause/STOP/reconnect and device
permissions are separate acceptance scenarios. Fixture tests cannot establish
live provider or device acceptance.

### Native sandbox preflight (no provider invocation)

Before starting the owner host, run the installed CLI's real sandbox command in an isolated disposable directory (not the source checkout or the actual coding workspace):

```sh
python3 scripts/host/native_sandbox_preflight.py \
  --codex /absolute/path/to/codex --probe-parent /absolute/private/disposable-dir
```

The host also runs this probe at startup before opening its HTTPS listener; there is no bypass flag. The probe uses temporary empty HOME and CODEX_HOME, verifies the supported CLI version, attempts writes to disposable paths under both read-only and workspace-write modes, and checks that a private local socket is unreachable from the sandbox. It never signs in, sends a model request, touches the actual repository, or calls any external network service. A refusal, unsupported CLI syntax, unexpected effects or incompatible native sandbox blocks acceptance; do not disable or bypass the sandbox. Passing is only evidence about this limited probe: separately verify the actual noninteractive execution configuration, sandbox behavior and owner account entitlement.

The implementation environment advertised the supported CLI version 0.172.0-alpha.2 but the native runtime refused the probe (bubblewrap could not create a network namespace route socket). No live execution was attempted there. Owner-host sandbox acceptance is still open.

### Official app OAuth and project boundaries

The Android variants use AgentSetu's actual dynamic registration name, stable encrypted host ID, system-browser OAuth, PKCE/state/nonce and validated ID token. Returning account selection reuses its saved issued client ID; a separate explicit action adds a different account/workspace. The Manage usage button opens the provider's official settings. No provider login was executed in fixtures. See [registration and sign-in](https://developers.openai.com/siwc/token-sharing-open-source/sign-in), [accounts and sessions](https://developers.openai.com/siwc/token-sharing-open-source/profiles-and-sessions) and [preview limitations](https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations). Sign in with ChatGPT's plan scope does not grant access to existing ChatGPT conversations or Projects, and its preview rejects max_output_tokens; do not use private chat APIs, copy account tokens, or claim a hard provider cap through that route. Existing Project relay stays distinct from autonomous host execution.

### Provider request allocation

For the ordinary OpenAI API-key text route, AgentSetu divides the configured observed-token limit by the maximum reserved call count. It uses the official input-token count endpoint on the same model/input/instructions/tools and sends a bounded max_output_tokens value only when the allocation has at least 16 output tokens left. Missing/invalid counts, insufficient allocation or unsupported request parameters block the generation; there is no fallback that strips the cap. The output cap is at most 4096 per call. This is a conservative per-request allocation and provider output limit, not an actual-dollar billing guarantee or a hard cap across mixed providers. ChatGPT plan requests must omit the field and use the provider's own app usage settings; the Codex CLI still has its separate reported-usage guard. No live API request has yet been run against owner credentials. See [OpenAI token counting](https://developers.openai.com/api/docs/guides/token-counting).


The ordinary Claude API-key text route uses the same conservative per-call allocation, calls the [official token count endpoint](https://platform.claude.com/docs/en/build-with-claude/token-counting) on the same model/system/messages, and sets provider `max_tokens` to at most 4096 after reserving estimated input plus the greater of 64 tokens and 10% headroom. Counting is explicitly estimated by Anthropic, so actual input can differ; this is an output ceiling, not an exact total-token or dollar ceiling. No caching/search/tools, automatic continuation, adaptive option retry, or SDK retry is enabled on this bounded route. Failed preflight blocks generation. Fixtures are not live provider acceptance.


The fixed official Groq and Cerebras endpoints use `max_completion_tokens`; DeepSeek and OpenRouter use `max_tokens`. Each request reserves an output-only allocation (16–4096, no larger than the configured observed budget divided by reserved calls). This is not an input or total-token cap. It does not silently drop unsupported parameters or retry generation. OpenRouter requires parameter-compatible routes and disables provider fallback. A reported total larger than prompt + completion is counted conservatively; inconsistent or overflowing counts are unknown. Other compatible endpoints do not inherit these caps. See [Groq](https://console.groq.com/docs/api-reference), [Cerebras](https://inference-docs.cerebras.ai/capabilities/reasoning), [DeepSeek](https://api-docs.deepseek.com/api/create-chat-completion/) and [OpenRouter routing](https://openrouter.ai/docs/guides/routing/provider-selection).

### Provider-side monthly spend stops

An optional saved OpenRouter profile policy checks the official [current-key metadata](https://openrouter.ai/docs/api_reference/limits) before each generation using the existing ordinary inference key. A positive finite key limit and remaining amount, explicit BYOK inclusion, and a non-management/non-provisioning key are required. Missing, exhausted, invalid or inaccessible metadata blocks the turn without generation. The default remains off for existing profiles. The read-only check does not create or change billing settings, reserve credits atomically, or protect against other callers, reset windows or provider-side overshoot. Configure the dedicated cap in [OpenRouter key settings](https://openrouter.ai/settings/keys); no owner API access was performed.

The official [OpenAI API spend-limit controls](https://developers.openai.com/api/docs/guides/spend-limits)
can enforce monthly organization, project or key limits when available, with a
short propagation delay and possible overshoot. [Claude spend limits](https://platform.claude.com/docs/en/api/rate-limits)
can stop requests at configured monthly organization/workspace limits.
AgentSetu links to the owner-managed dashboards, never handles an Admin API
key or changes billing. The normal inference credential cannot prove the
owner's configured cap or actual invoice. Known explicit provider spend/plan
limit responses stop the current routing run, persist a terminal usage-ledger
entry, and never trigger automatic retry or fallback to another paid provider.
A parallel batch may have already sent other requests; no undo is claimed.
A new explicitly authorized run is possible after the owner reviews billing.

### Native per-path developer write scope

The Linux host now requires Landlock ABI 3 or newer in addition to the existing Codex native sandbox. Startup fails closed if the disposable native probe cannot prove content writes, truncation, creation, deletion and rename are confined. Both manual and automatic developer dispatches require existing normal files or directories, reject symlinks, hard links and special files inside the approved tree, and preserve the separate isolated test runner. Select an existing directory (such as a tracked `notes` directory) to create or atomically replace files; exact file roots permit modifying existing content only. Dedicated CLI runtime and private scratch directories are exceptions for trusted CLI operation. Landlock alone does not enforce read confidentiality, network restrictions, chmod or xattrs. The additional Bubblewrap read-only mount namespace now protects outside-scope metadata; startup also probes chmod, utime and setxattr. The host still needs its independent native Codex sandbox and owner review. If unprivileged native isolation is unavailable, startup blocks; the CI-only privileged test launcher is not a production fallback. Do not bypass startup checks on an unsupported kernel. The owner must test the combined native CLI execution boundary on the intended host.
