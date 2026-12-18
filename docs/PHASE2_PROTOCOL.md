# Phase 2 — structured integration preparation

## Decision and status

Phase 0 verified the installed Codex CLI's `initialize` handshake, but local sandbox initialization of `thread/start` was blocked. The owner deferred Google Cloud and authorized-account testing. We are preparing the structured App Server route first, not an Android accessibility relay, and not enabling a live transport. A bounded stdio transport for a fixed local synthetic child is now implemented. The Android preview remains offline; no new permission, credentials, endpoint, background service or optional host is installed.

`scripts/phase2/protocol_session.py` is a transport-independent protocol state machine exercised solely with synthetic messages. It does not launch Codex, open a socket, read credentials or change a workspace. It is not wired into the production app, planner or reviewer.

## Protocol evidence

Reviewed against `codex-cli 0.172.0-alpha.2` available in the development environment using `codex app-server generate-json-schema --out <temporary directory>`. Inspected InitializeParams/Response, ThreadStartParams/Response, TurnStartParams/Response, TurnCompletedNotification, TurnInterruptParams/Response, and the sandbox/approval variants. The generated schema is not vendored. This version is an observed development version, not a promise of compatibility with other releases.

References:
- [OpenAI Codex App Server](https://developers.openai.com/codex/app-server)
- [Sign in with ChatGPT — App Server](https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server)
- [Phase 0 results](audit/phase0-results.md)

The fixture requires the exact requested workspace, an ephemeral idle thread, read-only sandbox, denied network and approval policy "never". One fixed synthetic prompt is represented. No request can grant approval or widen scope. A turn receipt and terminal notification must match their identities. `completed` means protocol-reported status only, never an independently verified checkpoint. Interrupt acknowledgement is not cancellation confirmation. Missing, malformed or unexpected responses, timeouts, requests for approval and ambiguous delivery block further sends. The diagnostic summary exposes no raw path, prompt, token, message or identifier.

## Tests

From repo root, no account required:

```sh
python3 -m unittest discover -s scripts/phase2 -v
```

49 synthetic tests passed locally (21 protocol cases, 17 runner/journal cases, 3 CLI cases, 8 independent Git evidence cases). The dedicated CI job has read-only repository access and no provider credentials. Fixtures are not real Codex output.

## Offline fixture CLI and journal

Run only on a Linux/POSIX development machine (Python 3 and Git). This does not run Codex.

```sh
tmp=$(mktemp -d)
python3 scripts/phase2/fixture_cli.py --journal "$tmp/session" run
python3 scripts/phase2/fixture_cli.py --journal "$tmp/session" run --scenario disconnect
python3 scripts/phase2/fixture_cli.py --journal "$tmp/session" recover
```

The CLI reports a local fixture run ID, redacted state and evidence flags. For a blocked synthetic run, explicitly acknowledge it using the returned run ID before creating another fixture. Acknowledge closes only the local synthetic record and cannot be interpreted as remote cancellation.

```sh
python3 scripts/phase2/fixture_cli.py --journal "$tmp/session" acknowledge \
  --run-id LOCAL_FIXTURE_RUN_ID --confirm-fixture-only
```

- The child is a fixed isolated Python script spawned without a shell, inherited provider credentials or network calls. The bounded stdio implementation checks framing, bytes, deadline, EOF and process cleanup. The child is not a sandbox for untrusted code.
- The private SQLite directory retains state and synthetic receipt IDs. Writes are committed before sends; compare-and-swap versions and a process lock prevent duplicate owners. Restart recovery marks unresolved runs blocked; no automatic resend. The database is not encrypted and must not be used for real credentials or user data.
- A separate disposable Git fixture validates exact bytes, unchanged HEAD/branch, and only the expected file, rejecting completed claims without evidence. It is unrelated to the synthetic protocol child's output: the verifier deliberately does not accept a real checkpoint or assert real coding happened. Do not point this test helper at an existing project.
- No Android integration, live account, provider API, real correction or remote resume has been exercised.

## Upstream reuse review

At the pinned OpenPhoneUse revision, `app/ModelBackend.kt` creates a typed model client from `ModelAuth` and `ModelOptions`; `SettingsStore.chosenBackend` selects an explicit provider mode. `auth/PlanAuth.kt` contains app-specific registration, token storage, and refresh logic. These are reuse candidates for an authorized planner/reviewer, not activated by the offline launcher. AgentSetu must preserve separate app registration and explicitly selected provider, avoid a paid fallback, verify applicable eligibility and protect stored tokens. The live account gate is unchanged.

## Gate before live integration

1. Owner explicitly authorizes a disposable host and account test; verify supported CLI version/config and account eligibility. No private token copying or quota bypass.
2. Prove read-only handshake and one real terminal event; ensure externally verified workspace, environment, sandbox and native approval rules. The fixture-only stdio runner and SQLite intent journal now exercise these concepts. A production live transport, remote reconciliation and token renewal must still be proven before any live turn. Never treat acknowledgement of a blocked fixture as remote cancellation.
3. Implement scoped workspace-write only after those checks. Prove an actual coding task, one correction, and an accepted checkpoint with independent diff/test evidence. Keep planner and reviewer separate, and investigate approved ModelBackend/PlanAuth reuse with eligible app-specific authentication.
4. Verify token expiry/renewal and thread resume with the authorized account. Do not claim success from mere reported status. Preserve raw evidence only with redaction and user consent.

These steps are not yet performed; Phase 2 is started, not completed.
