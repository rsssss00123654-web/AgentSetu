package com.phoneuse.coding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.phoneuse.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    var cloudNotice by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf<AppStorageEvidence?>(null) }
    var storageAttempted by remember { mutableStateOf(false) }
    var storageLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.agentsetu_execution_back)) }
        Text(stringResource(R.string.agentsetu_execution_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.agentsetu_execution_description))
        Text(stringResource(R.string.agentsetu_execution_direct), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.agentsetu_execution_direct_description))
        Button(enabled = liveAiEnabled, onClick = openChat) { Text(stringResource(R.string.agentsetu_execution_chat)) }
        Button(enabled = liveAiEnabled, onClick = openAdvisory) { Text(stringResource(R.string.agentsetu_execution_advisory)) }
        if (!liveAiEnabled) Text(stringResource(R.string.agentsetu_execution_enable_live))
        HorizontalDivider()
        Text(stringResource(R.string.agentsetu_execution_host), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.agentsetu_execution_host_description))
        Button(onClick = openHost) { Text(stringResource(R.string.agentsetu_execution_connect)) }
        if (mobileAgent) {
            HorizontalDivider()
            Text(stringResource(R.string.agentsetu_execution_termux), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.agentsetu_execution_termux_description))
            OutlinedButton(enabled = liveAiEnabled, onClick = openMobile) { Text(stringResource(R.string.agentsetu_execution_mobile)) }
        } else {
            Text(stringResource(R.string.agentsetu_execution_core_disclosure))
        }
        HorizontalDivider()
        Text(stringResource(R.string.agentsetu_execution_actions), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.agentsetu_execution_actions_description))
        Button(onClick = openActions) { Text(stringResource(R.string.agentsetu_execution_open_actions)) }
        HorizontalDivider()
        Text(stringResource(R.string.agentsetu_execution_smart), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.agentsetu_execution_smart_description))
        var coding by remember { mutableStateOf(true) }
        Column(Modifier.selectableGroup()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(coding, role = Role.RadioButton, onClick = { coding = true }),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(coding, onClick = null)
                Text(stringResource(R.string.agentsetu_execution_coding))
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(!coding, role = Role.RadioButton, onClick = { coding = false }),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(!coding, onClick = null)
                Text(stringResource(R.string.agentsetu_execution_draft))
            }
        }
        val selection = recommendExecution(coding,liveAiEnabled,mobileAgent)
        val routeLabel = when (selection) {
            ExecutionRoute.ACTIONS -> R.string.agentsetu_execution_route_actions
            ExecutionRoute.HOST -> R.string.agentsetu_execution_route_host
            ExecutionRoute.TERMUX -> R.string.agentsetu_execution_route_termux
            ExecutionRoute.ADVISORY -> R.string.agentsetu_execution_route_advisory
            null -> R.string.agentsetu_execution_choose
        }
        Text(stringResource(R.string.agentsetu_execution_recommended, stringResource(routeLabel)))
        OutlinedButton(enabled=selection!=null,onClick={
            when(selection){
                ExecutionRoute.ACTIONS -> openActions()
                ExecutionRoute.HOST -> openHost()
                ExecutionRoute.ADVISORY -> openAdvisory()
                ExecutionRoute.TERMUX -> openMobile()
                null -> Unit
            }
        }) { Text(stringResource(R.string.agentsetu_execution_open_recommended)) }
        Text(stringResource(R.string.agentsetu_execution_cloud_description))
        OutlinedButton(onClick={
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/codex"))) }
            catch (_: Exception) { cloudNotice=true }
        }) { Text(stringResource(R.string.agentsetu_execution_cloud)) }
        if (cloudNotice) Text(stringResource(R.string.agentsetu_execution_cloud_manual))
        HorizontalDivider()
        OutlinedButton(enabled = !storageLoading, onClick = {
            storageLoading = true
            scope.launch {
                try {
                    storage = withContext(Dispatchers.IO) { ownAppStorage(context.applicationContext) }
                    storageAttempted = true
                } finally { storageLoading = false }
            }
        }) { Text(stringResource(R.string.agentsetu_execution_storage_measure)) }
        storage?.let {
            Text(stringResource(R.string.agentsetu_execution_storage_result, it.appBytes, it.dataBytes, it.cacheBytes))
        }
        if (storageAttempted && storage == null) Text(stringResource(R.string.agentsetu_execution_storage_unavailable))
    }
}
