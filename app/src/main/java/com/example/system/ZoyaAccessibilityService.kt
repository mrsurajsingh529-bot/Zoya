package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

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
    private var vidmateTargetPkg: String = ""

    @Volatile
    private var vidmateSearchQuery: String = ""

    @Volatile
    private var vidmateSearchDeadlineMs: Long = 0L

    @Volatile
    private var vidmateLastActionMs: Long = 0L

    @Volatile
    private var youtubeTargetPkg: String = ""

    @Volatile
    private var youtubeAutoPlayQuery: String = ""

    @Volatile
    private var youtubeAutoPlayDeadlineMs: Long = 0L

    @Volatile
    private var youtubeLastActionMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isServiceConnected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        val now = System.currentTimeMillis()
        if ((pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b") &&
            now <= whatsAppAutoSendDeadlineMs
        ) {
            tryAutoTapWhatsAppSend(pkg)
        }
        if (vidmateSearchQuery.isNotBlank() &&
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

    fun scheduleWhatsAppAutoSend() {
        whatsAppAutoSendDeadlineMs = System.currentTimeMillis() + 7_000L
    }

    fun scheduleVidmateAutoSearch(pkg: String, query: String) {
        val clean = query.trim()
        if (clean.isBlank()) {
            vidmateSearchQuery = ""
            vidmateSearchDeadlineMs = 0L
            return
        }
        vidmateTargetPkg = pkg
        vidmateSearchQuery = clean
        vidmateSearchDeadlineMs = System.currentTimeMillis() + 14_000L
        vidmateLastActionMs = 0L
        mainHandler.postDelayed({ runCatching { tryAutoSearchVidmate(pkg) } }, 850L)
        mainHandler.postDelayed({ runCatching { tryAutoSearchVidmate(pkg) } }, 1750L)
        mainHandler.postDelayed({ runCatching { tryAutoSearchVidmate(pkg) } }, 2800L)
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
        youtubeAutoPlayDeadlineMs = System.currentTimeMillis() + 12_000L
        youtubeLastActionMs = 0L
        mainHandler.postDelayed({ runCatching { tryAutoTapFirstYouTubeResult() } }, 1050L)
        mainHandler.postDelayed({ runCatching { tryAutoTapFirstYouTubeResult() } }, 2100L)
        mainHandler.postDelayed({ runCatching { tryAutoTapFirstYouTubeResult() } }, 3300L)
    }

    private fun tryAutoTapWhatsAppSend(pkg: String) {
        val root = rootInActiveWindow ?: return
        val ids = listOf("$pkg:id/send", "com.whatsapp:id/send", "com.whatsapp.w4b:id/send")
        for (viewId in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            val clickable = nodes.firstOrNull { it.isClickable && it.isEnabled }
            if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                whatsAppAutoSendDeadlineMs = 0L
                return
            }
        }
    }

    private fun tryAutoSearchVidmate(expectedPkg: String) {
        val query = vidmateSearchQuery.trim()
        if (query.isBlank() || System.currentTimeMillis() > vidmateSearchDeadlineMs) return
        val now = System.currentTimeMillis()
        if (now - vidmateLastActionMs < 450L) return

        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg != expectedPkg && !activePkg.contains("vidmate", ignoreCase = true)) return

        val editable = findFirstEditableNode(root)
        if (editable != null) {
            vidmateLastActionMs = now
            val existing = editable.text?.toString()?.trim().orEmpty()
            if (!existing.equals(query, ignoreCase = true)) {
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
                submitted = submitBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            if (!submitted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                submitted = editable.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            if (submitted || existing.equals(query, ignoreCase = true)) {
                vidmateSearchQuery = ""
                vidmateSearchDeadlineMs = 0L
            }
            return
        }

        val searchBarTrigger = findVidmateSearchBarTrigger(root)
        if (searchBarTrigger != null) {
            vidmateLastActionMs = now
            clickNodeOrParent(searchBarTrigger)
        }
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
            if (text == "search" || text == "go" || desc == "search" ||
                viewId.contains("btn_search") || viewId.contains("search_btn") ||
                viewId.contains("iv_search") || viewId.contains("search_go")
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
        if (clickNodeOrParent(candidate)) {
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

    private fun findFirstPlayableYouTubeResult(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        if (node.isVisibleToUser && node.isClickable && node.isEnabled) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val text = node.text?.toString()?.trim().orEmpty()
            val combined = "$text $desc".trim()
            val lower = combined.lowercase()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val isHeaderOrChip = rect.top < 250 || rect.height() < 120 || rect.width() < 280
            val isAdOrShort = lower.startsWith("sponsored") ||
                lower.contains("ad ·") ||
                lower.startsWith("shorts") ||
                lower == "search" ||
                lower == "voice search" ||
                lower == "filters"
            val looksLikeVideo = !isHeaderOrChip && !isAdOrShort && (
                (combined.length >= 14 && (lower.contains("minutes") || lower.contains("seconds") || lower.contains("views") || lower.contains("ago") || Regex("\\b\\d+:\\d{2}\\b").containsMatchIn(lower))) ||
                    viewId.contains("video_info") ||
                    viewId.contains("thumbnail") ||
                    (combined.length >= 22 && rect.height() >= 180)
                )
            if (looksLikeVideo) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            val found = findFirstPlayableYouTubeResult(child, depth + 1)
            if (found != null) return found
        }
        return null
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
        if (instance === this) {
            instance = null
        }
        isServiceConnected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        isServiceConnected = false
        super.onDestroy()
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
