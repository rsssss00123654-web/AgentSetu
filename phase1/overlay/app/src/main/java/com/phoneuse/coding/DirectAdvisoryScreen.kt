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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

@Composable
internal fun DirectAdvisoryScreen(store: ProviderSettingsStore, plan: AuthorizedPlanSession,
    journal: ProviderUsageJournal, onBack: () -> Unit) {
    var settings by remember { mutableStateOf<ProviderSettings?>(null) }
    var planStatus by remember { mutableStateOf<PlanStatus?>(null) }
    var candidates by remember { mutableStateOf<List<ProviderAttempt<String>>>(emptyList()) }
    var goal by remember { mutableStateOf("") }
    var approved by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pause by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("") }
    var outputs by remember { mutableStateOf<List<AdvisoryStage>>(emptyList()) }
    var notice by remember { mutableStateOf("") }
    var usage by remember { mutableStateOf<Map<String,ProviderUsageSummary>>(emptyMap()) }
    val ui = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try { settings = withContext(Dispatchers.IO) { store.load() } }
        catch(e: CancellationException){throw e}
        catch(_: Exception){notice="Provider settings unavailable."}
    }
    LaunchedEffect(settings) {
        if (settings?.profiles?.any { it.enabled && it.kind == ProviderKind.CHATGPT } == true) {
            try { planStatus = withContext(Dispatchers.IO) { plan.status() } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { planStatus = null }
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        OutlinedButton(enabled=!busy,onClick=onBack){Text("Back")}
        Text("Direct AI automatic advisory loop",style=MaterialTheme.typography.headlineSmall)
        Text("No VM needed. Planner → Developer draft → Reviewer → one revision → final review. This produces text only, not a code change or test result. No automatic acceptance.")
        val saved=settings
        val readiness = saved?.let { config -> ProviderRole.entries.associateWith { config.routeReadiness(it, planStatus) } }
        ProviderRole.entries.forEach { role ->
            val route=saved?.route(role)
            Text("${role.name} · ${route?.mode?.localizedLabel() ?: "not configured"}")
            readiness?.get(role)?.let { Text(it.localizedMessage()) }
            route?.profileIds?.forEach { id ->
                saved?.profiles?.firstOrNull { it.id==id }?.let { p ->
                    Text(p.kind.label+" · "+p.model+if(!p.kind.native) " · "+p.endpoint() else "")
                }
            }
        }
        val callBudget = saved?.let {
            runCatching { advisoryCallBudget(it) }.getOrNull()
        }
        if (callBudget != null) {
            Text("Provider attempts: ${callBudget.minimum} minimum, up to ${callBudget.maximum} with fallback.")
            if (saved.maxCalls < callBudget.minimum) {
                Text("Increase the call limit to at least ${callBudget.minimum} before starting.",
                    color = MaterialTheme.colorScheme.error)
            }
        }
        Text("Five bounded stages; saved provider attempt/token limits apply across the run. Role fallback may send prior output to other disclosed providers. Each profile has a UTC-day ceiling of 100 attempts and 1,000,000 observed tokens. A completed turn may exceed the remaining token threshold. These are local limits; provider spend can differ.")
        OutlinedTextField(goal,{goal=it.take(600);approved=false},enabled=!busy,label={Text("Implementation goal (no private data)")},minLines=3)
        Row { Checkbox(approved,{approved=it},enabled=!busy);Text("Authorize all listed destinations and costs, including prior advisory output and fallback. Inspect any earlier unconfirmed request first.") }
        Button(enabled=!busy && approved && goal.isNotBlank() && saved!=null && callBudget != null && saved.maxCalls >= callBudget.minimum && readiness?.values?.all { it.ready } == true,
            onClick={
                val config=checkNotNull(saved)
                val input=goal
                val runId=UUID.randomUUID().toString()
                approved=false;busy=true;pause=false;outputs=emptyList();candidates=emptyList();notice="";usage=emptyMap()
                job=ui.launch {
                    try {
                        val allowed=ProviderRole.entries.flatMap { config.route(it).profileIds }.toSet()
                        val engine=withContext(Dispatchers.IO) {
                            MultiProviderEngine(config,ProviderPermit(runId,allowed),ProviderAdapterFactory.roleRouting(config,plan,true),journal)
                        }
                        val sessionTimeout = checkNotNull(callBudget).maximum * ROLE_REQUEST_TIMEOUT_MS + 60_000
                        val finished = withTimeoutOrNull(sessionTimeout) {
                            runDirectAdvisory(input,call={role,prompt ->
                                val result=withContext(Dispatchers.IO){engine.advise(role,prompt)}
                                usage=result.usage
                                if (result.selected == null || result.budgetBlocked ||
                                    result.usage.values.sumOf { it.observedTokens } >= config.maxObservedTokens) {
                                    candidates = result.attempts
                                    val reason = result.routingDiagnostic(role, config.route(role).mode)
                                    val limit = if (result.usage.values.sumOf { it.observedTokens } >= config.maxObservedTokens)
                                        "\nObserved token threshold reached" else ""
                                    throw RoutingBlocked(reason + limit)
                                }
                                result.selected
                            },boundary={role ->
                                while(pause){stage="Paused before ${role.name}";delay(100)}
                                stage="${role.name} · up to 90 seconds per provider"
                            },record={outputs=outputs+it})
                        }
                        notice = if (finished == null)
                            "Session deadline expired during $stage. Pause counts toward the deadline. Inspect usage before another request."
                        else "Advisory draft and review complete. Apply and test independently."
                    } catch(e: CancellationException) { notice="Stopped. In-flight provider delivery may be unknown; no retry.";throw e }
                    catch (e: RoutingBlocked) { notice = e.diagnostic + "\nNo automatic retry." }
                    catch(_: Exception){notice="Advisory loop blocked; inspect results and usage. No automatic retry."}
                    finally{busy=false;pause=false;stage=""}
                }
            }){Text("Authorize and start")}
        if(busy){
            Text(stage)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Row {
                OutlinedButton(onClick={pause=!pause}) { Text(if(pause) "Resume" else "Pause after role") }
                OutlinedButton(onClick={job?.cancel()}) { Text("STOP") }
            }
        }
        outputs.forEach { s -> Text(s.role.name,style=MaterialTheme.typography.titleMedium);Text(s.text) }
        candidates.filter { it.value != null }.forEach { candidate ->
            Text("Unadopted response · ${saved?.profiles?.firstOrNull { it.id == candidate.profileId }?.model ?: "provider"}")
            Text(checkNotNull(candidate.value))
        }
        usage.forEach { (id,s) -> Text("$id: ${s.attempts} attempts · ${s.observedTokens} observed tokens"+(if(s.unknownUsage) " · unknown" else "") + (if(s.limitReached) " · provider limit reached" else "")) }
        if(notice.isNotBlank())Text(notice)
    }
}
