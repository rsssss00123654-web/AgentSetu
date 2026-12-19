package com.phoneuse.coding

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.*
import kotlin.coroutines.resume

/** Separate narrow session; deliberately does not initialize upstream's unrestricted AppGraph or debug receivers. */
class MobileAgentService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var watchdog: Job? = null
    private var session: Session? = null
    private var overlay: LinearLayout? = null
    private var buffer: String? = null
    private var pending: Pair<PhoneView, PhoneStep>? = null
    private var previous = "none"
    private var paused = false
    private var calls = 0
    private var deadline = 0L

    internal data class Session(val apps: Set<String>, val goal: String, val ask: suspend (String) -> String)
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* no background event collection */ }
    override fun onInterrupt() { stop() }
    override fun onUnbind(intent: Intent?): Boolean { stop(); if (instance === this) instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { stop(); scope.cancel(); if (instance === this) instance = null; super.onDestroy() }

    internal fun start(s: Session, first: String): Boolean {
        if (job?.isCompleted == false || session != null || first !in s.apps || s.apps.size !in 1..3 ||
            s.apps.any { !MobileAgentPolicy.permittedPackage(it) || it == packageName } ||
            s.goal.length !in 1..MobileAgentPolicy.MAX_GOAL || MobileAgentPolicy.sensitive(s.goal)) return false
        session = s; deadline = SystemClock.elapsedRealtime() + 5 * 60_000; calls = 0
        return try {
            render("Open the intended conversation/workspace yourself, then ask AI. Every action requires approval.")
            check(open(first))
            watchdog = scope.launch {
                while (isActive) { delay(500); if (!live()) { stop(); break } }
            }
            true
        } catch (_: Exception) { stop(); false }
    }

    private fun live(): Boolean = session != null && SystemClock.elapsedRealtime() < deadline &&
        getSystemService(PowerManager::class.java)?.isInteractive == true &&
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false &&
        overlay?.isAttachedToWindow == true && overlay?.isShown == true

    private fun open(pkg: String): Boolean {
        if (pkg !in (session?.apps ?: emptySet())) return false
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    // Ask Android whether this display is capturable. Discard pixels immediately; no capture is saved or sent.
    private suspend fun captureAllowed(): Boolean = withTimeoutOrNull(2500) {
        suspendCancellableCoroutine { c ->
            try {
                takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        result.hardwareBuffer.close()
                        if (c.isActive) c.resume(true)
                    }
                    override fun onFailure(errorCode: Int) { if (c.isActive) c.resume(false) }
                })
            } catch (_: Exception) { if (c.isActive) c.resume(false) }
        }
    } ?: false

    private fun activeRoot(): AccessibilityNodeInfo {
        val root = checkNotNull(rootInActiveWindow)
        check(checkNotNull(root.packageName).toString() in checkNotNull(session).apps)
        return root
    }

    private fun read(): PhoneView {
        check(live())
        val root = activeRoot()
        val pkg = checkNotNull(root.packageName).toString()
        val nodes = mutableListOf<PhoneNode>()
        var visited = 0
        fun walk(n: AccessibilityNodeInfo, path: List<Int>) {
            check(++visited <= 200 && path.size <= 30)
            if (!n.isVisibleToUser) return
            check(!n.isPassword && n.packageName?.toString() == pkg)
            val label = listOfNotNull(n.text?.toString(), n.contentDescription?.toString()).distinct().joinToString(" · ")
            check(label.length <= MobileAgentPolicy.MAX_TEXT && !MobileAgentPolicy.sensitive(label))
            val rect = Rect(); n.getBoundsInScreen(rect)
            if (label.isNotBlank() || n.isEditable || n.isScrollable)
                nodes.add(PhoneNode(path, label, n.isClickable, n.isEditable, n.isScrollable, rect.flattenToString()))
            for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it, path + i) }
        }
        walk(root, emptyList())
        check(nodes.isNotEmpty())
        return PhoneView(pkg, root.windowId, nodes)
    }

    private fun render(status: String, proposal: String? = null) {
        val wm = checkNotNull(getSystemService(WindowManager::class.java))
        val panel = overlay ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 8, 12, 8); setBackgroundColor(0xFFF8F5FC.toInt())
            wm.addView(this, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.BOTTOM })
            overlay = this
        }
        panel.removeAllViews()
        panel.addView(TextView(this).apply { text = "AgentSetu · $calls / ${MobileAgentPolicy.MAX_STEPS}  $status"; setTextColor(0xFF191919.toInt()) })
        if (proposal != null) panel.addView(ScrollView(this).apply {
            addView(TextView(this@MobileAgentService).apply { text = proposal; setTextColor(0xFF191919.toInt()) })
        }, LinearLayout.LayoutParams(-1, (120 * resources.displayMetrics.density).toInt()))
        fun button(label: String, action: () -> Unit) {
            panel.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        button("STOP") { stop() }
        button(if (paused) "Resume (manual)" else "Pause") {
            if (paused && job?.isCompleted == false) return@button
            job?.cancel(); pending = null; paused = !paused
            render(if (paused) "Paused. An in-flight provider request may already have been delivered." else "Resumed; inspect target before asking.")
        }
        if (!paused && pending != null) button("Approve this exact action") { executePending() }
        if (!paused && pending == null && job?.isCompleted != false && calls < MobileAgentPolicy.MAX_STEPS)
            button("Read selected screen and ask AI") { ask() }
    }

    private fun ask() {
        if (!live() || paused || job?.isCompleted == false || pending != null || calls >= MobileAgentPolicy.MAX_STEPS) return
        val s = checkNotNull(session)
        job = scope.launch {
            try {
                render("Checking screen and asking selected AI…")
                check(captureAllowed())
                val view = read()
                val prompt = MobileAgentPolicy.prompt(s.goal, view, s.apps, buffer != null, previous)
                calls++
                val step = MobileAgentPolicy.parse(withTimeout(45_000) { s.ask(prompt) })
                check(live() && !paused && session === s)
                check(MobileAgentPolicy.validate(step, view, s.apps, buffer))
                pending = view to step
                val label = step.node?.let { view.nodes[it].label }.orEmpty()
                val content = if (step.action == PhoneAction.PASTE) buffer else step.text
                render("Review action · ${view.app}", "${step.action}: $label\n${content.orEmpty()}")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { pending = null; paused = true; render("Blocked: screen, policy, budget or provider unavailable. No action sent.") }
            finally { if (job === coroutineContext[Job]) job = null }
        }
    }

    private fun executePending() {
        if (!live() || paused || job?.isCompleted == false) return
        val (view, step) = pending ?: return
        pending = null // single-use, before any side effect; never retry unknown
        job = scope.launch {
            try {
                render("Rechecking target…")
                check(captureAllowed() && live() && read() == view)
                check(MobileAgentPolicy.validate(step, view, checkNotNull(session).apps, buffer))
                if (step.action == PhoneAction.DONE) {
                    paused = true; render("AI reported done; verify actual outcome. STOP clears session."); return@launch
                }
                val ok = if (step.action == PhoneAction.OPEN) open(checkNotNull(step.text)) else {
                    val spec = view.nodes[checkNotNull(step.node)]
                    var n = activeRoot()
                    check(n.windowId == view.window)
                    for (i in spec.path) n = checkNotNull(n.getChild(i))
                    check(n.isVisibleToUser && !n.isPassword && n.packageName?.toString() == view.app)
                    val liveLabel = listOfNotNull(n.text?.toString(), n.contentDescription?.toString()).distinct().joinToString(" · ")
                    val liveBounds = Rect(); n.getBoundsInScreen(liveBounds)
                    check(liveLabel == spec.label && liveBounds.flattenToString() == spec.bounds &&
                        n.isClickable == spec.click && n.isEditable == spec.edit && n.isScrollable == spec.scroll)
                    when (step.action) {
                        PhoneAction.CLICK -> n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        PhoneAction.SCROLL_UP -> n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                        PhoneAction.SCROLL_DOWN -> n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                        PhoneAction.TYPE, PhoneAction.PASTE -> n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                                if (step.action == PhoneAction.TYPE) checkNotNull(step.text) else checkNotNull(buffer))
                        })
                        PhoneAction.COPY -> { buffer = spec.label; true }
                        else -> false
                    }
                }
                check(ok)
                previous = "${step.action} dispatched; outcome not independently verified"
                if (job === coroutineContext[Job]) job = null
                render("Action dispatched. Inspect result, then ask next step.")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { paused = true; render("Action blocked or outcome unknown; inspect before manual resume.") }
            finally { if (job === coroutineContext[Job]) job = null }
        }
    }

    internal fun stop() {
        job?.cancel(); watchdog?.cancel(); watchdog = null
        session = null; pending = null; buffer = null; paused = false; previous = "none"
        overlay?.let { runCatching { getSystemService(WindowManager::class.java)?.removeView(it) } }
        overlay = null
    }
    companion object { internal var instance: MobileAgentService? = null; private set }
}
