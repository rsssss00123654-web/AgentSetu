# Privacy, provider access and usage

The current Android preview generates deterministic simulated plans, execution receipts, tests and review locally. It has no live network or accessibility permission. It is not intended for real repositories, production secrets or personal information. State is stored locally in the app's private directory; history displays only a limited vocabulary but project/task text remains in the dedicated fields and on disk. The app does not claim encrypted snapshots. Android backup is disabled by the manifest; clear app data only if you intend to erase local run state.

The separate developer-host read-only probe is disabled unless explicitly authorized; it requires an app-owned fresh grant and a reviewed disposable host. It does not copy credentials from another application, bypass quotas, or enable provider fallback. Its journal holds sensitive protocol identities in a private unencrypted directory, not raw credentials or model output. Use only synthetic workspaces until actual sandbox guarantees are tested.

No actual provider/account/plan usage has been verified. Real account eligibility, model availability, token quotas and costs depend on the applicable provider and supported route. Mock operation budgets are not real token budgets. The guarded host probe's observed-token STOP threshold may overshoot; it is not a provider-side billing limit. Never rely on the preview for spend guarantees.

No public APK distribution or actual device testing is claimed. Report security concerns via [SECURITY.md](../SECURITY.md); do not post credentials, raw logs or personal project data.
