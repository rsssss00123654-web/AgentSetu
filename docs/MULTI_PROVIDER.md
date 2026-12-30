# Multi-provider advisory engine (offline configuration preview)

This extends the pinned OpenPhoneUse ModelClient/ModelBackend and Phase2 model adapter. It does not add a network permission, start a server, connect to a real account, execute code, or publish an APK. The existing mock workflow remains unchanged. Live activation requires actual account/host/device verification and explicit approval of each destination and payload.

## Provider profiles

The Android launcher offers **AI provider settings** outside an active mock run. Add up to 20 profiles with distinct IDs, exact model IDs and user-owned API keys. Several profiles can use the same provider. Choose independent ordered Planner, Developer (advice), and Reviewer routes (up to four destinations each), logical request limits and observed token threshold. Coder stays the separately gated Codex host bridge; a generic model API is not a coding executor. To replace a profile/key, remove and re-add it, select routes again, and save.

| Provider | Adapter | Base URL |
| --- | --- | --- |
| ChatGPT subscription | OpenAI Responses via app-owned PlanAuth | fixed upstream; sign-in UI pending |
| OpenAI API | OpenAI Responses / ApiKeyAuth | fixed upstream |
| Claude API | native upstream Claude SDK, isolated per lease | fixed upstream |
| Gemini | upstream Chat Completions | fixed upstream |
| Grok | upstream Chat Completions | fixed upstream |
| DeepSeek | OpenAI-compatible | https://api.deepseek.com/ |
| Groq | OpenAI-compatible | https://api.groq.com/openai/v1/ |
| OpenRouter | OpenAI-compatible | https://openrouter.ai/api/v1/ |
| Mistral | OpenAI-compatible | https://api.mistral.ai/openai/v1/ |
| Qwen / Alibaba Cloud | OpenAI-compatible | enter matching workspace/region HTTPS base |
| NVIDIA NIM | OpenAI-compatible | enter approved hosted or self-hosted HTTPS base |
| Cerebras | OpenAI-compatible | https://api.cerebras.ai/v1/ |
| Cloudflare Workers AI | OpenAI-compatible | https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1/ |
| FreeModel | OpenAI-compatible candidate | https://freemodel.in/v1/ |
| BluesMinds | OpenAI-compatible | https://api.bluesminds.com/v1/ |
| Ollama | OpenAI-compatible | trusted HTTPS gateway to local server |
| LM Studio | OpenAI-compatible | trusted HTTPS gateway to local server |
| Custom | OpenAI-compatible | explicitly supplied HTTPS base |

No URL redirects in the shared upstream OkHttp-based client. No userinfo, queries, fragments or plaintext HTTP. Claude uses the separate upstream SDK client; its transport behavior is a remaining verification gate. No model names are guessed or automatically upgraded. Model compatibility and provider-side gateway routing/charges are not guaranteed by API shape; use a verified model and account. Providers that mandate server-side secrets need a trusted owner-operated gateway. Never embed shared production keys in an APK. The settings envelope is encrypted with the reused Android Keystore AES-GCM SecretBox, stored separately from workflow history. Missing or corrupted encrypted data fails closed rather than replacing it. Device Keystore behavior still needs verification. User-entered keys are masked; no API credentials in repository or workflow history.

## Five modes

- **Single:** one explicitly selected profile.
- **Fallback:** in selected order, only on missing/preflight-unavailable adapter or definitive HTTP 401/403/429 rejection before output. Unknown outcome, malformed response, invalid scope, partial output, network timeout or cancellation stops automatic fallback. No permit can add a provider by inference. Any paid destination requires explicit owner consent; a rejected response is not a billing guarantee.
- **Smart auto:** use the explicitly ordered default and approved fallbacks, with the same fail-closed conditions as fallback. No hidden model selection or pricing inference.
- **Parallel:** atomically reserve the configured fan-out and invoke selected providers concurrently; return candidates in configured order. Choose first valid configured result unless another branch is ambiguous; never auto-accept a live checkpoint.
- **Combined:** invoke selected providers concurrently; require all typed outputs to be identical. If they disagree, fail closed instead of making an extra synthesizer call or trusting a majority. This conservative rule can block harmless wording differences.

The same bounded input goes to every selected provider; therefore explicitly review destination and privacy exposure before enabling parallel/combined. Provider usage is observed per profile in a session, with a logical attempt ceiling reserved before dispatch and a token stop threshold. Unknown successful usage or ambiguous/cancelled delivery prevents additional requests. It is not a persistent billing ledger or provider-side cap, and in-flight parallel requests can overshoot. Logical attempts are not wire-request counts: pinned upstream clients can perform protocol-negotiation or authorization-refresh requests; this must be reviewed/verified before live enabling. All model outputs go through existing typed scope checks and the review adapter downgrades acceptance to BLOCKED. No model gets tools or native permissions.

## Validation

- Test routing offline in settings uses fixed synthetic data, fake responses, and no credentials or network. Fallback deliberately simulates a 429 from the first profile.
- 21 new JVM test methods exercise profiles and URLs, route modes, actual coroutine fan-out, consensus disagreement, rejection vs ambiguous failure, cancellation, budgets/usage, run binding, review veto, gate, encrypted storage interface and offline simulation.
- The GitHub Android workflow must verify exact PR head regression, lint, APK, merged manifest and dependency drift. No local Android toolchain is available in the coding workspace; no test-pass claim before CI.
- Actual app-owned sign-in, model endpoint/stream schema, provider client SDK behavior, real authenticated host transport, device encrypted storage, native permission routing, persistent live accounting and provider billing/limits remain pending. Only enable after owner-approved disposable tests; the offline workflow cannot activate these adapters.

