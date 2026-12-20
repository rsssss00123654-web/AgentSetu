# Execution modes — first increment

AgentSetu has an explicit execution mode screen in Core, Mobile Test and
Mobile Agent. Selecting an option navigates to an existing feature; it
does not submit a task or authorize sharing. The offline preview is unchanged.

| Route | Status | Requires a VM? |
| --- | --- | --- |
| Direct AI chat and advisory roles | Existing, explicitly enabled per session; live provider acceptance pending | No |
| HTTPS Codex host | Existing manual and automatic loop; account and safe live coding verification pending | No specific VM; a compatible isolated host is needed |
| Mobile relay / Termux | Existing experimental Mobile Agent only, subject to separate setup and consent | No specific VM |
| GitHub Actions runner dispatch | Not implemented | No |
| Codex Cloud | Not implemented | No |
| Smart Auto / cross-engine fallback | Not implemented | Depends on selected route |

A model-only response is proposed code, not executed code or verified test
evidence. The Core build retains its existing reduced-permission manifest
and does not expose local mobile relay controls. No new credentials,
permissions, package IDs, signing changes, deployments or auto-push behavior.

## Host compatibility increment

The host checks an exact CLI version before model calls; both manual and
automatic modes use the same command builder. The experimental 0.177.4
path supplies strict config validation, retains sandbox and approval
restrictions, and understands tagged final-answer events without treating
commentary as a structured decision. Ambiguous message phases, duplicate
final answers or unknown versions block. The previous version's untagged
single-message contract remains supported. Only reported input/output
usage is counted; extra counters do not imply hard billing enforcement.

Run local fixture validation:
```sh
python3 -m unittest discover -s scripts/host -v
```

32 tests passed in the development environment, including simulated
0.177.4 manual/automatic turns, tagged JSONL, unknown-version rejection and
existing host safety tests. No Android SDK/Gradle is available locally, so
the UI requires Android CI validation. No actual model call, deployment
or APK was made by this change. The owner's successful read-only Codex
smoke test does not establish write sandbox or complete host compatibility.

## Next increment

Implement a separately authorized GitHub Actions runner dispatch adapter
with scoped repository/workflow/branch identity, durable delivery receipts,
status reconciliation, cancellation and bounded evidence collection. Start
with a disposable runner fixture. Avoid credential transfer and no automatic
retry on uncertain delivery. Reuse the existing workflow policy and direct
AI advisory roles. Review official provider interfaces before adding Codex
Cloud or direct automatic cross-engine routing; unavailable routes should
remain visibly unavailable, not treated as successful simulations.
