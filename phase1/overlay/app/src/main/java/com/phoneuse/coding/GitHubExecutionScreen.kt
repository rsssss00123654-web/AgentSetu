package com.phoneuse.coding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun GitHubExecutionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ActionsReceiptStore(context) }
    var receipt by remember { mutableStateOf<ActionsReceipt?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var repo by remember { mutableStateOf("") }
    var workflow by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("feat/agentsetu-test") }
    var expectedSha by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var candidate by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<ActionsStatus?>(null) }
    var candidateEvidence by remember { mutableStateOf<FinalCandidateReceipt?>(null) }
    var notice by remember { mutableStateOf("") }
    var watch by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try { receipt = withContext(Dispatchers.IO) { store.load() }; loaded = true }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { notice = "Saved receipt unavailable. No new dispatch allowed." }
    }
    fun action(block: suspend (GitHubExecution) -> Unit) {
        if (busy || !loaded) return
        val key = token
        busy = true; notice = ""; consent = false
        scope.launch {
            try { block(GitHubExecution(key)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = null; notice = "Request unconfirmed. Do not resend; inspect the GitHub run and reconcile its ID." }
            finally { busy = false }
        }
    }
    LaunchedEffect(watch, receipt?.runId, token) {
        val bound = receipt ?: return@LaunchedEffect
        if (!watch || bound.runId == null || token.isBlank()) return@LaunchedEffect
        while (watch && status?.completed != true) {
            delay(5000)
            if (busy) continue
            busy = true
            try {
                status = withContext(Dispatchers.IO) { GitHubExecution(token).status(bound) }
                if (status?.completed == true) {
                    watch = false
                    notice = "Runner reached a verified terminal state."
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                watch = false; status = null
                notice = "Automatic status unconfirmed; refresh manually before any further action."
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled = !busy, onClick = { watch = false; token = ""; onBack() }) { Text("Back (does not cancel runner)") }
        Text("GitHub Actions runner", style = MaterialTheme.typography.headlineSmall)
        Text("VM-free dispatch to an owner-reviewed workflow. The workflow must declare agentsetu_request_id, expected_sha and goal inputs, and use run-name: AgentSetu <request ID>. The workflow determines actual actions, tests and costs. No automatic commit or merge by AgentSetu.")
        OutlinedTextField(token,{ watch=false; token=it.take(512); consent=false },enabled=!busy,label={ Text("GitHub fine-grained token · session only") },
            visualTransformation=PasswordVisualTransformation(),singleLine=true)
        val r = receipt
        if (r == null) {
            OutlinedTextField(repo,{repo=it.take(150);consent=false},enabled=!busy,label={Text("Repository owner/name")})
            OutlinedTextField(workflow,{workflow=it.take(18);consent=false},enabled=!busy,label={Text("Numeric workflow ID")})
            OutlinedTextField(branch,{branch=it.take(110);consent=false},enabled=!busy,label={Text("Feature branch")})
            OutlinedTextField(expectedSha,{expectedSha=it.take(40);consent=false},enabled=!busy,
                label={Text("Reviewed commit SHA (40 lowercase hex characters)")},singleLine=true)
            OutlinedTextField(goal,{goal=it.take(1500);consent=false},enabled=!busy,label={Text("Bounded goal (no secrets)")},minLines=3)
            Row { Checkbox(consent,{consent=it},enabled=!busy); Text("I reviewed this exact workflow AND its feature-branch code, runner permissions, inputs and possible charges. Authorize one dispatch.") }
            Button(enabled=loaded && !busy && consent && token.isNotBlank() && goal.isNotBlank() &&
                expectedSha.matches(Regex("[0-9a-f]{40}")),onClick={
                val intent = runCatching { ActionsReceipt(repo.trim(),workflow.toLong(),branch.trim(), expectedSha = expectedSha).validate() }.getOrNull()
                if(intent == null) notice="Invalid workflow scope."
                else {
                    val input = goal
                    action { api ->
                        // Commit intent before external dispatch. Never automatically retry a lost response.
                        withContext(Dispatchers.IO) { store.save(intent) }
                        receipt = intent
                        val run = withContext(Dispatchers.IO) { api.dispatch(intent,input) }
                        val bound = intent.copy(runId=run)
                        withContext(Dispatchers.IO) { store.save(bound) }
                        receipt=bound; goal=""; notice="Dispatch receipt received. Refresh status to verify run identity."
                    }
                }
            }) { Text("Dispatch once") }
        } else {
            Text("${r.repository} · ${r.branch} · workflow ${r.workflow}")
            Text(r.expectedSha?.let { "Reviewed commit: $it" } ?: "Legacy receipt without a reviewed commit")
            Text("Correlation: ${r.title}")
            Text("Run ID: ${r.runId ?: "not confirmed"}")
            if (r.runId == null && r.expectedSha != null) {
                OutlinedButton(enabled = !busy && token.isNotBlank(), onClick = {
                    action { api ->
                        val verified = withContext(Dispatchers.IO) { api.findRun(r) }
                        if (verified == null) notice = "No matching run observed. Keep the receipt and check GitHub before taking further action."
                        else {
                            val bound = r.copy(runId = verified.id)
                            withContext(Dispatchers.IO) { store.save(bound) }
                            receipt = bound; status = verified; notice = "Verified run identity."
                        }
                    }
                }) { Text("Find and verify pending run") }
            }
            if(r.runId == null) OutlinedTextField(candidate,{candidate=it.take(18)},enabled=!busy,label={ Text("Run ID from GitHub Actions") })
            Button(enabled=!busy && token.isNotBlank() && (r.runId != null || candidate.toLongOrNull()?.let { it > 0 } == true),onClick={
                val id = r.runId ?: candidate.toLong()
                action { api ->
                    val verified = withContext(Dispatchers.IO) { api.status(r,id) }
                    val bound = r.copy(runId=id)
                    withContext(Dispatchers.IO) { store.save(bound) }
                    receipt=bound; status=verified; notice="Verified run identity."
                }
            }) { Text("Refresh / reconcile run") }
            if (r.runId != null) {
                OutlinedButton(enabled=!busy && token.isNotBlank() && status?.completed != true,onClick={watch=!watch}) {
                    Text(if(watch) "Pause status refresh" else "Watch run status")
                }
                OutlinedButton(onClick={
                    try { context.startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/${r.repository}/actions/runs/${r.runId}"))) }
                    catch (_: Exception) { notice="Open the verified run on GitHub manually." }
                }) { Text("Open run / candidate artifacts on GitHub") }
            }
            status?.let { s ->
                Text("GitHub run: ${s.status} ${s.conclusion.orEmpty()}")
                if (s.completed && s.conclusion == "success" && r.expectedSha != null) {
                    OutlinedButton(enabled = !busy && token.isNotBlank(), onClick = {
                        candidateEvidence = null
                        action { api ->
                            try {
                                candidateEvidence = withContext(Dispatchers.IO) { api.candidateEvidence(r) }
                                notice = "Candidate artifact and test receipt matched the reviewed source. Inspect the patch on GitHub."
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { notice = "Candidate evidence unavailable or rejected. Check the exact run and artifact on GitHub." }
                        }
                    }) { Text("Verify candidate artifact and test receipt") }
                    candidateEvidence?.takeIf { it.run_id == s.id && it.run_attempt == s.runAttempt }?.let { proof ->
                        Text("Candidate attempt ${proof.candidate_attempt} · test exit ${proof.test_exit} · reviewer ${proof.review_decision}")
                        Text("Candidate patch SHA-256 ${proof.patch_sha256}")
                    }
                }
                Text("Source commit: ${s.sha}")
                Text("A workflow success is not proof that an AI task was implemented. Inspect its logs and artifacts on GitHub.")
                if(!s.completed) OutlinedButton(enabled=!busy && token.isNotBlank(),onClick={
                    watch=false
                    action { api ->
                        withContext(Dispatchers.IO) { api.cancel(r) }
                        status=null; notice="Cancel requested; refresh to verify completion. No automatic retry."
                    }
                }) { Text("Request cancel / STOP") }
                else OutlinedButton(enabled=!busy,onClick={
                    watch=false; busy=true
                    scope.launch {
                        try { withContext(Dispatchers.IO) { store.clear() }; receipt=null; status=null; consent=false; notice="Receipt cleared after confirmed terminal run." }
                        catch(e: CancellationException){throw e}
                        catch(_: Exception){notice="Receipt could not be cleared."}
                        finally{busy=false}
                    }
                }) { Text("Close completed receipt") }
            }
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(notice.isNotBlank()) Text(notice)
    }
}
