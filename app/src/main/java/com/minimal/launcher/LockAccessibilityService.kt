package com.minimal.launcher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

class LockAccessibilityService : AccessibilityService() {

    private var setTextDone = false
    private var setTextFailed = false
    private var lastArmedQuery: String? = null
    /** True once IME_ENTER or a send click has been issued for this arming. */
    private var sendActionIssued = false
    /** Waiting to confirm that IME_ENTER actually cleared the composer. */
    private var awaitingImeEnterResult = false
    private var imeEnterAt = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val retryRunnable = object : Runnable {
        override fun run() {
            if (GeminiAutoSend.sent.get()) return
            val query = GeminiAutoSend.queryIfArmed(this@LockAccessibilityService) ?: return
            if (query != lastArmedQuery) {
                lastArmedQuery = query
                setTextDone = false
                setTextFailed = false
                resetSendAttemptState()
            }
            tryFillAndSend(query)
            if (!GeminiAutoSend.sent.get() && GeminiAutoSend.queryIfArmed(this@LockAccessibilityService) != null) {
                handler.postDelayed(this, RETRY_MS)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Lock is performed via performGlobalAction, not events. This path is only the
        // one-shot Gemini send: armed by MinimalSF after opening a Gemini query.
        event ?: return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            type != AccessibilityEvent.TYPE_VIEW_FOCUSED &&
            type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return
        val pkg = event.packageName?.toString() ?: ""
        if (GeminiAutoSend.sent.get()) return
        val query = GeminiAutoSend.queryIfArmed(this)
        if (query == null) {
            if (pkg in GEMINI_PACKAGES) DebugLog.add("gemini", "event type=$type pkg=$pkg (not armed)")
            return
        }
        if (pkg.isNotEmpty() && pkg !in GEMINI_PACKAGES) {
            DebugLog.add("gemini", "event type=$type pkg=$pkg ignored (armed q='$query')")
            return
        }
        if (query != lastArmedQuery) {
            lastArmedQuery = query
            setTextDone = false
            setTextFailed = false
            resetSendAttemptState()
            DebugLog.add("gemini", "new arm q='$query' — reset set-text/send state")
        }
        DebugLog.add("gemini", "event type=$type pkg=$pkg q='$query' setTextDone=$setTextDone")
        tryFillAndSend(query)
        scheduleRetry()
    }

    override fun onInterrupt() {}

    companion object {
        var instance: LockAccessibilityService? = null

        val GEMINI_PACKAGES = setOf(
            "com.google.android.apps.bard",
            "com.google.android.googlequicksearchbox"
        )

        private const val RETRY_MS = 250L
        private const val IME_ENTER_VERIFY_MS = 1500L

        private val SEND_PHRASES = listOf(
            "send", "submit", "gönder", "gonder", "mesaj gönder", "mesaj gonder",
            "istem gönder", "istem gonder", "enviar", "senden", "invia", "envoyer"
        )

        /** Live / mic / voice / camera — never click these, even as a "row" fallback. */
        private val FORBIDDEN_PHRASES = listOf(
            "gemini live", "live mode", "live button",
            "canlı", "canli",
            "mikrofon", "microphone", "mic", "voice input", "voice", "sesle", "sesli",
            "camera", "kamera", "photo", "fotoğraf", "fotograf", "lens",
            "gallery", "galeri", "görüntü", "goruntu"
        )

        private val FORBIDDEN_ID_TOKENS = listOf(
            "live", "mic", "mikrofon", "microphone", "voice", "camera", "kamera", "lens", "photo"
        )

        /** The Gemini "shared from another app" consent dialog. Never auto-click Paylaş. */
        private val SHARE_DIALOG_PHRASES = listOf(
            "otomatik olarak eklendi",
            "gemini ile paylaşılsın",
            "paylaşılsın mı",
            "shared from another app",
            "share with gemini",
            "automatically added from another app"
        )

        private val SHARE_BUTTON_PHRASES = listOf(
            "paylaş", "paylas", "share", "şimdi değil", "simdi degil", "not now"
        )

        /** GLOBAL_ACTION_LOCK_SCREEN only exists on Android 9+. */
        val isSupported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(ctx, LockAccessibilityService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        DebugLog.add("gemini", "accessibility connected")
        // After unlock the service may reconnect; if a query is already armed, start retrying now.
        if (GeminiAutoSend.queryIfArmed(this) != null) onArmed()
    }

    override fun onDestroy() {
        handler.removeCallbacks(retryRunnable)
        instance = null
        super.onDestroy()
    }

    /** Called from [GeminiAutoSend.arm] so retries start even if window events are delayed after unlock. */
    fun onArmed() {
        resetSendAttemptState()
        handler.removeCallbacks(retryRunnable)
        handler.post(retryRunnable)
    }

    fun onDisarmed() {
        handler.removeCallbacks(retryRunnable)
    }

    private fun resetSendAttemptState() {
        sendActionIssued = false
        awaitingImeEnterResult = false
        imeEnterAt = 0L
    }

    private fun scheduleRetry() {
        handler.removeCallbacks(retryRunnable)
        if (!GeminiAutoSend.sent.get() && GeminiAutoSend.queryIfArmed(this) != null) {
            handler.postDelayed(retryRunnable, RETRY_MS)
        }
    }

    fun lock(): Boolean =
        isSupported && performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    private fun tryFillAndSend(query: String) {
        if (GeminiAutoSend.sent.get()) return
        val roots = mutableListOf<AccessibilityNodeInfo>()
        try {
            roots += allWindowRoots()
            rootInActiveWindow?.let { roots += it }
            if (roots.isEmpty()) {
                DebugLog.add("gemini", "no roots (windows=${windows?.size})")
                return
            }
            DebugLog.add("gemini", "searching ${roots.size} roots")
            for (root in roots) {
                val pkg = root.packageName?.toString() ?: continue
                if (pkg !in GEMINI_PACKAGES) continue
                if (isShareConsentDialog(root)) {
                    DebugLog.add("gemini", "share-consent dialog visible in $pkg — not clicking Paylaş")
                    return
                }
            }
            // Keep retrying SET_TEXT until the composer actually holds the query.
            var inComposer = false
            for (root in roots) {
                val pkg = root.packageName?.toString() ?: continue
                if (pkg !in GEMINI_PACKAGES) continue
                val input = findComposer(root) ?: continue
                try {
                    input.refresh()
                    val current = composerValue(input)
                    if (textsMatch(current, query)) {
                        inComposer = true
                        setTextDone = true
                        setTextFailed = false
                        DebugLog.add("gemini", "composer already has query in $pkg")
                        break
                    }
                    val ok = setText(input, query)
                    input.refresh()
                    val after = composerValue(input)
                    val verified = textsMatch(after, query)
                    if (ok && verified) {
                        inComposer = true
                        setTextDone = true
                        setTextFailed = false
                        DebugLog.add("gemini", "ACTION_SET_TEXT ok and verified in $pkg value='$after'")
                        break
                    } else {
                        setTextDone = false
                        setTextFailed = true
                        DebugLog.add("gemini", "ACTION_SET_TEXT ok=$ok verified=$verified after='$after' hint='${input.hintText}' in $pkg — will retry")
                    }
                } finally {
                    input.recycle()
                }
            }
            if (GeminiAutoSend.sent.get()) return

            // One-shot in-flight IME_ENTER: only verify, never send again during the window.
            if (awaitingImeEnterResult) {
                val waited = System.currentTimeMillis() - imeEnterAt
                DebugLog.add("gemini", "awaiting IME_ENTER verify waited=${waited}ms")
                if (isComposerConsumed(query, afterSetText = true)) {
                    stopSessionAfterSuccess("IME_ENTER composer cleared/gone/changed")
                    return
                }
                if (waited < IME_ENTER_VERIFY_MS) {
                    DebugLog.add("gemini", "IME_ENTER verify window still open — wait, no fallback")
                    return
                }
                DebugLog.add("gemini", "IME_ENTER did not clear composer within ${IME_ENTER_VERIFY_MS}ms")
                awaitingImeEnterResult = false
            }

            if (!inComposer && !sendActionIssued) {
                DebugLog.add("gemini", "composer does not yet contain query — wait, do not press")
                return
            }

            // If the composer is already empty (hint is not leftover text), stop; do not fall back.
            if ((setTextDone || sendActionIssued) && isComposerConsumed(query, afterSetText = true)) {
                stopSessionAfterSuccess("composer already cleared, skip further send")
                return
            }

            // After SET_TEXT is verified, try ACTION_IME_ENTER on the composer once.
            if (inComposer && !sendActionIssued && !GeminiAutoSend.sent.get()) {
                val composer = findCurrentComposer()
                if (composer == null) {
                    DebugLog.add("gemini", "composer not found for IME_ENTER")
                } else {
                    try {
                        val value = composerValue(composer)
                        if (value.isEmpty() || !textsMatch(value, query)) {
                            if (isComposerConsumed(query, afterSetText = true)) {
                                stopSessionAfterSuccess("composer cleared before IME_ENTER")
                                return
                            }
                        } else if (performImeEnter(composer)) {
                            sendActionIssued = true
                            awaitingImeEnterResult = true
                            imeEnterAt = System.currentTimeMillis()
                            DebugLog.add("gemini", "IME_ENTER issued — verify composer within ${IME_ENTER_VERIFY_MS}ms")
                            if (isComposerConsumed(query, afterSetText = true)) {
                                stopSessionAfterSuccess("IME_ENTER immediate clear")
                                return
                            }
                            return
                        } else {
                            DebugLog.add("gemini", "IME_ENTER unsupported or returned false — will fall back to button")
                        }
                    } finally {
                        composer.recycle()
                    }
                }
            }

            // Button fallback only if the query is still in the composer.
            if (isComposerConsumed(query, afterSetText = setTextDone || sendActionIssued)) {
                stopSessionAfterSuccess("skip fallback, composer already gone")
                return
            }
            if (GeminiAutoSend.sent.get()) return

            for (root in roots) {
                val pkg = root.packageName?.toString() ?: continue
                if (pkg !in GEMINI_PACKAGES) continue
                val send = findSendNode(root, query)
                if (send == null) {
                    DebugLog.add("gemini", "composer has query in $pkg but no verified send button — will retry")
                    continue
                }
                DebugLog.add("gemini", "fallback: pressing verified send button")
                pressSendOnce(send)
                send.recycle()
                return
            }
        } finally {
            roots.forEach { try { it.recycle() } catch (_: Exception) {} }
        }
    }

    /**
     * Actual composer contents, never the hint. An empty field often reports the hint
     * as [AccessibilityNodeInfo.getText]; treating that as the value made 1-character
     * (and Turkish) queries fail verification, so we skipped or never stuck SET_TEXT.
     */
    private fun composerValue(node: AccessibilityNodeInfo): String {
        node.refresh()
        val text = node.text?.toString() ?: ""
        val hint = node.hintText?.toString() ?: ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && node.isShowingHintText) {
            if (text.isEmpty() || text == hint) return ""
        }
        if (hint.isNotEmpty() && text == hint) return ""
        val stripped = if (hint.isNotEmpty() && text.endsWith(hint)) text.removeSuffix(hint) else text
        return stripped.trim()
    }

    /** Exact value match only. [String.contains] falsely matched 1-letter queries inside hints or other UI text. */
    private fun textsMatch(field: String, query: String): Boolean {
        val a = field.trim()
        val b = query.trim()
        if (b.isEmpty() || a.isEmpty()) return false
        return a == b || a.equals(b, ignoreCase = true)
    }

    private fun pressSendOnce(send: AccessibilityNodeInfo) {
        if (GeminiAutoSend.sent.get()) {
            DebugLog.add("gemini", "send already done — ignore")
            return
        }
        val id = send.viewIdResourceName
        val desc = send.contentDescription?.toString()
        val r = Rect().also { send.getBoundsInScreen(it) }
        DebugLog.add("gemini", "send once id=$id desc=$desc clickable=${send.isClickable} bounds=$r")
        sendActionIssued = true
        val clicked = clickSendControl(send, r)
        if (clicked) {
            if (!GeminiAutoSend.sent.compareAndSet(false, true)) {
                DebugLog.add("gemini", "send already marked — ignore extra click")
                return
            }
            DebugLog.add("gemini", "send press finished ok — stop session, no retry")
            GeminiAutoSend.clear(this)
            handler.removeCallbacks(retryRunnable)
        } else {
            DebugLog.add("gemini", "send press failed — will retry")
        }
    }

    private fun setText(node: AccessibilityNodeInfo, query: String): Boolean {
        val args = Bundle()
        // Pass the query as-is so Turkish letters (ğ, ş, ı, ç, ö, ü, İ) are set correctly.
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, query)
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        // Click the composer itself (not Live/mic/send) so a Compose field actually accepts SET_TEXT.
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        node.refresh()
        if (ok && textsMatch(composerValue(node), query)) return true
        // One more SET_TEXT after focus: some composers report success before the first character sticks.
        val retry = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        node.refresh()
        if (textsMatch(composerValue(node), query)) return true
        DebugLog.add("gemini", "SET_TEXT did not stick ok=$ok retry=$retry value='${composerValue(node)}'")
        return false
    }

    private fun findComposer(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val found = mutableListOf<AccessibilityNodeInfo>()
        collectComposers(root, found)
        if (found.isEmpty()) return null
        // Prefer a compact bottom field (the input pill). A focused WebView / conversation
        // node can contain a stray "ğ" or other Turkish letter in its text.
        val compact = found.filter { isCompactComposer(it) }
        val pool = compact.ifEmpty { found }
        val focused = pool.firstOrNull { it.isFocused || it.isAccessibilityFocused }
        val best = focused ?: pool.maxBy { n -> Rect().also { n.getBoundsInScreen(it) }.top }
        found.filter { it !== best }.forEach { it.recycle() }
        return best
    }

    /** The Gemini input pill is a short field at the bottom, not a full-screen WebView. */
    private fun isCompactComposer(node: AccessibilityNodeInfo): Boolean {
        val cls = node.className?.toString().orEmpty()
        if (cls.contains("WebView", ignoreCase = true)) return false
        val r = Rect().also { node.getBoundsInScreen(it) }
        val screenH = resources.displayMetrics.heightPixels
        if (r.height() <= 0) return false
        if (r.height() > screenH / 4) return false
        return true
    }

    private fun collectComposers(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        val cls = node.className?.toString().orEmpty()
        val editable = node.isVisibleToUser && (node.isEditable || cls.contains("EditText"))
        if (editable) out += AccessibilityNodeInfo.obtain(node)
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            try { collectComposers(c, out) } finally { c.recycle() }
        }
    }

