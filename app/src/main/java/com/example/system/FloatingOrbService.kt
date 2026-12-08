package com.example.system

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import kotlin.math.PI
import kotlin.math.sin
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOrbService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var prefs: ZoyaPreferences
    private var currentState: ZoyaUiState = ZoyaUiState()
    private var prefsJob: Job? = null

    private var windowManager: WindowManager? = null
    private var orbRoot: FrameLayout? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var orbWaveView: OrbWaveView? = null
    private var orbGlowRing: View? = null
    private var orbBorderFrame: FrameLayout? = null
    private var orbBorderDrawable: GradientDrawable? = null
    private var orbAvatarImage: ImageView? = null
    private var orbStatusDot: View? = null
    private var orbStatusDotDrawable: GradientDrawable? = null

    private var menuBackdrop: FrameLayout? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var tilt3DAnimator: ObjectAnimator? = null
    private var waveAnimator: ValueAnimator? = null
    private var snapAnimator: ValueAnimator? = null

    override fun onCreate() {
        super.onCreate()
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
                val orb3DChanged = state.orb3DEnabled != currentState.orb3DEnabled
                currentState = state

                if (!state.floatingOrbOverlay) {
                    removeOrbAndMenu()
                    stopSelf()
                    return@collectLatest
                }

                if (!Settings.canDrawOverlays(this@FloatingOrbService)) {
                    removeOrbAndMenu()
                    return@collectLatest
                }

                if (orbRoot == null) {
                    showOrbOverlay()
                } else {
                    if (avatarChanged) updateAvatarImage()
                    if (micChanged || orb3DChanged) applyOrbVisualState()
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
                removeOrbAndMenu()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ORB, ACTION_REFRESH_ORB -> {
                if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this)) {
                    if (orbRoot == null || orbRoot?.isAttachedToWindow != true) {
                        if (orbRoot != null) removeOrbAndMenu()
                        showOrbOverlay()
                    } else {
                        applyOrbVisualState()
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isOrbServiceRunning = false
        if (activeInstance === this) activeInstance = null
        mainHandler.removeCallbacksAndMessages(null)
        prefsJob?.cancel()
        removeOrbAndMenu()
        serviceScope.cancel()
        super.onDestroy()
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
                "Zoya Floating Orb",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Zoya floating orb visible on top of other apps"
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
            "$charName is listening - Tap orb to open"
        } else {
            "$charName Mic OFF - Tap orb to open"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("$charName Floating Orb")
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

        val orbPx = dp(65)
        val containerPx = dp(86) // extra room around 65dp orb for orange-pink wave rings
        val dotPx = dp(14)

        val root = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }

        // Animated Orange-Pink wave view when Zoya speaks
        val waveView = OrbWaveView(this).apply {
            visibility = View.INVISIBLE
        }
        orbWaveView = waveView
        root.addView(waveView, FrameLayout.LayoutParams(containerPx, containerPx, Gravity.CENTER))

        // Outer breathing pink glow halo
        val glowBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#88FF4DA6"),
                Color.parseColor("#55EC4899"),
                Color.parseColor("#88FF6A1A")
            )
        ).apply {
            shape = GradientDrawable.OVAL
        }
        val glowView = View(this).apply {
            background = glowBg
        }
        orbGlowRing = glowView
        root.addView(glowView, FrameLayout.LayoutParams(dp(77), dp(77), Gravity.CENTER))

        // 65dp x 65dp round orb container with gradient border
        val borderDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#FF180A0E"))
            setStroke(dp(3), Color.parseColor("#FFFF4DA6"))
        }
        orbBorderDrawable = borderDrawable

        val borderFrame = FrameLayout(this).apply {
            background = borderDrawable
            elevation = dp(10).toFloat()
        }
        orbBorderFrame = borderFrame

        val avatarSpec = ZoyaCatalogs.getAvatar(currentState.selectedAvatarId)
        val avatarView = ImageView(this).apply {
            setImageResource(avatarSpec.drawableRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
        }
        orbAvatarImage = avatarView

        val avatarInset = dp(3)
        borderFrame.addView(
            avatarView,
            FrameLayout.LayoutParams(
                orbPx - avatarInset * 2,
                orbPx - avatarInset * 2,
                Gravity.CENTER
            )
        )

        root.addView(borderFrame, FrameLayout.LayoutParams(orbPx, orbPx, Gravity.CENTER))

        // Small green live status dot (turns grey when mic OFF)
        val dotDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#10B981"))
            setStroke(dp(2), Color.WHITE)
        }
        orbStatusDotDrawable = dotDrawable
        val dotView = View(this).apply {
            background = dotDrawable
            elevation = dp(12).toFloat()
        }
        orbStatusDot = dotView
        val dotParams = FrameLayout.LayoutParams(dotPx, dotPx, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(6)
            marginEnd = dp(6)
        }
        root.addView(dotView, dotParams)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val displayMetrics = resources.displayMetrics
        val posPrefs = getSharedPreferences(POS_PREFS_NAME, Context.MODE_PRIVATE)
        val defaultX = displayMetrics.widthPixels - containerPx - dp(10)
        val defaultY = (displayMetrics.heightPixels * 0.62f).toInt()
        val savedX = posPrefs.getInt(KEY_POS_X, defaultX).coerceIn(dp(4), (displayMetrics.widthPixels - containerPx - dp(4)).coerceAtLeast(dp(4)))
        val savedY = posPrefs.getInt(KEY_POS_Y, defaultY).coerceIn(dp(32), (displayMetrics.heightPixels - containerPx - dp(48)).coerceAtLeast(dp(32)))

        val params = WindowManager.LayoutParams(
            containerPx,
            containerPx,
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
                    mainHandler.postDelayed(longPressRunnable, 520L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (!hasMoved && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        hasMoved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (hasMoved) {
                        val maxX = (displayMetrics.widthPixels - containerPx - dp(4)).coerceAtLeast(dp(4))
                        val maxY = (displayMetrics.heightPixels - containerPx - dp(36)).coerceAtLeast(dp(32))
                        params.x = (initialX + dx.toInt()).coerceIn(dp(4), maxX)
                        params.y = (initialY + dy.toInt()).coerceIn(dp(24), maxY)
                        runCatching { wm.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (hasMoved) {
                        snapOrbToNearestEdge(root, params, containerPx)
                    } else if (!longPressTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        onOrbTapped()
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
            applyOrbVisualState()
        }
    }

    private fun snapOrbToNearestEdge(root: FrameLayout, params: WindowManager.LayoutParams, containerPx: Int) {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val leftX = dp(8)
        val rightX = (screenW - containerPx - dp(8)).coerceAtLeast(leftX)
        val targetX = if (params.x + containerPx / 2 < screenW / 2) leftX else rightX

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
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

    private fun onOrbTapped() {
        dismissMenu()
        orbRoot?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        if (!hasRecordAudioPermission()) {
            val permIntent = Intent(this@FloatingOrbService, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ZoyaVoiceService.EXTRA_REQUEST_AUDIO_PERMISSION, true)
            }
            runCatching { startActivity(permIntent) }
            return
        }
        serviceScope.launch {
            val updated = currentState.copy(
                wakeWordEnabled = true,
                alwaysListeningEnabled = true
            )
            currentState = updated
            prefs.saveSettings(updated)
            ZoyaVoiceService.sendOrbTap(applicationContext)
        }
    }

    private fun openZoyaMainChat() {
        dismissMenu()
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
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#F21A0B0F"))
            setStroke(dp(1), Color.parseColor("#AAFF4DA6"))
        }

        val menuCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dp(14).toFloat()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
        }

        val openAppRow = TextView(this).apply {
            text = "💬  Open Zoya"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(10), dp(10), dp(14), dp(10))
            setOnClickListener {
                openZoyaMainChat()
            }
        }

        val dividerTop = View(this).apply {
            setBackgroundColor(Color.parseColor("#26FFFFFF"))
        }

        val micCurrentlyOn = isMicActive(currentState)
        val micToggleRow = TextView(this).apply {
            text = if (micCurrentlyOn) "🎙️  Mic OFF" else "🎙️  Mic ON"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(10), dp(10), dp(14), dp(10))
            setOnClickListener {
                dismissMenu()
                toggleMicFromOrb()
            }
        }

        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#26FFFFFF"))
        }

        val closeOrbRow = TextView(this).apply {
            text = "✖  Close Orb"
            setTextColor(Color.parseColor("#FFFF6B8B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(10), dp(10), dp(14), dp(10))
            setOnClickListener {
                dismissMenu()
                closeOrbFromMenu()
            }
        }

        menuCard.addView(openAppRow)
        menuCard.addView(dividerTop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(micToggleRow)
        menuCard.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)))
        menuCard.addView(closeOrbRow)

        val menuWidth = dp(172)
        val onRightHalf = curParams.x > screenW / 2
        val menuX = if (onRightHalf) {
            (curParams.x - menuWidth - dp(8)).coerceAtLeast(dp(12))
        } else {
            (curParams.x + dp(82)).coerceAtMost((screenW - menuWidth - dp(12)).coerceAtLeast(dp(12)))
        }
        val menuY = curParams.y.coerceIn(dp(40), (screenH - dp(150)).coerceAtLeast(dp(40)))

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

    private fun toggleMicFromOrb() {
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
            applyOrbVisualState()
            updateNotification()
            if (nextMicOn) {
                ZoyaVoiceService.sendAction(applicationContext, ZoyaVoiceService.ACTION_START_LISTENING)
            } else {
                ZoyaVoiceService.sendAction(applicationContext, ZoyaVoiceService.ACTION_STOP_LISTENING)
            }
        }
    }

    private fun closeOrbFromMenu() {
        serviceScope.launch {
            val updated = currentState.copy(floatingOrbOverlay = false)
            currentState = updated
            prefs.saveSettings(updated)
            removeOrbAndMenu()
            stopSelf()
        }
    }

    private fun updateAvatarImage() {
        val avatarSpec = ZoyaCatalogs.getAvatar(currentState.selectedAvatarId)
        orbAvatarImage?.setImageResource(avatarSpec.drawableRes)
    }

    private fun applyOrbVisualState() {
        val micOn = isMicActive(currentState)
        val speaking = orbIsSpeaking
        val listening = micOn && (orbIsListening || hasRecordAudioPermission())
        val sleeping = !speaking && !listening
        val use3D = currentState.orb3DEnabled

        pulseAnimator?.cancel()
        tilt3DAnimator?.cancel()
        waveAnimator?.cancel()

        when {
            speaking -> {
                // Speaking state: animated Orange-Pink Wave
                orbRoot?.animate()?.scaleX(1.04f)?.scaleY(1.04f)?.alpha(1.0f)?.setDuration(180L)?.start()
                orbAvatarImage?.alpha = 1.0f
                orbGlowRing?.visibility = View.VISIBLE
                orbWaveView?.visibility = View.VISIBLE
                orbBorderDrawable?.setStroke(dp(3), Color.parseColor("#FFFF6A1A"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#FFFF6A1A"))

                waveAnimator = ValueAnimator.ofFloat(0f, (2f * PI).toFloat()).apply {
                    duration = 880L
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        val phase = anim.animatedValue as Float
                        orbWaveView?.updatePhase(phase)
                        val waveScale = 1.0f + 0.06f * kotlin.math.abs(sin(phase))
                        orbBorderFrame?.scaleX = waveScale
                        orbBorderFrame?.scaleY = waveScale
                    }
                    start()
                }
                orbGlowRing?.animate()?.alpha(0.95f)?.setDuration(180L)?.start()
                if (use3D) {
                    orbAvatarImage?.let { img ->
                        img.cameraDistance = 12f * resources.displayMetrics.density * 100f
                        tilt3DAnimator = ObjectAnimator.ofFloat(img, View.ROTATION_Y, -10f, 10f, -10f).apply {
                            duration = 2200L
                            repeatCount = ObjectAnimator.INFINITE
                            interpolator = AccelerateDecelerateInterpolator()
                            start()
                        }
                    }
                }
            }
            listening -> {
                // Listening state: gentle soft breathing pulse
                orbWaveView?.visibility = View.INVISIBLE
                orbRoot?.animate()?.scaleX(1.0f)?.scaleY(1.0f)?.alpha(1.0f)?.setDuration(220L)?.start()
                orbAvatarImage?.alpha = 1.0f
                orbGlowRing?.visibility = View.VISIBLE
                orbBorderDrawable?.setStroke(dp(3), Color.parseColor("#FFFF4DA6"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#10B981"))

                orbBorderFrame?.let { frame ->
                    pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                        frame,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.07f, 1.0f),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.07f, 1.0f)
                    ).apply {
                        duration = 1800L
                        repeatCount = ObjectAnimator.INFINITE
                        interpolator = AccelerateDecelerateInterpolator()
                        start()
                    }
                }
                orbGlowRing?.let { glow ->
                    glow.animate().alpha(0.85f).setDuration(220L).start()
                }
                if (use3D) {
                    orbAvatarImage?.let { img ->
                        img.cameraDistance = 12f * resources.displayMetrics.density * 100f
                        tilt3DAnimator = ObjectAnimator.ofFloat(img, View.ROTATION_Y, -8f, 8f, -8f).apply {
                            duration = 3400L
                            repeatCount = ObjectAnimator.INFINITE
                            interpolator = AccelerateDecelerateInterpolator()
                            start()
                        }
                    }
                } else {
                    orbAvatarImage?.rotationY = 0f
                }
            }
            else -> {
                // Sleeping / Mic OFF state -> Smaller & dim
                orbWaveView?.visibility = View.INVISIBLE
                orbRoot?.animate()?.scaleX(0.78f)?.scaleY(0.78f)?.alpha(if (sleeping) 0.48f else 0.62f)?.setDuration(260L)?.start()
                orbAvatarImage?.alpha = 0.65f
                orbAvatarImage?.rotationY = 0f
                orbBorderFrame?.scaleX = 1f
                orbBorderFrame?.scaleY = 1f
                orbGlowRing?.visibility = View.INVISIBLE
                orbBorderDrawable?.setStroke(dp(3), Color.parseColor("#FF6B7280"))
                orbStatusDotDrawable?.setColor(Color.parseColor("#FF6B7280"))
            }
        }
    }

    private fun removeOrbAndMenu() {
        pulseAnimator?.cancel()
        tilt3DAnimator?.cancel()
        waveAnimator?.cancel()
        snapAnimator?.cancel()
        dismissMenu()
        val view = orbRoot ?: return
        runCatching { windowManager?.removeView(view) }
        orbRoot = null
        orbParams = null
        orbWaveView = null
        orbGlowRing = null
        orbBorderFrame = null
        orbBorderDrawable = null
        orbAvatarImage = null
        orbStatusDot = null
        orbStatusDotDrawable = null
    }

    private inner class OrbWaveView(context: Context) : View(context) {
        private var phase: Float = 0f
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val arcRect = RectF()
        private var sweepShader: SweepGradient? = null

        fun updatePhase(newPhase: Float) {
            phase = newPhase
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0) {
                sweepShader = SweepGradient(
                    w / 2f,
                    h / 2f,
                    intArrayOf(
                        Color.parseColor("#FFFF6A1A"),
                        Color.parseColor("#FFFF4DA6"),
                        Color.parseColor("#FFFF8A00"),
                        Color.parseColor("#FFFF2A85"),
                        Color.parseColor("#FFFF6A1A")
                    ),
                    null
                )
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val maxR = minOf(cx, cy) - dp(2)
            val baseR = dp(32).toFloat()

            val wave1Progress = ((sin(phase.toDouble()) + 1.0) / 2.0).toFloat()
            val wave2Progress = ((sin((phase + PI * 0.7).toDouble()) + 1.0) / 2.0).toFloat()

            // Expanding Orange-Pink Wave Ring 1
            ringPaint.shader = sweepShader
            ringPaint.strokeWidth = dp(3).toFloat()
            ringPaint.alpha = (210 * (1f - wave1Progress * 0.65f)).toInt().coerceIn(40, 230)
            val r1 = baseR + (maxR - baseR) * wave1Progress
            canvas.drawCircle(cx, cy, r1, ringPaint)

            // Secondary Orange-Pink Ripple Wave Ring 2
            ringPaint.strokeWidth = dp(2).toFloat()
            ringPaint.alpha = (180 * (1f - wave2Progress * 0.7f)).toInt().coerceIn(30, 200)
            val r2 = baseR + (maxR - baseR) * wave2Progress
            arcRect.set(cx - r2, cy - r2, cx + r2, cy + r2)
            canvas.save()
            canvas.rotate((phase * 180f / PI.toFloat()), cx, cy)
            canvas.drawArc(arcRect, 0f, 150f, false, ringPaint)
            canvas.drawArc(arcRect, 180f, 150f, false, ringPaint)
            canvas.restore()
        }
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
                    inst.applyOrbVisualState()
                }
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
