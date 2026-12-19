# Experimental supervised mobile AI agent

This branch extends AgentSetu beyond coding-only coordination. The ordinary
offline and mobile-test materializers remain restricted; the new mobile-agent
materializer installs a **separate** app, not an upgrade to the signed test APK.
It reuses the existing authorized provider/model adapters, encrypted profile
store, durable usage journal and pinned upstream RiskGuard. The new service
intentionally does not initialize the unrestricted upstream AppGraph.

## Build and owner acceptance

With a clean checkout of the already pinned OpenPhoneUse revision, JDK 17 and
Android SDK 37:

```sh
bash scripts/mobileagent/materialize.sh baseline
cd baseline
./gradlew testDebugUnitTest lintDebug assembleDebug --console=plain
```

The branch-specific CI workflow additionally checks the merged manifest and
records test totals and APK checksum without distributing an APK. Existing
offline/mobiletest builds do not register the new accessibility service.
The experimental APK adds only an OS-bound accessibility service and launcher
queries; voice uses Android's explicit system speech activity, not a background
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
  notification features remain available. The new mobile agent is supervised;
  the complete automatic cross-app Planner–Developer–Reviewer loop,
  unambiguous chat/thread binding and terminal completion verification,
  background-resumable device jobs and Termux/Codex compatibility remain
  unproven or unimplemented. Android may restrict starting activities and
  accessibility in some apps; do not bypass restrictions. Review provider
  rules before testing real app UI. No VM is required for the mobile controller;
  the user's selected Codex execution environment determines host needs.
- No real account, provider call, Google Cloud operation, deployment or
  mobile validation was performed while preparing this branch. Local
  Android SDK/Gradle unavailable; Kotlin tests, lint, build and device
  acceptance are not yet verified. No PR or release is created by this work.
