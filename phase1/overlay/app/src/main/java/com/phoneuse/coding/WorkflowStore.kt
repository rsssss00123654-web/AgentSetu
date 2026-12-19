package com.phoneuse.coding

import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** Single-workflow, versioned atomic snapshot. Corrupt state is never overwritten automatically. */
class WorkflowStore(private val directory: File) {
    private val data = File(directory, "workflow.json")
    private val lock = File(directory, "workflow.lock")
    private val historyData = File(directory, "project-history.json")
    private val json = Json { encodeDefaults = true }
    private fun <T> locked(block: () -> T): T = synchronized(processLock) {
        check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
        FileChannel.open(lock.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            channel.lock().use { block() }
        }
    }

    private fun read(): WorkflowSnapshot? {
        if (!data.exists()) return null
        check(data.length() <= 512_000) { "Workflow state too large" }
        return json.decodeFromString<WorkflowSnapshot>(data.readText()).also { it.validate() }
    }

    fun load(): WorkflowSnapshot? = locked { read() }

    fun create(scope: ProjectScope, runId: String, startedAtMillis: Long = System.currentTimeMillis()): WorkflowSnapshot = locked {
        val old = read()
        check(old == null || old.terminal) { "A workflow is already active" }
        if (old != null) archive(old)
        val next = WorkflowSnapshot(runId = runId, version = (old?.version ?: -1) + 1, scope = scope, startedAtMillis = startedAtMillis)
        write(next)
        next
    }

    fun transition(expected: WorkflowSnapshot, event: String, next: WorkflowSnapshot): WorkflowSnapshot = locked {
        val old = checkNotNull(read())
        check(old.runId == expected.runId && old.version == expected.version) { "Stale workflow transition" }
        check(!old.terminal) { "Terminal workflow is immutable" }
        check(next.runId == old.runId && next.scope == old.scope)
        val updated = next.copy(version = old.version + 1, events = (old.events + event).takeLast(500))
        write(updated)
        updated
    }

    /** Emergency stop is independent of the worker lock and bound to the displayed run ID. */
    fun stopCurrent(runId: String): WorkflowSnapshot = locked {
        val old = checkNotNull(read())
        check(old.runId == runId) { "Stale stop request" }
        if (old.terminal) return@locked old
        val stopped = old.copy(version = old.version + 1, phase = WorkflowPhase.STOPPED,
            resumePhase = null, approval = null, reason = "Stopped locally; in-flight result discarded",
            events = (old.events + "Emergency STOP (mock only)").takeLast(500))
        write(stopped)
        stopped
    }

    private fun archived(): List<ProjectHistoryEntry> {
        if (!historyData.exists()) return emptyList()
        check(historyData.length() <= 1_500_000)
        return json.decodeFromString<List<ProjectHistoryEntry>>(historyData.readText()).also {
            check(it.size <= 100 && it.map { row -> row.runId }.distinct().size == it.size)
            it.forEach { row -> row.validate() }
        }
    }

    private fun archive(old: WorkflowSnapshot) {
        check(old.terminal)
        val entry = ProjectHistoryEntry.from(old).also { it.validate() }
        val rows = (archived().filterNot { it.runId == old.runId } + entry).takeLast(100)
        var retained = rows
        val serializer = kotlinx.serialization.builtins.ListSerializer(ProjectHistoryEntry.serializer())
        while (true) {
            val encoded = json.encodeToString(serializer, retained)
            if (encoded.toByteArray(Charsets.UTF_8).size <= 1_500_000) {
                atomicWrite(historyData, encoded)
                break
            }
            check(retained.size > 1)
            retained = retained.drop(1)
        }
    }

    fun history(): List<ProjectHistoryEntry> = locked {
        val current = read()?.let { ProjectHistoryEntry.from(it) }
        (archived().filterNot { it.runId == current?.runId } + listOfNotNull(current)).reversed()
    }

    private fun write(next: WorkflowSnapshot) {
        next.validate()
        atomicWrite(data, json.encodeToString(WorkflowSnapshot.serializer(), next))
    }

    private fun atomicWrite(target: File, text: String) {
        val tmp = File.createTempFile("workflow-", ".tmp", directory)
        try {
            FileOutputStream(tmp).use {
                it.write(text.toByteArray(Charsets.UTF_8))
                it.fd.sync()
            }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }
    private companion object { val processLock = Any() }
}
