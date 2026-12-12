package com.example.system

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ZoyaCrashHandler
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Riya-style compact 54dp rounded-square floating dock overlay with a direct floating mic button
 * and an in-place expandable mini voice & text bar so user can speak or type over WhatsApp,
 * YouTube, Games, or any app without leaving the active app screen.
 */
class FloatingOrbService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val orbExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        ZoyaCrashHandler.recordError(
            context = applicationContext,
            sourceTag = "FloatingOrbService.Coroutine",
            throwable = throwable,
            showToastMessage = "Overlay error: ${throwable.localizedMessage ?: "Failed"}"
        )
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + orbExceptionHandler)

    private lateinit var prefs: ZoyaPreferences
    private var currentState: ZoyaUiState = ZoyaUiState()
    private var prefsJob: Job? = null

    private var windowManager: WindowManager? = null

    // Compact Riya-style 54dp floating dock icon
    private var orbRoot: FrameLayout? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var orbBorderFrame: FrameLayout? = null
    private var orbBorderDrawable: GradientDrawable? = null
    private var orbAvatarImage: ImageView? = null
    private var orbStatusDot: View? = null
    private var orbStatusDotDrawable: GradientDrawable? = null

    // Expandable in-place overlay bar (stays over current app — never forces leaving app)
    private var overlayPanelRoot: FrameLayout? = null
    private var overlayStatusText: TextView? = null
    private var overlayReplyText: TextView? = null
    private var overlayMicBtn: TextView? = null
    private var overlayMicBg: GradientDrawable? = null
    private var overlayInput: EditText? = null

    private var menuBackdrop: FrameLayout? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var snapAnimator: ValueAnimator? = null

    private var latestOverlayStatus: String = "Hey Siri bol kar commands do..."
    private var latestOverlayReply: String = ""

    override fun onCreate() {
        super.onCreate()
        ZoyaCrashHandler.install(applicationContext)
        isOrbServiceRunning = true
        activeInstance = this
        prefs = ZoyaPreferences(applicationContext)
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager

        createNotificationChannel()
        startOrbForeground()

        prefsJob = serviceScope.launch {
            prefs.stateFlow.collectLatest { state ->
                val avatarChanged = state.selectedAvatarId != currentState.selectedAvatarId
                val micChanged = isMicActive(state) != isMicActive(currentState)
                currentState = state

                if (!state.floatingOrbOverlay) {
                    removeAllOverlays()
                    stopSelf()
                    return@collectLatest
                }

                if (!Settings.canDrawOverlays(this@FloatingOrbService)) {
                    removeAllOverlays()
                    return@collectLatest
                }

                if (orbRoot == null) {
                    showOrbOverlay()
                } else {
                    if (avatarChanged) updateAvatarImage()
                    if (micChanged) applyDockVisualState()
                }

                updateNotification()

                if (isMicActive(state) && !ZoyaVoiceService.isServiceRunning && hasRecordAudioPermission()) {
                    ZoyaVoiceService.startStandbyOrListeningFromBackground(applicationContext)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startOrbForeground()
        when (intent?.action) {
            ACTION_STOP_ORB -> {
                removeAllOverlays()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ORB, ACTION_REFRESH_ORB -> {
                if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this)) {
                    if (orbRoot == null || orbRoot?.isAttachedToWindow != true) {
                        if (orbRoot != null) removeAllOverlays()
                        showOrbOverlay()
                    } else {
                        applyDockVisualState()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep floating overlay & voice alive even when user plays heavy games or clears recents
        if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this)) {
            scheduleOverlayRestartFallback()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isOrbServiceRunning = false
        if (activeInstance === this) activeInstance = null
        mainHandler.removeCallbacksAndMessages(null)
        prefsJob?.cancel()
        removeAllOverlays()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun scheduleOverlayRestartFallback() {
        runCatching {
            val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(this, ZoyaVoiceRestartReceiver::class.java).apply {
                action = ZoyaVoiceRestartReceiver.ACTION_RESTART_VOICE_SERVICE
            }
            val pending = PendingIntent.getBroadcast(
                this,
                4802,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 1200L,
                pending
            )
        }
    }

    private fun isMicActive(state: ZoyaUiState): Boolean {
        return state.alwaysListeningEnabled || state.wakeWordEnabled
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zoya Floating Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Zoya floating icon visible over WhatsApp, YouTube, Games and all apps"
                setShowBadge(false)
                setSound(null, null)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HOME_CHAT, true)
        }
        val pending = PendingIntent.getActivity(
            this,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val charName = currentState.assistantName.ifBlank { "Zoya" }
        val text = if (isMicActive(currentState)) {
            "Zoya Active Hai • Tap icon to talk or type in-place"
        } else {
            "$charName Floating Icon Ready • Tap to expand"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("$charName Floating Dock")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pending)
            .build()
    }

    private fun startOrbForeground() {
        val notification = buildNotification()
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun showOrbOverlay() {
        if (orbRoot != null || !Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return

        // Compact Riya-style 54dp rounded-square dock icon (no circle bloat)
        val dockPx = dp(54)
        val dotPx = dp(9)
        val cornerPx = dp(16).toFloat()

        val root = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        val borderDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(Color.parseColor("#FF140C12"))
            setStroke(dp(2), Color.parseColor("#FFFF4DA6"))
        }
        orbBorderDrawable = borderDrawable

        val borderFrame = FrameLayout(this).apply {
            background = borderDrawable
            elevation = dp(8).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerPx)
                }
            }
            clipToOutline = true
        }
        orbBorderFrame = borderFrame

        val avatarSpec = ZoyaCatalogs.getAvatar(currentState.selectedAvatarId)
        val avatarView = ImageView(this).apply {
            setImageResource(avatarSpec.drawableRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            val innerRadius = dp(14).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, innerRadius)
                }
            }
            clipToOutline = true
        }
        orbAvatarImage = avatarView

        val inset = dp(2)
        borderFrame.addView(
            avatarView,
            FrameLayout.LayoutParams(
                dockPx - inset * 2,
                dockPx - inset * 2,
                Gravity.CENTER
            )
        )

        root.addView(borderFrame, FrameLayout.LayoutParams(dockPx, dockPx, Gravity.CENTER))

        // Crisp 9dp live status dot at top-right corner
        val dotDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#10B981"))
            setStroke(dp(1) + 1, Color.WHITE)
        }
        orbStatusDotDrawable = dotDrawable
        val dotView = View(this).apply {
            background = dotDrawable
            elevation = dp(10).toFloat()
        }
        orbStatusDot = dotView
        val dotParams = FrameLayout.LayoutParams(dotPx, dotPx, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(2)
            marginEnd = dp(2)
        }
        root.addView(dotView, dotParams)

        // Direct 18dp floating mic button badge at bottom-right for 1-tap voice listening over any app
        val micBadgePx = dp(18)
        val micBadgeBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#FFEC4899"))
            setStroke(dp(1), Color.WHITE)
        }
        val micBadgeView = TextView(this).apply {
            text = "🎙"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            gravity = Gravity.CENTER
            background = micBadgeBg
            elevation = dp(10).toFloat()
            setOnClickListener {
                triggerVoiceInPlace()
            }
        }
        val micBadgeParams = FrameLayout.LayoutParams(micBadgePx, micBadgePx, Gravity.BOTTOM or Gravity.END).apply {
            bottomMargin = dp(1)
            marginEnd = dp(1)
        }
        root.addView(micBadgeView, micBadgeParams)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val displayMetrics = resources.displayMetrics
        val posPrefs = getSharedPreferences(POS_PREFS_NAME, Context.MODE_PRIVATE)
        val defaultX = displayMetrics.widthPixels - dockPx - dp(10)
        val defaultY = (displayMetrics.heightPixels * 0.56f).toInt()
        val savedX = posPrefs.getInt(KEY_POS_X, defaultX)
            .coerceIn(dp(6), (displayMetrics.widthPixels - dockPx - dp(6)).coerceAtLeast(dp(6)))
        val savedY = posPrefs.getInt(KEY_POS_Y, defaultY)
            .coerceIn(dp(32), (displayMetrics.heightPixels - dockPx - dp(48)).coerceAtLeast(dp(32)))

        val params = WindowManager.LayoutParams(
            dockPx,
            dockPx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var hasMoved = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!hasMoved && orbRoot != null) {
                longPressTriggered = true
                root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                showLongPressMenu()
            }
        }

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    hasMoved = false
                    longPressTriggered = false
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, 480L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (!hasMoved && (abs(dx) > dp(7) || abs(dy) > dp(7))) {
                        hasMoved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (hasMoved) {
                        val maxX = (displayMetrics.widthPixels - dockPx - dp(6)).coerceAtLeast(dp(6))
                        val maxY = (displayMetrics.heightPixels - dockPx - dp(36)).coerceAtLeast(dp(32))
                        params.x = (initialX + dx.toInt()).coerceIn(dp(6), maxX)
                        params.y = (initialY + dy.toInt()).coerceIn(dp(24), maxY)
                        runCatching { wm.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (hasMoved) {
                        snapDockToNearestEdge(root, params, dockPx)
                    } else if (!longPressTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        onDockIconTapped()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(root, params)
            orbRoot = root
            orbParams = params
            applyDockVisualState()
        }
    }

    private fun snapDockToNearestEdge(root: FrameLayout, params: WindowManager.LayoutParams, dockPx: Int) {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val leftX = dp(8)
        val rightX = (screenW - dockPx - dp(8)).coerceAtLeast(leftX)
        val targetX = if (params.x + dockPx / 2 < screenW / 2) leftX else rightX

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 200L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { wm.updateViewLayout(root, params) }
            }
            start()
        }
        getSharedPreferences(POS_PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_POS_X, targetX)
            .putInt(KEY_POS_Y, params.y)
            .apply()
    }

    private fun onDockIconTapped() {
        try {
            dismissMenu()
            orbRoot?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            if (overlayPanelRoot != null) {
                dismissInPlacePanel()
            } else {
                showInPlaceOverlayPanel()
            }
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "FloatingOrbService.onDockIconTapped",
                throwable = t,
                showToastMessage = "Overlay error: ${t.localizedMessage ?: "Failed"}"
            )
        }
    }

    private fun showInPlaceOverlayPanel() {
        if (overlayPanelRoot != null || !Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return
        val curParams = orbParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val panelWidth = dp(304).coerceAtMost(screenW - dp(24))
        val charName = currentState.assistantName.ifBlank { "Zoya" }
        val avatarSpec = ZoyaCatalogs.getAvatar(currentState.selectedAvatarId)

        val outerContainer = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#F5150B11"))
            setStroke(dp(1) + 1, Color.parseColor("#CCFF4DA6"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dp(14).toFloat()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
        }

        // Top bar: mini Riya icon + title + Mic + Open Full App + Minimize
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val thumbRadius = dp(8).toFloat()
        val thumbView = ImageView(this).apply {
            setImageResource(avatarSpec.drawableRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, thumbRadius)
                }
            }
            clipToOutline = true
        }
        headerRow.addView(thumbView, LinearLayout.LayoutParams(dp(26), dp(26)).apply {
            marginEnd = dp(8)
        })

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val titleText = TextView(this).apply {
            text = "$charName • iPhone Siri Mode"
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            maxLines = 1
        }
        val statusView = TextView(this).apply {
            text = latestOverlayStatus
            setTextColor(Color.parseColor("#FFF472B6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        overlayStatusText = statusView
        titleCol.addView(titleText)
        titleCol.addView(statusView)
        headerRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // Quick Mic trigger inside overlay
        val micBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(if (orbIsListening) Color.parseColor("#38FF4DA6") else Color.parseColor("#24FFFFFF"))
            setStroke(dp(1), Color.parseColor("#AAFF4DA6"))
        }
        overlayMicBg = micBg
        val micBtn = TextView(this).apply {
            text = "🎙️"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = micBg
            setPadding(dp(7), dp(4), dp(7), dp(4))
            setOnClickListener {
                triggerVoiceInPlace()
            }
        }
        overlayMicBtn = micBtn
        headerRow.addView(micBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
        })

        // Optional Open Full App icon
        val openFullBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(Color.parseColor("#1FFFFFFF"))
        }
        val openFullBtn = TextView(this).apply {
            text = "↗"
            setTextColor(Color.parseColor("#FFE5E7EB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = openFullBg
            setPadding(dp(8), dp(3), dp(8), dp(4))
            setOnClickListener {
                dismissInPlacePanel()
                openZoyaMainChat()
            }
        }
        headerRow.addView(openFullBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
        })

        // Minimize panel (stays in current app)
        val minBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(Color.parseColor("#1FFFFFFF"))
        }
        val closePanelBtn = TextView(this).apply {
            text = "✖"
            setTextColor(Color.parseColor("#FFFF6B8B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            background = minBg
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                dismissInPlacePanel()
            }
        }
        headerRow.addView(closePanelBtn)
        card.addView(headerRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Live reply box (hidden until first reply arrives)
        val replyBoxBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#1EFFFFFF"))
        }
        val replyTextView = TextView(this).apply {
            text = latestOverlayReply
            visibility = if (latestOverlayReply.isNotBlank()) View.VISIBLE else View.GONE
            setTextColor(Color.parseColor("#FFFCE7F3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
            background = replyBoxBg
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }
        overlayReplyText = replyTextView
        card.addView(replyTextView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // Input bar: type & send directly over WhatsApp/YouTube/Game without leaving app
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val inputBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#FF22131B"))
            setStroke(dp(1), Color.parseColor("#55FF4DA6"))
        }
        val editText = EditText(this).apply {
            hint = "Zoya ko likh kar bolo..."
            setHintTextColor(Color.parseColor("#FF9CA3AF"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = inputBg
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, actionId, event ->
                val isSend = actionId == EditorInfo.IME_ACTION_SEND ||
                    (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                if (isSend) {
                    submitOverlayText()
                    true
                } else {
                    false
                }
            }
        }
        overlayInput = editText
        inputRow.addView(editText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        })

        val sendBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#FFFF4DA6"))
        }
        val sendBtn = TextView(this).apply {
            text = "➤"
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = sendBg
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                submitOverlayText()
            }
        }
        inputRow.addView(sendBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        card.addView(inputRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        outerContainer.addView(card, FrameLayout.LayoutParams(panelWidth, FrameLayout.LayoutParams.WRAP_CONTENT))

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val panelX = ((screenW - panelWidth) / 2).coerceAtLeast(dp(12))
        val panelY = (curParams.y - dp(80)).coerceIn(dp(44), (screenH - dp(240)).coerceAtLeast(dp(44)))

        val panelParams = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = panelX
            y = panelY
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        outerContainer.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                hideSoftKeyboard()
                true
            } else {
                false
            }
        }

        runCatching {
            wm.addView(outerContainer, panelParams)
            overlayPanelRoot = outerContainer
        }
    }

    private fun triggerVoiceInPlace() {
        try {
            if (!hasRecordAudioPermission()) {
                val permIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(ZoyaVoiceService.EXTRA_REQUEST_AUDIO_PERMISSION, true)
                }
                startActivity(permIntent)
                return
            }
            hideSoftKeyboard()
            updateOverlayStatus("Bolo, sun rahi hu...")
            serviceScope.launch {
                try {
                    if (!isMicActive(currentState)) {
                        val updated = currentState.copy(
                            wakeWordEnabled = true,
                            alwaysListeningEnabled = true
                        )
                        currentState = updated
                        prefs.saveSettings(updated)
                    }
                    ZoyaVoiceService.sendOrbTap(applicationContext)
                } catch (t: Throwable) {
                    ZoyaCrashHandler.recordError(
                        context = applicationContext,
                        sourceTag = "FloatingOrbService.triggerVoiceInPlaceCoroutine",
                        throwable = t,
                        showToastMessage = "Mic error: ${t.localizedMessage ?: "Failed"}"
                    )
                }
            }
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "FloatingOrbService.triggerVoiceInPlace",
                throwable = t,
                showToastMessage = "Mic error: ${t.localizedMessage ?: "Failed"}"
            )
        }
    }

    private fun submitOverlayText() {
        try {
            val text = overlayInput?.text?.toString()?.trim().orEmpty()
            if (text.isBlank()) return
            overlayInput?.setText("")
            hideSoftKeyboard()
            updateOverlayStatus("Soch rahi hu...")
            // Runs directly in ZoyaVoiceService WITHOUT opening MainActivity or leaving user's app!
            ZoyaVoiceService.processTextInPlace(applicationContext, text)
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "FloatingOrbService.submitOverlayText",
                throwable = t,
                showToastMessage = "Command error: ${t.localizedMessage ?: "Failed"}"
            )
        }
    }

    private fun hideSoftKeyboard() {
        runCatching {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            overlayInput?.windowToken?.let { token ->
                imm?.hideSoftInputFromWindow(token, 0)
            }
            overlayInput?.clearFocus()
        }
    }

    private fun updateOverlayStatus(status: String) {
        val clean = status.trim()
        if (clean.isBlank()) return
        latestOverlayStatus = clean
        overlayStatusText?.text = clean
    }

    private fun updateOverlayReply(reply: String) {
        val clean = reply.trim()
        if (clean.isBlank()) return
        latestOverlayReply = clean
        latestOverlayStatus = "Zoya replied"
        overlayStatusText?.text = latestOverlayStatus
        overlayReplyText?.let { tv ->
            tv.text = clean
            tv.visibility = View.VISIBLE
        }
    }

    private fun dismissInPlacePanel() {
        hideSoftKeyboard()
        val panel = overlayPanelRoot ?: return
        runCatching { windowManager?.removeView(panel) }
        overlayPanelRoot = null
        overlayStatusText = null
        overlayReplyText = null
        overlayMicBtn = null
        overlayMicBg = null
        overlayInput = null
    }

    private fun openZoyaMainChat() {
        dismissMenu()
        dismissInPlacePanel()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HOME_CHAT, true)
        }
        runCatching { startActivity(intent) }
    }

    private fun showLongPressMenu() {
        if (menuBackdrop != null) return
        val wm = windowManager ?: return
        val curParams = orbParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#33000000"))
            setOnClickListener { dismissMenu() }
        }

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#F4160C12"))
            setStroke(dp(1), Color.parseColor("#AAFF4DA6"))
        }

        val menuCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dp(14).toFloat()
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = true
        }

        val speakNowRow = TextView(this).apply {
            text = "🎙️  Tap to Speak Now"
            setTextColor(Color.parseColor("#FFF472B6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(10), dp(9), dp(12), dp(9))
            setOnClickListener {
                dismissMenu()
                triggerVoiceInPlace()
            }
        }

        val divSpeak = View(this).apply { setBackgroundColor(Color.parseColor("#22FFFFFF")) }

        val askHereRow = TextView(this).apply {
            text = "⌨️  Type / Talk Here"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(10), dp(9), dp(12), dp(9))
            setOnClickListener {
                dismissMenu()
                showInPlaceOverlayPanel()
            }
        }

        val div0 = View(this).apply { setBackgroundColor(Color.parseColor("#22FFFFFF")) }

        val openAppRow = TextView(this).apply {
            text = "💬  Open Zoya App"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(10), dp(9), dp(12), dp(9))
            setOnClickListener {
                openZoyaMainChat()
            }
        }

        val dividerTop = View(this).apply { setBackgroundColor(Color.parseColor("#22FFFFFF")) }

        val micCurrentlyOn = isMicActive(currentState)
        val micToggleRow = TextView(this).apply {
            text = if (micCurrentlyOn) "🎙️  Siri Mic OFF" else "🎙️  Siri Mic ON"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(10), dp(9), dp(12), dp(9))
            setOnClickListener {
                dismissMenu()
                toggleMicFromDock()
            }
        }

        val divider = View(this).apply { setBackgroundColor(Color.parseColor("#22FFFFFF")) }

        val closeOrbRow = TextView(this).apply {
            text = "✖  Hide Floating Icon"
            setTextColor(Color.parseColor("#FFFF6B8B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(10), dp(9), dp(12), dp(9))
            setOnClickListener {
                dismissMenu()
                closeDockFromMenu()
            }
        }

        menuCard.addView(speakNowRow)
        menuCard.addView(divSpeak, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(askHereRow)
        menuCard.addView(div0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(openAppRow)
        menuCard.addView(dividerTop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(micToggleRow)
        menuCard.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(closeOrbRow)

        val menuWidth = dp(182)
        val onRightHalf = curParams.x > screenW / 2
        val menuX = if (onRightHalf) {
            (curParams.x - menuWidth - dp(8)).coerceAtLeast(dp(12))
        } else {
            (curParams.x + dp(62)).coerceAtMost((screenW - menuWidth - dp(12)).coerceAtLeast(dp(12)))
        }
        val menuY = curParams.y.coerceIn(dp(40), (screenH - dp(190)).coerceAtLeast(dp(40)))

        val cardParams = FrameLayout.LayoutParams(menuWidth, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START
            leftMargin = menuX
            topMargin = menuY
        }
        backdrop.addView(menuCard, cardParams)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val backdropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            wm.addView(backdrop, backdropParams)
            menuBackdrop = backdrop
        }
    }

    private fun dismissMenu() {
        val view = menuBackdrop ?: return
        runCatching { windowManager?.removeView(view) }
        menuBackdrop = null
    }

    private fun toggleMicFromDock() {
        val nextMicOn = !isMicActive(currentState)
        serviceScope.launch {
            if (nextMicOn && !hasRecordAudioPermission()) {
                val permIntent = Intent(this@FloatingOrbService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(ZoyaVoiceService.EXTRA_REQUEST_AUDIO_PERMISSION, true)
                }
                runCatching { startActivity(permIntent) }
                return@launch
            }
            val updated = currentState.copy(
                alwaysListeningEnabled = nextMicOn,
                wakeWordEnabled = nextMicOn
            )
            currentState = updated
            prefs.saveSettings(updated)
            applyDockVisualState()
            updateNotification()
            if (nextMicOn) {
                ZoyaVoiceService.sendAction(applicationContext, ZoyaVoiceService.ACTION_START_LISTENING)
            } else {
                ZoyaVoiceService.sendAction(applicationContext, ZoyaVoiceService.ACTION_STOP_LISTENING)
            }
        }
    }

    private fun closeDockFromMenu() {
        serviceScope.launch {
            val updated = currentState.copy(floatingOrbOverlay = false)
            currentState = updated
            prefs.saveSettings(updated)
            removeAllOverlays()
            stopSelf()
        }
    }

    private fun updateAvatarImage() {
        val avatarSpec = ZoyaCatalogs.getAvatar(currentState.selectedAvatarId)
        orbAvatarImage?.setImageResource(avatarSpec.drawableRes)
    }

    private fun applyDockVisualState() {
        val micOn = isMicActive(currentState)
        val speaking = orbIsSpeaking
        val listening = micOn && (orbIsListening || hasRecordAudioPermission())
        val sleeping = !speaking && !listening

        pulseAnimator?.cancel()

        when {
            speaking -> {
                orbRoot?.animate()?.scaleX(1.04f)?.scaleY(1.04f)?.alpha(1.0f)?.setDuration(180L)?.start()
                orbAvatarImage?.alpha = 1.0f
                orbBorderDrawable?.setStroke(dp(2) + 1, Color.parseColor("#FFFF6A1A"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#FFFF6A1A"))

                orbBorderFrame?.let { frame ->
                    pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                        frame,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.07f, 1.0f),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.07f, 1.0f)
                    ).apply {
                        duration = 750L
                        repeatCount = ObjectAnimator.INFINITE
                        interpolator = AccelerateDecelerateInterpolator()
                        start()
                    }
                }
                overlayMicBg?.setColor(Color.parseColor("#44FF6A1A"))
            }
            listening -> {
                orbRoot?.animate()?.scaleX(1.0f)?.scaleY(1.0f)?.alpha(1.0f)?.setDuration(200L)?.start()
                orbAvatarImage?.alpha = 1.0f
                orbBorderDrawable?.setStroke(dp(2), Color.parseColor("#FFFF4DA6"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#10B981"))

                orbBorderFrame?.let { frame ->
                    pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                        frame,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.04f, 1.0f),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.04f, 1.0f)
                    ).apply {
                        duration = 1900L
                        repeatCount = ObjectAnimator.INFINITE
                        interpolator = AccelerateDecelerateInterpolator()
                        start()
                    }
                }
                overlayMicBg?.setColor(Color.parseColor("#38FF4DA6"))
            }
            else -> {
                orbRoot?.animate()?.scaleX(0.86f)?.scaleY(0.86f)?.alpha(if (sleeping) 0.56f else 0.72f)?.setDuration(240L)?.start()
                orbAvatarImage?.alpha = 0.72f
                orbBorderFrame?.scaleX = 1f
                orbBorderFrame?.scaleY = 1f
                orbBorderDrawable?.setStroke(dp(2), Color.parseColor("#FF6B7280"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#FF6B7280"))
                overlayMicBg?.setColor(Color.parseColor("#24FFFFFF"))
            }
        }
    }

    private fun removeAllOverlays() {
        pulseAnimator?.cancel()
        snapAnimator?.cancel()
        dismissMenu()
        dismissInPlacePanel()
        val view = orbRoot ?: return
        runCatching { windowManager?.removeView(view) }
        orbRoot = null
        orbParams = null
        orbBorderFrame = null
        orbBorderDrawable = null
        orbAvatarImage = null
        orbStatusDot = null
        orbStatusDotDrawable = null
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        const val CHANNEL_ID = "zoya_floating_orb_channel"
        const val NOTIFICATION_ID = 4702
        private const val POS_PREFS_NAME = "zoya_orb_pos_prefs"
        private const val KEY_POS_X = "orb_pos_x"
        private const val KEY_POS_Y = "orb_pos_y"

        const val EXTRA_OPEN_HOME_CHAT = "extra_open_home_chat"
        const val ACTION_START_ORB = "com.example.action.START_ORB"
        const val ACTION_REFRESH_ORB = "com.example.action.REFRESH_ORB"
        const val ACTION_STOP_ORB = "com.example.action.STOP_ORB"

        @Volatile
        var isOrbServiceRunning: Boolean = false
            private set

        @Volatile
        var orbIsSpeaking: Boolean = false
            private set

        @Volatile
        var orbIsListening: Boolean = true
            private set

        @Volatile
        private var activeInstance: FloatingOrbService? = null

        fun updateMotionState(speaking: Boolean, listening: Boolean) {
            orbIsSpeaking = speaking
            orbIsListening = listening
            val inst = activeInstance ?: return
            inst.mainHandler.post {
                if (inst.orbRoot != null) {
                    inst.applyDockVisualState()
                }
            }
        }

        fun showOverlayStatus(status: String) {
            val inst = activeInstance ?: return
            inst.mainHandler.post {
                inst.updateOverlayStatus(status)
            }
        }

        fun showOverlayReply(reply: String) {
            val inst = activeInstance ?: return
            inst.mainHandler.post {
                inst.updateOverlayReply(reply)
            }
        }

        fun startOrb(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingOrbService::class.java).apply {
                action = ACTION_START_ORB
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun ensureOrbAlive(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingOrbService::class.java).apply {
                action = if (isOrbServiceRunning) ACTION_REFRESH_ORB else ACTION_START_ORB
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun refreshOrb(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            if (!isOrbServiceRunning) {
                startOrb(context)
                return
            }
            val intent = Intent(context, FloatingOrbService::class.java).apply {
                action = ACTION_REFRESH_ORB
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            }
        }

        fun stopOrb(context: Context) {
            runCatching {
                context.stopService(Intent(context, FloatingOrbService::class.java))
            }
        }
    }
}
