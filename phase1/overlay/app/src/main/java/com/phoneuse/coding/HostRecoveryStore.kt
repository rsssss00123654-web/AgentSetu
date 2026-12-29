package com.phoneuse.coding

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.security.SecretBox
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class HostRecoveryReceipt(val origin: String, val scope: HostScope, val jobId: String?) {
    fun validate() {
        require(validatedHostOrigin(origin).toString() == origin)
        scope.validate()
        require(jobId == null || jobId.matches(Regex("[a-f0-9-]{36}")))
    }

    fun matchesScope(origin: String, current: HostScope): Boolean = this.origin != origin || scope == current
}

/** Stores only the last verified scope and job identity, under the app's Keystore. */
internal class HostRecoveryStore(private val box: SecretBox, private val read: () -> String?,
    private val write: (String?) -> Boolean) {
    constructor(context: Context) : this(
        KeystoreSecretBox("agentsetu_host_recovery_v1"),
        { context.applicationContext.getSharedPreferences("agentsetu_host_recovery", Context.MODE_PRIVATE).getString("receipt", null) },
        { value -> context.applicationContext.getSharedPreferences("agentsetu_host_recovery", Context.MODE_PRIVATE)
            .edit().putString("receipt", value).commit() },
    )

    fun load(): HostRecoveryReceipt? = read()?.let { encrypted ->
        require(encrypted.length <= 4096)
        Json.decodeFromString(HostRecoveryReceipt.serializer(), checkNotNull(box.open(encrypted))).also { it.validate() }
    }

    fun save(receipt: HostRecoveryReceipt?) {
        receipt?.validate()
        val encrypted = receipt?.let { box.seal(Json.encodeToString(HostRecoveryReceipt.serializer(), it)) }
        require(encrypted == null || encrypted.length <= 4096)
        check(write(encrypted))
    }
}
