package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** A single approved destination per send. Never fallback/retry automatically. */
internal suspend fun sendMobileChat(settings: ProviderSettings, profile: ProviderProfile, prompt: String,
    previous: List<MobileChatTurn>, resolver: ProviderResolver, usage: ProviderUsageJournal): MobileChatTurn =
    withContext(Dispatchers.IO) {
        settings.validate()
        require(profile.enabled && settings.profiles.singleOrNull { it.id == profile.id } == profile)
        require(prompt.isNotBlank() && prompt.length <= 4000)
        val lease = checkNotNull(resolver.resolve(profile)) { "Provider unavailable" }
        try {
            val batch = checkNotNull(usage.reserve(UUID.randomUUID().toString(), listOf(profile.id), 1,
                settings.maxObservedTokens, settings.usageScopes()))
            var outcome = ProviderAttempt<String>(profile.id, ProviderAttemptState.UNKNOWN)
            try {
                val result = lease.adapter.chat(prompt, previous.filter { it.profileId == profile.id })
                outcome = ProviderAttempt(profile.id, ProviderAttemptState.SUCCESS, result.value, result.usage)
                MobileChatTurn(profile.id, prompt, result.value)
            } catch (e: ProviderRejected) {
                outcome = ProviderAttempt(profile.id, if (e.diagnostic == ProviderHealthStatus.LIMIT_REACHED) ProviderAttemptState.LIMIT_REACHED else ProviderAttemptState.REJECTED)
                throw e
            } finally {
                withContext(NonCancellable) { usage.finish(batch, listOf(outcome.copy(wireUsage = lease.transportUsage()))) }
            }
        } finally { lease.close() }
    }

