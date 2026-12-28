package com.phoneuse.coding

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/** Independent launcher: no upstream phone-agent application graph, services or authentication. */
class AgentSetuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controller = CoroutineWorkflowController(CodingOrchestrator(WorkflowStore(File(filesDir, "agentsetu-workflow"))))
        val providerStore = ProviderSettingsStore(this)
        val simulationUsage = ProviderUsageJournal(File(filesDir, "agentsetu-simulation-usage"))
        val healthJournal = ProviderUsageJournal(File(filesDir, "agentsetu-provider-health"))
        setContent {
            MaterialTheme {
                var providers by remember { mutableStateOf(false) }
                var licenses by remember { mutableStateOf(false) }
                var chat by remember { mutableStateOf(false) }
                var host by remember { mutableStateOf(false) }
                var executionModes by remember { mutableStateOf(false) }
                var actions by remember { mutableStateOf(false) }
                var advisory by remember { mutableStateOf(false) }
                var phoneAgent by remember { mutableStateOf(false) }
                var plan by remember { mutableStateOf<AuthorizedPlanSession?>(null) }
                var activationError by remember { mutableStateOf(false) }
                var releaseLinkError by remember { mutableStateOf(false) }
                val mobileAgent = packageName in setOf("io.github.rsssss00123654_web.agentsetu.mobiletest.mobileagent",
                    "io.github.rsssss00123654_web.agentsetu.mobileagent")
                val core = packageName == "io.github.rsssss00123654_web.agentsetu.core"
                val mobileTest = packageName == "io.github.rsssss00123654_web.agentsetu.mobiletest" || mobileAgent || core
                val active = plan
                when {
                    licenses -> AgentSetuLicensesScreen { licenses = false }
                    providers -> ProviderSettingsScreen(providerStore, simulationUsage,
                        authorizedPlan = active,
                        catalogFactory = active?.let { session -> { settings: ProviderSettings -> ModelDiscovery.prepare(settings, session, true) } },
                        healthJournal = if (active != null) healthJournal else null,
                        openLoginBrowser = active?.let { { url: String ->
                            val uri = Uri.parse(url)
                            require(uri.scheme == "https" && uri.host == "auth.openai.com" && uri.userInfo == null)
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } }
                    ) { providers = false }
                    host && mobileTest -> HostExecutionScreen { host = false; executionModes = true }
                    actions && mobileTest -> GitHubExecutionScreen { actions = false; executionModes = true }
                    advisory && mobileTest && active != null -> DirectAdvisoryScreen(providerStore, active,
                        remember { ProviderUsageJournal(File(filesDir, "agentsetu-direct-advisory-usage")) }) { advisory = false; executionModes = true }
                    executionModes && mobileTest -> ExecutionModeScreen(
                        liveAiEnabled = active != null, mobileAgent = mobileAgent,
                        onBack = { executionModes = false },
                        openChat = { executionModes = false; chat = true },
                        openHost = { executionModes = false; host = true },
                        openMobile = { executionModes = false; phoneAgent = true },
                        openActions = { executionModes = false; actions = true },
                        openAdvisory = { executionModes = false; advisory = true }
                    )
                    phoneAgent && mobileAgent && active != null -> MobileAgentScreen(providerStore, active) { phoneAgent = false }
                    chat && active != null -> MobileTestChat(providerStore, active, remember { MobileChatHistory(this) },
                        remember { ProviderUsageJournal(File(filesDir, "agentsetu-real-chat-usage")) }) { chat = false }
                    else -> WorkflowScreen(controller,
                        mobileTestControls = if (mobileTest) {
                            {
                                if (core || packageName == "io.github.rsssss00123654_web.agentsetu.mobileagent") {
                                    Text((if (core) "AgentSetu Core " else "AgentSetu ") + com.phoneuse.BuildConfig.VERSION_NAME)
                                    if (core) Text("Core has no accessibility service or Termux command permission. Use the authorized Codex host or manual relay; no other app is read or controlled.")
                                    OutlinedButton(onClick = {
                                        try {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rsssss00123654-web/AgentSetu/releases")))
                                            releaseLinkError = false
                                        } catch (_: Exception) { releaseLinkError = true }
                                    }) { Text("Check for updates on GitHub") }
                                    if (releaseLinkError) Text("Browser unavailable. Open the GitHub Releases page manually.")
                                }
                                OutlinedButton(onClick = { executionModes = true }) { Text("Execution mode (VM optional)") }
                                if (active == null) {
                                    Text("Live AI is optional. Selected providers receive the prompts and project context you explicitly submit; requests may consume plan usage or API credits. Never include private records or credentials.")
                                    OutlinedButton(onClick = {
                                        try { plan = AuthorizedPlanSession.prepare(this, approved = true) }
                                        catch (_: Exception) { activationError = true }
                                    }) { Text("Enable live AI test for this session") }
                                    if (activationError) Text("Live setup unavailable.")
                                } else {
                                    OutlinedButton(onClick = { chat = true }) { Text("Real AI chat") }
                                    if (mobileAgent) OutlinedButton(onClick = { phoneAgent = true }) { Text("Mobile AI Agent / Voice control") }
                                    OutlinedButton(onClick = { if (mobileAgent) MobileAgentService.instance?.stop(); plan = null }) { Text("Disable live AI test") }
                                    OutlinedButton(onClick = {
                                        if (Build.VERSION.SDK_INT >= 33)
                                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4201)
                                        else MockNotifications.show(this, WorkflowPhase.READY, true)
                                    }) { Text("Enable / test notifications") }
                                }
                            }
                        } else null,
                        enqueueBackground = if (packageName == "io.github.rsssss00123654_web.agentsetu.mobiletest" && active != null) { snapshot ->
                            BackgroundMockExecution.enqueue(this, snapshot, deviceVerified = true)
                        } else null,
                        openLicenses = { licenses = true }
                    ) { providers = true }
                }
            }
        }
    }
}

