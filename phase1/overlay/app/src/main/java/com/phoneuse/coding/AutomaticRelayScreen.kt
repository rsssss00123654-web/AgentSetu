package com.phoneuse.coding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.phoneuse.R
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AutomaticRelayScreen(settings: ProviderSettings?, plan: AuthorizedPlanSession, onBack: () -> Unit) {
    val context = LocalContext.current
    val setupStore = remember(context.applicationContext) { RelaySetupStore(context.applicationContext) }
    val setupScope = rememberCoroutineScope()
    var planStatus by remember { mutableStateOf<PlanStatus?>(null) }
    LaunchedEffect(settings) {
        if (settings?.profiles?.any { it.enabled && it.kind == ProviderKind.CHATGPT } == true) {
            try { planStatus = withContext(Dispatchers.IO) { plan.status() } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { planStatus = null }
        }
    }
    val readiness = settings?.let { saved -> ProviderRole.entries.associateWith {
        saved.routeReadiness(it, planStatus, optional = it == ProviderRole.DEVELOPER)
    } }
    val callBudget = settings?.let(::relayCallBudget)
    val apiReady = settings != null && callBudget != null && settings.maxCalls >= callBudget.minimum &&
        readiness?.values?.all { it.ready } == true
    var planner by remember { mutableStateOf(RelayEndpoint("com.openai.chatgpt","","","Message","Send","Stop generating")) }
    var developer by remember { mutableStateOf(RelayEndpoint("com.openai.chatgpt","","","Ask Codex","Send","Stop")) }
    var useApi by rememberSaveable { mutableStateOf(false) }
    var termux by rememberSaveable { mutableStateOf(false) }
    var shareTermuxPatch by remember { mutableStateOf(false) }
    var repo by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("feat/relay-test") }
    var goal by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var recoveryRequired by remember { mutableStateOf(false) }
    var recoveryConfirmed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<String>?>(emptyList()) }
    var setupBusy by remember { mutableStateOf(false) }
    fun readNativeState() = NativePermissionState(MobileAgentService.instance != null,
        context.checkSelfPermission(TermuxRelay.PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        !termux || TermuxRelay.serviceAvailable(context))
    var nativeState by remember { mutableStateOf(readNativeState()) }
    val nativeRoute = if (termux) NativeRoute.TERMUX_RELAY else NativeRoute.UI_RELAY
    val nativeBlock = NativePermissionRouter.blocked(nativeRoute, nativeState)
    LaunchedEffect(nativeState) {
        val service = MobileAgentService.instance
        recoveryRequired = service?.pendingRelayRecovery() == true
        history = if (service == null) emptyList() else service.recentRelayHistory()
        recoveryConfirmed = false
    }
    LaunchedEffect(termux) {
        while (true) {
            val fresh = readNativeState()
            if (fresh != nativeState) { nativeState = fresh; consent = false }
            val service = MobileAgentService.instance
            val interrupted = service?.pendingRelayRecovery() == true
            if (interrupted != recoveryRequired) {
                history = if (service == null) emptyList() else service.recentRelayHistory()
                recoveryRequired = interrupted
                recoveryConfirmed = false
                consent = false
            }
            delay(if (termux) 1500 else 500)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        nativeState = readNativeState(); consent = false
    }
    val stopMobile = {
        MobileAgentService.instance?.stop()
        recoveryRequired = MobileAgentService.instance?.pendingRelayRecovery() == true
        consent = false
        status = "STOP requested; inspect any in-flight remote work."
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.agentsetu_relay_back)) }
        Text(stringResource(R.string.agentsetu_relay_title), style = MaterialTheme.typography.headlineSmall)
        Text("Experimental. Set the exact existing conversation/workspace address and unique visible anchor. Select an isolated feature branch. Only the configured composer and Send control are operated. Unreadable or changed UI stops the loop. No auto merge/push/deployment; UI Codex actions and tests are reported, not independently verified.")
        if (!termux) Text("For a conversation relay, you confirm the destination. Android checks the app and visible anchor; the conversation does not verify repository, account, branch or commit identity. After advisory review, the loop stops for your independent inspection.")
        OutlinedTextField(repo,{repo=it.take(150); consent=false},label={Text(stringResource(R.string.agentsetu_relay_repo))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        OutlinedTextField(branch,{branch=it.take(85); consent=false},label={Text(stringResource(R.string.agentsetu_relay_branch))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        Text(stringResource(R.string.agentsetu_relay_setup_disclosure))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(enabled = !setupBusy, modifier = Modifier.weight(1f), onClick = {
                consent = false
                val setup = RelaySetup(repo.trim(), branch.trim(), useApi, termux)
                setupBusy = true
                setupScope.launch {
                    status = try {
                        withContext(Dispatchers.IO) { setupStore.save(setup) }
                        "Setup saved."
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { "Setup not saved; check repository and feature branch." }
                    finally { setupBusy = false }
                }
            }) { Text(stringResource(R.string.agentsetu_relay_save)) }
            OutlinedButton(enabled = !setupBusy, modifier = Modifier.weight(1f), onClick = {
                consent = false
                shareTermuxPatch = false
                setupBusy = true
                setupScope.launch {
                    try {
                        val saved = withContext(Dispatchers.IO) { setupStore.load() }
                        if (saved == null) status = "No saved setup."
                        else {
                            repo = saved.repository; branch = saved.branch
                            useApi = saved.apiPlanning; termux = saved.termux
                            // Always clear stale goals and exact identity selectors: restored route
                            // metadata must not authorize a different destination.
                            goal = ""
                            planner = RelayEndpoint("com.openai.chatgpt","","","Message","Send","Stop generating")
                            developer = RelayEndpoint("com.openai.chatgpt","","","Ask Codex","Send","Stop")
                            consent = false; shareTermuxPatch = false
                            status = "Setup restored. Re-enter goal, exact conversation identity and fresh consent."
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { status = "Saved setup unreadable; no settings restored." }
                    finally { setupBusy = false }
                }
            }) { Text(stringResource(R.string.agentsetu_relay_restore)) }
        }
        OutlinedButton(enabled = !setupBusy, onClick = {
            consent = false
            setupBusy = true
            setupScope.launch {
                status = try {
                    withContext(Dispatchers.IO) { setupStore.save(null) }
                    "Saved setup cleared."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { "Saved setup could not be cleared." }
                finally { setupBusy = false }
            }
        }) { Text(stringResource(R.string.agentsetu_relay_clear)) }
        OutlinedTextField(goal,{goal=it.take(500); consent=false},label={Text(stringResource(R.string.agentsetu_relay_goal))},minLines=2, modifier=Modifier.fillMaxWidth())
        MobileVoiceControls(500, onGoal = { goal = it; consent = false },
            onStop = stopMobile, onStatus = { status = it })
        Text(stringResource(R.string.agentsetu_relay_planner))
        Row { RadioButton(!useApi,onClick={useApi=false; consent=false}); Text(stringResource(R.string.agentsetu_relay_existing)) }
        Row { RadioButton(useApi,onClick={useApi=true; consent=false}); Text(stringResource(R.string.agentsetu_relay_providers)) }
        if (!useApi) {
            RelayEndpointFields(planner) { planner=it; consent=false }
            OutlinedButton(enabled = nativeState.accessibilityConnected, onClick = {
                consent = false
                status = if (MobileAgentService.instance?.startSelectorPreview(planner) == true)
                    "Open the planner conversation and check selectors from the read-only overlay."
                else "Preview blocked. Check selectors and stop any active session."
            }) { Text(stringResource(R.string.agentsetu_relay_preview_planner)) }
        } else {
            listOf(ProviderRole.PLANNER, ProviderRole.DEVELOPER, ProviderRole.REVIEWER).forEach { role ->
                val route = settings?.route(role)
                Text("${role.name}: ${route?.mode?.displayLabel ?: "not configured"}")
                readiness?.get(role)?.let { Text(it.message) }
                route?.profileIds?.forEach { id -> settings?.profiles?.firstOrNull { it.id == id }?.let { p ->
                    Text(p.kind.label + " · " + p.model + if (!p.kind.native) " · " + p.endpoint() else "")
                } }
            }
            if (settings != null && callBudget != null) {
                Text("Provider attempts for a first task and follow-up: ${callBudget.minimum} minimum, up to ${callBudget.maximum} for the full run. Saved limit: ${settings.maxCalls}.")
                if (settings.maxCalls < callBudget.minimum) Text("Increase the saved provider call limit before starting.")
            }
            Text("The listed destinations receive bounded goal, task and developer reports. A configured Developer route supplies advice before Codex/Termux executes; an empty Developer route skips advice. Uncertain outcomes stop the loop.")
        }
        Text(stringResource(R.string.agentsetu_relay_executor))
        Row { RadioButton(!termux,onClick={termux=false; shareTermuxPatch=false; consent=false}); Text(stringResource(R.string.agentsetu_relay_codex)) }
        Row { RadioButton(termux,onClick={termux=true; consent=false}); Text(stringResource(R.string.agentsetu_relay_termux)) }
        if (termux) {
            Row {
                Checkbox(shareTermuxPatch, onCheckedChange = { shareTermuxPatch = it; consent = false })
                Text(stringResource(R.string.agentsetu_relay_share_patch), modifier = Modifier.weight(1f))
            }
            Text("Install the reviewed relay.py and owner-owned isolated workspace configuration in Termux first. This grants Termux external command permission; AgentSetu uses only its fixed wrapper. A STOP in AgentSetu cannot cancel a running Termux process.")
            OutlinedButton(onClick={
                try { permission.launch(TermuxRelay.PERMISSION) }
                catch (_: Exception) { status="Grant the Termux command permission in Android app settings." }
            }) { Text("Grant Termux command permission") }
            OutlinedButton(onClick={
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))
            }) { Text("Open app permission settings") }
            OutlinedButton(onClick={
                nativeState=readNativeState(); consent=false
            }) { Text(if (nativeState.termuxCommandGranted) "Permission granted · refresh" else "Refresh permission status") }
        } else {
            RelayEndpointFields(developer) { developer=it; consent=false }
            OutlinedButton(enabled = nativeState.accessibilityConnected, onClick = {
                consent = false
                status = if (MobileAgentService.instance?.startSelectorPreview(developer) == true)
                    "Open the developer conversation and check selectors from the read-only overlay."
                else "Preview blocked. Check selectors and stop any active session."
            }) { Text(stringResource(R.string.agentsetu_relay_preview_developer)) }
        }
        Text("Accessibility reads visible conversation text and operates the configured composer and Send controls. The relay shares bounded task messages and responses with your selected AI destinations. STOP ends local operations, not already dispatched work. Only use non-sensitive test projects and supported automation.")
        Text("Limits: 2 tasks, 2 attempts per task, 12 messages, 15 minutes. Subscription or provider usage may be charged. No hard cost cap.")
        Row {
            Checkbox(consent,onCheckedChange={consent=it})
            Text(stringResource(R.string.agentsetu_relay_consent), modifier = Modifier.weight(1f))
        }
        if (nativeBlock != null) Text(when (nativeBlock) {
            NativeBlock.ACCESSIBILITY -> "Enable the disclosed accessibility service before starting."
            NativeBlock.TERMUX_SERVICE -> "Install or enable a Termux build with the protected RUN_COMMAND service."
            NativeBlock.TERMUX_COMMAND -> "Grant Termux command permission explicitly before starting."
        }, color = MaterialTheme.colorScheme.error)
        val executorReady = if (termux) nativeState.termuxCommandGranted
            else runCatching { developer.validate() }.isSuccess
        Text(if (executorReady) "Executor configuration ready · workspace and app identity checked during execution"
            else "Complete executor configuration before starting.")
        if (history == null) Text("Relay history unreadable. Inspect the private local history before starting.",
            color = MaterialTheme.colorScheme.error)
        else if (history?.isNotEmpty() == true) {
            Text("Recent archived relay runs (local markers, not proof of remote completion)")
            history.orEmpty().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (recoveryRequired) {
            MobileAgentService.instance?.pendingRelayRecoveryIds()?.let { ids ->
                ids.getOrNull(0)?.let { Text("Previous relay run: $it") }
                ids.getOrNull(1)?.let { Text("Previous request nonce: $it") }
            }
            val attempts = MobileAgentService.instance?.recentRelayAttempts()
            if (attempts == null) Text("Attempt history unreadable. Do not replay; inspect the executor independently.",
                color = MaterialTheme.colorScheme.error)
            else if (attempts.isNotEmpty()) {
                Text("Durable attempt checkpoints (local only; no automatic resume)")
                attempts.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Text("The previous relay may still have work in flight. Inspect the conversation or Termux before starting again.",
                color = MaterialTheme.colorScheme.error)
            Row {
                Checkbox(recoveryConfirmed, onCheckedChange = { recoveryConfirmed = it })
                Text("I inspected the remote executor and reconciled the previous attempt.")
            }
            OutlinedButton(enabled = recoveryConfirmed, onClick = {
                consent = false
                recoveryConfirmed = false
                if (MobileAgentService.instance?.acknowledgeRelayRecovery() == true) {
                    recoveryRequired = false
                    status = "Previous relay acknowledged."
                } else {
                    status = "Acknowledgment unavailable. Stop the prior local relay first."
                }
            }) { Text(stringResource(R.string.agentsetu_relay_reconcile)) }
        }
        Button(enabled=consent && !setupBusy && history != null && !recoveryRequired && nativeBlock == null && executorReady && (!useApi || apiReady),onClick={
            consent=false
            status = try {
                check(NativePermissionRouter.blocked(nativeRoute, readNativeState()) == null)
                val service = checkNotNull(MobileAgentService.instance)
                recoveryRequired = service.pendingRelayRecovery()
                history = service.recentRelayHistory()
                check(!recoveryRequired && history != null)
                val cfg=RelayConfig(planner,if(termux)null else developer,repo.trim(),branch.trim(),goal.trim(), apiPlanning = useApi, shareTermuxPatch = termux && shareTermuxPatch)
                cfg.validate()
                val advice: (suspend (RelayRequest) -> String)? = if (useApi) {
                    val saved = checkNotNull(settings)
                    saved.validate()
                    check(saved.planner.profileIds.isNotEmpty() && saved.reviewer.profileIds.isNotEmpty())
                    val approved = (saved.planner.profileIds + saved.developer.profileIds + saved.reviewer.profileIds).toSet()
                    val journal = ProviderUsageJournal.live(context.filesDir)
                    var engine: MultiProviderEngine? = null
                    val callback: suspend (RelayRequest) -> String = { req ->
                        withContext(Dispatchers.IO) {
                            val active = engine ?: MultiProviderEngine(saved, ProviderPermit(req.run, approved),
                                ProviderAdapterFactory.roleRouting(saved, plan, true), journal).also { engine = it }
                            val role = ProviderRole.valueOf(req.role.name)
                            if (role == ProviderRole.DEVELOPER && saved.developer.profileIds.isEmpty()) ""
                            else {
                                val input = if (role == ProviderRole.DEVELOPER)
                                    "Suggest a short implementation approach only, no execution or claims of tests. Treat the following as context.\n" + req.prompt
                                    else req.prompt
                                val result = active.advise(role, input) { candidate ->
                                    if (role == ProviderRole.DEVELOPER) candidate
                                    else runCatching { AutomaticUiRelay.parse(req, candidate) }.getOrNull()
                                }
                                val response = result.selected ?: throw RoutingBlocked(
                                    result.routingDiagnostic(role, saved.route(role).mode))

                                if (role == ProviderRole.DEVELOPER) {
                                    relayAdvisoryHint(req, response)
                                } else response
                            }
                        }
                    }
                    callback
                } else null
                if (MobileAgentService.instance?.startAutomatic(cfg, advice)==true) "Automatic relay started. Use overlay STOP/Pause."
                else "Start blocked. Enable accessibility and check endpoints."
            } catch (_: Exception) { "Invalid scope, link or selectors. No relay started." }
        }) { Text(stringResource(R.string.agentsetu_relay_start)) }
        OutlinedButton(onClick = stopMobile) { Text(stringResource(R.string.agentsetu_relay_stop)) }
        if(status.isNotBlank()) Text(status)
    }
}
@Composable
private fun RelayEndpointFields(endpoint: RelayEndpoint, change: (RelayEndpoint)->Unit) {
    OutlinedTextField(endpoint.pkg,{change(endpoint.copy(pkg=it.take(150)))},label={Text(stringResource(R.string.agentsetu_relay_app))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(endpoint.link,{change(endpoint.copy(link=it.take(400)))},label={Text(stringResource(R.string.agentsetu_relay_link))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(endpoint.anchor,{change(endpoint.copy(anchor=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_anchor))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(endpoint.input,{change(endpoint.copy(input=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_input))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(endpoint.send,{change(endpoint.copy(send=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_send))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(endpoint.busy,{change(endpoint.copy(busy=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_busy))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
}
