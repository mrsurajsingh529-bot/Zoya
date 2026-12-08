package com.example.system

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

data class AutoCarePersonaSpeech(
    val effectivePersonaId: String,
    val effectivePersonaLabel: String,
    val message: String,
    val isNightWindow: Boolean
)

object AutoCarePersonaHelper {

    const val LAST_WARNING_SPEECH =
        "Boss, maine bola tha na, ab last warning hai, 1 minute me screen band kar dungi!"

    const val SCREEN_OFF_SPEECH =
        "Boss, ab main screen band kar rahi hu, aapki sehat ke liye!"

    const val BREAK_CONFIRM_SPEECH =
        "Shabash Boss! 5 minute aankhein band karke aaram kar lo, main wait kar rahi hoon."

    const val BREAK_LOCK_TEXT = "Break Time Boss! 5 Min Baad Milte Hai"

    fun isNightCareWindow(calendar: Calendar = Calendar.getInstance()): Boolean {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        return hour >= 23 || hour < 5
    }

    fun resolvePersonaId(selectedMoodId: String, calendar: Calendar = Calendar.getInstance()): String {
        val night = isNightCareWindow(calendar)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        return when (selectedMoodId) {
            "auto" -> {
                if (night) {
                    if (hour % 2 == 0) "sleepy" else "desi_ammi"
                } else {
                    if (hour % 2 == 0) "caring" else "coach"
                }
            }
            "caring", "angry", "sassy", "coach", "desi_ammi", "sleepy" -> selectedMoodId
            "romantic", "cute", "flirty", "sharmili", "emotional", "calm", "bestie", "khush" -> "caring"
            "tsundere", "dark_queen", "villain", "demon", "jealous" -> "angry"
            "ustani", "gamer_girl", "robot" -> "coach"
            else -> if (night) "sleepy" else "caring"
        }
    }

    fun getAutoCareSpeech(
        selectedMoodId: String,
        thresholdMinutes: Int = 45,
        forceNightCare: Boolean = false,
        calendar: Calendar = Calendar.getInstance()
    ): AutoCarePersonaSpeech {
        val isNight = forceNightCare || isNightCareWindow(calendar)
        val cleanMinutes = if (thresholdMinutes in listOf(30, 45, 60)) thresholdMinutes else 45
        val effectiveId = resolvePersonaId(selectedMoodId, calendar)
        val effectiveMood = ZoyaCatalogs.getMood(effectiveId)

        val message = when (effectiveId) {
            "caring" -> {
                if (isNight) {
                    "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi. Thoda break le lo na, warna tabiyat kharab ho jayegi."
                } else {
                    "Boss, bahut der se phone chala rahe ho, thoda break le lo na, warna tabiyat kharab ho jayegi. 5 minute aankhein band kar lo."
                }
            }
            "angry" -> "Boss! Kitni der se phone chala rahe ho! Ab bas karo! Phone rakh do warna main screen band kar dungi!"
            "sassy" -> "Boss, phone ko bhi saans lene do, $cleanMinutes minute se chipke hue ho! Thoda break le lo."
            "coach" -> "Boss! Focus! $cleanMinutes minute ho gaye! 5 minute break, paani piyo, fir wapas kaam pe lag jao!"
            "desi_ammi" -> "Beta, bahut der ho gayi phone chalate hue, ab aankhein dukh jayengi. Phone rakh ke so jao!"
            "sleepy" -> {
                if (isNight) {
                    "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi. Mujhe bhi neend aa rahi hai ❤️"
                } else {
                    "Boss, mujhe bhi neend aa rahi hai, aap bhi so jao na, kal subah baat karenge."
                }
            }
            else -> {
                if (isNight) {
                    "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi."
                } else {
                    "Boss, bahut der se phone chala rahe ho, thoda break le lo na, warna tabiyat kharab ho jayegi. 5 minute aankhein band kar lo."
                }
            }
        }

        val label = if (selectedMoodId == "auto") {
            "Auto -> ${effectiveMood.emoji} ${effectiveMood.name}"
        } else {
            "${effectiveMood.emoji} ${effectiveMood.name}"
        }

        return AutoCarePersonaSpeech(
            effectivePersonaId = effectiveId,
            effectivePersonaLabel = label,
            message = message,
            isNightWindow = isNight
        )
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun estimateContinuousMinutesFromUsageStats(context: Context): Int? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val start = end - 3 * 60 * 60_000L
        return runCatching {
            val events = usm.queryEvents(start, end) ?: return@runCatching null
            val ev = UsageEvents.Event()
            var lastInteractiveStart = 0L
            var lastScreenOffAt = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                when (ev.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        if (lastScreenOffAt == 0L || (ev.timeStamp - lastScreenOffAt) >= 180_000L || lastInteractiveStart == 0L) {
                            lastInteractiveStart = ev.timeStamp
                        }
                        lastScreenOffAt = 0L
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        lastScreenOffAt = ev.timeStamp
                    }
                }
            }
            if (lastInteractiveStart > 0L && lastScreenOffAt == 0L) {
                ((end - lastInteractiveStart) / 60_000L).toInt().coerceAtLeast(0)
            } else {
                null
            }
        }.getOrNull()
    }
}

