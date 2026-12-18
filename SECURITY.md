# Security policy

## Supported versions

AgentSetu is currently a design-stage project with no supported application releases. This policy covers repository content and future implementations.

## Reporting a vulnerability

Use GitHub's private vulnerability reporting feature on the [Security page](https://github.com/rsssss00123654-web/AgentSetu/security) if the repository has it enabled. If unavailable, open a minimal public issue requesting a private contact channel, without details of the vulnerability.

Include the affected revision, impact, safe reproduction steps and any suggested mitigation privately. Do not include authentication tokens, private keys, real account data or sensitive screenshots. Avoid destructive testing, unauthorized access or exposing third-party data.

Maintainers will triage reports as availability permits; no response-time guarantee is currently offered. Coordinate disclosure privately before publishing exploit details.

## Security principles

- Least-privilege, explicit repository and branch scope.
- No silent provider/account changes, quota evasion or broad credential access.
- Protect secrets using supported platform storage; redact logs.
- Explicit approval for destructive or sensitive actions.
- Fail closed on uncertain state; preserve checkpoints and support emergency stop.