@Composable
private fun WorkflowScreen(controller: CoroutineWorkflowController,
    mobileTestControls: (@Composable () -> Unit)? = null,
    enqueueBackground: ((WorkflowSnapshot) -> Unit)? = null,
    openLicenses: () -> Unit,
    openProviders: () -> Unit) {
    var repository by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("main") }
    var goal by remember { mutableStateOf("") }
    var tasks by remember { mutableStateOf("10") }
    var attempts by remember { mutableStateOf("3") }
    var minutes by remember { mutableStateOf("30") }
    var operations by remember { mutableStateOf("120") }
    var state by remember { mutableStateOf<WorkflowSnapshot?>(null) }
    var busy by remember { mutableStateOf(true) }
    var stopping by remember { mutableStateOf(false) }
    var manualApproval by remember { mutableStateOf(true) }
    var issue by remember { mutableStateOf("") }
    var storageUnavailable by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<ProjectHistoryEntry>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(controller) {
        try { state = controller.recover() }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { storageUnavailable = true; issue = "Saved workflow unavailable. No changes were made." }
        finally { busy = false }
    }
    fun publish(next: WorkflowSnapshot) {
        val current = state
        if (current == null || next.version >= current.version) state = next
    }
    LaunchedEffect(enqueueBackground != null) {
        if (enqueueBackground != null) while (true) {
            delay(1000)
            if (!busy && !stopping) try { controller.snapshot()?.let { publish(it) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { storageUnavailable = true; issue = "Background state unavailable." }
        }
    }
    fun emergencyStop(runId: String) {
        if (stopping || storageUnavailable) return
        stopping = true
        scope.launch {
            try { publish(controller.stop(runId)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { issue = "Stop could not be confirmed. Do not continue; reload to recover."; storageUnavailable = true }
            finally { stopping = false }
        }
    }
    fun runAction(action: suspend () -> WorkflowSnapshot) {
        if (busy || stopping || storageUnavailable) return
        busy = true
        issue = ""
        scope.launch {
            try { publish(action()) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                issue = "Action could not be completed. Reload the app to safely recover."
                storageUnavailable = true
            } finally { busy = false }
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AgentSetu", style = MaterialTheme.typography.headlineMedium)
            Text("Local coding workflow — simulation only", color = MaterialTheme.colorScheme.primary)
            OutlinedButton(enabled = !busy && !stopping && (state == null || state?.terminal == true), onClick = openLicenses) { Text("Open-source licenses and notices") }
            if (!busy && !stopping) mobileTestControls?.invoke()
            OutlinedButton(enabled = !busy && !stopping && !storageUnavailable && (state == null || state?.terminal == true), onClick = openProviders) { Text("AI provider settings") }
            OutlinedButton(enabled = !busy && !stopping && !storageUnavailable, onClick = {
                if (history != null) history = null
                else scope.launch {
                    try { history = controller.history() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { issue = "Saved history unavailable." }
                }
            }) { Text(if (history == null) "Project history" else "Hide project history") }
            history?.let { entries ->
                Text("Local history (simulation only)", style = MaterialTheme.typography.titleMedium)
                if (entries.isEmpty()) Text("No saved runs")
                entries.forEach { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.repository + " · " + entry.branch)
                            Text(entry.goal)
                            Text(entry.phase.name + " · " + entry.accepted + "/" + entry.totalTasks + " synthetic checkpoints")
                            entry.events.takeLast(3).forEach { Text(it) }
                            if (state == null || state?.terminal == true) OutlinedButton(onClick = {
                                repository = entry.repository; branch = entry.branch; goal = entry.goal
                            }) { Text("Reuse project goal") }
                        }
                    }
                }
            }
            if (state == null || state?.terminal == true) {
                OutlinedTextField(repository, { repository = it }, label = { Text("GitHub repository (owner/name)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(goal, { goal = it }, label = { Text("Project goal") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tasks, { tasks = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("Task limit (1–20)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(attempts, { attempts = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("Attempts per task (1–3)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(minutes, { minutes = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("Run minutes (1–120)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(operations, { operations = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("Mock operation budget (1–360)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = manualApproval, onCheckedChange = { manualApproval = it }, enabled = !busy)
                    Text("Ask before each mock submission", modifier = Modifier.padding(top = 12.dp))
                }
                Text("Local simulation only. No network, shell, GitHub writes or paid requests.")
                Button(enabled = !busy && !storageUnavailable, onClick = {
                    val config = ProjectScope(repository.trim(), branch.trim(), goal.trim(),
                        tasks.toIntOrNull() ?: 0, attempts.toIntOrNull() ?: 0, minutes.toIntOrNull() ?: 0, operations.toIntOrNull() ?: 0, requireMockApproval = manualApproval)
                    try { config.validate(); runAction { controller.start(config) } }
                    catch (_: IllegalArgumentException) { issue = "Enter a valid repository, branch, goal and limits." }
                }) { Text("Start mock workflow") }
            }
            state?.let { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.scope.repository + " · " + s.scope.branch)
                        Text(s.scope.goal)
                        Text(s.phase.name, style = MaterialTheme.typography.titleLarge)
                        Text("Mock operations: ${s.operations} / ${s.scope.maxOperations} · Deadline: ${s.scope.maxMinutes} min")
                        s.proposal?.let { Text(it.objective); Text("Check: " + it.acceptance) }
                        Text("Tasks accepted: ${s.accepted} / ${s.scope.maxTasks} · Attempt ${s.attempt}")
                        LinearProgressIndicator(progress = { s.accepted.toFloat()/s.scope.maxTasks }, modifier = Modifier.fillMaxWidth())
                        if (s.reason.isNotBlank()) Text(SafeHistory.event(s.reason))
                        if (!s.terminal) {
                            Button(enabled = !busy && !stopping && !storageUnavailable && s.phase != WorkflowPhase.PAUSED && s.phase != WorkflowPhase.AWAITING_APPROVAL,
                                onClick = { runAction { controller.step() } }) { Text("Advance simulation") }
                            OutlinedButton(enabled = !busy && !stopping && !storageUnavailable &&
                                s.phase in setOf(WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING),
                                onClick = { runAction { AutoMockRunner(controller).run(s) { publish(it) } } }) {
                                Text("Run automatically to next approval")
                            }
                            if (enqueueBackground != null) OutlinedButton(
                                enabled = !busy && !stopping && !storageUnavailable &&
                                    s.phase in setOf(WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING),
                                onClick = {
                                    try {
                                        enqueueBackground(s)
                                        issue = "Background mock queued; Android controls scheduling. Do not advance manually while queued."
                                    } catch (_: Exception) { issue = "Background queue unavailable." }
                                }) { Text("Queue background mock test") }
                            s.approval?.let { ticket ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Approve simulated submission", style = MaterialTheme.typography.titleMedium)
                                        Text("Task ${s.task}, attempt ${s.attempt} · ${s.scope.repository} · ${s.scope.branch}")
                                        Text(s.proposal?.objective.orEmpty())
                                        Text("One use, expires after 2 minutes. This cannot authorize a real action.")
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(enabled = !busy && !stopping && !storageUnavailable,
                                                onClick = { runAction { controller.approve(s.runId, s.version, ticket.id) } }) { Text("Approve mock") }
                                            OutlinedButton(enabled = !busy && !stopping && !storageUnavailable,
                                                onClick = { runAction { controller.deny(s.runId, s.version, ticket.id) } }) { Text("Deny") }
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (s.phase == WorkflowPhase.PAUSED) OutlinedButton(enabled = !busy && !storageUnavailable && s.resumePhase != null,
                                    onClick = { runAction { controller.resume() } }) { Text("Resume") }
                                else OutlinedButton(enabled = !busy && !storageUnavailable, onClick = { runAction { controller.pause() } }) { Text("Pause") }
                                OutlinedButton(enabled = !stopping && !storageUnavailable, onClick = { emergencyStop(s.runId) }) { Text("STOP") }
                            }
                        }
                    }
                }
                if (s.checkpoints.isNotEmpty()) {
                    Text("Accepted synthetic checkpoints", style = MaterialTheme.typography.titleMedium)
                    s.checkpoints.forEach { Text("Task ${it.task} · Attempt ${it.attempt} · ${it.tests} synthetic checks") }
                }
                Text("Workflow history", style = MaterialTheme.typography.titleMedium)
                SafeHistory.events(s).takeLast(12).reversed().forEach { Text(it) }
            }
            if (busy || stopping) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (issue.isNotEmpty()) Text(issue, color = MaterialTheme.colorScheme.error)
        }
    }
}


