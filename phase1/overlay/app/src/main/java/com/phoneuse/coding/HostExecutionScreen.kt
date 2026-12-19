package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

@Composable
internal fun HostExecutionScreen(onBack: () -> Unit) {
    var endpoint by remember { mutableStateOf("") }
    var bearer by remember { mutableStateOf("") }
    var client by remember { mutableStateOf<HostClient?>(null) }
    var status by remember { mutableStateOf<HostStatus?>(null) }
    var review by remember { mutableStateOf<HostReview?>(null) }
    var goal by remember { mutableStateOf("") }
    var automatic by remember { mutableStateOf(false) }
    var criteria by remember { mutableStateOf("") }
    var allowedPaths by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var publishConsent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var uncertain by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun update(next: HostStatus) {
        val old = status
        require(old == null || old.scope == next.scope) { "Host scope changed" }
        status = next; uncertain = false
        if (old?.job?.digest != next.job?.digest || old?.job?.id != next.job?.id) {
            publishConsent = false; review = null
        }
    }
    fun call(action: String, payload: JsonObject? = null) {
        val connected = client ?: return
        if (busy) return
        busy = true; notice = ""
        scope.launch {
            try {
                update(withContext(Dispatchers.IO) { connected.request(action,payload) })
                if (action == "task" || action == "correct" || action == "auto") goal = ""
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { uncertain = true; notice = "Host result unconfirmed. Refresh status; do not resend blindly." }
            finally { busy = false; consent = false; publishConsent = false }
        }
    }
    LaunchedEffect(client) {
        val connected = client ?: return@LaunchedEffect
        while (true) {
            delay(2000)
            if (!busy && !uncertain && status?.job?.state in setOf("RUNNING","STOP_REQUESTED","PUBLISHING")) {
                busy = true
                try { update(withContext(Dispatchers.IO) { connected.request("status") }) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { uncertain = true; notice = "Status unavailable; refresh before further actions." }
                finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled = !busy, onClick = { bearer = ""; onBack() }) { Text("Back") }
        Text("Codex execution host", style = MaterialTheme.typography.headlineSmall)
        Text("Test-only. Connect only to an owner-configured HTTPS host with a trusted certificate. Tasks leave this phone; Codex usage may be billed. No automatic merge or deployment.")
        if (client == null) {
            OutlinedTextField(endpoint, { endpoint = it.take(500) }, label = { Text("HTTPS host origin") }, singleLine = true)
            OutlinedTextField(bearer, { bearer = it.take(128) }, label = { Text("Host access token") },
                singleLine = true, visualTransformation = PasswordVisualTransformation())
            OutlinedButton(enabled = !busy, onClick = {
                try { client = HostClient(endpoint.trim(), bearer); bearer = ""; call("status") }
                catch (_: Exception) { notice = "Invalid HTTPS host or access token." }
            }) { Text("Connect and read scope") }
        } else {
            OutlinedButton(enabled = !busy, onClick = { call("status") }) { Text("Refresh host status") }
            OutlinedButton(enabled = !busy, onClick = { client = null; status = null; review = null; consent = false; publishConsent = false; uncertain = false; notice = "" }) { Text("Disconnect (does not stop host)") }
            status?.let { current ->
                Text(current.scope.repository + " · " + current.scope.branch)
                Text("Codex model: " + current.scope.model)
                val job = current.job
                job?.let {
                    Text("Task: " + it.id)
                    Text(it.state + " · Attempt " + it.attempt)
                    Text(it.reason)
                    if (it.automatic) {
                        Text("Automatic loop: " + it.loopPhase + " · Task " + it.taskNumber)
                        Text("Accepted checkpoints: " + it.checkpoints.size + " / " + it.maxTasks)
                        Text("Model calls reserved: " + it.modelCalls + " / 17")
                        it.checkpoints.forEach { checkpoint ->
                            Text("Task " + checkpoint.task + " · evidence " + checkpoint.digest.take(12))
                        }
                    }
                    Text("Base: " + it.base)
                    if (it.digest.isNotEmpty()) Text("Evidence SHA-256: " + it.digest)
                    if (it.testExit != null) Text("Configured test exit: " + it.testExit)
                    if (it.commit.isNotEmpty()) Text("Commit: " + it.commit)
                    it.paths.forEach { path -> Text(path) }
                    if (it.state in setOf("READY_FOR_REVIEW","FAILED") && it.digest.isNotEmpty()) {
                        OutlinedButton(enabled = !busy && !uncertain, onClick = {
                            val connected = client ?: return@OutlinedButton
                            busy = true; review = null; publishConsent = false
                            scope.launch {
                                try { review = withContext(Dispatchers.IO) { connected.review(it) } }
                                catch (e: CancellationException) { throw e }
                                catch (_: Exception) { uncertain = true; notice = "Review unavailable; refresh status." }
                                finally { busy = false }
                            }
                        }) { Text("Load changed-file diff") }
                        review?.let { r ->
                            if (r.truncated) Text("Preview truncated. Review the complete diff on the host.")
                            Text(r.patch, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (it.state in setOf("RUNNING","STOP_REQUESTED"))
                        OutlinedButton(enabled = !busy && !uncertain, onClick = {
                            call("stop", buildJsonObject { put("id",it.id) })
                        }) { Text("STOP local execution") }
                }
                val correction = job != null && !job.automatic && job.state in setOf("READY_FOR_REVIEW","FAILED") && job.attempt == 1 && job.digest.isNotEmpty()
                if (job == null || job.state == "PUSHED" || correction) {
                    OutlinedTextField(goal, { goal = it.take(4000); consent = false }, label = { Text(if (correction) "Correction request" else "Coding task and acceptance criteria") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    if (!correction) {
                        Row { Checkbox(automatic, { automatic = it; consent = false }); Text("Automatic planner → developer → reviewer") }
                        if (automatic) {
                            OutlinedTextField(criteria, { criteria = it.take(1800); consent = false },
                                label = { Text("Project completion criteria") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(allowedPaths, { allowedPaths = it.take(1800); consent = false },
                                label = { Text("Allowed files/directories (one per line)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Text("Up to 3 tasks, one correction each, 17 model calls and 30 minutes. Runs on host even if you leave this screen. No automatic commit, push or merge.")
                        }
                    }
                    val prefixes = allowedPaths.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val auto = automatic && !correction
                    Row { Checkbox(consent,{ consent = it }); Text("Approve bounded execution and potential model usage on this feature branch.") }
                    Button(enabled = !busy && !uncertain && consent && goal.isNotBlank() && (!auto || (criteria.isNotBlank() && prefixes.size in 1..12)), onClick = {
                        val id = UUID.randomUUID().toString()
                        call(if (correction) "correct" else if (auto) "auto" else "task", buildJsonObject {
                            put("id",id); put("repository",current.scope.repository); put("branch",current.scope.branch); put("goal",goal)
                            if (correction && job != null) { put("previousId",job.id); put("digest",job.digest) }
                            if (auto) {
                                put("criteria",criteria); put("allowedPaths",JsonArray(prefixes.map { JsonPrimitive(it) }))
                                put("maxTasks",3); put("approved",true)
                            }
                        })
                        consent = false
                    }) { Text(if (correction) "Submit one correction" else if (auto) "Start automatic coding loop" else "Execute Codex task") }
                }
                if (job?.state == "READY_FOR_REVIEW" && current.scope.allowPush) {
                    Text("Review the actual diff on your host first. A passed test alone is not approval.")
                    Row { Checkbox(publishConsent,{ publishConsent = it }); Text("I reviewed the exact evidence and approve committing and pushing this feature branch.") }
                    Button(enabled = !busy && !uncertain && publishConsent && review?.digest == job.digest, onClick = {
                        call("publish",buildJsonObject { put("id",job.id); put("digest",job.digest); put("approved",true) })
                    }) { Text("Commit and push reviewed branch") }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.error)
    }
}