    private fun isShareConsentDialog(root: AccessibilityNodeInfo): Boolean {
        return nodeTreeContainsAny(root, SHARE_DIALOG_PHRASES)
    }

    private fun nodeTreeContainsAny(node: AccessibilityNodeInfo, phrases: List<String>): Boolean {
        val text = listOf(node.text, node.contentDescription, node.hintText)
            .joinToString(" ") { it?.toString().orEmpty() }
            .lowercase()
        if (phrases.any { text.contains(it) }) return true
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            try {
                if (nodeTreeContainsAny(c, phrases)) return true
            } finally {
                c.recycle()
            }
        }
        return false
    }

    private fun allWindowRoots(): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        val wins: List<AccessibilityWindowInfo> = try { windows ?: emptyList() } catch (_: Exception) { emptyList() }
        DebugLog.add("gemini", "getWindows() size=${wins.size}")
        for (w in wins) {
            try {
                val r = w.root ?: continue
                out += r
            } catch (_: Exception) {
            }
        }
        return out
    }

    private fun findCurrentComposer(): AccessibilityNodeInfo? {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        try {
            roots += allWindowRoots()
            rootInActiveWindow?.let { roots += it }
            for (root in roots) {
                val pkg = root.packageName?.toString() ?: continue
                if (pkg !in GEMINI_PACKAGES) continue
                findComposer(root)?.let { return it }
            }
            return null
        } finally {
            roots.forEach { try { it.recycle() } catch (_: Exception) {} }
        }
    }

    /**
     * True when the send went through: composer text is gone (hint is not leftover text),
     * or the composer node disappeared or its value changed away from our query.
     */
    private fun isComposerConsumed(query: String, afterSetText: Boolean): Boolean {
        val composer = findCurrentComposer()
        if (composer == null) {
            if (afterSetText || sendActionIssued) {
                DebugLog.add("gemini", "composer node gone — treat as sent")
                return true
            }
            DebugLog.add("gemini", "composer not on screen yet")
            return false
        }
        try {
            val value = composerValue(composer)
            if (value.isEmpty()) {
                DebugLog.add("gemini", "composer empty after ignoring hint — treat as sent")
                return true
            }
            if (!textsMatch(value, query)) {
                DebugLog.add("gemini", "composer changed to '$value' (not our query) — treat as sent")
                return true
            }
            DebugLog.add("gemini", "composer still holds query value='$value'")
            return false
        } finally {
            composer.recycle()
        }
    }

    /** API 30+: IME enter on the composer itself, only if the action is advertised. */
    private fun performImeEnter(node: AccessibilityNodeInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            DebugLog.add("gemini", "IME_ENTER skipped: API ${Build.VERSION.SDK_INT} < 30")
            return false
        }
        val imeEnterId = AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
        val supported = node.actionList.any { it.id == imeEnterId }
        DebugLog.add(
            "gemini",
            "IME_ENTER in actionList=$supported focused=${node.isFocused} api=${Build.VERSION.SDK_INT}"
        )
        if (!supported) return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val ok = node.performAction(imeEnterId)
        DebugLog.add("gemini", "IME_ENTER performAction=$ok")
        return ok
    }

    private fun stopSessionAfterSuccess(reason: String) {
        GeminiAutoSend.sent.set(true)
        awaitingImeEnterResult = false
        sendActionIssued = true
        DebugLog.add("gemini", "send verified ($reason) — stop session, no retry")
        GeminiAutoSend.clear(this)
        handler.removeCallbacks(retryRunnable)
    }

    /**
     * Prefer the clickable ancestor of a verified send-button id; only then the node
     * itself; gesture last. Never both a successful click and a gesture.
     */
    private fun clickSendControl(node: AccessibilityNodeInfo, bounds: Rect): Boolean {
        if (clickParent(node)) {
            DebugLog.add("gemini", "clicked clickable ancestor of send id=${node.viewIdResourceName}")
            return true
        }
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            DebugLog.add("gemini", "ACTION_CLICK on send node ok")
            return true
        }
        DebugLog.add("gemini", "ancestor and node click failed, dispatchGesture at ${bounds.centerX()},${bounds.centerY()}")
        return tapGesture(bounds)
    }

    /**
     * ACTION_CLICK first; only if that (and a clickable parent) returns false do we
     * dispatch a gesture. Never both on the same successful attempt.
     */
    private fun clickNode(node: AccessibilityNodeInfo, bounds: Rect): Boolean {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            DebugLog.add("gemini", "ACTION_CLICK ok")
            return true
        }
        if (clickParent(node)) {
            DebugLog.add("gemini", "ACTION_CLICK parent ok")
            return true
        }
        DebugLog.add("gemini", "ACTION_CLICK failed, dispatchGesture at ${bounds.centerX()},${bounds.centerY()}")
        return tapGesture(bounds)
    }

    private fun tapGesture(bounds: Rect): Boolean {
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            DebugLog.add("gemini", "gesture skipped, empty bounds")
            return false
        }
        val x = bounds.exactCenterX()
        val y = bounds.exactCenterY()
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val ok = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                DebugLog.add("gemini", "gesture completed")
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                DebugLog.add("gemini", "gesture cancelled")
            }
        }, null)
        DebugLog.add("gemini", "dispatchGesture started=$ok")
        return ok
    }

    private fun clickParent(node: AccessibilityNodeInfo): Boolean {
        var p = node.parent
        var depth = 0
        while (p != null && depth < 5) {
            val desc = listOf(p.contentDescription, p.text).joinToString(" ") { it?.toString().orEmpty() }
            val id = p.viewIdResourceName.orEmpty()
            if (isForbiddenButton(desc, id) || SHARE_BUTTON_PHRASES.any { desc.lowercase().contains(it) }) {
                val next = p.parent
                p.recycle()
                p = next
                depth++
                continue
            }
            if (p.isClickable) {
                val ok = p.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                p.recycle()
                return ok
            }
            val next = p.parent
            p.recycle()
            p = next
            depth++
        }
        return false
    }

    /**
     * A send control verified by resource id or content description / visible text,
     * preferably sitting in the composer pill. Unlabelled right-of-row buttons are
     * not used: that is how Gemini Live / mic was being clicked for short input.
     */
    private fun findSendNode(root: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        val composer = findComposer(root)
        val pill = composer?.let { Rect().also { r -> it.getBoundsInScreen(r) } }
        val verified = mutableListOf<Pair<AccessibilityNodeInfo, Rect>>()
        collectVerifiedSends(root, verified)
        try {
            if (verified.isEmpty()) {
                DebugLog.add("gemini", "no verified send button")
                return null
            }
            val inPill = if (pill != null) {
                verified.filter { (_, r) ->
                    val sameRow = r.centerY() >= pill.top - 48 && r.centerY() <= pill.bottom + 48
                    sameRow && r.right >= pill.left
                }
            } else emptyList()
            val pick = when {
                inPill.isNotEmpty() -> inPill.maxBy { it.second.right }
                verified.isNotEmpty() -> {
                    // Loosened: layouts differ; a verified send outside the pill is still OK.
                    // Prefer a resource-id match, then the one closest to the composer.
                    DebugLog.add("gemini", "no send in pill; using verified send anyway count=${verified.size}")
                    val byId = verified.filter { n ->
                        val id = n.first.viewIdResourceName.orEmpty().lowercase()
                        (id.contains("send") || id.contains("submit")) &&
                            !id.contains("resend") && !id.contains("sender") && !id.contains("feedback")
                    }
                    val pool = byId.ifEmpty { verified }
                    if (pill != null) {
                        pool.minBy { (_, r) ->
                            val dy = kotlin.math.abs(r.centerY() - pill.centerY())
                            val dx = kotlin.math.abs(r.left - pill.right)
                            dy + dx
                        }
                    } else {
                        pool.maxBy { it.second.right }
                    }
                }
                else -> {
                    DebugLog.add("gemini", "no verified send button")
                    return null
                }
            }
            DebugLog.add(
                "gemini",
                "verified send id=${pick.first.viewIdResourceName} desc=${pick.first.contentDescription} inPill=${inPill.isNotEmpty()} bounds=${pick.second}"
            )
            return AccessibilityNodeInfo.obtain(pick.first)
        } finally {
            composer?.recycle()
            verified.forEach { it.first.recycle() }
        }
    }

    private fun collectVerifiedSends(node: AccessibilityNodeInfo, out: MutableList<Pair<AccessibilityNodeInfo, Rect>>) {
        if (isVerifiedSend(node)) {
            out += AccessibilityNodeInfo.obtain(node) to Rect().also { node.getBoundsInScreen(it) }
        }
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            try { collectVerifiedSends(c, out) } finally { c.recycle() }
        }
    }

    private fun isVerifiedSend(node: AccessibilityNodeInfo): Boolean {
        if (!node.isVisibleToUser) return false
        val id = node.viewIdResourceName.orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        val text = node.text?.toString().orEmpty()
        val hay = "$desc $text".trim()
        if (isForbiddenButton(hay, id)) return false
        if (SHARE_BUTTON_PHRASES.any { hay.lowercase().contains(it) }) return false
        val idL = id.lowercase()
        val idHit = (idL.contains("send") || idL.contains("submit")) &&
            !idL.contains("resend") && !idL.contains("sender") && !idL.contains("feedback")
        val hayL = hay.lowercase()
        if (hayL.contains("feedback") || hayL.contains("resend") || hayL.contains("sender")) return false
        val phraseHit = SEND_PHRASES.any { hayL.contains(it) }
        if (!idHit && !phraseHit) return false
        // Must be a real control we can click (or that has a clickable parent later).
        return node.isClickable || node.isEnabled
    }

    private fun isForbiddenButton(hay: String, id: String = ""): Boolean {
        val h = hay.lowercase()
        val idL = id.lowercase()
        if (FORBIDDEN_ID_TOKENS.any { idL.contains(it) } && !idL.contains("send") && !idL.contains("submit")) {
            return true
        }
        if (FORBIDDEN_PHRASES.any { h.contains(it) }) return true
        // Whole-word "live" so we do not reject unrelated labels, but do reject "Live".
        if (Regex("\\blive\\b").containsMatchIn(h)) return true
        return false
    }

}
