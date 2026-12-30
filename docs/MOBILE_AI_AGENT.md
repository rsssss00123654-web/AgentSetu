# Experimental supervised mobile AI agent

This branch extends AgentSetu beyond coding-only coordination. The ordinary
offline and mobile-test materializers remain restricted; the new mobile-agent
materializer installs a **separate** app, not an upgrade to the signed test APK.
It reuses the existing authorized provider/model adapters, encrypted profile
store, durable usage journal and pinned upstream RiskGuard. The new service
intentionally does not initialize the unrestricted upstream AppGraph.

## Build and owner acceptance

With JDK 17 and Android SDK 37, build from the committed pinned source:

```sh
bash scripts/build_android.sh mobileagent baseline
```

The branch-specific CI workflow additionally checks the merged manifest and
records test totals and APK checksum without distributing an APK. Existing
offline/mobiletest builds do not register the new accessibility service.
The experimental APK adds an OS-bound accessibility service, launcher queries and an optional user-granted Termux command permission with a private result receiver; voice uses Android's explicit system speech activity, not a background
microphone. Screen capture support is used only as an OS security probe;
pixels are immediately discarded, never stored or transmitted.

To test on a phone after build/lint pass, use a disposable workspace and
non-sensitive conversations. Sign in/configure a provider explicitly inside
this new app identity, enable live test, enter Mobile AI Agent, grant its
accessibility permission manually, select one to three installed apps and
a provider, and enter or dictate a bounded Hindi/English goal. Start opens
the first app. Manually select the exact conversation/workspace before
pressing Read selected screen and ask AI. The bottom accessibility overlay
shows STOP, Pause and each exact proposed action. Re-observation and approval
are required on every step, including a Send click. No hidden background
operation, no automatic retry, no automatic terminal Enter/command execution.
COPY/PASTE is a transient in-process relay buffer, not global clipboard access.
A model can recommend switching to another preselected app using OPEN.
The owner must verify final results, target conversation identity, and actual
GitHub evidence. STOP cancels local work and clears the memory buffer; it cannot
guarantee cancellation of an already delivered provider request.

## Boundaries and remaining work

- Text-only accessibility; no OCR, arbitrary pixel gestures, keyboard
  injection, secure-screen bypass, credential extraction or automatic access
  to existing chat history. A large/dynamic or inaccessible UI safely blocks.
- The service checks app package, live window, exact visible node path,
  label, bounds and action capabilities. Sensitive text heuristics are not a
  full data-loss prevention guarantee. User must inspect the screen before
  sharing and never select financial/security apps or sensitive conversations.
- Maximum eight model requests and five minutes (lower saved logical call
  budget applies). Observed token threshold and durable reservations stop new
  requests after unknown usage or budget exhaustion; not a hard billing cap.
- Existing host planner/developer/reviewer, manual project relay and host
  notification features remain available. The original mobile-agent mode is supervised;
  the new automatic route is described below. Unambiguous provider-side chat/thread binding, supported terminal completion semantics, background-resumable device jobs and Termux/Codex compatibility remain unproven. Android may restrict starting activities and
  accessibility in some apps; do not bypass restrictions. Review provider
  rules before testing real app UI. No VM is required for the mobile controller;
  the user's selected Codex execution environment determines host needs.
- No real account, provider call, Google Cloud operation, deployment or
  mobile validation was performed while preparing this branch. Local
  Android SDK/Gradle unavailable; Kotlin tests, lint, build and device
  acceptance are not yet verified. No PR or release is created by this work.


## Automatic ChatGPT → Codex or Termux → ChatGPT (experimental code)

Open Mobile AI Agent, then Automatic ChatGPT / Codex / Termux loop.
Enter a disposable repo, feature branch, and a bounded goal by voice or text.
Planner and Reviewer use the same owner-selected existing ChatGPT conversation;
Developer is either a second calibrated Codex conversation or the Termux
fixed-wrapper route. No AgentSetu model subscription request is dispatched
through the provider adapter in this mode; the selected external conversations
and Codex runtime account incur their own usage. The operator must confirm that
their account and the actual interface permit automation. No private API,
cookie, credential or CAPTCHA access.

UI endpoints must have a distinct, unique visible conversation/workspace
anchor, exact empty composer selector (label or accessibility view ID), exact
Send control and exact generating/Stop label. If both endpoints use the same
Android package, distinct valid chatgpt.com links and distinct anchors are
mandatory; supported links must actually open the intended screen, not merely
a home page. Open the target manually first to identify its labels. The app
does not manufacture conversation IDs or bypass app navigation restrictions.
Termux UI with no accessible input/send is not supported by this automatic UI
adapter. Use the separately prepared CLI wrapper below.

