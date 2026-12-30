package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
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
    var projectRelay by remember { mutableStateOf(false) }
    var useProjectContext by remember { mutableStateOf(false) }
    var projectContext by remember { mutableStateOf("") }
    var projectUrl by remember { mutableStateOf("") }
    var relay by remember { mutableStateOf<HostRelay?>(null) }
    var relayReply by remember { mutableStateOf("") }
    var relayApproved by remember { mutableStateOf(false) }
    var tokenBudget by remember { mutableStateOf("500000") }
    var strictMoney by remember { mutableStateOf(false) }
    var estimatedBudget by remember { mutableStateOf("") }
    var inputRate by remember { mutableStateOf("") }
    var outputRate by remember { mutableStateOf("") }
    val context = LocalContext.current
    val recoveryStore = remember(context) { HostRecoveryStore(context) }
    var recovery by remember { mutableStateOf<HostRecoveryReceipt?>(null) }
    var recoveryReady by remember { mutableStateOf(false) }
    var recoveryReadFailed by remember { mutableStateOf(false) }
    var criteria by remember { mutableStateOf("") }
    var allowedPaths by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var publishConsent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var uncertain by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(recoveryStore) {
        try {
            recovery = withContext(Dispatchers.IO) { recoveryStore.load() }
            endpoint = recovery?.origin.orEmpty()
            recoveryReady = true
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            recoveryReadFailed = true
            notice = "Saved host receipt unavailable. Clear it before starting a new pairing."
        }
    }
    fun update(next: HostStatus) {
        val old = status
        require(old == null || old.scope == next.scope) { "Host scope changed" }
        status = next; uncertain = false
        if (old?.job?.relayId != next.job?.relayId || old?.job?.id != next.job?.id) {
            relay = null; relayReply = ""; relayApproved = false
        }
        if (old?.job?.digest != next.job?.digest || old?.job?.id != next.job?.id) {
            publishConsent = false; review = null
        }
    }
    suspend fun rememberVerifiedStatus(connected: HostClient, next: HostStatus) {
        val prior = recovery
        if (prior != null && !prior.matchesScope(connected.origin, next.scope)) {
            uncertain = true
            notice = "Host scope changed. Inspect the host before clearing the saved receipt and pairing again."
            return
        }
        if (status == null && prior?.origin == connected.origin && prior.jobId != null && prior.jobId != next.job?.id) {
            uncertain = true
            notice = "The saved task is no longer the current host task. Inspect its receipt on the host."
            return
        }
        update(next)
        val saved = HostRecoveryReceipt(connected.origin, next.scope, next.job?.id)
        if (saved == prior) return
        try {
            withContext(Dispatchers.IO) { recoveryStore.save(saved) }
            recovery = saved
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { notice = "Host status received. Recovery receipt could not be saved." }
    }
    fun call(action: String, payload: JsonObject? = null) {
        val connected = client ?: return
        if (busy) return
        busy = true; notice = ""
        scope.launch {
            try {
                val next = withContext(Dispatchers.IO) { connected.request(action,payload) }
                rememberVerifiedStatus(connected, next)
                if (action == "task" || action == "correct" || action == "auto") {
                    goal = ""
                    projectContext = ""
                    useProjectContext = false
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { uncertain = true; notice = "Host result unconfirmed. Refresh status or reconnect if expired; do not resend blindly." }
            finally { busy = false; consent = false; publishConsent = false }
        }
    }
    fun disconnect(back: Boolean = false) {
        if (busy) return
        val connected = client
        busy = true
        scope.launch {
            try {
                if (connected != null) withContext(Dispatchers.IO) { connected.revoke() }
                notice = "Session disconnected; host task may still be running."
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Session revocation unconfirmed; it expires or is replaced on reconnect." }
            finally {
                client = null; status = null; review = null; relay = null; relayReply = ""
                relayApproved = false; consent = false; publishConsent = false; uncertain = false
                projectContext = ""; useProjectContext = false
                bearer = ""; busy = false
                if (back) onBack()
            }
        }
    }
    fun renewSession() {
        val connected = client ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                notice = "Host session renewed."
                rememberVerifiedStatus(connected, withContext(Dispatchers.IO) { connected.renew(); connected.request("status") })
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { uncertain = true; notice = "Session renewal unconfirmed. Disconnect and pair again; do not resend tasks." }
            finally { busy = false; consent = false; publishConsent = false }
        }
    }
    LaunchedEffect(client) {
        val connected = client ?: return@LaunchedEffect
        while (true) {
            delay(2000)
            if (!busy && !uncertain && status?.job?.state in setOf("RUNNING","STOP_REQUESTED","PUBLISHING")) {
                busy = true
                try { rememberVerifiedStatus(connected, withContext(Dispatchers.IO) { connected.request("status") }) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { uncertain = true; notice = "Status unavailable; refresh or reconnect before further actions." }
                finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled = !busy, onClick = { disconnect(back = true) }) { Text("Back") }
        Text("Codex execution host", style = MaterialTheme.typography.headlineSmall)
        Text("Connect only to an owner-configured HTTPS host with a trusted certificate. Tasks leave this phone and Codex usage may be billed. The host retains this app’s enrolled device key across restarts. Replacing the device key requires the host operator.")
        if (client == null) {
            recovery?.jobId?.let { Text("Last verified host task: $it") }
            if (recovery != null || recoveryReadFailed) OutlinedButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { recoveryStore.save(null) }
                        recovery = null; recoveryReady = true; recoveryReadFailed = false; notice = "Saved host receipt cleared."
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { notice = "Saved host receipt could not be cleared." }
                    finally { busy = false }
                }
            }) { Text("Forget saved host receipt") }
            OutlinedTextField(endpoint, { endpoint = it.take(500) }, label = { Text("HTTPS host origin") }, singleLine = true)
            OutlinedTextField(bearer, { bearer = it.take(128) }, label = { Text("Owner pairing token") },
                singleLine = true, visualTransformation = PasswordVisualTransformation())
            OutlinedButton(enabled = !busy && recoveryReady, onClick = {
                try { client = HostClient(endpoint.trim(), bearer); bearer = ""; call("status") }
                catch (_: Exception) { notice = "Host pairing not confirmed. Check the HTTPS origin, owner token and host device enrollment." }
            }) { Text("Pair and read scope") }
        } else {
            OutlinedButton(enabled = !busy, onClick = { call("status") }) { Text("Refresh host status") }
            OutlinedButton(enabled = !busy, onClick = { renewSession() }) { Text("Renew host session") }
            OutlinedButton(enabled = !busy, onClick = { disconnect() }) { Text("Revoke session and disconnect (does not stop host)") }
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
                        Text("Host-reported tokens: " + (it.inputTokens + it.outputTokens) + " / " + it.tokenBudget)
                        if (it.usageUnknown) Text("Current or unconfirmed turn usage is not yet accounted for.")
                        if (it.estimatedBudgetMicros > 0) Text("Estimated cost (USD microdollars): " + it.estimatedMicros + " / " + it.estimatedBudgetMicros)
                        if (it.plannerMode == "PROJECT_RELAY") Text("Project chat usage is separate and not measured by the host.")
                        if (it.projectContextSha256.isNotEmpty()) Text("Owner-pasted project context fingerprint: " + it.projectContextSha256.take(16) + "… (not a ChatGPT Project connection)")
                        if (it.state == "RUNNING") {
                            if (it.pauseRequested || it.paused) {
                                Text(if (it.paused) "Paused at a safe boundary" else "Pause requested; current operation may finish")
                                OutlinedButton(enabled = !busy && !uncertain, onClick = {
                                    call("resume",buildJsonObject { put("id",it.id) })
                                }) { Text("Resume") }
                            } else {
                                OutlinedButton(enabled = !busy && !uncertain, onClick = {
                                    call("pause",buildJsonObject { put("id",it.id) })
                                }) { Text("Pause after current operation") }
                            }
                        }
                        if (it.state == "RUNNING" && it.relayId.isNotEmpty()) {
                            Text("Existing ChatGPT Project: manually transfer the prompt and paste only the final JSON. No automatic chat access.")
                            OutlinedButton(enabled = !busy && !uncertain, onClick = {
                                val connected = client ?: return@OutlinedButton
                                busy = true
                                scope.launch {
                                    try { relay = withContext(Dispatchers.IO) { connected.relay(it) } }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { uncertain = true; notice = "Relay unavailable; refresh status." }
                                    finally { busy = false }
                                }
                            }) { Text("Load pending project prompt") }
                            relay?.takeIf { r -> r.relayId == it.relayId }?.let { r ->
                                var shareApproved by remember(r.relayId, r.prompt, projectUrl) { mutableStateOf(false) }
                                Text("Review the goal and diff for private data. Only paste into the conversation you selected.")
                                Text(r.prompt, style = MaterialTheme.typography.bodySmall)
                                OutlinedTextField(projectUrl,{ projectUrl = it.take(500) },label={ Text("Existing chatgpt.com conversation URL") },singleLine=true)
                                Row {
                                    Checkbox(shareApproved, { shareApproved = it }, enabled = validProjectConversation(projectUrl))
                                    Text("I reviewed this prompt and approve sharing it with this conversation.")
                                }
                                OutlinedButton(enabled = projectPromptShareAllowed(shareApproved, projectUrl, busy, uncertain), onClick = {
                                    if (!projectPromptShareAllowed(shareApproved, projectUrl, busy, uncertain)) return@OutlinedButton
                                    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: run {
                                        notice = "Clipboard unavailable."
                                        return@OutlinedButton
                                    }
                                    val clip = ClipData.newPlainText("AgentSetu project prompt", r.prompt)
                                    clip.description.extras = PersistableBundle().apply {
                                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                    }
                                    clipboard.setPrimaryClip(clip)
                                    shareApproved = false
                                }) { Text("Copy reviewed prompt") }
                                OutlinedButton(enabled = validProjectConversation(projectUrl), onClick = {
                                    try { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(projectUrl.trim()))) }
                                    catch (_: Exception) { notice = "Could not open chat. Open your existing project manually." }
                                }) { Text("Open existing conversation") }
                                OutlinedTextField(relayReply,{ relayReply = it.take(8000); relayApproved = false },
                                    label={ Text("Paste final JSON reply") },minLines=4,modifier=Modifier.fillMaxWidth())
                                Row { Checkbox(relayApproved,{ relayApproved = it }); Text("This is the final reply from my selected conversation.") }
                                Button(enabled = !busy && !uncertain && !it.paused && !it.pauseRequested && relayApproved && relayReply.isNotBlank(), onClick = {
                                    call("relay-reply",buildJsonObject {
                                        put("id",it.id); put("relayId",it.relayId); put("response",relayReply); put("approved",true)
                                    })
                                    relayApproved = false
                                }) { Text("Accept reply and continue") }
                            }
                        }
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
                    if (correction && job != null) Text("Correction is restricted to the prior approved paths: " + job.allowedPaths.joinToString(", "))
                    else OutlinedTextField(allowedPaths, { allowedPaths = it.take(1800); consent = false },
                        label = { Text("Allowed files/directories (one per line)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(goal, { goal = it.take(4000); consent = false }, label = { Text(if (correction) "Correction request" else "Coding task and acceptance criteria") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    if (!correction) {
                        Row { Checkbox(automatic, { automatic = it; consent = false; if (!it) { useProjectContext = false; projectContext = "" } }); Text("Automatic planner → developer → reviewer") }
                        if (automatic) {
                            OutlinedTextField(criteria, { criteria = it.take(1800); consent = false },
                                label = { Text("Project completion criteria") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Row {
                                Checkbox(projectRelay, { projectRelay = it; consent = false; useProjectContext = false; projectContext = "" })
                                Text("Use existing ChatGPT Project for planner/reviewer (manual relay)")
                            }
                            if (!projectRelay) {
                                Row {
                                    Checkbox(useProjectContext, { useProjectContext = it; consent = false; if (!it) projectContext = "" })
                                    Text("Supply my own project context to the automatic host planner/reviewer")
                                }
                                if (useProjectContext) {
                                    Text("Paste only instructions or context you are authorized to share with the configured host model. This is not an existing ChatGPT Project connection; no history or private APIs are accessed. Do not paste secrets or private records.")
                                    OutlinedTextField(projectContext, { projectContext = it.take(3000); consent = false },
                                        label = { Text("Owner-pasted project context (optional)") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                                    if (projectContext.toByteArray(Charsets.UTF_8).size > 6000)
                                        Text("Context exceeds 6,000 UTF-8 bytes. Shorten it.", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            OutlinedTextField(tokenBudget,{ tokenBudget = it.filter(Char::isDigit).take(8); consent = false },
                                label={ Text("Host reported token budget") },singleLine=true)
                            OutlinedTextField(estimatedBudget,{ estimatedBudget = it.filter(Char::isDigit).take(10); consent=false },
                                label={ Text("Optional estimated USD cap (microdollars)") },singleLine=true)
                            if (estimatedBudget.isNotBlank()) {
                                OutlinedTextField(inputRate,{ inputRate=it.filter(Char::isDigit).take(10); consent=false },label={ Text("Input rate (microdollars / million tokens)") })
                                OutlinedTextField(outputRate,{ outputRate=it.filter(Char::isDigit).take(10); consent=false },label={ Text("Output rate (microdollars / million tokens)") })
                            }
                            Row { Checkbox(strictMoney,{ strictMoney = it; consent = false }); Text("Require provider-enforced hard monetary cap") }
                            if (strictMoney) Text("Hard monetary cap is not supported by this host route. Execution is blocked.",color=MaterialTheme.colorScheme.error)
                            Text("Limits stop further calls after reported usage reaches the cap; one call may overshoot. Estimates are not billing limits; use provider spending controls for a hard monetary cap.")
                            Text("Up to 3 tasks, one correction each, 17 turns and 30 minutes including pauses. No automatic commit, push or merge.")
                        }
                    }
                    val prefixes = if (correction && job != null) job.allowedPaths
                        else allowedPaths.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val auto = automatic && !correction
                    val tokens = tokenBudget.toLongOrNull()
                    val estimated = estimatedBudget.toLongOrNull() ?: 0L
                    val inRate = inputRate.toLongOrNull() ?: 0L
                    val outRate = outputRate.toLongOrNull() ?: 0L
                    val validBudget = !strictMoney && tokens != null && tokens in 1L..10000000L && estimated in 0L..1000000000L &&
                        (estimated == 0L || (inRate in 1L..1000000000L && outRate in 1L..1000000000L))
                    val validContext = !useProjectContext || (!projectRelay && projectContext.isNotBlank() &&
                        projectContext.toByteArray(Charsets.UTF_8).size <= 6000 && '\u0000' !in projectContext)
                    Row { Checkbox(consent,{ consent = it }); Text("Approve bounded execution, any selected owner-pasted context, and potential model usage on this feature branch.") }
                    Button(enabled = !busy && !uncertain && consent && goal.isNotBlank() && HostPathPolicy.validRoots(prefixes) && (!auto || (criteria.isNotBlank() && validBudget && validContext)), onClick = {
                        val id = UUID.randomUUID().toString()
                        val payload = buildJsonObject {
                            put("id",id); put("repository",current.scope.repository); put("branch",current.scope.branch); put("goal",goal)
                            put("allowedPaths",JsonArray(prefixes.map { JsonPrimitive(it) }))
                            put("approved",true)
                            if (correction && job != null) { put("previousId",job.id); put("digest",job.digest) }
                            if (auto) {
                                put("criteria",criteria)
                                put("maxTasks",3)
                                put("plannerMode",if (projectRelay) "PROJECT_RELAY" else "HOST")
                                if (useProjectContext && !projectRelay) {
                                    put("projectContext", projectContext)
                                    put("projectContextApproved", true)
                                }
                                put("tokenBudget",requireNotNull(tokens))
                                put("estimatedBudgetMicros",estimated); put("inputRateMicros",if (estimated > 0) inRate else 0L)
                                put("outputRateMicros",if (estimated > 0) outRate else 0L)
                            }
                        }
                        if (payload.toString().toByteArray(Charsets.UTF_8).size > 16_384) {
                            notice = "Request too large. Shorten the goal, criteria or context; nothing was sent."
                            consent = false
                            return@Button
                        }
                        call(if (correction) "correct" else if (auto) "auto" else "task", payload)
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



internal fun validProjectConversation(raw: String): Boolean = try {
    val uri = java.net.URI(raw.trim())
    uri.scheme == "https" && uri.host == "chatgpt.com" && uri.rawUserInfo == null &&
        uri.port == -1 && uri.rawQuery == null && uri.rawFragment == null &&
        uri.rawPath.orEmpty().matches(Regex("(/g/[A-Za-z0-9_-]+)?/c/[A-Za-z0-9_-]+"))
} catch (_: java.net.URISyntaxException) { false }

internal fun projectPromptShareAllowed(approved: Boolean, destination: String, busy: Boolean, uncertain: Boolean): Boolean =
    approved && !busy && !uncertain && validProjectConversation(destination)