Endpoint references (provider documentation; exact live behavior still unverified):
- https://api-docs.deepseek.com/
- https://console.groq.com/docs/openai
- https://openrouter.ai/developers
- https://docs.mistral.ai/inference/conversations/chat-completion
- https://www.alibabacloud.com/help/en/model-studio/base-url
- https://docs.nvidia.com/nim/large-language-models/get-started/quickstart
- https://inference-docs.cerebras.ai/api-reference/authentication
- https://developers.cloudflare.com/workers-ai/configuration/open-ai-compatibility/
- https://doc.bluesminds.com/docs/quickstart
- https://lmstudio.ai/docs/developer/openai-compat

## Unified role routing feature branch

Every profile can be enabled or disabled; disabling removes it from the draft routes. The first selected model is the default and the up control changes priority. Existing stored settings deserialize with all models enabled and no Developer advice route. Use Real AI chat to explicitly test any enabled single model or a saved role route; role tests disclose all destinations and show attempts and observed tokens without sending earlier chat history. Model discovery does not prove tool, streaming, image or billing capabilities. FreeModel uses the fixed compatible base; enter your own exact model IDs and key, and verify streaming on a disposable request. No model names are preselected or silently changed.

The experimental mobile automatic relay offers existing ChatGPT conversation or saved API routes for Planner/Reviewer. A configured Developer route provides bounded untrusted suggestions before the actual Codex or Termux execution step; leave it empty to skip advice. All selected providers are disclosed before the session. The API routes use one run-bound durable journal and existing limits. Missing usage, unknown outcome or invalid relay reply stops the loop. Combined requires exact text agreement for relay replies. Provider usage records are not monetary caps; no automatic merge, push or deployment is added. Existing Codex host execution is separate; model-only advice cannot run code. Actual provider/account and device verification remain pending.

## Smart API key setup and connection checks

Paste a key into the masked smart setup field. Local distinctive-prefix hints suggest a provider (including FreeModel); a generic or unrecognized key requires manual provider selection. A prefix is not authentication or proof of service identity. Confirm the selected destination and authorize discovery before sending the key to that one provider's catalog. The existing native/compatible catalog adapter is reused, with a temporary catalog identifier rather than a real chat model. No cross-provider key probing or automated provider switching occurs. A custom/region-specific HTTPS base remains owner-entered. Listed candidate chat models can be searched, paged and selected in bulk (up to the existing 20-profile limit). Add them to the draft or use a manual exact ID; save with the existing encrypted store.

In live-authorized builds only, test one or several enabled draft profiles after confirming all destinations and possible charges. Sequential text probes send a fixed tiny prompt and discard replies. Results distinguish successful text responses, usage uncertainty, authentication/permission errors, payment-required reports, rate limits, explicit maintenance reports, and unknown outcomes. Diagnostics depend on the upstream status/message; generic or ambiguous errors are not presumed to be paid-only or maintenance. The run uses the configured call/token threshold and a separate durable probe usage journal; uncertain delivery or usage stops remaining probes. Vision and tool support are marked unverified, not inferred from model names or text connectivity. Explicitly add a model with verified text and observed usage to any role's fallback list; consensus/parallel roles must be edited manually. No automatic live requests, no new permissions, no hard monetary billing cap. Actual endpoint compatibility, model entitlement and mobile testing remain pending.

## Request deadline handling

The adapter's own deadline (30 seconds by default; 90 seconds per provider attempt for manual role tests only) now produces an explicit unknown-delivery timeout result rather than silently cancelling the chat or role-test coroutine. A timed-out role attempt is recorded as UNKNOWN; the UI reports that delivery and usage may be unknown. Single-model chat reports the timeout and refreshes its recorded usage. Manual role tests use a 90-second local deadline and corresponding compatible HTTP read/call deadlines; ordinary chat, probes and other factory call sites retain the previous bounds. The Claude SDK transport may have its own deadline. No automatic retry or fallback after unknown delivery is introduced; external coroutine cancellation still propagates. Check the provider's usage before another explicitly approved request. Physical-device retest remains pending.

Manual role attempts also display sanitized known provider diagnostics and distinguish empty, oversized, unexpected tool/search and invalid usage responses from a generic unknown failure. No raw provider error body is shown or logged and the existing unknown-delivery stop policy remains unchanged. A fixture verifies each role's own saved profile, exact role-prefixed prompt, absence of tools/history and observed usage.

Catalog discovery explicitly distinguishes completed Anthropic cursor pages,
a bounded partial result and providers whose pagination coverage is unknown.
The displayed list is a filtered set of candidates (maximum 500), not proof
of entitlement, text/vision/tool capability or complete provider inventory.
A manual exact model ID remains available. The live usage ledger also persists
a local wall-clock high-water mark before pruning settled history; admission
stops on clock rollback rather than resetting the local daily limit. This is
not trusted provider billing or a tamper-resistant clock; existing records
without a watermark migrate from the newest retained timestamp.

For observed-only Chat Completions routes, owner-saved profile switches control
whether to send `reasoning_effort` (default omitted) and request streamed usage
(default on). They apply on the first request and do not cause compatibility
retries. Fixed capped routes cannot disable those required usage parameters;
missing/uncertain usage continues to stop automation. OpenAI, ChatGPT and
Claude use their separate native contracts. This is an explicit configuration
policy, not proof that any provider accepts a parameter or supports a model.