The deterministic state machine binds each message to a random run and unique
nonce, role, task and attempt. It sends one prompt at a time; accepts only one
complete non-editable JSON result matching the exact outstanding request, two
stable observations and an idle composer, then plans/reviews/corrects. A single complete ```json fenced result is also accepted, but split or ambiguous nodes are not assembled.
Up to 2 tasks, 2 attempts each, 12 messages, 15 minutes. A conversation-only review
is advisory: even PASSED/ACCEPT or CORRECT cannot advance to another developer
dispatch. The owner must reconcile the prior run. Only the Termux path with
a complete authorized patch and digest-bound review can advance automatically.
Failed/unknown tests cannot be accepted; a model-reported final result is not independent proof.
Exact app/window/node/readback checks precede Send. Only a labelled SEND
control recognized by upstream RiskGuard is clicked. A local atomic receipt
records intent before send; no automatic replay, no automatic restart after
process loss. The previous terminal or explicitly reconciled marker is archived before a fresh start (last 32, only UUID/state metadata; no prompts, replies or goals). A corrupt archive blocks a new start; inspect and preserve the private state before owner-controlled repair. A read-only selector preview can check the configured anchor, composer, Send and busy states from the local overlay without inserting text or making a provider request. It does not establish remote account/workspace identity. Pause waits at boundaries, STOP prevents further local sends,
not necessarily remote cancellation. Timeout, UI drift, stale/ambiguous or
truncated results block the run. User explicitly inspects uncertainty before
starting a fresh run. UI reports cannot prove actual test results, remote
identity or absence of remote writes; restrict the remote environment itself.
The app does not operate merge, push or deploy controls; indirect Codex tool
authority must be restricted separately.

### Optional Termux developer route

**Persistent disk quota requirement:** The workspace, actual Codex home and
private `~/.agentsetu` state must be on owner-provisioned, dedicated mounted
ext4/XFS or explicitly disposable tmpfs volumes, each at most 2 GiB with 32 MiB
free at admission and no nested mounts under these directories. An ordinary
Android user-data directory is not a hard quota. The relay refuses developer
dispatch if the native mount identity/capacity cannot be verified.
Use the installed helper in a credential-free check:
`python -I ~/.agentsetu/scoped_writes.py --check-quota /absolute/workspace /absolute/codex-home /absolute/relay-state`.
This does not create mounts, require root, or modify the device. If the device
cannot support dedicated bounded filesystems, use a separately authorized
compatible Linux host rather than bypassing the quota. Persistent credentials
and recovery state require durable storage; tmpfs is lost after reboot.


Use an owner-installed, sandbox-capable Codex executable or compatible
owner-controlled launcher in Termux; do not assume native Android or proot
support. The fixed launcher command is Termux Python with the fixed file
`~/.agentsetu/relay.py`. Install **all three reviewed files from the same
commit** into private Termux storage (not shared Downloads), from a reviewed
checkout:

```sh
mkdir -p -m 700 "$HOME/.agentsetu"
chmod 700 "$HOME/.agentsetu"
install -m 600 scripts/mobileagent/termux_relay.py "$HOME/.agentsetu/relay.py"
install -m 600 scripts/mobileagent/termux_native.py "$HOME/.agentsetu/termux_native.py"
install -m 600 scripts/host/scoped_writes.py "$HOME/.agentsetu/scoped_writes.py"
python "$HOME/.agentsetu/relay.py" --check-native
```

The last command runs disposable native filesystem, namespace, metadata and
scratch-size probes only. It does not invoke Codex, access provider credentials,
read a real repository or reserve a relay nonce. A compatible native Bubblewrap
binary at Termux's fixed bin path and Landlock ABI 3+ are mandatory; Android
kernels/SELinux may deny these capabilities. If it fails, do not modify Android
security settings, use root, proot or weaker fallback to bypass the check. Use
the supported isolated Linux host route instead. A local probe pass does not
establish real Codex authentication, its own sandbox or callback compatibility.

No arbitrary command path or cwd from model output. Configure
`~/.agentsetu/relay-config.json` yourself with exactly these fields (example
paths are illustrative only):

```json
{
  "repository": "your-owner/disposable-repo",
  "branch": "feat/relay-test",
  "workspace": "/data/data/com.termux/files/home/disposable-repo",
  "codex": "/data/data/com.termux/files/usr/bin/codex",
  "test_argv": ["/data/data/com.termux/files/usr/bin/python", "-m", "unittest"],
  "allowed_paths": ["app/src", "tests"],
  "ack_isolated_workspace": true
}
```

Use an isolated clone with no production data, push capability, signing keys or
unrelated secrets. Verify the supported Codex workspace-write sandbox and
existing authorized CLI login yourself; the wrapper never logs in or reads
credentials. Configure the reviewed test executable by absolute path outside the clone. It runs without a shell with a fresh HOME and minimal environment. The test process now receives a bounded read-only copy of ordinary candidate
files, isolated mount/PID/user/network namespaces and bounded private tmpfs
(128 MiB). Production re-runs native preflight before each dispatch; actual
device compatibility remains unverified. Existing configurations need one to
twelve existing ordinary file/directory `allowed_paths` roots; use directories
for atomic file replacement or new files. The developer CLI's private home and
dedicated scratch are separate runtime exceptions, and aggregate developer disk
growth remains sampled rather than an instantaneous kernel quota.
Termux's documented RUN_COMMAND permission and explicit allow-external-apps
setting are required; do not enable for untrusted apps. AgentSetu requests
permission only in this optional branch/build. Android may block background
service starts; refusal/timeout stops rather than falling back to shell/UI.
The wrapper verifies Git repo root, origin, branch and unchanged HEAD, reserves
a nonce on disk (no duplicate dispatch), runs bounded Codex exec JSON, checks
terminal event and identities, executes approved test argv, and replaces the
model test claim with actual exit status. It rejects ignored, staged, and out-of-scope changes. The Termux-only callback carries the verified repository and branch, base commit, changed-file count, fingerprint, test exit code and a complete small textual patch when it fits (800 UTF-8 bytes, bounded callback). A binary, large or unreadable patch is omitted, never truncated and treated as complete. The app requires the scope-bound receipt, a consistent base and distinct digest across developer turns; only after separate owner consent to share a complete patch and a reviewer response echoing the exact receipt digest can another developer task proceed. Otherwise the advisory review ends the run and requires owner reconciliation. The owner must use a disposable non-sensitive repository. After an interruption, the owner can inspect the corresponding metadata-only record in `~/.agentsetu/relay-results-v2/` by nonce, without the patch or model report. Update the Android app and wrapper together; older receipt formats fail closed. No push/merge/deploy by wrapper.
Termux callbacks must have successful status and non-truncated stdout; only
bounded structured output is returned. Process timeout is local; descendant
process or provider cancellation is not guaranteed. STOP requires inspecting
Termux if a command was in flight. No actual device permission or CLI run was
performed here.

References: https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent and
https://developers.openai.com/codex/noninteractive

Local validation: five offline fake-Codex/disposable-Git fixture tests passed
(actual fake test exit overrides claims, duplicate nonce, wrong scope, wrong
nonce and isolation denial); shell syntax and Python compilation passed.
Kotlin tests and Android build/lint/device verification remain pending.


### Termux CLI compatibility update

The owner-installed wrapper recognizes exact CLI versions 0.172.0-alpha.2
and experimental 0.177.4; unrecognized versions block before creating an
intent. The wrapper uses workspace-write, no network and no approval
escalation settings, with strict config for 0.177.4. Tagged commentary is
not accepted as the final result, and duplicate or mixed response phases
block. The local child process group is killed on timeout or completion.
Update all three reviewed wrapper/helper files together from the same reviewed branch, not from an untrusted URL.
Android/Termux native sandbox and actual CLI authentication still need
disposable-device verification; if native enforcement fails, stop.
STOP in the app cancels waiting, not independent remote provider execution.
The existing Termux external-command permission remains Mobile Agent-only.


Native permission routing samples the connected accessibility service and current Termux command permission again at the start/dispatch boundary; permission changes invalidate draft consent and the service watchdog prevents further actions. Android's permission dialog and settings remain owner-operated. Revocation or STOP cannot guarantee cancellation of an already-dispatched external process. Physical-device acceptance remains required.


### Local setup and supervised prompt privacy

The automatic setup screen explicitly saves/restores only encrypted repository,
feature branch and route choices. Restoring clears the goal, conversation identity,
patch-sharing opt-in and execution consent; re-enter those values for every new
authorization. The setup can be cleared. Main route/form labels are localized in
English, Hindi, Arabic and Korean. The rest of the diagnostics and real small-screen,
IME and TalkBack behavior still require device acceptance.
For supervised mobile actions, provider prompts contain node indices, supported
action types and an exact allowlist of generic control names only. Arbitrary
clickable labels, editable values, resource IDs and passive labels are withheld;
the owner sees the actual local action proposal before approval. This does not
establish blanket privacy for the distinct explicitly authorized automatic
conversation/Termux relay or for the user-entered goal.

The upgraded relay uses timestamp-bound UUIDv7 requests, with a five-minute admission window, a 30-second future tolerance and a durable high-water clock. It retains v2 intent/result records for at least seven days, then prunes expired entries, and fails closed on clock rollback or a missing clock for an existing ledger. Legacy v4 nonce requests are refused; legacy ledger directories remain untouched. Update the Android client and Termux wrapper together. The subprocess file-size limit is 16 MiB per file and core dumps are disabled; this is not an aggregate filesystem quota. Real Termux kernel and reboot behavior remain owner-device acceptance tasks.

The owner-installed wrapper additionally refuses a CLI executable inside the
mutable repository, refuses changed hard-linked files, and requires separate
private relay state and workspace paths. Test execution samples combined
workspace and temporary-directory growth (128 MiB growth and 4,000 new-entry
budgets, 30,000 scanned entries maximum, 128 MiB free-space floor) while
retaining the 16 MiB per-file hard limit. A sampled violation kills the local
process group; a final check also runs after output closes. Sampling cannot
guarantee instantaneous aggregate limits, catch transient writes between
samples, or constrain writes elsewhere by a same-UID process. Do not treat it
as an OS quota or native sandbox; real device isolation remains mandatory.
