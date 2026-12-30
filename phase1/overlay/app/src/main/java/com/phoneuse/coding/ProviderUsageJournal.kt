package com.phoneuse.coding

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.UUID

@Serializable
internal data class UsageEntry(val ticket: String, val run: String, val profile: String,
                               val maxCalls: Int, val maxTokens: Long,
                               val state: String = "PENDING", val tokens: Long? = null,
                               val recordedAt: Long? = null, val providerScope: String? = null,
                               val usageSource: String? = null, val cachedInputTokens: Long? = null,
                               val wireUsage: ProviderWireUsage? = null,
                               val ownerEvidenceSha256: String? = null)
internal data class UsageBatch(val run: String, val tickets: List<String>)

/** Durable per-profile usage/reservation ledger. Pending or unknown cannot silently be retried after process death. */
internal class ProviderUsageJournal(
    private val directory: File,
    private val legacyDirectories: List<File> = emptyList(),
    private val sharedLiveLedger: Boolean = false,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { encodeDefaults = true }
    private val data = File(directory, "usage.json")
    private val clockFile = File(directory, "usage.clock")
    private fun <T> locked(block: () -> T): T = synchronized(processLock) {
        check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
        FileChannel.open(File(directory, "usage.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { ch ->
            ch.lock().use {
                if (sharedLiveLedger) initializeLiveLedger()
                block()
            }
        }
    }
    private fun initializeLiveLedger() {
        val path = directory.canonicalFile
        if (path in liveOwners) return
        val owner = FileChannel.open(File(path, "owner.lock").toPath(),
            StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        try {
            checkNotNull(owner.tryLock()) { "Usage ledger already has an active owner" }
            val existing = if (data.exists()) read() else legacyDirectories.flatMap { read(File(it, "usage.json")) }
            val now = clock()
            write(existing.map {
                it.copy(
                    state = if (it.state == "PENDING") "UNKNOWN" else it.state,
                    recordedAt = it.recordedAt ?: now,
                )
            })
            liveOwners[path] = owner
        } catch (failure: Throwable) {
            owner.close()
            throw failure
        }
    }

    private fun retainedRows(rows: List<UsageEntry>, now: Long): List<UsageEntry> {
        val cutoff = now - RETENTION_DAYS * DAY_MS
        val retainedRuns = rows.filter {
            it.recordedAt == null || it.recordedAt >= cutoff || it.state == "PENDING" || canReconcile(it)
        }.mapTo(mutableSetOf()) { it.run }
        return rows.filter { it.run in retainedRuns }
    }

    private fun read(data: File = this.data): List<UsageEntry> {
        if (!data.exists()) return emptyList()
        check(data.length() <= MAX_BYTES)
        return json.decodeFromString<List<UsageEntry>>(data.readText()).also { rows ->
            check(rows.size <= MAX_ROWS && rows.map { it.ticket }.distinct().size == rows.size)
            rows.forEach {
                check(valid(it.run) && valid(it.profile) && valid(it.ticket) && it.state in STATES)
                check(it.maxCalls in 1..40 && it.maxTokens in 1..1_000_000)
                check(it.tokens == null || (it.tokens in 0..4_294_967_294L && it.state == "SUCCESS"))
                check(it.cachedInputTokens == null || (it.tokens != null && it.cachedInputTokens in 0..it.tokens))
                it.wireUsage?.validate()
                check(it.recordedAt == null || it.recordedAt >= 0)
                check(it.providerScope == null || it.providerScope.matches(SCOPE))
                check(it.usageSource == null || (it.tokens != null &&
                    it.usageSource in setOf("PROVIDER_RESPONSE", "OWNER_ENTERED")))
                check(it.ownerEvidenceSha256 == null || (it.usageSource == "OWNER_ENTERED" &&
                    it.ownerEvidenceSha256.matches(Regex("[a-f0-9]{64}"))))
            }
        }
    }
    private fun write(rows: List<UsageEntry>) {
        check(rows.size <= MAX_ROWS && rows.map { it.ticket }.distinct().size == rows.size)
        val bytes = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(UsageEntry.serializer()), rows).toByteArray()
        check(bytes.size <= MAX_BYTES)
        atomicWrite(data, "usage.pending", bytes)
    }
    private fun atomicWrite(destination: File, staging: String, bytes: ByteArray) {
        // One bounded staging slot per record; never replay crash-stale bytes.
        val tmp = File(directory, staging).toPath()
        Files.deleteIfExists(tmp)
        try {
            FileChannel.open(tmp, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { ch ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) ch.write(buffer)
                ch.force(true)
            }
            Files.move(tmp, destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { Files.deleteIfExists(tmp) }
    }
    private fun storedClockFloor(rows: List<UsageEntry>): Long {
        // Existing installations without a watermark migrate using the newest
        // retained record. Once present, a malformed watermark blocks sends.
        val rowFloor = rows.maxOfOrNull { it.recordedAt ?: 0L } ?: 0L
        if (!clockFile.exists()) return rowFloor
        check(clockFile.isFile && clockFile.length() in 1L..20L)
        val recorded = clockFile.readText()
        check(recorded.matches(Regex("[0-9]{1,19}\\n")))
        return maxOf(rowFloor, recorded.trim().toLong())
    }
    fun reserve(run: String, profiles: List<String>, maxCalls: Int, maxTokens: Long,
                scopes: Map<String, String> = emptyMap()): UsageBatch? = locked {
        require(valid(run) && profiles.isNotEmpty() && profiles.size <= 4 && profiles.distinct() == profiles && profiles.all { valid(it) })
        require(maxCalls in 1..40 && maxTokens in 1..1_000_000)
        require(scopes.isEmpty() || (profiles.all { it in scopes } && scopes.values.all { it.matches(SCOPE) }))
        val now = clock()
        val existing = read()
        require(now >= 0)
        if (sharedLiveLedger && now < storedClockFloor(existing)) return@locked null
        val all = if (sharedLiveLedger) retainedRows(existing, now) else existing
        val rows = all.filter { it.run == run }
        if (sharedLiveLedger) {
            val startOfDay = now - Math.floorMod(now, DAY_MS)
            val today = all.filter { (it.recordedAt ?: now) >= startOfDay }
            if (today.size + profiles.size > DAILY_ATTEMPTS ||
                today.sumOf { it.tokens ?: 0L } >= DAILY_OBSERVED_TOKENS) return@locked null
        }
        if (rows.any { it.maxCalls != maxCalls || it.maxTokens != maxTokens }) return@locked null
        val requestedScopes = profiles.mapNotNull(scopes::get).toSet()
        if (all.any { entry ->
                val existingScope = entry.providerScope ?: scopes[entry.profile]
                val sameScope = entry.profile in profiles || (requestedScopes.isNotEmpty() &&
                    (existingScope == null || existingScope in requestedScopes))
                sameScope && (entry.state == "PENDING" || canReconcile(entry) ||
                    (sharedLiveLedger && entry.state == "LIMIT_REACHED" &&
                        (entry.recordedAt ?: now) >= now - Math.floorMod(now, DAY_MS)))
            }) {
            return@locked null
        }
        if (rows.any { it.state in setOf("PENDING", "UNKNOWN", "LIMIT_REACHED") || (it.state == "SUCCESS" && it.tokens == null) } ||
            rows.size + profiles.size > maxCalls || rows.sumOf { it.tokens ?: 0L } >= maxTokens || all.size + profiles.size > MAX_ROWS)
            return@locked null
        val add = profiles.map { UsageEntry(UUID.randomUUID().toString(), run, it, maxCalls, maxTokens,
            recordedAt = now, providerScope = scopes[it]) }
        // Advance the watermark before any retention pruning. If a crash
        // leaves only the watermark, admission stays conservative.
        if (sharedLiveLedger) atomicWrite(clockFile, "usage-clock.pending", "$now\n".toByteArray())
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
            require(usage == null || (attempt.state == ProviderAttemptState.SUCCESS && usage.inputTokens >= 0 && usage.outputTokens >= 0 && usage.cachedTokens in 0..usage.inputTokens))
            attempt.wireUsage?.validate()
            ticket to old.copy(state = attempt.state.name, tokens = usage?.let { it.inputTokens.toLong() + it.outputTokens.toLong() },
                usageSource = if (usage != null) "PROVIDER_RESPONSE" else null,
                cachedInputTokens = usage?.cachedTokens?.toLong(), wireUsage = attempt.wireUsage)
        }
        write(all.map { changes[it.ticket] ?: it })
    }
    /** Terminalize a reserved batch after interruption without assuming delivery or refunding it. */
    fun markUnknown(batch: UsageBatch) = locked {
        require(batch.tickets.isNotEmpty() && batch.tickets.distinct() == batch.tickets)
        val rows = read()
        val tickets = batch.tickets.toSet()
        require(rows.count { it.ticket in tickets } == tickets.size)
        check(rows.filter { it.ticket in tickets }.all { it.run == batch.run && it.state == "PENDING" })
        write(rows.map { if (it.ticket in tickets) it.copy(state = "UNKNOWN") else it })
    }

    private fun canReconcile(entry: UsageEntry): Boolean =
        entry.state == "UNKNOWN" || (entry.state == "SUCCESS" && entry.tokens == null)

    fun unresolvedUsage(): List<UsageEntry> = locked { read().filter(::canReconcile) }

    fun reconcile(ticket: String, verifiedTokens: Long, evidenceSha256: String? = null) = locked {
        require(evidenceSha256 == null || evidenceSha256.matches(Regex("[a-f0-9]{64}")))
        require(verifiedTokens in 0..4_294_967_294L)
        val rows = read()
        val entry = rows.single { it.ticket == ticket }
        check(canReconcile(entry))
        // In live mode require a distinct owner-retained, attempt-specific record.
        // A hash establishes identity only, not provider authenticity or billing truth.
        require(!sharedLiveLedger || evidenceSha256 != null) { "Attempt-specific billing evidence required" }
        require(evidenceSha256 == null || rows.none { it.ownerEvidenceSha256 == evidenceSha256 }) {
            "Billing record digest already associated with another attempt"
        }
        write(rows.map {
            if (it.ticket == ticket) it.copy(state = "SUCCESS", tokens = verifiedTokens, usageSource = "OWNER_ENTERED", ownerEvidenceSha256 = evidenceSha256) else it
        })
    }

    fun summary(run: String? = null): Map<String, ProviderUsageSummary> = locked {
        read().filter { run == null || it.run == run }.groupBy { it.profile }.mapValues { (_, rows) ->
            ProviderUsageSummary(rows.size, rows.sumOf { it.tokens ?: 0L },
                rows.any { it.state in setOf("PENDING", "UNKNOWN") || (it.state == "SUCCESS" && it.tokens == null) },
                rows.any { it.state == "LIMIT_REACHED" },
                ownerEnteredTokens = rows.filter { it.usageSource == "OWNER_ENTERED" }.sumOf { it.tokens ?: 0L },
                legacyUnattributedTokens = rows.filter { it.usageSource == null }.sumOf { it.tokens ?: 0L },
                ownerEnteredAttempts = rows.count { it.usageSource == "OWNER_ENTERED" },
                cachedInputTokens = rows.sumOf { it.cachedInputTokens ?: 0L },
                httpGenerationAttempts = rows.sumOf { it.wireUsage?.generation ?: 0 },
                httpAncillaryAttempts = rows.sumOf { it.wireUsage?.ancillary ?: 0 },
                httpUnclassifiedAttempts = rows.sumOf { it.wireUsage?.unclassified ?: 0 },
                transportUnknownAttempts = rows.count { it.wireUsage == null })
        }
    }
    companion object {
        private const val MAX_ROWS = 6000
        private const val MAX_BYTES = 3_072_000
        private const val DAY_MS = 86_400_000L
        private const val RETENTION_DAYS = 30L
        internal const val DAILY_ATTEMPTS = 100
        internal const val DAILY_OBSERVED_TOKENS = 1_000_000L
        private val liveOwners = mutableMapOf<File, FileChannel>()

        fun live(filesDir: File, clock: () -> Long = System::currentTimeMillis): ProviderUsageJournal = ProviderUsageJournal(
            File(filesDir, "agentsetu-live-usage"),
            listOf("agentsetu-mobile-agent-usage", "agentsetu-relay-provider-usage",
                "agentsetu-provider-health", "agentsetu-direct-advisory-usage",
                "agentsetu-real-chat-usage").map { File(filesDir, it) },
            sharedLiveLedger = true,
            clock = clock,
        )


        private val processLock = Any()
        private val SCOPE = Regex("[a-f0-9]{64}")
        private val STATES = setOf("PENDING", "SUCCESS", "UNAVAILABLE", "REJECTED", "UNKNOWN", "LIMIT_REACHED")
        private fun valid(value: String) = value.matches(Regex("[A-Za-z0-9_-]{1,100}"))
    }
}

/** Capture the billing destination so copying or deleting a model profile cannot erase an unresolved attempt. */
internal fun ProviderSettings.usageScopes(): Map<String, String> = profiles.associate { profile ->
    val destination = if (profile.kind.native) profile.kind.name else profile.endpoint().toHttpUrl().let {
        "${it.scheme}://${it.host}:${it.port}"
    }
    profile.id to HostProofProtocol.sha256(destination.toByteArray())
}
