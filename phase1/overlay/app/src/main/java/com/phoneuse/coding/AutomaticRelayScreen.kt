package com.phoneuse.coding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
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
    val focus = LocalFocusManager.current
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
        status = context.getString(R.string.agentsetu_relay_stop_requested)
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 16.dp)) {
        OutlinedButton(onClick = stopMobile, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.agentsetu_relay_stop)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.agentsetu_relay_back)) }
        Text(stringResource(R.string.agentsetu_relay_title), style = MaterialTheme.typography.headlineSmall)
        Text(context.getString(R.string.agentsetu_relay_experimental))
        if (!termux) Text(context.getString(R.string.agentsetu_relay_identity))
        OutlinedTextField(repo,{repo=it.take(150); consent=false},label={Text(stringResource(R.string.agentsetu_relay_repo))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
        OutlinedTextField(branch,{branch=it.take(85); consent=false},label={Text(stringResource(R.string.agentsetu_relay_branch))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
        Text(stringResource(R.string.agentsetu_relay_setup_disclosure))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(enabled = !setupBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                consent = false
                val setup = RelaySetup(repo.trim(), branch.trim(), useApi, termux)
                setupBusy = true
                setupScope.launch {
                    status = try {
                        withContext(Dispatchers.IO) { setupStore.save(setup) }
                        context.getString(R.string.agentsetu_relay_saved)
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { context.getString(R.string.agentsetu_relay_save_failed) }
                    finally { setupBusy = false }
                }
            }) { Text(stringResource(R.string.agentsetu_relay_save)) }
            OutlinedButton(enabled = !setupBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                consent = false
                shareTermuxPatch = false
                setupBusy = true
                setupScope.launch {
                    try {
                        val saved = withContext(Dispatchers.IO) { setupStore.load() }
                        if (saved == null) status = context.getString(R.string.agentsetu_relay_no_setup)
                        else {
                            repo = saved.repository; branch = saved.branch
                            useApi = saved.apiPlanning; termux = saved.termux
                            // Always clear stale goals and exact identity selectors: restored route
                            // metadata must not authorize a different destination.
                            goal = ""
                            planner = RelayEndpoint("com.openai.chatgpt","","","Message","Send","Stop generating")
                            developer = RelayEndpoint("com.openai.chatgpt","","","Ask Codex","Send","Stop")
                            consent = false; shareTermuxPatch = false
                            status = context.getString(R.string.agentsetu_relay_restored)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { status = context.getString(R.string.agentsetu_relay_restore_failed) }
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
                    context.getString(R.string.agentsetu_relay_cleared)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { context.getString(R.string.agentsetu_relay_clear_failed) }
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
                    context.getString(R.string.agentsetu_relay_planner_preview)
                else context.getString(R.string.agentsetu_relay_preview_blocked)
            }) { Text(stringResource(R.string.agentsetu_relay_preview_planner)) }
        } else {
            listOf(ProviderRole.PLANNER, ProviderRole.DEVELOPER, ProviderRole.REVIEWER).forEach { role ->
                val route = settings?.route(role)
                Text(stringResource(R.string.agentsetu_relay_role_route, role.name, route?.mode?.displayLabel ?: stringResource(R.string.agentsetu_relay_not_configured)))
                readiness?.get(role)?.let { Text(it.message) }
                route?.profileIds?.forEach { id -> settings?.profiles?.firstOrNull { it.id == id }?.let { p ->
                    Text(p.kind.label + " · " + p.model + if (!p.kind.native) " · " + p.endpoint() else "")
                } }
            }
            if (settings != null && callBudget != null) {
                Text(stringResource(R.string.agentsetu_relay_budget, callBudget.minimum, callBudget.maximum, settings.maxCalls))
                if (settings.maxCalls < callBudget.minimum) Text(context.getString(R.string.agentsetu_relay_limit_increase))
            }
            Text(context.getString(R.string.agentsetu_relay_destinations))
        }
        Text(stringResource(R.string.agentsetu_relay_executor))
        Row { RadioButton(!termux,onClick={termux=false; shareTermuxPatch=false; consent=false}); Text(stringResource(R.string.agentsetu_relay_codex)) }
        Row { RadioButton(termux,onClick={termux=true; consent=false}); Text(stringResource(R.string.agentsetu_relay_termux)) }
        if (termux) {
            Row {
                Checkbox(shareTermuxPatch, onCheckedChange = { shareTermuxPatch = it; consent = false })
                Text(stringResource(R.string.agentsetu_relay_share_patch), modifier = Modifier.weight(1f))
            }
            Text(context.getString(R.string.agentsetu_relay_termux_setup))
            OutlinedButton(onClick={
                try { permission.launch(TermuxRelay.PERMISSION) }
                catch (_: Exception) { status=context.getString(R.string.agentsetu_relay_grant_settings) }
            }) { Text(context.getString(R.string.agentsetu_relay_permission_grant)) }
            OutlinedButton(onClick={
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))
            }) { Text(context.getString(R.string.agentsetu_relay_permission_settings)) }
            OutlinedButton(onClick={
                nativeState=readNativeState(); consent=false
            }) { Text(if (nativeState.termuxCommandGranted) context.getString(R.string.agentsetu_relay_permission_granted) else context.getString(R.string.agentsetu_relay_permission_refresh)) }
        } else {
            RelayEndpointFields(developer) { developer=it; consent=false }
            OutlinedButton(enabled = nativeState.accessibilityConnected, onClick = {
                consent = false
                status = if (MobileAgentService.instance?.startSelectorPreview(developer) == true)
                    context.getString(R.string.agentsetu_relay_developer_preview)
                else context.getString(R.string.agentsetu_relay_preview_blocked)
            }) { Text(stringResource(R.string.agentsetu_relay_preview_developer)) }
        }
        Text(context.getString(R.string.agentsetu_relay_disclosure))
        Text(context.getString(R.string.agentsetu_relay_limits))
        Row {
            Checkbox(consent,onCheckedChange={consent=it})
            Text(stringResource(R.string.agentsetu_relay_consent), modifier = Modifier.weight(1f))
        }
        if (nativeBlock != null) Text(when (nativeBlock) {
            NativeBlock.ACCESSIBILITY -> context.getString(R.string.agentsetu_relay_access_required)
            NativeBlock.TERMUX_SERVICE -> context.getString(R.string.agentsetu_relay_service_required)
            NativeBlock.TERMUX_COMMAND -> context.getString(R.string.agentsetu_relay_command_required)
        }, color = MaterialTheme.colorScheme.error)
        val executorReady = if (termux) nativeState.termuxCommandGranted
            else runCatching { developer.validate() }.isSuccess
        Text(if (executorReady) context.getString(R.string.agentsetu_relay_executor_ready)
            else context.getString(R.string.agentsetu_relay_executor_invalid))
        if (history == null) Text(context.getString(R.string.agentsetu_relay_history_failed),
            color = MaterialTheme.colorScheme.error)
        else if (history?.isNotEmpty() == true) {
            Text(context.getString(R.string.agentsetu_relay_history_title))
            history.orEmpty().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (recoveryRequired) {
            MobileAgentService.instance?.pendingRelayRecoveryIds()?.let { ids ->
                ids.getOrNull(0)?.let { Text(stringResource(R.string.agentsetu_relay_prior_run, it)) }
                ids.getOrNull(1)?.let { Text(stringResource(R.string.agentsetu_relay_prior_nonce, it)) }
            }
            val attempts = MobileAgentService.instance?.recentRelayAttempts()
            if (attempts == null) Text(context.getString(R.string.agentsetu_relay_attempt_failed),
                color = MaterialTheme.colorScheme.error)
            else if (attempts.isNotEmpty()) {
                Text(context.getString(R.string.agentsetu_relay_attempt_title))
                attempts.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Text(context.getString(R.string.agentsetu_relay_recovery_warning),
                color = MaterialTheme.colorScheme.error)
            Row {
                Checkbox(recoveryConfirmed, onCheckedChange = { recoveryConfirmed = it })
                Text(context.getString(R.string.agentsetu_relay_recovery_confirm), modifier = Modifier.weight(1f))
            }
            OutlinedButton(enabled = recoveryConfirmed, onClick = {
                consent = false
                recoveryConfirmed = false
                if (MobileAgentService.instance?.acknowledgeRelayRecovery() == true) {
                    recoveryRequired = false
                    status = context.getString(R.string.agentsetu_relay_recovery_ack)
                } else {
                    status = context.getString(R.string.agentsetu_relay_recovery_unavailable)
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
                if (MobileAgentService.instance?.startAutomatic(cfg, advice)==true) context.getString(R.string.agentsetu_relay_started)
                else context.getString(R.string.agentsetu_relay_start_blocked)
            } catch (_: Exception) { context.getString(R.string.agentsetu_relay_invalid_scope) }
        }) { Text(stringResource(R.string.agentsetu_relay_start)) }
        if(status.isNotBlank()) Text(status)
        }
    }
}
@Composable
private fun RelayEndpointFields(endpoint: RelayEndpoint, change: (RelayEndpoint)->Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(endpoint.pkg,{change(endpoint.copy(pkg=it.take(150)))},label={Text(stringResource(R.string.agentsetu_relay_app))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
    OutlinedTextField(endpoint.link,{change(endpoint.copy(link=it.take(400)))},label={Text(stringResource(R.string.agentsetu_relay_link))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
    OutlinedTextField(endpoint.anchor,{change(endpoint.copy(anchor=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_anchor))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
    OutlinedTextField(endpoint.input,{change(endpoint.copy(input=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_input))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
    OutlinedTextField(endpoint.send,{change(endpoint.copy(send=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_send))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
    OutlinedTextField(endpoint.busy,{change(endpoint.copy(busy=it.take(160)))},label={Text(stringResource(R.string.agentsetu_relay_busy))}, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }))
}
