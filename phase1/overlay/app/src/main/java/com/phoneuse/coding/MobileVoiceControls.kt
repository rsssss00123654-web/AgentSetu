package com.phoneuse.coding

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.phoneuse.R
import java.util.Locale

internal enum class VoiceInputMode { DICTATION, STOP }

internal sealed interface MobileVoiceResult {
    data class Goal(val text: String) : MobileVoiceResult
    data object Stop : MobileVoiceResult
    data object Unrecognized : MobileVoiceResult
}

internal fun interpretMobileVoice(mode: VoiceInputMode?, transcript: String?, maxGoal: Int): MobileVoiceResult {
    val text = transcript?.trim()?.takeIf { it.isNotEmpty() } ?: return MobileVoiceResult.Unrecognized
    return when (mode) {
        VoiceInputMode.DICTATION -> MobileVoiceResult.Goal(text.take(maxGoal))
        VoiceInputMode.STOP -> {
            val command = text.trimEnd('.', '!', '।').lowercase(Locale.ROOT)
            if (command in setOf("stop", "stop agentsetu", "रुको", "रुक जाओ", "बंद करो", "स्टॉप")) {
                MobileVoiceResult.Stop
            } else MobileVoiceResult.Unrecognized
        }
        null -> MobileVoiceResult.Unrecognized
    }
}

@Composable
internal fun MobileVoiceControls(maxGoal: Int, onGoal: (String) -> Unit, onStop: () -> Unit, onStatus: (String) -> Unit) {
    val defaultHindi = LocalConfiguration.current.locales[0].language == "hi"
    var hindi by rememberSaveable { mutableStateOf(defaultHindi) }
    var mode by rememberSaveable { mutableStateOf<String?>(null) }
    val unrecognized = stringResource(R.string.agentsetu_voice_unrecognized)
    val unavailable = stringResource(R.string.agentsetu_voice_unavailable)
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val requested = mode?.let { VoiceInputMode.valueOf(it) }
        mode = null
        if (result.resultCode == Activity.RESULT_OK && requested != null) {
            val transcript = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            when (val outcome = interpretMobileVoice(requested, transcript, maxGoal)) {
                is MobileVoiceResult.Goal -> onGoal(outcome.text)
                MobileVoiceResult.Stop -> onStop()
                MobileVoiceResult.Unrecognized -> onStatus(unrecognized)
            }
        }
    }
    fun launch(requested: VoiceInputMode) {
        mode = requested.name
        try {
            speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (hindi) "hi-IN" else "en-US")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true))
        } catch (_: RuntimeException) {
            mode = null
            onStatus(unavailable)
        }
    }
    Text(stringResource(R.string.agentsetu_voice_disclosure))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !hindi, onClick = { hindi = false }, label = { Text("English") })
        FilterChip(selected = hindi, onClick = { hindi = true }, label = { Text("हिन्दी") })
    }
    OutlinedButton(enabled = mode == null, onClick = { launch(VoiceInputMode.DICTATION) }) {
        Text(stringResource(R.string.agentsetu_voice_dictate))
    }
    OutlinedButton(enabled = mode == null, onClick = { launch(VoiceInputMode.STOP) }) {
        Text(stringResource(R.string.agentsetu_voice_stop))
    }
}
