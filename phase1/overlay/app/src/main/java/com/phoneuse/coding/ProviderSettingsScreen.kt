package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.phoneuse.R
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Configuration only: no live requests, login or connection test from the offline launcher. */
@Composable
internal fun ProviderSettingsScreen(
    store: ProviderSettingsStore,
    simulationUsage: ProviderUsageJournal,
    authorizedPlan: AuthorizedPlanSession? = null,
    catalogFactory: ((ProviderSettings) -> ModelDiscovery)? = null,
    openLoginBrowser: ((String) -> Unit)? = null,
    healthJournal: ProviderUsageJournal? = null,
    onBack: () -> Unit,
) {
    var settings by remember { mutableStateOf(ProviderSettings()) }
    var backupOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var usage by remember { mutableStateOf<Map<String, ProviderUsageSummary>>(emptyMap()) }
    var planState by remember { mutableStateOf<PlanStatus?>(null) }
    var activePlanFingerprint by remember { mutableStateOf<String?>(null) }
    var activePlanRegistration by remember { mutableStateOf<String?>(null) }
    var planAccounts by remember { mutableStateOf(emptyList<PlanAccountChoice>()) }
    val context = LocalContext.current
    var discovered by remember { mutableStateOf<Pair<String, ModelCatalog>?>(null) }
    var kind by remember { mutableStateOf(ProviderKind.OPENAI) }
    var model by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var editingCredential by remember { mutableStateOf<String?>(null) }
    var replacementKey by remember { mutableStateOf("") }
    var draftConfirmed by remember { mutableStateOf(false) }
    var draftModels by remember { mutableStateOf<ModelCatalog?>(null) }
    var draftSelected by remember { mutableStateOf(emptyList<String>()) }
    var catalogFilter by remember { mutableStateOf("") }
    var testIds by remember { mutableStateOf(emptyList<String>()) }
    var testConfirmed by remember { mutableStateOf(false) }
    var health by remember { mutableStateOf<Map<String, ProviderHealthResult>>(emptyMap()) }
    var roleComparison by remember { mutableStateOf(emptyMap<String, Map<ProviderRole, String>>()) }
    var billingSnapshot by remember { mutableStateOf<Pair<String, com.phoneuse.model.AgentSetuOpenRouterSpend.KeySnapshot>?>(null) }
    var healthUsage by remember { mutableStateOf<Map<String, ProviderUsageSummary>>(emptyMap()) }
    var maxCalls by remember { mutableStateOf("8") }
    var maxTokens by remember { mutableStateOf("8192") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(testIds) { roleComparison = emptyMap() }
    LaunchedEffect(settings, maxCalls, maxTokens, activePlanFingerprint) {
        // A successful probe belongs only to the configuration that sent it.
        // Do not retain capability or billing evidence across draft edits/sign-in changes.
        billingSnapshot = null
        health = emptyMap()
        roleComparison = emptyMap()
        discovered = null
        testConfirmed = false
    }

    LaunchedEffect(store) {
        try {
            settings = withContext(Dispatchers.IO) { store.load() }
            maxCalls = settings.maxCalls.toString()
            maxTokens = settings.maxObservedTokens.toString()
            usage = withContext(Dispatchers.IO) { simulationUsage.summary() }
            if (authorizedPlan != null) {
                planState = authorizedPlan.status()
                planAccounts = authorizedPlan.accounts()
                activePlanFingerprint = authorizedPlan.activeAccountFingerprint()
                activePlanRegistration = authorizedPlan.activeRegistrationKey()
            }
            if (healthJournal != null) healthUsage = withContext(Dispatchers.IO) { healthJournal.summary() }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true; message = "Encrypted settings unavailable. Existing data was not replaced." }
        finally { loading = false }
    }

    fun without(r: ProviderRoute, id: String): ProviderRoute {
            val ids = r.profileIds.filterNot { it == id }
            return if (ids.size < 2) ProviderRoute(ProviderMode.SINGLE, ids) else r.copy(profileIds = ids)
    }
    fun resetDraftCatalog() {
        draftConfirmed = false; draftModels = null; draftSelected = emptyList(); catalogFilter = ""
    }
    fun remove(id: String) {
        if (editingCredential == id) { replacementKey = ""; editingCredential = null }
        testIds = testIds - id; testConfirmed = false; health = health - id
        settings = settings.copy(profiles = settings.profiles.filterNot { it.id == id },
            keys = settings.keys - id, credentialBindings = settings.credentialBindings - id, planner = without(settings.planner, id), reviewer = without(settings.reviewer, id),
            developer = without(settings.developer, id))
    }
    fun toggle(p: ProviderProfile) {
        testIds = testIds - p.id; testConfirmed = false; health = health - p.id
        settings = settings.copy(profiles = settings.profiles.map { if (it.id == p.id) it.copy(enabled = !p.enabled) else it },
            planner = if (p.enabled) without(settings.planner, p.id) else settings.planner,
            developer = if (p.enabled) without(settings.developer, p.id) else settings.developer,
            reviewer = if (p.enabled) without(settings.reviewer, p.id) else settings.reviewer)
        message = "Profile status changed in draft. Save to apply."
    }

    fun addFallback(role: ProviderRole, id: String) {
        try {
            check(settings.profiles.any { it.id == id && it.enabled })
            check(health[id]?.status == ProviderHealthStatus.WORKING)
            val route = SmartProviderSetup.addFallback(settings.route(role), id)
            settings = when (role) {
                ProviderRole.PLANNER -> settings.copy(planner = route)
                ProviderRole.DEVELOPER -> settings.copy(developer = route)
                ProviderRole.REVIEWER -> settings.copy(reviewer = route)
            }
            message = "Updated the role's draft route. Save to apply."
        } catch (_: Exception) { message = "Route full or uses parallel/combined. Edit the role manually." }
    }

    if (backupOpen) {
        ProviderBackupScreen(store) { restored ->
            if (restored != null) {
                settings = restored; maxCalls = restored.maxCalls.toString(); maxTokens = restored.maxObservedTokens.toString()
                testIds = emptyList(); testConfirmed = false; health = emptyMap(); discovered = null
                apiKey = ""; model = ""; endpoint = ""; resetDraftCatalog()
                message = "Restored provider settings."
            }
            backupOpen = false
        }
        return
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apiKey = ""; replacementKey = ""; editingCredential = null; onBack() }, enabled = !loading) { Text(stringResource(R.string.agentsetu_provider_back)) }
                Text(stringResource(R.string.agentsetu_provider_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
            }
            Text(if (authorizedPlan == null && catalogFactory == null) "Offline configuration. No provider requests or paid usage. Configure all three role routes; Codex execution is separate." else "Authorized provider setup. Model discovery and account operations may contact the selected provider. Codex execution is separate.")
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(enabled = !loading, onClick = {
                apiKey = ""; replacementKey = ""; editingCredential = null; resetDraftCatalog(); backupOpen = true
            }) { Text(stringResource(R.string.agentsetu_provider_backup)) }
            if (!loading && !failed) {
                // These controls are absent in the current offline launcher. A later reviewed
                // composition must inject both an authorized session and browser callback.
                if (authorizedPlan != null && openLoginBrowser != null) {
                    Text("ChatGPT session: ${planState?.name ?: "UNKNOWN"}")
                    activePlanFingerprint?.let { Text("Active account fingerprint: ${it.take(12)}") }
                    fun signIn(accountKey: String?, consent: Boolean = false) {
                        activePlanFingerprint = null
                        testConfirmed = false
                        health = emptyMap()
                        roleComparison = emptyMap()
                        resetDraftCatalog()
                        loading = true
                        scope.launch {
                            try {
                                planState = authorizedPlan.signIn(accountKey, openLoginBrowser, consent)
                                planAccounts = authorizedPlan.accounts()
                                activePlanFingerprint = authorizedPlan.activeAccountFingerprint()
                                activePlanRegistration = authorizedPlan.activeRegistrationKey()
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Sign-in could not be verified." }
                            finally { loading = false }
                        }
                    }
                    planAccounts.forEach { account ->
                        OutlinedButton(onClick = { signIn(account.key) }) {
                            Text("Continue with ChatGPT · ${account.label}")
                        }
                    }
                    OutlinedButton(onClick = { signIn(null) }) {
                        Text(if (planAccounts.isEmpty()) "Continue with ChatGPT" else "Register a different ChatGPT account/workspace")
                    }
                    if (planState == PlanStatus.NO_PLAN_SCOPE) {
                        Text("Signed in for account identity. The grant does not include ChatGPT plan usage. You can enable it or configure an API key.")
                        activePlanRegistration?.let { registration ->
                            OutlinedButton(onClick = { signIn(registration, consent = true) }) { Text("Enable ChatGPT plan usage") }
                        }
                    }
                    OutlinedButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://chatgpt.com/settings/usage"))) }
                        catch (_: Exception) { message = "Open ChatGPT usage settings manually." }
                    }) { Text("Manage ChatGPT plan usage and limits") }
                    Text("OpenAI API key: input pre-count and capped output. Claude API key: estimated input count with headroom and capped output. Groq, Cerebras, DeepSeek and OpenRouter: capped output only; input is observed after the call. ChatGPT plan and other routes use reported usage. No guaranteed dollar ceiling.")
                    Text(stringResource(R.string.agentsetu_provider_daily))
                    Text("Provider spend controls: Configure a dedicated project/key or workspace in the official console. Enforcement can lag. OpenRouter can optionally verify its per-key cap before generation; AgentSetu never changes billing rules.")
                    OutlinedButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://platform.openai.com/settings/organization/limits"))) }
                        catch (_: Exception) { message = "Open OpenAI API limits manually." }
                    }) { Text("OpenAI API spend limits") }
                    OutlinedButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://platform.claude.com/spending/spend-limits"))) }
                        catch (_: Exception) { message = "Open Claude spend limits manually." }
                    }) { Text("Claude API spend limits") }

                    if (planState != PlanStatus.SIGNED_OUT) OutlinedButton(onClick = {
                        activePlanFingerprint = null
                        activePlanRegistration = null
                        testConfirmed = false
                        health = emptyMap()
                        roleComparison = emptyMap()
                        resetDraftCatalog()
                        loading = true
                        scope.launch {
                            try {
                                val revoked = authorizedPlan.signOut()
                                planState = authorizedPlan.status()
                                message = if (revoked) "Signed out." else "Local sign-out; remote revocation unconfirmed."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Sign-out not confirmed." }
                            finally { loading = false }
                        }
                    }) { Text(stringResource(R.string.agentsetu_provider_signout)) }
                }
                Text("Recorded offline simulation usage", style = MaterialTheme.typography.titleMedium)
                if (usage.isEmpty()) Text("No synthetic usage recorded")
                usage.forEach { (id, row) ->
                    val profile = settings.profiles.firstOrNull { it.id == id }
                    Text((profile?.let { it.kind.label + " · " + it.model } ?: "Removed profile") +
                        ": ${row.attempts} synthetic attempts, ${row.observedTokens} synthetic tokens" +
                        if (row.unknownUsage) " · Unknown usage present" else "")
                }
                Text(stringResource(R.string.agentsetu_provider_profiles), style = MaterialTheme.typography.titleMedium)
                settings.profiles.forEach { p ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(p.kind.label + " · " + p.model)
                            Text(p.contractProtocol + " · exact model ID: " + p.model)
                            Text(p.kind.tokenCoverage.label)
                            Text(p.moneyCoverageLabel)
                            Text(stringResource(R.string.agentsetu_provider_capability))
                            Text(if (p.kind == ProviderKind.CHATGPT) "App-specific sign-in: ${planState?.name ?: "not enabled"}"
                                else if (settings.keys[p.id].isNullOrEmpty()) "No API key"
                                else if (settings.credentialApproved(p)) "API key configured · destination approved"
                                else "Saved API key · destination approval required")
                            if (p.kind == ProviderKind.CHATGPT) {
                                val bound = p.planAccountFingerprint
                                Text(when {
                                    bound == null -> "Bind this profile to your active ChatGPT account."
                                    bound == activePlanFingerprint -> "Bound to the active ChatGPT account · ${bound.take(12)}"
                                    else -> "Bound to another or signed-out ChatGPT account · ${bound.take(12)}"
                                })
                                activePlanFingerprint?.takeIf { it != bound }?.let { account ->
                                    OutlinedButton(onClick = {
                                        settings = settings.copy(profiles = settings.profiles.map {
                                            if (it.id == p.id) it.copy(planAccountFingerprint = account) else it
                                        })
                                        testConfirmed = false
                                        health = health - p.id
                                        message = "Account bound to this profile in draft. Save to apply."
                                    }) { Text("Bind to active ChatGPT account · ${account.take(12)}") }
                                }
                            }
                            if (p.kind != ProviderKind.CHATGPT) {
                                if (!settings.credentialApproved(p)) {
                                    Text("Approve this saved key only for: ${p.credentialDestination()}")
                                    OutlinedButton(onClick = {
                                        settings = settings.withProfileKey(p, settings.keys.getValue(p.id))
                                        testConfirmed = false; health = health - p.id; discovered = null
                                        message = "Destination approved in draft. Save to apply."
                                    }) { Text(stringResource(R.string.agentsetu_provider_approve_key)) }
                                }
                                if (editingCredential == p.id) {
                                    Text("Credential destination: ${p.credentialDestination()}")
                                    OutlinedTextField(replacementKey, { replacementKey = it.trim().take(4096) },
                                        label = { Text(stringResource(R.string.agentsetu_provider_key_replace)) }, singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth())
                                    OutlinedButton(enabled = replacementKey.isNotBlank(), onClick = {
                                        try {
                                            settings = settings.withProfileKey(p, replacementKey)
                                            replacementKey = ""; editingCredential = null
                                            testConfirmed = false; health = health - p.id; discovered = null
                                            roleComparison = emptyMap()
                                            message = "Replacement staged for this profile. Save to apply."
                                        } catch (_: IllegalArgumentException) { message = "Invalid key for this profile." }
                                    }) { Text(stringResource(R.string.agentsetu_provider_key_change)) }
                                    OutlinedButton(onClick = { replacementKey = ""; editingCredential = null }) { Text(stringResource(R.string.agentsetu_provider_key_cancel)) }
                                } else {
                                    OutlinedButton(onClick = { replacementKey = ""; editingCredential = p.id }) { Text(stringResource(R.string.agentsetu_provider_key_set)) }
                                    if (!settings.keys[p.id].isNullOrEmpty()) OutlinedButton(onClick = {
                                        settings = settings.withProfileKey(p, "")
                                        testConfirmed = false; health = health - p.id; discovered = null
                                        roleComparison = emptyMap()
                                        message = "Local key removal staged. Save to apply. Use the provider console to revoke the key."
                                    }) { Text(stringResource(R.string.agentsetu_provider_key_remove)) }
                                }
                            }
                            if (p.configurableChatParameters) {
                                Text("Compatibility parameters (one request; no automatic retry)")
                                Row {
                                    Checkbox(p.chatRequestReasoningEffort, onCheckedChange = { checked ->
                                        settings = settings.copy(profiles = settings.profiles.map {
                                            if (it.id == p.id) it.copy(chatRequestReasoningEffort = checked) else it
                                        })
                                        testConfirmed = false; health = health - p.id; roleComparison = emptyMap()
                                    })
                                    Text("Request reasoning_effort only if supported")
                                }
                                Row {
                                    Checkbox(p.chatRequestStreamUsage, onCheckedChange = { checked ->
                                        settings = settings.copy(profiles = settings.profiles.map {
                                            if (it.id == p.id) it.copy(chatRequestStreamUsage = checked) else it
                                        })
                                        testConfirmed = false; health = health - p.id; roleComparison = emptyMap()
                                    })
                                    Text("Request streaming usage (recommended)")
                                }
                                if (!p.chatRequestStreamUsage) Text(stringResource(R.string.agentsetu_provider_missing_usage))
                            }
                            if (p.kind == ProviderKind.OPENROUTER) {
                                Text("Read-only key metadata check contacts openrouter.ai. Amounts are key-wide provider-reported USD, not per-request reconciliation.")
                                OutlinedButton(enabled = !loading && settings.credentialApproved(p) && !settings.keys[p.id].isNullOrEmpty(), onClick = {
                                    billingSnapshot = null; loading = true
                                    val key = settings.keyFor(p)
                                    scope.launch {
                                        try {
                                            val meter = ProviderWireMeter(p)
                                            val client = secureProviderHttp().newBuilder().addInterceptor(meter.interceptor()).build()
                                            val evidence = com.phoneuse.model.AgentSetuOpenRouterSpend.fetchSnapshot(key, client)
                                            billingSnapshot = p.id to evidence
                                        } catch (e: CancellationException) { throw e }
                                        catch (_: Exception) { message = "Provider key metadata unavailable; no inference sent." }
                                        finally { loading = false }
                                    }
                                }) { Text(stringResource(R.string.agentsetu_provider_billing_read)) }
                                billingSnapshot?.takeIf { it.first == p.id }?.second?.let { evidence ->
                                    Text("Key usage USD: ${evidence.usage ?: "unknown"} · today: ${evidence.usageDaily ?: "unknown"} · BYOK: ${evidence.byokUsage ?: "unknown"}")
                                    Text("Limit: ${evidence.limit ?: "unknown"} · remaining: ${evidence.remaining ?: "unknown"} · cap available: ${evidence.finiteAvailable}")
                                    Text(stringResource(R.string.agentsetu_provider_billing_aggregate))
                                }
                                Row {
                                    Checkbox(p.requireProviderSpendCap, onCheckedChange = { checked ->
                                        settings = settings.copy(profiles = settings.profiles.map {
                                            if (it.id == p.id) it.copy(requireProviderSpendCap = checked) else it
                                        })
                                        testConfirmed = false
                                        message = "OpenRouter cap policy changed in draft. Save to apply."
                                    })
                                    Text(stringResource(R.string.agentsetu_provider_billing_cap))
                                }
                            }
                            if (healthJournal != null) {
                                Row {
                                    Checkbox(p.id in testIds, enabled = p.enabled, onCheckedChange = { checked ->
                                        testIds = if (checked) (testIds + p.id).distinct() else testIds - p.id
                                        testConfirmed = false
                                    })
                                    Text(stringResource(R.string.agentsetu_provider_select_test))
                                }
                                Text("Destination: " + (if (p.kind.native) p.kind.label + " native endpoint" else p.endpoint()))
                                health[p.id]?.let { result ->
                                    val statusLabel = stringResource(result.status.localizedResource())
                                    Text(result.tokens?.let { stringResource(R.string.agentsetu_health_tokens, statusLabel, it) } ?: statusLabel)
                                    Text(if (result.status in setOf(ProviderHealthStatus.WORKING, ProviderHealthStatus.WORKING_USAGE_UNKNOWN))
                                        "Text: verified by this probe · Vision/tools: not verified" else "Text/vision/tools: not verified")
                                    if (result.status == ProviderHealthStatus.WORKING) ProviderChoice("Add to role fallback", ProviderRole.entries.map { it.name }) {
                                        addFallback(ProviderRole.entries[it], p.id)
                                    }
                                }
                                healthUsage[p.id]?.let { count -> Text("Probe history: ${count.attempts} attempts, ${count.observedTokens} tokens" +
                                    (if (count.unknownUsage) " · unknown usage" else "") + (if (count.limitReached) " · provider limit reached" else "")) }
                            }
                            OutlinedButton(onClick = { toggle(p) }) { Text(if (p.enabled) "Disable model" else "Enable model") }
                            if (catalogFactory != null && p.enabled) OutlinedButton(onClick = {
                                loading = true
                                scope.launch {
                                    try { discovered = p.id to catalogFactory(settings).discover(p) }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { message = "Model list unavailable." }
                                    finally { loading = false }
                                }
                            }) { Text(stringResource(R.string.agentsetu_provider_discover)) }
                            OutlinedButton(onClick = { remove(p.id); if (discovered?.first == p.id) discovered = null; message = "Profile removed from draft. Save to apply." }) { Text(stringResource(R.string.agentsetu_provider_remove)) }
                        }
                    }
                }
                if (healthJournal != null && authorizedPlan != null) {
                    Text(stringResource(R.string.agentsetu_provider_tests), style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = {
                        testIds = settings.profiles.filter { it.enabled }.map { it.id }; testConfirmed = false
                    }) { Text(stringResource(R.string.agentsetu_provider_select_all)) }
                    OutlinedButton(onClick = { testIds = emptyList(); testConfirmed = false }) { Text(stringResource(R.string.agentsetu_provider_clear_selection)) }
                    Text(stringResource(R.string.agentsetu_health_batch_disclosure, testIds.size))
                    Row { Checkbox(testConfirmed, onCheckedChange = { testConfirmed = it })
                        Text(stringResource(R.string.agentsetu_provider_consent)) }
                    Text(stringResource(R.string.agentsetu_provider_matrix))
                    OutlinedButton(enabled = testConfirmed && testIds.isNotEmpty() && (maxCalls.toIntOrNull() ?: 0) >= testIds.size * ProviderRole.entries.size, onClick = {
                        val selected = testIds.toList()
                        val draft = settings.copy(maxCalls = maxCalls.toInt(), maxObservedTokens = maxTokens.toLongOrNull() ?: 0)
                        testConfirmed = false
                        roleComparison = emptyMap()
                        loading = true
                        scope.launch {
                            try {
                                val (comparison, summary) = withContext(Dispatchers.IO) {
                                    draft.validate()
                                    val result = ProviderHealth.compareRoleMatrix(draft, selected,
                                        ProviderAdapterFactory.roleRouting(draft, authorizedPlan, true), healthJournal)
                                    result to healthJournal.summary()
                                }
                                roleComparison = comparison; healthUsage = summary
                                message = "Role comparison finished. Review each role's result."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Role comparison interrupted or blocked. Inspect usage before trying again." }
                            finally { loading = false }
                        }
                    }) { Text(stringResource(R.string.agentsetu_provider_matrix_button)) }
                    roleComparison.forEach { (id, results) ->
                        settings.profiles.singleOrNull { it.id == id }?.let { Text("${it.kind.label} · ${it.model}") }
                        results.forEach { (role, result) -> Text("${role.name} · $result") }
                    }
                    Button(enabled = testConfirmed && testIds.isNotEmpty(), onClick = {
                        testConfirmed = false
                        try {
                            val draft = settings.copy(maxCalls = maxCalls.toInt(), maxObservedTokens = maxTokens.toLong())
                            draft.validate()
                            val selected = testIds.toList()
                            health = health - selected.toSet()
                            loading = true
                            scope.launch {
                                try {
                                    val results = withContext(Dispatchers.IO) {
                                        ProviderHealth.run(draft, selected,
                                            ProviderAdapterFactory(draft, authorizedPlan, true), healthJournal)
                                    }
                                    health = health + results.associateBy { it.profileId }
                                    healthUsage = withContext(Dispatchers.IO) { healthJournal.summary() }
                                    message = "Connection tests finished. Check each model's result."
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { message = "Test interrupted or journal unavailable. Inspect usage; no automatic retry." }
                                finally { loading = false }
                            }
                        } catch (_: Exception) { message = "Invalid configuration or limits. No test started." }
                    }) { Text(stringResource(R.string.agentsetu_provider_test_button)) }
                }
                discovered?.let { (id, catalog) ->
                    val models = catalog.models
                    Text(catalog.coverageLabel)
                    catalog.requestAttempts?.let { Text("Catalog HTTP attempts: $it (not inference or billing evidence)") }
                    val original = settings.profiles.firstOrNull { it.id == id }
                    if (original != null && models.isNotEmpty()) {
                        Text("Discovered models: ${models.size}")
                        ProviderChoice("Choose model for a new profile", models) { i ->
                            if (settings.profiles.size < 20) {
                                val nextId = UUID.randomUUID().toString()
                                val next = original.copy(id = nextId, model = models[i], enabled = true)
                                next.validate()
                                val key = settings.keyFor(original)
                                settings = settings.copy(profiles = settings.profiles + next).let {
                                    if (key.isEmpty()) it else it.withProfileKey(next, key)
                                }
                                discovered = null
                                message = "New model profile added. Select routes and save."
                            } else message = "Profile limit reached."
                        }
                    } else Text(stringResource(R.string.agentsetu_provider_no_models))
                }
                Text(stringResource(R.string.agentsetu_provider_add), style = MaterialTheme.typography.titleMedium)
                if (kind != ProviderKind.CHATGPT) {
                    OutlinedTextField(apiKey, { apiKey = it.trim(); resetDraftCatalog() }, label = { Text(if (kind.keyRequired) "API key" else "API key (optional)") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth())
                    val suggestion = SmartProviderSetup.suggest(apiKey)
                    if (suggestion != null) {
                        Text("Detected provider hint: " + suggestion.label + " (confirm before sending)")
                        OutlinedButton(onClick = {
                            kind = suggestion; endpoint = ""; model = ""; resetDraftCatalog()
                        }) { Text("Use detected provider") }
                    } else if (apiKey.isNotBlank()) Text("Key format not uniquely recognized. Select its provider manually. No key has been sent.")
                }
                ProviderChoice(kind.label, ProviderKind.entries.map { it.label }) { i ->
                    kind = ProviderKind.entries[i]; endpoint = ""; model = ""; resetDraftCatalog()
                    if (kind == ProviderKind.CHATGPT) apiKey = ""
                }
                if (kind.needsBase) {
                    val hint = when (kind) {
                        ProviderKind.CLOUDFLARE -> "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1/"
                        ProviderKind.QWEN -> "Region-specific Alibaba Cloud HTTPS endpoint"
                        ProviderKind.NVIDIA -> "NVIDIA hosted or NIM HTTPS endpoint"
                        ProviderKind.OLLAMA, ProviderKind.LM_STUDIO -> "Trusted HTTPS gateway ending in /v1/"
                        else -> "HTTPS base URL"
                    }
                    OutlinedTextField(endpoint, { endpoint = it; resetDraftCatalog() }, label = { Text(stringResource(R.string.agentsetu_provider_base_url)) },
                        placeholder = { Text(hint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else kind.fixedBase?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (catalogFactory != null) {
                    Text("Discover from: " + kind.label + (if (kind.needsBase) " · " + endpoint else kind.fixedBase?.let { " · $it" }.orEmpty()))
                    Row {
                        Checkbox(draftConfirmed, onCheckedChange = { draftConfirmed = it })
                        Text(stringResource(R.string.agentsetu_provider_discover_consent))
                    }
                    OutlinedButton(enabled = draftConfirmed && (kind != ProviderKind.CHATGPT || activePlanFingerprint != null), onClick = {
                        try {
                            val (probeSettings, profile) = SmartProviderSetup.catalogSettings(kind, endpoint, apiKey,
                                activePlanFingerprint.takeIf { kind == ProviderKind.CHATGPT })
                            draftConfirmed = false; draftModels = null; draftSelected = emptyList(); catalogFilter = ""
                            loading = true
                            scope.launch {
                                try {
                                    draftModels = withContext(Dispatchers.IO) { catalogFactory(probeSettings).discover(profile) }
                                    message = "Catalog received. Listed models are not proof of entitlement or capability."
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { message = "Catalog unavailable. Check provider, endpoint or key; manual model ID remains available." }
                                finally { loading = false }
                            }
                        } catch (_: Exception) { message = "Invalid provider, key or HTTPS endpoint. No discovery started." }
                    }) { Text(stringResource(R.string.agentsetu_provider_discover_available)) }
                    draftModels?.let { catalog ->
                        val models = catalog.models
                        Text(catalog.coverageLabel)
                    catalog.requestAttempts?.let { Text("Catalog HTTP attempts: $it (not inference or billing evidence)") }
                        Text("${models.size} candidate chat models returned (bounded catalog).")
                        OutlinedTextField(catalogFilter, { catalogFilter = it.take(160) }, label = { Text(stringResource(R.string.agentsetu_provider_search)) }, singleLine = true)
                        val matches = models.filter { it.contains(catalogFilter, ignoreCase = true) }
                        // Render a bounded page to keep the settings screen responsive.
                        var page by remember(catalogFilter, models) { mutableStateOf(0) }
                        val start = page * 20
                        matches.drop(start).take(20).forEach { id -> Row {
                            Checkbox(id in draftSelected, enabled = id in draftSelected || draftSelected.size < 20 - settings.profiles.size,
                                onCheckedChange = { checked ->
                                    draftSelected = if (checked) draftSelected + id else draftSelected - id
                                })
                            Text(id)
                        } }
                        Row {
                            OutlinedButton(enabled = page > 0, onClick = { page-- }) { Text(stringResource(R.string.agentsetu_provider_prev)) }
                            OutlinedButton(enabled = start + 20 < matches.size, onClick = { page++ }) { Text(stringResource(R.string.agentsetu_provider_next)) }
                        }
                        Text("${draftSelected.size} selected · Text, vision and tools require separate verification.")
                        Button(enabled = draftSelected.isNotEmpty() && draftSelected.size <= 20 - settings.profiles.size, onClick = {
                            try {
                                val added = draftSelected.map { id ->
                                    ProviderProfile(UUID.randomUUID().toString(), kind, id, if (kind.needsBase) endpoint.trim() else "",
                                        planAccountFingerprint = activePlanFingerprint.takeIf { kind == ProviderKind.CHATGPT })
                                }
                                val next = added.fold(settings.copy(profiles = settings.profiles + added)) { draft, p ->
                                    if (apiKey.isEmpty()) draft else draft.withProfileKey(p, apiKey)
                                }
                                require(!kind.keyRequired || apiKey.isNotBlank())
                                next.validate(); settings = next
                                testIds = added.map { it.id }; testConfirmed = false
                                apiKey = ""; model = ""; endpoint = ""; resetDraftCatalog()
                                message = "Models added to draft and selected for testing. Save to apply."
                            } catch (_: Exception) { message = "Unable to add selected models. Check settings and profile limit." }
                        }) { Text(stringResource(R.string.agentsetu_provider_add_selected)) }
                    }
                }
                OutlinedTextField(model, { model = it }, label = { Text(stringResource(R.string.agentsetu_provider_manual)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                if (kind != ProviderKind.CHATGPT && apiKey.isNotEmpty()) {
                    Text(stringResource(R.string.agentsetu_provider_key_scope))
                }
                Button(enabled = settings.profiles.size < 20, onClick = {
                    try {
                        val id = UUID.randomUUID().toString()
                        val p = ProviderProfile(id, kind, model.trim(), if (kind.needsBase) endpoint.trim() else "",
                            planAccountFingerprint = activePlanFingerprint.takeIf { kind == ProviderKind.CHATGPT })
                        p.validate()
                        require(!kind.keyRequired || apiKey.isNotBlank())
                        val next = settings.copy(profiles = settings.profiles + p).let {
                            if (kind == ProviderKind.CHATGPT || apiKey.isEmpty()) it else it.withProfileKey(p, apiKey)
                        }
                        require(apiKey.length <= 4096 && apiKey.none { it.isWhitespace() || it.isISOControl() })
                        settings = next
                        apiKey = ""; model = ""; endpoint = ""; resetDraftCatalog(); message = "Profile added to draft. Save to apply."
                    } catch (_: Exception) { message = "Invalid model, HTTPS endpoint or API key." }
                }) { Text(stringResource(R.string.agentsetu_provider_add_profile)) }

                val enabledProfiles = settings.profiles.filter { it.enabled }
                RouteEditor("Planner", settings.planner, enabledProfiles) { settings = settings.copy(planner = it) }
                RouteEditor("Developer (advice only)", settings.developer, enabledProfiles) { settings = settings.copy(developer = it) }
                RouteEditor("Reviewer", settings.reviewer, enabledProfiles) { settings = settings.copy(reviewer = it) }
                OutlinedTextField(maxCalls, { maxCalls = it }, label = { Text(stringResource(R.string.agentsetu_provider_call_limit)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(maxTokens, { maxTokens = it }, label = { Text(stringResource(R.string.agentsetu_provider_token_limit)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("First selected model is the default. Smart auto uses the approved order and falls back only after definite rejection or unavailability. Parallel sends the same bounded data to each approved destination. Combined requires all providers to agree on the full answer or structured relay decision. Token monitoring is not a hard billing cap.")
                OutlinedButton(onClick = {
                    try {
                        val draft = settings.copy(maxCalls = maxCalls.toInt(), maxObservedTokens = maxTokens.toLong())
                        draft.validate()
                        loading = true
                        scope.launch {
                            try {
                                message = withContext(Dispatchers.IO) { ProviderRouteSimulation.run(draft, simulationUsage) }
                                usage = withContext(Dispatchers.IO) { simulationUsage.summary() }
                            }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Configure valid planner and reviewer routes first. Developer advice is tested when configured." }
                            finally { loading = false }
                        }
                    } catch (_: Exception) { message = "Invalid limits or route." }
                }) { Text(stringResource(R.string.agentsetu_provider_offline_test)) }
                Button(onClick = {
                    try {
                        val next = settings.copy(maxCalls = maxCalls.toInt(), maxObservedTokens = maxTokens.toLong())
                        next.validate()
                        loading = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { store.save(next) }
                                settings = next; apiKey = ""; resetDraftCatalog(); message = "Encrypted configuration saved."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Save failed. No live request was made." }
                            finally { loading = false }
                        }
                    } catch (_: Exception) { message = "Invalid limits or route. Multi-provider modes require at least two profiles." }
                }) { Text(stringResource(R.string.agentsetu_provider_save)) }
            }
            if (message.isNotEmpty()) Text(message)
        }
    }
}

@Composable
private fun ProviderChoice(label: String, choices: List<String>, choose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEachIndexed { index, value ->
                DropdownMenuItem(text = { Text(value) }, onClick = { open = false; choose(index) })
            }
        }
    }
}

@Composable
private fun RouteEditor(label: String, route: ProviderRoute, profiles: List<ProviderProfile>, change: (ProviderRoute) -> Unit) {
    Text(label, style = MaterialTheme.typography.titleMedium)
    ProviderChoice(route.mode.displayLabel, ProviderMode.entries.map { it.displayLabel }) { i ->
        val mode = ProviderMode.entries[i]
        change(route.copy(mode = mode, profileIds = if (mode == ProviderMode.SINGLE) route.profileIds.take(1) else route.profileIds))
    }
    profiles.forEach { p ->
        val index = route.profileIds.indexOf(p.id)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(checked = index >= 0, onCheckedChange = { checked ->
                val ids = when {
                    !checked -> route.profileIds - p.id
                    route.mode == ProviderMode.SINGLE -> listOf(p.id)
                    route.profileIds.size < 4 -> route.profileIds + p.id
                    else -> route.profileIds
                }
                change(route.copy(profileIds = ids))
            })
            Text((if (index >= 0) "${index + 1}. " else "") + p.kind.label + " · " + p.model,
                modifier = Modifier.weight(1f).padding(top = 12.dp))
            if (index > 0) TextButton(onClick = {
                val ids = route.profileIds.toMutableList()
                ids[index] = ids[index - 1]; ids[index - 1] = p.id
                change(route.copy(profileIds = ids))
            }) { Text("↑") }
        }
    }
}

private fun ProviderHealthStatus.localizedResource(): Int = when (this) {
    ProviderHealthStatus.WORKING -> R.string.agentsetu_health_working
    ProviderHealthStatus.WORKING_USAGE_UNKNOWN -> R.string.agentsetu_health_working_usage_unknown
    ProviderHealthStatus.INVALID_KEY -> R.string.agentsetu_health_invalid_key
    ProviderHealthStatus.PERMISSION_DENIED -> R.string.agentsetu_health_permission_denied
    ProviderHealthStatus.PAID_ONLY -> R.string.agentsetu_health_paid_only
    ProviderHealthStatus.RATE_LIMITED -> R.string.agentsetu_health_rate_limited
    ProviderHealthStatus.LIMIT_REACHED -> R.string.agentsetu_health_limit_reached
    ProviderHealthStatus.MAINTENANCE -> R.string.agentsetu_health_maintenance
    ProviderHealthStatus.MODEL_UNAVAILABLE -> R.string.agentsetu_health_model_unavailable
    ProviderHealthStatus.UNAVAILABLE -> R.string.agentsetu_health_unavailable
    ProviderHealthStatus.UNKNOWN -> R.string.agentsetu_health_unknown
    ProviderHealthStatus.TIMED_OUT -> R.string.agentsetu_health_timed_out
    ProviderHealthStatus.INCOMPLETE_STREAM -> R.string.agentsetu_health_incomplete_stream
    ProviderHealthStatus.INCOMPLETE_RESPONSE -> R.string.agentsetu_health_incomplete_response
    ProviderHealthStatus.INVALID_RESPONSE -> R.string.agentsetu_health_invalid_response
    ProviderHealthStatus.NETWORK_ERROR -> R.string.agentsetu_health_network_error
    ProviderHealthStatus.NOT_TESTED -> R.string.agentsetu_health_not_tested
}
