package com.phoneuse.coding

import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

/** Provider calls share the existing adapter and durable per-run usage reservation, not chat history. */
private suspend fun requestPhoneStep(settings: ProviderSettings, profile: ProviderProfile,
    plan: AuthorizedPlanSession, usage: ProviderUsageJournal, run: String, limit: Int, prompt: String): String =
    withContext(Dispatchers.IO) {
        require(prompt.length <= 4000)
        if (profile.kind == ProviderKind.CHATGPT)
            check(plan.status() in setOf(PlanStatus.READY, PlanStatus.REFRESH_REQUIRED))
        val lease = checkNotNull(ProviderAdapterFactory(settings, plan.modelAuth(), true).resolve(profile))
        try {
            val batch = checkNotNull(usage.reserve(run, listOf(profile.id), limit, settings.maxObservedTokens))
            var outcome = ProviderAttempt<String>(profile.id, ProviderAttemptState.UNKNOWN)
            try {
                val result = lease.adapter.chat(prompt, emptyList())
                outcome = ProviderAttempt(profile.id, ProviderAttemptState.SUCCESS, result.value, result.usage)
                result.value
            } catch (e: ProviderRejected) {
                outcome = ProviderAttempt(profile.id, if (e.diagnostic == ProviderHealthStatus.LIMIT_REACHED) ProviderAttemptState.LIMIT_REACHED else ProviderAttemptState.REJECTED)
                throw e
            } finally { withContext(NonCancellable) { usage.finish(batch, listOf(outcome)) } }
        } finally { lease.close() }
    }

@Composable
internal fun MobileAgentScreen(store: ProviderSettingsStore, plan: AuthorizedPlanSession, onBack: () -> Unit) {
    val context = LocalContext.current
    var automatic by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf<ProviderSettings?>(null) }
    var profileId by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    var goal by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var accessDisclosure by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var ready by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            goal = it.take(MobileAgentPolicy.MAX_GOAL); consent = false
        }
    }
    LaunchedEffect(Unit) {
        try {
            val loaded = withContext(Dispatchers.IO) {
                val candidates = context.packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.activityInfo.packageName to it.loadLabel(context.packageManager).toString() }
                    .filter { it.first != context.packageName && MobileAgentPolicy.permittedPackage(it.first) }
                    .distinctBy { it.first }.sortedBy { it.second.lowercase() }
                store.load() to candidates
            }
            settings = loaded.first; apps = loaded.second
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "Settings or app list unavailable." }
        while (true) {
            val connected = MobileAgentService.instance != null
            if (ready != connected) { ready = connected; consent = false }
            delay(500)
        }
    }
    if (automatic) { AutomaticRelayScreen(settings, plan) { automatic = false }; return }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack) { Text("Back") }
        Text("Mobile AI agent · Experimental", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(enabled = accessDisclosure, onClick = { automatic = true }) { Text("Automatic ChatGPT / Codex / Termux loop") }
        Text("Choose up to three apps, including ChatGPT or Termux if installed. Only visible accessible text is used; open the intended conversation/workspace yourself. Each model request and action requires a tap. No guaranteed access to all apps, no automatic merge or deployment.")
        Text("Accessibility can read visible text and operate controls in selected apps. During an authorized task, bounded screen text can be sent to the selected AI or relayed to a selected conversation. Existing editable field contents are withheld from manual AI prompts. Screenshots are used only to check OS capture restrictions and discarded; no pixels are sent. Never select banking, password or private court-record screens. Use STOP to end local operations; remote requests may continue.")
        Row {
            Checkbox(accessDisclosure, onCheckedChange = { accessDisclosure = it; consent = false; if (!it) MobileAgentService.instance?.stop() })
            Text("I understand the accessibility data access and sharing described above.")
        }
        Text(if (ready) "Accessibility service connected" else "Accessibility service not connected")
        OutlinedButton(enabled = accessDisclosure, onClick = {
            try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            catch (_: Exception) { message = "Open Android accessibility settings manually." }
        }) { Text("Open Android Accessibility settings") }
        OutlinedTextField(goal, { goal = it.take(MobileAgentPolicy.MAX_GOAL); consent = false },
            label = { Text("What should AgentSetu do?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = {
            try {
                voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
            } catch (_: Exception) { message = "Speech service unavailable; type the goal instead." }
        }) { Text("Speak in Hindi (system speech service)") }
        Text("Select AI provider")
        settings?.profiles?.filter { it.enabled }?.forEach { p -> Row {
            RadioButton(profileId == p.id, onClick = { profileId = p.id; consent = false })
            Text(p.kind.label + " · " + p.model + if (p.kind.needsBase) " · " + p.endpoint() else "")
        } }
        Text("Allowed apps (first selected opens first)")
        apps.forEach { (pkg, label) -> Row {
            Checkbox(pkg in selected, onCheckedChange = { checked ->
                selected = if (checked && selected.size < 3) selected + pkg else if (!checked) selected - pkg else selected
                consent = false
            }, enabled = pkg in selected || selected.size < 3)
            Text("$label · $pkg")
        } }
        Row {
            Checkbox(consent, onCheckedChange = { consent = it })
            Text("I authorize sending bounded visible text from these apps and my goal to the selected AI. Usage may be billed; no hard billing cap. System speech may use its own service. Do not include secrets.")
        }
        Button(enabled = accessDisclosure && ready && consent && selected.isNotEmpty() && profileId.isNotBlank() && goal.isNotBlank(), onClick = {
            val saved = settings ?: return@Button
            val chosen = saved.profiles.singleOrNull { it.id == profileId && it.enabled } ?: return@Button
            val run = UUID.randomUUID().toString()
            val limit = minOf(saved.maxCalls, MobileAgentPolicy.MAX_STEPS)
            val usage = ProviderUsageJournal(File(context.filesDir, "agentsetu-mobile-agent-usage"))
            val service = MobileAgentService.instance
            consent = false
            val session = MobileAgentService.Session(selected.toSet(), goal.trim()) { prompt ->
                requestPhoneStep(saved, chosen, plan, usage, run, limit, prompt)
            }
            message = if (service?.start(session, selected.first()) == true) "Session started. Use the visible STOP control."
                else "Start blocked; check selected apps and permissions."
        }) { Text("Start supervised mobile session") }
        OutlinedButton(onClick = { MobileAgentService.instance?.stop(); message = "STOP requested; no new actions." }) { Text("STOP mobile agent") }
        if (message.isNotBlank()) Text(message)
    }
}