class AutoCareService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var prefs: ZoyaPreferences
    private lateinit var hardware: DeviceHardwareHelper
    private var powerManager: PowerManager? = null

    private var currentState: ZoyaUiState = ZoyaUiState()
    private var prefsJob: Job? = null
    private var monitorJob: Job? = null

    private var continuousActiveMs: Long = 0L
    private var lastTickAtMs: Long = 0L
    private var screenTurnedOffAtMs: Long = 0L
    private var breakCooldownUntilMs: Long = 0L

    // Escalation state
    private var warningStage: Int = 0 // 0 = idle, 1 = 1st warning shown, 2 = last warning shown
    private var continuePressedAtMs: Long = 0L
    private var lastWarningShownAtMs: Long = 0L
    private var stage1WarnedAtSessionMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val now = System.currentTimeMillis()
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    if (screenTurnedOffAtMs > 0L && (now - screenTurnedOffAtMs) >= SCREEN_OFF_RESET_MS) {
                        resetTrackingSession()
                    }
                    screenTurnedOffAtMs = 0L
                    lastTickAtMs = now
                }
                Intent.ACTION_SCREEN_OFF -> {
                    screenTurnedOffAtMs = now
                    lastTickAtMs = now
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        prefs = ZoyaPreferences(applicationContext)
        hardware = DeviceHardwareHelper(applicationContext)
        hardware.initTts(onSpeakingChanged = {})
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager

        createNotificationChannels()
        startAutoCareForeground()

        prefsJob = serviceScope.launch {
            prefs.stateFlow.collectLatest { state ->
                val wasEnabled = currentState.autoCareEnabled
                currentState = state
                if (!state.autoCareEnabled) {
                    resetTrackingSession()
                } else if (!wasEnabled) {
                    lastTickAtMs = System.currentTimeMillis()
                }
                updateForegroundNotification()
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }

        // Seed continuous counter from UsageStats if permitted
        AutoCarePersonaHelper.estimateContinuousMinutesFromUsageStats(this)?.let { mins ->
            if (mins in 1..180) {
                continuousActiveMs = mins * 60_000L
            }
        }
        lastTickAtMs = System.currentTimeMillis()
        startMonitoringLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAutoCareForeground()
        when (intent?.action) {
            ACTION_USER_TAKE_BREAK -> {
                val now = System.currentTimeMillis()
                breakCooldownUntilMs = now + 5 * 60_000L
                resetTrackingSession()
                broadcastStateToUi(breakLockUntilMs = 0L)
                updateForegroundNotification()
            }
            ACTION_USER_CONTINUE -> {
                warningStage = 0
                continuePressedAtMs = System.currentTimeMillis()
                lastWarningShownAtMs = 0L
                broadcastStateToUi()
                updateForegroundNotification()
            }
            ACTION_DISMISS_BREAK_LOCK -> {
                breakCooldownUntilMs = 0L
                resetTrackingSession()
                broadcastStateToUi(breakLockUntilMs = 0L)
                updateForegroundNotification()
            }
            ACTION_RESET_TIMER -> {
                breakCooldownUntilMs = 0L
                resetTrackingSession()
                broadcastStateToUi(breakLockUntilMs = 0L)
                updateForegroundNotification()
            }
            ACTION_STOP_AUTO_CARE -> {
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                evaluateUsageTick()
            }
        }
    }

    private fun evaluateUsageTick() {
        val now = System.currentTimeMillis()
        val state = currentState
        if (!state.autoCareEnabled) {
            lastTickAtMs = now
            return
        }

        if (breakCooldownUntilMs > 0L) {
            if (now < breakCooldownUntilMs) {
                lastTickAtMs = now
                return
            } else {
                breakCooldownUntilMs = 0L
                broadcastStateToUi(breakLockUntilMs = 0L)
            }
        }

        val interactive = powerManager?.isInteractive ?: true
        if (!interactive) {
            if (screenTurnedOffAtMs == 0L) screenTurnedOffAtMs = now
            if (now - screenTurnedOffAtMs >= SCREEN_OFF_RESET_MS) {
                resetTrackingSession()
            }
            lastTickAtMs = now
            return
        }

        if (screenTurnedOffAtMs > 0L) {
            if (now - screenTurnedOffAtMs >= SCREEN_OFF_RESET_MS) {
                resetTrackingSession()
            }
            screenTurnedOffAtMs = 0L
        }

        val delta = (now - lastTickAtMs).coerceIn(0L, 60_000L)
        lastTickAtMs = now
        continuousActiveMs += delta

        val continuousMinutes = (continuousActiveMs / 60_000L).toInt()
        val nightActive = AutoCarePersonaHelper.isNightCareWindow()
        val thresholdMin = if (state.autoCareThresholdMinutes in listOf(30, 45, 60)) {
            state.autoCareThresholdMinutes
        } else 45

        val nightTriggerHit = state.autoCareNight11PmEnabled && nightActive && continuousMinutes >= 30
        val dayTriggerHit = state.autoCareReminderEnabled && continuousMinutes >= thresholdMin

        // Step 3: +1 minute after Step 2 Last Warning
        if (warningStage == 2 && lastWarningShownAtMs > 0L && (now - lastWarningShownAtMs) >= 60_000L) {
            triggerStep3ForcedBreak(state)
            return
        }

        // Step 2: +10 minutes after user tapped Continue
        if (continuePressedAtMs > 0L && warningStage == 0 && (now - continuePressedAtMs) >= 10 * 60_000L) {
            triggerStep2LastWarning(state)
            return
        }

        // Step 1: First threshold warning
        if (warningStage == 0 && continuePressedAtMs == 0L && stage1WarnedAtSessionMs == 0L && (nightTriggerHit || dayTriggerHit)) {
            stage1WarnedAtSessionMs = continuousActiveMs
            triggerStep1Warning(state, continuousMinutes, nightTriggerHit)
            return
        }

        broadcastStateToUi()
        updateForegroundNotification()
    }

    private fun triggerStep1Warning(state: ZoyaUiState, continuousMinutes: Int, isNightTrigger: Boolean) {
        val speechInfo = AutoCarePersonaHelper.getAutoCareSpeech(
            selectedMoodId = state.selectedMoodId,
            thresholdMinutes = state.autoCareThresholdMinutes,
            forceNightCare = isNightTrigger
        )
        warningStage = 1
        val title = if (isNightTrigger) "Night Care • Break Le Lo Boss?" else "Break Le Lo Boss?"
        speakAndLog(speechInfo.message, "auto_care_step1_${speechInfo.effectivePersonaId}")
        postAlertNotification(title, speechInfo.message)
        triggerGentleVibration()
        broadcastStateToUi(
            stage = 1,
            title = title,
            message = speechInfo.message,
            personaLabel = speechInfo.effectivePersonaLabel,
            isNightTrigger = isNightTrigger
        )
        openMainActivityForAutoCare(
            stage = 1,
            title = title,
            message = speechInfo.message,
            personaLabel = speechInfo.effectivePersonaLabel,
            isNightTrigger = isNightTrigger,
            continuousMinutes = continuousMinutes,
            breakLockUntilMs = 0L
        )
    }

    private fun triggerStep2LastWarning(state: ZoyaUiState) {
        val mood = ZoyaCatalogs.getMood(AutoCarePersonaHelper.resolvePersonaId(state.selectedMoodId))
        warningStage = 2
        lastWarningShownAtMs = System.currentTimeMillis()
        val msg = AutoCarePersonaHelper.LAST_WARNING_SPEECH
        speakAndLog(msg, "auto_care_step2_last_warning")
        postAlertNotification("Last Warning Boss!", msg)
        triggerGentleVibration()
        val label = "${mood.emoji} ${mood.name}"
        broadcastStateToUi(
            stage = 2,
            title = "Last Warning • 1 Min Left!",
            message = msg,
            personaLabel = label,
            isNightTrigger = AutoCarePersonaHelper.isNightCareWindow()
        )
        openMainActivityForAutoCare(
            stage = 2,
            title = "Last Warning • 1 Min Left!",
            message = msg,
            personaLabel = label,
            isNightTrigger = AutoCarePersonaHelper.isNightCareWindow(),
            continuousMinutes = (continuousActiveMs / 60_000L).toInt(),
            breakLockUntilMs = 0L
        )
    }

    private fun triggerStep3ForcedBreak(state: ZoyaUiState) {
        warningStage = 0
        continuePressedAtMs = 0L
        lastWarningShownAtMs = 0L

        if (!state.autoCareScreenAutoOffEnabled) {
            // Voice-only reminder when Screen Auto OFF is disabled
            val speechInfo = AutoCarePersonaHelper.getAutoCareSpeech(
                selectedMoodId = state.selectedMoodId,
                thresholdMinutes = state.autoCareThresholdMinutes,
                forceNightCare = AutoCarePersonaHelper.isNightCareWindow()
            )
            speakAndLog(speechInfo.message, "auto_care_voice_only")
            postAlertNotification("Auto Care Break Reminder", speechInfo.message)
            breakCooldownUntilMs = System.currentTimeMillis() + 5 * 60_000L
            resetTrackingSession()
            broadcastStateToUi(stage = 0, breakLockUntilMs = 0L)
            return
        }

        val speakMsg = AutoCarePersonaHelper.SCREEN_OFF_SPEECH
        speakAndLog(speakMsg, "auto_care_screen_off")
        postAlertNotification("Break Time Boss!", AutoCarePersonaHelper.BREAK_LOCK_TEXT)
        triggerGentleVibration()

        val lockUntil = System.currentTimeMillis() + 5 * 60_000L
        breakCooldownUntilMs = lockUntil
        resetTrackingSession()

        broadcastStateToUi(stage = 0, breakLockUntilMs = lockUntil)
        openMainActivityForAutoCare(
            stage = 0,
            title = "Break Time Boss!",
            message = AutoCarePersonaHelper.BREAK_LOCK_TEXT,
            personaLabel = "",
            isNightTrigger = AutoCarePersonaHelper.isNightCareWindow(),
            continuousMinutes = 0,
            breakLockUntilMs = lockUntil
        )

        serviceScope.launch {
            delay(1800L)
            ZoyaAccessibilityService.instance?.lockDeviceScreen()
        }
    }

    private fun openMainActivityForAutoCare(
        stage: Int,
        title: String,
        message: String,
        personaLabel: String,
        isNightTrigger: Boolean,
        continuousMinutes: Int,
        breakLockUntilMs: Long
    ) {
        val launch = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_AUTO_CARE_STAGE, stage)
            putExtra(EXTRA_AUTO_CARE_TITLE, title)
            putExtra(EXTRA_AUTO_CARE_MESSAGE, message)
            putExtra(EXTRA_AUTO_CARE_PERSONA, personaLabel)
            putExtra(EXTRA_AUTO_CARE_IS_NIGHT, isNightTrigger)
            putExtra(EXTRA_CONTINUOUS_MINUTES, continuousMinutes)
            putExtra(EXTRA_BREAK_LOCK_UNTIL_MS, breakLockUntilMs)
        }
        runCatching { startActivity(launch) }
    }

    private fun broadcastStateToUi(
        stage: Int = warningStage,
        title: String = "",
        message: String = "",
        personaLabel: String = "",
        isNightTrigger: Boolean = AutoCarePersonaHelper.isNightCareWindow(),
        breakLockUntilMs: Long = if (breakCooldownUntilMs > System.currentTimeMillis() && currentState.autoCareBreakLockUntilMs > System.currentTimeMillis()) currentState.autoCareBreakLockUntilMs else 0L
    ) {
        sendBroadcast(
            Intent(ACTION_AUTO_CARE_UI_UPDATE).apply {
                setPackage(packageName)
                putExtra(EXTRA_CONTINUOUS_MINUTES, (continuousActiveMs / 60_000L).toInt())
                putExtra(EXTRA_AUTO_CARE_STAGE, stage)
                putExtra(EXTRA_AUTO_CARE_TITLE, title)
                putExtra(EXTRA_AUTO_CARE_MESSAGE, message)
                putExtra(EXTRA_AUTO_CARE_PERSONA, personaLabel)
                putExtra(EXTRA_AUTO_CARE_IS_NIGHT, isNightTrigger)
                putExtra(EXTRA_BREAK_LOCK_UNTIL_MS, breakLockUntilMs)
            }
        )
    }

    private fun speakAndLog(text: String, badge: String) {
        hardware.speak(
            text = text,
            language = currentState.selectedLanguage,
            rate = currentState.speechRate,
            pitch = currentState.speechPitch,
            cuteVoiceEnabled = currentState.cuteVoiceEnabled,
            naturalPauseEnabled = currentState.naturalPauseEnabled
        )
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val mood = ZoyaCatalogs.getMood(currentState.selectedMoodId)
                val now = System.currentTimeMillis()
                val updated = currentState.copy(
                    chatMessages = (currentState.chatMessages + ChatMessage(
                        id = "care_$now",
                        isUser = false,
                        text = text,
                        timestamp = now,
                        moodName = mood.name,
                        actionBadge = badge
                    )).takeLast(60),
                    lastLiveReply = text
                )
                currentState = updated
                prefs.saveSettings(updated)
            }
        }
    }

    private fun resetTrackingSession() {
        continuousActiveMs = 0L
        warningStage = 0
        continuePressedAtMs = 0L
        lastWarningShownAtMs = 0L
        stage1WarnedAtSessionMs = 0L
        lastTickAtMs = System.currentTimeMillis()
    }

    private fun triggerGentleVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 350L, 180L, 350L), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(500L)
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val statusChannel = NotificationChannel(
                STATUS_CHANNEL_ID,
                "Zoya Auto Care Mission",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Continuous screen-time & Night Care monitor"
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Zoya Auto Care Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Break & Night Care warnings"
                enableVibration(true)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(statusChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun buildStatusNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_AUTO_CARE, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            962,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val mins = (continuousActiveMs / 60_000L).toInt()
        val threshold = currentState.autoCareThresholdMinutes
        val nightTag = if (AutoCarePersonaHelper.isNightCareWindow() && currentState.autoCareNight11PmEnabled) " • Night Care" else ""
        return NotificationCompat.Builder(this, STATUS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Auto Care Active • ${mins}m / ${threshold}m$nightTag")
            .setContentText("Persona: ${ZoyaCatalogs.getMood(currentState.selectedMoodId).name} • Tap to configure")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun startAutoCareForeground() {
        val notif = buildStatusNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_NOTIFICATION_ID, notif)
        }
    }

    private fun updateForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(FOREGROUND_NOTIFICATION_ID, buildStatusNotification())
    }

    private fun postAlertNotification(title: String, body: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_AUTO_CARE, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            963,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(ALERT_NOTIFICATION_ID, notif)
    }

    override fun onDestroy() {
        isServiceRunning = false
        monitorJob?.cancel()
        prefsJob?.cancel()
        runCatching { unregisterReceiver(screenReceiver) }
        hardware.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val STATUS_CHANNEL_ID = "zoya_auto_care_status_channel"
        const val ALERT_CHANNEL_ID = "zoya_auto_care_alert_channel"
        const val FOREGROUND_NOTIFICATION_ID = 4804
        const val ALERT_NOTIFICATION_ID = 4805

        const val ACTION_START_AUTO_CARE = "com.example.ACTION_START_AUTO_CARE"
        const val ACTION_STOP_AUTO_CARE = "com.example.ACTION_STOP_AUTO_CARE"
        const val ACTION_USER_TAKE_BREAK = "com.example.ACTION_AUTO_CARE_TAKE_BREAK"
        const val ACTION_USER_CONTINUE = "com.example.ACTION_AUTO_CARE_CONTINUE"
        const val ACTION_DISMISS_BREAK_LOCK = "com.example.ACTION_AUTO_CARE_DISMISS_LOCK"
        const val ACTION_RESET_TIMER = "com.example.ACTION_AUTO_CARE_RESET"
        const val ACTION_AUTO_CARE_UI_UPDATE = "com.example.ACTION_AUTO_CARE_UI_UPDATE"

        const val EXTRA_OPEN_AUTO_CARE = "extra_open_auto_care"
        const val EXTRA_CONTINUOUS_MINUTES = "extra_auto_care_minutes"
        const val EXTRA_AUTO_CARE_STAGE = "extra_auto_care_stage"
        const val EXTRA_AUTO_CARE_TITLE = "extra_auto_care_title"
        const val EXTRA_AUTO_CARE_MESSAGE = "extra_auto_care_message"
        const val EXTRA_AUTO_CARE_PERSONA = "extra_auto_care_persona"
        const val EXTRA_AUTO_CARE_IS_NIGHT = "extra_auto_care_is_night"
        const val EXTRA_BREAK_LOCK_UNTIL_MS = "extra_auto_care_lock_until"

        private const val TICK_INTERVAL_MS = 30_000L
        private const val SCREEN_OFF_RESET_MS = 3 * 60_000L

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun syncService(context: Context, enabled: Boolean) {
            val intent = Intent(context, AutoCareService::class.java).apply {
                action = if (enabled) ACTION_START_AUTO_CARE else ACTION_STOP_AUTO_CARE
            }
            if (enabled) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } else if (isServiceRunning) {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            if (!isServiceRunning) return
            runCatching {
                context.startService(Intent(context, AutoCareService::class.java).apply {
                    this.action = action
                })
            }
        }
    }
}
