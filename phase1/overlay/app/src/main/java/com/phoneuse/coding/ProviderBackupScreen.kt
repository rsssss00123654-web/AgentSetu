package com.phoneuse.coding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Owner-operated file picker; no storage permission, network or background export. */
@Composable
internal fun ProviderBackupScreen(store: ProviderSettingsStore, onBack: (ProviderSettings?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var includeKeys by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<ProviderSettings?>(null) }
    var restored by remember { mutableStateOf<ProviderSettings?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val chars = password.toCharArray()
        password = ""
        if (uri == null) { chars.fill(' '); busy = false }
        else {
            val withKeys = includeKeys
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val bytes = ProviderBackup.encode(store.load(), chars, withKeys)
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    }
                    message = "Encrypted backup saved."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Export failed; delete any incomplete file." }
                finally { chars.fill(' '); busy = false }
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val chars = password.toCharArray()
        password = ""
        if (uri == null) { chars.fill(' '); busy = false }
        else scope.launch {
            try {
                pending = withContext(Dispatchers.IO) {
                    val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                        val out = ByteArrayOutputStream()
                        val block = ByteArray(8192)
                        while (true) {
                            val count = input.read(block)
                            if (count < 0) break
                            require(out.size() + count <= ProviderBackup.MAX_BYTES)
                            out.write(block, 0, count)
                        }
                        out.toByteArray()
                    }
                    ProviderBackup.decode(bytes, chars).copy(credentialBindings = emptyMap())
                }
                message = "Backup authenticated. Review before replacing settings."
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = "Wrong password, damaged or unsupported backup. Existing settings unchanged." }
            finally { chars.fill(' '); busy = false }
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(enabled = !busy, onClick = { password = ""; onBack(restored) }) { Text("Back") }
            Text("Settings backup / restore", style = MaterialTheme.typography.headlineSmall)
            Text("Save provider settings before export. Stop active work before restoring. The file is password-encrypted and portable; keep the password safe.")
            Text("Includes providers, model IDs, role routes and limits. Does not include ChatGPT sign-in, chat/project history, execution receipts or host tokens.")
            OutlinedTextField(password, { password = it.take(256) }, enabled = !busy, singleLine = true,
                label = { Text("Backup password (at least 12 characters)") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Row { Checkbox(includeKeys, { includeKeys = it }, enabled = !busy)
                Text("Include API keys in encrypted export (optional; keep this file private)") }
            Button(enabled = !busy && pending == null && password.length >= 12, onClick = {
                busy = true
                try { export.launch("AgentSetu-settings.agsb") }
                catch (_: Exception) { busy = false; password = ""; message = "File picker unavailable." }
            }) { Text("Export encrypted backup") }
            OutlinedButton(enabled = !busy && pending == null && password.length >= 12, onClick = {
                busy = true
                try { importPicker.launch(arrayOf("*/*")) }
                catch (_: Exception) { busy = false; password = ""; message = "File picker unavailable." }
            }) { Text("Open encrypted backup") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            pending?.let { candidate ->
                Text("Review restore: ${candidate.profiles.size} profiles, ${candidate.keys.size} saved keys. This replaces all current provider settings and keys.")
                candidate.profiles.forEach { profile ->
                    Text(profile.kind.label + " · " + profile.model + (if (profile.kind.native) "" else " · " + profile.endpoint()))
                }
                Text("Imported keys require individual destination approval after restore. No requests are made during restore.")
                Button(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { store.save(candidate) }
                            restored = candidate; pending = null; message = "Settings restored. Sign in or add missing keys as needed."
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { message = "Restore failed; settings were not confirmed saved." }
                        finally { busy = false }
                    }
                }) { Text("Confirm replace settings") }
                OutlinedButton(enabled = !busy, onClick = { pending = null; message = "Restore cancelled." }) { Text("Cancel restore") }
            }
            if (message.isNotBlank()) Text(message)
        }
    }
}
