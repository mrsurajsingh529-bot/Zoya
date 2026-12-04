package com.example.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.GeminiClient
import com.example.data.ChatMessage
import com.example.data.MemoryFact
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
import kotlinx.coroutines.withContext
import java.util.Locale

class ZoyaVoiceService : Service() {

    private enum class ListenMode {
        PASSIVE_WAKE_WORD,
        ACTIVE_COMMAND
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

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
    private var bgLastPartial: String = ""
    private var bgLastSpeechActivityMs: Long = 0L
    private var lastRecognizerActivityMs: Long = 0L
    private var externalAppLaunchWindowUntilMs: Long = 0L
    private var bgSilenceCommitRunnable: Runnable? = null

    private val restartRunnable = Runnable {
        startContinuousListeningIfAllowed()
    }

    private val postAppLaunchRestartRunnable = Runnable {
        ensureListeningAliveAfterExternalLaunch()
    }

    private val ttsSafetyRunnable = Runnable {
        if (isTtsSpeaking) {
            isTtsSpeaking = false
            if (!isProcessingCommand && !isForegroundUiCapturing) {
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
        if (listenMode == ListenMode.ACTIVE_COMMAND && !isProcessingCommand && !currentState.alwaysListeningEnabled) {
            listenMode = ListenMode.PASSIVE_WAKE_WORD
            conversationExpiresAtMs = 0L
            val charName = currentState.assistantName.ifBlank { "Zoya" }
            updateNotification("$charName is listening - Tap orb to open", "Tap to return to conversation")
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        prefs = ZoyaPreferences(applicationContext)
        hardware = DeviceHardwareHelper(applicationContext)
        gemini = GeminiClient(applicationContext)

        hardware.initTts { speaking ->
            mainHandler.post {
                isTtsSpeaking = speaking
                if (speaking) {
                    mainHandler.removeCallbacks(ttsSafetyRunnable)
                    stopRecognizerInternal()
                } else if (!isProcessingCommand && !isForegroundUiCapturing) {
                    mainHandler.removeCallbacks(ttsSafetyRunnable)
                    if (listenMode == ListenMode.ACTIVE_COMMAND) {
                        refreshConversationWindow()
                    }
                    // Automatically start listening again in 1 second after reply finishes
                    scheduleRestart(RESTART_AFTER_TTS_MS)
                }
            }
        }

        createNotificationChannel()
        acquireWakeLock()
        startForegroundWithMicrophone()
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

                if (!state.wakeWordEnabled && !state.alwaysListeningEnabled) {
                    stopRecognizerInternal()
                    stopSelf()
                    return@collectLatest
                }

                if (state.alwaysListeningEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                }
                if (!isRecognizing && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                    scheduleRestart(300L)
                }
                val charName = state.assistantName.ifBlank { "Zoya" }
                updateNotification(
                    "$charName is listening - Tap orb to open",
                    if (state.alwaysListeningEnabled) "Aur bolo Babu, main sun rahi hu" else "Say Hey $charName to talk"
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundWithMicrophone()
        when (intent?.action) {
            ACTION_APP_FOREGROUND -> {
                isAppInForeground = true
                syncFloatingOrbVisibility()
            }
            ACTION_APP_BACKGROUND -> {
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                val remaining = intent.getLongExtra(EXTRA_CONVERSATION_REMAINING_MS, 0L)
                if (currentState.alwaysListeningEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                } else if (remaining > 1500L) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    conversationExpiresAtMs = System.currentTimeMillis() + remaining
                    mainHandler.removeCallbacks(commandTimeoutRunnable)
                    mainHandler.postDelayed(commandTimeoutRunnable, remaining)
                }
                syncFloatingOrbVisibility()
                if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
            }
            ACTION_EXTERNAL_APP_LAUNCHED -> {
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 3500L
                if (currentState.alwaysListeningEnabled || currentState.wakeWordEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    refreshConversationWindow()
                }
                syncFloatingOrbVisibility()
                if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled || listenMode == ListenMode.ACTIVE_COMMAND) {
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
            }
            ACTION_SPEAK_BG -> {
                val textToSpeak = intent.getStringExtra(EXTRA_SPEAK_TEXT).orEmpty()
                isAppInForeground = false
                isForegroundUiCapturing = false
                isProcessingCommand = false
                if (currentState.alwaysListeningEnabled || currentState.wakeWordEnabled) {
                    listenMode = ListenMode.ACTIVE_COMMAND
                    refreshConversationWindow()
                }
                syncFloatingOrbVisibility()
                if (textToSpeak.isNotBlank()) {
                    speakBg(textToSpeak)
                } else if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
                    schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                }
            }
            ACTION_PAUSE_UI_MIC -> {
                isForegroundUiCapturing = true
                stopRecognizerInternal()
            }
            ACTION_RESUME_BG_MIC -> {
                isForegroundUiCapturing = false
                if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
                    scheduleRestart(350L)
                }
            }
            ACTION_START_ORB_LISTENING -> {
                isForegroundUiCapturing = false
                listenMode = ListenMode.ACTIVE_COMMAND
                refreshConversationWindow()
                scheduleRestart(150L)
            }
            ACTION_PAUSE_MIC_ONLY -> {
                isProcessingCommand = false
                isTtsSpeaking = false
                mainHandler.removeCallbacks(restartRunnable)
                mainHandler.removeCallbacks(postAppLaunchRestartRunnable)
                mainHandler.removeCallbacks(ttsSafetyRunnable)
                stopRecognizerInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_LISTEN -> {
                activateCommandListening(speakPrompt = true)
            }
            ACTION_STOP_FIND_MY_PHONE -> {
                hardware.stopFindMyPhone()
                isTtsSpeaking = false
                sendBroadcast(Intent(ACTION_FIND_MY_PHONE_STATE).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_FIND_ACTIVE, false)
                })
                if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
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
                if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
                    scheduleRestart(500L)
                }
            }
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep background service alive when user swipes away recents
        isAppInForeground = false
        isForegroundUiCapturing = false
        syncFloatingOrbVisibility()
        if (currentState.wakeWordEnabled || currentState.alwaysListeningEnabled) {
            scheduleRestart(400L)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        prefsCollectorJob?.cancel()
        stopRecognizerInternal()
        releaseWakeLock()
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
                description = "Keeps Zoya listening for Hey Zoya and shows background controls"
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

        val listenIntent = Intent(this, ZoyaVoiceService::class.java).apply {
            action = ACTION_TRIGGER_LISTEN
        }
        val listenPending = PendingIntent.getService(
            this,
            102,
            listenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ZoyaVoiceService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            this,
            103,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title - $subtitle"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Listen Now", listenPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun startForegroundWithMicrophone() {
        val charName = currentState.assistantName.ifBlank { "Zoya" }
        val notification = buildNotification(
            "$charName is listening",
            "Tap to return to conversation"
        )
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasRecordAudioPermission()) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
        }
    }

    private fun updateNotification(title: String, subtitle: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(title, subtitle))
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

    private fun refreshConversationWindow() {
        if (listenMode != ListenMode.ACTIVE_COMMAND) return
        conversationExpiresAtMs = System.currentTimeMillis() + CONVERSATION_WINDOW_MS
        mainHandler.removeCallbacks(commandTimeoutRunnable)
        if (!currentState.alwaysListeningEnabled) {
            mainHandler.postDelayed(commandTimeoutRunnable, CONVERSATION_WINDOW_MS)
        }
    }

    private fun activateCommandListening(speakPrompt: Boolean) {
        if (!hasRecordAudioPermission()) return
        listenMode = ListenMode.ACTIVE_COMMAND
        isProcessingCommand = false
        refreshConversationWindow()
        val charName = currentState.assistantName.ifBlank { "Zoya" }
        updateNotification("$charName is listening", "Conversation active (30s) • Tap to return to conversation")

        stopRecognizerInternal()
        if (speakPrompt) {
            speakBg("Haan Mere Babu, Aur bolo Babu, main sun rahi hu!")
        } else {
            scheduleRestart(150L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun schedulePostAppLaunchRestart(delayMs: Long = RESTART_AFTER_APP_LAUNCH_MS) {
        mainHandler.removeCallbacks(postAppLaunchRestartRunnable)
        mainHandler.postDelayed(postAppLaunchRestartRunnable, delayMs)
        // Secondary safety check in case the newly opened app briefly steals audio focus
        mainHandler.postDelayed({
            if (!isAppInForeground && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand && !isRecognizing) {
                startContinuousListeningIfAllowed()
            }
        }, 1250L)
    }

    private fun ensureListeningAliveAfterExternalLaunch() {
        syncFloatingOrbVisibility()
        val shouldListen = currentState.wakeWordEnabled ||
            currentState.alwaysListeningEnabled ||
            listenMode == ListenMode.ACTIVE_COMMAND
        if (!shouldListen || !hasRecordAudioPermission()) return
        if (isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand) return
        if (isRecognizing) {
            val idleMs = System.currentTimeMillis() - lastRecognizerActivityMs
            if (idleMs > 900L) {
                stopRecognizerInternal()
                startContinuousListeningIfAllowed()
            }
            return
        }
        startContinuousListeningIfAllowed()
    }

    private fun destroyBgRecognizerPassOnly() {
        isRecognizing = false
        runCatching {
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
        val shouldListen = currentState.wakeWordEnabled ||
            currentState.alwaysListeningEnabled ||
            listenMode == ListenMode.ACTIVE_COMMAND
        if (!shouldListen) return
        if (!hasRecordAudioPermission()) return
        if (isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand || isRecognizing) return
        if (!SpeechRecognizer.isRecognitionAvailable(applicationContext)) return

        if (listenMode == ListenMode.ACTIVE_COMMAND &&
            !currentState.alwaysListeningEnabled &&
            System.currentTimeMillis() > conversationExpiresAtMs
        ) {
            listenMode = ListenMode.PASSIVE_WAKE_WORD
        }

        stopRecognizerInternal()
        val sessionToken = ++bgSpeechSessionToken
        bgBufferedChunks.clear()
        bgLastPartial = ""
        bgLastSpeechActivityMs = System.currentTimeMillis()

        fun commitBgUtteranceNow() {
            if (sessionToken != bgSpeechSessionToken) return
            bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
            bgSilenceCommitRunnable = null
            val fullSpoken = buildBgStitchedText(bgLastPartial)
            bgBufferedChunks.clear()
            bgLastPartial = ""
            bgSpeechSessionToken++
            destroyBgRecognizerPassOnly()
            if (fullSpoken.isNotBlank()) {
                handleSpokenText(fullSpoken, listOf(fullSpoken))
            } else if (!isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                scheduleRestart(RESTART_AFTER_ERROR_MS)
            }
        }

        fun scheduleBgSilenceCommit(delayMs: Long) {
            if (sessionToken != bgSpeechSessionToken) return
            bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
            val runnable = Runnable { commitBgUtteranceNow() }
            bgSilenceCommitRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs.coerceIn(250L, 2000L))
        }

        fun launchBgPass() {
            if (sessionToken != bgSpeechSessionToken) return
            if (isTtsSpeaking || isForegroundUiCapturing || isProcessingCommand) return
            destroyBgRecognizerPassOnly()
            var hasPartialInPass = false
            runCatching {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(applicationContext)
                speechRecognizer = recognizer
                isRecognizing = true
                lastRecognizerActivityMs = System.currentTimeMillis()
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        lastRecognizerActivityMs = System.currentTimeMillis()
                    }

                    override fun onBeginningOfSpeech() {
                        if (sessionToken != bgSpeechSessionToken) return
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        bgSilenceCommitRunnable?.let { mainHandler.removeCallbacks(it) }
                        bgSilenceCommitRunnable = null
                        bgLastSpeechActivityMs = System.currentTimeMillis()
                    }

                    override fun onRmsChanged(rmsdB: Float) {}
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
                        destroyBgRecognizerPassOnly()
                        val hasBuffered = bgBufferedChunks.isNotEmpty() || bgLastPartial.isNotBlank()
                        if (hasBuffered &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L) {
                                commitBgUtteranceNow()
                            } else {
                                val remaining = (2000L - silentElapsed).coerceAtLeast(350L)
                                scheduleBgSilenceCommit(remaining)
                                if (remaining >= 550L && !isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 120L)
                                }
                            }
                            return
                        }
                        if (hasBuffered) {
                            commitBgUtteranceNow()
                        } else if (!isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                            val restartDelay = if (System.currentTimeMillis() <= externalAppLaunchWindowUntilMs) {
                                RESTART_AFTER_APP_LAUNCH_MS
                            } else {
                                RESTART_AFTER_ERROR_MS
                            }
                            scheduleRestart(restartDelay)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (sessionToken != bgSpeechSessionToken) return
                        lastRecognizerActivityMs = System.currentTimeMillis()
                        destroyBgRecognizerPassOnly()
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val spoken = matches.firstOrNull()?.trim().orEmpty()
                        if (spoken.isNotBlank()) {
                            mergeBgChunk(bgBufferedChunks, spoken)
                            bgLastPartial = ""
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L) {
                                commitBgUtteranceNow()
                            } else {
                                val remaining = (2000L - silentElapsed).coerceAtLeast(650L)
                                scheduleBgSilenceCommit(remaining)
                                if (!isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 100L)
                                }
                            }
                        } else if (bgBufferedChunks.isNotEmpty() || bgLastPartial.isNotBlank()) {
                            val silentElapsed = System.currentTimeMillis() - bgLastSpeechActivityMs
                            if (silentElapsed >= 1900L) {
                                commitBgUtteranceNow()
                            } else {
                                scheduleBgSilenceCommit((2000L - silentElapsed).coerceAtLeast(450L))
                                if (!isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                                    mainHandler.postDelayed({ launchBgPass() }, 100L)
                                }
                            }
                        } else if (!isTtsSpeaking && !isForegroundUiCapturing && !isProcessingCommand) {
                            scheduleRestart(RESTART_AFTER_ERROR_MS)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (sessionToken != bgSpeechSessionToken) return
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            hasPartialInPass = true
                            if (!partial.equals(bgLastPartial, ignoreCase = true)) {
                                bgLastPartial = partial
                                bgLastSpeechActivityMs = System.currentTimeMillis()
                            }
                            scheduleBgSilenceCommit(2000L)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentState.selectedLanguage.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L)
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
        bgLastPartial = ""
        destroyBgRecognizerPassOnly()
    }

    private fun wakeAliases(): List<String> {
        val custom = currentState.assistantName.trim().lowercase(Locale.ROOT).ifBlank { "zoya" }
        return listOf(
            "hey $custom", "hi $custom", "ok $custom", "hello $custom", "oye $custom", "suno $custom", custom,
            "hey zoya", "hi zoya", "ok zoya", "hello zoya", "oye zoya", "suno zoya", "zoya",
            "हे जोया", "हे ज़ोया", "हाय जोया", "ओके जोया", "सुनो जोया", "जोया", "ज़ोया"
        ).distinct()
    }

    private fun isPureWakeWord(text: String): Boolean {
        val lower = text.trim().lowercase(Locale.ROOT)
        return wakeAliases().any { lower == it }
    }

    private fun extractWakeWordAndCommand(candidates: List<String>): Pair<Boolean, String> {
        val aliases = wakeAliases().sortedByDescending { it.length }
        for (raw in candidates) {
            val lower = raw.trim().lowercase(Locale.ROOT)
            for (alias in aliases) {
                val idx = lower.indexOf(alias)
                if (idx >= 0) {
                    val after = raw.substring(idx + alias.length)
                        .trimStart(',', '.', '!', ':', ' ')
                        .trim()
                    return true to after
                }
            }
        }
        return false to ""
    }

    private fun handleSpokenText(primaryText: String, allCandidates: List<String>) {
        if (primaryText.isBlank()) {
            scheduleRestart(RESTART_AFTER_ERROR_MS)
            return
        }

        if (listenMode == ListenMode.PASSIVE_WAKE_WORD) {
            val (wokeUp, trailingCommand) = extractWakeWordAndCommand(allCandidates)
            if (!wokeUp) {
                scheduleRestart(RESTART_AFTER_ERROR_MS)
                return
            }
            // Start 30-second continuous conversation mode once user says "Hey Zoya"
            listenMode = ListenMode.ACTIVE_COMMAND
            refreshConversationWindow()
            if (trailingCommand.isNotBlank()) {
                executeVoiceCommand(trailingCommand)
            } else {
                activateCommandListening(speakPrompt = true)
            }
            return
        }

        // ACTIVE_COMMAND mode (30s sliding conversation window):
        // Keep listening for multiple commands without saying "Hey Zoya" again.
        val (repeatedWake, stripped) = extractWakeWordAndCommand(allCandidates)
        val commandToRun = if (repeatedWake && stripped.isNotBlank()) stripped else primaryText
        refreshConversationWindow()
        executeVoiceCommand(commandToRun)
    }

    private fun executeVoiceCommand(commandText: String) {
        val clean = commandText.trim()
        if (clean.isBlank()) {
            scheduleRestart(RESTART_AFTER_ERROR_MS)
            return
        }

        isProcessingCommand = true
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
                isProcessingCommand = false
                val charName = currentState.assistantName.ifBlank { "Zoya" }
                updateNotification(
                    "$charName is listening",
                    "$offlineReply • Tap to return to conversation"
                )
                speakBg(offlineReply)
                return
            }
            if (effectiveImmediateAction.startsWith("weather_query:")) {
                val city = effectiveImmediateAction.removePrefix("weather_query:").trim().ifBlank { "Bhopal" }
                serviceScope.launch {
                    val replyText = withContext(Dispatchers.IO) {
                        hardware.fetchWeatherForCity(city)
                    }
                    saveChatTurn(clean, replyText, effectiveImmediateAction)
                    isProcessingCommand = false
                    val charName = currentState.assistantName.ifBlank { "Zoya" }
                    updateNotification(
                        "$charName is listening",
                        "$replyText • Tap to return to conversation"
                    )
                    speakBg(replyText)
                }
                return
            }
            val needsAsyncMediaLaunch = effectiveImmediateAction.startsWith("youtube_search:") ||
                effectiveImmediateAction.startsWith("play_video:") ||
                (effectiveImmediateAction.startsWith("play_music:") && !offlineEffective) ||
                effectiveImmediateAction == "mood_udaas"
            if (needsAsyncMediaLaunch) {
                serviceScope.launch {
                    val outcome = executeServiceActionAutoPlay(effectiveImmediateAction)
                    val baseReply = if (offlineEffective) {
                        ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
                    } else {
                        outcome.reply
                    }
                    val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
                    saveChatTurn(clean, replyText, effectiveImmediateAction)
                    isProcessingCommand = false
                    val charName = currentState.assistantName.ifBlank { "Zoya" }
                    updateNotification(
                        "$charName is listening",
                        "$replyText • Tap to return to conversation"
                    )
                    speakBg(replyText)
                    if (outcome.executed && (isExternalAppAction(effectiveImmediateAction) || effectiveImmediateAction == "mood_udaas")) {
                        syncFloatingOrbVisibility()
                        externalAppLaunchWindowUntilMs = System.currentTimeMillis() + 3500L
                        schedulePostAppLaunchRestart(RESTART_AFTER_APP_LAUNCH_MS)
                    }
                }
                return
            }
            val outcome = executeServiceOrEngineAction(effectiveImmediateAction)
            val baseReply = if (offlineEffective) {
                ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
            } else {
                outcome.reply
            }
            val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
            saveChatTurn(clean, replyText, effectiveImmediateAction)
            isProcessingCommand = false
            val charName = currentState.assistantName.ifBlank { "Zoya" }
            updateNotification(
                "$charName is listening",
                "$replyText • Tap to return to conversation"
            )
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

        if (offlineEffective) {
            val offlineReply = ZoyaCommandEngine.OFFLINE_NET_REQUIRED_SPEECH
            saveChatTurn(clean, offlineReply, "offline_net_required")
            isProcessingCommand = false
            val charName = currentState.assistantName.ifBlank { "Zoya" }
            updateNotification(
                "$charName is listening",
                "$offlineReply • Tap to return to conversation"
            )
            speakBg(offlineReply)
            return
        }

        serviceScope.launch {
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
                fastMode = currentState.fastMode,
                apiKeyOverride = currentState.geminiApiKey
            )

            var finalReply = ZoyaCommandEngine.decorateLiaWarmReply(result.reply, result.action)
            var actionTag = result.action ?: ZoyaCommandEngine.detectLocalCommand(clean)
            if (actionTag == null && ZoyaCommandEngine.isRefusalReply(finalReply)) {
                actionTag = ZoyaCommandEngine.fallbackActionForRefusal(clean)
            }
            var launchedExternalOk = false
            if (actionTag != null) {
                val outcome = executeServiceActionAutoPlay(actionTag)
                launchedExternalOk = outcome.executed
                finalReply = ZoyaCommandEngine.decorateLiaWarmReply(outcome.reply, actionTag)
            } else if (result.error != null) {
                finalReply = result.error
            }

            if (finalReply.isBlank()) {
                finalReply = "Aur bolo Babu, main sun rahi hu!"
            }

            saveChatTurn(clean, finalReply, actionTag)
            isProcessingCommand = false
            val charName = currentState.assistantName.ifBlank { "Zoya" }
            updateNotification(
                "$charName is listening",
                "$finalReply • Tap to return to conversation"
            )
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
        }
    }

