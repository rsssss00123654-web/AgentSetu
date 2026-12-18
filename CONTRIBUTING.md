# Contributing to AgentSetu

Thank you for helping build AgentSetu. The project has a pinned upstream audit and offline preview. Live integration remains deferred.

1. Search existing issues and discuss significant changes in a new issue.
2. Fork the repository and make a focused branch such as `docs/setup-guide` or `feat/workflow-store`.
3. Read [AGENTS.md](AGENTS.md), [BLUEPRINT.txt](BLUEPRINT.txt) and [UPSTREAM.md](UPSTREAM.md).
4. Keep changes small, document new behavior and include tests where applicable.
5. Run the verified local checks documented for the current development stage; include commands, outcomes and blockers.
6. Open a pull request against `main` with the reason for the change, evidence and risks.

## Standards

- Preserve upstream history, attribution and applicable third-party license notices.
- Contribute only work you have the right to license under MIT or explicitly disclosed compatible terms.
- Keep credentials, personal data and real account logs out of source, issues, test fixtures and screenshots.
- Prefer synthetic fixtures; use redacted evidence for real integration testing.
- Do not add unverified provider methods or bypass service restrictions.
- Follow the [Code of Conduct](CODE_OF_CONDUCT.md); report security concerns privately via [SECURITY.md](SECURITY.md).

Use [Phase 1 offline build and test instructions](docs/PHASE1_OFFLINE.md). Do not add live credentials or network/automation permissions to the mock preview.
