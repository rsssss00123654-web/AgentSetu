package com.phoneuse.coding

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.security.SecretBox
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
internal data class MobileChatTurn(val profileId: String, val prompt: String, val answer: String) {
    fun validate() {
        require(profileId.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        require(prompt.isNotBlank() && prompt.length <= 4000 && answer.isNotBlank() && answer.length <= 8000)
    }
}

/** Encrypted, local-only completed real exchanges. Never store credentials or partial network output. */
internal class MobileChatHistory(private val box: SecretBox, private val read: () -> String?, private val write: (String) -> Boolean) {
    constructor(context: Context) : this(
        KeystoreSecretBox("agentsetu_mobile_chat_v1"),
        { context.getSharedPreferences("agentsetu_mobile_chat", Context.MODE_PRIVATE).getString("encrypted", null) },
        { context.getSharedPreferences("agentsetu_mobile_chat", Context.MODE_PRIVATE).edit().putString("encrypted", it).commit() }
    )
    private val codec = ListSerializer(MobileChatTurn.serializer())
    @Synchronized fun load(): List<MobileChatTurn> {
        val envelope = read() ?: return emptyList()
        require(envelope.length <= 2_000_000)
        return Json.decodeFromString(codec, checkNotNull(box.open(envelope))).also {
            require(it.size <= 30); it.forEach(MobileChatTurn::validate)
        }
    }
    @Synchronized fun append(turn: MobileChatTurn): List<MobileChatTurn> {
        turn.validate()
        return (load() + turn).takeLast(30).also(::save)
    }
    @Synchronized fun clear() = save(emptyList())
    private fun save(turns: List<MobileChatTurn>) {
        val envelope = box.seal(Json.encodeToString(codec, turns))
        require(envelope.length <= 2_000_000)
        check(write(envelope))
    }
}
