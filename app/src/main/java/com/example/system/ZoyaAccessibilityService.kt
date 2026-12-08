package com.example.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.hypot

data class LiveScreenSnapshot(
    val packageName: String,
    val appLabel: String,
    val visibleLines: List<String>,
    val summary: String,
    val pageText: String,
    val detectedDownloadPercent: Int?
)

class ZoyaAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var whatsAppAutoSendDeadlineMs: Long = 0L

    @Volatile
    private var whatsAppExpectedMessage: String = ""

    @Volatile
    private var whatsAppSendCallback: ((Boolean) -> Unit)? = null

    @Volatile
    private var whatsAppSendLastCheckMs: Long = 0L

    private var whatsAppTimeoutRunnable: Runnable? = null

    private enum class VidmateStage {
        NONE,
        SEARCH_AND_PLAY,
        WAIT_AND_PLAY_FIRST,
        CONFIRM_PLAYER_PLAY
    }

    @Volatile
    private var vidmateTargetPkg: String = ""

    @Volatile
    private var vidmateSearchQuery: String = ""

    @Volatile
    private var vidmateSearchDeadlineMs: Long = 0L

    @Volatile
    private var vidmateLastActionMs: Long = 0L

    @Volatile
    private var vidmateAutoPlayFirst: Boolean = true

    @Volatile
    private var vidmateStage: VidmateStage = VidmateStage.NONE

    @Volatile
    private var vidmateSubmittedAtMs: Long = 0L

    @Volatile
    private var vidmateResultTapAttempts: Int = 0

    @Volatile
    private var youtubeTargetPkg: String = ""

    @Volatile
    private var youtubeAutoPlayQuery: String = ""

    @Volatile
    private var youtubeAutoPlayDeadlineMs: Long = 0L

    @Volatile
    private var youtubeLastActionMs: Long = 0L

    private var windowManager: WindowManager? = null
    private var pointerView: FrameLayout? = null
    private var pointerRingView: View? = null
    private var pointerDotView: View? = null
    private var pointerBadgeView: TextView? = null
    private var pointerParams: WindowManager.LayoutParams? = null
    private var pointerX: Float = -1f
    private var pointerY: Float = -1f
    private var pointerVisible: Boolean = false

    @Volatile
    private var pendingTapX: Float = -1f

    @Volatile
    private var pendingTapY: Float = -1f

    @Volatile
    private var pendingTapLabel: String = ""

    private var pendingTapNode: AccessibilityNodeInfo? = null
    private var pendingTapExpiresMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isServiceConnected = true
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        val now = System.currentTimeMillis()
        if ((pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b") &&
            now <= whatsAppAutoSendDeadlineMs
        ) {
            tryAutoTapWhatsAppSend(pkg)
        }
        if (vidmateStage != VidmateStage.NONE &&
            vidmateSearchQuery.isNotBlank() &&
            now <= vidmateSearchDeadlineMs &&
            (pkg == vidmateTargetPkg || pkg.contains("vidmate", ignoreCase = true))
        ) {
            tryAutoSearchVidmate(pkg)
        }
        if (youtubeAutoPlayQuery.isNotBlank() &&
            now <= youtubeAutoPlayDeadlineMs &&
            (pkg == youtubeTargetPkg || pkg.contains("youtube", ignoreCase = true))
        ) {
            tryAutoTapFirstYouTubeResult()
        }
        val lockedSet = lockedAppNames
        if (pkg.isNotBlank() &&
            pkg != packageName &&
            pkg != "com.android.systemui" &&
            !pkg.contains("launcher", ignoreCase = true) &&
            lockedSet.isNotEmpty()
        ) {
            val appLabel = runCatching {
                val info = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(info).toString()
            }.getOrDefault("")
            val isLocked = lockedSet.any { target ->
                val t = target.lowercase()
                (appLabel.isNotBlank() && appLabel.lowercase().contains(t)) ||
                    pkg.lowercase().contains(t.replace(" ", ""))
            }
            if (isLocked) {
                val display = appLabel.ifBlank { pkg }
                val now = System.currentTimeMillis()
                if (now - lastLockToastMs > 2500L) {
                    lastLockToastMs = now
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        runCatching {
                            android.widget.Toast.makeText(
                                applicationContext,
                                "Boss, $display lock hai! Kholne ke liye bolo: $display unlock kar do",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                goHome()
            }
        }
    }

    fun scheduleWhatsAppAutoSend(
        expectedMessage: String = "",
        onResult: ((Boolean) -> Unit)? = null
    ) {
        whatsAppTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        whatsAppSendCallback?.let { prev ->
            whatsAppSendCallback = null
            runCatching { prev.invoke(false) }
        }
        whatsAppExpectedMessage = expectedMessage.trim()
        whatsAppSendCallback = onResult
        whatsAppAutoSendDeadlineMs = System.currentTimeMillis() + 6_800L
        whatsAppSendLastCheckMs = 0L

        val retryDelays = longArrayOf(650L, 1200L, 1850L, 2600L, 3500L, 4500L, 5600L, 6400L)
        retryDelays.forEach { delayMs ->
            mainHandler.postDelayed({
                if (System.currentTimeMillis() <= whatsAppAutoSendDeadlineMs) {
                    runCatching { tryAutoTapWhatsAppSend("com.whatsapp") }
                }
            }, delayMs)
        }

        val timeoutTask = Runnable {
            val cb = whatsAppSendCallback
            if (cb != null) {
                whatsAppAutoSendDeadlineMs = 0L
                whatsAppExpectedMessage = ""
                whatsAppSendCallback = null
                runCatching { cb.invoke(false) }
            }
        }
        whatsAppTimeoutRunnable = timeoutTask
        mainHandler.postDelayed(timeoutTask, 6_950L)
    }

    fun scheduleVidmateAutoSearch(pkg: String, query: String, autoPlayFirst: Boolean = true) {
        val clean = query.trim()
        if (clean.isBlank()) {
            clearVidmateAutomation()
            return
        }
        vidmateTargetPkg = pkg
        vidmateSearchQuery = clean
        vidmateAutoPlayFirst = autoPlayFirst
        vidmateStage = VidmateStage.SEARCH_AND_PLAY
        vidmateSearchDeadlineMs = System.currentTimeMillis() + 22_000L
        vidmateLastActionMs = 0L
        vidmateSubmittedAtMs = 0L
        vidmateResultTapAttempts = 0
        val delays = longArrayOf(750L, 1450L, 2300L, 3300L, 4500L, 5900L, 7500L, 9500L, 11800L)
        delays.forEach { delayMs ->
            mainHandler.postDelayed({ runCatching { tryAutoSearchVidmate(pkg) } }, delayMs)
        }
    }

    private fun clearVidmateAutomation() {
        vidmateSearchQuery = ""
        vidmateSearchDeadlineMs = 0L
        vidmateStage = VidmateStage.NONE
        vidmateSubmittedAtMs = 0L
        vidmateResultTapAttempts = 0
    }

    fun scheduleYouTubeAutoPlay(pkg: String, query: String) {
        val clean = query.trim()
        if (clean.isBlank()) {
            youtubeAutoPlayQuery = ""
            youtubeAutoPlayDeadlineMs = 0L
            return
        }
        youtubeTargetPkg = pkg
        youtubeAutoPlayQuery = clean
        youtubeAutoPlayDeadlineMs = System.currentTimeMillis() + 14_000L
        youtubeLastActionMs = 0L
        val delays = longArrayOf(850L, 1650L, 2600L, 3700L, 5000L, 6500L)
        delays.forEach { delayMs ->
            mainHandler.postDelayed({ runCatching { tryAutoTapFirstYouTubeResult() } }, delayMs)
        }
    }

    private fun tryAutoTapWhatsAppSend(pkg: String) {
        if (System.currentTimeMillis() > whatsAppAutoSendDeadlineMs) return
        val now = System.currentTimeMillis()
        if (now - whatsAppSendLastCheckMs < 280L) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg != "com.whatsapp" && activePkg != "com.whatsapp.w4b" &&
            !pkg.startsWith("com.whatsapp")
        ) {
            return
        }
        if (activePkg != "com.whatsapp" && activePkg != "com.whatsapp.w4b") return

        // Verify we are inside a chat screen with non-empty message box before tapping Send
        val entryIds = listOf("$activePkg:id/entry", "com.whatsapp:id/entry", "com.whatsapp.w4b:id/entry")
        val entryNode = entryIds.asSequence()
            .flatMap { id -> runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrDefault(emptyList()).asSequence() }
            .firstOrNull { it.isVisibleToUser }
            ?: findFirstEditableNode(root)
        val entryText = entryNode?.text?.toString()?.trim().orEmpty()
        val hasDraftText = if (whatsAppExpectedMessage.isNotBlank()) {
            entryText.isNotBlank() && !entryText.equals("Message", ignoreCase = true)
        } else {
            true
        }
        if (!hasDraftText) return

        whatsAppSendLastCheckMs = now
        val ids = listOf("$activePkg:id/send", "com.whatsapp:id/send", "com.whatsapp.w4b:id/send")
        var sendNode: AccessibilityNodeInfo? = null
        for (viewId in ids) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrDefault(emptyList())
            val clickable = nodes.firstOrNull { node ->
                if (!node.isVisibleToUser || !node.isEnabled) return@firstOrNull false
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                !desc.contains("voice") && !desc.contains("audio") && !desc.contains("record")
            }
            if (clickable != null) {
                sendNode = clickable
                break
            }
        }
        if (sendNode == null) {
            sendNode = findWhatsAppSendFallbackNode(root)
        }

        if (sendNode != null && clickNodeOrTap(sendNode)) {
            whatsAppAutoSendDeadlineMs = 0L
            whatsAppExpectedMessage = ""
            whatsAppTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            whatsAppTimeoutRunnable = null
            val cb = whatsAppSendCallback
            whatsAppSendCallback = null
            if (cb != null) {
                mainHandler.post { runCatching { cb.invoke(true) } }
            }
        }
    }

    private fun findWhatsAppSendFallbackNode(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1200)
        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(720)
        if (node.isVisibleToUser && node.isClickable && node.isEnabled && !node.isEditable) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val inBottomRight = rect.bottom >= (screenH * 0.50f).toInt() && rect.right >= (screenW * 0.72f).toInt()
            val isSendLabel = desc == "send" || text == "send" || desc == "भेजें" || text == "भेजें" || viewId.endsWith(":id/send")
            val isVoice = desc.contains("voice") || desc.contains("record") || viewId.contains("voice")
            if (inBottomRight && isSendLabel && !isVoice) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findWhatsAppSendFallbackNode(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun tryAutoSearchVidmate(expectedPkg: String) {
        val query = vidmateSearchQuery.trim()
        if (vidmateStage == VidmateStage.NONE || query.isBlank()) return
        val now = System.currentTimeMillis()
        if (now > vidmateSearchDeadlineMs) {
            clearVidmateAutomation()
            return
        }
        if (now - vidmateLastActionMs < 480L) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg != expectedPkg && !activePkg.contains("vidmate", ignoreCase = true)) return

        when (vidmateStage) {
            VidmateStage.NONE -> return
            VidmateStage.SEARCH_AND_PLAY -> {
                val editable = findFirstEditableNode(root)
                if (editable != null) {
                    val existing = editable.text?.toString()?.trim().orEmpty()
                    val alreadyHasQuery = existing.equals(query, ignoreCase = true)
                    // If VidMate deep-link already loaded results matching our query, tap the first song right away
                    if (alreadyHasQuery && vidmateAutoPlayFirst && findFirstPlayableVidmateResult(root, query) != null) {
                        vidmateStage = VidmateStage.WAIT_AND_PLAY_FIRST
                        vidmateSubmittedAtMs = now - 1200L
                        tryAutoTapFirstVidmateResult(root, query, now)
                        return
                    }

                    vidmateLastActionMs = now
                    if (!alreadyHasQuery) {
                        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                        editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        val args = Bundle().apply {
                            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, query)
                        }
                        editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                    }
                    var submitted = false
                    val submitBtn = findVidmateSearchSubmitButton(root)
                    if (submitBtn != null) {
                        submitted = clickNodeOrTap(submitBtn)
                    }
                    if (!submitted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        submitted = editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                    }
                    if (submitted || (alreadyHasQuery && findFirstPlayableVidmateResult(root, query, requireQueryTokenMatch = true) != null)) {
                        if (vidmateAutoPlayFirst) {
                            vidmateStage = VidmateStage.WAIT_AND_PLAY_FIRST
                            vidmateSubmittedAtMs = if (submitted) now else now - 1100L
                        } else {
                            clearVidmateAutomation()
                        }
                    }
                    return
                }

                // If launched straight to search results via vidmate://search without an EditText visible, check results
                if (vidmateAutoPlayFirst && findFirstPlayableVidmateResult(root, query, requireQueryTokenMatch = true) != null) {
                    vidmateStage = VidmateStage.WAIT_AND_PLAY_FIRST
                    vidmateSubmittedAtMs = now - 1200L
                    tryAutoTapFirstVidmateResult(root, query, now)
                    return
                }

                val searchBarTrigger = findVidmateSearchBarTrigger(root)
                if (searchBarTrigger != null) {
                    vidmateLastActionMs = now
                    clickNodeOrTap(searchBarTrigger)
                }
            }

            VidmateStage.WAIT_AND_PLAY_FIRST -> {
                if (now - vidmateSubmittedAtMs < 1100L) return
                tryAutoTapFirstVidmateResult(root, query, now)
            }

            VidmateStage.CONFIRM_PLAYER_PLAY -> {
                if (now - vidmateLastActionMs < 1100L) return
                if (isVidmatePlayerVisible(root)) {
                    val overlayPlay = findVidmateOverlayPlayButton(root)
                    if (overlayPlay != null) {
                        vidmateLastActionMs = now
                        clickNodeOrTap(overlayPlay)
                    }
                    clearVidmateAutomation()
                    return
                }
                if (vidmateResultTapAttempts < 2) {
                    tryAutoTapFirstVidmateResult(root, query, now)
                } else {
                    clearVidmateAutomation()
                }
            }
        }
    }

    private fun tryAutoTapFirstVidmateResult(root: AccessibilityNodeInfo, query: String, now: Long) {
        if (isVidmatePlayerVisible(root)) {
            clearVidmateAutomation()
            return
        }
        val candidate = findFirstPlayableVidmateResult(root, query) ?: return
        vidmateLastActionMs = now
        vidmateResultTapAttempts++
        if (clickNodeOrTap(candidate)) {
            vidmateStage = VidmateStage.CONFIRM_PLAYER_PLAY
            vidmateSearchDeadlineMs = minOf(vidmateSearchDeadlineMs, now + 4500L)
        }
    }

    private fun isVidmatePlayerVisible(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 12) return false
        if (node.isVisibleToUser) {
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            if (viewId.contains("player_control") ||
                viewId.contains("video_player") ||
                viewId.contains("exo_play") ||
                viewId.contains("exo_pause") ||
                viewId.contains("ijkplayer") ||
                viewId.contains("fullscreen") ||
                desc == "pause video" ||
                desc == "pause" ||
                text == "pause"
            ) {
                return true
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            if (isVidmatePlayerVisible(child, depth + 1)) return true
        }
        return false
    }

    private fun findVidmateOverlayPlayButton(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 12) return null
        if (node.isVisibleToUser && node.isEnabled) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1200)
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val inUpperPlayerArea = rect.top in (screenH * 0.08f).toInt()..(screenH * 0.45f).toInt()
            if (inUpperPlayerArea && (desc == "play" || desc == "play video" || text == "play" || viewId.contains("iv_play") || viewId.contains("play_btn"))) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findVidmateOverlayPlayButton(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun findFirstPlayableVidmateResult(
        root: AccessibilityNodeInfo,
        query: String,
        requireQueryTokenMatch: Boolean = false
    ): AccessibilityNodeInfo? {
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1200)
        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(720)
        val headerCutoff = (screenH * 0.16f).toInt()
        val footerCutoff = (screenH * 0.88f).toInt()
        val queryTokens = query.lowercase()
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in setOf("latest", "hindi", "songs", "song", "gana", "gaana", "music", "video") }

        val scored = mutableListOf<Triple<Int, Int, AccessibilityNodeInfo>>()

        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 18) return
            if (node.isVisibleToUser && node.isEnabled) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val cls = node.className?.toString().orEmpty()
                val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                val isEditable = node.isEditable || cls.contains("EditText")
                val inBodyBounds = rect.top >= headerCutoff &&
                    rect.bottom <= footerCutoff &&
                    rect.height() >= 85 &&
                    rect.width() >= (screenW * 0.28f).toInt()
                val isScrollContainer = cls.contains("RecyclerView") || cls.contains("ListView") || cls.contains("ScrollView")

                if (!isEditable && !isScrollContainer && inBodyBounds) {
                    val ownDesc = node.contentDescription?.toString()?.trim().orEmpty()
                    val ownText = node.text?.toString()?.trim().orEmpty()
                    val aggregated = if (node.isClickable || viewId.contains("item") || viewId.contains("card") || viewId.contains("video")) {
                        collectDescendantText(node, 4).ifBlank { "$ownText $ownDesc".trim() }
                    } else {
                        "$ownText $ownDesc".trim()
                    }
                    val lower = aggregated.lowercase()

                    val isBadUi = lower.isBlank() ||
                        lower.startsWith("sponsored") ||
                        lower.contains("ad ·") ||
                        lower.contains("install") ||
                        lower.contains("open app") ||
                        lower.startsWith("shorts") ||
                        lower == "download" ||
                        lower == "downloads" ||
                        lower == "share" ||
                        lower == "subscribe" ||
                        lower == "search" ||
                        lower == "home" ||
                        lower == "trending" ||
                        lower == "music" ||
                        lower == "all" ||
                        lower == "videos" ||
                        lower == "sites" ||
                        viewId.contains("search") ||
                        viewId.contains("tab") ||
                        viewId.contains("btn_download") ||
                        viewId.contains("iv_download") ||
                        viewId.contains("clear")

                    if (!isBadUi && (node.isClickable || rect.height() >= 110)) {
                        var score = 0
                        val matchedTokens = queryTokens.count { lower.contains(it) }
                        score += matchedTokens * 40
                        if (Regex("\\b\\d{1,2}:\\d{2}\\b").containsMatchIn(lower)) score += 35
                        if (lower.contains("views") || lower.contains("ago") || lower.contains("youtube") || lower.contains("official") || lower.contains("audio") || lower.contains("lyrical") || lower.contains("full video")) {
                            score += 25
                        }
                        if (viewId.contains("video") || viewId.contains("result") || viewId.contains("thumb") || viewId.contains("cover") || viewId.contains("item") || viewId.contains("card") || viewId.contains("song")) {
                            score += 20
                        }
                        if (node.isClickable) score += 15
                        if (aggregated.length >= 16 && rect.height() >= 120) score += 15
                        if (ownText.equals("play", ignoreCase = true) || ownDesc.equals("play", ignoreCase = true)) score += 30

                        val meetsTokenRule = !requireQueryTokenMatch || queryTokens.isEmpty() || matchedTokens > 0
                        if (meetsTokenRule && score >= 40) {
                            scored.add(Triple(score, rect.top, node))
                        }
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                scan(child, depth + 1)
            }
        }

        scan(root, 0)
        // Prefer the top-most high-confidence song card in the upper/mid search list
        return scored
            .sortedWith(compareBy<Triple<Int, Int, AccessibilityNodeInfo>> { it.second / 90 }.thenByDescending { it.first })
            .firstOrNull()
            ?.third
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        val cls = node.className?.toString().orEmpty()
        if (node.isVisibleToUser && node.isEnabled && (node.isEditable || cls.contains("EditText"))) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findFirstEditableNode(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun findVidmateSearchBarTrigger(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        if (node.isVisibleToUser) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.top in 0..700 && rect.height() > 24) {
                val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                val text = node.text?.toString()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                val looksLikeSearch = viewId.contains("search") ||
                    viewId.contains("et_url") ||
                    text.contains("search") ||
                    text.contains("enter url") ||
                    desc.contains("search")
                if (looksLikeSearch) {
                    return node
                }
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findVidmateSearchBarTrigger(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun findVidmateSearchSubmitButton(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        if (node.isVisibleToUser && node.isClickable && node.isEnabled && !node.isEditable) {
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            if (text == "search" || text == "go" || text == "खोजें" ||
                desc == "search" || desc == "go" || desc == "submit" ||
                viewId.contains("btn_search") || viewId.contains("search_btn") ||
                viewId.contains("tv_search") || viewId.contains("iv_search") ||
                viewId.contains("search_go") || viewId.contains("search_submit")
            ) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findVidmateSearchSubmitButton(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun tryAutoTapFirstYouTubeResult() {
        if (youtubeAutoPlayQuery.isBlank() || System.currentTimeMillis() > youtubeAutoPlayDeadlineMs) return
        val now = System.currentTimeMillis()
        if (now - youtubeLastActionMs < 550L) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg != youtubeTargetPkg && !activePkg.contains("youtube", ignoreCase = true)) return

        if (isYouTubePlayerAlreadyVisible(root)) {
            youtubeAutoPlayQuery = ""
            youtubeAutoPlayDeadlineMs = 0L
            return
        }

        val candidate = findFirstPlayableYouTubeResult(root) ?: return
        youtubeLastActionMs = now
        if (clickNodeOrTap(candidate)) {
            youtubeAutoPlayQuery = ""
            youtubeAutoPlayDeadlineMs = 0L
        }
    }

    private fun isYouTubePlayerAlreadyVisible(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 10) return false
        if (node.isVisibleToUser) {
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            if (viewId.contains("player_control_play_pause") ||
                viewId.contains("watch_while_time_bar") ||
                desc == "pause video" ||
                desc == "minimize"
            ) {
                return true
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            if (isYouTubePlayerAlreadyVisible(child, depth + 1)) return true
        }
        return false
    }

    private fun findFirstPlayableYouTubeResult(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1200)
        val headerCutoff = (screenH * 0.14f).toInt()
        val footerCutoff = (screenH * 0.88f).toInt()
        val candidates = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()

        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 16) return
            if (node.isVisibleToUser && node.isClickable && node.isEnabled) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val cls = node.className?.toString().orEmpty()
                val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                val isScrollContainer = cls.contains("RecyclerView") || cls.contains("ScrollView")
                val inFeedBounds = rect.top >= headerCutoff &&
                    rect.bottom <= footerCutoff &&
                    rect.height() >= 110 &&
                    rect.width() >= 240

                if (!isScrollContainer && inFeedBounds) {
                    val ownDesc = node.contentDescription?.toString()?.trim().orEmpty()
                    val ownText = node.text?.toString()?.trim().orEmpty()
                    val descendant = collectDescendantText(node, 4)
                    val combined = descendant.ifBlank { "$ownText $ownDesc".trim() }
                    val lower = combined.lowercase()
                    val isAdOrShort = lower.startsWith("sponsored") ||
                        lower.contains("ad ·") ||
                        lower.startsWith("shorts") ||
                        lower.contains("shorts") && rect.height() < 260 ||
                        lower == "search" ||
                        lower == "voice search" ||
                        lower == "filters" ||
                        lower == "all" ||
                        lower == "videos" ||
                        lower == "unwatched" ||
                        lower == "watched"
                    val looksLikeVideo = !isAdOrShort && (
                        (combined.length >= 12 && (
                            lower.contains("minutes") ||
                                lower.contains("seconds") ||
                                lower.contains("views") ||
                                lower.contains("ago") ||
                                Regex("\\b\\d{1,2}:\\d{2}\\b").containsMatchIn(lower)
                            )) ||
                            viewId.contains("video_info") ||
                            viewId.contains("thumbnail") ||
                            (combined.length >= 18 && rect.height() >= 160)
                        )
                    if (looksLikeVideo) {
                        candidates.add(rect.top to node)
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                scan(child, depth + 1)
            }
        }

        scan(root, 0)
        return candidates.minByOrNull { it.first }?.second
    }

    private fun collectDescendantText(node: AccessibilityNodeInfo?, maxDepth: Int, depth: Int = 0): String {
        if (node == null || depth > maxDepth) return ""
        val parts = mutableListOf<String>()
        val t = node.text?.toString()?.trim().orEmpty()
        val d = node.contentDescription?.toString()?.trim().orEmpty()
        if (t.isNotBlank()) parts.add(t)
        if (d.isNotBlank() && !d.equals(t, ignoreCase = true)) parts.add(d)
        if (depth < maxDepth) {
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                val sub = collectDescendantText(child, maxDepth, depth + 1)
                if (sub.isNotBlank()) parts.add(sub)
            }
        }
        return parts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    }

    private fun clickNodeOrTap(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        if (clickNodeOrParent(node)) return true
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && rect.centerX() > 0 && rect.centerY() > 0) {
            return dispatchTapGesture(rect.centerX().toFloat(), rect.centerY().toFloat())
        }
        return false
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo?): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var hops = 0
        while (cur != null && hops < 5) {
            if (cur.isClickable && cur.isEnabled && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            cur = cur.parent
            hops++
        }
        return false
    }

    override fun onInterrupt() {
        // Required override
    }

    override fun onUnbind(intent: Intent?): Boolean {
        hideScreenPointer()
        if (instance === this) {
            instance = null
        }
        isServiceConnected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideScreenPointer()
        if (instance === this) {
            instance = null
        }
        isServiceConnected = false
        super.onDestroy()
    }

    data class TouchPrepareResult(
        val ready: Boolean,
        val label: String,
        val reply: String
    )

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun ensurePointerCoordinatesInitialized() {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(720).toFloat()
        val h = dm.heightPixels.coerceAtLeast(1280).toFloat()
        if (pointerX < 0f || pointerY < 0f) {
            pointerX = w * 0.5f
            pointerY = h * 0.5f
        }
        pointerX = pointerX.coerceIn(dp(24).toFloat(), (w - dp(24)).coerceAtLeast(dp(24).toFloat()))
        pointerY = pointerY.coerceIn(dp(48).toFloat(), (h - dp(48)).coerceAtLeast(dp(48).toFloat()))
    }

    fun isScreenPointerVisible(): Boolean = pointerVisible

    fun hasPendingTap(): Boolean =
        pendingTapX >= 0f && pendingTapY >= 0f && System.currentTimeMillis() <= pendingTapExpiresMs

    fun showScreenPointer(label: String? = null) {
        mainHandler.post {
            showOrUpdatePointerInternal(label)
        }
    }

    fun hideScreenPointer() {
        pointerVisible = false
        cancelPreparedTap()
        mainHandler.post {
            val view = pointerView ?: return@post
            runCatching { windowManager?.removeView(view) }
            pointerView = null
            pointerRingView = null
            pointerDotView = null
            pointerBadgeView = null
            pointerParams = null
        }
    }

    fun moveScreenPointer(direction: String, strong: Boolean = false): Pair<Float, Float> {
        ensurePointerCoordinatesInitialized()
        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(720).toFloat()
        val h = dm.heightPixels.coerceAtLeast(1280).toFloat()
        val stepY = (h * (if (strong) 0.16f else 0.09f)).coerceAtLeast(dp(64).toFloat())
        val stepX = (w * (if (strong) 0.20f else 0.12f)).coerceAtLeast(dp(56).toFloat())
        when (direction.lowercase()) {
            "up" -> pointerY -= stepY
            "down" -> pointerY += stepY
            "left" -> pointerX -= stepX
            "right" -> pointerX += stepX
        }
        pointerX = pointerX.coerceIn(dp(20).toFloat(), (w - dp(20)).coerceAtLeast(dp(20).toFloat()))
        pointerY = pointerY.coerceIn(dp(36).toFloat(), (h - dp(36)).coerceAtLeast(dp(36).toFloat()))
        if (hasPendingTap()) {
            pendingTapX = pointerX
            pendingTapY = pointerY
            pendingTapExpiresMs = System.currentTimeMillis() + 25_000L
        }
        mainHandler.post {
            showOrUpdatePointerInternal(null)
            pulsePointerRing()
        }
        return pointerX to pointerY
    }

    fun moveScreenPointerTo(x: Float, y: Float, label: String? = null) {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(720).toFloat()
        val h = dm.heightPixels.coerceAtLeast(1280).toFloat()
        pointerX = x.coerceIn(dp(16).toFloat(), (w - dp(16)).coerceAtLeast(dp(16).toFloat()))
        pointerY = y.coerceIn(dp(24).toFloat(), (h - dp(24)).coerceAtLeast(dp(24).toFloat()))
        mainHandler.post {
            showOrUpdatePointerInternal(label)
            pulsePointerRing()
        }
    }

    private fun showOrUpdatePointerInternal(label: String?) {
        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as? WindowManager).also { windowManager = it } ?: return
        ensurePointerCoordinatesInitialized()
        pointerVisible = true
        val boxSize = dp(64)
        val half = boxSize / 2

        if (pointerView == null) {
            val container = FrameLayout(this).apply {
                clipChildren = false
                clipToPadding = false
            }

            val ringBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#33FF4DA6"))
                setStroke(dp(3), Color.parseColor("#FFFF4DA6"))
            }
            val ring = View(this).apply {
                background = ringBg
            }
            pointerRingView = ring
            container.addView(ring, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))

            val dotBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF22D3EE"))
                setStroke(dp(2), Color.WHITE)
            }
            val dot = View(this).apply {
                background = dotBg
            }
            pointerDotView = dot
            container.addView(dot, FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER))

            val badgeBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#DD140910"))
                setStroke(dp(1), Color.parseColor("#CCFF4DA6"))
            }
            val badge = TextView(this).apply {
                background = badgeBg
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setPadding(dp(7), dp(2), dp(7), dp(2))
                visibility = View.GONE
            }
            pointerBadgeView = badge
            val badgeLp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            container.addView(badge, badgeLp)

            val params = WindowManager.LayoutParams(
                boxSize,
                boxSize + dp(20),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (pointerX - half).toInt()
                y = (pointerY - half).toInt()
            }

            runCatching {
                wm.addView(container, params)
                pointerView = container
                pointerParams = params
            }
        } else {
            pointerParams?.let { params ->
                params.x = (pointerX - half).toInt()
                params.y = (pointerY - half).toInt()
                runCatching { wm.updateViewLayout(pointerView, params) }
            }
        }

        pointerBadgeView?.let { badge ->
            val cleanLabel = label?.trim().orEmpty()
            if (cleanLabel.isNotBlank()) {
                badge.text = cleanLabel.take(18)
                badge.visibility = View.VISIBLE
            } else {
                badge.visibility = View.GONE
            }
        }
    }

    private fun pulsePointerRing() {
        val ring = pointerRingView ?: return
        ring.animate().cancel()
        ring.scaleX = 0.85f
        ring.scaleY = 0.85f
        ring.animate().scaleX(1.22f).scaleY(1.22f).setDuration(180L).withEndAction {
            ring.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180L).start()
        }.start()
    }

    fun prepareTapTarget(targetQuery: String): TouchPrepareResult {
        ensurePointerCoordinatesInitialized()
        val cleanTarget = targetQuery.trim()
        val root = runCatching { rootInActiveWindow }.getOrNull()

        if (cleanTarget.isBlank() || cleanTarget.equals("yahan", ignoreCase = true) || cleanTarget.equals("pointer", ignoreCase = true)) {
            pendingTapX = pointerX
            pendingTapY = pointerY
            pendingTapNode = null
            pendingTapLabel = "Yahan"
            pendingTapExpiresMs = System.currentTimeMillis() + 25_000L
            showScreenPointer("Tap Here")
            return TouchPrepareResult(
                ready = true,
                label = "Yahan",
                reply = "Yahan tap kar du Boss?"
            )
        }

        if (root != null) {
            val matched = findBestTargetNode(root, cleanTarget)
            if (matched != null) {
                val rect = Rect()
                matched.getBoundsInScreen(rect)
                val cx = rect.centerX().toFloat()
                val cy = rect.centerY().toFloat()
                val matchedLabel = matched.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: matched.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: cleanTarget
                pendingTapX = cx
                pendingTapY = cy
                pendingTapNode = matched
                pendingTapLabel = matchedLabel
                pendingTapExpiresMs = System.currentTimeMillis() + 25_000L
                moveScreenPointerTo(cx, cy, matchedLabel)
                return TouchPrepareResult(
                    ready = true,
                    label = matchedLabel,
                    reply = "Yahan tap kar du Boss?"
                )
            }
        }

        return TouchPrepareResult(
            ready = false,
            label = cleanTarget,
            reply = "Boss, screen par \"$cleanTarget\" nahi mila. Aap pointer ko move karke \"Tap kar\" bol sakte hain"
        )
    }

    fun prepareSendButtonTap(): TouchPrepareResult {
        val root = runCatching { rootInActiveWindow }.getOrNull()
        val sendNode = if (root != null) findBestSendButtonNode(root) else null
        if (sendNode != null) {
            val rect = Rect()
            sendNode.getBoundsInScreen(rect)
            val cx = rect.centerX().toFloat()
            val cy = rect.centerY().toFloat()
            pendingTapX = cx
            pendingTapY = cy
            pendingTapNode = sendNode
            pendingTapLabel = "Send"
            pendingTapExpiresMs = System.currentTimeMillis() + 25_000L
            moveScreenPointerTo(cx, cy, "Send")
            return TouchPrepareResult(
                ready = true,
                label = "Send",
                reply = "Yahan tap kar du Boss?"
            )
        }
        return TouchPrepareResult(
            ready = false,
            label = "Send",
            reply = "Boss, screen par Send button nahi mila."
        )
    }

    fun confirmAndPerformTap(): Boolean {
        val targetX: Float
        val targetY: Float
        if (hasPendingTap()) {
            targetX = pendingTapX
            targetY = pendingTapY
        } else if (pointerVisible && pointerX >= 0f && pointerY >= 0f) {
            targetX = pointerX
            targetY = pointerY
        } else {
            return false
        }
        val fallbackNode = pendingTapNode
        cancelPreparedTap()

        mainHandler.post { pulsePointerRing() }
        val gestureDispatched = dispatchTapGesture(targetX, targetY)
        if (gestureDispatched) return true
        return clickNodeOrParent(fallbackNode)
    }

    fun cancelPreparedTap() {
        pendingTapX = -1f
        pendingTapY = -1f
        pendingTapLabel = ""
        pendingTapNode = null
        pendingTapExpiresMs = 0L
    }

    private fun dispatchTapGesture(x: Float, y: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        val path = Path().apply {
            moveTo(x, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return runCatching { dispatchGesture(gesture, null, null) }.getOrDefault(false)
    }

    fun typeTextAtPointerOrBox(textToType: String, onDone: ((Boolean, String) -> Unit)? = null): Boolean {
        val cleanText = textToType.trim()
        if (cleanText.isBlank()) {
            onDone?.invoke(false, "Boss, kya type karna hai ye saaf boliye")
            return false
        }
        ensurePointerCoordinatesInitialized()
        val root = runCatching { rootInActiveWindow }.getOrNull()
        val editable = root?.let { findBestEditableNodeNearPointer(it) }
        if (editable != null) {
            val rect = Rect()
            editable.getBoundsInScreen(rect)
            val cx = rect.centerX().toFloat()
            val cy = rect.centerY().toFloat()
            moveScreenPointerTo(cx, cy, "Typing")
            editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            editable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            dispatchTapGesture(cx, cy)

            val immediateSet = injectTextIntoNode(editable, cleanText)
            if (immediateSet) {
                onDone?.invoke(true, "Type kar diya Boss: $cleanText")
                return true
            }
            mainHandler.postDelayed({
                val refreshedRoot = runCatching { rootInActiveWindow }.getOrNull()
                val target = refreshedRoot?.let { findBestEditableNodeNearPointer(it) } ?: editable
                val ok = injectTextIntoNode(target, cleanText)
                onDone?.invoke(
                    ok,
                    if (ok) "Type kar diya Boss: $cleanText" else "Boss, is box me text type nahi ho paya."
                )
            }, 220L)
            return true
        }

        // Pointer-first tap if input is inside a WebView / custom view that requires tap before FOCUS_INPUT appears
        dispatchTapGesture(pointerX, pointerY)
        showScreenPointer("Box Tap")
        mainHandler.postDelayed({
            val refreshedRoot = runCatching { rootInActiveWindow }.getOrNull()
            val focused = refreshedRoot?.let { findBestEditableNodeNearPointer(it) }
            val ok = focused != null && injectTextIntoNode(focused, cleanText)
            onDone?.invoke(
                ok,
                if (ok) "Type kar diya Boss: $cleanText" else "Boss, yahan koi type karne wala box nahi mila. Pointer ko box pe le jaakar phir boliye"
            )
        }, 280L)
        return true
    }

    private fun injectTextIntoNode(node: AccessibilityNodeInfo, text: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            return true
        }
        // Fallback: clear and paste via clipboard
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("ZoyaText", text))
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)
    }

    fun clearFocusedOrNearestText(): Boolean {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val editable = findBestEditableNodeNearPointer(root) ?: return false
        val rect = Rect()
        editable.getBoundsInScreen(rect)
        moveScreenPointerTo(rect.centerX().toFloat(), rect.centerY().toFloat(), "Clear")
        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        }
        if (editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            return true
        }
        val curLen = editable.text?.length ?: 0
        if (curLen > 0) {
            val selArgs = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, curLen)
            }
            editable.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
            return editable.performAction(AccessibilityNodeInfo.ACTION_CUT)
        }
        return false
    }

    fun performScrollGesture(scrollUp: Boolean): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(720).toFloat()
        val h = dm.heightPixels.coerceAtLeast(1280).toFloat()
        val cx = w * 0.5f
        val startY = if (scrollUp) h * 0.30f else h * 0.72f
        val endY = if (scrollUp) h * 0.74f else h * 0.28f

        var dispatched = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = Path().apply {
                moveTo(cx, startY)
                lineTo(cx, endY)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 340L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatched = runCatching { dispatchGesture(gesture, null, null) }.getOrDefault(false)
        }
        if (dispatched) return true

        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val scrollable = findFirstScrollableNode(root) ?: return false
        return scrollable.performAction(
            if (scrollUp) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        )
    }

    private fun findFirstScrollableNode(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        if (node.isVisibleToUser && node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findFirstScrollableNode(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun findBestEditableNodeNearPointer(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val focused = runCatching { root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        val all = mutableListOf<AccessibilityNodeInfo>()
        collectEditableNodes(root, all)
        if (all.isEmpty()) return focused

        if (pointerVisible && pointerX >= 0f && pointerY >= 0f) {
            val containing = all.firstOrNull { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                r.contains(pointerX.toInt(), pointerY.toInt())
            }
            if (containing != null) return containing

            return all.minByOrNull { node ->
                val r = Rect()
                node.getBoundsInScreen(r)
                hypot((r.centerX() - pointerX).toDouble(), (r.centerY() - pointerY).toDouble())
            }
        }
        return focused?.takeIf { it.isVisibleToUser && it.isEnabled } ?: all.firstOrNull()
    }

    private fun collectEditableNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>, depth: Int = 0) {
        if (node == null || depth > 16 || out.size >= 20) return
        val cls = node.className?.toString().orEmpty()
        if (node.isVisibleToUser && node.isEnabled && (node.isEditable || cls.contains("EditText"))) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            collectEditableNodes(child, out, depth + 1)
        }
    }

    private fun findBestSendButtonNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val candidates = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 16) return
            if (node.isVisibleToUser && node.isEnabled) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 20 && rect.height() > 20) {
                    val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                    val txt = node.text?.toString()?.trim()?.lowercase().orEmpty()
                    val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                    var score = 0
                    if (viewId.endsWith(":id/send") || viewId.contains("send_btn") || viewId.contains("btn_send") || viewId.contains("ib_send") || viewId.contains("message_send")) {
                        score += 120
                    } else if (viewId.contains("send")) {
                        score += 75
                    }
                    if (txt == "send" || desc == "send" || desc == "send message" || txt == "bhej" || txt == "post") {
                        score += 110
                    } else if (txt.contains("send") || desc.contains("send") || desc.contains("submit") || txt.contains("submit")) {
                        score += 70
                    }
                    if (score > 0 && (node.isClickable || hasClickableAncestor(node))) {
                        candidates.add(score to node)
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                scan(child, depth + 1)
            }
        }
        scan(root, 0)
        return candidates.maxByOrNull { it.first }?.second
    }

    private fun findBestTargetNode(root: AccessibilityNodeInfo, rawQuery: String): AccessibilityNodeInfo? {
        val q = rawQuery.trim().lowercase()
        val isPhotoQuery = q == "photo" || q == "image" || q == "pic" || q == "picture" || q == "tasveer" || q == "photu"
        val isVideoQuery = q == "video" || q == "clip" || q == "reel" || q == "movie"
        val isButtonQuery = q == "button" || q == "btn"
        val isBoxQuery = q == "box" || q == "input" || q == "search box" || q == "text box"

        val candidates = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()

        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 16) return
            if (node.isVisibleToUser && node.isEnabled) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() >= 24 && rect.height() >= 24 && rect.top >= 0) {
                    val cls = node.className?.toString()?.lowercase().orEmpty()
                    val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                    val txt = node.text?.toString()?.trim()?.lowercase().orEmpty()
                    val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                    val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        node.hintText?.toString()?.trim()?.lowercase().orEmpty()
                    } else ""
                    val clickable = node.isClickable || hasClickableAncestor(node)

                    var score = 0
                    when {
                        isPhotoQuery -> {
                            val bigVisual = rect.width() >= 90 && rect.height() >= 90
                            val looksImage = cls.contains("imageview") || viewId.contains("photo") ||
                                viewId.contains("image") || viewId.contains("thumb") ||
                                desc.contains("photo") || desc.contains("image")
                            if (bigVisual && looksImage) {
                                score += 90 + (if (clickable) 25 else 0)
                            }
                        }
                        isVideoQuery -> {
                            val bigVideo = rect.width() >= 140 && rect.height() >= 110
                            val looksVideo = viewId.contains("video") || viewId.contains("thumbnail") ||
                                viewId.contains("player") || desc.contains("video") ||
                                desc.contains("minutes") || desc.contains("seconds") ||
                                desc.contains("views") || txt.contains("video")
                            if (bigVideo && looksVideo) {
                                score += 95 + (if (clickable) 30 else 0)
                            }
                        }
                        isBoxQuery -> {
                            if (node.isEditable || cls.contains("edittext") || viewId.contains("search")) {
                                score += 110
                            }
                        }
                        isButtonQuery -> {
                            if (clickable && (cls.contains("button") || viewId.contains("btn") || txt.isNotBlank())) {
                                score += 80
                            }
                        }
                        else -> {
                            if (txt == q || desc == q) score += 140
                            else if (txt.startsWith(q) || desc.startsWith(q)) score += 110
                            else if (txt.contains(q) || desc.contains(q) || hint.contains(q) || viewId.contains(q.replace(" ", "_"))) {
                                score += 85
                            }
                            if (score > 0 && clickable) score += 30
                        }
                    }

                    if (score > 0) {
                        if (pointerVisible && pointerX >= 0f && pointerY >= 0f) {
                            val dist = hypot((rect.centerX() - pointerX).toDouble(), (rect.centerY() - pointerY).toDouble())
                            if (dist < 260.0) score += 20
                        }
                        candidates.add(score to node)
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                scan(child, depth + 1)
            }
        }

        scan(root, 0)
        return candidates.maxByOrNull { it.first }?.second
    }

    private fun hasClickableAncestor(node: AccessibilityNodeInfo?): Boolean {
        var cur = node?.parent
        var hops = 0
        while (cur != null && hops < 4) {
            if (cur.isClickable && cur.isEnabled) return true
            cur = cur.parent
            hops++
        }
        return false
    }

    fun lockDeviceScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    fun captureLiveScreenInfo(context: Context): LiveScreenSnapshot {
        val root = runCatching { rootInActiveWindow }.getOrNull()
        val pkg = root?.packageName?.toString()?.trim().orEmpty()
        val lines = mutableListOf<String>()
        if (root != null) {
            collectVisibleNodeTexts(root, lines, maxItems = 45)
        }
        val cleanLines = lines
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 2 }
            .distinct()
        val pm = context.packageManager
        val appLabel = if (pkg.isNotBlank()) {
            runCatching {
                val info = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(info).toString().ifBlank { pkg }
            }.getOrDefault(pkg)
        } else {
            "Home Screen"
        }

        val joinedAll = cleanLines.joinToString(" | ")
        val detectedDownloadPct = detectDownloadPercentFromLines(cleanLines)
        val lowerPkg = pkg.lowercase()
        val isHomeLauncher = pkg.isBlank() ||
            lowerPkg.contains("launcher") ||
            lowerPkg.contains("miui.home") ||
            lowerPkg.contains("trebuchet") ||
            lowerPkg.contains("quickstep")

        val summary = when {
            isHomeLauncher -> {
                val appHighlights = cleanLines
                    .filter { it.length in 3..22 && !it.contains(":") && !it.all { ch -> ch.isDigit() } }
                    .take(4)
                val appsList = if (appHighlights.isNotEmpty()) {
                    appHighlights.joinToString(", ")
                } else {
                    "Gallery, YouTube, WhatsApp, Instagram"
                }
                "Boss, mujhe abhi Home Screen dikh rahi hai, Home Screen par aapka Wallpaper laga hai aur Apps dikh rahe hai - $appsList"
            }
            lowerPkg.contains("youtube") -> {
                val track = cleanLines.firstOrNull {
                    it.length >= 4 && !it.equals("YouTube", ignoreCase = true) && !it.equals("Search", ignoreCase = true)
                } ?: "video player"
                "Boss, abhi YouTube khula hai, usme $track dikh raha hai"
            }
            lowerPkg.contains("whatsapp") -> {
                val contact = cleanLines.firstOrNull {
                    it.length in 2..32 && !it.equals("WhatsApp", ignoreCase = true) && !it.equals("Search", ignoreCase = true)
                } ?: "ek chat"
                "Boss, abhi WhatsApp khula hai, usme $contact ka chat dikh raha hai"
            }
            lowerPkg.contains("instagram") -> {
                val highlight = cleanLines.firstOrNull { it.length >= 3 && !it.equals("Instagram", ignoreCase = true) } ?: "feed aur reels"
                "Boss, abhi Instagram khula hai, usme $highlight dikh raha hai"
            }
            lowerPkg.contains("chrome") || lowerPkg.contains("browser") || lowerPkg.contains("firefox") -> {
                val headline = cleanLines.take(2).joinToString(" - ").ifBlank { "web page" }
                if (detectedDownloadPct != null) {
                    "Boss, abhi Chrome khula hai, isme $headline aur ${detectedDownloadPct}% Download dikh raha hai"
                } else {
                    "Boss, abhi Chrome khula hai, usme $headline dikh raha hai"
                }
            }
            lowerPkg.contains("gallery") || lowerPkg.contains("photos") -> {
                "Boss, abhi Gallery khuli hai, usme aapki photos aur screenshots dikh rahe hai"
            }
            else -> {
                val snippet = cleanLines.take(3).joinToString(", ").ifBlank { "active screen content" }
                "Boss, abhi $appLabel khula hai, usme $snippet dikh raha hai"
            }
        }

        val pageText = if (cleanLines.isEmpty()) {
            "Boss, abhi $appLabel screen par koi readable text nahi mila."
        } else {
            val excerpt = cleanLines.take(5).joinToString(". ")
            "Boss, is page par yeh likha hai: $excerpt"
        }

        return LiveScreenSnapshot(
            packageName = pkg,
            appLabel = appLabel,
            visibleLines = cleanLines,
            summary = summary,
            pageText = pageText,
            detectedDownloadPercent = detectedDownloadPct
        )
    }

    fun captureScreenshotBitmap(onResult: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onResult(null)
            return
        }
        runCatching {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        val copy = runCatching {
                            val hwBitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                            val soft = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                            hwBitmap?.recycle()
                            soft
                        }.getOrNull()
                        runCatching { buffer.close() }
                        onResult(copy)
                    }

                    override fun onFailure(errorCode: Int) {
                        onResult(null)
                    }
                }
            )
        }.onFailure {
            onResult(null)
        }
    }

    private fun collectVisibleNodeTexts(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        maxItems: Int,
        depth: Int = 0
    ) {
        if (node == null || out.size >= maxItems || depth > 14) return
        if (node.isVisibleToUser) {
            val txt = node.text?.toString()?.trim().orEmpty()
            if (txt.isNotBlank() && txt.length <= 140) {
                out.add(txt)
            } else {
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                if (desc.isNotBlank() && desc.length <= 120) {
                    out.add(desc)
                }
            }
        }
        val count = node.childCount
        for (i in 0 until count) {
            if (out.size >= maxItems) break
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            collectVisibleNodeTexts(child, out, maxItems, depth + 1)
            @Suppress("DEPRECATION")
            runCatching { child.recycle() }
        }
    }

    private fun detectDownloadPercentFromLines(lines: List<String>): Int? {
        val joined = lines.joinToString(" ")
        if (!joined.contains("download", ignoreCase = true) &&
            !joined.contains("downloading", ignoreCase = true)
        ) {
            return null
        }
        val pctMatch = Regex("\\b(100|[1-9]?[0-9])\\s*%").find(joined)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return pctMatch?.coerceIn(0, 100)
    }

    data class PlayStoreScreenProgress(
        val inPlayStore: Boolean,
        val percent: Int?,
        val isDownloading: Boolean,
        val isCompleted: Boolean
    )

    fun readPlayStoreAppScreenState(targetAppName: String): PlayStoreScreenProgress {
        val root = runCatching { rootInActiveWindow }.getOrNull()
            ?: return PlayStoreScreenProgress(false, null, false, false)
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg != "com.android.vending") {
            return PlayStoreScreenProgress(false, null, false, false)
        }
        val lines = mutableListOf<String>()
        collectVisibleNodeTexts(root, lines, maxItems = 45)
        val clean = lines.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotBlank() }
        val joined = clean.joinToString(" ")
        val targetMatch = targetAppName.isBlank() ||
            joined.contains(targetAppName, ignoreCase = true) ||
            clean.any { it.contains(targetAppName.split(" ").firstOrNull().orEmpty(), ignoreCase = true) }
        if (!targetMatch) {
            return PlayStoreScreenProgress(true, null, false, false)
        }
        val pct = Regex("\\b(100|[1-9]?[0-9])\\s*%").find(joined)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val hasDownloadingWords = Regex("(?i)\\b(downloading|pending|installing|cancel|verifying)\\b").containsMatchIn(joined)
        val hasOpenOrPlay = clean.any {
            it.equals("Open", ignoreCase = true) ||
                it.equals("Play", ignoreCase = true) ||
                it.equals("Uninstall", ignoreCase = true)
        }
        val hasInstallBtn = clean.any { it.equals("Install", ignoreCase = true) }
        val isCompleted = hasOpenOrPlay && !hasInstallBtn && !hasDownloadingWords
        return PlayStoreScreenProgress(
            inPlayStore = true,
            percent = pct?.coerceIn(0, 100),
            isDownloading = hasDownloadingWords || pct != null,
            isCompleted = isCompleted
        )
    }

    companion object {
        @Volatile
        var instance: ZoyaAccessibilityService? = null
            private set

        @Volatile
        var isServiceConnected: Boolean = false
            private set

        @Volatile
        var lockedAppNames: Set<String> = emptySet()

        @Volatile
        private var lastLockToastMs: Long = 0L
    }
}
