package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
) {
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
        Text("Not available yet", style = MaterialTheme.typography.titleMedium)
        Text("Direct GitHub Actions, Codex Cloud and automatic cross-engine fallback require additional integration. No tasks are automatically redirected.")
    }
}
