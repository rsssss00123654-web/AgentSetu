package com.phoneuse.coding

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Process

/** Android-reported storage for this app only; data and cache are separate reported values,
 * not added together. No package enumeration or usage-access permission is requested. */
internal data class AppStorageEvidence(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long) {
    init { require(appBytes >= 0 && dataBytes >= 0 && cacheBytes >= 0) }
}

internal fun ownAppStorage(context: Context): AppStorageEvidence? = runCatching {
    val manager = checkNotNull(context.getSystemService(StorageStatsManager::class.java))
    val stats = manager.queryStatsForPackage(context.applicationInfo.storageUuid, context.packageName, Process.myUserHandle())
    AppStorageEvidence(stats.appBytes, stats.dataBytes, stats.cacheBytes)
}.getOrNull()
