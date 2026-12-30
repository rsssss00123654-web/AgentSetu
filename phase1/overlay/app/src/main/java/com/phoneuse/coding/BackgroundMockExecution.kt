package com.phoneuse.coding

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Prepared but not scheduled by the launcher; requires reviewed WorkManager/manifest/device activation. */
internal fun supportsBackgroundMock(packageName: String): Boolean =
    packageName == "io.github.rsssss00123654_web.agentsetu.mobiletest"

internal object BackgroundMockExecution {
    fun enqueue(context: Context, snapshot: WorkflowSnapshot, deviceVerified: Boolean = false) {
        check(deviceVerified && supportsBackgroundMock(context.packageName)) { "Background activation not authorized" }
        snapshot.validate()
        require(!snapshot.terminal && snapshot.phase in setOf(WorkflowPhase.READY, WorkflowPhase.RUNNING, WorkflowPhase.REVIEWING))
        val request = OneTimeWorkRequestBuilder<BackgroundMockWorker>()
            .setInputData(Data.Builder().putString("run_id", snapshot.runId).putLong("version", snapshot.version).putBoolean("approved", true).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork("agentsetu-mock-workflow", ExistingWorkPolicy.KEEP, request)
    }
}

/** Only works on the exact captured local mock run. No provider, shell, approval automation or retry. */
class BackgroundMockWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!supportsBackgroundMock(applicationContext.packageName) || !inputData.getBoolean("approved", false)) return Result.failure()
        val runId = inputData.getString("run_id") ?: return Result.failure()
        val version = inputData.getLong("version", -1)
        val core = CodingOrchestrator(WorkflowStore(File(applicationContext.filesDir, "agentsetu-workflow")))
        try {
            val initial = withContext(Dispatchers.IO) { core.snapshot() } ?: return Result.failure()
            if (initial.runId != runId || initial.version != version) return Result.failure()
            val next = AutoMockRunner(CoroutineWorkflowController(core)).run(initial) {
                MockNotifications.show(applicationContext, it.phase, verified = true)
            }
            return if (next.runId == runId) Result.success() else Result.failure()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { return Result.failure() }
    }
}

/** Fixed-text progress notification; no action buttons, raw model text, repo name or sensitive goal. */
internal object MockNotifications {
    // The offline variant intentionally lacks POST_NOTIFICATIONS. Only the separate
    // mobile-test identity reaches notify(), after the explicit runtime permission check.
    @SuppressLint("NotificationPermission")
    fun show(context: Context, phase: WorkflowPhase, verified: Boolean = false): Boolean {
        if (!verified || !supportsBackgroundMock(context.packageName)) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        val channel = "agentsetu_mock_progress"
        return try {
            manager.createNotificationChannel(NotificationChannel(channel, "AgentSetu simulation", NotificationManager.IMPORTANCE_LOW))
            val message = when (phase) {
                WorkflowPhase.AWAITING_APPROVAL -> "Simulation waiting for approval"
                WorkflowPhase.PAUSED -> "Simulation paused"
                WorkflowPhase.COMPLETED -> "Simulation completed"
                WorkflowPhase.STOPPED -> "Simulation stopped"
                WorkflowPhase.FAILED -> "Simulation blocked"
                else -> "Simulation in progress"
            }
            val notification = Notification.Builder(context, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("AgentSetu")
                .setContentText(message).setVisibility(Notification.VISIBILITY_PRIVATE).build()
            manager.notify(4201, notification)
            true
        } catch (_: SecurityException) { false }
    }
}
