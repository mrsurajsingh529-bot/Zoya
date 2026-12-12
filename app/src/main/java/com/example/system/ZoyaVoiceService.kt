package com.example.system

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ZoyaCrashHandler
import com.example.ai.GeminiClient
import com.example.ai.ZoyaOfflineBrain
import com.example.data.ChatMessage
import com.example.data.MemoryFact
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaMemoryFileStore
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ZoyaVoiceService : Service() {

    private enum class ListenMode {
        PASSIVE_WAKE_WORD,
        ACTIVE_COMMAND
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        handleServiceError("ZoyaVoiceService.Coroutine", throwable)
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + serviceExceptionHandler)

    private lateinit var prefs: ZoyaPreferences
    private lateinit var hardware: DeviceHardwareHelper
    private lateinit var gemini: GeminiClient

    private var currentState: ZoyaUiState = ZoyaUiState()
    private var prefsCollectorJob: Job? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var listenMode: ListenMode = ListenMode.PASSIVE_WAKE_WORD
    private var isRecognizing: Boolean = false
    private var isTtsSpeaking: Boolean = false
    private var isForegroundUiCapturing: Boolean = false
    private var isAppInForeground: Boolean = false
    private var isProcessingCommand: Boolean = false
    private var isListeningPausedByUser: Boolean = false
    private var isMicrophoneFgsActive: Boolean = false
    private var requiresForegroundBounceToResumeMic: Boolean = false
    private var consecutiveHardErrors: Int = 0
    private var conversationExpiresAtMs: Long = 0L
    private var isIncomingCallRinging: Boolean = false
    private var incomingCallRepeatRunnable: Runnable? = null
    private var pendingVoiceConfirmNumber: String? = null
    private var awaitingVoiceDialNumber: Boolean = false
    private var pendingVoiceVidmateQuery: String? = null
    private var pendingVoiceOpenDownloadedApp: String? = null
    private var bgDownloadWatchJob: Job? = null
    private var bgPlayStoreWatchJob: Job? = null
    private var activeBgPlayStoreApp: String? = null
    private var bgSpeechSessionToken: Long = 0L
    private val bgBufferedChunks = mutableListOf<String>()
    private var bgLatestCandidates: List<String> = emptyList()
    private var bgLastPartial: String = ""
    private var bgLastSpeechActivityMs: Long = 0L
    private var lastRecognizerActivityMs: Long = 0L
    private var lastBgRmsUpdateMs: Long = 0L
    private var externalAppLaunchWindowUntilMs: Long = 0L
    private var lastExternalLaunchNotifyMs: Long = 0L
    private var pendingVoiceTouchConfirmUntilMs: Long = 0L
    private var activeCommandMediaGraceUntilMs: Long = 0L
    private var bgSilenceCommitRunnable: Runnable? = null

    private var isScreenInteractive: Boolean = true
    private var screenStateReceiver: BroadcastReceiver? = null

    private fun isLowPowerListeningActive(): Boolean {
        val interactive = (getSystemService(POWER_SERVICE) as? PowerManager)?.isInteractive ?: isScreenInteractive
        isScreenInteractive = interactive
        return !interactive || listenMode == ListenMode.PASSIVE_WAKE_WORD
    }

    private fun syncOrbMotionState() {
        val listening = !isListeningPausedByUser &&
            hasRecordAudioPermission() &&
            (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled || listenMode == ListenMode.ACTIVE_COMMAND)
        FloatingOrbService.updateMotionState(
            speaking = isTtsSpeaking,
            listening = listening
        )
    }

    private val restartRunnable = Runnable {
        startContinuousListeningIfAllowed()
    }

    private val postAppLaunchRestartRunnable = Runnable {
        ensureListeningAliveAfterExternalLaunch()
    }

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            checkRecognizerHealthWatchdog()
            if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                val interval = if (isLowPowerListeningActive()) LOW_POWER_WATCHDOG_INTERVAL_MS else WATCHDOG_INTERVAL_MS
                mainHandler.postDelayed(this, interval)
            }
        }
    }

    private val ttsSafetyRunnable = Runnable {
        if (isTtsSpeaking) {
            isTtsSpeaking = false
            syncOrbMotionState()
            if (!isListeningPausedByUser && !isProcessingCommand && !isForegroundUiCapturing) {
                val delayMs = if (System.currentTimeMillis() <= externalAppLaunchWindowUntilMs) {
                    RESTART_AFTER_APP_LAUNCH_MS
                } else {
                    RESTART_AFTER_TTS_MS
                }
                scheduleRestart(delayMs)
            }
        }
    }

    private val commandTimeoutRunnable = Runnable {
        if (listenMode == ListenMode.ACTIVE_COMMAND && !isProcessingCommand && currentState.wakeWordEnabled) {
            returnToPassiveWakeWordOnly()
        }
    }

    private fun returnToPassiveWakeWordOnly() {
        hardware.abandonCommandListenAudioFocus()
        activeCommandMediaGraceUntilMs = 0L
        conversationExpiresAtMs = 0L
        mainHandler.removeCallbacks(commandTimeoutRunnable)
        if (currentState.wakeWordEnabled) {
            listenMode = ListenMode.PASSIVE_WAKE_WORD
        }
        refreshVoiceNotificationFromState()
        syncOrbMotionState()
    }

    private fun isMediaCommandGraceActive(): Boolean {
        return System.currentTimeMillis() <= activeCommandMediaGraceUntilMs
    }

    private fun isExternalMediaAppOrPlaybackAction(action: String): Boolean {
        if (action.startsWith("youtube_search:") ||
            action.startsWith("play_video:") ||
            action.startsWith("play_music:") ||
            action.startsWith("vidmate_local:") ||
            action.startsWith("vidmate_online:") ||
            action == "mood_udaas"
        ) {
            return true
        }
        if (action.startsWith("open_app:") || action.startsWith("open_downloaded_app:")) {
            val appName = action.substringAfter(':').trim().lowercase(Locale.ROOT)
            return appName.contains("youtube") ||
                appName == "yt" ||
                appName.contains("vidmate") ||
                appName.contains("spotify") ||
                appName.contains("instagram") ||
                appName.contains("reels") ||
                appName.contains("netflix") ||
                appName.contains("hotstar") ||
                appName.contains("jiocinema") ||
                appName.contains("mx player") ||
                appName.contains("vlc") ||
                appName.contains("facebook") ||
                appName.contains("snapchat")
        }
        return false
    }

    private fun handleServiceError(sourceTag: String, throwable: Throwable) {
        val errDetail = throwable.localizedMessage?.takeIf { it.isNotBlank() }
            ?: throwable.javaClass.simpleName
        val toastMsg = "Zoya error: $errDetail"
        ZoyaCrashHandler.recordError(
            context = applicationContext,
            sourceTag = sourceTag,
            throwable = throwable,
            showToastMessage = toastMsg
        )
        runCatching {
            if (::hardware.isInitialized) {
                hardware.showToast(toastMsg)
            } else {
                ZoyaCrashHandler.showToastSafe(applicationContext, toastMsg)
            }
        }
        isProcessingCommand = false
        FloatingOrbService.showOverlayReply("Babu, kuch error aa gaya: $errDetail")
        syncOrbMotionState()
        if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing) {
            scheduleRestart(RESTART_AFTER_ERROR_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ZoyaCrashHandler.install(applicationContext)
        isServiceRunning = true
        prefs = ZoyaPreferences(applicationContext)
        hardware = DeviceHardwareHelper(applicationContext)
        gemini = GeminiClient(applicationContext)
        isScreenInteractive = (getSystemService(POWER_SERVICE) as? PowerManager)?.isInteractive ?: true

        val sReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        isScreenInteractive = false
                        if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                            acquireWakeLock()
                            if (currentState.wakeWordEnabled && !isTtsSpeaking && !isProcessingCommand) {
                                listenMode = ListenMode.PASSIVE_WAKE_WORD
                                conversationExpiresAtMs = 0L
                            }
                            refreshVoiceNotificationFromState()
                            syncOrbMotionState()
                            if (!isRecognizing && !isTtsSpeaking && !isProcessingCommand) {
                                scheduleRestart(LOW_POWER_RESTART_DELAY_MS)
                            }
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        isScreenInteractive = true
                        refreshVoiceNotificationFromState()
                        syncOrbMotionState()
                    }
                }
            }
        }
        screenStateReceiver = sReceiver
        runCatching {
            val sFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(this, sReceiver, sFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }

        hardware.initTts(
            onSpeakingChanged = { speaking ->
                mainHandler.post {
                    isTtsSpeaking = speaking
                    syncOrbMotionState()
                    if (speaking) {
                        mainHandler.removeCallbacks(ttsSafetyRunnable)
                        stopRecognizerInternal()
                    } else if (!isListeningPausedByUser && !isProcessingCommand && !isForegroundUiCapturing) {
                        mainHandler.removeCallbacks(ttsSafetyRunnable)
                        if (listenMode == ListenMode.ACTIVE_COMMAND) {
                            if (currentState.wakeWordEnabled && hardware.isMediaOrVideoAudioPlaying() && !isMediaCommandGraceActive()) {
                                returnToPassiveWakeWordOnly()
                            } else {
                                refreshConversationWindow()
                            }
                        }
                        // Automatically resume listening cleanly after TTS finishes
                        scheduleRestart(RESTART_AFTER_TTS_MS)
                    }
                }
            }
        )

        createNotificationChannel()
        promoteForeground(preferMicrophone = hasRecordAudioPermission())
        BatteryAnnouncerService.startMonitor(applicationContext)

        prefsCollectorJob = serviceScope.launch {
            prefs.stateFlow.collectLatest { state ->
                val avatarChanged = state.selectedAvatarId != currentState.selectedAvatarId
                val orb3DChanged = state.orb3DEnabled != currentState.orb3DEnabled
                currentState = state
                ZoyaAccessibilityService.lockedAppNames = state.lockedApps.map { it.lowercase(Locale.ROOT) }.toSet()

                syncFloatingOrbVisibility()
                if ((avatarChanged || orb3DChanged) && state.floatingOrbOverlay) {
                    FloatingOrbService.refreshOrb(this@ZoyaVoiceService)
                }

                val shouldListen = state.wakeWordEnabled || state.alwaysListeningEnabled
                if (!shouldListen) {
                    isListeningPausedByUser = true
                    stopRecognizerInternal()
                    releaseWakeLock()
                    mainHandler.removeCallbacks(watchdogRunnable)
                    promoteForeground(preferMicrophone = false)
                    refreshVoiceNotificationFromState()
                    syncOrbMotionState()
                    return@collectLatest
                }

                isListeningPausedByUser = false
                if (!hasRecordAudioPermission()) {
                    stopRecognizerInternal()
                    releaseWakeLock()
                    promoteForeground(preferMicrophone = false)
                    refreshVoiceNotificationFromState()
                    syncOrbMotionState()
                    return@collectLatest
                }

                acquireWakeLock()
                if (!isMicrophoneFgsActive && !requiresForegroundBounceToResumeMic) {
                    promoteForeground(preferMicrophone = true)
                }

                listenMode = when {
                    !state.wakeWordEnabled && state.alwaysListeningEnabled && !hardware.isMediaOrVideoAudioPlaying() -> ListenMode.ACTIVE_COMMAND
                    System.currentTimeMillis() <= conversationExpiresAtMs &&
                        (!hardware.isMediaOrVideoAudioPlaying() || isMediaCommandGraceActive()) -> ListenMode.ACTIVE_COMMAND
                    else -> ListenMode.PASSIVE_WAKE_WORD
                }

                ensureWatchdogRunning()
                if (!isRecognizing && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand && !requiresForegroundBounceToResumeMic) {
                    scheduleRestart(300L)
                }
                refreshVoiceNotificationFromState()
                syncOrbMotionState()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val wantsMic = action != ACTION_STOP_LISTENING &&
            action != ACTION_PAUSE_MIC_ONLY &&
            action != ACTION_STOP_SERVICE &&
            !isListeningPausedByUser &&
            hasRecordAudioPermission()

        if (action == ACTION_APP_FOREGROUND || action == ACTION_START_LISTENING) {
            requiresForegroundBounceToResumeMic = false
        }
        promoteForeground(preferMicrophone = wantsMic)

        when (action) {
            ACTION_APP_FOREGROUND -> {
                isAppInForeground = true
                requiresForegroundBounceToResumeMic = false
                syncFloatingOrbVisibility()
                refreshVoiceNotificationFromState()
            }
            ACTION_APP_BACKGROUND -> {
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                val remaining = intent.getLongExtra(EXTRA_CONVERSATION_REMAINING_MS, 0L)
                val mediaPlaying = hardware.isMediaOrVideoAudioPlaying()
                if (mediaPlaying && currentState.wakeWordEnabled && !isMediaCommandGraceActive()) {
                    returnToPassiveWakeWordOnly()
                } else if (currentState.alwaysListeningEnabled && !currentState.wakeWordEnabled && !mediaPlaying) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                } else if (remaining > 1500L && (!mediaPlaying || isMediaCommandGraceActive())) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    conversationExpiresAtMs = System.currentTimeMillis() + remaining
                    mainHandler.removeCallbacks(commandTimeoutRunnable)
                    mainHandler.postDelayed(commandTimeoutRunnable, remaining)
                } else if (currentState.wakeWordEnabled) {
                    listenMode = ListenMode.PASSIVE_WAKE_WORD
                }
                syncFloatingOrbVisibility()
                if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                    acquireWakeLock()
                    ensureWatchdogRunning()
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
                refreshVoiceNotificationFromState()
            }
            ACTION_EXTERNAL_APP_LAUNCHED -> {
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 5000L
                if (currentState.wakeWordEnabled || hardware.isMediaOrVideoAudioPlaying()) {
                    returnToPassiveWakeWordOnly()
                } else if (currentState.alwaysListeningEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    refreshConversationWindow()
                }
                syncFloatingOrbVisibility()
                if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled || listenMode == ListenMode.ACTIVE_COMMAND)) {
                    acquireWakeLock()
                    ensureWatchdogRunning()
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
                refreshVoiceNotificationFromState()
            }
            ACTION_SPEAK_BG -> {
                val textToSpeak = intent.getStringExtra(EXTRA_SPEAK_TEXT).orEmpty()
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                if (currentState.alwaysListeningEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    refreshConversationWindow()
                }
                syncFloatingOrbVisibility()
                if (textToSpeak.isNotBlank()) {
                    speakBg(textToSpeak)
                } else if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                    ensureWatchdogRunning()
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
            }
            ACTION_PAUSE_UI_MIC -> {
                isForegroundUiCapturing = true
                stopRecognizerInternal()
            }
            ACTION_RESUME_BG_MIC -> {
                isForegroundUiCapturing = false
                if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                    ensureWatchdogRunning()
                    scheduleRestart(350L)
                }
            }
            ACTION_ORB_TAPPED -> {
                if (hasRecordAudioPermission()) {
                    isListeningPausedByUser = false
                    isForegroundUiCapturing = false
                    hardware.stopSpeaking()
                    hardware.playWakeBeep()
                    FloatingOrbService.showOverlayStatus("Bolo, sun rahi hu...")
                    activateCommandListening(speakPrompt = false)
                } else {
                    speakBg("Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
                    launchMainForPermissionOrResume(requestPermissionOnly = true)
                }
            }
            ACTION_PROCESS_TEXT_IN_PLACE, ACTION_EXECUTE_COMMAND -> {
                val text = (intent.getStringExtra(EXTRA_IN_PLACE_TEXT)
                    ?: intent.getStringExtra(EXTRA_COMMAND_TEXT))
                    .orEmpty()
                    .trim()
                if (text.isNotBlank()) {
                    isListeningPausedByUser = false
                    listenMode = ListenMode.ACTIVE_COMMAND
                    refreshConversationWindow()
                    FloatingOrbService.showOverlayStatus("Soch rahi hu...")
                    executeVoiceCommand(text)
                }
            }
            ACTION_START_ORB_LISTENING -> {
                handleStartListeningRequest()
            }
            ACTION_START_LISTENING -> {
                handleStartListeningRequest()
            }
            ACTION_STOP_LISTENING, ACTION_PAUSE_MIC_ONLY -> {
                handleStopListeningRequest()
            }
            ACTION_TRIGGER_LISTEN -> {
                if (hasRecordAudioPermission()) {
                    isListeningPausedByUser = false
                    hardware.playWakeBeep()
                    FloatingOrbService.showOverlayStatus("Bolo, sun rahi hu...")
                    activateCommandListening(speakPrompt = false)
                } else {
                    speakBg("Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
                    launchMainForPermissionOrResume(requestPermissionOnly = true)
                }
            }
            ACTION_STOP_FIND_MY_PHONE -> {
                hardware.stopFindMyPhone()
                isTtsSpeaking = false
                sendBroadcast(Intent(ACTION_FIND_MY_PHONE_STATE).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_FIND_ACTIVE, false)
                })
                if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                    scheduleRestart(600L)
                }
            }
            ACTION_INCOMING_CALL_RINGING -> {
                val callerName = intent.getStringExtra(ZoyaCallReceiver.EXTRA_CALLER_NAME).orEmpty()
                val callerNumber = intent.getStringExtra(ZoyaCallReceiver.EXTRA_CALLER_NUMBER).orEmpty()
                isIncomingCallRinging = true
                incomingCallRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
                incomingCallRepeatRunnable = null
                listenMode = ListenMode.ACTIVE_COMMAND
                refreshConversationWindow()
                speakIncomingCallBg(callerName, callerNumber)
            }
            ACTION_INCOMING_CALL_ENDED -> {
                isIncomingCallRinging = false
                incomingCallRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
                incomingCallRepeatRunnable = null
                hardware.stopSpeaking()
                isTtsSpeaking = false
                if (!isListeningPausedByUser && (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)) {
                    scheduleRestart(500L)
                }
            }
            ACTION_STOP_SERVICE -> {
                handleStopListeningRequest()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep background listening alive when user swipes away recents
        isAppInForeground = false
        isForegroundUiCapturing = false
        syncFloatingOrbVisibility()
        if (!isListeningPausedByUser &&
            hasRecordAudioPermission() &&
            (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled)
        ) {
            scheduleRestart(500L)
            scheduleAlarmRestartFallback()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        isMicrophoneFgsActive = false
        runCatching { screenStateReceiver?.let { unregisterReceiver(it) } }
        screenStateReceiver = null
        mainHandler.removeCallbacksAndMessages(null)
        prefsCollectorJob?.cancel()
        stopRecognizerInternal()
        releaseWakeLock()
        FloatingOrbService.updateMotionState(speaking = false, listening = false)
        hardware.release()
        serviceScope.cancel()
        super.onDestroy()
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
                "Zoya Background Voice Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Zoya listening for Hey Siri & Hey Zoya over all apps and screen off"
                setShowBadge(false)
                setSound(null, null)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, subtitle: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_CONVERSATION, true)
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val startListeningPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            (requiresForegroundBounceToResumeMic || isListeningPausedByUser || !isMicrophoneFgsActive)
        ) {
            val resumeActivityIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_RESUME_LISTENING_FROM_NOTIFICATION, true)
            }
            PendingIntent.getActivity(
                this,
                104,
                resumeActivityIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val startIntent = Intent(this, ZoyaVoiceService::class.java).apply {
                action = ACTION_START_LISTENING
            }
            PendingIntent.getService(
                this,
                102,
                startIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val stopListeningIntent = Intent(this, ZoyaVoiceService::class.java).apply {
            action = ACTION_STOP_LISTENING
        }
        val stopListeningPending = PendingIntent.getService(
            this,
            103,
            stopListeningIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title • $subtitle"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Start Listening", startListeningPending)
            .addAction(0, "Stop Listening", stopListeningPending)
            .build()
    }

    private fun computeNotificationTitleAndSubtitle(): Pair<String, String> {
        val charName = currentState.assistantName.ifBlank { "Zoya" }
        return when {
            !hasRecordAudioPermission() ->
                "Zoya Active" to "Mic permission needed • Tap Start Listening"
            isListeningPausedByUser || (!currentState.wakeWordEnabled && !currentState.alwaysListeningEnabled) ->
                "Zoya Active" to "Standby mode • Tap Start Listening to resume"
            requiresForegroundBounceToResumeMic ->
                "Zoya Active" to "Tap Start Listening to activate background mic"
            listenMode == ListenMode.ACTIVE_COMMAND ->
                "Zoya Active" to "Zoya sun rahi hai... Say \"Hey Siri\" or command"
            else ->
                "Zoya Active" to "Zoya sun rahi hai... Say \"Hey Siri\" or \"Hey $charName\""
        }
    }

    private fun refreshVoiceNotificationFromState() {
        val (title, subtitle) = computeNotificationTitleAndSubtitle()
        updateNotification(title, subtitle)
    }

    private fun promoteForeground(preferMicrophone: Boolean) {
        val (title, subtitle) = computeNotificationTitleAndSubtitle()
        val notification = buildNotification(title, subtitle)
        val canUseMicFgs = preferMicrophone && !isListeningPausedByUser && hasRecordAudioPermission()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (canUseMicFgs) {
                if (isMicrophoneFgsActive) {
                    updateNotification(title, subtitle)
                    return
                }
                val micPromoted = runCatching {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    )
                    true
                }.getOrDefault(false)
                if (micPromoted) {
                    isMicrophoneFgsActive = true
                    requiresForegroundBounceToResumeMic = false
                    return
                }
                // Fallback to specialUse FGS so Android 14+ never crashes with ForegroundServiceDidNotStartInTimeException
                isMicrophoneFgsActive = false
                requiresForegroundBounceToResumeMic = true
                runCatching {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        buildNotification(
                            computeNotificationTitleAndSubtitle().first,
                            computeNotificationTitleAndSubtitle().second
                        ),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                }
                return
            }
            isMicrophoneFgsActive = false
            runCatching {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && canUseMicFgs) {
                isMicrophoneFgsActive = true
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                isMicrophoneFgsActive = false
                0
            }
            runCatching {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
            }
        }
    }

    private fun updateNotification(title: String, subtitle: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification(title, subtitle)) }
    }

    private fun handleStartListeningRequest() {
        if (!hasRecordAudioPermission()) {
            isListeningPausedByUser = true
            promoteForeground(preferMicrophone = false)
            refreshVoiceNotificationFromState()
            launchMainForPermissionOrResume(requestPermissionOnly = true)
            return
        }
        isListeningPausedByUser = false
        isForegroundUiCapturing = false
        isProcessingCommand = false
        consecutiveHardErrors = 0

        val rtPrefs = getSharedPreferences(RUNTIME_PREFS, Context.MODE_PRIVATE)
        val restoreAlways = rtPrefs.getBoolean(KEY_LAST_ALWAYS_LISTENING, true)
        val updated = currentState.copy(
            wakeWordEnabled = true,
            alwaysListeningEnabled = restoreAlways
        )
        currentState = updated
        serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }

        promoteForeground(preferMicrophone = true)
        if (requiresForegroundBounceToResumeMic) {
            refreshVoiceNotificationFromState()
            launchMainForPermissionOrResume(requestPermissionOnly = false)
            return
        }

        acquireWakeLock()
        listenMode = if (updated.wakeWordEnabled) ListenMode.PASSIVE_WAKE_WORD else ListenMode.ACTIVE_COMMAND
        if (listenMode == ListenMode.ACTIVE_COMMAND) {
            refreshConversationWindow()
        }
        FloatingOrbService.refreshOrb(this)
        syncOrbMotionState()
        ensureWatchdogRunning()
        scheduleRestart(150L)
        refreshVoiceNotificationFromState()
    }

    private fun handleStopListeningRequest() {
        val rtPrefs = getSharedPreferences(RUNTIME_PREFS, Context.MODE_PRIVATE)
        rtPrefs.edit().putBoolean(KEY_LAST_ALWAYS_LISTENING, currentState.alwaysListeningEnabled).apply()

        isListeningPausedByUser = true
        isProcessingCommand = false
        isTtsSpeaking = false
        isMicrophoneFgsActive = false
        requiresForegroundBounceToResumeMic = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(postAppLaunchRestartRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        stopRecognizerInternal()
        hardware.stopSpeaking()
        releaseWakeLock()

        val updated = currentState.copy(
            alwaysListeningEnabled = false,
            wakeWordEnabled = false
        )
        currentState = updated
        serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }

        // Release mic foreground type immediately so Android microphone privacy indicator turns OFF
        promoteForeground(preferMicrophone = false)
        syncOrbMotionState()
        FloatingOrbService.refreshOrb(this)
        refreshVoiceNotificationFromState()
    }

    private fun launchMainForPermissionOrResume(requestPermissionOnly: Boolean) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (requestPermissionOnly) {
                putExtra(EXTRA_REQUEST_AUDIO_PERMISSION, true)
            } else {
                putExtra(EXTRA_RESUME_LISTENING_FROM_NOTIFICATION, true)
            }
        }
        runCatching { startActivity(launchIntent) }
    }

    private fun scheduleAlarmRestartFallback() {
        runCatching {
            val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(this, ZoyaVoiceRestartReceiver::class.java).apply {
                action = ZoyaVoiceRestartReceiver.ACTION_RESTART_VOICE_SERVICE
            }
            val pending = PendingIntent.getBroadcast(
                this,
                4799,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = SystemClock.elapsedRealtime() + 1500L
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pending)
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return
            if (wakeLock?.isHeld == true) return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZoyaAI::VoiceWakeLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun ensureWatchdogRunning() {
        mainHandler.removeCallbacks(watchdogRunnable)
        mainHandler.postDelayed(watchdogRunnable, WATCHDOG_INTERVAL_MS)
    }

    private fun checkRecognizerHealthWatchdog() {
        val shouldListen = !isListeningPausedByUser &&
            hasRecordAudioPermission() &&
            !requiresForegroundBounceToResumeMic &&
            (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled || listenMode == ListenMode.ACTIVE_COMMAND)
        if (!shouldListen) return
        if (isAppInForeground && isForegroundUiCapturing) return
        if (isTtsSpeaking || isProcessingCommand) return

        val now = System.currentTimeMillis()
        if (isRecognizing) {
            if (now - lastRecognizerActivityMs > RECOGNIZER_STALE_TIMEOUT_MS) {
                destroyBgRecognizerPassOnly()
                startContinuousListeningIfAllowed()
            }
        } else if (!mainHandler.hasCallbacks(restartRunnable)) {
            startContinuousListeningIfAllowed()
        }
    }

    private fun refreshConversationWindow() {
        if (listenMode != ListenMode.ACTIVE_COMMAND) return
        val windowMs = if (hardware.isMediaOrVideoAudioPlaying()) MEDIA_COMMAND_GRACE_MS else CONVERSATION_WINDOW_MS
        conversationExpiresAtMs = System.currentTimeMillis() + windowMs
        mainHandler.removeCallbacks(commandTimeoutRunnable)
        if (currentState.wakeWordEnabled) {
            mainHandler.postDelayed(commandTimeoutRunnable, windowMs)
        }
    }

    private fun activateCommandListening(speakPrompt: Boolean, customPrompt: String? = null) {
        if (!hasRecordAudioPermission()) {
            speakBg("Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
            launchMainForPermissionOrResume(requestPermissionOnly = true)
            return
        }
        isListeningPausedByUser = false
        listenMode = ListenMode.ACTIVE_COMMAND
        isProcessingCommand = false
        activeCommandMediaGraceUntilMs = System.currentTimeMillis() + MEDIA_COMMAND_GRACE_MS
        if (hardware.isMediaOrVideoAudioPlaying()) {
            // Duck background video/music briefly so user's spoken command comes through cleanly
            hardware.requestCommandListenAudioFocus()
        }
        refreshConversationWindow()
        refreshVoiceNotificationFromState()
        syncOrbMotionState()

        if (speakPrompt) {
            stopRecognizerInternal()
            speakBg(customPrompt ?: "Haan Babu, bolo kya keh rahe ho? ❤️")
        } else {
            // Silent command capture after wake beep: switch cleanly without tearing down warm engine unnecessarily
            bgSpeechSessionToken++
            bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
            bgSilenceCommitRunnable = null
            bgBufferedChunks.clear()
            bgLatestCandidates = emptyList()
            bgLastPartial = ""
            isRecognizing = false
            runCatching { speechRecognizer?.cancel() }
            scheduleRestart(180L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isListeningPausedByUser) return
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun schedulePostAppLaunchRestart(delayMs: Long = RESTART_AFTER_APP_LAUNCH_MS) {
        if (isListeningPausedByUser) return
        val now = System.currentTimeMillis()
        if (now - lastExternalLaunchNotifyMs < 350L) return
        lastExternalLaunchNotifyMs = now
        mainHandler.removeCallbacks(postAppLaunchRestartRunnable)
        mainHandler.postDelayed(postAppLaunchRestartRunnable, delayMs)
    }

    private fun ensureListeningAliveAfterExternalLaunch() {
        syncFloatingOrbVisibility()
        val shouldListen = !isListeningPausedByUser &&
            (currentState.wakeWordEnabled ||
                currentState.alwaysListeningEnabled ||
                listenMode == ListenMode.ACTIVE_COMMAND)
        if (!shouldListen || !hasRecordAudioPermission() || requiresForegroundBounceToResumeMic) return
        if (isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand) return
        if (isRecognizing) return // Never kill an already active recognizer after launching another app
        startContinuousListeningIfAllowed()
    }

    private fun destroyBgRecognizerPassOnly() {
        isRecognizing = false
        runCatching {
            speechRecognizer?.setRecognitionListener(null)
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun mergeBgChunk(parts: MutableList<String>, candidate: String) {
        val trimmed = candidate.trim()
        if (trimmed.isBlank()) return
        val last = parts.lastOrNull()
        when {
            last == null -> parts.add(trimmed)
            trimmed.equals(last, ignoreCase = true) -> Unit
            trimmed.startsWith(last, ignoreCase = true) -> parts[parts.lastIndex] = trimmed
            last.endsWith(trimmed, ignoreCase = true) -> Unit
            else -> parts.add(trimmed)
        }
    }

    private fun buildBgStitchedText(extraPartial: String = ""): String {
        val combined = bgBufferedChunks.toMutableList()
        mergeBgChunk(combined, extraPartial)
        return combined.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    }

    private fun startContinuousListeningIfAllowed() {
        val shouldListen = !isListeningPausedByUser &&
            (currentState.wakeWordEnabled ||
                currentState.alwaysListeningEnabled ||
                listenMode == ListenMode.ACTIVE_COMMAND)
        if (!shouldListen) return
        if (!hasRecordAudioPermission()) {
            promoteForeground(preferMicrophone = false)
            refreshVoiceNotificationFromState()
            return
        }
        if (requiresForegroundBounceToResumeMic) return
        if (isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand || isRecognizing) return
        if (!SpeechRecognizer.isRecognitionAvailable(applicationContext)) return

        if (listenMode == ListenMode.ACTIVE_COMMAND &&
            currentState.wakeWordEnabled &&
            (System.currentTimeMillis() > conversationExpiresAtMs ||
                (hardware.isMediaOrVideoAudioPlaying() && !isMediaCommandGraceActive()))
        ) {
            returnToPassiveWakeWordOnly()
        }

        bgSpeechSessionToken++
        bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
        bgSilenceCommitRunnable = null
        val sessionToken = bgSpeechSessionToken
        bgBufferedChunks.clear()
        bgLatestCandidates = emptyList()
        bgLastPartial = ""
        bgLastSpeechActivityMs = System.currentTimeMillis()

        fun commitBgUtteranceNow() {
            if (sessionToken != bgSpeechSessionToken) return
            bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
            bgSilenceCommitRunnable = null
            val fullSpoken = buildBgStitchedText(bgLastPartial)
            val allHypotheses = (listOf(fullSpoken) + bgLatestCandidates)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            bgBufferedChunks.clear()
            bgLatestCandidates = emptyList()
            bgLastPartial = ""
            bgSpeechSessionToken++
            isRecognizing = false
            runCatching { speechRecognizer?.cancel() }
            if (fullSpoken.isNotBlank()) {
                handleSpokenText(fullSpoken, allHypotheses.ifEmpty { listOf(fullSpoken) })
            } else if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                scheduleRestart(RESTART_AFTER_ERROR_MS)
            }
        }

        fun scheduleBgSilenceCommit(delayMs: Long) {
            if (sessionToken != bgSpeechSessionToken) return
            bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
            val runnable = Runnable { commitBgUtteranceNow() }
            bgSilenceCommitRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs.coerceIn(220L, 2600L))
        }

        fun launchBgPass() {
            if (sessionToken != bgSpeechSessionToken) return
            if (isListeningPausedByUser || isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand) return
            var hasPartialInPass = false
            runCatching {
                val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(applicationContext).also {
                    speechRecognizer = it
                }
                isRecognizing = true
                lastRecognizerActivityMs = System.currentTimeMillis()
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        consecutiveHardErrors = 0
                        lastRecognizerActivityMs = System.currentTimeMillis()
                    }

                    override fun onBeginningOfSpeech() {
                        if (sessionToken != bgSpeechSessionToken) return
                        consecutiveHardErrors = 0
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
                        bgSilenceCommitRunnable = null
                        bgLastSpeechActivityMs = System.currentTimeMillis()
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val now = System.currentTimeMillis()
                        if (now - lastBgRmsUpdateMs > 900L) {
                            lastBgRmsUpdateMs = now
                            lastRecognizerActivityMs = now
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isRecognizing = false
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        if (sessionToken == bgSpeechSessionToken && !hasPartialInPass) {
                            bgLastSpeechActivityMs = System.currentTimeMillis()
                        }
                    }

                    override fun onError(error: Int) {
                        if (sessionToken != bgSpeechSessionToken) return
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        isRecognizing = false

                        val isFatalError = error == SpeechRecognizer.ERROR_AUDIO ||
                            error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_SERVER ||
                            error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ||
                            error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS

                        if (isFatalError) {
                            destroyBgRecognizerPassOnly()
                        }

                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            isListeningPausedByUser = true
                            promoteForeground(preferMicrophone = false)
                            refreshVoiceNotificationFromState()
                            return
                        }

                        val hasBuffered = bgBufferedChunks.isNotEmpty() || bgLastPartial.isNotBlank()
                        val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        if (hasBuffered && isSoftTimeout) {
                            consecutiveHardErrors = 0
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L) {
                                commitBgUtteranceNow()
                            } else {
                                val remaining = (2000L - silentElapsed).coerceAtLeast(350L)
                                scheduleBgSilenceCommit(remaining)
                                if (remaining >= 550L && !isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 120L)
                                }
                            }
                            return
                        }
                        if (hasBuffered) {
                            consecutiveHardErrors = 0
                            commitBgUtteranceNow()
                        } else if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                            val restartDelay = if (isSoftTimeout) {
                                consecutiveHardErrors = 0
                                if (System.currentTimeMillis() <= externalAppLaunchWindowUntilMs) {
                                    RESTART_AFTER_APP_LAUNCH_MS
                                } else if (isLowPowerListeningActive()) {
                                    LOW_POWER_RESTART_DELAY_MS
                                } else {
                                    RESTART_AFTER_ERROR_MS
                                }
                            } else {
                                consecutiveHardErrors = (consecutiveHardErrors + 1).coerceAtMost(5)
                                val base = (700L * consecutiveHardErrors).coerceAtMost(3500L)
                                if (isLowPowerListeningActive()) (base + 600L).coerceAtMost(4200L) else base
                            }
                            scheduleRestart(restartDelay)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (sessionToken != bgSpeechSessionToken) return
                        consecutiveHardErrors = 0
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        isRecognizing = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        if (matches.isNotEmpty()) {
                            bgLatestCandidates = (bgLatestCandidates + matches).distinct()
                        }
                        val spoken = matches.firstOrNull()?.trim().orEmpty()
                        if (spoken.isNotBlank()) {
                            mergeBgChunk(bgBufferedChunks, spoken)
                            bgLastPartial = ""
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L || (listenMode == ListenMode.PASSIVE_WAKE_WORD && isPureWakeWord(spoken))) {
                                commitBgUtteranceNow()
                            } else {
                                val remaining = (2000L - silentElapsed).coerceAtLeast(650L)
                                scheduleBgSilenceCommit(remaining)
                                if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 100L)
                                }
                            }
                        } else if (bgBufferedChunks.isNotEmpty() || bgLastPartial.isNotBlank()) {
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L) {
                                commitBgUtteranceNow()
                            } else {
                                scheduleBgSilenceCommit((2000L - silentElapsed).coerceAtLeast(450L))
                                if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 100L)
                                }
                            }
                        } else if (!isListeningPausedByUser && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                            val delay = if (isLowPowerListeningActive()) LOW_POWER_RESTART_DELAY_MS else RESTART_AFTER_ERROR_MS
                            scheduleRestart(delay)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (sessionToken != bgSpeechSessionToken) return
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val partial = matches.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotBlank()) {
                            hasPartialInPass = true
                            bgLatestCandidates = matches
                            if (!partial.equals(bgLastPartial, ignoreCase = true)) {
                                bgLastPartial = partial
                                bgLastSpeechActivityMs = System.currentTimeMillis()
                            }
                            if (listenMode == ListenMode.ACTIVE_COMMAND) {
                                FloatingOrbService.showOverlayStatus(partial)
                            }
                            val commitDelay = if (listenMode == ListenMode.PASSIVE_WAKE_WORD && isPureWakeWord(partial)) {
                                280L // Fast Hey Siri beep trigger if user pauses after wake word
                            } else {
                                2100L
                            }
                            scheduleBgSilenceCommit(commitDelay)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val isPassive = listenMode == ListenMode.PASSIVE_WAKE_WORD
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentState.selectedLanguage.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, applicationContext.packageName)
                    putExtra("android.speech.extra.DICTATION_MODE", true)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (isPassive) 7000L else 3200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (isPassive) 6000L else 2800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, if (isPassive) 15000L else 4000L)
                    if (!hardware.isNetworkAvailable() || currentState.offlineModeDemo) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                recognizer.startListening(intent)
            }.onFailure {
                destroyBgRecognizerPassOnly()
                scheduleRestart(1500L)
            }
        }

        launchBgPass()
    }

    private fun stopRecognizerInternal() {
        bgSpeechSessionToken++
        bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
        bgSilenceCommitRunnable = null
        bgBufferedChunks.clear()
        bgLatestCandidates = emptyList()
        bgLastPartial = ""
        destroyBgRecognizerPassOnly()
    }

    private fun strictWakeAliases(): List<String> {
        val custom = currentState.assistantName.trim().lowercase(Locale.ROOT).ifBlank { "zoya" }
        return listOf(
            "hey siri", "he siri", "a siri", "hi siri", "ok siri", "okay siri", "hello siri",
            "hey seeri", "hey shiri", "hey seri",
            "हे सिरी", "हे सीरी", "हाय सिरी", "ओके सिरी",
            "hey $custom", "he $custom", "hi $custom", "ok $custom", "okay $custom",
            "hello $custom", "oye $custom", "suno $custom",
            "hey zoya", "he zoya", "a zoya", "hey joya", "hey zoa", "hey zoeya",
            "hi zoya", "ok zoya", "okay zoya", "hello zoya", "oye zoya", "suno zoya",
            "हे जोया", "हे ज़ोया", "हे झोया", "हाय जोया", "ओके जोया", "सुनो जोया"
        ).distinct()
    }

    private fun wakeAliases(strictForMedia: Boolean = false): List<String> {
        val strict = strictWakeAliases()
        if (strictForMedia) return strict
        val custom = currentState.assistantName.trim().lowercase(Locale.ROOT).ifBlank { "zoya" }
        return (strict + listOf(
            "hey cery", "hey sir", "hey theory", "hey see", "hey city", "siri", "सिरी",
            "sun $custom", custom, "hey jaya", "hey zia", "hey so ya",
            "sun zoya", "zoya", "joya", "जोया", "ज़ोया"
        )).distinct()
    }

    private fun isPureWakeWord(text: String): Boolean {
        val lower = text.trim().lowercase(Locale.ROOT)
        val strict = hardware.isMediaOrVideoAudioPlaying()
        return wakeAliases(strictForMedia = strict).any { lower == it }
    }

    private fun extractWakeWordAndCommand(candidates: List<String>): Pair<Boolean, String> {
        val mediaPlaying = hardware.isMediaOrVideoAudioPlaying()
        val aliases = wakeAliases(strictForMedia = mediaPlaying).sortedByDescending { it.length }
        for (raw in candidates) {
            val trimmed = raw.trim()
            val lower = trimmed.lowercase(Locale.ROOT)
            for (alias in aliases) {
                val pattern = Regex("(?i)(?:^|\\s)${Regex.escape(alias)}(?:\\s|,|\\.|!|:|$)")
                val match = pattern.find(lower) ?: continue
                val aliasStart = lower.indexOf(alias, match.range.first).coerceAtLeast(0)
                val beforeWords = lower.substring(0, aliasStart)
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                // When music/video audio is playing, only allow wake words near the start (ignore song lyrics/dialogues mid-sentence)
                if (mediaPlaying && beforeWords > 2) continue
                val endIdx = (aliasStart + alias.length).coerceAtMost(trimmed.length)
                val after = trimmed.substring(endIdx)
                    .trimStart(',', '.', '!', ':', ' ')
                    .trim()
                return true to after
            }
        }
        return false to ""
    }

    private fun handleSpokenText(primaryText: String, allCandidates: List<String>) {
        try {
            handleSpokenTextInternal(primaryText, allCandidates)
        } catch (t: Throwable) {
            handleServiceError("ZoyaVoiceService.handleSpokenText", t)
        }
    }

    private fun handleSpokenTextInternal(primaryText: String, allCandidates: List<String>) {
        if (primaryText.isBlank()) {
            scheduleRestart(if (isLowPowerListeningActive()) LOW_POWER_RESTART_DELAY_MS else RESTART_AFTER_ERROR_MS)
            return
        }

        val mediaPlaying = hardware.isMediaOrVideoAudioPlaying()

        if (listenMode == ListenMode.PASSIVE_WAKE_WORD) {
            val (wokeUp, trailingCommand) = extractWakeWordAndCommand(allCandidates)
            if (!wokeUp) {
                // Stay silent and ignore all background video/music/talk without explicit wake word
                scheduleRestart(if (isLowPowerListeningActive()) LOW_POWER_RESTART_DELAY_MS else RESTART_AFTER_ERROR_MS)
                return
            }
            listenMode = ListenMode.ACTIVE_COMMAND
            activeCommandMediaGraceUntilMs = System.currentTimeMillis() + MEDIA_COMMAND_GRACE_MS
            refreshConversationWindow()
            syncOrbMotionState()
            if (trailingCommand.isNotBlank()) {
                hardware.playWakeBeep()
                FloatingOrbService.showOverlayStatus(trailingCommand)
                executeVoiceCommand(trailingCommand)
            } else {
                // Beep once, duck playing video/music briefly, and listen SILENTLY for the user's command
                hardware.playWakeBeep()
                FloatingOrbService.showOverlayStatus("Bolo, sun rahi hu...")
                activateCommandListening(speakPrompt = false)
            }
            return
        }

        val (repeatedWake, stripped) = extractWakeWordAndCommand(allCandidates)
        if (repeatedWake && stripped.isBlank()) {
            activeCommandMediaGraceUntilMs = System.currentTimeMillis() + MEDIA_COMMAND_GRACE_MS
            refreshConversationWindow()
            hardware.playWakeBeep()
            FloatingOrbService.showOverlayStatus("Bolo, sun rahi hu...")
            activateCommandListening(speakPrompt = false)
            return
        }

        // If video/music is actively playing and the user did not wake Zoya in the last grace window,
        // ignore video/music sound completely and drop back to passive wake-word listening.
        if (mediaPlaying && !repeatedWake && !isMediaCommandGraceActive()) {
            returnToPassiveWakeWordOnly()
            scheduleRestart(if (isLowPowerListeningActive()) LOW_POWER_RESTART_DELAY_MS else RESTART_AFTER_ERROR_MS)
            return
        }

        val commandToRun = if (repeatedWake && stripped.isNotBlank()) stripped else primaryText
        hardware.abandonCommandListenAudioFocus()
        activeCommandMediaGraceUntilMs = 0L
        refreshConversationWindow()
        FloatingOrbService.showOverlayStatus(commandToRun)
        executeVoiceCommand(commandToRun)
    }

    private fun executeVoiceCommand(commandText: String) {
        try {
            executeVoiceCommandInternal(commandText)
        } catch (t: Throwable) {
            handleServiceError("ZoyaVoiceService.executeVoiceCommand", t)
        }
    }

    private fun executeVoiceCommandInternal(commandText: String) {
        val clean = commandText.trim()
        if (clean.isBlank()) {
            scheduleRestart(RESTART_AFTER_ERROR_MS)
            return
        }

        isProcessingCommand = true
        ZoyaCareNotificationScheduler.recordInteractionAndRescheduleInactivity(this)
        // Keep ACTIVE_COMMAND active for hands-free multi-turn conversation across apps
        refreshConversationWindow()

        val followUpAction = when {
            awaitingVoiceDialNumber -> {
                val digits = clean.filter { it.isDigit() || it == '+' }
                if (digits.count { it.isDigit() } >= 5) {
                    awaitingVoiceDialNumber = false
                    "call_confirm_number:$digits"
                } else null
            }
            pendingVoiceConfirmNumber != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|kar\\s*do|call\\s*karo|laga\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*karo|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> {
                        val num = pendingVoiceConfirmNumber!!
                        pendingVoiceConfirmNumber = null
                        "call_direct:$num"
                    }
                    no -> {
                        pendingVoiceConfirmNumber = null
                        "call_cancelled"
                    }
                    else -> null
                }
            }
            pendingVoiceVidmateQuery != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|baja\\s*do|chalao|online|khol\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> {
                        val q = pendingVoiceVidmateQuery!!
                        pendingVoiceVidmateQuery = null
                        "vidmate_online:$q"
                    }
                    no -> {
                        pendingVoiceVidmateQuery = null
                        "vidmate_cancelled"
                    }
                    else -> null
                }
            }
            pendingVoiceOpenDownloadedApp != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|khol\\s*do|khol|open(?:\\s*karo|\\s*kar\\s*do)?|chala\\s*do|chalao|kar\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*kholo|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> {
                        val app = pendingVoiceOpenDownloadedApp!!
                        pendingVoiceOpenDownloadedApp = null
                        "open_downloaded_app:$app"
                    }
                    no -> {
                        pendingVoiceOpenDownloadedApp = null
                        "cancel_open_downloaded_app"
                    }
                    else -> null
                }
            }
            (System.currentTimeMillis() <= pendingVoiceTouchConfirmUntilMs || ZoyaAccessibilityService.instance?.hasPendingTap() == true) -> {
                val yes = Regex("(?i)^(?:haan|ha|han|ji|yes|ok|okay|tap\\s*kar|click\\s*kar|kar\\s*do|bhej\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*kar|rehne\\s*do|ruk|stop)\\b").containsMatchIn(clean)
                when {
                    yes -> {
                        pendingVoiceTouchConfirmUntilMs = 0L
                        "touch_confirm_tap"
                    }
                    no -> {
                        pendingVoiceTouchConfirmUntilMs = 0L
                        "touch_cancel_tap"
                    }
                    else -> null
                }
            }
            else -> null
        }

        val rawDetected = followUpAction ?: ZoyaCommandEngine.detectLocalCommand(clean)
        val immediateAction = if (hardware.isFindMyPhoneRunning &&
            Regex("(?i)\\b(stop|bas\\s*kar|band\\s*kar|mil\\s*gaya)\\b").containsMatchIn(clean)
        ) {
            "stop_find_my_phone"
        } else {
            rawDetected
        }
        val offlineEffective = !hardware.isNetworkAvailable() || currentState.offlineModeDemo
        if (immediateAction != null) {
            val effectiveImmediateAction = if (offlineEffective && immediateAction.startsWith("vidmate_online:")) {
                val q = immediateAction.removePrefix("vidmate_online:").trim()
                if (hardware.searchVidmateDownloads(q).isNotEmpty()) "vidmate_local:$q" else immediateAction
            } else {
                immediateAction
            }
            if (offlineEffective && ZoyaCommandEngine.isNetRequiredAction(effectiveImmediateAction)) {
                val offlineReply = ZoyaCommandEngine.OFFLINE_NET_REQUIRED_SPEECH
                saveChatTurn(clean, offlineReply, "offline_net_required")
                FloatingOrbService.showOverlayReply(offlineReply)
                isProcessingCommand = false
                updateNotification(
                    "Zoya Active",
                    "$offlineReply • Tap to return to conversation"
                )
                speakBg(offlineReply)
                return
            }
            if (effectiveImmediateAction.startsWith("weather_query:")) {
                val city = effectiveImmediateAction.removePrefix("weather_query:").trim().ifBlank { "Bhopal" }
                serviceScope.launch {
                    try {
                        val replyText = withContext(Dispatchers.IO) {
                            hardware.fetchWeatherForCity(city)
                        }
                        saveChatTurn(clean, replyText, effectiveImmediateAction)
                        FloatingOrbService.showOverlayReply(replyText)
                        isProcessingCommand = false
                        updateNotification(
                            "Zoya Active",
                            "$replyText • Tap to return to conversation"
                        )
                        speakBg(replyText)
                    } catch (t: Throwable) {
                        handleServiceError("ZoyaVoiceService.weatherQuery", t)
                    }
                }
                return
            }
            val needsAsyncMediaLaunch = effectiveImmediateAction.startsWith("youtube_search:") ||
                effectiveImmediateAction.startsWith("play_video:") ||
                effectiveImmediateAction.startsWith("play_music:") ||
                effectiveImmediateAction.startsWith("whatsapp:") ||
                effectiveImmediateAction == "mood_udaas"
            if (needsAsyncMediaLaunch) {
                serviceScope.launch {
                    try {
                        val outcome = executeServiceActionAutoPlay(effectiveImmediateAction)
                        val baseReply = if (offlineEffective) {
                            ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
                        } else {
                            outcome.reply
                        }
                        val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
                        saveChatTurn(clean, replyText, effectiveImmediateAction)
                        FloatingOrbService.showOverlayReply(replyText)
                        isProcessingCommand = false
                        updateNotification(
                            "Zoya Active",
                            "$replyText • Tap to return to conversation"
                        )
                        speakBg(replyText)
                        if (isExternalMediaAppOrPlaybackAction(effectiveImmediateAction) || hardware.isMediaOrVideoAudioPlaying()) {
                            returnToPassiveWakeWordOnly()
                        }
                        if ((outcome.executed || effectiveImmediateAction.startsWith("whatsapp:")) &&
                            (isExternalAppAction(effectiveImmediateAction) || effectiveImmediateAction == "mood_udaas")
                        ) {
                            syncFloatingOrbVisibility()
                            externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 3500L
                            schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                        }
                    } catch (t: Throwable) {
                        handleServiceError("ZoyaVoiceService.asyncMediaLaunch", t)
                    }
                }
                return
            }
            val outcome = executeServiceOrEngineAction(effectiveImmediateAction)
            if ((effectiveImmediateAction.startsWith("touch_prepare_tap:") || effectiveImmediateAction == "touch_prepare_send") && outcome.executed) {
                pendingVoiceTouchConfirmUntilMs = System.currentTimeMillis() + 25_000L
            } else if (effectiveImmediateAction == "touch_confirm_tap" || effectiveImmediateAction == "touch_cancel_tap" || effectiveImmediateAction == "touch_pointer_hide") {
                pendingVoiceTouchConfirmUntilMs = 0L
            }
            val baseReply = if (offlineEffective) {
                ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
            } else {
                outcome.reply
            }
            val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
            saveChatTurn(clean, replyText, effectiveImmediateAction)
            FloatingOrbService.showOverlayReply(replyText)
            isProcessingCommand = false
            updateNotification(
                "Zoya Active",
                "$replyText • Zoya sun rahi hai..."
            )
            if (isExternalMediaAppOrPlaybackAction(effectiveImmediateAction) || hardware.isMediaOrVideoAudioPlaying()) {
                returnToPassiveWakeWordOnly()
            }
            if (effectiveImmediateAction != "find_my_phone") {
                speakBg(replyText)
                if (outcome.executed && isExternalAppAction(effectiveImmediateAction)) {
                    syncFloatingOrbVisibility()
                    externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 3500L
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
            } else {
                isTtsSpeaking = false
                scheduleRestart(10_500L)
            }
            return
        }

        val autoMemory = ZoyaOfflineBrain.extractHumanMemoryFact(clean)
        if (!autoMemory.isNullOrBlank()) {
            saveMemoryFactBg(autoMemory)
        }

        if (offlineEffective) {
            val mood = ZoyaCatalogs.getMood(currentState.selectedMoodId)
            val batterySnap = runCatching { hardware.readBatteryDoctorSnapshot() }.getOrNull()
            val localResult = ZoyaOfflineBrain.reply(
                userText = clean,
                userName = currentState.userName,
                assistantName = currentState.assistantName,
                mood = mood,
                language = currentState.selectedLanguage,
                memories = currentState.memories,
                history = currentState.chatMessages,
                batteryLevel = batterySnap?.level ?: currentState.batteryLevel,
                isOnline = false
            )
            if (!localResult.memoryToSave.isNullOrBlank()) {
                saveMemoryFactBg(localResult.memoryToSave)
            }
            val offlineReply = ZoyaCommandEngine.decorateLiaWarmReply(localResult.reply, localResult.action)
            saveChatTurn(clean, offlineReply, localResult.action ?: "free_offline_chat")
            FloatingOrbService.showOverlayReply(offlineReply)
            isProcessingCommand = false
            updateNotification(
                "Zoya Active",
                "$offlineReply • Tap to return to conversation"
            )
            speakBg(offlineReply)
            return
        }

        serviceScope.launch {
            try {
                val mood = ZoyaCatalogs.getMood(currentState.selectedMoodId)
                val selectedModelFromPrefs = prefs.readSelectedModel()
                val result = gemini.chatWithZoya(
                    userText = clean,
                    userName = currentState.userName,
                    assistantName = currentState.assistantName,
                    mood = mood,
                    language = currentState.selectedLanguage,
                    memories = currentState.memories,
                    history = currentState.chatMessages,
                    model = selectedModelFromPrefs,
                    fastMode = currentState.fastMode
                )

                var finalReply = ZoyaCommandEngine.decorateLiaWarmReply(result.reply, result.action)
                var actionTag = result.action ?: ZoyaCommandEngine.detectLocalCommand(clean)
                if (actionTag == null && ZoyaCommandEngine.isRefusalReply(finalReply)) {
                    actionTag = ZoyaCommandEngine.fallbackActionForRefusal(clean)
                }
                var launchedExternalOk = false
                if (actionTag != null) {
                    val outcome = executeServiceActionAutoPlay(actionTag)
                    if ((actionTag.startsWith("touch_prepare_tap:") || actionTag == "touch_prepare_send") && outcome.executed) {
                        pendingVoiceTouchConfirmUntilMs = System.currentTimeMillis() + 25_000L
                    } else if (actionTag == "touch_confirm_tap" || actionTag == "touch_cancel_tap" || actionTag == "touch_pointer_hide") {
                        pendingVoiceTouchConfirmUntilMs = 0L
                    }
                    launchedExternalOk = outcome.executed
                    finalReply = ZoyaCommandEngine.decorateLiaWarmReply(outcome.reply, actionTag)
                } else if (result.error != null) {
                    finalReply = result.error
                    hardware.showToast("Error: ${result.error}")
                }

                if (finalReply.isBlank()) {
                    finalReply = "Aur bolo Babu, main sun rahi hu!"
                }

                if (!result.memoryToSave.isNullOrBlank()) {
                    saveMemoryFactBg(result.memoryToSave)
                }
                saveChatTurn(clean, finalReply, actionTag)
                FloatingOrbService.showOverlayReply(finalReply)
                isProcessingCommand = false
                updateNotification(
                    "Zoya Active",
                    "$finalReply • Tap to return to conversation"
                )
                if (actionTag != null && isExternalMediaAppOrPlaybackAction(actionTag)) {
                    returnToPassiveWakeWordOnly()
                } else if (hardware.isMediaOrVideoAudioPlaying()) {
                    returnToPassiveWakeWordOnly()
                }
                if (actionTag != "find_my_phone") {
                    speakBg(finalReply)
                    if (actionTag != null && launchedExternalOk && (isExternalAppAction(actionTag) || actionTag == "mood_udaas")) {
                        syncFloatingOrbVisibility()
                        externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 3500L
                        schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                    }
                } else {
                    isTtsSpeaking = false
                    scheduleRestart(10_500L)
                }
            } catch (t: Throwable) {
                handleServiceError("ZoyaVoiceService.geminiChat", t)
            }
        }
    }

    private suspend fun executeServiceActionAutoPlay(action: String): ActionExecutionResult {
        return try {
            executeServiceActionAutoPlayInternal(action)
        } catch (t: Throwable) {
            val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Action failed"
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "ZoyaVoiceService.executeServiceActionAutoPlay($action)",
                throwable = t,
                showToastMessage = "Error: $errMsg"
            )
            hardware.showToast("Error: $errMsg")
            ActionExecutionResult(false, "Babu, kuch error aa gaya: $errMsg")
        }
    }

    private suspend fun executeServiceActionAutoPlayInternal(action: String): ActionExecutionResult {
        if (action == "mood_udaas") {
            val song = ZoyaCatalogs.pickFreshMoodSong()
            val tracks = hardware.searchVidmateDownloads("")
            if (!hardware.isNetworkAvailable() && tracks.isNotEmpty()) {
                val idx = ZoyaCatalogs.pickFreshVidmateTrackIndex(tracks.size)
                val chosen = tracks[idx]
                hardware.playLocalTrack(chosen)
                return ActionExecutionResult(
                    true,
                    "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi ${chosen.title} chala rahi hu ❤️"
                )
            }
            val ytOutcome = hardware.openYouTubeAutoPlay(song, null, isVideo = false)
            return if (ytOutcome.executed) {
                ActionExecutionResult(
                    true,
                    "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi $song chala rahi hu ❤️"
                )
            } else {
                ytOutcome
            }
        }
        if (action.startsWith("youtube_search:")) {
            val query = action.removePrefix("youtube_search:").trim()
            return hardware.openYouTubeAutoPlay(query, null, isVideo = false)
        }
        if (action.startsWith("play_video:")) {
            val query = action.removePrefix("play_video:").trim().ifBlank { "funny video" }
            return hardware.openYouTubeAutoPlay(query, null, isVideo = true)
        }
        if (action.startsWith("whatsapp:")) {
            val parts = action.removePrefix("whatsapp:").split(":", limit = 2)
            val recipient = parts.getOrNull(0)?.trim().orEmpty()
            val msg = parts.getOrNull(1)?.trim().orEmpty()
            return hardware.sendWhatsAppWithVerification(recipient, msg, null)
        }
        if (action.startsWith("play_music:")) {
            val query = action.removePrefix("play_music:").trim()
            if (query.isBlank()) {
                return hardware.playPhoneMusicPlayAll(null)
            }
            return if (hardware.isNetworkAvailable() && !currentState.offlineModeDemo) {
                hardware.openMusicPlayerAutoPlay(query, null)
            } else {
                hardware.playOfflineMusic(query, null)
            }
        }
        return executeServiceOrEngineAction(action)
    }

    private fun executeServiceOrEngineAction(action: String): ActionExecutionResult {
        return try {
            executeServiceOrEngineActionInternal(action)
        } catch (t: Throwable) {
            val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Action failed"
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "ZoyaVoiceService.executeServiceOrEngineAction($action)",
                throwable = t,
                showToastMessage = "Error: $errMsg"
            )
            hardware.showToast("Error: $errMsg")
            ActionExecutionResult(false, "Babu, kuch error aa gaya: $errMsg")
        }
    }

    private fun executeServiceOrEngineActionInternal(action: String): ActionExecutionResult {
        when (action) {
            "touch_guard_on" -> {
                if (!IntruderCameraHelper.hasCameraPermission(this)) {
                    val launchIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(TouchGuardService.EXTRA_OPEN_TOUCH_GUARD, true)
                        putExtra(TouchGuardService.EXTRA_REQUEST_CAMERA, true)
                    }
                    runCatching { startActivity(launchIntent) }
                    return ActionExecutionResult(false, "Boss camera ki permission de do, tabhi photo khinch paungi")
                }
                val updated = currentState.copy(touchGuardArmed = true)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                TouchGuardService.startGuard(this)
                return ActionExecutionResult(
                    true,
                    "Ha Boss, khayal rakhungi, aap jaiye. Koi chuyega to uski photo khinch lungi."
                )
            }
            "touch_guard_off" -> {
                val updated = currentState.copy(touchGuardArmed = false)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                TouchGuardService.stopGuard(this)
                hardware.disarmTouchGuard()
                return ActionExecutionResult(true, "Ho gaya Boss, guard band kar diya")
            }
            "check_intruder" -> {
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(TouchGuardService.EXTRA_OPEN_TOUCH_GUARD, true)
                }
                runCatching { startActivity(launchIntent) }
                return if (currentState.intruderLogs.isEmpty()) {
                    ActionExecutionResult(
                        true,
                        "Nahi Babu, aapke jaane ke baad kisi ne aapke phone ko touch nahi kiya. Aapka phone ekdum safe hai."
                    )
                } else {
                    ActionExecutionResult(
                        true,
                        "Ha Babu, aapke jaane ke baad phone ko koi touch kar raha tha, dekho iski photo"
                    )
                }
            }
            "battery_status" -> {
                val snap = hardware.readBatteryDoctorSnapshot()
                return ActionExecutionResult(true, snap.spokenStatus)
            }
            "open_battery_announcer" -> {
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(BatteryAnnouncerService.EXTRA_OPEN_BATTERY_ANNOUNCER, true)
                }
                runCatching { startActivity(launchIntent) }
                return ActionExecutionResult(
                    true,
                    "Ho gaya Boss, Battery Doctor khol diya. Abhi ${currentState.batteryLevel}% charge hai."
                )
            }
            "open_phone_cooler" -> {
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(DeviceHardwareHelper.EXTRA_OPEN_PHONE_COOLER, true)
                }
                runCatching { startActivity(launchIntent) }
                return ActionExecutionResult(true, "Dekhti hu Boss")
            }
            "tell_joke" -> {
                return ActionExecutionResult(
                    true,
                    "Sunna Babu... ${ZoyaCatalogs.pickFreshHindiJoke()} ... haha, kaisa laga Meri Jaan? 😊"
                )
            }
            "tell_shayari" -> {
                return ActionExecutionResult(true, ZoyaCatalogs.pickFreshCuteShayari())
            }
            "ask_user_name" -> {
                val memName = currentState.memories
                    .mapNotNull { Regex("(?i)^(?:naam|user\\s+ka\\s+naam)\\s*:\\s*(.+)$").find(it.fact)?.groupValues?.getOrNull(1)?.trim() }
                    .firstOrNull { it.isNotBlank() }
                val savedName = memName ?: currentState.userName.ifBlank { "Suraj Boss" }
                return ActionExecutionResult(true, "Aapka naam $savedName hai Boss! Main kabhi nahi bhoolti.")
            }
            "find_my_phone" -> {
                sendBroadcast(Intent(ACTION_FIND_MY_PHONE_STATE).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_FIND_ACTIVE, true)
                })
                hardware.startFindMyPhone(
                    scope = serviceScope,
                    language = currentState.selectedLanguage,
                    activity = null,
                    onFinished = {
                        sendBroadcast(Intent(ACTION_FIND_MY_PHONE_STATE).apply {
                            setPackage(packageName)
                            putExtra(EXTRA_FIND_ACTIVE, false)
                        })
                    }
                )
                return ActionExecutionResult(true, "Boss mai yaha hu! Yaha hu! Idhar dekho!")
            }
            "stop_find_my_phone" -> {
                hardware.stopFindMyPhone()
                sendBroadcast(Intent(ACTION_FIND_MY_PHONE_STATE).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_FIND_ACTIVE, false)
                })
                return ActionExecutionResult(true, "Mil gaya na Boss? Maine bola tha mai yahi hu 😎")
            }
            "call_ask_number" -> {
                awaitingVoiceDialNumber = true
                return ActionExecutionResult(true, "Kaunsa number dial karna hai Boss? Number boliye.")
            }
            "call_cancelled" -> {
                return ActionExecutionResult(true, "Theek hai Boss, call cancel kar di.")
            }
            "vidmate_cancelled" -> {
                return ActionExecutionResult(true, "Theek hai Boss.")
            }
            "call_answer" -> {
                isIncomingCallRinging = false
                incomingCallRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
                incomingCallRepeatRunnable = null
                return hardware.answerIncomingCallWithSpeaker()
            }
            "call_reject" -> {
                isIncomingCallRinging = false
                incomingCallRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
                incomingCallRepeatRunnable = null
                return hardware.endIncomingCall()
            }
            "take_photo" -> {
                if (!IntruderCameraHelper.hasCameraPermission(this)) {
                    val launchIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(TouchGuardService.EXTRA_REQUEST_CAMERA, true)
                    }
                    runCatching { startActivity(launchIntent) }
                    return ActionExecutionResult(false, "Boss camera ki permission de do, tabhi photo khinch paungi")
                }
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(DeviceHardwareHelper.EXTRA_TAKE_PHOTO, true)
                }
                runCatching { startActivity(launchIntent) }
                return ActionExecutionResult(true, "Ok Boss, thik hai Boss, abhi khich deti hu")
            }
            "stop_music" -> {
                return hardware.stopExternalOrLocalMedia()
            }
            "next_song" -> {
                return hardware.skipToNextMediaTrack()
            }
            "enable_screen_permission" -> {
                val updated = currentState.copy(screenPermissionEnabled = true)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return if (hardware.isScreenScannerPermissionReady(true)) {
                    ActionExecutionResult(true, "Ho gaya Boss, Screen Dekhne Ki Permission ON kar di hai")
                } else {
                    hardware.openSpecialPermissionSettings("accessibility")
                    ActionExecutionResult(
                        true,
                        "Boss, Accessibility settings khol di hai, wahan Zoya ko ON kar do taaki main screen dekh saku"
                    )
                }
            }
            "enable_touch_control" -> {
                val updated = currentState.copy(touchControlEnabled = true)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return if (hardware.isTouchControlPermissionReady(true)) {
                    ActionExecutionResult(
                        true,
                        "Ho gaya Boss, Zoya Touch Control ON kar diya! Ab main aapke bolne par screen pe tap / type kar sakti hu"
                    )
                } else {
                    hardware.openSpecialPermissionSettings("accessibility")
                    ActionExecutionResult(
                        true,
                        "Boss, Accessibility settings khol di hai, wahan Zoya Touch Control ON karo. Isse Zoya aapke bolne par screen pe tap / type kar payegi"
                    )
                }
            }
            "disable_touch_control" -> {
                hardware.hideTouchPointer()
                val updated = currentState.copy(touchControlEnabled = false)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return ActionExecutionResult(true, "Ho gaya Boss, Zoya Touch Control OFF kar diya")
            }
            "screen_scan" -> {
                return hardware.scanCurrentScreen(currentState.screenPermissionEnabled)
            }
            "read_screen_text" -> {
                return hardware.readCurrentScreenText(currentState.screenPermissionEnabled)
            }
            "take_screenshot" -> {
                val enabled = currentState.screenPermissionEnabled
                if (!enabled || !hardware.isScreenScannerPermissionReady(enabled)) {
                    if (enabled) hardware.openSpecialPermissionSettings("accessibility")
                    return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
                }
                hardware.captureRealScreenshotToGallery(enabled) { _, _, _ -> }
                return ActionExecutionResult(
                    true,
                    "Ho gaya Boss, Screenshot le liya hai, Gallery me save kar diya hai"
                )
            }
            "download_watch" -> {
                if (!activeBgPlayStoreApp.isNullOrBlank()) {
                    return ActionExecutionResult(true, "Theek hai Boss, hote hi bata dungi")
                }
                startBgDownloadWatcher()
                return ActionExecutionResult(
                    true,
                    "Theek hai Boss, jaise hi Download complete hoga main bata dungi, aap aaram karo"
                )
            }
            "cancel_open_downloaded_app" -> {
                pendingVoiceOpenDownloadedApp = null
                return ActionExecutionResult(true, "Theek hai Boss, jab bolenge tab khol dungi")
            }
            "lock_phone" -> {
                val systemLocked = hardware.lockPhoneWithDeviceAdminOrAccessibility()
                if (!systemLocked && !hardware.isDeviceAdminActive()) {
                    hardware.requestDeviceAdminActivation(null)
                }
                return ActionExecutionResult(true, "Ho gaya Boss, Phone Lock kar diya hai")
            }
            "hide_zoya" -> {
                hardware.setAppHiddenFromLauncher(true)
                val updated = currentState.copy(isHiddenMode = true)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return ActionExecutionResult(true, "Theek hai Boss, chhup gayi")
            }
            "unhide_zoya" -> {
                hardware.setAppHiddenFromLauncher(false)
                val updated = currentState.copy(isHiddenMode = false)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                val launchIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                runCatching { startActivity(launchIntent) }
                return ActionExecutionResult(true, "Aa gayi Boss, main yahin hu!")
            }
            "sos_emergency" -> {
                val sos = hardware.triggerSosEmergency(null)
                return ActionExecutionResult(true, sos.spokenReply)
            }
        }
        if (action.startsWith("play_store_download:")) {
            val rawApp = action.removePrefix("play_store_download:").trim()
            val spec = hardware.resolvePlayStoreAppSpec(rawApp)
            val wasAlreadyInstalled = hardware.isPackageInstalled(spec.packageName)
            hardware.openPlayStoreDownload(spec.appName, null)
            activeBgPlayStoreApp = spec.appName
            pendingVoiceOpenDownloadedApp = null
            startBgPlayStoreWatcher(spec, wasAlreadyInstalled)
            return ActionExecutionResult(
                true,
                "Yes Boss, abhi kar deti hu, ${spec.appName} download kar rahi hu"
            )
        }
        if (action.startsWith("app_lock:")) {
            val targetRaw = action.removePrefix("app_lock:").trim()
            val target = ZoyaCommandEngine.normalizeAppLockTarget(targetRaw)
            if (target.isNotBlank()) {
                val exists = currentState.lockedApps.any { it.equals(target, ignoreCase = true) }
                val updatedList = if (exists) currentState.lockedApps else currentState.lockedApps + target
                val updated = currentState.copy(lockedApps = updatedList)
                currentState = updated
                ZoyaAccessibilityService.lockedAppNames = updatedList.map { it.lowercase(Locale.ROOT) }.toSet()
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return ActionExecutionResult(true, "Kar di hu Boss")
            }
        }
        if (action.startsWith("app_unlock:")) {
            val targetRaw = action.removePrefix("app_unlock:").trim()
            val targetLower = targetRaw.lowercase(Locale.ROOT)
            val updatedList = currentState.lockedApps.filterNot {
                it.lowercase(Locale.ROOT) == targetLower ||
                    it.lowercase(Locale.ROOT).contains(targetLower) ||
                    targetLower.contains(it.lowercase(Locale.ROOT))
            }
            val updated = currentState.copy(lockedApps = updatedList)
            currentState = updated
            ZoyaAccessibilityService.lockedAppNames = updatedList.map { it.lowercase(Locale.ROOT) }.toSet()
            serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
            return ActionExecutionResult(true, "Kar di hu Boss")
        }
        if (action.startsWith("open_downloaded_app:")) {
            val appName = action.removePrefix("open_downloaded_app:").trim()
            val lockedMatch = currentState.lockedApps.firstOrNull {
                it.equals(appName, ignoreCase = true) ||
                    appName.lowercase(Locale.ROOT).contains(it.lowercase(Locale.ROOT)) ||
                    it.lowercase(Locale.ROOT).contains(appName.lowercase(Locale.ROOT))
            }
            if (lockedMatch != null) {
                return ActionExecutionResult(false, "Boss, $lockedMatch lock hai! Kholne ke liye bolo: $lockedMatch unlock kar do")
            }
            pendingVoiceOpenDownloadedApp = null
            return hardware.appOpener(appName, null)
        }
        if (action.startsWith("open_app:")) {
            val appName = action.removePrefix("open_app:").trim()
            val lockedMatch = currentState.lockedApps.firstOrNull {
                it.equals(appName, ignoreCase = true) ||
                    appName.lowercase(Locale.ROOT).contains(it.lowercase(Locale.ROOT)) ||
                    it.lowercase(Locale.ROOT).contains(appName.lowercase(Locale.ROOT))
            }
            if (lockedMatch != null) {
                return ActionExecutionResult(false, "Boss, $lockedMatch lock hai! Kholne ke liye bolo: $lockedMatch unlock kar do")
            }
            return hardware.appOpener(appName, null)
        }
        if (action.startsWith("play_music:")) {
            val query = action.removePrefix("play_music:").trim()
            return hardware.playOfflineMusic(query, null)
        }
        if (action.startsWith("youtube_search:")) {
            val query = action.removePrefix("youtube_search:").trim()
            return hardware.openYouTubeSearch(query, null, isVideo = false)
        }
        if (action.startsWith("play_video:")) {
            val query = action.removePrefix("play_video:").trim().ifBlank { "funny video" }
            return hardware.openYouTubeSearch(query, null, isVideo = true)
        }
        if (action.startsWith("save_user_name:")) {
            val cleanName = action.removePrefix("save_user_name:").trim()
            if (cleanName.isNotBlank()) {
                val formatted = cleanName.split(Regex("\\s+")).joinToString(" ") { w ->
                    w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                }
                val filtered = currentState.memories.filterNot {
                    Regex("(?i)^(?:naam|user\\s+ka\\s+naam)\\s*:").containsMatchIn(it.fact)
                }
                val updated = currentState.copy(
                    userName = formatted,
                    memories = listOf(MemoryFact("m_name_${System.currentTimeMillis()}", "Naam: $formatted", System.currentTimeMillis())) + filtered
                )
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                return ActionExecutionResult(true, "Theek hai $formatted Boss! Maine yaad rakh liya, aapka naam $formatted hai.")
            }
        }
        if (action.startsWith("call_confirm_number:")) {
            val num = action.removePrefix("call_confirm_number:").trim()
            pendingVoiceConfirmNumber = num
            return ActionExecutionResult(true, "$num pe call kar du Boss?")
        }
        if (action.startsWith("vidmate_local:")) {
            val query = action.removePrefix("vidmate_local:").trim()
            val tracks = hardware.searchVidmateDownloads(query)
            val first = tracks.firstOrNull()
            return if (first != null && hardware.playLocalTrack(first)) {
                pendingVoiceVidmateQuery = null
                ActionExecutionResult(true, "Mil gaya Boss, aapka downloaded gaana baja rahi hu")
            } else {
                pendingVoiceVidmateQuery = query
                ActionExecutionResult(false, "Boss, ye gaana download me nahi mila, online baja du kya?")
            }
        }
        if (action.startsWith("set_battery_target:")) {
            val rawLevels = action.removePrefix("set_battery_target:")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..100 }
                .distinct()
                .sorted()
            if (rawLevels.isNotEmpty()) {
                val merged = (currentState.batteryTargetLevels + rawLevels).distinct().sorted()
                val updated = currentState.copy(batteryTargetLevels = merged)
                currentState = updated
                serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
                val label = rawLevels.joinToString(" aur ") { "${it}%" }
                return ActionExecutionResult(
                    true,
                    "Ho gaya Boss, jaise hi $label hoga, main turant bata dungi."
                )
            }
        }
        if (action == "torch_on" || action == "torch_off") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                val permIntent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(TouchGuardService.EXTRA_REQUEST_CAMERA, true)
                }
                runCatching { startActivity(permIntent) }
                return ActionExecutionResult(false, "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
            }
        }
        return ZoyaCommandEngine.executeAction(
            action = action,
            hardware = hardware,
            activity = null,
            touchControlEnabled = currentState.touchControlEnabled
        )
    }

    private fun startBgDownloadWatcher() {
        bgDownloadWatchJob?.cancel()
        bgDownloadWatchJob = serviceScope.launch {
            while (isActive) {
                delay(1800L)
                val info = withContext(Dispatchers.IO) { hardware.queryActiveDownloadProgress() }
                if (info.completed || info.percent >= 100) {
                    val doneMsg = "Boss, Download Complete Successfully ho gaya hai, check kar lijiye"
                    saveChatTurn("Download status", doneMsg, "Download Tracker")
                    mainHandler.post { speakBg(doneMsg) }
                    break
                }
            }
        }
    }

    private fun startBgPlayStoreWatcher(
        spec: DeviceHardwareHelper.PlayStoreAppSpec,
        wasAlreadyInstalled: Boolean
    ) {
        bgPlayStoreWatchJob?.cancel()
        bgPlayStoreWatchJob = serviceScope.launch {
            var checks = 0
            while (isActive && checks < 200) {
                delay(1800L)
                checks++
                val installedNow = !spec.packageName.isNullOrBlank() &&
                    withContext(Dispatchers.IO) { hardware.isPackageInstalled(spec.packageName) }
                val playScreen = hardware.readPlayStoreLiveStatus(spec.appName)
                val isCompleted = (!wasAlreadyInstalled && installedNow) ||
                    (playScreen?.inPlayStore == true && playScreen.isCompleted)
                if (isCompleted) {
                    activeBgPlayStoreApp = null
                    pendingVoiceOpenDownloadedApp = spec.appName
                    val doneMsg = "Ho gaya Boss, ${spec.appName} Download ho gaya hai, khol du kya?"
                    saveChatTurn("Play Store", doneMsg, "Play Store")
                    mainHandler.post { speakBg(doneMsg) }
                    break
                }
            }
        }
    }

    private fun saveMemoryFactBg(rawFact: String) {
        val fact = rawFact.trim()
        if (fact.isBlank()) return
        if (currentState.memories.any { it.fact.equals(fact, ignoreCase = true) }) return
        val nextMemories = listOf(MemoryFact("m_bg_${System.currentTimeMillis()}", fact, System.currentTimeMillis())) + currentState.memories
        val updated = currentState.copy(memories = nextMemories)
        currentState = updated
        ZoyaMemoryFileStore.saveMemories(applicationContext, nextMemories)
        serviceScope.launch(Dispatchers.IO) { runCatching { prefs.saveSettings(updated) } }
    }

    private fun saveChatTurn(userText: String, replyText: String, actionBadge: String?) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val mood = ZoyaCatalogs.getMood(currentState.selectedMoodId)
                val now = System.currentTimeMillis()
                val updated = currentState.copy(
                    chatMessages = (currentState.chatMessages + listOf(
                        ChatMessage("u_$now", true, userText, now, mood.name),
                        ChatMessage("a_${now + 1}", false, replyText, now + 1, mood.name, actionBadge)
                    )).takeLast(60),
                    lastLiveTranscript = userText,
                    lastLiveReply = replyText
                )
                prefs.saveSettings(updated)
            }
        }
    }

    private fun speakIncomingCallBg(callerName: String, callerNumber: String) {
        isTtsSpeaking = true
        stopRecognizerInternal()
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        mainHandler.postDelayed(ttsSafetyRunnable, 30_000L)
        hardware.speakCallerAnnouncement(
            callerName = callerName,
            callerNumber = callerNumber,
            language = currentState.selectedLanguage,
            rate = currentState.speechRate,
            pitch = currentState.speechPitch,
            cuteVoiceEnabled = currentState.cuteVoiceEnabled,
            voiceName = currentState.geminiVoiceName,
            personality = currentState.voicePersonality,
            tone = currentState.voiceTone,
            geminiTtsEnabled = currentState.geminiTtsEnabled,
            systemVoiceHindi = false
        )
    }

    private fun speakBg(text: String) {
        isTtsSpeaking = true
        syncOrbMotionState()
        stopRecognizerInternal()
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        val safetyDelayMs = (text.length * 90L).coerceIn(8_000L, 18_000L)
        mainHandler.postDelayed(ttsSafetyRunnable, safetyDelayMs)
        hardware.speak(
            text = text,
            language = currentState.selectedLanguage,
            rate = currentState.speechRate,
            pitch = currentState.speechPitch,
            cuteVoiceEnabled = currentState.cuteVoiceEnabled,
            naturalPauseEnabled = currentState.naturalPauseEnabled,
            voiceName = currentState.geminiVoiceName,
            personality = currentState.voicePersonality,
            tone = currentState.voiceTone,
            geminiTtsEnabled = currentState.geminiTtsEnabled,
            preferredVoiceName = currentState.preferredTtsVoiceName,
            systemVoiceHindi = false
        )
    }

    private fun isExternalAppAction(action: String): Boolean {
        return action.startsWith("open_app:") ||
            action.startsWith("open_downloaded_app:") ||
            action.startsWith("vidmate_online:") ||
            action.startsWith("youtube_search:") ||
            action.startsWith("play_video:") ||
            (action.startsWith("play_music:") && action.removePrefix("play_music:").trim().isNotBlank()) ||
            action.startsWith("play_store_download:") ||
            action.startsWith("call_contact:") ||
            action.startsWith("call_direct:") ||
            action == "sos_emergency" ||
            action == "call_sos" ||
            action.startsWith("whatsapp:") ||
            action.startsWith("send_whatsapp:") ||
            action == "open_whatsapp" ||
            action == "go_home" ||
            action == "global_home"
    }

    // Delegate Floating Orb system overlay to FloatingOrbService (65dp round Zoya avatar orb on ALL screens)
    private fun syncFloatingOrbVisibility() {
        if (currentState.floatingOrbOverlay && Settings.canDrawOverlays(this)) {
            FloatingOrbService.ensureOrbAlive(this)
        } else if (!currentState.floatingOrbOverlay && FloatingOrbService.isOrbServiceRunning) {
            FloatingOrbService.stopOrb(this)
        }
    }

    companion object {
        const val CHANNEL_ID = "zoya_voice_channel"
        const val NOTIFICATION_ID = 4701
        private const val RUNTIME_PREFS = "zoya_voice_runtime_prefs"
        private const val KEY_LAST_ALWAYS_LISTENING = "last_always_listening"

        private const val CONVERSATION_WINDOW_MS = 120_000L
        private const val MEDIA_COMMAND_GRACE_MS = 12_000L
        private const val RESTART_AFTER_TTS_MS = 380L
        private const val RESTART_AFTER_ERROR_MS = 450L
        private const val LOW_POWER_RESTART_DELAY_MS = 1100L
        private const val RESTART_AFTER_APP_LAUNCH_MS = 650L
        private const val WATCHDOG_INTERVAL_MS = 8000L
        private const val LOW_POWER_WATCHDOG_INTERVAL_MS = 16_000L
        private const val RECOGNIZER_STALE_TIMEOUT_MS = 45_000L

        const val EXTRA_OPEN_CONVERSATION = "extra_open_conversation"
        const val EXTRA_RESUME_LISTENING_FROM_NOTIFICATION = "extra_resume_listening_from_notification"
        const val EXTRA_REQUEST_AUDIO_PERMISSION = "extra_request_audio_permission"
        const val EXTRA_CONVERSATION_REMAINING_MS = "extra_conversation_remaining_ms"
        const val EXTRA_SPEAK_TEXT = "extra_speak_text"
        const val EXTRA_IN_PLACE_TEXT = "extra_in_place_text"
        const val EXTRA_COMMAND_TEXT = "extra_command_text"
        const val ACTION_FIND_MY_PHONE_STATE = "com.example.action.FIND_MY_PHONE_STATE"
        const val EXTRA_FIND_ACTIVE = "extra_find_active"

        const val ACTION_APP_FOREGROUND = "com.example.action.APP_FOREGROUND"
        const val ACTION_APP_BACKGROUND = "com.example.action.APP_BACKGROUND"
        const val ACTION_EXTERNAL_APP_LAUNCHED = "com.example.action.EXTERNAL_APP_LAUNCHED"
        const val ACTION_SPEAK_BG = "com.example.action.SPEAK_BG"
        const val ACTION_PROCESS_TEXT_IN_PLACE = "com.example.action.PROCESS_TEXT_IN_PLACE"
        const val ACTION_EXECUTE_COMMAND = "com.example.action.EXECUTE_COMMAND"
        const val ACTION_PAUSE_UI_MIC = "com.example.action.PAUSE_UI_MIC"
        const val ACTION_RESUME_BG_MIC = "com.example.action.RESUME_BG_MIC"
        const val ACTION_ORB_TAPPED = "com.example.action.ORB_TAPPED"
        const val ACTION_START_ORB_LISTENING = "com.example.action.START_ORB_LISTENING"
        const val ACTION_START_LISTENING = "com.example.action.START_LISTENING"
        const val ACTION_STOP_LISTENING = "com.example.action.STOP_LISTENING"
        const val ACTION_PAUSE_MIC_ONLY = "com.example.action.PAUSE_MIC_ONLY"
        const val ACTION_TRIGGER_LISTEN = "com.example.action.TRIGGER_LISTEN"
        const val ACTION_STOP_FIND_MY_PHONE = "com.example.action.STOP_FIND_MY_PHONE"
        const val ACTION_INCOMING_CALL_RINGING = "com.example.action.INCOMING_CALL_RINGING"
        const val ACTION_INCOMING_CALL_ENDED = "com.example.action.INCOMING_CALL_ENDED"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun processTextInPlace(context: Context, text: String) {
            val clean = text.trim()
            if (clean.isBlank()) return
            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_PROCESS_TEXT_IN_PLACE
                putExtra(EXTRA_IN_PLACE_TEXT, clean)
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }.onFailure { t ->
                ZoyaCrashHandler.recordError(
                    context = context,
                    sourceTag = "ZoyaVoiceService.processTextInPlace",
                    throwable = t,
                    showToastMessage = "Error: ${t.localizedMessage ?: "Service unavailable"}"
                )
            }
        }

        fun executeCommandInService(context: Context, commandText: String) {
            val clean = commandText.trim()
            if (clean.isBlank()) return
            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_EXECUTE_COMMAND
                putExtra(EXTRA_COMMAND_TEXT, clean)
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }.onFailure { t ->
                ZoyaCrashHandler.recordError(
                    context = context,
                    sourceTag = "ZoyaVoiceService.executeCommandInService",
                    throwable = t,
                    showToastMessage = "Error: ${t.localizedMessage ?: "Service unavailable"}"
                )
            }
        }

        fun notifyExternalAppLaunched(context: Context) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_EXTERNAL_APP_LAUNCHED
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun speakInBackground(context: Context, text: String) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic || text.isBlank()) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_SPEAK_BG
                putExtra(EXTRA_SPEAK_TEXT, text)
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun sendStopFindPhone(context: Context) {
            if (!isServiceRunning) return
            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_STOP_FIND_MY_PHONE
            }
            runCatching { context.startService(intent) }
        }

        fun startService(context: Context, inForeground: Boolean = true) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = if (inForeground) ACTION_APP_FOREGROUND else ACTION_APP_BACKGROUND
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun startStandbyOrListeningFromBackground(context: Context) {
            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_APP_BACKGROUND
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun sendOrbTap(context: Context) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = ACTION_ORB_TAPPED
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun sendAction(context: Context, actionName: String) {
            val isStopOrPause = actionName == ACTION_STOP_LISTENING ||
                actionName == ACTION_PAUSE_MIC_ONLY ||
                actionName == ACTION_STOP_SERVICE
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic && !isStopOrPause) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = actionName
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else if (!isStopOrPause) {
                    ContextCompat.startForegroundService(context, intent)
                }
            }
        }

        fun stopService(context: Context) {
            runCatching {
                context.stopService(Intent(context, ZoyaVoiceService::class.java))
            }
        }
    }
}
