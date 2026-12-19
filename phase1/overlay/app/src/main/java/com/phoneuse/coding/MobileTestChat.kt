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
        require(settings.profiles.singleOrNull { it.id == profile.id } == profile)
        require(prompt.isNotBlank() && prompt.length <= 4000)
        val lease = checkNotNull(resolver.resolve(profile)) { "Provider unavailable" }
        try {
            val batch = checkNotNull(usage.reserve(UUID.randomUUID().toString(), listOf(profile.id), 1, settings.maxObservedTokens))
            var outcome = ProviderAttempt<String>(profile.id, ProviderAttemptState.UNKNOWN)
            try {
                val result = lease.adapter.chat(prompt, previous.filter { it.profileId == profile.id })
                outcome = ProviderAttempt(profile.id, ProviderAttemptState.SUCCESS, result.value, result.usage)
                MobileChatTurn(profile.id, prompt, result.value)
            } catch (e: ProviderRejected) {
                outcome = ProviderAttempt(profile.id, ProviderAttemptState.REJECTED)
                throw e
            } finally {
                withContext(NonCancellable) { usage.finish(batch, listOf(outcome)) }
            }
        } finally { lease.close() }
    }

@Composable
internal fun MobileTestChat(store: ProviderSettingsStore, plan: AuthorizedPlanSession, history: MobileChatHistory,
    usage: ProviderUsageJournal, onBack: () -> Unit) {
    var settings by remember { mutableStateOf<ProviderSettings?>(null) }
    var turns by remember { mutableStateOf(emptyList<MobileChatTurn>()) }
    var selected by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val preview = remember { MutableStateFlow("") }
    val streaming by preview.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { store.load() to history.load() }
            settings = saved.first; turns = saved.second
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "Encrypted chat/settings unavailable." }
        finally { busy = false }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled = !busy, onClick = onBack) { Text("Back") }
        Text("Real AI chat · Mobile test", style = MaterialTheme.typography.headlineSmall)
        Text("Requests may use paid quota. Select one provider. Up to 3 recent exchanges with that same profile may be sent as context. No coding tools, automatic retry or fallback.")
        settings?.profiles?.forEach { p ->
            Row {
                RadioButton(selected == p.id, enabled = !busy, onClick = { selected = p.id; consent = false })
                Text(p.kind.label + " · " + p.model + if (p.kind.needsBase) " · " + p.endpoint() else "")
            }
        }
        turns.filter { it.profileId == selected }.forEach { t ->
            Text("You", style = MaterialTheme.typography.labelLarge); Text(t.prompt)
            Text("AI", style = MaterialTheme.typography.labelLarge); Text(t.answer)
        }
        OutlinedTextField(prompt, { prompt = it.take(4000); consent = false }, enabled = !busy,
            label = { Text("Message") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Row { Checkbox(consent, { consent = it }, enabled = !busy)
            Text("Send this message and recent same-profile context to the selected provider. Do not include secrets.") }
        Button(enabled = !busy && consent && prompt.isNotBlank() && selected.isNotBlank() && settings != null, onClick = {
            val saved = checkNotNull(settings)
            val profile = saved.profiles.single { it.id == selected }
            val input = prompt
            consent = false; busy = true; message = ""; preview.value = ""
            scope.launch {
                try {
                    if (profile.kind == ProviderKind.CHATGPT)
                        check(plan.status() in setOf(PlanStatus.READY, PlanStatus.REFRESH_REQUIRED))
                    val factory = ProviderAdapterFactory(saved, plan.modelAuth(), true, onStreamText = { id, delta ->
                        if (id == profile.id) preview.value = delta
                    })
                    val answer = sendMobileChat(saved, profile, input, turns, factory, usage)
                    turns = withContext(Dispatchers.IO) { history.append(answer) }
                    prompt = ""; message = "Response saved locally."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Request or save failed. Delivery may be unknown; no automatic retry." }
                finally { busy = false; preview.value = "" }
            }
        }) { Text("Send to selected AI") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (streaming.isNotBlank()) { Text("Live preview"); Text(streaming) }
        if (message.isNotBlank()) Text(message)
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
