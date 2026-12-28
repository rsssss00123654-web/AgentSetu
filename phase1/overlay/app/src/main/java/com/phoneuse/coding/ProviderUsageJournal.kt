package com.phoneuse.coding

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.UUID

@Serializable
internal data class UsageEntry(val ticket: String, val run: String, val profile: String,
                               val maxCalls: Int, val maxTokens: Long,
                               val state: String = "PENDING", val tokens: Long? = null)
internal data class UsageBatch(val run: String, val tickets: List<String>)

/** Durable per-profile usage/reservation ledger. Pending or unknown cannot silently be retried after process death. */
internal class ProviderUsageJournal(private val directory: File) {
    private val json = Json { encodeDefaults = true }
    private val data = File(directory, "usage.json")
    private fun <T> locked(block: () -> T): T = synchronized(processLock) {
        check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
        FileChannel.open(File(directory, "usage.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { ch ->
            ch.lock().use { block() }
        }
    }
    private fun read(): List<UsageEntry> {
        if (!data.exists()) return emptyList()
        check(data.length() <= 512_000)
        return json.decodeFromString<List<UsageEntry>>(data.readText()).also { rows ->
            check(rows.size <= 1000 && rows.map { it.ticket }.distinct().size == rows.size)
            rows.forEach {
                check(valid(it.run) && valid(it.profile) && valid(it.ticket) && it.state in STATES)
                check(it.maxCalls in 1..40 && it.maxTokens in 1..1_000_000)
                check(it.tokens == null || (it.tokens in 0..4_294_967_294L && it.state == "SUCCESS"))
            }
        }
    }
    private fun write(rows: List<UsageEntry>) {
        check(rows.size <= 1000)
        val tmp = File.createTempFile("usage-", ".tmp", directory)
        try {
            FileOutputStream(tmp).use {
                it.write(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(UsageEntry.serializer()), rows).toByteArray())
                it.fd.sync()
            }
            Files.move(tmp.toPath(), data.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { tmp.delete() }
    }
    fun reserve(run: String, profiles: List<String>, maxCalls: Int, maxTokens: Long): UsageBatch? = locked {
        require(valid(run) && profiles.isNotEmpty() && profiles.size <= 4 && profiles.distinct() == profiles && profiles.all { valid(it) })
        require(maxCalls in 1..40 && maxTokens in 1..1_000_000)
        val all = read()
        val rows = all.filter { it.run == run }
        if (rows.any { it.maxCalls != maxCalls || it.maxTokens != maxTokens }) return@locked null
        if (all.any { it.profile in profiles &&
                (it.state in setOf("PENDING", "UNKNOWN") || (it.state == "SUCCESS" && it.tokens == null)) }) {
            return@locked null
        }
        if (rows.any { it.state in setOf("PENDING", "UNKNOWN", "LIMIT_REACHED") || (it.state == "SUCCESS" && it.tokens == null) } ||
            rows.size + profiles.size > maxCalls || rows.sumOf { it.tokens ?: 0L } >= maxTokens || all.size + profiles.size > 1000)
            return@locked null
        val add = profiles.map { UsageEntry(UUID.randomUUID().toString(), run, it, maxCalls, maxTokens) }
        write(all + add)
        UsageBatch(run, add.map { it.ticket })
    }
    fun finish(batch: UsageBatch, attempts: List<ProviderAttempt<*>>) = locked {
        require(batch.tickets.isNotEmpty() && batch.tickets.distinct() == batch.tickets && attempts.size == batch.tickets.size)
        val all = read()
        val changes = batch.tickets.zip(attempts).associate { (ticket, attempt) ->
            val old = all.single { it.ticket == ticket }
            check(old.run == batch.run && old.profile == attempt.profileId && old.state == "PENDING")
            require(attempt.state.name in STATES && attempt.state.name != "PENDING")
            val usage = attempt.usage
            require(usage == null || (attempt.state == ProviderAttemptState.SUCCESS && usage.inputTokens >= 0 && usage.outputTokens >= 0))
            ticket to old.copy(state = attempt.state.name, tokens = usage?.let { it.inputTokens.toLong() + it.outputTokens.toLong() })
        }
        write(all.map { changes[it.ticket] ?: it })
    }
    fun summary(run: String? = null): Map<String, ProviderUsageSummary> = locked {
        read().filter { run == null || it.run == run }.groupBy { it.profile }.mapValues { (_, rows) ->
            ProviderUsageSummary(rows.size, rows.sumOf { it.tokens ?: 0L },
                rows.any { it.state in setOf("PENDING", "UNKNOWN") || (it.state == "SUCCESS" && it.tokens == null) },
                rows.any { it.state == "LIMIT_REACHED" })
        }
    }
    private companion object {
        val processLock = Any()
        val STATES = setOf("PENDING", "SUCCESS", "UNAVAILABLE", "REJECTED", "UNKNOWN", "LIMIT_REACHED")
        fun valid(value: String) = value.matches(Regex("[A-Za-z0-9_-]{1,100}"))
    }
}
