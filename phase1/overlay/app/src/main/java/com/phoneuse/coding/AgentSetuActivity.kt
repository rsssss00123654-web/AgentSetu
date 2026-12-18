package com.phoneuse.coding

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Independent launcher: no upstream phone-agent application graph, services or authentication. */
class AgentSetuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controller = CodingOrchestrator(WorkflowStore(File(filesDir, "agentsetu-workflow")))
        setContent { MaterialTheme { WorkflowScreen(controller) } }
    }
}

@Composable
private fun WorkflowScreen(controller: CodingOrchestrator) {
    var repository by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("main") }
    var goal by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<WorkflowSnapshot?>(null) }
    var busy by remember { mutableStateOf(true) }
    var issue by remember { mutableStateOf("") }
    var storageUnavailable by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(controller) {
        try { state = withContext(Dispatchers.IO) { controller.recover() } }
        catch (_: Exception) { storageUnavailable = true; issue = "Saved workflow unavailable. No changes were made." }
        finally { busy = false }
    }
    fun runAction(action: () -> WorkflowSnapshot) {
        if (busy || storageUnavailable) return
        busy = true
        issue = ""
        scope.launch {
            try { state = withContext(Dispatchers.IO) { action() } }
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
            Text("Offline workflow preview — simulation only", color = MaterialTheme.colorScheme.primary)
            if (state == null || state?.terminal == true) {
                OutlinedTextField(repository, { repository = it }, label = { Text("GitHub repository (owner/name)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(branch, { branch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(goal, { goal = it }, label = { Text("Project goal") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && !storageUnavailable, onClick = {
                    val config = ProjectScope(repository.trim(), branch.trim(), goal.trim())
                    try { config.validate(); runAction { controller.start(config) } }
                    catch (_: IllegalArgumentException) { issue = "Enter a valid repository, branch and goal." }
                }) { Text("Start mock workflow") }
            }
            state?.let { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.scope.repository + " · " + s.scope.branch)
                        Text(s.scope.goal)
                        Text(s.phase.name, style = MaterialTheme.typography.titleLarge)
                        Text("Tasks accepted: ${s.accepted} / ${s.scope.maxTasks} · Attempt ${s.attempt}")
                        LinearProgressIndicator(progress = { s.accepted.toFloat()/s.scope.maxTasks }, modifier = Modifier.fillMaxWidth())
                        if (s.reason.isNotBlank()) Text(s.reason)
                        if (!s.terminal) {
                            Button(enabled = !busy && !storageUnavailable && s.phase != WorkflowPhase.PAUSED,
                                onClick = { runAction { controller.step() } }) { Text("Advance simulation") }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (s.phase == WorkflowPhase.PAUSED) OutlinedButton(enabled = !busy && !storageUnavailable && s.resumePhase != null,
                                    onClick = { runAction { controller.resume() } }) { Text("Resume") }
                                else OutlinedButton(enabled = !busy && !storageUnavailable, onClick = { runAction { controller.pause() } }) { Text("Pause") }
                                OutlinedButton(enabled = !busy && !storageUnavailable, onClick = { runAction { controller.stop() } }) { Text("Stop") }
                            }
                        }
                    }
                }
                Text("Workflow history", style = MaterialTheme.typography.titleMedium)
                s.events.takeLast(12).reversed().forEach { Text(it) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (issue.isNotEmpty()) Text(issue, color = MaterialTheme.colorScheme.error)
        }
    }
}
