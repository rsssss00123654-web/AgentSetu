# Phase 2 — adapter implementation and verification boundary

PR #5's fixture foundation passed 49 tests and was merged. This follow-up prepares direct integration code, with live use disabled by default. No ChatGPT login, API request, Google Cloud connection or actual Codex turn was performed for this change.

## Android planner and reviewer

`Phase2ModelAdapter` reuses the pinned upstream `ModelBackend.OpenAi` and `PlanAuth` with an explicit ChatGPT provider, selected model, no web search, no priority mode or paid fallback. Construction requires explicit live verification approval; the offline launcher is unchanged and grants no network permission. The adapter sends bounded structured input to the existing `ModelClient` with no tools and parses typed results. It validates exact run/task/attempt/repository/branch, disallows returned tool/search calls, preserves observed usage and does not retry at this adapter layer. Any model acceptance of reported evidence is downgraded to BLOCKED until independent host verification is wired in. Upstream client-managed credential refresh remains in PlanAuth and is not verified here.

Eight JVM tests use injected fake clients only. Actual sign-in, refresh, provider/model entitlement, token usage and Android UI integration remain deliberately disabled.

## Authorized host adapter (developer smoke only)

`scripts/phase2/authorized_probe.py` provides a read-only, one-turn App Server driver using official app-specific Sign in with ChatGPT provider configuration. It is a library, not a CLI accepting a secret. It requires the caller's approved app-owned OAuth grant with explicit plan scope and validity, exact selected model, reviewed CLI version, and explicit live-verification approval. No existing account token files are read or copied. The caller must obtain/validate the grant by the supported app-specific auth flow; no grant transfer from Android to a host is implemented. Never paste credentials into GitHub or a command.

The child is launched through stdio with isolated temporary HOME/CODEX_HOME, no inherited provider credentials, no shell, explicit provider and read-only sandbox. It requests no permission escalation, asks one fixed synthetic-text task, validates echoed provider/model/workspace/sandbox and terminal identity, persists intent before send, and does not retry uncertain delivery. Live-probe journals are segregated, cannot be acknowledged as synthetic fixtures and do not contain tokens or raw model output. Real IDs are sensitive and the private unencrypted journal is for a disposable test host only. Read-only sandbox is **not** a guarantee of confidentiality from files readable on the host: use a disposable host without unrelated data. The exact CLI version constraint and response checks are intentionally conservative; verify the host schema and sandbox before enabling.

The disposable workspace is not a user repository. No workspace-write route, unrestricted sandbox, remote listener or automatic execution is enabled. Even a completed turn is only reported protocol completion, not an independently verified coding checkpoint. There is no real transport result yet. Injected test transports are labeled as synthetic evidence.

## Test plan

```sh
python3 -m unittest discover -s scripts/phase2 -v
```

63 Python tests passed locally, including 6 new gated-adapter tests and 8 next-stage contract tests. Android CI builds and tests the overlay plus upstream; review exact PR-head CI before declaring the JVM suite passed.

Reference: https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server

## Next-stage request contracts (disabled)

`next_stage_contracts.py` prepares scoped write and persistent-thread resume parameters for the reviewed protocol schema. It requires explicit evidence flags for owner-approved disposable host, real read-only completion and native sandbox validation; these flags are not proof provided by this repository. It specifies exact writable root, blocks network and extra temporary roots, limits a correction to one attempt after independent failure, and rejects ambiguous, active or ephemeral thread resume. A resume requires a newly authorized grant and matching thread, provider, model, root and policy. The read-only smoke driver uses ephemeral threads, so its thread cannot be resumed. These are pure builders/checkers, not connected to the live driver. Fixture evidence can never become a real checkpoint through them.

## Outstanding integration gates

- Authorized account on disposable host and actual app-specific grant issuance; verify CLI/host sandbox/permissions.
- Read-only task and actual terminal event; credential expiry/renewal and thread resume with documented evidence.
- Only after read-only validation, enable scoped workspace-write for a disposable Git repo; exercise one real correction and a checkpoint based on independent diff/test evidence.
- Secure authenticated Android-to-host connection and actual UI integration require a supported execution host and verified route. Do not expose an unauthenticated service or copy private tokens.
- Phase 2's live acceptance is pending, not waived. Phase 1 mock app remains network-free.