@Composable
internal fun MobileTestChat(store: ProviderSettingsStore, plan: AuthorizedPlanSession, history: MobileChatHistory,
    usage: ProviderUsageJournal, onBack: () -> Unit) {
    var settings by remember { mutableStateOf<ProviderSettings?>(null) }
    var turns by remember { mutableStateOf(emptyList<MobileChatTurn>()) }
    var selected by remember { mutableStateOf("") }
    var routeRole by remember { mutableStateOf<ProviderRole?>(null) }
    var routeOutput by remember { mutableStateOf("") }
    var recordedUsage by remember { mutableStateOf<Map<String, ProviderUsageSummary>>(emptyMap()) }
    var prompt by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var reconciliation by remember { mutableStateOf<UsageEntry?>(null) }
    var verifiedTokens by remember { mutableStateOf("") }
    var evidenceSha256 by remember { mutableStateOf("") }
    var confirmedRecord by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val preview = remember { MutableStateFlow("") }
    val streaming by preview.collectAsState()
    var planStatus by remember { mutableStateOf<PlanStatus?>(null) }
    LaunchedEffect(settings) {
        if (settings?.profiles?.any { it.enabled && it.kind == ProviderKind.CHATGPT } == true) {
            try { planStatus = withContext(Dispatchers.IO) { plan.status() } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { planStatus = null }
        }
    }
    val routeReadiness = routeRole?.let { settings?.routeReadiness(it, planStatus) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { store.load() to history.load() }
            settings = saved.first; turns = saved.second
            recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "Encrypted chat/settings unavailable." }
        finally { busy = false }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled = !busy, onClick = onBack) { Text("Back") }
        Text("Real AI chat · Mobile test", style = MaterialTheme.typography.headlineSmall)
        Text("Requests may use paid quota. Single model chat sends up to 3 recent same-profile exchanges. Role tests use only the current message and approved route. No coding tools. Local UTC-day ceilings per profile: 100 attempts and 1,000,000 observed tokens. Provider spend can differ.")
        Row { RadioButton(routeRole == null, enabled = !busy, onClick = { routeRole = null; consent = false; routeOutput = "" }); Text("Single model / connection test") }
        ProviderRole.entries.forEach { role -> Row {
            RadioButton(routeRole == role, enabled = !busy, onClick = { routeRole = role; consent = false; routeOutput = "" })
            Text("Test ${role.name} route (advice only)")
        } }
        if (routeRole != null) {
            val route = settings?.route(checkNotNull(routeRole))
            Text("Mode: ${route?.mode?.localizedLabel() ?: "not configured"}")
            routeReadiness?.let { Text(it.localizedMessage()) }
            route?.profileIds?.forEach { id -> settings?.profiles?.firstOrNull { it.id == id }?.let { p ->
                Text(p.kind.label + " · " + p.model + if (!p.kind.native) " · " + p.endpoint() else "")
            } }
        }
        if (routeRole == null) settings?.profiles?.filter { it.enabled }?.forEach { p ->
            Row {
                RadioButton(selected == p.id, enabled = !busy, onClick = { selected = p.id; consent = false })
                Text(p.kind.label + " · " + p.model + if (p.kind.needsBase) " · " + p.endpoint() else "")
            }
        }
        if (routeRole == null) turns.filter { it.profileId == selected }.forEach { t ->
            Text("You", style = MaterialTheme.typography.labelLarge); Text(t.prompt)
            Text("AI", style = MaterialTheme.typography.labelLarge); Text(t.answer)
        }
        OutlinedTextField(prompt, { prompt = it.take(3800); consent = false }, enabled = !busy,
            label = { Text("Message") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Row { Checkbox(consent, { consent = it }, enabled = !busy)
            Text(if (routeRole == null) "Send this message and recent same-profile context to the selected provider. Do not include secrets." else "Authorize every listed destination and possible fallback/parallel charges. No chat history is sent. Do not include secrets.") }
        Button(enabled = !busy && consent && prompt.isNotBlank() && settings != null && (if (routeRole == null) selected.isNotBlank() else routeReadiness?.ready == true), onClick = {
            val saved = checkNotNull(settings)
            val role = routeRole
            val profile = saved.profiles.firstOrNull { it.id == selected && it.enabled }
            val input = prompt
            consent = false; busy = true; message = ""; routeOutput = ""; preview.value = ""
            scope.launch {
                try {
                    if (role != null) {
                        val route = saved.route(role)
                        val result = withContext(Dispatchers.IO) {
                            MultiProviderEngine(saved, ProviderPermit(UUID.randomUUID().toString(), route.profileIds.toSet()),
                                ProviderAdapterFactory.roleRouting(saved, plan, true), usage).advise(role, input)
                        }
                        routeOutput = result.attempts.joinToString("\n") { attempt ->
                            val label = saved.profiles.first { it.id == attempt.profileId }.model
                            "$label · ${attempt.routingDiagnostic()}" + (attempt.value?.let { "\n$it" } ?: "")
                        }
                        message = result.routingDiagnostic(role, route.mode).lineSequence().first()
                        prompt = ""
                    } else {
                    val chosen = checkNotNull(profile)
                    if (chosen.kind == ProviderKind.CHATGPT)
                        check(plan.status() in setOf(PlanStatus.READY, PlanStatus.REFRESH_REQUIRED))
                    val factory = ProviderAdapterFactory(saved, plan, true, onStreamText = { id, delta ->
                        if (id == chosen.id) preview.value = delta
                    })
                    val answer = sendMobileChat(saved, chosen, input, turns, factory, usage)
                    turns = withContext(Dispatchers.IO) { history.append(answer) }
                    prompt = ""; message = "Response saved locally."
                    }
                    recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
                } catch (e: CancellationException) { throw e }
                catch (e: ProviderRejected) {
                    message = if (e.diagnostic == ProviderHealthStatus.LIMIT_REACHED) "Provider spend or plan limit reached. Review provider usage before starting another run." else "Provider rejected the request: ${e.diagnostic.label}."
                    recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
                }
                catch (e: ProviderResponseInvalid) {
                    message = "${e.reason.label}. Delivery and usage may be unknown; no automatic retry."
                    recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
                }
                catch (e: ProviderProbeUnknown) {
                    message = "${e.status.label}. Delivery and usage may be unknown; no automatic retry."
                    recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
                }
                catch (_: ProviderRequestTimedOut) {
                    message = "Request timed out. Delivery and usage may be unknown; check provider usage before another request. No automatic retry."
                    recordedUsage = withContext(Dispatchers.IO) { usage.summary() }
                }
                catch (_: Exception) {
                    message = "Request or save failed. Delivery may be unknown; no automatic retry."
                    try { recordedUsage = withContext(Dispatchers.IO) { usage.summary() } }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* Preserve the original sanitized request error. */ }
                }
                finally { busy = false; preview.value = "" }
            }
        }) { Text("Send to selected AI") }
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if (routeRole != null) Text("Waiting for role response · up to 90 seconds per attempted destination. No automatic retry of an unknown outcome.")
        }
        if (streaming.isNotBlank()) { Text("Live preview"); Text(streaming) }
        if (message.isNotBlank()) Text(message)
        if (routeOutput.isNotBlank()) Text(routeOutput)
        Text("Recorded live chat / route-test usage")
        recordedUsage.forEach { (id, count) ->
            val label = settings?.profiles?.firstOrNull { it.id == id }?.let { it.kind.label + " · " + it.model } ?: "Removed profile"
            Text("$label: ${count.attempts} attempts, ${count.observedTokens} accounted tokens" +
                (if (count.ownerEnteredAttempts > 0) " · ${count.ownerEnteredTokens} owner-entered (${count.ownerEnteredAttempts} attempts)" else "") +
                " · ${count.cachedInputTokens} cached input tokens · HTTP dispatches: ${count.httpGenerationAttempts} generation / ${count.httpAncillaryAttempts} ancillary / ${count.httpUnclassifiedAttempts} unclassified" +
                (if (count.transportUnknownAttempts > 0) " · ${count.transportUnknownAttempts} attempts without transport evidence" else "") +
                (if (count.legacyUnattributedTokens > 0) " · ${count.legacyUnattributedTokens} legacy source unknown" else "") + (if (count.unknownUsage) " · unknown usage" else "") + (if (count.limitReached) " · provider limit reached" else ""))
        }
        OutlinedButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try {
                    reconciliation = withContext(Dispatchers.IO) { usage.unresolvedUsage().firstOrNull() }
                    verifiedTokens = ""; evidenceSha256 = ""; confirmedRecord = false
                    if (reconciliation == null) message = "No completed request with unknown usage is eligible."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Usage ledger unavailable." }
                finally { busy = false }
            }
        }) { Text("Reconcile recorded usage") }
        reconciliation?.let { entry ->
            val tokens = verifiedTokens.toLongOrNull()
            AlertDialog(
                onDismissRequest = { reconciliation = null },
                title = { Text("Owner reconciliation") },
                text = {
                    Column {
                        Text("Profile ${entry.profile} · run ${entry.run} · attempt ${entry.ticket}")
                        Text("Billing destination fingerprint: ${entry.providerScope ?: "legacy; unknown"}")
                        Text("Enter tokens from provider records for this exact attempt. Use zero only if records confirm no usage. AgentSetu does not independently verify this entry.")
                        OutlinedTextField(verifiedTokens, { verifiedTokens = it.take(10); confirmedRecord = false },
                            label = { Text("Owner-entered tokens") }, singleLine = true)
                        OutlinedTextField(evidenceSha256, { evidenceSha256 = it.take(64).lowercase(); confirmedRecord = false },
                            label = { Text("Exact attempt record SHA-256") }, singleLine = true)
                        Text("Keep the exact attempt record privately. Hash a single record, not an aggregate invoice. The digest is not independently authenticated.")
                        Row {
                            Checkbox(confirmedRecord, onCheckedChange = { confirmedRecord = it })
                            Text("I matched this record to this exact attempt, destination and token amount.")
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = tokens != null && tokens in 0..4_294_967_294L && confirmedRecord &&
                        evidenceSha256.matches(Regex("[a-f0-9]{64}")), onClick = {
                        val evidence = evidenceSha256.trim()
                        reconciliation = null
                        busy = true
                        scope.launch {
                            try {
                                recordedUsage = withContext(Dispatchers.IO) {
                                    usage.reconcile(entry.ticket, checkNotNull(tokens), evidence)
                                    usage.summary()
                                }
                                message = "Owner-entered usage recorded; not independently billing-verified."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "Usage reconciliation failed." }
                            finally { busy = false }
                        }
                    }) { Text("Record owner-entered usage") }
                },
                dismissButton = { TextButton(onClick = { reconciliation = null }) { Text("Cancel") } },
            )
        }
        OutlinedButton(enabled = !busy && settings != null, onClick = { confirmClear = true }) { Text("Clear all local chat history") }
        if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text("Delete local chat history?") },
            text = { Text("Provider-side history and usage records are not deleted.") },
            confirmButton = { TextButton(onClick = {
                confirmClear = false; busy = true
                scope.launch {
                    try { withContext(Dispatchers.IO) { history.clear() }; turns = emptyList() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = "History deletion failed." }
                    finally { busy = false }
                }
            }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
    }
}
