package com.phoneuse.coding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.phoneuse.R
import com.phoneuse.ui.settings.LicenseNotices
import com.phoneuse.ui.settings.Licenses
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class PackagedNotices(val attribution: List<Pair<String, String>>, val dependencies: LicenseNotices)

@Composable
internal fun AgentSetuLicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var notices by remember { mutableStateOf<PackagedNotices?>(null) }
    var failed by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            notices = withContext(Dispatchers.IO) {
                fun read(id: Int) = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
                val attribution = listOf(
                    "AgentSetu MIT license" to read(R.raw.agentsetu_own_license),
                    "OpenPhoneUse MIT license" to read(R.raw.agentsetu_upstream_license),
                    "Third-party attribution" to read(R.raw.agentsetu_third_party_notices)
                )
                val deps = Licenses.parse(read(R.raw.aboutlibraries))
                require(attribution.all { it.second.isNotBlank() } && deps.libraries.isNotEmpty())
                PackagedNotices(attribution, deps)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text("Open-source licenses", style = MaterialTheme.typography.headlineSmall)
            Text("Attribution and dependency notices bundled with this build. Available offline.")
            if (failed) Text("Packaged notices unavailable. Report this build issue.")
            else if (notices == null) Text("Loading notices…")
            notices?.let { data ->
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(data.attribution) { (name, contents) ->
                        OutlinedButton(onClick = { expanded = if (expanded == name) null else name }) { Text(name) }
                        if (expanded == name) SelectionContainer { Text(contents) }
                    }
                    item { Text("Dependency license texts", style = MaterialTheme.typography.titleMedium) }
                    items(data.dependencies.texts) { license ->
                        val key = "license:" + license.id
                        OutlinedButton(onClick = { expanded = if (expanded == key) null else key }) { Text(license.name) }
                        if (expanded == key) SelectionContainer {
                            Text(license.text.ifBlank { license.url.ifBlank { "License text unavailable in this build." } })
                        }
                    }
                    item { Text("Libraries (${data.dependencies.libraries.size})", style = MaterialTheme.typography.titleMedium) }
                    items(data.dependencies.libraries) { library ->
                        Column {
                            Text("${library.name} ${library.version}")
                            if (library.author.isNotBlank()) Text(library.author, style = MaterialTheme.typography.bodySmall)
                            Text(library.licenseIds.joinToString().ifBlank { "License metadata unavailable" },
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
