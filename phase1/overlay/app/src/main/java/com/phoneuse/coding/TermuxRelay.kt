package com.phoneuse.coding

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Fixed owner-installed wrapper only. No arbitrary command or cwd from model output. */
internal object TermuxRelay {
    const val PERMISSION = "com.termux.permission.RUN_COMMAND"
    private const val PACKAGE = "com.termux"
    private val service = ComponentName(PACKAGE, "com.termux.app.RunCommandService")
    private const val BASE = "/data/data/com.termux/files"
    private val awaiting = ConcurrentHashMap<String, CompletableDeferred<String>>()

    fun serviceAvailable(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getServiceInfo(service, 0)
        info.enabled && info.exported && info.applicationInfo.enabled && info.permission == PERMISSION &&
            context.packageManager.getPermissionInfo(PERMISSION, 0).packageName == PACKAGE
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    internal suspend fun execute(context: Context, config: RelayConfig, request: RelayRequest): String {
        check(request.role == RelayRole.DEVELOPER && config.developer == null)
        check(NativePermissionRouter.blocked(NativeRoute.TERMUX_RELAY,
            NativePermissionState(MobileAgentService.instance != null,
                context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED,
                serviceAvailable(context))) == null)
        require(request.prompt.length <= 3500)
        val id = UUID.randomUUID().toString()
        val result = CompletableDeferred<String>()
        check(awaiting.putIfAbsent(id,result) == null)
        val callback = Intent(context, TermuxRelayResultReceiver::class.java)
            .setAction("com.phoneuse.coding.TERMUX_RELAY_RESULT")
            .setData(Uri.parse("agentsetu-relay://result/$id"))
        val pending = PendingIntent.getBroadcast(context, 0, callback, PendingIntent.FLAG_ONE_SHOT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
        try {
            val command = Intent("com.termux.RUN_COMMAND").setComponent(service)
                .putExtra("com.termux.RUN_COMMAND_PATH", "$BASE/usr/bin/python")
                .putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("$BASE/home/.agentsetu/relay.py",
                    config.repository,config.branch,request.run,request.nonce,request.task.toString(),
                    request.attempt.toString(),request.prompt))
                .putExtra("com.termux.RUN_COMMAND_WORKDIR","$BASE/home")
                .putExtra("com.termux.RUN_COMMAND_BACKGROUND",true)
                .putExtra("com.termux.RUN_COMMAND_PENDING_INTENT",pending)
            checkNotNull(context.startService(command))
            // STOP only cancels our wait. Owner wrapper enforces its independent deadline.
            return withTimeout(240_000) { result.await() }
        } finally { awaiting.remove(id); pending.cancel() }
    }

    internal fun receive(intent: Intent) {
        if (intent.action != "com.phoneuse.coding.TERMUX_RELAY_RESULT" ||
            intent.data?.scheme != "agentsetu-relay" || intent.data?.host != "result") return
        val id = intent.data?.lastPathSegment ?: return
        val deferred = awaiting.remove(id) ?: return
        try {
            val b = checkNotNull(intent.getBundleExtra("result"))
            check(b.containsKey("err") && b.getInt("err") == Activity.RESULT_OK)
            check(b.containsKey("exitCode") && b.getInt("exitCode") == 0)
            val text = checkNotNull(b.getString("stdout")).trim()
            val length = b.getString("stdout_original_length")?.toIntOrNull()
            check(length != null && (length == b.getString("stdout")?.length ||
                length == b.getString("stdout")?.toByteArray()?.size))
            check(text.length <= 2000)
            deferred.complete(text)
        } catch (_: Exception) { deferred.completeExceptionally(IllegalStateException("Termux result missing, failed or truncated")) }
    }
}
class TermuxRelayResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { TermuxRelay.receive(intent) }
}
