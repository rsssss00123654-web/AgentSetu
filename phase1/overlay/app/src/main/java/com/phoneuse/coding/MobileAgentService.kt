package com.phoneuse.coding

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.util.AtomicFile
import com.phoneuse.risk.RiskGuard
import com.phoneuse.risk.RiskCategory
import java.io.File
import java.util.UUID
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
    private var relay: RelayConfig? = null
    private var selectorPreview: RelayEndpoint? = null
    private var relayFinished = false
    private var relayJournal: AtomicFile? = null
    private var relayRunId: String? = null
    private var relayRecoveryPending = false
    private var lastRelayRequest: RelayRequest? = null
    private var agentPanel: LinearLayout? = null
    private var buffer: String? = null
    private var pending: Pair<PhoneView, PhoneStep>? = null
    private var previous = "none"
    private var paused = false
    private var calls = 0
    private var relayReadProbes = 0
    private var relayReadTimeMs = 0L
    private var deadline = 0L

    internal data class Session(val apps: Set<String>, val goal: String, val ask: suspend (String) -> String)
    override fun onServiceConnected() {
        super.onServiceConnected()
        relayRecoveryPending = readRelayMarker()?.let(::relayRequiresRecovery) == true
        if (runCatching { restrictEvents(emptySet()) }.isSuccess) instance = this else disableSelf()
    }

    // This is an additional OS event-delivery filter, not an authorization boundary.
    // The active-root package checks remain mandatory for every read/action.
    private fun restrictEvents(apps: Set<String>) {
        val info = serviceInfo ?: error("Accessibility service info unavailable")
        info.packageNames = (apps.ifEmpty { setOf(packageName) }).sorted().toTypedArray()
        info.flags = info.flags and AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS.inv()
        serviceInfo = info
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* no background event collection */ }
    override fun onInterrupt() { stop() }
    override fun onUnbind(intent: Intent?): Boolean { stop(); if (instance === this) instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { stop(); scope.cancel(); if (instance === this) instance = null; super.onDestroy() }

    private fun nativeState() = NativePermissionState(instance === this,
        checkSelfPermission(TermuxRelay.PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED)

    internal fun start(s: Session, first: String): Boolean {
        if (NativePermissionRouter.blocked(NativeRoute.SUPERVISED_MOBILE, nativeState()) != null ||
            job?.isCompleted == false || session != null || relay != null || selectorPreview != null || first !in s.apps || s.apps.size !in 1..3 ||
            s.apps.any { !MobileAgentPolicy.permittedPackage(it) || it == packageName } ||
            s.goal.length !in 1..MobileAgentPolicy.MAX_GOAL || MobileAgentPolicy.sensitive(s.goal)) return false
        session = s; deadline = SystemClock.elapsedRealtime() + 5 * 60_000; calls = 0
        return try {
            restrictEvents(s.apps)
            render("Open the intended conversation/workspace yourself, then ask AI. Every action requires approval.")
            check(open(first))
            watchdog = scope.launch {
                while (isActive) { delay(500); if (!live()) { stop(); break } }
            }
            true
        } catch (_: Exception) { stop(); false }
    }

    private fun live(checkDeadline: Boolean = true): Boolean = (session != null || relay != null || selectorPreview != null) &&
        NativePermissionRouter.blocked(if (relay?.developer == null && relay != null) NativeRoute.TERMUX_RELAY
            else if (relay != null || selectorPreview != null) NativeRoute.UI_RELAY else NativeRoute.SUPERVISED_MOBILE, nativeState()) == null &&
        (!checkDeadline || SystemClock.elapsedRealtime() < deadline) &&
        getSystemService(PowerManager::class.java)?.isInteractive == true &&
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false &&
        agentPanel?.isAttachedToWindow == true && agentPanel?.isShown == true

    private fun open(pkg: String): Boolean {
        if (pkg !in allowedApps()) return false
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
        check(checkNotNull(root.packageName).toString().let { it in allowedApps() && MobileAgentPolicy.permittedPackage(it) })
        return root
    }

    private fun allowedApps(): Set<String> = session?.apps ?: relay?.let { setOfNotNull(if (it.apiPlanning) null else it.planner.pkg, it.developer?.pkg) } ?: selectorPreview?.let { setOf(it.pkg) } ?: emptySet()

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
            check(label.length <= (if (relay != null || selectorPreview != null) 4500 else MobileAgentPolicy.MAX_TEXT) && !MobileAgentPolicy.sensitive(label))
            check(!MobileAgentPolicy.sensitive(n.viewIdResourceName.orEmpty()))
            val rect = Rect(); n.getBoundsInScreen(rect)
            if (label.isNotBlank() || n.isEditable || n.isScrollable)
                nodes.add(PhoneNode(path, label, n.isClickable, n.isEditable, n.isScrollable, rect.flattenToString(), n.text?.toString().orEmpty(), n.isEnabled, n.isShowingHintText, n.viewIdResourceName.orEmpty()))
            for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it, path + i) }
        }
        walk(root, emptyList())
        check(nodes.isNotEmpty())
        return PhoneView(pkg, root.windowId, nodes)
    }

    private fun render(status: String, proposal: String? = null) {
        val wm = checkNotNull(getSystemService(WindowManager::class.java))
        val panel = agentPanel ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 8, 12, 8); setBackgroundColor(0xFFF8F5FC.toInt())
            wm.addView(this, WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.BOTTOM })
            agentPanel = this
        }
        panel.removeAllViews()
        val metrics = if (relay != null && relayFinished) "\nCapture checks: $relayReadProbes · ${relayReadTimeMs} ms" else ""
        panel.addView(TextView(this).apply { text = "AgentSetu · $calls / ${if (relay != null) AutomaticUiRelay.MAX_MESSAGES else MobileAgentPolicy.MAX_STEPS}  $status$metrics"; setTextColor(0xFF191919.toInt()) })
        if (proposal != null) panel.addView(ScrollView(this).apply {
            addView(TextView(this@MobileAgentService).apply { text = proposal; setTextColor(0xFF191919.toInt()) })
        }, LinearLayout.LayoutParams(-1, (120 * resources.displayMetrics.density).toInt()))
        fun button(label: String, action: () -> Unit) {
            panel.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        button("STOP") { stop() }
        if (selectorPreview != null) {
            if (job?.isCompleted != false) button("Check configured selectors (read-only)") { inspectSelectorPreview() }
            return
        }
        if (relay != null) {
            if (!relayFinished) button(if (paused) "Resume automatic loop" else "Pause at next boundary") {
                paused = !paused
                render(if (paused) "Pause requested; already sent work may finish." else "Resume requested.")
            }
            return
        }
        button(if (paused) "Resume (manual)" else "Pause") {
            if (paused && job?.isCompleted == false) return@button
            job?.cancel(); pending = null; paused = !paused
            render(if (paused) "Paused. An in-flight provider request may already have been delivered." else "Resumed; inspect target before asking.")
        }
        if (!paused && pending != null) button("Approve this exact action") { executePending() }
        if (!paused && pending == null && job?.isCompleted != false && calls < MobileAgentPolicy.MAX_STEPS)
            button("Read selected screen and ask AI") { ask() }
    }

    internal fun startSelectorPreview(endpoint: RelayEndpoint): Boolean {
        if (session != null || relay != null || selectorPreview != null || job?.isCompleted == false ||
            instance !== this || endpoint.pkg == packageName) return false
        return try {
            endpoint.validate()
            check(NativePermissionRouter.blocked(NativeRoute.UI_RELAY, nativeState()) == null)
            selectorPreview = endpoint
            deadline = SystemClock.elapsedRealtime() + 60_000
            calls = 0
            relayReadProbes = 0
            relayReadTimeMs = 0L
            restrictEvents(setOf(endpoint.pkg))
            render("Read-only selector preview. Open the configured conversation manually, then check. No text entry, Send or AI request.")
            watchdog = scope.launch {
                while (isActive) { delay(500); if (!live()) { stop(); break } }
            }
            true
        } catch (_: Exception) { stop(); false }
    }

    private fun inspectSelectorPreview() {
        val endpoint = selectorPreview ?: return
        if (!live() || job?.isCompleted == false) return
        val work = scope.launch(start = CoroutineStart.LAZY) {
            try {
                render("Checking selected destination locally…")
                val view = checkedRead()
                check(selectorPreview === endpoint)
                val status = previewRelaySelectors(view, endpoint).summary()
                if (job === coroutineContext[Job]) job = null
                render(status)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (job === coroutineContext[Job]) job = null
                if (selectorPreview === endpoint) render("Preview blocked: wrong app, unreadable or protected screen. No action or request sent.")
            } finally { if (job === coroutineContext[Job]) job = null }
        }
        job = work
        work.start()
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
                    check(n.isVisibleToUser && n.isEnabled && !n.isPassword && n.packageName?.toString() == view.app)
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

    private fun readRelayMarker(): String? =
        readBoundedRelayFile(AtomicFile(File(filesDir, "agentsetu-ui-relay-state")), 1024)

    private fun readBoundedRelayFile(journal: AtomicFile, limit: Int): String? {
        return try {
            journal.openRead().use { input ->
                val bounded = ByteArray(limit + 1)
                var size = 0
                while (size < bounded.size) {
                    val count = input.read(bounded, size, bounded.size - size)
                    if (count < 0) break
                    size += count
                }
                if (size > limit) "" else bounded.decodeToString(endIndex = size, throwOnInvalidSequence = true)
            }
        } catch (_: java.io.FileNotFoundException) {
            if (journal.baseFile.exists()) "" else null
        } catch (_: Exception) {
            ""
        }
    }

    private fun relayHistoryFile() = AtomicFile(File(filesDir, "agentsetu-ui-relay-history"))
    private fun relayAttemptsFile() = AtomicFile(File(filesDir, "agentsetu-ui-relay-attempts"))

    private fun loadRelayAttempts(): List<RelayAttemptEvent> =
        readBoundedRelayFile(relayAttemptsFile(), RelayAttemptHistory.MAX_BYTES)?.let(RelayAttemptHistory::decode)
            ?: emptyList()

    internal fun recentRelayAttempts(): List<String>? = runCatching {
        val rows = loadRelayAttempts()
        val run = pendingRelayRecoveryIds().firstOrNull() ?: rows.lastOrNull()?.run
        rows.filter { it.run == run }.takeLast(AutomaticUiRelay.MAX_MESSAGES * 4).map { it.summary() }
    }.getOrNull()

    private fun loadRelayHistory(): List<String> {
        val raw = readBoundedRelayFile(relayHistoryFile(), 8192) ?: return emptyList()
        val entries = raw.split('\n')
        require(entries.size in 1..MAX_RELAY_HISTORY && entries.all { !relayRequiresRecovery(it) })
        return entries
    }

    private fun archivePriorRelay() {
        val history = loadRelayHistory()
        val marker = readRelayMarker() ?: return
        val updated = appendRelayHistory(history, marker)
        if (updated != history) writeRelayMarker(relayHistoryFile(), updated.joinToString("\n"))
    }

    // Only previously validated states and UUIDs are returned; no goals, prompts or replies.
    internal fun recentRelayHistory(): List<String>? =
        runCatching { loadRelayHistory().takeLast(3).asReversed() }.getOrNull()

    internal fun pendingRelayRecovery(): Boolean = relay == null && relayRecoveryPending

    internal fun pendingRelayRecoveryIds(): List<String> =
        if (relay != null) emptyList() else readRelayMarker()?.takeIf(::relayRequiresRecovery)?.let(::relayRecoveryIds).orEmpty()

    internal fun acknowledgeRelayRecovery(): Boolean {
        if (relay != null || selectorPreview != null || job?.isCompleted == false) return false
        val marker = readRelayMarker()?.takeIf(::relayRequiresRecovery) ?: return false
        return try {
            loadRelayAttempts() // corrupt evidence cannot be acknowledged or silently discarded
            writeRelayMarker(AtomicFile(File(filesDir, "agentsetu-ui-relay-state")), reconciledRelayMarker(marker))
            relayRecoveryPending = false
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun record(state: String, req: RelayRequest?, response: RelayResponse? = null) {
        val journal = checkNotNull(relayJournal)
        if (req != null) lastRelayRequest = req
        // Record dispatch before any external side effect. Keep the last marker
        // conservative until the accepted response metadata has been persisted.
        if (req != null && state in setOf("ADVICE_INTENT", "ADVICE_RETURNED", "DISPATCH_INTENT", "REPLY_ACCEPTED")) {
            val events = RelayAttemptHistory.append(loadRelayAttempts(), RelayAttemptHistory.event(req, state, response))
            writeRelayMarker(relayAttemptsFile(), RelayAttemptHistory.encode(events))
        }
        writeRelayMarker(journal, "$state ${req?.run ?: relayRunId.orEmpty()} ${req?.nonce.orEmpty()} " +
            "${req?.role?.name.orEmpty()} ${req?.task ?: 0} ${req?.attempt ?: 0}")
    }

    private fun writeRelayMarker(journal: AtomicFile, marker: String) {
        val stream = journal.startWrite()
        try {
            stream.write(marker.toByteArray())
            journal.finishWrite(stream)
        } catch (e: Exception) { journal.failWrite(stream); throw e }
    }

    internal fun startAutomatic(config: RelayConfig, apiAdvice: (suspend (RelayRequest) -> String)? = null): Boolean {
        if (session != null || relay != null || selectorPreview != null || job?.isCompleted == false) return false
        relayRecoveryPending = readRelayMarker()?.let(::relayRequiresRecovery) == true
        if (pendingRelayRecovery()) return false
        return try {
            config.validate()
            check((config.apiPlanning || config.planner.pkg != packageName) && config.developer?.pkg != packageName)
            check(!config.apiPlanning || apiAdvice != null)
            val route = if (config.developer == null) NativeRoute.TERMUX_RELAY else NativeRoute.UI_RELAY
            check(NativePermissionRouter.blocked(route, nativeState()) == null)
            // Archive before overwriting the last safe marker. A crash between these
            // writes leaves the previous marker intact; archive retry is idempotent.
            archivePriorRelay()
            loadRelayAttempts() // Corrupt or oversized attempt history blocks dispatch.
            relay = config; relayFinished = false; paused = false; calls = 0
            relayReadProbes = 0; relayReadTimeMs = 0L
            deadline = SystemClock.elapsedRealtime() + 15 * 60_000
            relayJournal = AtomicFile(File(filesDir,"agentsetu-ui-relay-state"))
            val runId = UUID.randomUUID().toString()
            relayRunId = runId
            record("STARTED",null)
            restrictEvents(allowedApps())
            render("Automatic coding relay: starting approved, bounded session.")
            var req: RelayRequest? = null
            watchdog = scope.launch {
                while (isActive) {
                    delay(500)
                    if (!live(checkDeadline = false)) { stop(); break }
                    if (SystemClock.elapsedRealtime() >= deadline) {
                        if (!relayFinished) {
                            runCatching { record("SESSION_TIMEOUT_OUTCOME_UNCONFIRMED", req) }
                            relayFinished = true
                            job?.cancel()
                            render("${req?.role?.name ?: "Relay"} · Session deadline expired. Pause counts toward the limit. Inspect remote work before starting again.")
                        }
                        break
                    }
                }
            }
            job = scope.launch {
                val loop = AutomaticUiRelay(config, runId)
                var termuxEvidence: TermuxEvidence? = null
                try {
                    while (loop.terminal == null) {
                        while (paused) { check(live()); delay(300) }
                        check(live() && relay === config)
                        val next = loop.next(); req = next; calls++
                        val evidenceLabel = termuxEvidence?.let { "\nTermux ${it.changedFiles} changed files · tests ${it.testExit} · ${it.digest.take(12)}" }.orEmpty()
                        render("${next.role.name} · task ${next.task} · attempt ${next.attempt}$evidenceLabel")
                        var dispatch = next
                        if (config.apiPlanning && next.role == RelayRole.DEVELOPER) {
                            record("ADVICE_INTENT", next)
                            render("DEVELOPER · provider advice (optional) · task ${next.task} · attempt ${next.attempt}")
                            val hint = checkNotNull(apiAdvice).invoke(next)
                            check(live() && relay === config)
                            record("ADVICE_RETURNED", next)
                            if (hint.isNotBlank()) {
                                val prompt = next.prompt + ADVISORY_HINT_PREFIX + hint
                                require(prompt.length <= 3500 && !MobileAgentPolicy.sensitive(prompt))
                                dispatch = next.copy(prompt = prompt)
                            }
                            render("DEVELOPER · ${if (hint.isBlank()) "advice skipped" else "advice included"} · starting executor")
                            while (paused) { check(live()); delay(300) }
                        }
                        val answer = if (config.apiPlanning && next.role != RelayRole.DEVELOPER) {
                            record("DISPATCH_INTENT",next)
                            checkNotNull(apiAdvice).invoke(next)
                        } else if (next.role == RelayRole.DEVELOPER && config.developer == null) {
                            record("DISPATCH_INTENT",next)
                            TermuxRelay.execute(this@MobileAgentService,config,dispatch)
                        } else {
                            val endpoint = if (next.role == RelayRole.DEVELOPER) checkNotNull(config.developer) else config.planner
                            exchange(endpoint,dispatch)
                        }
                        check(live() && relay === config)
                        val accepted = loop.accept(next,answer)
                        if (next.role == RelayRole.DEVELOPER) termuxEvidence = accepted.termuxEvidence
                        record("REPLY_ACCEPTED",next,accepted)
                    }
                    record(if (loop.ownerReviewRequired) "OWNER_REVIEW_REQUIRED" else "AI_REPORTED_TERMINAL", req)
                    relayFinished = true
                    render(checkNotNull(loop.terminal))
                } catch (e: TimeoutCancellationException) {
                    runCatching { record("TIMEOUT_OUTCOME_UNCONFIRMED",req) }
                    relayFinished = true; render("${req?.role?.name ?: "Relay"} · Stage deadline expired. Inspect remote work. STOP; no automatic retry.")
                } catch (e: CancellationException) { throw e }
                catch (e: RoutingBlocked) {
                    runCatching { record("ROUTING_BLOCKED_OUTCOME_UNCONFIRMED", req) }
                    relayFinished = true
                    render(e.diagnostic + "\nInspect usage. STOP; no automatic retry.")
                }
                catch (e: RelayTargetBlocked) {
                    runCatching { record("TARGET_BLOCKED_OUTCOME_UNCONFIRMED", req) }
                    relayFinished = true
                    render(e.diagnostic + "\nInspect the destination and any in-flight work. STOP; no automatic retry.")
                }
                catch (_: Exception) {
                    // Never repeat a send or resume an uncertain operation.
                    val expired = SystemClock.elapsedRealtime() >= deadline
                    runCatching { record(if (expired) "SESSION_TIMEOUT_OUTCOME_UNCONFIRMED" else "BLOCKED_OUTCOME_UNCONFIRMED", req) }
                    relayFinished = true
                    if (expired)
                        render("${req?.role?.name ?: "Relay"} · Session deadline expired. Inspect remote work. STOP; no automatic retry.")
                    else render("${req?.role?.name ?: "Relay"} · Blocked or delivery unknown. Inspect both apps/Termux. STOP; no automatic retry.")
                } finally { if (job === coroutineContext[Job]) job = null }
            }
            true
        } catch (_: Exception) { stop(); false }
    }

    private fun safeNode(view: PhoneView, spec: PhoneNode): AccessibilityNodeInfo {
        val root = activeRoot()
        check(root.windowId == view.window && root.packageName?.toString() == view.app)
        var n = root
        for (i in spec.path) n = checkNotNull(n.getChild(i))
        val bounds = Rect(); n.getBoundsInScreen(bounds)
        val label = listOfNotNull(n.text?.toString(),n.contentDescription?.toString()).distinct().joinToString(" · ")
        check(n.isVisibleToUser && n.isEnabled && !n.isPassword && n.packageName?.toString() == view.app &&
            label == spec.label && n.text?.toString().orEmpty() == spec.rawText &&
            bounds.flattenToString() == spec.bounds && n.isEditable == spec.edit &&
            n.isClickable == spec.click && n.viewIdResourceName.orEmpty() == spec.viewId)
        return n
    }

    private suspend fun checkedRead(): PhoneView {
        check(live())
        val before = activeRoot()
        val pkg = before.packageName?.toString()
        val window = before.windowId
        val started = SystemClock.elapsedRealtime()
        relayReadProbes++
        try {
            if (!captureAllowed() || !live()) throw RelayTargetBlocked("Android refused a fresh screen check.")
            return read().also { check(it.app == pkg && it.window == window) }
        } finally {
            relayReadTimeMs += SystemClock.elapsedRealtime() - started
        }
    }

    private suspend fun exchange(endpoint: RelayEndpoint, req: RelayRequest): String = withTimeout(180_000) {
        // Only user-configured navigation. No model-authored links or arbitrary UI clicks.
        if (endpoint.link.isNotBlank()) {
            startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(endpoint.link)).setPackage(endpoint.pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else if (runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull() != endpoint.pkg) {
            check(open(endpoint.pkg))
        }
        delay(1800)
        while (paused) { check(live()); delay(300) }
        val first = checkedRead()
        requireRelayAnchor(first, endpoint)
        if (first.nodes.any { it.label == endpoint.busy }) throw RelayTargetBlocked("The destination is still busy.")
        val input = requireRelayControl(first, endpoint.input, edit = true)
        if (!input.enabled || (input.rawText.isNotBlank() && !input.hint)) {
            throw RelayTargetBlocked("The configured composer is disabled or contains an existing draft.")
        }
        check(safeNode(first,input).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,req.prompt)
        }))
        delay(1100)
        while (paused) { check(live()); delay(300) }
        val prepared = checkedRead()
        requireRelayAnchor(prepared, endpoint)
        if (prepared.nodes.any { it.label == endpoint.busy }) throw RelayTargetBlocked("The destination became busy before Send.")
        val draft = prepared.nodes.single { it.edit && it.path == input.path && it.rawText == req.prompt }
        check(draft.enabled && !draft.hint)
        val send = requireRelayControl(prepared, endpoint.send, edit = false)
        check(send.click && send.enabled && RiskGuard.classify(send.label,prepared.app) == RiskCategory.SEND)
        // Journal dispatch intent first. No subsequent send retry, even if click returns false.
        record("DISPATCH_INTENT",req)
        check(live() && !paused && safeNode(prepared,send).performAction(AccessibilityNodeInfo.ACTION_CLICK))
        var previous: String? = null
        var emptyReads = 0
        while (true) {
            delay(relayReplyPollMs(emptyReads, previous != null))
            val observed = checkedRead()
            requireRelayAnchor(observed, endpoint)
            val candidate = AutomaticUiRelay.resultCandidate(req,observed.nodes)
            val idle = observed.nodes.none { it.label == endpoint.busy } &&
                observed.nodes.any { it.edit && it.enabled && (it.rawText.isBlank() || it.hint) }
            if (candidate != null && idle && candidate == previous) return@withTimeout candidate
            previous = if (idle) candidate else null
            emptyReads = if (previous == null) (emptyReads + 1).coerceAtMost(4) else 0
        }
        @Suppress("UNREACHABLE_CODE")
        error("terminal result unavailable")
    }

    internal fun stop() {
        job?.cancel(); watchdog?.cancel(); watchdog = null
        val wasRelaying = relay != null
        if (relay != null && !relayFinished) runCatching { record("STOPPED_OUTCOME_UNCONFIRMED", lastRelayRequest) }
        session = null; relay = null; selectorPreview = null; relayFinished = false; relayJournal = null
        if (wasRelaying) relayRecoveryPending = readRelayMarker()?.let(::relayRequiresRecovery) == true
        lastRelayRequest = null; relayRunId = null
        pending = null; buffer = null; paused = false; previous = "none"
        runCatching { restrictEvents(emptySet()) }
        agentPanel?.let { runCatching { getSystemService(WindowManager::class.java)?.removeView(it) } }
        agentPanel = null
    }
    companion object { internal var instance: MobileAgentService? = null; private set }
}
