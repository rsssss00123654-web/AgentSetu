# Phase 2 — structured integration preparation

## Decision and status

Phase 0 verified the installed Codex CLI's `initialize` handshake, but local sandbox initialization of `thread/start` was blocked. The owner deferred Google Cloud and authorized-account testing. We are preparing the structured App Server route first, not an Android accessibility relay, and not enabling a live transport. The Android preview remains offline; no new permission, credentials, endpoint, background service or optional host is installed.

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

21 synthetic tests passed locally. The dedicated CI job has read-only repository access and no provider credentials. Fixtures are not real Codex output.

## Gate before live integration

1. Owner explicitly authorizes a disposable host and account test; verify supported CLI version/config and account eligibility. No private token copying or quota bypass.
2. Prove read-only handshake and one real terminal event; ensure externally verified workspace, environment, sandbox and native approval rules. Add bounded stdio transport with cancellation, durable send intent and explicit reconciliation before any live turn. The current in-memory state machine is not sufficient to recover a remote turn.
3. Implement scoped workspace-write only after those checks. Prove an actual coding task, one correction, and an accepted checkpoint with independent diff/test evidence. Keep planner and reviewer separate, and investigate approved ModelBackend/PlanAuth reuse with eligible app-specific authentication.
4. Verify token expiry/renewal and thread resume with the authorized account. Do not claim success from mere reported status. Preserve raw evidence only with redaction and user consent.

These steps are not yet performed; Phase 2 is started, not completed.
