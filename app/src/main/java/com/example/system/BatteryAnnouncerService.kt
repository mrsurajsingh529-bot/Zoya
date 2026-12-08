package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BatteryAnnouncerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var prefs: ZoyaPreferences
    private lateinit var hardware: DeviceHardwareHelper

    private var currentState: ZoyaUiState = ZoyaUiState()
    private var prefsJob: Job? = null

    private var lastKnownCharging: Boolean? = null
    private var lastKnownLevel: Int = -1
    private var lastAnnouncedDecade: Int = -1
    private val announcedTargetsThisCharge = mutableSetOf<Int>()
    private var fullChargeAlertSentThisCharge: Boolean = false
    private var fullChargeReminderSent: Boolean = false

    private val fullChargeReminderRunnable = Runnable {
        if (lastKnownCharging == true && lastKnownLevel >= 100 && !fullChargeReminderSent) {
            fullChargeReminderSent = true
            val msg = "Boss, phone full hai, charger nikal lo warna battery kharab ho jayegi."
            announceBatteryEvent(
                spokenText = msg,
                notifTitle = "100% Charge Complete Boss - Charger nikal lo",
                notifBody = msg,
                loudAlert = true,
                actionBadge = "battery_full_reminder"
            )
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val (lvl, _) = readBatterySnapshot()
                    handleBatteryUpdate(level = lvl, isCharging = true, explicitConnect = true, explicitDisconnect = false)
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val (lvl, _) = readBatterySnapshot()
                    handleBatteryUpdate(level = lvl, isCharging = false, explicitConnect = false, explicitDisconnect = true)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val levelRaw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val pct = if (levelRaw >= 0) ((levelRaw * 100f) / scale).toInt().coerceIn(0, 100) else lastKnownLevel.coerceAtLeast(0)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val charging = plugged != 0 ||
                        status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    handleBatteryUpdate(level = pct, isCharging = charging, explicitConnect = false, explicitDisconnect = false)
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

        createNotificationChannels()
        val (initLevel, initCharging) = readBatterySnapshot()
        lastKnownLevel = initLevel
        lastKnownCharging = initCharging
        lastAnnouncedDecade = (initLevel / 10) * 10
        startBatteryForeground(initLevel, initCharging)

        prefsJob = serviceScope.launch {
            prefs.stateFlow.collectLatest { state ->
                currentState = state
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching {
            ContextCompat.registerReceiver(this, batteryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val (snapLevel, snapCharging) = readBatterySnapshot()
        startBatteryForeground(snapLevel, snapCharging)

        when (intent?.action) {
            ACTION_POWER_CONNECTED_EVENT -> {
                if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this) && !FloatingOrbService.isOrbServiceRunning) {
                    FloatingOrbService.startOrb(this)
                }
                handleBatteryUpdate(snapLevel, isCharging = true, explicitConnect = true, explicitDisconnect = false)
            }
            ACTION_POWER_DISCONNECTED_EVENT -> {
                handleBatteryUpdate(snapLevel, isCharging = false, explicitConnect = false, explicitDisconnect = true)
            }
            ACTION_SIMULATE_BATTERY -> {
                val simLevel = intent.getIntExtra(EXTRA_BATTERY_LEVEL, snapLevel).coerceIn(0, 100)
                val simCharging = intent.getBooleanExtra(EXTRA_IS_CHARGING, true)
                val wasCharging = lastKnownCharging == true
                handleBatteryUpdate(
                    level = simLevel,
                    isCharging = simCharging,
                    explicitConnect = !wasCharging && simCharging,
                    explicitDisconnect = wasCharging && !simCharging
                )
            }
        }
        return START_STICKY
    }

    private fun handleBatteryUpdate(
        level: Int,
        isCharging: Boolean,
        explicitConnect: Boolean,
        explicitDisconnect: Boolean
    ) {
        val prevCharging = lastKnownCharging
        lastKnownLevel = level
        lastKnownCharging = isCharging

        // Broadcast live percentage & charging state to UI
        sendBroadcast(
            Intent(ACTION_BATTERY_UI_UPDATE).apply {
                setPackage(packageName)
                putExtra(EXTRA_BATTERY_LEVEL, level)
                putExtra(EXTRA_IS_CHARGING, isCharging)
            }
        )

        updateForegroundNotification(level, isCharging)

        // 1. Charger Connected
        if (explicitConnect || (prevCharging == false && isCharging)) {
            if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this) && !FloatingOrbService.isOrbServiceRunning) {
                FloatingOrbService.startOrb(this)
            }
            lastAnnouncedDecade = (level / 10) * 10
            announcedTargetsThisCharge.clear()
            fullChargeAlertSentThisCharge = false
            fullChargeReminderSent = false
            mainHandler.removeCallbacks(fullChargeReminderRunnable)

            val msg = "Boss, charging shuru ho gayi hai, abhi ${level}% charge hai."
            announceBatteryEvent(
                spokenText = msg,
                notifTitle = "Charging Shuru • ${level}%",
                notifBody = msg,
                loudAlert = false,
                actionBadge = "battery_charging_started"
            )
            // If plugged in already at 100%, fall through to full charge check
            if (level < 100) return
        }

        // 2. Charger Disconnected
        if (explicitDisconnect || (prevCharging == true && !isCharging)) {
            mainHandler.removeCallbacks(fullChargeReminderRunnable)
            fullChargeAlertSentThisCharge = false
            fullChargeReminderSent = false
            announcedTargetsThisCharge.clear()
            lastAnnouncedDecade = (level / 10) * 10

            // Clear active target alerts when charger is unplugged ("Target alert band kar do")
            if (currentState.batteryTargetLevels.isNotEmpty()) {
                val cleared = currentState.copy(batteryTargetLevels = emptyList())
                currentState = cleared
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(cleared) } }
                sendBroadcast(Intent(ACTION_TARGETS_CLEARED).setPackage(packageName))
            }

            val msg = "Boss, charger nikal diya, abhi ${level}% charge hai."
            announceBatteryEvent(
                spokenText = msg,
                notifTitle = "Charger Disconnected • ${level}%",
                notifBody = msg,
                loudAlert = false,
                actionBadge = "battery_charger_removed"
            )
            return
        }

        if (!isCharging) return

        // 3. Custom Target Check (supports multiple targets like 60 & 80)
        val pendingTargets = currentState.batteryTargetLevels.sorted()
        var targetFiredAtLevel = false
        for (target in pendingTargets) {
            if (target < 100 && level >= target && !announcedTargetsThisCharge.contains(target)) {
                announcedTargetsThisCharge.add(target)
                targetFiredAtLevel = true
                val spoken = "Boss, aapka phone ${target}% charge ho gaya hai."
                announceBatteryEvent(
                    spokenText = spoken,
                    notifTitle = "${target}% Charge Complete - Zoya",
                    notifBody = spoken,
                    loudAlert = true,
                    actionBadge = "battery_target_${target}"
                )
            }
        }

        // 4. Every +10% real-time step while charging (30%, 40%, 50%, ...)
        val currentDecade = (level / 10) * 10
        if (lastAnnouncedDecade < 0) {
            lastAnnouncedDecade = currentDecade
        } else if (level < 100 && currentDecade >= lastAnnouncedDecade + 10) {
            lastAnnouncedDecade = currentDecade
            if (!targetFiredAtLevel) {
                val spoken = "Boss, abhi ${currentDecade}% ho gaya"
                announceBatteryEvent(
                    spokenText = spoken,
                    notifTitle = "Charging Update • ${currentDecade}%",
                    notifBody = spoken,
                    loudAlert = false,
                    actionBadge = "battery_step_${currentDecade}"
                )
            }
        }

        // 5. Full Charge 100% + 2-Minute Unplug Reminder
        if (level >= 100 && !fullChargeAlertSentThisCharge) {
            fullChargeAlertSentThisCharge = true
            announcedTargetsThisCharge.add(100)
            val spoken = "Charge Complete Boss, ab charger nikal lo, phone full charge ho gaya hai."
            announceBatteryEvent(
                spokenText = spoken,
                notifTitle = "100% Charge Complete Boss - Charger nikal lo",
                notifBody = spoken,
                loudAlert = true,
                actionBadge = "battery_full_100"
            )
            mainHandler.removeCallbacks(fullChargeReminderRunnable)
            mainHandler.postDelayed(fullChargeReminderRunnable, FULL_REMINDER_DELAY_MS)
        }
    }

    private fun announceBatteryEvent(
        spokenText: String,
        notifTitle: String,
        notifBody: String,
        loudAlert: Boolean,
        actionBadge: String
    ) {
        postBatteryNotification(notifTitle, notifBody, loudAlert)
        if (loudAlert) {
            triggerVibration()
        }
        if (currentState.batteryVoiceEnabled) {
            hardware.speak(
                text = spokenText,
                language = currentState.selectedLanguage,
                rate = currentState.speechRate,
                pitch = currentState.speechPitch,
                cuteVoiceEnabled = currentState.cuteVoiceEnabled,
                naturalPauseEnabled = currentState.naturalPauseEnabled
            )
        }
        saveBatteryChatTurn(spokenText, actionBadge)
        sendBroadcast(
            Intent(ACTION_BATTERY_ANNOUNCEMENT).apply {
                setPackage(packageName)
                putExtra(EXTRA_ANNOUNCEMENT_TEXT, spokenText)
                putExtra(EXTRA_BATTERY_LEVEL, lastKnownLevel)
                putExtra(EXTRA_IS_CHARGING, lastKnownCharging == true)
            }
        )
    }

    private fun saveBatteryChatTurn(replyText: String, badge: String) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val mood = ZoyaCatalogs.getMood(currentState.selectedMoodId)
                val now = System.currentTimeMillis()
                val updated = currentState.copy(
                    chatMessages = (currentState.chatMessages + ChatMessage(
                        id = "bat_$now",
                        isUser = false,
                        text = replyText,
                        timestamp = now,
                        moodName = mood.name,
                        actionBadge = badge
                    )).takeLast(60),
                    lastLiveReply = replyText
                )
                currentState = updated
                prefs.saveSettings(updated)
            }
        }
    }

    private fun readBatterySnapshot(): Pair<Int, Boolean> {
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val levelRaw = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (levelRaw >= 0) ((levelRaw * 100f) / scale).toInt().coerceIn(0, 100) else 60
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val statusChannel = NotificationChannel(
                STATUS_CHANNEL_ID,
                "Zoya Battery Announcer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live charging percentage monitor"
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Zoya Charge Target & Full Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Battery target and 100% unplug reminders"
                enableVibration(true)
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setSound(
                    soundUri,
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

    private fun startBatteryForeground(level: Int, charging: Boolean) {
        val notification = buildStatusNotification(level, charging)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    private fun updateForegroundNotification(level: Int, charging: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(FOREGROUND_NOTIFICATION_ID, buildStatusNotification(level, charging))
    }

    private fun buildStatusNotification(level: Int, charging: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_BATTERY_ANNOUNCER, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            904,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val targetsStr = if (currentState.batteryTargetLevels.isNotEmpty()) {
            "Targets: ${currentState.batteryTargetLevels.joinToString(", ") { "${it}%" }}"
        } else {
            "Every +10% & 100% alert active"
        }
        return NotificationCompat.Builder(this, STATUS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (charging) "Charging • ${level}% (Zoya)" else "Battery Monitor • ${level}%")
            .setContentText(targetsStr)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun postBatteryNotification(title: String, body: String, loudAlert: Boolean) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_BATTERY_ANNOUNCER, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            905,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, if (loudAlert) ALERT_CHANNEL_ID else STATUS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (loudAlert) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
        if (loudAlert) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(ALERT_NOTIFICATION_ID, builder.build())
    }

    private fun triggerVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 400L, 200L, 450L), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(600L)
            }
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        mainHandler.removeCallbacks(fullChargeReminderRunnable)
        runCatching { unregisterReceiver(batteryReceiver) }
        prefsJob?.cancel()
        hardware.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val STATUS_CHANNEL_ID = "zoya_battery_status_channel"
        const val ALERT_CHANNEL_ID = "zoya_battery_alert_channel"
        const val FOREGROUND_NOTIFICATION_ID = 4704
        const val ALERT_NOTIFICATION_ID = 4705

        const val ACTION_START_BATTERY_MONITOR = "com.example.ACTION_START_BATTERY_MONITOR"
        const val ACTION_POWER_CONNECTED_EVENT = "com.example.ACTION_BATTERY_POWER_CONNECTED"
        const val ACTION_POWER_DISCONNECTED_EVENT = "com.example.ACTION_BATTERY_POWER_DISCONNECTED"
        const val ACTION_SIMULATE_BATTERY = "com.example.ACTION_SIMULATE_BATTERY"
        const val ACTION_BATTERY_UI_UPDATE = "com.example.ACTION_BATTERY_UI_UPDATE"
        const val ACTION_BATTERY_ANNOUNCEMENT = "com.example.ACTION_BATTERY_ANNOUNCEMENT"
        const val ACTION_TARGETS_CLEARED = "com.example.ACTION_BATTERY_TARGETS_CLEARED"

        const val EXTRA_OPEN_BATTERY_ANNOUNCER = "extra_open_battery_announcer"
        const val EXTRA_BATTERY_LEVEL = "extra_battery_level"
        const val EXTRA_IS_CHARGING = "extra_is_charging"
        const val EXTRA_ANNOUNCEMENT_TEXT = "extra_announcement_text"

        private const val FULL_REMINDER_DELAY_MS = 120_000L

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun startMonitor(context: Context, action: String = ACTION_START_BATTERY_MONITOR) {
            val intent = Intent(context, BatteryAnnouncerService::class.java).apply {
                this.action = action
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
