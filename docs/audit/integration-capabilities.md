# Integration capability matrix — 2026-12-18

| Capability | Evidence | Status / decision |
|---|---|---|
| Direct planner and reviewer | ModelBackend factory + ModelClient; source inspected | Reuse candidate, no live inference |
| SIWC plan usage | Current official documentation describes authorized plan usage for OSS, locally hosted apps; identity alone is insufficient | Supported in docs, workspace/account/model entitlement unverified |
| Current existing ChatGPT conversation history | SIWC explicitly does not convey conversation or account-context access | Not via SIWC; manual authorized context paste |
| Codex app-server stdio | Local installed CLI 0.172.0-alpha.2 returned initialize success; isolated HOME, no credentials | Handshake verified only; production version must be pinned |
| Real coding task | No authenticated turn, file change, approval, resume or tests run | Open; owner-authorized disposable repo required |
| Codex CLI noninteractive | Current docs describe JSONL events and sandbox modes | Optional adapter, not preferred interactive approval flow |
| Android app-server process | No Android-compatible host/execution proof | Unsupported assumption; use supported PC/cloud VM owned by user, not a compulsory AgentSetu server |
| Existing ChatGPT/Codex UI relay | Upstream accessibility tools can inspect permitted windows; no target Android UI or service permission verified | Defer; no scraping, secure-window bypass, or session impersonation |
| Mock/manual | No provider calls required | First implementation path, test controller safely |

## Direct route constraints

Official Sign in with ChatGPT OSS documentation (checked 2026-12-18):
- [Overview](https://developers.openai.com/siwc/token-sharing-open-source)
- [Registration/sign-in](https://developers.openai.com/siwc/token-sharing-open-source/sign-in)
- [Codex app-server setup](https://developers.openai.com/siwc/token-sharing-open-source/codex-app-server)
- [Preview limitations](https://developers.openai.com/siwc/token-sharing-open-source/preview-limitations)
- [App-server protocol](https://developers.openai.com/codex/app-server)
- [Noninteractive Codex](https://developers.openai.com/codex/noninteractive)

Design: app-owned dynamic OAuth client, stable per-host ID, PKCE/state/nonce and validated identity; request only supported scopes; obtain explicit consent. Reuse upstream PlanAuth flow after rebranding and re-verification. Plan access is for eligible requests only, not unrestricted API or account history. Record actual inference result to prove model access. Use Responses streaming without server persistence, input history sent locally; omit unsupported parameters and hosted tools per preview documentation. Never reuse another app's registration or tokens.

For supported host, prefer app-server stdio and documented plan provider configuration (Responses HTTP/SSE). A trusted local app can supply its own current authorized access token to child process, not in CLI arguments or logs. Refresh through authorized flow; replace process with updated token and resume saved thread ID. For Android-to-host, first prove secure authenticated transport and token ownership; prefer independently authenticated host over raw token transfer. Remote WebSocket support is experimental; do not expose non-loopback listener without TLS/auth. No automatic switch between a plan or metered API key.

Protocol: initialize + initialized, thread/start, turn/start, monitor item and approval events, capture terminal turn/completed with actual completed status (failed/interrupted are not success). Bind thread and turn to a durable receipt. Implement approval messages and interruption according to exact pinned version's generated schema; do not invent RPC names. A model answer is not evidence of test execution. If a process fails after submitting then reconcile using stable IDs; never duplicate a job automatically. Use explicit least-privilege workspace and no automatic trust of project-provided MCP.

UI relay cannot be considered permitted merely because an accessibility service can see a window. Verify applicable plan, service/workspace terms, UI access and full response boundaries independently; use manual mode until confirmed. Refer to [OpenAI policies](https://openai.com/policies/) for applicable terms and service policies; no legal clearance claimed.

## Local protocol evidence

See [codex-protocol.log](codex-protocol.log). First isolated setup failed because CODEX_HOME directory was missing; corrected setup returned initialize result, sent initialized notification, terminated child process. No thread, turn, login or inference was attempted. This does not establish an Android transport or a plan entitlement.
