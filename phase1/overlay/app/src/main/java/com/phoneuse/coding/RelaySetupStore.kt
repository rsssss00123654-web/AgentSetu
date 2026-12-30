package com.phoneuse.coding

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.security.SecretBox
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Owner-saved, encrypted route hints only. No goal, conversation URL, anchor, patch-sharing or execution consent. */
@Serializable
internal data class RelaySetup(val repository: String, val branch: String, val apiPlanning: Boolean, val termux: Boolean) {
    fun validate() {
        require(repository.length <= 150 && repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) &&
            repository.split('/').none { it in setOf(".", "..") })
        require(branch.matches(Regex("feat/[A-Za-z0-9][A-Za-z0-9_.-]{0,79}")) && !branch.contains(".."))
    }
}

internal class RelaySetupStore(private val box: SecretBox, private val read: () -> String?, private val write: (String?) -> Boolean) {
    constructor(context: Context) : this(
        KeystoreSecretBox("agentsetu_relay_setup_v1"),
        { context.applicationContext.getSharedPreferences("agentsetu_relay_setup", Context.MODE_PRIVATE).getString("setup", null) },
        { value -> context.applicationContext.getSharedPreferences("agentsetu_relay_setup", Context.MODE_PRIVATE)
            .edit().putString("setup", value).commit() },
    )

    fun load(): RelaySetup? = read()?.let {
        require(it.length <= 4096)
        Json.decodeFromString(RelaySetup.serializer(), checkNotNull(box.open(it))).also(RelaySetup::validate)
    }

    fun save(setup: RelaySetup?) {
        setup?.validate()
        val encrypted = setup?.let { box.seal(Json.encodeToString(RelaySetup.serializer(), it)) }
        require(encrypted == null || encrypted.length <= 4096)
        check(write(encrypted))
    }
}
