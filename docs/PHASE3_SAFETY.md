# Phase 3 — offline safety and guarded host probe

PR #6 passed both CI workflows (1,920 Android JVM tests, zero failures/errors, one skipped; Android lint/build/manifest and 63 Python protocol cases) and was merged. Actual provider/device/host verification remains deferred by the owner. The safety work below does not activate the Phase 2 live adapters or add Android permissions.

## Approval and native safety

- Optional manual approval mode is the new-project UI default; existing schema-2 snapshots default to the earlier mock-only mode. The scope/project form can opt out solely for deterministic simulations.
- An awaiting-approval snapshot holds a one-time ticket bound by a SHA-256 fingerprint to run, task, attempt, exact repository/branch, action kind and proposal contents. Exact snapshot version and ticket ID are checked; the ticket expires after two minutes, and rollback, stale versions, denial, restart, pause and changed scope cannot reuse it. The submit intent consumes it before the mock bridge is called.
- The coding allowlist is still applied. The pinned upstream RiskGuard static keyword classifier adds a conservative veto (no model judgement can clear it); ConfirmPolicy is checked with confirmation enabled. This can block benign synthetic wording. It is **not** complete native ToolExecutor/UserGate/OS approval integration and cannot authorize an actual command or external app action.
- History is projected onto a fixed vocabulary: unknown persisted strings are replaced by a redacted marker. The user-entered project and proposed task remain visible in their dedicated UI fields; no privacy claim for arbitrary input or existing on-disk snapshots.

## Emergency STOP and deadline

STOP is scoped to the displayed run ID and bypasses the foreground controller mutex. It persists terminal STOP through the store's file lock; late mock receipts/results cannot overwrite it. Terminal snapshots cannot be transitioned. A stale stop cannot target a new run. The UI accepts only nonolder snapshot versions. This does not interrupt or cancel an already executing bridge; no real remote process is attached. There remains a check-to-call race for a mock operation already beginning; live submission must use a transport-specific cancellation/reconciliation design, never infer remote cancellation from this local stop.

The previous deadline checks are extended to the return from collection/submit; expired results cannot create a checkpoint. This is still not an actual blocking-call timeout for a live bridge.

## Validation

11 additional JVM tests exercise one-time approval, denial, expiry/rollback, restart invalidation, altered fingerprint, native risk veto, concurrent stop/late receipt, stale stop, deadline and redacted history. The Android CI runs all prior regressions, new tests, lint, build and merged manifest checks. No device test or live approval is claimed.

## Guarded host probe (second slice)

The explicitly gated, one-turn disposable read-only host probe now enforces an exact outbound RPC allowlist. No unrestricted command execution, write, permission escalation, automatic retry or paid fallback is enabled. Only schema-known command/file approval requests with matching thread, turn and item identity can receive a cancellation response; unknown permission requests cause a fail-closed disconnect. No approval grant is issued, including for the operator's mock Android approval.

A journal transaction reserves the single turn before the submit intent is sent. Missing receipt, malformed/mismatched usage, disconnect and unresolved cancellation block the run; reopening a journal cannot silently repeat an unresolved submission. The STOP callback is polled during bounded stdio reads and durable STOP intent is recorded before one interrupt RPC. An interrupt acknowledgement alone is not proof of cancellation; only a matched interrupted terminal event is reported as remote interruption. A racing normal completion remains protocol-reported, not accepted evidence. Cancellation is bounded by a three-second grace interval plus transport cleanup.

The default observed token threshold is 8,192 (configurable from 1 to 1,000,000). Cumulative token counts must be identity-bound, internally consistent and nondecreasing; missing usage is unknown, never zero. Reaching the threshold requests STOP. This is an observed-usage brake, not a guaranteed provider-side hard token, money, quota or subscription cap: delayed/missing events and in-flight generation may overshoot it. The probe is not the Android mock bridge, and no actual provider data is obtained.

Offline regression suite: 75 Python tests, including 12 new adversarial cases for STOP confirmation, ack-only disconnect, completion races, usage limits and malformed/stale identity, denial-only native responses, no retry and exact RPC allowlist.

## Remaining verification and capability gates

- Verify actual approved account entitlement, native App Server schemas and event ordering, cancellation and usage on an authorized disposable host; do not activate automatically.
- Verify Android UI/permission and upstream native gate behavior on a real authorized device; mock approvals do not authorize host writes or external app actions.
- Full live write-capable execution and grant routing are deliberately disabled, not certified as complete. Actual provider-side spend enforcement requires provider capabilities and verification. Do not consider Phase 3 release gate or Phase 2 live gate passed until the outstanding evidence is recorded.
