# Phase 3 — offline safety first slice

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

Remaining Phase 3 work: real native permission/approval routing and exact command allowlist, transport-level interrupt and cancellation confirmation, provider spend/usage enforcement, negative tests against authorized host/device, and final release security audit. Phase 2 live gate remains open.
