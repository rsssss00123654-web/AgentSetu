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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

internal enum class AgentSetuPage {
    WORKFLOW, PROVIDERS, LICENSES, CHAT, HOST, EXECUTION_MODES, ACTIONS, ADVISORY, PHONE_AGENT;

    fun available(mobileTest: Boolean, mobileAgent: Boolean, liveAi: Boolean): Boolean = when (this) {
        WORKFLOW, PROVIDERS, LICENSES -> true
        HOST, EXECUTION_MODES, ACTIONS -> mobileTest
        CHAT, ADVISORY -> mobileTest && liveAi
        PHONE_AGENT -> mobileAgent && liveAi
    }
}

/** Keeps the opted-in session across rotation without storing it in activity state. */
internal class AgentSetuSessionModel : ViewModel() {
    var plan by mutableStateOf<AuthorizedPlanSession?>(null)
}

internal fun showOfflineSimulation(hasLiveRoutes: Boolean, selected: Boolean, activeRun: Boolean): Boolean =
    !hasLiveRoutes || selected || activeRun

/** Independent launcher: no upstream phone-agent application graph, services or authentication. */
class AgentSetuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controller = CoroutineWorkflowController(CodingOrchestrator(WorkflowStore(File(filesDir, "agentsetu-workflow"))))
        val providerStore = ProviderSettingsStore(this)
        val simulationUsage = ProviderUsageJournal(File(filesDir, "agentsetu-simulation-usage"))
        val healthJournal = ProviderUsageJournal.live(filesDir)
        val session = ViewModelProvider(this)[AgentSetuSessionModel::class.java]
        setContent {
            MaterialTheme {
                var page by rememberSaveable { mutableStateOf(AgentSetuPage.WORKFLOW) }
                var activationError by remember { mutableStateOf(false) }
                var releaseLinkError by remember { mutableStateOf(false) }
                val mobileAgent = packageName in setOf("io.github.rsssss00123654_web.agentsetu.mobiletest.mobileagent",
                    "io.github.rsssss00123654_web.agentsetu.mobileagent")
                val core = packageName == "io.github.rsssss00123654_web.agentsetu.core"
                val mobileTest = packageName == "io.github.rsssss00123654_web.agentsetu.mobiletest" || mobileAgent || core
                val active = session.plan
                val visible = page.takeIf { it.available(mobileTest, mobileAgent, active != null) }
                    ?: AgentSetuPage.WORKFLOW
                LaunchedEffect(visible, page) { if (visible != page) page = visible }
                when (visible) {
                    AgentSetuPage.LICENSES -> AgentSetuLicensesScreen { page = AgentSetuPage.WORKFLOW }
                    AgentSetuPage.PROVIDERS -> ProviderSettingsScreen(providerStore, simulationUsage,
                        authorizedPlan = active,
                        catalogFactory = active?.let { session -> { settings: ProviderSettings -> ModelDiscovery.prepare(settings, session, true) } },
                        healthJournal = if (active != null) healthJournal else null,
                        openLoginBrowser = active?.let { { url: String ->
                            val uri = Uri.parse(url)
                            require(uri.scheme == "https" && uri.host == "auth.openai.com" && uri.userInfo == null)
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } }
                    ) { page = AgentSetuPage.WORKFLOW }
                    AgentSetuPage.HOST -> HostExecutionScreen { page = AgentSetuPage.EXECUTION_MODES }
                    AgentSetuPage.ACTIONS -> GitHubExecutionScreen { page = AgentSetuPage.EXECUTION_MODES }
                    AgentSetuPage.ADVISORY -> DirectAdvisoryScreen(providerStore, checkNotNull(active),
                        healthJournal) { page = AgentSetuPage.EXECUTION_MODES }
                    AgentSetuPage.EXECUTION_MODES -> ExecutionModeScreen(
                        liveAiEnabled = active != null, mobileAgent = mobileAgent,
                        onBack = { page = AgentSetuPage.WORKFLOW },
                        openChat = { page = AgentSetuPage.CHAT },
                        openHost = { page = AgentSetuPage.HOST },
                        openMobile = { page = AgentSetuPage.PHONE_AGENT },
                        openActions = { page = AgentSetuPage.ACTIONS },
                        openAdvisory = { page = AgentSetuPage.ADVISORY }
                    )
                    AgentSetuPage.PHONE_AGENT -> MobileAgentScreen(providerStore, checkNotNull(active)) { page = AgentSetuPage.WORKFLOW }
                    AgentSetuPage.CHAT -> MobileTestChat(providerStore, checkNotNull(active),
                        remember { MobileChatHistory(this) }, healthJournal) { page = AgentSetuPage.WORKFLOW }
                    AgentSetuPage.WORKFLOW -> WorkflowScreen(controller,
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
                                OutlinedButton(onClick = { page = AgentSetuPage.EXECUTION_MODES }) { Text("Execution mode (VM optional)") }
                                if (active == null) {
                                    Text("Live AI is optional. Selected providers receive the prompts and project context you explicitly submit; requests may consume plan usage or API credits. Never include private records or credentials.")
                                    OutlinedButton(onClick = {
                                        try { session.plan = AuthorizedPlanSession.prepare(this, approved = true) }
                                        catch (_: Exception) { activationError = true }
                                    }) { Text("Enable live AI test for this session") }
                                    if (activationError) Text("Live setup unavailable.")
                                } else {
                                    OutlinedButton(onClick = { page = AgentSetuPage.CHAT }) { Text("Real AI chat") }
                                    if (mobileAgent) OutlinedButton(onClick = { page = AgentSetuPage.PHONE_AGENT }) { Text("Mobile AI Agent / Voice control") }
                                    OutlinedButton(onClick = { if (mobileAgent) MobileAgentService.instance?.stop(); session.plan = null }) { Text("Disable live AI test") }
                                    OutlinedButton(onClick = {
                                        if (Build.VERSION.SDK_INT >= 33)
                                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4201)
                                        else MockNotifications.show(this, WorkflowPhase.READY, true)
                                    }) { Text("Enable / test notifications") }
                                }
                            }
                        } else null,
                        enqueueBackground = if (supportsBackgroundMock(packageName) && active != null) { snapshot ->
                            BackgroundMockExecution.enqueue(this, snapshot, deviceVerified = true)
                        } else null,
                        openLicenses = { page = AgentSetuPage.LICENSES }
                    ) { page = AgentSetuPage.PROVIDERS }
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
    var simulationSelected by rememberSaveable { mutableStateOf(false) }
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
            OutlinedButton(enabled = !busy && !stopping && (state == null || state?.terminal == true), onClick = openLicenses) { Text("Open-source licenses and notices") }
            if (!busy && !stopping) mobileTestControls?.invoke()
            OutlinedButton(enabled = !busy && !stopping && (mobileTestControls != null || !storageUnavailable) &&
                (state == null || state?.terminal == true), onClick = openProviders) { Text("AI provider settings") }
            val simulationActive = state?.terminal == false
            if (mobileTestControls != null && !simulationActive) {
                OutlinedButton(enabled = !busy && !stopping, onClick = { simulationSelected = !simulationSelected }) {
                    Text(if (simulationSelected) "Hide offline simulation" else "Open offline simulation")
                }
            }
            if (!showOfflineSimulation(mobileTestControls != null, simulationSelected, simulationActive)) return@Column
            Text("Offline coding simulation", color = MaterialTheme.colorScheme.primary)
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


