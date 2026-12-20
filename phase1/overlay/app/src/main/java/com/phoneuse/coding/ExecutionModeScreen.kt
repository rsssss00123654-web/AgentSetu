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
import androidx.compose.ui.unit.dp

/** Explicit navigation only: choosing a mode does not send a task or authorize another destination. */
@Composable
internal fun ExecutionModeScreen(
    liveAiEnabled: Boolean,
    mobileAgent: Boolean,
    onBack: () -> Unit,
    openChat: () -> Unit,
    openHost: () -> Unit,
    openMobile: () -> Unit,
    openActions: () -> Unit,
    openAdvisory: () -> Unit,
) {
    val context = LocalContext.current
    var cloudNotice by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBack) { Text("Back") }
        Text("Execution mode", style = MaterialTheme.typography.headlineSmall)
        Text("A VM is optional. Choose an available route below. AI advice alone cannot execute or test code.")
        Text("Direct AI API / Chat", style = MaterialTheme.typography.titleMedium)
        Text("No coding host required. Use configured AI models for planning, draft code and review advice.")
        Button(enabled = liveAiEnabled, onClick = openChat) { Text("Open AI chat") }
        Button(enabled = liveAiEnabled, onClick = openAdvisory) { Text("Automatic advisory loop") }
        if (!liveAiEnabled) Text("Enable live AI for this session on the home screen first.")
        HorizontalDivider()
        Text("Codex execution host", style = MaterialTheme.typography.titleMedium)
        Text("Use a trusted HTTPS host on a compatible computer or VM. Supports actual Git changes and configured tests; live verification remains pending.")
        Button(onClick = openHost) { Text("Connect to host") }
        if (mobileAgent) {
            HorizontalDivider()
            Text("Mobile relay / Termux", style = MaterialTheme.typography.titleMedium)
            Text("Experimental Mobile Agent route. Termux execution needs separate setup and consent.")
            OutlinedButton(enabled = liveAiEnabled, onClick = openMobile) { Text("Open Mobile Agent") }
        } else {
            Text("Local Termux relay is not available in this reduced-permission build.")
        }
        HorizontalDivider()
        Text("GitHub Actions", style = MaterialTheme.typography.titleMedium)
        Text("Dispatch an owner-configured workflow on GitHub's runner, verify its run ID and cancel if needed. No personal VM.")
        Button(onClick = openActions) { Text("Open GitHub Actions runner") }
        HorizontalDivider()
        Text("Smart selection", style = MaterialTheme.typography.titleMedium)
        Text("Recommend an available route without sending a request. Every actual destination still needs separate approval.")
        var coding by remember { mutableStateOf(true) }
        Row { RadioButton(coding,onClick={coding=true});Text("Run real code/test workflow") }
        Row { RadioButton(!coding,onClick={coding=false});Text("Plan and review draft only") }
        val selection = recommendExecution(coding,liveAiEnabled,mobileAgent)
        Text("Recommended: " + (selection?.label ?: "Enable AI or choose an explicitly configured runner"))
        OutlinedButton(enabled=selection!=null,onClick={
            when(selection){
                ExecutionRoute.ACTIONS -> openActions()
                ExecutionRoute.HOST -> openHost()
                ExecutionRoute.ADVISORY -> openAdvisory()
                ExecutionRoute.TERMUX -> openMobile()
                null -> Unit
            }
        }) { Text("Open recommended setup") }
        Text("Codex Cloud: no verified direct Android task API. Open the official interface and submit the goal yourself. Never automatically reroute an in-flight or uncertain job.")
        OutlinedButton(onClick={
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/codex"))) }
            catch (_: Exception) { cloudNotice="Open chatgpt.com/codex manually." }
        }) { Text("Open Codex Cloud") }
        if (cloudNotice.isNotBlank()) Text(cloudNotice)
    }
}