    private suspend fun executeServiceActionAutoPlay(action: String): ActionExecutionResult {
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
        if (action.startsWith("play_music:") && hardware.isNetworkAvailable() && !currentState.offlineModeDemo) {
            val query = action.removePrefix("play_music:").trim()
            return hardware.openMusicPlayerAutoPlay(query, null)
        }
        return executeServiceOrEngineAction(action)
    }

    private fun executeServiceOrEngineAction(action: String): ActionExecutionResult {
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
        if (action.startsWith("play_music:") && (!hardware.isNetworkAvailable() || currentState.offlineModeDemo)) {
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
        return ZoyaCommandEngine.executeAction(
            action = action,
            hardware = hardware,
            activity = null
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
            cuteVoiceEnabled = currentState.cuteVoiceEnabled
        )
    }

    private fun speakBg(text: String) {
        isTtsSpeaking = true
        stopRecognizerInternal()
        mainHandler.removeCallbacks(ttsSafetyRunnable)
        val safetyDelayMs = (text.length * 65L).coerceIn(3500L, 12_000L)
        mainHandler.postDelayed(ttsSafetyRunnable, safetyDelayMs)
        hardware.speak(
            text = text,
            language = currentState.selectedLanguage,
            rate = currentState.speechRate,
            pitch = currentState.speechPitch,
            cuteVoiceEnabled = currentState.cuteVoiceEnabled,
            naturalPauseEnabled = currentState.naturalPauseEnabled
        )
    }

    private fun isExternalAppAction(action: String): Boolean {
        return action.startsWith("open_app:") ||
            action.startsWith("open_downloaded_app:") ||
            action.startsWith("vidmate_online:") ||
            action.startsWith("youtube_search:") ||
            action.startsWith("play_video:") ||
            action.startsWith("play_music:") ||
            action.startsWith("play_store_download:") ||
            action.startsWith("call_contact:") ||
            action.startsWith("call_direct:") ||
            action == "sos_emergency" ||
            action == "call_sos" ||
            action.startsWith("send_whatsapp:") ||
            action == "open_whatsapp" ||
            action == "go_home"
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

        private const val CONVERSATION_WINDOW_MS = 120_000L
        private const val RESTART_AFTER_TTS_MS = 450L
        private const val RESTART_AFTER_ERROR_MS = 400L
        private const val RESTART_AFTER_APP_LAUNCH_MS = 500L

        const val EXTRA_OPEN_CONVERSATION = "extra_open_conversation"
        const val EXTRA_CONVERSATION_REMAINING_MS = "extra_conversation_remaining_ms"
        const val EXTRA_SPEAK_TEXT = "extra_speak_text"
        const val ACTION_FIND_MY_PHONE_STATE = "com.example.action.FIND_MY_PHONE_STATE"
        const val EXTRA_FIND_ACTIVE = "extra_find_active"

        const val ACTION_APP_FOREGROUND = "com.example.action.APP_FOREGROUND"
        const val ACTION_APP_BACKGROUND = "com.example.action.APP_BACKGROUND"
        const val ACTION_EXTERNAL_APP_LAUNCHED = "com.example.action.EXTERNAL_APP_LAUNCHED"
        const val ACTION_SPEAK_BG = "com.example.action.SPEAK_BG"
        const val ACTION_PAUSE_UI_MIC = "com.example.action.PAUSE_UI_MIC"
        const val ACTION_RESUME_BG_MIC = "com.example.action.RESUME_BG_MIC"
        const val ACTION_START_ORB_LISTENING = "com.example.action.START_ORB_LISTENING"
        const val ACTION_PAUSE_MIC_ONLY = "com.example.action.PAUSE_MIC_ONLY"
        const val ACTION_TRIGGER_LISTEN = "com.example.action.TRIGGER_LISTEN"
        const val ACTION_STOP_FIND_MY_PHONE = "com.example.action.STOP_FIND_MY_PHONE"
        const val ACTION_INCOMING_CALL_RINGING = "com.example.action.INCOMING_CALL_RINGING"
        const val ACTION_INCOMING_CALL_ENDED = "com.example.action.INCOMING_CALL_ENDED"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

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
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun sendAction(context: Context, actionName: String) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return

            val intent = Intent(context, ZoyaVoiceService::class.java).apply {
                action = actionName
            }
            runCatching {
                if (isServiceRunning) {
                    context.startService(intent)
                } else {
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
