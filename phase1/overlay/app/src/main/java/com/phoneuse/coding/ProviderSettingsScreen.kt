package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    onBack: () -> Unit,
) {
    var settings by remember { mutableStateOf(ProviderSettings()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var usage by remember { mutableStateOf<Map<String, ProviderUsageSummary>>(emptyMap()) }
    var planState by remember { mutableStateOf<PlanStatus?>(null) }
    var discovered by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var kind by remember { mutableStateOf(ProviderKind.OPENAI) }
    var model by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var maxCalls by remember { mutableStateOf("8") }
    var maxTokens by remember { mutableStateOf("8192") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(store) {
        try {
            settings = withContext(Dispatchers.IO) { store.load() }
            maxCalls = settings.maxCalls.toString()
            maxTokens = settings.maxObservedTokens.toString()
            usage = withContext(Dispatchers.IO) { simulationUsage.summary() }
            if (authorizedPlan != null) planState = authorizedPlan.status()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true; message = "Encrypted settings unavailable. Existing data was not replaced." }
        finally { loading = false }
    }

    fun without(r: ProviderRoute, id: String): ProviderRoute {
            val ids = r.profileIds.filterNot { it == id }
            return if (ids.size < 2) ProviderRoute(ProviderMode.SINGLE, ids) else r.copy(profileIds = ids)
    }
    fun remove(id: String) {
        settings = settings.copy(profiles = settings.profiles.filterNot { it.id == id },
            keys = settings.keys - id, planner = without(settings.planner, id), reviewer = without(settings.reviewer, id),
            developer = without(settings.developer, id))
    }
    fun toggle(p: ProviderProfile) {
        settings = settings.copy(profiles = settings.profiles.map { if (it.id == p.id) it.copy(enabled = !p.enabled) else it },
            planner = if (p.enabled) without(settings.planner, p.id) else settings.planner,
            developer = if (p.enabled) without(settings.developer, p.id) else settings.developer,
            reviewer = if (p.enabled) without(settings.reviewer, p.id) else settings.reviewer)
        message = "Profile status changed in draft. Save to apply."
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apiKey = ""; onBack() }, enabled = !loading) { Text("Back") }
                Text("AI providers", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
            }
            Text(if (authorizedPlan == null && catalogFactory == null) "Offline configuration. No provider requests or paid usage. Configure all three role routes; Codex execution is separate." else "Authorized provider setup. Model discovery and account operations may contact the selected provider. Codex execution is separate.")
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!loading && !failed) {
                // These controls are absent in the current offline launcher. A later reviewed
                // composition must inject both an authorized session and browser callback.
                if (authorizedPlan != null && openLoginBrowser != null) {
                    Text("ChatGPT session: ${planState?.name ?: "UNKNOWN"}")
                    OutlinedButton(onClick = {
                        loading = true
                        scope.launch {
                            try { planState = authorizedPlan.signIn(openLoginBrowser) }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Sign-in could not be verified." }
                            finally { loading = false }
                        }
                    }) { Text("Sign in with ChatGPT") }
                    if (planState != PlanStatus.SIGNED_OUT) OutlinedButton(onClick = {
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
                    }) { Text("Sign out") }
                }
                Text("Recorded offline simulation usage", style = MaterialTheme.typography.titleMedium)
                if (usage.isEmpty()) Text("No synthetic usage recorded")
                usage.forEach { (id, row) ->
                    val profile = settings.profiles.firstOrNull { it.id == id }
                    Text((profile?.let { it.kind.label + " · " + it.model } ?: "Removed profile") +
                        ": ${row.attempts} synthetic attempts, ${row.observedTokens} synthetic tokens" +
                        if (row.unknownUsage) " · Unknown usage present" else "")
                }
                Text("Saved profiles", style = MaterialTheme.typography.titleMedium)
                settings.profiles.forEach { p ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(p.kind.label + " · " + p.model)
                            Text(if (p.kind == ProviderKind.CHATGPT) "App-specific sign-in: ${planState?.name ?: "not enabled"}"
                                else if (settings.keys[p.id].isNullOrEmpty()) "No API key" else "API key configured")
                            OutlinedButton(onClick = { toggle(p) }) { Text(if (p.enabled) "Disable model" else "Enable model") }
                            if (catalogFactory != null && p.enabled) OutlinedButton(onClick = {
                                loading = true
                                scope.launch {
                                    try { discovered = p.id to catalogFactory(settings).discover(p) }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { message = "Model list unavailable." }
                                    finally { loading = false }
                                }
                            }) { Text("Discover models") }
                            OutlinedButton(onClick = { remove(p.id); if (discovered?.first == p.id) discovered = null; message = "Profile removed from draft. Save to apply." }) { Text("Remove") }
                        }
                    }
                }
                discovered?.let { (id, models) ->
                    val original = settings.profiles.firstOrNull { it.id == id }
                    if (original != null && models.isNotEmpty()) {
                        Text("Discovered models: ${models.size}")
                        ProviderChoice("Choose model for a new profile", models) { i ->
                            if (settings.profiles.size < 20) {
                                val nextId = UUID.randomUUID().toString()
                                val next = original.copy(id = nextId, model = models[i], enabled = true)
                                next.validate()
                                val key = settings.keys[id]
                                settings = settings.copy(profiles = settings.profiles + next,
                                    keys = if (key == null) settings.keys else settings.keys + (nextId to key))
                                discovered = null
                                message = "New model profile added. Select routes and save."
                            } else message = "Profile limit reached."
                        }
                    } else Text("No compatible models returned.")
                }
                Text("Add profile", style = MaterialTheme.typography.titleMedium)
                ProviderChoice(kind.label, ProviderKind.entries.map { it.label }) { i ->
                    kind = ProviderKind.entries[i]; endpoint = ""; apiKey = ""; model = ""
                }
                OutlinedTextField(model, { model = it }, label = { Text("Exact model ID") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                if (kind.needsBase) {
                    val hint = when (kind) {
                        ProviderKind.CLOUDFLARE -> "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1/"
                        ProviderKind.QWEN -> "Region-specific Alibaba Cloud HTTPS endpoint"
                        ProviderKind.NVIDIA -> "NVIDIA hosted or NIM HTTPS endpoint"
                        ProviderKind.OLLAMA, ProviderKind.LM_STUDIO -> "Trusted HTTPS gateway ending in /v1/"
                        else -> "HTTPS base URL"
                    }
                    OutlinedTextField(endpoint, { endpoint = it }, label = { Text("Base URL") },
                        placeholder = { Text(hint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else kind.fixedBase?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (kind != ProviderKind.CHATGPT) {
                    OutlinedTextField(apiKey, { apiKey = it }, label = { Text(if (kind.keyRequired) "API key" else "API key (optional)") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth())
                }
                Button(enabled = settings.profiles.size < 20, onClick = {
                    try {
                        val id = UUID.randomUUID().toString()
                        val p = ProviderProfile(id, kind, model.trim(), if (kind.needsBase) endpoint.trim() else "")
                        p.validate()
                        require(!kind.keyRequired || apiKey.isNotBlank())
                        val next = settings.copy(profiles = settings.profiles + p,
                            keys = if (kind == ProviderKind.CHATGPT || apiKey.isEmpty()) settings.keys else settings.keys + (id to apiKey))
                        require(apiKey.length <= 4096 && apiKey.none { it.isWhitespace() || it.isISOControl() })
                        settings = next
                        apiKey = ""; model = ""; endpoint = ""; message = "Profile added to draft. Save to apply."
                    } catch (_: Exception) { message = "Invalid model, HTTPS endpoint or API key." }
                }) { Text("Add profile") }

                val enabledProfiles = settings.profiles.filter { it.enabled }
                RouteEditor("Planner", settings.planner, enabledProfiles) { settings = settings.copy(planner = it) }
                RouteEditor("Developer (advice only)", settings.developer, enabledProfiles) { settings = settings.copy(developer = it) }
                RouteEditor("Reviewer", settings.reviewer, enabledProfiles) { settings = settings.copy(reviewer = it) }
                OutlinedTextField(maxCalls, { maxCalls = it }, label = { Text("Logical call limit (1–40)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(maxTokens, { maxTokens = it }, label = { Text("Observed token stop threshold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("First selected model is the default. Smart auto uses the approved order and falls back only after definite rejection or unavailability. Parallel sends the same bounded data to each approved destination. Combined requires exact agreement. Token monitoring is not a hard billing cap.")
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
                }) { Text("Test routing offline") }
                Button(onClick = {
                    try {
                        val next = settings.copy(maxCalls = maxCalls.toInt(), maxObservedTokens = maxTokens.toLong())
                        next.validate()
                        loading = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { store.save(next) }
                                settings = next; apiKey = ""; message = "Encrypted configuration saved."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Save failed. No live request was made." }
                            finally { loading = false }
                        }
                    } catch (_: Exception) { message = "Invalid limits or route. Multi-provider modes require at least two profiles." }
                }) { Text("Validate and save") }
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
    ProviderChoice(route.mode.name, ProviderMode.entries.map { it.name }) { i ->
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
