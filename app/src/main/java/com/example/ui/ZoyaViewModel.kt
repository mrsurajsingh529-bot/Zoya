package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiClient
import com.example.ai.ZoyaOfflineBrain
import com.example.data.ApiKeyStatus
import com.example.data.AppScreen
import com.example.data.AutoReplyRule
import com.example.data.ChatMessage
import com.example.data.EdgeStyle
import com.example.data.IntruderLog
import com.example.data.LocalMediaTrack
import com.example.data.MemoryFact
import com.example.data.ReminderItem
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaMemoryFileStore
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import com.example.MainActivity
import com.example.ZoyaCrashHandler
import com.example.system.ActionExecutionResult
import com.example.system.AutoCarePersonaHelper
import com.example.system.AutoCareService
import com.example.system.BatteryAnnouncerService
import com.example.system.DeviceHardwareHelper
import com.example.system.FloatingOrbService
import com.example.system.IntruderCameraHelper
import com.example.system.TouchGuardService
import com.example.system.ZoyaAccessibilityService
import com.example.system.ZoyaCareNotificationScheduler
import com.example.system.ZoyaCommandEngine
import com.example.system.ZoyaReminderReceiver
import com.example.system.ZoyaReminderScheduler
import com.example.system.ZoyaVoiceService
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ZoyaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = ZoyaPreferences(application)
    private val gemini = GeminiClient(application)
    val hardware = DeviceHardwareHelper(application)

    private val backStack = ArrayDeque<AppScreen>()
    private val _uiState = MutableStateFlow(ZoyaUiState())
    val uiState: StateFlow<ZoyaUiState> = _uiState.asStateFlow()

    private var activityRef: WeakReference<Activity>? = null
    private var isAppInForeground: Boolean = true
    private var continuousMicJob: Job? = null
    private var conversationTickerJob: Job? = null
    private var reminderWatcherJob: Job? = null
    private var downloadWatcherJob: Job? = null
    private var playStoreWatchJob: Job? = null
    private var voiceBannerHideJob: Job? = null
    private var voiceUnderstoodFlashJob: Job? = null
    private var autoCareContinueTestJob: Job? = null
    private var autoCareLastWarningTestJob: Job? = null
    private var isAutoCareTestFlow: Boolean = false
    private var conversationExpiresAtMs: Long = 0L
    private var lastWakeWordOrOrbTapMs: Long = 0L
    private var awaitingSpeechEndForContinuousLoop: Boolean = false
    private var isRecognizerBusyInUi: Boolean = false
    private val firedReminderKeys = mutableSetOf<String>()
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var pendingNetCommand: String? = null

    private val safeCoroutineHandler = CoroutineExceptionHandler { _, throwable ->
        handleCommandError("ZoyaViewModel.Coroutine", throwable, speakReply = false, fromVoiceLoop = false)
    }

    private fun handleCommandError(
        sourceTag: String,
        throwable: Throwable,
        speakReply: Boolean,
        fromVoiceLoop: Boolean
    ) {
        val errDetail = throwable.localizedMessage?.takeIf { it.isNotBlank() }
            ?: throwable.javaClass.simpleName
        val toastMsg = "Error: $errDetail"
        ZoyaCrashHandler.recordError(
            context = getApplication(),
            sourceTag = sourceTag,
            throwable = throwable,
            showToastMessage = toastMsg
        )
        hardware.showToast(toastMsg)
        val safeReply = "Babu, kuch error aa gaya: $errDetail"
        val mood = ZoyaCatalogs.getMood(_uiState.value.selectedMoodId)
        val errMsg = ChatMessage(
            id = "err_${System.currentTimeMillis()}",
            isUser = false,
            text = safeReply,
            timestamp = System.currentTimeMillis(),
            moodName = mood.name,
            actionBadge = "error"
        )
        _uiState.update {
            it.copy(
                isThinking = false,
                chatMessages = it.chatMessages + errMsg,
                lastLiveReply = safeReply,
                apiErrorBanner = toastMsg
            )
        }
        if (speakReply) {
            runCatching { speakText(safeReply) }
        } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
            runCatching { scheduleContinuousMic(1000L) }
        }
    }

    init {
        hardware.initTts(
            onSpeakingChanged = { speaking ->
                viewModelScope.launch {
                    _uiState.update { it.copy(isSpeaking = speaking) }
                    val cur = _uiState.value
                    FloatingOrbService.updateMotionState(
                        speaking = speaking,
                        listening = cur.isListening || cur.alwaysListeningEnabled || cur.wakeWordEnabled || cur.conversationModeActive
                    )
                    if (!speaking && awaitingSpeechEndForContinuousLoop) {
                        awaitingSpeechEndForContinuousLoop = false
                        val mediaPlaying = hardware.isMediaOrVideoAudioPlaying()
                        if (cur.wakeWordEnabled && mediaPlaying) {
                            deactivateConversationWindow()
                            _uiState.update { it.copy(lastLiveTranscript = "Hey Siri bol kar commands do...") }
                        } else if (_uiState.value.alwaysListeningEnabled && !cur.wakeWordEnabled && !mediaPlaying) {
                            activateConversationWindow(120)
                            _uiState.update { it.copy(lastLiveTranscript = "Aur bolo Babu, main sun rahi hu") }
                        }
                        if (isAppInForeground) {
                            scheduleContinuousMic(450L)
                        } else {
                            resumeBgMicIfNeeded()
                        }
                    }
                }
            },
            onTtsReady = { readiness ->
                viewModelScope.launch {
                    _uiState.update { it.copy(ttsReadiness = readiness) }
                }
            }
        )
        viewModelScope.launch {
            val rawLoaded = prefs.stateFlow.first()
            val shouldRestoreCuteVoice = !prefs.isPreviewVoiceRestoredV2()
            val loaded = if (shouldRestoreCuteVoice) {
                rawLoaded.copy(
                    cuteVoiceEnabled = true,
                    systemVoiceHindiEnabled = false,
                    geminiTtsEnabled = true,
                    geminiVoiceName = ZoyaPreferences.DEFAULT_VOICE_NAME,
                    preferredTtsVoiceName = "",
                    speechRate = ZoyaPreferences.DEFAULT_SPEECH_RATE,
                    speechPitch = ZoyaPreferences.DEFAULT_SPEECH_PITCH,
                    naturalPauseEnabled = true
                )
            } else {
                rawLoaded.copy(systemVoiceHindiEnabled = false)
            }
            prefs.setVoiceConfigSync(
                com.example.data.VoiceConfigSnapshot(
                    geminiTtsEnabled = loaded.geminiTtsEnabled,
                    systemVoiceHindiEnabled = false,
                    voiceName = loaded.geminiVoiceName,
                    preferredTtsVoiceName = loaded.preferredTtsVoiceName,
                    personality = loaded.voicePersonality,
                    tone = loaded.voiceTone,
                    speechRate = loaded.speechRate,
                    speechPitch = loaded.speechPitch,
                    cuteVoiceEnabled = loaded.cuteVoiceEnabled,
                    naturalPauseEnabled = loaded.naturalPauseEnabled
                )
            )
            if (shouldRestoreCuteVoice) {
                prefs.saveSettings(loaded)
                prefs.markCuteVoiceRestoredV1()
                prefs.markPreviewVoiceRestoredV2()
            }
            val now = System.currentTimeMillis()
            val normalizedReminders = loaded.reminders.map { rem ->
                if (rem.enabled && rem.triggerAtMillis <= 0L) {
                    val parsed = ZoyaReminderScheduler.parseSchedule(rem.timeText, now)
                    rem.copy(triggerAtMillis = parsed.second)
                } else {
                    rem
                }
            }
            val initialMessages = loaded.chatMessages.ifEmpty {
                listOf(
                    ChatMessage(
                        id = "init_u_1",
                        isUser = true,
                        text = "Hello Zoya",
                        timestamp = now - 120_000L,
                        moodName = "Bestie"
                    ),
                    ChatMessage(
                        id = "init_a_1",
                        isUser = false,
                        text = "Namaste Boss! Main Zoya hoon, bolo aaj kya help karu?",
                        timestamp = now - 115_000L,
                        moodName = "Bestie"
                    )
                )
            }
            _uiState.update {
                val snap = hardware.readBatteryDoctorSnapshot()
                val deviceOnline = hardware.isNetworkAvailable()
                ZoyaAccessibilityService.lockedAppNames = loaded.lockedApps.map { a -> a.lowercase(Locale.ROOT) }.toSet()
                loaded.copy(
                    currentScreen = AppScreen.HOME,
                    chatMessages = initialMessages,
                    reminders = normalizedReminders,
                    isDeviceOnline = deviceOnline,
                    batteryLevel = snap.level,
                    isCharging = snap.isCharging,
                    batteryBackupText = snap.backupLabel,
                    batteryTempC = snap.tempC,
                    batteryHealthLabel = snap.healthLabel,
                    usageAccessGranted = hardware.hasUsageStatsPermission(),
                    hardwareState = loaded.hardwareState.copy(
                        bluetoothEnabled = hardware.isBluetoothEnabled(),
                        wifiEnabled = hardware.isWifiEnabled()
                    ),
                    permissionGrantedMap = hardware.checkAllPermissions(),
                    ttsReadiness = hardware.getTtsReadinessStatus(loaded.selectedLanguage, loaded.preferredTtsVoiceName),
                    apiKeyStatus = ApiKeyStatus.WORKING,
                    apiKeyStatusMessage = "Preview Cute Voice Active • Cloud TTS + Google Hindi Female Best Quality"
                )
            }
            refreshBatteryDoctor()
            ZoyaReminderScheduler.syncAll(getApplication(), normalizedReminders)
            ZoyaCareNotificationScheduler.syncAllSchedules(getApplication())
            BatteryAnnouncerService.startMonitor(getApplication())
            AutoCareService.syncService(getApplication(), loaded.autoCareEnabled)
            syncVoiceService(inForeground = isAppInForeground)
            if (isAppInForeground && (loaded.alwaysListeningEnabled || loaded.wakeWordEnabled)) {
                scheduleContinuousMic(450L)
            }
            checkBackendHealth()
            networkCallback = hardware.registerNetworkCallback { online ->
                handleConnectivityChanged(online)
            }
        }
        reminderWatcherJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                checkDueReminders()
            }
        }
        viewModelScope.launch {
            _uiState
                .map { it.voiceBanner to it.isSpeaking }
                .distinctUntilChanged()
                .collect { (banner, speaking) ->
                    voiceBannerHideJob?.cancel()
                    if (banner != null && banner.visible && !speaking) {
                        voiceBannerHideJob = viewModelScope.launch {
                            delay(2500L)
                            _uiState.update { it.copy(voiceBanner = null) }
                        }
                    }
                }
        }
    }

    private fun persist() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            prefs.saveSettings(snapshot)
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun syncVoiceService(inForeground: Boolean = isAppInForeground) {
        val state = _uiState.value
        val app = getApplication<Application>()

        if (state.floatingOrbOverlay && Settings.canDrawOverlays(app)) {
            if (!FloatingOrbService.isOrbServiceRunning) {
                FloatingOrbService.startOrb(app)
            } else {
                FloatingOrbService.refreshOrb(app)
            }
        } else if (!state.floatingOrbOverlay && FloatingOrbService.isOrbServiceRunning) {
            FloatingOrbService.stopOrb(app)
        }

        if ((state.wakeWordEnabled || state.alwaysListeningEnabled) && hasRecordAudioPermission()) {
            ZoyaVoiceService.startService(app, inForeground = inForeground)
        } else if (ZoyaVoiceService.isServiceRunning) {
            ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_STOP_LISTENING)
        }
    }

    fun onAppForeground(activity: Activity? = null) {
        if (activity != null) {
            activityRef = WeakReference(activity)
        }
        isAppInForeground = true
        val state = _uiState.value
        val app = getApplication<Application>()
        if (state.floatingOrbOverlay && Settings.canDrawOverlays(app) && !FloatingOrbService.isOrbServiceRunning) {
            FloatingOrbService.startOrb(app)
        }
        if (state.wakeWordEnabled || state.alwaysListeningEnabled || ZoyaVoiceService.isServiceRunning) {
            ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_APP_FOREGROUND)
        }
        if (state.alwaysListeningEnabled || state.conversationModeActive) {
            scheduleContinuousMic(350L)
        }
        syncRealHardwareState()
        syncIntrudersFromPrefs()
        refreshBatteryDoctor()
        if (state.systemVoiceHindiEnabled) {
            hardware.refreshSystemTtsEngine(forceRebind = true)
        } else {
            refreshTtsReadiness()
        }
        checkProactiveMorningNightCare()
    }

    private fun checkProactiveMorningNightCare() {
        val state = _uiState.value
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val isMorningWindow = hour in 5..11 && state.goodMorningEnabled
        val isNight11Window = (hour >= 23 || hour < 4) && state.autoCareNight11PmEnabled
        if (!isMorningWindow && !isNight11Window) return

        val windowKey = if (isNight11Window) "${dayStamp}_night11" else "${dayStamp}_morning"
        if (prefs.getLastProactiveCareWindowKey() == windowKey) return
        prefs.setLastProactiveCareWindowKey(windowKey)

        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        val proactiveMsg = if (isNight11Window) {
            if (state.selectedLanguage == TalkLanguage.ENGLISH) {
                "Boss, it is past 11 PM now — please get some sleep, I will handle everything tomorrow morning!"
            } else {
                "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi 😴❤️"
            }
        } else {
            if (state.selectedLanguage == TalkLanguage.ENGLISH) {
                "Good Morning Boss, are you up? Tell me what we are doing today!"
            } else {
                "Good Morning Boss, uth gaye? Aaj kya karna hai? ☀️"
            }
        }
        val title = if (isNight11Window) "Night Care 🌙" else "Good Morning ☀️"
        val aiMsg = ChatMessage(
            id = "a_care_${System.currentTimeMillis()}",
            isUser = false,
            text = proactiveMsg,
            timestamp = System.currentTimeMillis(),
            moodName = mood.name,
            actionBadge = if (isNight11Window) "night_11pm_care" else "morning_care"
        )
        _uiState.update {
            it.copy(
                chatMessages = (it.chatMessages + aiMsg).takeLast(60),
                lastLiveReply = proactiveMsg,
                voiceBanner = com.example.data.VoiceOverlayBanner(title, proactiveMsg, true)
            )
        }
        persist()
        speakText(proactiveMsg)
    }

    fun syncRealHardwareState() {
        val bt = if (hardware.hasBluetoothConnectPermission()) hardware.isBluetoothEnabled() else _uiState.value.hardwareState.bluetoothEnabled
        val wifi = hardware.isWifiEnabled()
        _uiState.update {
            it.copy(
                hardwareState = it.hardwareState.copy(
                    bluetoothEnabled = bt,
                    wifiEnabled = wifi
                )
            )
        }
    }

    fun syncIntrudersFromPrefs(selectLatest: Boolean = false) {
        viewModelScope.launch {
            val saved = prefs.stateFlow.first()
            _uiState.update { cur ->
                val latestId = if (selectLatest) saved.intruderLogs.firstOrNull()?.id else cur.selectedIntruderLogId
                cur.copy(
                    intruderLogs = saved.intruderLogs,
                    touchGuardArmed = saved.touchGuardArmed,
                    selectedIntruderLogId = latestId
                )
            }
        }
    }

    fun onAppBackground() {
        isAppInForeground = false
        continuousMicJob?.cancel()
        isRecognizerBusyInUi = false
        awaitingSpeechEndForContinuousLoop = false
        hardware.stopListening()
        _uiState.update { it.copy(isListening = false) }

        val remainingMs = (conversationExpiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val state = _uiState.value
        val app = getApplication<Application>()
        if (state.floatingOrbOverlay && Settings.canDrawOverlays(app)) {
            FloatingOrbService.ensureOrbAlive(app)
        }
        val shouldRunVoice = (state.wakeWordEnabled || state.alwaysListeningEnabled) && hasRecordAudioPermission()
        if (shouldRunVoice || ZoyaVoiceService.isServiceRunning) {
            val intent = Intent(app, ZoyaVoiceService::class.java).apply {
                action = ZoyaVoiceService.ACTION_APP_BACKGROUND
                putExtra(ZoyaVoiceService.EXTRA_CONVERSATION_REMAINING_MS, remainingMs)
            }
            runCatching {
                if (ZoyaVoiceService.isServiceRunning) {
                    app.startService(intent)
                } else if (shouldRunVoice) {
                    ContextCompat.startForegroundService(app, intent)
                }
            }
        }
    }

    private fun isExternalLaunchAction(action: String): Boolean {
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

    private fun prepareServicesForExternalAppLaunch() {
        val state = _uiState.value
        val app = getApplication<Application>()
        continuousMicJob?.cancel()
        isRecognizerBusyInUi = false
        awaitingSpeechEndForContinuousLoop = false
        hardware.stopListening()
        _uiState.update { it.copy(isListening = false) }
        if (state.floatingOrbOverlay && Settings.canDrawOverlays(app)) {
            FloatingOrbService.ensureOrbAlive(app)
        }
        if (state.wakeWordEnabled || state.alwaysListeningEnabled || ZoyaVoiceService.isServiceRunning) {
            ZoyaVoiceService.notifyExternalAppLaunched(app)
        }
    }

    private fun resumeBgMicIfNeeded() {
        if (!isAppInForeground && (_uiState.value.wakeWordEnabled || _uiState.value.alwaysListeningEnabled || ZoyaVoiceService.isServiceRunning)) {
            ZoyaVoiceService.sendAction(getApplication(), ZoyaVoiceService.ACTION_RESUME_BG_MIC)
        }
    }

    fun deactivateConversationWindow() {
        conversationExpiresAtMs = 0L
        lastWakeWordOrOrbTapMs = 0L
        conversationTickerJob?.cancel()
        hardware.abandonCommandListenAudioFocus()
        _uiState.update { it.copy(conversationModeActive = false, conversationSecondsLeft = 0) }
    }

    fun activateConversationWindow(seconds: Int = 30) {
        conversationExpiresAtMs = System.currentTimeMillis() + seconds * 1000L
        _uiState.update { it.copy(conversationModeActive = true, conversationSecondsLeft = seconds) }
        conversationTickerJob?.cancel()
        conversationTickerJob = viewModelScope.launch {
            while (true) {
                val remMs = conversationExpiresAtMs - System.currentTimeMillis()
                if (remMs <= 0L) {
                    _uiState.update { it.copy(conversationModeActive = false, conversationSecondsLeft = 0) }
                    break
                }
                val sec = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                _uiState.update { it.copy(conversationModeActive = true, conversationSecondsLeft = sec) }
                delay(1000L)
            }
        }
    }

    fun refreshPermissions() {
        val checked = hardware.checkAllPermissions().toMutableMap()
        val a11yReady = checked["accessibility"] == true
        checked["screen_scanner"] = _uiState.value.screenPermissionEnabled && a11yReady
        checked["touch_control"] = _uiState.value.touchControlEnabled && a11yReady
        _uiState.update { it.copy(permissionGrantedMap = checked) }
        viewModelScope.launch {
            val latest = prefs.stateFlow.first()
            val pointerOn = ZoyaAccessibilityService.instance?.isScreenPointerVisible() == true
            val hasPendingTap = ZoyaAccessibilityService.instance?.hasPendingTap() == true
            _uiState.update { cur ->
                val hasNewMessages = latest.chatMessages.size > cur.chatMessages.size ||
                    latest.chatMessages.lastOrNull()?.id != cur.chatMessages.lastOrNull()?.id
                val syncedMap = cur.permissionGrantedMap.toMutableMap().apply {
                    this["screen_scanner"] = latest.screenPermissionEnabled && a11yReady
                    this["touch_control"] = latest.touchControlEnabled && a11yReady
                }
                val syncedReadiness = hardware.getTtsReadinessStatus(latest.selectedLanguage, latest.preferredTtsVoiceName)
                cur.copy(
                    alwaysListeningEnabled = latest.alwaysListeningEnabled,
                    wakeWordEnabled = latest.wakeWordEnabled,
                    floatingOrbOverlay = latest.floatingOrbOverlay,
                    orb3DEnabled = latest.orb3DEnabled,
                    selectedModel = latest.selectedModel,
                    backendBaseUrl = latest.backendBaseUrl,
                    geminiTtsEnabled = latest.geminiTtsEnabled,
                    systemVoiceHindiEnabled = false,
                    cuteVoiceEnabled = latest.cuteVoiceEnabled,
                    geminiVoiceName = latest.geminiVoiceName,
                    preferredTtsVoiceName = latest.preferredTtsVoiceName,
                    ttsReadiness = syncedReadiness,
                    voicePersonality = latest.voicePersonality,
                    voiceTone = latest.voiceTone,
                    speechRate = latest.speechRate,
                    speechPitch = latest.speechPitch,
                    naturalPauseEnabled = latest.naturalPauseEnabled,
                    screenPermissionEnabled = latest.screenPermissionEnabled,
                    touchControlEnabled = latest.touchControlEnabled,
                    touchPointerVisible = pointerOn,
                    touchPendingTapLabel = if (hasPendingTap) cur.touchPendingTapLabel else null,
                    permissionGrantedMap = syncedMap,
                    chatMessages = if (hasNewMessages) latest.chatMessages else cur.chatMessages,
                    lastLiveTranscript = if (hasNewMessages && latest.lastLiveTranscript.isNotBlank()) latest.lastLiveTranscript else cur.lastLiveTranscript,
                    lastLiveReply = if (hasNewMessages && latest.lastLiveReply.isNotBlank()) latest.lastLiveReply else cur.lastLiveReply
                )
            }
            syncVoiceService(inForeground = isAppInForeground)
            if (isAppInForeground && (_uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive)) {
                scheduleContinuousMic(300L)
            } else if (!_uiState.value.alwaysListeningEnabled && !_uiState.value.conversationModeActive) {
                continuousMicJob?.cancel()
                isRecognizerBusyInUi = false
                hardware.stopListening()
                _uiState.update { it.copy(isListening = false) }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        val current = _uiState.value.currentScreen
        if (current != screen) {
            backStack.addLast(current)
            _uiState.update { it.copy(currentScreen = screen, apiErrorBanner = null) }
            if (screen == AppScreen.BATTERY_ANNOUNCER) {
                refreshBatteryDoctor()
            } else if (screen == AppScreen.PHONE_COOLER) {
                scanCoolerApps()
            }
        }
    }

    fun navigateBack(): Boolean {
        if (_uiState.value.findMyPhoneActive) {
            stopFindMyPhone(speakReply = true)
            return true
        }
        if (_uiState.value.activeReminderAlert != null) {
            dismissActiveReminder()
            return true
        }
        if (_uiState.value.touchGuardAlarmActive) {
            dismissTouchGuardAlarm()
            return true
        }
        if (_uiState.value.incomingCallActive) {
            dismissIncomingCall()
            return true
        }
        if (_uiState.value.autoCareBreakLockUntilMs > System.currentTimeMillis()) {
            return true
        }
        if (_uiState.value.autoCareWarningStage > 0) {
            _uiState.update { it.copy(autoCareWarningStage = 0) }
            return true
        }
        if (_uiState.value.isPhoneLocked) {
            return true
        }
        val prev = backStack.removeLastOrNull() ?: return false
        _uiState.update { it.copy(currentScreen = prev, apiErrorBanner = null) }
        return true
    }

    fun selectTheme(themeId: String) {
        _uiState.update { it.copy(selectedThemeId = themeId) }
        persist()
    }

    fun selectAvatar(avatarId: String) {
        _uiState.update { it.copy(selectedAvatarId = avatarId) }
        persist()
        FloatingOrbService.refreshOrb(getApplication())
    }

    fun selectMood(moodId: String) {
        val mood = ZoyaCatalogs.getMood(moodId)
        _uiState.update { it.copy(selectedMoodId = moodId) }
        persist()
        speakText(mood.sampleGreeting)
    }

    fun selectLanguage(lang: TalkLanguage) {
        val readiness = hardware.getTtsReadinessStatus(lang, _uiState.value.preferredTtsVoiceName)
        _uiState.update { it.copy(selectedLanguage = lang, ttsReadiness = readiness) }
        persist()
    }

    fun toggleWakeWord() {
        val next = !_uiState.value.wakeWordEnabled
        setSiriModeEnabled(next)
    }

    fun setSiriModeEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled && !hasRecordAudioPermission()) {
            val warn = "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
            _uiState.update { it.copy(apiErrorBanner = warn, lastLiveReply = warn) }
            speakText(warn)
            (activityRef?.get() as? MainActivity)?.requestMissingActionPermissions()
            return
        }
        _uiState.update { cur ->
            cur.copy(
                wakeWordEnabled = enabled,
                alwaysListeningEnabled = enabled,
                floatingOrbOverlay = if (enabled) true else cur.floatingOrbOverlay,
                apiErrorBanner = null
            )
        }
        persist()
        if (enabled) {
            hardware.playWakeBeep()
            syncVoiceService(inForeground = isAppInForeground)
            ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_START_LISTENING)
            if (isAppInForeground) {
                scheduleContinuousMic(220L)
            }
        } else {
            continuousMicJob?.cancel()
            awaitingSpeechEndForContinuousLoop = false
            isRecognizerBusyInUi = false
            hardware.stopListening()
            _uiState.update { it.copy(isListening = false, conversationModeActive = false, conversationSecondsLeft = 0) }
            if (ZoyaVoiceService.isServiceRunning) {
                ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_STOP_LISTENING)
            }
        }
        FloatingOrbService.refreshOrb(app)
    }

    fun toggleAlwaysListening(enabled: Boolean? = null) {
        val next = enabled ?: !_uiState.value.alwaysListeningEnabled
        val app = getApplication<Application>()
        if (next && !hasRecordAudioPermission()) {
            _uiState.update { it.copy(apiErrorBanner = "Microphone permission allow karein.") }
            return
        }
        _uiState.update {
            it.copy(
                alwaysListeningEnabled = next,
                wakeWordEnabled = next
            )
        }
        persist()
        if (next) {
            syncVoiceService(inForeground = isAppInForeground)
            ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_START_LISTENING)
            FloatingOrbService.refreshOrb(app)
            if (isAppInForeground) {
                scheduleContinuousMic(200L)
            }
        } else {
            continuousMicJob?.cancel()
            awaitingSpeechEndForContinuousLoop = false
            isRecognizerBusyInUi = false
            hardware.stopListening()
            _uiState.update { it.copy(isListening = false, conversationModeActive = false, conversationSecondsLeft = 0) }
            if (ZoyaVoiceService.isServiceRunning) {
                ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_STOP_LISTENING)
            }
            FloatingOrbService.refreshOrb(app)
        }
    }

    fun resumeListeningFromNotification() {
        val app = getApplication<Application>()
        if (!hasRecordAudioPermission()) {
            _uiState.update { it.copy(apiErrorBanner = "Microphone permission allow karein.") }
            return
        }
        _uiState.update {
            it.copy(
                wakeWordEnabled = true,
                alwaysListeningEnabled = true
            )
        }
        persist()
        syncVoiceService(inForeground = true)
        ZoyaVoiceService.sendAction(app, ZoyaVoiceService.ACTION_START_LISTENING)
        FloatingOrbService.refreshOrb(app)
    }

    fun setFastMode(enabled: Boolean) {
        _uiState.update { it.copy(fastMode = enabled) }
        persist()
    }

    fun selectModel(model: String) {
        val normalized = prefs.setSelectedModelSync(model)
        _uiState.update { it.copy(selectedModel = normalized) }
        viewModelScope.launch {
            prefs.saveSelectedModel(normalized)
        }
        persist()
    }

    fun setBackendBaseUrl(url: String) {
        val clean = prefs.setBackendBaseUrlSync(url)
        _uiState.update {
            it.copy(
                backendBaseUrl = clean,
                apiKeyStatus = ApiKeyStatus.CHECKING,
                apiKeyStatusMessage = "Checking backend connection...",
                apiErrorBanner = null
            )
        }
        persist()
        checkBackendHealth()
    }

    fun checkBackendHealth() {
        _uiState.update {
            it.copy(
                apiKeyStatus = ApiKeyStatus.CHECKING,
                apiKeyStatusMessage = "Verifying Zoya engine..."
            )
        }
        viewModelScope.launch {
            val (ok, msg) = gemini.checkBackendStatus(_uiState.value.backendBaseUrl)
            _uiState.update {
                it.copy(
                    apiKeyStatus = if (ok) ApiKeyStatus.WORKING else ApiKeyStatus.INVALID,
                    apiKeyStatusMessage = msg
                )
            }
        }
    }

    fun refreshTtsReadiness() {
        val s = _uiState.value
        val readiness = hardware.getTtsReadinessStatus(s.selectedLanguage, s.preferredTtsVoiceName)
        _uiState.update { it.copy(ttsReadiness = readiness) }
    }

    fun selectPreferredTtsVoice(voiceName: String) {
        val clean = voiceName.trim()
        val s = _uiState.value
        val useCloudPreview = clean.isBlank()
        prefs.setVoiceConfigSync(
            com.example.data.VoiceConfigSnapshot(
                geminiTtsEnabled = useCloudPreview,
                systemVoiceHindiEnabled = false,
                voiceName = s.geminiVoiceName,
                preferredTtsVoiceName = clean,
                personality = s.voicePersonality,
                tone = s.voiceTone,
                speechRate = s.speechRate,
                speechPitch = s.speechPitch,
                cuteVoiceEnabled = s.cuteVoiceEnabled,
                naturalPauseEnabled = s.naturalPauseEnabled
            )
        )
        val readiness = hardware.getTtsReadinessStatus(s.selectedLanguage, clean)
        _uiState.update {
            it.copy(
                preferredTtsVoiceName = clean,
                systemVoiceHindiEnabled = false,
                geminiTtsEnabled = useCloudPreview,
                ttsReadiness = readiness,
                voiceTestStatus = if (clean.isBlank()) {
                    "Auto Best Quality Active: ${readiness.activeVoiceLabel}"
                } else {
                    "Google TTS Voice Selected: ${readiness.activeVoiceLabel}"
                }
            )
        }
        persist()
    }

    fun openDownloadHindiVoiceData() {
        val opened = hardware.openInstallTtsVoiceData()
        _uiState.update {
            it.copy(
                voiceTestStatus = if (opened) {
                    "Opened Google TTS Voice Data — Hindi (India) Best Quality Female download karein."
                } else {
                    "Open Phone Settings > System > Languages > Text-to-speech output to download Hindi (India) offline voice data."
                }
            )
        }
    }

    fun setSystemVoiceHindiEnabled(enabled: Boolean) {
        // Never allow robotic/kadak System TTS; always redirect to Preview Cute Voice + Google Hindi India Female Best Quality
        activatePreviewCuteVoice(speakSample = false)
    }

    fun activatePreviewCuteVoice(speakSample: Boolean = true) {
        gemini.clearCloudTtsCooldown()
        hardware.refreshSystemTtsEngine(forceRebind = true)
        val s = _uiState.value
        val nextRate = ZoyaPreferences.DEFAULT_SPEECH_RATE
        val nextPitch = ZoyaPreferences.DEFAULT_SPEECH_PITCH
        prefs.setVoiceConfigSync(
            com.example.data.VoiceConfigSnapshot(
                geminiTtsEnabled = true,
                systemVoiceHindiEnabled = false,
                voiceName = ZoyaPreferences.DEFAULT_VOICE_NAME,
                preferredTtsVoiceName = "",
                personality = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
                tone = ZoyaPreferences.DEFAULT_VOICE_TONE,
                speechRate = nextRate,
                speechPitch = nextPitch,
                cuteVoiceEnabled = true,
                naturalPauseEnabled = true
            )
        )
        val readiness = hardware.getTtsReadinessStatus(TalkLanguage.HINDI, "")
        _uiState.update {
            it.copy(
                cuteVoiceEnabled = true,
                systemVoiceHindiEnabled = false,
                geminiTtsEnabled = true,
                geminiVoiceName = ZoyaPreferences.DEFAULT_VOICE_NAME,
                preferredTtsVoiceName = "",
                voicePersonality = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
                voiceTone = ZoyaPreferences.DEFAULT_VOICE_TONE,
                naturalPauseEnabled = true,
                speechRate = nextRate,
                speechPitch = nextPitch,
                ttsReadiness = readiness,
                voiceTestStatus = "Preview Wali Voice ON ✨ (Cloud TTS / Google Hindi India Female Best Quality • Pitch 1.08 • 0.90x)"
            )
        }
        persist()
        if (speakSample) {
            val firstName = s.userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Babu" } ?: "Babu"
            hardware.speak(
                text = "Hii $firstName Mere Babu, ab Preview wali pyaari aur naram awaaz APK me chalu ho gayi hai ❤️",
                language = TalkLanguage.HINDI,
                rate = nextRate,
                pitch = nextPitch,
                cuteVoiceEnabled = true,
                naturalPauseEnabled = true,
                voiceName = ZoyaPreferences.DEFAULT_VOICE_NAME,
                personality = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
                tone = ZoyaPreferences.DEFAULT_VOICE_TONE,
                geminiTtsEnabled = true,
                preferredVoiceName = "",
                systemVoiceHindi = false,
                forceRetryCloud = true
            ) { _, statusMessage ->
                _uiState.update { it.copy(voiceTestStatus = statusMessage) }
            }
        }
    }

    fun openPhoneTtsSettings() {
        val opened = hardware.openPhoneTtsSettings()
        _uiState.update {
            it.copy(
                voiceTestStatus = if (opened) {
                    "Google TTS Settings khul gayi Boss — yahan Hindi (India) Female Best Quality download/select kar sakte ho!"
                } else {
                    "Phone Settings > System > Languages > Text-to-speech output open karein."
                }
            )
        }
    }

    fun setVoiceSettings(rate: Float, pitch: Float) {
        val clampedRate = rate.coerceIn(0.60f, 1.50f)
        val clampedPitch = pitch.coerceIn(0.75f, 1.50f)
        _uiState.update {
            it.copy(
                speechRate = clampedRate,
                speechPitch = clampedPitch
            )
        }
        persist()
    }

    fun setCuteVoiceEnabled(enabled: Boolean) {
        if (enabled) {
            activatePreviewCuteVoice(speakSample = false)
            return
        }
        val s = _uiState.value
        prefs.setVoiceConfigSync(
            com.example.data.VoiceConfigSnapshot(
                geminiTtsEnabled = s.geminiTtsEnabled,
                systemVoiceHindiEnabled = false,
                voiceName = s.geminiVoiceName,
                preferredTtsVoiceName = s.preferredTtsVoiceName,
                personality = s.voicePersonality,
                tone = s.voiceTone,
                speechRate = s.speechRate,
                speechPitch = s.speechPitch,
                cuteVoiceEnabled = false,
                naturalPauseEnabled = s.naturalPauseEnabled
            )
        )
        _uiState.update {
            it.copy(
                cuteVoiceEnabled = false,
                systemVoiceHindiEnabled = false
            )
        }
        persist()
    }

    fun setGeminiTtsEnabled(enabled: Boolean) {
        if (enabled) {
            gemini.clearCloudTtsCooldown()
        }
        _uiState.update { it.copy(geminiTtsEnabled = enabled, systemVoiceHindiEnabled = false) }
        persist()
    }

    fun selectVoiceName(voiceId: String) {
        val normalized = ZoyaPreferences.normalizeVoiceName(voiceId)
        _uiState.update { it.copy(geminiVoiceName = normalized) }
        persist()
    }

    fun selectVoicePersonality(personality: String) {
        val normalized = ZoyaPreferences.normalizePersonality(personality)
        _uiState.update { it.copy(voicePersonality = normalized) }
        persist()
    }

    fun selectVoiceTone(tone: String) {
        val normalized = ZoyaPreferences.normalizeTone(tone)
        _uiState.update { it.copy(voiceTone = normalized) }
        persist()
    }

    fun setNaturalPauseEnabled(enabled: Boolean) {
        _uiState.update { it.copy(naturalPauseEnabled = enabled) }
        persist()
    }

    fun testZoyaVoice(sampleText: String, languageOverride: TalkLanguage? = null) {
        val s = _uiState.value
        val targetLang = languageOverride ?: s.selectedLanguage
        val readiness = hardware.getTtsReadinessStatus(targetLang, s.preferredTtsVoiceName)
        _uiState.update {
            it.copy(
                ttsReadiness = readiness,
                voiceTestStatus = if (s.geminiTtsEnabled) {
                    "Testing Preview Voice (Cloud TTS -> Google Hindi India Female Best Quality)..."
                } else {
                    "Speaking via ${readiness.activeVoiceLabel}..."
                }
            )
        }
        hardware.speak(
            text = sampleText,
            language = targetLang,
            rate = s.speechRate,
            pitch = s.speechPitch,
            cuteVoiceEnabled = s.cuteVoiceEnabled,
            naturalPauseEnabled = s.naturalPauseEnabled,
            voiceName = s.geminiVoiceName,
            personality = s.voicePersonality,
            tone = s.voiceTone,
            geminiTtsEnabled = s.geminiTtsEnabled,
            preferredVoiceName = s.preferredTtsVoiceName,
            systemVoiceHindi = false,
            forceRetryCloud = s.geminiTtsEnabled
        ) { _, statusMessage ->
            _uiState.update { it.copy(voiceTestStatus = statusMessage) }
        }
    }

    fun set3DOrb(enabled: Boolean) {
        _uiState.update { it.copy(orb3DEnabled = enabled) }
        persist()
        FloatingOrbService.refreshOrb(getApplication())
    }

    fun setFloatingOrbOverlay(enabled: Boolean) {
        val app = getApplication<Application>()
        _uiState.update { cur ->
            val enableMicToo = if (enabled) true else cur.alwaysListeningEnabled
            cur.copy(
                floatingOrbOverlay = enabled,
                alwaysListeningEnabled = enableMicToo,
                wakeWordEnabled = if (enabled) true else cur.wakeWordEnabled,
                apiErrorBanner = null
            )
        }
        persist()

        if (enabled && !Settings.canDrawOverlays(app)) {
            val warning = "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
            _uiState.update { it.copy(apiErrorBanner = warning, lastLiveReply = warning) }
            speakText(warning)
            hardware.openSpecialPermissionSettings("overlay")
            return
        }

        syncVoiceService(inForeground = isAppInForeground)
        if (enabled && isAppInForeground) {
            scheduleContinuousMic(250L)
        }
    }

    fun setEdgeLighting(
        enabled: Boolean = _uiState.value.edgeLightingEnabled,
        style: EdgeStyle = _uiState.value.edgeStyle,
        colorHex: Long = _uiState.value.edgeColorHex,
        speed: Float = _uiState.value.edgeSpeed,
        thickness: Float = _uiState.value.edgeThickness
    ) {
        _uiState.update {
            it.copy(
                edgeLightingEnabled = enabled,
                edgeStyle = style,
                edgeColorHex = colorHex,
                edgeSpeed = speed,
                edgeThickness = thickness
            )
        }
        persist()
    }

    fun updateUserName(name: String) {
        if (name.isBlank()) return
        _uiState.update { it.copy(userName = name.trim()) }
        persist()
    }

    fun updateNames(bossName: String, characterName: String) {
        val cleanBoss = bossName.trim().ifBlank { "Suraj Boss" }
        val cleanChar = characterName.trim().ifBlank { "Zoya" }
        _uiState.update { it.copy(userName = cleanBoss, assistantName = cleanChar) }
        persist()
    }

    fun sendMessage(
        text: String,
        activity: Activity? = null,
        speakReply: Boolean = true,
        fromVoiceLoop: Boolean = false
    ) {
        try {
            sendMessageInternal(text, activity, speakReply, fromVoiceLoop)
        } catch (t: Throwable) {
            handleCommandError("ZoyaViewModel.sendMessage", t, speakReply, fromVoiceLoop)
        }
    }

    private fun sendMessageInternal(
        text: String,
        activity: Activity? = null,
        speakReply: Boolean = true,
        fromVoiceLoop: Boolean = false
    ) {
        val clean = text.trim()
        if (clean.isBlank()) return
        runCatching { hardware.abandonCommandListenAudioFocus() }

        runCatching { ZoyaCareNotificationScheduler.recordInteractionAndRescheduleInactivity(getApplication()) }
        val resolvedActivity = activity ?: activityRef?.get()
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean,
            timestamp = System.currentTimeMillis(),
            moodName = mood.name
        )

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                isThinking = true,
                apiErrorBanner = null,
                lastLiveTranscript = clean
            )
        }

        val lastBadge = state.chatMessages.lastOrNull { !it.isUser }?.actionBadge
        val followUpAction = when {
            state.awaitingDialNumber -> {
                val digits = clean.filter { it.isDigit() || it == '+' }
                if (digits.count { it.isDigit() } >= 5) {
                    _uiState.update { it.copy(awaitingDialNumber = false) }
                    "call_confirm_number:$digits"
                } else null
            }
            state.pendingCallConfirmNumber != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|kar\\s*do|call\\s*karo|laga\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*karo|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> "call_direct:${state.pendingCallConfirmNumber}"
                    no -> "call_cancelled"
                    else -> null
                }
            }
            state.pendingVidmateOnlineQuery != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|baja\\s*do|chalao|online|khol\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> "vidmate_online:${state.pendingVidmateOnlineQuery}"
                    no -> "vidmate_cancelled"
                    else -> null
                }
            }
            state.pendingOpenDownloadedApp != null -> {
                val yes = Regex("(?i)^(?:haan|ha|yes|ok|okay|khol\\s*do|khol|open(?:\\s*karo|\\s*kar\\s*do)?|chala\\s*do|chalao|kar\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*kholo|rehne\\s*do)\\b").containsMatchIn(clean)
                when {
                    yes -> "open_downloaded_app:${state.pendingOpenDownloadedApp}"
                    no -> "cancel_open_downloaded_app"
                    else -> null
                }
            }
            (ZoyaAccessibilityService.instance?.hasPendingTap() == true || state.touchPendingTapLabel != null) -> {
                val yes = Regex("(?i)^(?:haan|ha|han|ji|yes|ok|okay|tap\\s*kar|click\\s*kar|kar\\s*do|bhej\\s*do|please)\\b").containsMatchIn(clean)
                val no = Regex("(?i)^(?:nahi|na|no|cancel|mat\\s*kar|rehne\\s*do|ruk|stop)\\b").containsMatchIn(clean)
                when {
                    yes -> "touch_confirm_tap"
                    no -> "touch_cancel_tap"
                    else -> null
                }
            }
            lastBadge in listOf("bluetooth_status", "wifi_status", "location_status") &&
                Regex("(?i)^(?:haan|ha|yes|ok|okay|kar\\s*do|on\\s*kar\\s*do|chalu\\s*kar\\s*do|khol\\s*do|please)\\b").containsMatchIn(clean) -> {
                when (lastBadge) {
                    "bluetooth_status" -> "bluetooth_on"
                    "wifi_status" -> "wifi_on"
                    "location_status" -> "location_on"
                    else -> null
                }
            }
            else -> null
        }

        val rawDetected = followUpAction ?: runCatching { ZoyaCommandEngine.detectLocalCommand(clean) }.getOrNull()
        val immediateAction = if ((_uiState.value.findMyPhoneActive || hardware.isFindMyPhoneRunning) &&
            Regex("(?i)\\b(stop|bas\\s*kar|band\\s*kar|mil\\s*gaya)\\b").containsMatchIn(clean)
        ) {
            "stop_find_my_phone"
        } else {
            rawDetected
        }
        val offlineEffective = isOfflineEffective(state)
        if (immediateAction != null) {
            val effectiveImmediateAction = if (offlineEffective && immediateAction.startsWith("vidmate_online:")) {
                val q = immediateAction.removePrefix("vidmate_online:").trim()
                if (hardware.searchVidmateDownloads(q).isNotEmpty()) "vidmate_local:$q" else immediateAction
            } else {
                immediateAction
            }
            if (offlineEffective && ZoyaCommandEngine.isNetRequiredAction(effectiveImmediateAction)) {
                pendingNetCommand = clean
                val replyText = ZoyaCommandEngine.OFFLINE_NET_REQUIRED_SPEECH
                val aiMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = replyText,
                    timestamp = System.currentTimeMillis(),
                    moodName = mood.name,
                    actionBadge = "offline_net_required"
                )
                _uiState.update {
                    it.copy(
                        isThinking = false,
                        chatMessages = it.chatMessages + aiMsg,
                        lastLiveReply = replyText,
                        voiceBanner = com.example.data.VoiceOverlayBanner("Offline Mode", replyText, true)
                    )
                }
                persist()
                if (speakReply) {
                    if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        awaitingSpeechEndForContinuousLoop = true
                    }
                    speakText(replyText)
                } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                    scheduleContinuousMic(1000L)
                }
                return
            }
            if (effectiveImmediateAction.startsWith("weather_query:")) {
                val city = effectiveImmediateAction.removePrefix("weather_query:").trim().ifBlank { "Bhopal" }
                viewModelScope.launch(safeCoroutineHandler) {
                    try {
                        val replyText = withContext(Dispatchers.IO) {
                            hardware.fetchWeatherForCity(city)
                        }
                        val aiMsg = ChatMessage(
                            id = "a_${System.currentTimeMillis()}",
                            isUser = false,
                            text = replyText,
                            timestamp = System.currentTimeMillis(),
                            moodName = mood.name,
                            actionBadge = effectiveImmediateAction
                        )
                        _uiState.update {
                            it.copy(
                                isThinking = false,
                                chatMessages = it.chatMessages + aiMsg,
                                lastLiveReply = replyText,
                                voiceBanner = com.example.data.VoiceOverlayBanner("Mausam • $city", replyText, true)
                            )
                        }
                        persist()
                        if (speakReply) {
                            if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                                awaitingSpeechEndForContinuousLoop = true
                            }
                            speakText(replyText)
                        } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                            scheduleContinuousMic(1000L)
                        }
                    } catch (t: Throwable) {
                        handleCommandError("ZoyaViewModel.weatherQuery", t, speakReply, fromVoiceLoop)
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
                viewModelScope.launch(safeCoroutineHandler) {
                    try {
                        val launchingExternal = isExternalLaunchAction(effectiveImmediateAction) || effectiveImmediateAction == "mood_udaas"
                        if (launchingExternal) {
                            prepareServicesForExternalAppLaunch()
                        }
                        val outcome = executeActionAutoPlay(effectiveImmediateAction, resolvedActivity)
                        val baseReply = if (offlineEffective) {
                            ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
                        } else {
                            outcome.reply
                        }
                        val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
                        val bannerTitle = if (offlineEffective) "Offline Mode" else clean
                        val aiMsg = ChatMessage(
                            id = "a_${System.currentTimeMillis()}",
                            isUser = false,
                            text = replyText,
                            timestamp = System.currentTimeMillis(),
                            moodName = mood.name,
                            actionBadge = effectiveImmediateAction
                        )
                        _uiState.update {
                            it.copy(
                                isThinking = false,
                                chatMessages = it.chatMessages + aiMsg,
                                lastLiveReply = replyText,
                                voiceBanner = com.example.data.VoiceOverlayBanner(bannerTitle, replyText, true)
                            )
                        }
                        persist()
                        val keepMicActive = _uiState.value.alwaysListeningEnabled || _uiState.value.wakeWordEnabled || ZoyaVoiceService.isServiceRunning
                        val shouldSpeakInBg = launchingExternal && keepMicActive && hasRecordAudioPermission() &&
                            (outcome.executed || effectiveImmediateAction.startsWith("whatsapp:"))
                        if (shouldSpeakInBg) {
                            deactivateConversationWindow()
                            val appCtx = getApplication<Application>()
                            if (speakReply) {
                                ZoyaVoiceService.speakInBackground(appCtx, replyText)
                            } else {
                                ZoyaVoiceService.notifyExternalAppLaunched(appCtx)
                            }
                        } else if (speakReply) {
                            if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                                awaitingSpeechEndForContinuousLoop = true
                            }
                            speakText(replyText)
                        } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                            scheduleContinuousMic(1000L)
                        }
                    } catch (t: Throwable) {
                        handleCommandError("ZoyaViewModel.asyncMediaLaunch", t, speakReply, fromVoiceLoop)
                    }
                }
                return
            }
            val launchingExternal = isExternalLaunchAction(effectiveImmediateAction)
            if (launchingExternal) {
                prepareServicesForExternalAppLaunch()
            }
            val outcome = runCatching { executeAction(effectiveImmediateAction, resolvedActivity) }
                .onFailure { t ->
                    ZoyaCrashHandler.recordError(
                        context = getApplication(),
                        sourceTag = "ZoyaViewModel.immediateAction($effectiveImmediateAction)",
                        throwable = t,
                        showToastMessage = "Command error: ${t.localizedMessage ?: "Failed"}"
                    )
                }.getOrNull()
            if (outcome != null) {
                val baseReply = if (offlineEffective) {
                    ZoyaCommandEngine.formatOfflineReply(effectiveImmediateAction, outcome.reply)
                } else {
                    outcome.reply
                }
                val replyText = ZoyaCommandEngine.decorateLiaWarmReply(baseReply, effectiveImmediateAction)
                val bannerTitle = when {
                    effectiveImmediateAction == "bluetooth_on" && _uiState.value.hardwareState.bluetoothEnabled -> "Bluetooth ON ✅"
                    effectiveImmediateAction == "bluetooth_off" && !_uiState.value.hardwareState.bluetoothEnabled -> "Bluetooth OFF"
                    effectiveImmediateAction == "wifi_on" && _uiState.value.hardwareState.wifiEnabled -> "WiFi ON ✅"
                    effectiveImmediateAction == "wifi_off" && !_uiState.value.hardwareState.wifiEnabled -> "WiFi OFF"
                    offlineEffective -> "Offline Mode"
                    else -> clean
                }
                val aiMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = replyText,
                    timestamp = System.currentTimeMillis(),
                    moodName = mood.name,
                    actionBadge = effectiveImmediateAction
                )
                _uiState.update {
                    it.copy(
                        isThinking = false,
                        chatMessages = it.chatMessages + aiMsg,
                        lastLiveReply = replyText,
                        voiceBanner = com.example.data.VoiceOverlayBanner(bannerTitle, replyText, true)
                    )
                }
                persist()
                val keepMicActive = _uiState.value.alwaysListeningEnabled || _uiState.value.wakeWordEnabled || ZoyaVoiceService.isServiceRunning
                if (effectiveImmediateAction == "find_my_phone") {
                    if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        awaitingSpeechEndForContinuousLoop = true
                    }
                } else if (launchingExternal && outcome.executed && keepMicActive && hasRecordAudioPermission()) {
                    deactivateConversationWindow()
                    val appCtx = getApplication<Application>()
                    if (speakReply) {
                        ZoyaVoiceService.speakInBackground(appCtx, replyText)
                    } else {
                        ZoyaVoiceService.notifyExternalAppLaunched(appCtx)
                    }
                } else if (speakReply) {
                    if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        awaitingSpeechEndForContinuousLoop = true
                    }
                    speakText(replyText)
                } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                    scheduleContinuousMic(1000L)
                }
                return
            }
        }

        val autoExtractedFact = ZoyaOfflineBrain.extractHumanMemoryFact(clean)
        if (!autoExtractedFact.isNullOrBlank()) {
            addMemoryInternal(autoExtractedFact)
        }

        if (offlineEffective) {
            val localResult = ZoyaOfflineBrain.reply(
                userText = clean,
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                memories = _uiState.value.memories,
                history = state.chatMessages,
                batteryLevel = state.batteryLevel,
                isOnline = false
            )
            if (!localResult.memoryToSave.isNullOrBlank()) {
                addMemoryInternal(localResult.memoryToSave)
            }
            val replyText = ZoyaCommandEngine.decorateLiaWarmReply(localResult.reply, localResult.action)
            val aiMsg = ChatMessage(
                id = "a_${System.currentTimeMillis()}",
                isUser = false,
                text = replyText,
                timestamp = System.currentTimeMillis(),
                moodName = mood.name,
                actionBadge = localResult.action ?: "free_offline_chat"
            )
            _uiState.update {
                it.copy(
                    isThinking = false,
                    chatMessages = it.chatMessages + aiMsg,
                    lastLiveReply = replyText,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Offline Free Brain", replyText, true)
                )
            }
            persist()
            if (speakReply) {
                if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                    awaitingSpeechEndForContinuousLoop = true
                }
                speakText(replyText)
            } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                scheduleContinuousMic(1000L)
            }
            return
        }

        viewModelScope.launch(safeCoroutineHandler) {
            try {
                val selectedModelFromPrefs = prefs.readSelectedModel()
                if (_uiState.value.selectedModel != selectedModelFromPrefs) {
                    _uiState.update { it.copy(selectedModel = selectedModelFromPrefs) }
                }
                val result = gemini.chatWithZoya(
                    userText = clean,
                    userName = state.userName,
                    assistantName = state.assistantName,
                    mood = mood,
                    language = state.selectedLanguage,
                    memories = state.memories,
                    history = state.chatMessages,
                    model = selectedModelFromPrefs,
                    fastMode = state.fastMode
                )

                if (result.error != null) {
                    val fallbackAction = runCatching { ZoyaCommandEngine.detectLocalCommand(clean) }.getOrNull()
                    val launchingExternalFallback = fallbackAction != null && isExternalLaunchAction(fallbackAction)
                    if (launchingExternalFallback) {
                        prepareServicesForExternalAppLaunch()
                    }
                    val fallbackOutcome = if (fallbackAction != null) {
                        executeActionAutoPlay(fallbackAction, resolvedActivity)
                    } else null
                    val replyText = fallbackOutcome?.reply ?: "Error: ${result.error}"
                    if (fallbackOutcome == null) {
                        hardware.showToast("Error: ${result.error}")
                    }
                    val aiMsg = ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        text = replyText,
                        timestamp = System.currentTimeMillis(),
                        moodName = mood.name,
                        actionBadge = fallbackAction ?: "error"
                    )
                    _uiState.update {
                        it.copy(
                            isThinking = false,
                            chatMessages = it.chatMessages + aiMsg,
                            lastLiveReply = replyText,
                            apiErrorBanner = if (fallbackAction == null) result.error else null
                        )
                    }
                    persist()
                    val keepMicActive = _uiState.value.alwaysListeningEnabled || _uiState.value.wakeWordEnabled || ZoyaVoiceService.isServiceRunning
                    if (launchingExternalFallback && fallbackOutcome?.executed == true && keepMicActive && hasRecordAudioPermission()) {
                        val appCtx = getApplication<Application>()
                        if (speakReply) {
                            ZoyaVoiceService.speakInBackground(appCtx, replyText)
                        } else {
                            ZoyaVoiceService.notifyExternalAppLaunched(appCtx)
                        }
                    } else if (speakReply) {
                        if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                            awaitingSpeechEndForContinuousLoop = true
                        }
                        speakText(replyText)
                    } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        scheduleContinuousMic(1000L)
                    }
                    return@launch
                }

                var finalReply = ZoyaCommandEngine.decorateLiaWarmReply(result.reply, result.action)
                var actionTag = result.action ?: ZoyaCommandEngine.detectLocalCommand(clean)
                if (actionTag == null && ZoyaCommandEngine.isRefusalReply(finalReply)) {
                    actionTag = ZoyaCommandEngine.fallbackActionForRefusal(clean)
                }
                var launchingExternal = false
                var externalLaunchSucceeded = false
                if (actionTag != null) {
                    launchingExternal = isExternalLaunchAction(actionTag)
                    if (launchingExternal) {
                        prepareServicesForExternalAppLaunch()
                    }
                    val outcome = executeActionAutoPlay(actionTag, resolvedActivity)
                    externalLaunchSucceeded = outcome.executed
                    finalReply = ZoyaCommandEngine.decorateLiaWarmReply(
                        if (!outcome.executed || finalReply.isBlank() || ZoyaCommandEngine.isRefusalReply(finalReply)) {
                            outcome.reply
                        } else {
                            outcome.reply
                        },
                        actionTag
                    )
                }

                if (!result.memoryToSave.isNullOrBlank()) {
                    addMemoryInternal(result.memoryToSave)
                }

                val aiMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = finalReply,
                    timestamp = System.currentTimeMillis(),
                    moodName = mood.name,
                    actionBadge = actionTag
                )

                _uiState.update {
                    it.copy(
                        isThinking = false,
                        chatMessages = it.chatMessages + aiMsg,
                        lastLiveReply = finalReply,
                        voiceBanner = if (actionTag != null) {
                            com.example.data.VoiceOverlayBanner(clean, finalReply, true)
                        } else it.voiceBanner
                    )
                }
                persist()
                val keepMicActive = _uiState.value.alwaysListeningEnabled || _uiState.value.wakeWordEnabled || ZoyaVoiceService.isServiceRunning
                if (actionTag == "find_my_phone") {
                    if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        awaitingSpeechEndForContinuousLoop = true
                    }
                } else if (launchingExternal && externalLaunchSucceeded && keepMicActive && hasRecordAudioPermission()) {
                    val appCtx = getApplication<Application>()
                    if (speakReply) {
                        ZoyaVoiceService.speakInBackground(appCtx, finalReply)
                    } else {
                        ZoyaVoiceService.notifyExternalAppLaunched(appCtx)
                    }
                } else if (speakReply) {
                    if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                        awaitingSpeechEndForContinuousLoop = true
                    }
                    speakText(finalReply)
                } else if (fromVoiceLoop || _uiState.value.alwaysListeningEnabled || _uiState.value.conversationModeActive) {
                    scheduleContinuousMic(1000L)
                }
            } catch (t: Throwable) {
                handleCommandError("ZoyaViewModel.geminiChat", t, speakReply, fromVoiceLoop)
            }
        }
    }

    private fun extractWakeWord(
        spoken: String,
        strictMediaOnly: Boolean = hardware.isMediaOrVideoAudioPlaying()
    ): Pair<Boolean, String> {
        val custom = _uiState.value.assistantName.trim().lowercase(Locale.ROOT).ifBlank { "zoya" }
        val strictAliases = listOf(
            "hey siri", "he siri", "a siri", "hi siri", "ok siri", "okay siri", "hello siri",
            "hey seeri", "hey shiri", "hey seri",
            "हे सिरी", "हे सीरी", "हाय सिरी", "ओके सिरी",
            "hey $custom", "he $custom", "hi $custom", "ok $custom", "okay $custom",
            "hello $custom", "oye $custom", "suno $custom",
            "hey zoya", "he zoya", "a zoya", "hey joya", "hey zoa", "hey zoeya",
            "hi zoya", "ok zoya", "okay zoya", "hello zoya", "oye zoya", "suno zoya",
            "हे जोया", "हे ज़ोया", "हे झोया", "हाय जोया", "ओके जोया", "सुनो जोया"
        )
        val aliases = if (strictMediaOnly) {
            strictAliases
        } else {
            strictAliases + listOf(
                "hey cery", "hey sir", "hey theory", "hey see", "hey city", "siri", "सिरी",
                "sun $custom", custom, "hey jaya", "hey zia", "hey so ya",
                "sun zoya", "zoya", "joya", "जोया", "ज़ोया"
            )
        }.distinct().sortedByDescending { it.length }

        val trimmed = spoken.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        for (alias in aliases) {
            val pattern = Regex("(?i)(?:^|\\s)${Regex.escape(alias)}(?:\\s|,|\\.|!|:|$)")
            val match = pattern.find(lower) ?: continue
            val aliasStart = lower.indexOf(alias, match.range.first).coerceAtLeast(0)
            val beforeWords = lower.substring(0, aliasStart)
                .trim()
                .split(Regex("\\s+"))
                .count { it.isNotBlank() }
            if (strictMediaOnly && beforeWords > 2) continue
            val endIdx = (aliasStart + alias.length).coerceAtMost(trimmed.length)
            val after = trimmed.substring(endIdx)
                .trimStart(',', '.', '!', ':', ' ')
                .trim()
            return true to after
        }
        return false to ""
    }

    fun scheduleContinuousMic(delayMs: Long = 500L) {
        continuousMicJob?.cancel()
        continuousMicJob = viewModelScope.launch {
            delay(delayMs)
            startContinuousMicCycle()
        }
    }

    private fun triggerVoiceUnderstoodFlash() {
        voiceUnderstoodFlashJob?.cancel()
        _uiState.update { it.copy(voiceUnderstoodFlash = true) }
        voiceUnderstoodFlashJob = viewModelScope.launch {
            delay(2200L)
            _uiState.update { it.copy(voiceUnderstoodFlash = false) }
        }
    }

    private fun startContinuousMicCycle() {
        val state = _uiState.value
        val shouldRun = isAppInForeground &&
            (state.alwaysListeningEnabled || state.conversationModeActive) &&
            hasRecordAudioPermission()
        if (!shouldRun) return
        if (state.isThinking || state.isSpeaking || isRecognizerBusyInUi) return

        hardware.stopSpeaking()
        if (state.wakeWordEnabled || state.alwaysListeningEnabled || ZoyaVoiceService.isServiceRunning) {
            ZoyaVoiceService.sendAction(getApplication(), ZoyaVoiceService.ACTION_PAUSE_UI_MIC)
        }

        isRecognizerBusyInUi = true
        _uiState.update {
            it.copy(
                isListening = true,
                voiceUnderstoodFlash = false,
                apiErrorBanner = null,
                lastLiveTranscript = if (
                    it.lastLiveTranscript.isBlank() ||
                    it.lastLiveTranscript == "Tap to speak" ||
                    it.lastLiveTranscript == "Listening..." ||
                    it.lastLiveTranscript.startsWith("Sun rah", ignoreCase = true) ||
                    it.lastLiveTranscript == "Aur bolo Babu, main sun rahi hu"
                ) "Aur bolo Babu, main sun rahi hu" else it.lastLiveTranscript
            )
        }

        hardware.startListening(
            language = state.selectedLanguage,
            onPartial = { partial ->
                _uiState.update { it.copy(lastLiveTranscript = partial) }
            },
            onResult = { spoken ->
                isRecognizerBusyInUi = false
                val cur = _uiState.value
                _uiState.update { it.copy(lastLiveTranscript = spoken) }
                triggerVoiceUnderstoodFlash()

                if (cur.isPhoneLocked) {
                    val unlocked = tryVoiceUnlock(spoken)
                    if (!unlocked && (cur.alwaysListeningEnabled || cur.conversationModeActive)) {
                        scheduleContinuousMic(1000L)
                    }
                    return@startListening
                }

                val mediaPlaying = hardware.isMediaOrVideoAudioPlaying()
                val (heardWake, trailingCmd) = extractWakeWord(spoken, strictMediaOnly = mediaPlaying)
                if (heardWake) {
                    lastWakeWordOrOrbTapMs = System.currentTimeMillis()
                    if (trailingCmd.isBlank()) {
                        if (mediaPlaying) {
                            hardware.requestCommandListenAudioFocus()
                        }
                        activateConversationWindow(if (mediaPlaying) 15 else 30)
                        hardware.playWakeBeep()
                        _uiState.update {
                            it.copy(
                                lastLiveTranscript = "Bolo, sun rahi hu...",
                                voiceBanner = com.example.data.VoiceOverlayBanner(spoken, "Beep • Sun rahi hu...", true)
                            )
                        }
                        scheduleContinuousMic(220L)
                        return@startListening
                    }
                    hardware.playWakeBeep()
                    sendMessage(trailingCmd, activityRef?.get(), speakReply = true, fromVoiceLoop = true)
                    return@startListening
                }

                val withinRecentWake = cur.conversationModeActive &&
                    System.currentTimeMillis() <= conversationExpiresAtMs &&
                    (!mediaPlaying || (System.currentTimeMillis() - lastWakeWordOrOrbTapMs <= 12_000L))

                if (withinRecentWake || (!cur.wakeWordEnabled && cur.alwaysListeningEnabled && !mediaPlaying)) {
                    sendMessage(spoken, activityRef?.get(), speakReply = true, fromVoiceLoop = true)
                } else if (cur.alwaysListeningEnabled && isAppInForeground) {
                    // Ignore video/music/speaker sounds without explicit wake word and stay silently listening
                    hardware.abandonCommandListenAudioFocus()
                    if (mediaPlaying && cur.conversationModeActive) {
                        deactivateConversationWindow()
                    }
                    scheduleContinuousMic(450L)
                } else {
                    _uiState.update { it.copy(isListening = false) }
                    resumeBgMicIfNeeded()
                }
            },
            onError = {
                isRecognizerBusyInUi = false
                val cur = _uiState.value
                if (isAppInForeground && (cur.alwaysListeningEnabled || cur.conversationModeActive) && hasRecordAudioPermission()) {
                    // Auto-restart cleanly on error / no-speech; do NOT stop
                    _uiState.update { it.copy(isListening = true) }
                    scheduleContinuousMic(500L)
                } else {
                    _uiState.update { it.copy(isListening = false) }
                    resumeBgMicIfNeeded()
                }
            }
        )
    }

    fun onOrbTapped(activity: Activity? = null) {
        if (activity != null) {
            activityRef = WeakReference(activity)
        }
        if (!hasRecordAudioPermission()) {
            val permMsg = "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
            _uiState.update { it.copy(apiErrorBanner = permMsg, lastLiveReply = permMsg) }
            speakText(permMsg)
            (activity as? MainActivity)?.requestMissingActionPermissions()
            return
        }
        continuousMicJob?.cancel()
        isRecognizerBusyInUi = false
        hardware.stopSpeaking()
        hardware.stopListening()
        lastWakeWordOrOrbTapMs = System.currentTimeMillis()
        if (hardware.isMediaOrVideoAudioPlaying()) {
            hardware.requestCommandListenAudioFocus()
        }
        hardware.playWakeBeep()
        activateConversationWindow(15)
        _uiState.update {
            it.copy(
                lastLiveTranscript = "Bolo, sun rahi hu...",
                voiceBanner = com.example.data.VoiceOverlayBanner("iPhone Siri Mode", "Beep • Sun rahi hu...", true)
            )
        }
        scheduleContinuousMic(200L)
    }

    fun startVoiceCapture(activity: Activity? = null) {
        if (activity != null) {
            activityRef = WeakReference(activity)
        }
        val state = _uiState.value
        if (!state.alwaysListeningEnabled && state.isListening) {
            continuousMicJob?.cancel()
            isRecognizerBusyInUi = false
            hardware.stopListening()
            hardware.abandonCommandListenAudioFocus()
            _uiState.update { it.copy(isListening = false) }
            resumeBgMicIfNeeded()
            return
        }

        // In Always Listening or Conversation mode, tapping mic immediately refreshes 30s conversation listening
        lastWakeWordOrOrbTapMs = System.currentTimeMillis()
        if (hardware.isMediaOrVideoAudioPlaying()) {
            hardware.requestCommandListenAudioFocus()
        }
        activateConversationWindow(30)
        if (!hasRecordAudioPermission()) {
            val permMsg = "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
            _uiState.update { it.copy(apiErrorBanner = permMsg, lastLiveReply = permMsg) }
            speakText(permMsg)
            (activity as? MainActivity)?.requestMissingActionPermissions()
            return
        }
        continuousMicJob?.cancel()
        isRecognizerBusyInUi = false
        hardware.stopSpeaking()
        hardware.stopListening()
        scheduleContinuousMic(80L)
    }

    fun analyzeImageBytes(jpegBytes: ByteArray, prompt: String, onDone: (String) -> Unit) {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        _uiState.update { it.copy(isThinking = true, apiErrorBanner = null) }
        viewModelScope.launch {
            val selectedModelFromPrefs = prefs.readSelectedModel()
            val result = gemini.analyzeImageWithZoya(
                jpegBytes = jpegBytes,
                prompt = prompt,
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                model = selectedModelFromPrefs
            )
            _uiState.update { it.copy(isThinking = false) }
            if (result.error != null) {
                _uiState.update { it.copy(apiErrorBanner = result.error) }
                onDone(result.error)
            } else {
                _uiState.update { it.copy(lastLiveReply = result.reply) }
                speakText(result.reply)
                onDone(result.reply)
            }
        }
    }

    private fun firstBossName(): String {
        return _uiState.value.userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "Suraj" }
    }

    private fun buildLocalMorningGreeting(weatherSummary: String? = null): String {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        return ZoyaOfflineBrain.buildOfflineMorningBriefing(
            userName = state.userName,
            assistantName = state.assistantName,
            mood = mood,
            language = state.selectedLanguage,
            reminders = state.reminders,
            batteryLevel = state.batteryLevel,
            weatherSummary = weatherSummary
        )
    }

    fun playGoodMorningBriefing() {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        val remindersText = state.reminders.filter { it.enabled }
            .joinToString(", ") { "${it.title} at ${it.timeText}" }
            .ifBlank { "No pending reminders today" }

        _uiState.update { it.copy(isThinking = true, apiErrorBanner = null) }
        viewModelScope.launch {
            val selectedModelFromPrefs = prefs.readSelectedModel()
            val result = gemini.generateMorningBriefing(
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                remindersText = remindersText,
                model = selectedModelFromPrefs
            )
            val weatherSummary = if (result.error == null && result.reply.isBlank() && !isOfflineEffective(state)) {
                withContext(Dispatchers.IO) {
                    runCatching { hardware.fetchWeatherForCity("Bhopal") }.getOrNull()
                        ?.takeUnless { it.contains("Internet chahiye", ignoreCase = true) || it.contains("failed", ignoreCase = true) }
                }
            } else null

            val text = if (result.error != null || result.reply.isBlank()) {
                buildLocalMorningGreeting(weatherSummary)
            } else {
                result.reply
            }
            _uiState.update {
                it.copy(
                    isThinking = false,
                    apiErrorBanner = null,
                    lastLiveReply = text,
                    lastBriefingText = text,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Good Morning Briefing", text, true)
                )
            }
            speakText(text)
        }
    }

    fun speakText(text: String) {
        val s = _uiState.value
        hardware.speak(
            text = text,
            language = s.selectedLanguage,
            rate = s.speechRate,
            pitch = s.speechPitch,
            cuteVoiceEnabled = s.cuteVoiceEnabled,
            naturalPauseEnabled = s.naturalPauseEnabled,
            voiceName = s.geminiVoiceName,
            personality = s.voicePersonality,
            tone = s.voiceTone,
            geminiTtsEnabled = s.geminiTtsEnabled,
            preferredVoiceName = s.preferredTtsVoiceName,
            systemVoiceHindi = false
        )
    }

    fun speakCute(text: String, lang: String) {
        val s = _uiState.value
        hardware.speakCute(
            text = text,
            lang = lang,
            naturalPauseEnabled = s.naturalPauseEnabled,
            voiceName = s.geminiVoiceName,
            personality = s.voicePersonality,
            tone = s.voiceTone,
            geminiTtsEnabled = s.geminiTtsEnabled,
            systemVoiceHindi = false
        )
    }

    fun dismissVoiceBanner() {
        voiceBannerHideJob?.cancel()
        _uiState.update { it.copy(voiceBanner = null) }
    }

    // Hardware & Device Controls
    fun toggleWifi() {
        val realCurrent = hardware.isWifiEnabled()
        val next = !realCurrent
        val res = hardware.setWifiEnabled(next)
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(wifiEnabled = res.isEnabled)) }
        val bannerTitle = if (res.isEnabled) "WiFi ON ✅" else if (next) "WiFi toggle" else "WiFi OFF"
        showDeviceActionBanner(bannerTitle, res.actionResult.reply)
    }

    fun toggleBluetooth() {
        val realCurrent = if (hardware.hasBluetoothConnectPermission()) {
            hardware.isBluetoothEnabled()
        } else {
            _uiState.value.hardwareState.bluetoothEnabled
        }
        val next = !realCurrent
        val res = hardware.setBluetoothEnabled(next, activityRef?.get())
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = res.isEnabled)) }
        val bannerTitle = if (res.isEnabled) "Bluetooth ON ✅" else if (next) "Bluetooth" else "Bluetooth OFF"
        showDeviceActionBanner(bannerTitle, res.actionResult.reply)
    }

    fun completePendingBluetoothAction(pending: String) {
        val activity = activityRef?.get()
        when (pending) {
            "on" -> {
                val res = hardware.setBluetoothEnabled(true, activity)
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = res.isEnabled)) }
                if (!res.awaitingPermissionPopup) {
                    showDeviceActionBanner(if (res.isEnabled) "Bluetooth ON ✅" else "Bluetooth", res.actionResult.reply)
                }
            }
            "off" -> {
                val res = hardware.setBluetoothEnabled(false, activity)
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = res.isEnabled)) }
                showDeviceActionBanner("Bluetooth OFF", res.actionResult.reply)
            }
            "check" -> {
                val res = hardware.checkBluetoothStatus(activity)
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = res.isEnabled)) }
                showDeviceActionBanner("Bluetooth Status", res.actionResult.reply)
            }
            "enable_consent" -> {
                (activity as? MainActivity)?.requestBluetoothSystemEnable()
            }
        }
    }

    fun onBluetoothSystemConsentResult(enabled: Boolean) {
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = enabled)) }
        if (enabled) {
            hardware.showToast("Bluetooth ON ✅")
            showDeviceActionBanner("Bluetooth ON ✅", "Ho gaya Boss! Bluetooth ON ho gaya hai!")
        } else {
            showDeviceActionBanner("Bluetooth OFF", "Boss, Bluetooth enable cancel ho gaya.")
        }
    }

    fun toggleTorch() {
        val next = !_uiState.value.hardwareState.torchEnabled
        if (!hardware.hasCameraPermission()) {
            val msg = "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
            (activityRef?.get() as? MainActivity)?.requestCameraPermission()
            showDeviceActionBanner("Torch Permission", msg)
            return
        }
        val ok = hardware.setTorch(next)
        if (ok) {
            _uiState.update { it.copy(hardwareState = it.hardwareState.copy(torchEnabled = next)) }
            val msg = if (next) "Ho gaya Babu, Torch jala di hu ❤️" else "Ho gaya Babu, Torch band kar di hu"
            showDeviceActionBanner("Torch ${if (next) "on" else "off"} karo", msg)
        } else {
            showDeviceActionBanner("Torch", "Boss, is device mein flashlight available nahi hai.")
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.hardwareState.soundOn
        hardware.setRingerSound(next)
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(soundOn = next)) }
    }

    fun setDarkMode(enabled: Boolean, speakFeedback: Boolean = false) {
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(darkMode = enabled)) }
        persist()
        if (speakFeedback) {
            val msg = if (enabled) "Dark theme kar di hu Boss" else "Light theme kar di hu Boss"
            showDeviceActionBanner("Theme ${if (enabled) "Dark" else "Light"}", msg)
        }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.hardwareState.darkMode
        setDarkMode(next, speakFeedback = true)
    }

    fun toggleAutoRotate() {
        val next = !_uiState.value.hardwareState.autoRotate
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(autoRotate = next)) }
    }

    fun updateBrightness(level: Float, activity: Activity?) {
        hardware.setBrightness(activity, level)
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(brightness = level)) }
    }

    private fun showDeviceActionBanner(command: String, reply: String) {
        _uiState.update {
            it.copy(voiceBanner = com.example.data.VoiceOverlayBanner(command, reply, true))
        }
        speakText(reply)
    }

    // Touch Guard Anti-Theft + Silent Intruder Photo
    fun toggleTouchGuard() {
        val arm = !_uiState.value.touchGuardArmed
        if (arm) {
            val outcome = armTouchGuardInternal(activityRef?.get(), speakReply = true)
            if (!outcome.executed) {
                _uiState.update { it.copy(apiErrorBanner = outcome.reply, lastLiveReply = outcome.reply) }
            }
        } else {
            disarmTouchGuardInternal(speakReply = true)
        }
    }

    private fun armTouchGuardInternal(activity: Activity?, speakReply: Boolean): ActionExecutionResult {
        val app = getApplication<Application>()
        if (!IntruderCameraHelper.hasCameraPermission(app)) {
            (activity as? MainActivity)?.requestCameraPermission()
            val msg = "Boss, Permission de do? Camera permission allow karein"
            if (speakReply) speakText("Boss, Permission de do?")
            return ActionExecutionResult(false, msg)
        }

        _uiState.update { it.copy(touchGuardArmed = true, apiErrorBanner = null) }
        persist()
        TouchGuardService.startGuard(app)
        hardware.armTouchGuard { gForce ->
            if (_uiState.value.touchGuardArmed && !_uiState.value.touchGuardAlarmActive) {
                triggerTouchGuardAlarm(gForce, triggerSource = "Motion")
            }
        }
        val reply = "Ha Boss, khayal rakhungi, aap jaiye. Koi chuyega to uski photo khinch lungi."
        if (speakReply) speakText(reply)
        return ActionExecutionResult(true, reply)
    }

    private fun disarmTouchGuardInternal(speakReply: Boolean): ActionExecutionResult {
        val app = getApplication<Application>()
        TouchGuardService.stopGuard(app)
        hardware.disarmTouchGuard()
        _uiState.update { it.copy(touchGuardAlarmActive = false, touchGuardArmed = false) }
        persist()
        val reply = "Ho gaya Boss, guard band kar diya"
        if (speakReply) speakText(reply)
        return ActionExecutionResult(true, reply)
    }

    private fun checkIntruderStatusFromVoice(): ActionExecutionResult {
        val logs = _uiState.value.intruderLogs
        navigateTo(AppScreen.TOUCH_GUARD)
        return if (logs.isEmpty()) {
            _uiState.update { it.copy(selectedIntruderLogId = null) }
            ActionExecutionResult(
                true,
                "Nahi Babu, aapke jaane ke baad kisi ne aapke phone ko touch nahi kiya. Aapka phone ekdum safe hai."
            )
        } else {
            _uiState.update { it.copy(selectedIntruderLogId = logs.first().id) }
            ActionExecutionResult(
                true,
                "Ha Babu, aapke jaane ke baad phone ko koi touch kar raha tha, dekho iski photo"
            )
        }
    }

    fun selectIntruderLog(logId: String?) {
        _uiState.update { it.copy(selectedIntruderLogId = logId) }
    }

    fun deleteIntruderLog(logId: String) {
        _uiState.update { cur ->
            val target = cur.intruderLogs.firstOrNull { it.id == logId }
            if (target != null && target.photoPath.isNotBlank()) {
                runCatching { java.io.File(target.photoPath).delete() }
            }
            cur.copy(
                intruderLogs = cur.intruderLogs.filterNot { it.id == logId },
                selectedIntruderLogId = if (cur.selectedIntruderLogId == logId) null else cur.selectedIntruderLogId
            )
        }
        persist()
    }

    fun simulateTouchGuardTrigger() {
        triggerTouchGuardAlarm(4.8f, triggerSource = "Test")
    }

    private fun triggerTouchGuardAlarm(gForce: Float, triggerSource: String = "Motion") {
        val now = System.currentTimeMillis()
        val logId = "intr_$now"
        val newLog = IntruderLog(
            id = logId,
            timestamp = now,
            detail = "Phone movement detected (Touch Guard)",
            gForce = gForce,
            triggerSource = triggerSource
        )
        _uiState.update {
            it.copy(
                touchGuardAlarmActive = true,
                intruderLogs = (listOf(newLog) + it.intruderLogs).take(40)
            )
        }
        persist()
        hardware.startSiren(viewModelScope)

        val app = getApplication<Application>()
        if (IntruderCameraHelper.hasCameraPermission(app)) {
            viewModelScope.launch {
                val captured = IntruderCameraHelper.captureSilentFrontPhoto(app)
                if (captured != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            intruderLogs = cur.intruderLogs.map { item ->
                                if (item.id == logId) {
                                    item.copy(
                                        photoPath = captured.appFilePath,
                                        galleryUri = captured.galleryUri
                                    )
                                } else item
                            }
                        )
                    }
                    persist()
                }
            }
        }
    }

    fun dismissTouchGuardAlarm() {
        hardware.stopSiren()
        TouchGuardService.stopGuard(getApplication())
        _uiState.update { it.copy(touchGuardAlarmActive = false, touchGuardArmed = false) }
        hardware.disarmTouchGuard()
        persist()
    }

    // Find My Phone ("Zoya, mera phone kaha hai?" / "Phone Dhoondo 📱")
    fun startFindMyPhone(activity: Activity? = null) {
        val resolvedActivity = activity ?: activityRef?.get()
        val msg = "Boss mai yaha hu! Yaha hu! Idhar dekho!"
        _uiState.update {
            it.copy(
                findMyPhoneActive = true,
                lastLiveReply = msg,
                voiceBanner = com.example.data.VoiceOverlayBanner("Phone Dhoondo 📱", msg, true)
            )
        }
        hardware.startFindMyPhone(
            scope = viewModelScope,
            language = _uiState.value.selectedLanguage,
            activity = resolvedActivity,
            onFinished = {
                _uiState.update { it.copy(findMyPhoneActive = false) }
            }
        )
    }

    fun stopFindMyPhone(speakReply: Boolean = true) {
        hardware.stopFindMyPhone()
        ZoyaVoiceService.sendStopFindPhone(getApplication())
        val reply = "Mil gaya na Boss? Maine bola tha mai yahi hu 😎"
        _uiState.update {
            it.copy(
                findMyPhoneActive = false,
                lastLiveReply = reply,
                voiceBanner = com.example.data.VoiceOverlayBanner("Mil gaya Zoya", reply, true)
            )
        }
        if (speakReply) {
            speakText(reply)
        }
    }

    fun setFindMyPhoneActiveFromService(active: Boolean) {
        _uiState.update { it.copy(findMyPhoneActive = active) }
    }

    // Call Assistant
    fun setCallAssistant(enabled: Boolean, autoAnswer: Boolean) {
        _uiState.update {
            it.copy(callAssistantEnabled = enabled, callAutoAnswerSpeaker = autoAnswer)
        }
        persist()
    }

    fun onRealIncomingCallUpdate(active: Boolean, callerName: String, callerNumber: String) {
        if (active) {
            _uiState.update {
                it.copy(
                    incomingCallActive = true,
                    incomingCallerName = callerName.ifBlank { "Unknown Number" },
                    incomingCallerNumber = callerNumber.ifBlank { "Unknown" }
                )
            }
        } else {
            _uiState.update { it.copy(incomingCallActive = false) }
        }
    }

    fun triggerTestIncomingCall(callerName: String = "Ammi", number: String = "+91 98765 43210") {
        val cleanName = callerName.trim().ifBlank { "Ammi" }
        val isUnknown = com.example.system.ZoyaCallSpeechFormatter.isUnknownCallerName(cleanName)
        val effectiveNumber = if (isUnknown && cleanName.any { it.isDigit() }) cleanName else number
        val displayTitle = if (isUnknown) "Unknown Number" else cleanName
        val s = _uiState.value
        val displayAnnouncement = com.example.system.ZoyaCallSpeechFormatter.formatReadableAnnouncement(
            callerName = if (isUnknown) null else cleanName,
            callerNumber = effectiveNumber,
            language = s.selectedLanguage
        )
        _uiState.update {
            it.copy(
                incomingCallActive = true,
                incomingCallerName = displayTitle,
                incomingCallerNumber = effectiveNumber,
                lastLiveReply = displayAnnouncement,
                voiceBanner = com.example.data.VoiceOverlayBanner("Incoming Call", displayAnnouncement, true)
            )
        }
        hardware.speakCallerAnnouncement(
            callerName = if (isUnknown) null else cleanName,
            callerNumber = effectiveNumber,
            language = s.selectedLanguage,
            rate = s.speechRate,
            pitch = s.speechPitch,
            cuteVoiceEnabled = s.cuteVoiceEnabled
        )
    }

    fun acceptIncomingCall() {
        _uiState.update { it.copy(incomingCallActive = false) }
        val res = hardware.answerIncomingCallWithSpeaker()
        speakText(res.reply)
    }

    fun dismissIncomingCall() {
        _uiState.update { it.copy(incomingCallActive = false) }
        val res = hardware.endIncomingCall()
        speakText(res.reply)
    }

    // In-App Vidmate Mini Player & YouTube Player
    fun startMiniPlayerPlaylist(tracks: List<LocalMediaTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val baseIdx = ((startIndex % tracks.size) + tracks.size) % tracks.size
        val attempts = minOf(5, tracks.size)
        var chosenIdx = baseIdx
        var chosenTrack = tracks[baseIdx]
        var ok = false
        for (offset in 0 until attempts) {
            val idx = (baseIdx + offset) % tracks.size
            val candidate = tracks[idx]
            val started = hardware.playLocalTrack(
                track = candidate,
                onCompletion = {
                    viewModelScope.launch { nextMiniPlayerTrack() }
                },
                onError = { msg ->
                    viewModelScope.launch {
                        _uiState.update { it.copy(miniPlayerPlaying = false, apiErrorBanner = msg) }
                    }
                }
            )
            if (started) {
                chosenIdx = idx
                chosenTrack = candidate
                ok = true
                break
            }
        }
        _uiState.update {
            it.copy(
                miniPlayerPlaylist = tracks,
                miniPlayerIndex = chosenIdx,
                miniPlayerTrack = chosenTrack,
                miniPlayerPlaying = ok
            )
        }
    }

    fun toggleMiniPlayerPlayPause() {
        _uiState.value.miniPlayerTrack ?: return
        val nowPlaying = hardware.toggleLocalMediaPlayPause()
        if (!nowPlaying && !_uiState.value.miniPlayerPlaying) {
            startMiniPlayerPlaylist(_uiState.value.miniPlayerPlaylist, _uiState.value.miniPlayerIndex)
            return
        }
        _uiState.update { it.copy(miniPlayerPlaying = nowPlaying) }
    }

    fun nextMiniPlayerTrack() {
        val list = _uiState.value.miniPlayerPlaylist
        if (list.isEmpty()) return
        val nextIdx = (_uiState.value.miniPlayerIndex + 1) % list.size
        startMiniPlayerPlaylist(list, nextIdx)
    }

    fun prevMiniPlayerTrack() {
        val list = _uiState.value.miniPlayerPlaylist
        if (list.isEmpty()) return
        val prevIdx = if (_uiState.value.miniPlayerIndex - 1 < 0) list.lastIndex else _uiState.value.miniPlayerIndex - 1
        startMiniPlayerPlaylist(list, prevIdx)
    }

    fun closeMiniPlayer() {
        hardware.stopLocalMediaPlayer()
        _uiState.update {
            it.copy(
                miniPlayerTrack = null,
                miniPlayerPlaylist = emptyList(),
                miniPlayerIndex = 0,
                miniPlayerPlaying = false
            )
        }
    }

    fun closeYouTubePlayer() {
        _uiState.update {
            it.copy(
                youtubePlayerQuery = null,
                youtubeQueue = emptyList(),
                youtubeQueueIndex = 0
            )
        }
    }

    fun nextYouTubeQueueItem() {
        val cur = _uiState.value
        val qList = cur.youtubeQueue
        if (qList.isEmpty()) return
        val nextIdx = (cur.youtubeQueueIndex + 1) % qList.size
        val nextQuery = qList[nextIdx]
        _uiState.update { it.copy(youtubeQueueIndex = nextIdx, youtubePlayerQuery = nextQuery) }
        viewModelScope.launch {
            hardware.openYouTubeAutoPlay(nextQuery, activityRef?.get(), isVideo = cur.youtubePlayerMode == "video")
        }
    }

    fun prevYouTubeQueueItem() {
        val cur = _uiState.value
        val qList = cur.youtubeQueue
        if (qList.isEmpty()) return
        val prevIdx = if (cur.youtubeQueueIndex - 1 < 0) qList.lastIndex else cur.youtubeQueueIndex - 1
        val prevQuery = qList[prevIdx]
        _uiState.update { it.copy(youtubeQueueIndex = prevIdx, youtubePlayerQuery = prevQuery) }
        viewModelScope.launch {
            hardware.openYouTubeAutoPlay(prevQuery, activityRef?.get(), isVideo = cur.youtubePlayerMode == "video")
        }
    }

    fun selectYouTubeQueueItem(index: Int) {
        val cur = _uiState.value
        val qList = cur.youtubeQueue
        if (index !in qList.indices) return
        val chosen = qList[index]
        _uiState.update { it.copy(youtubeQueueIndex = index, youtubePlayerQuery = chosen) }
        viewModelScope.launch {
            hardware.openYouTubeAutoPlay(chosen, activityRef?.get(), isVideo = cur.youtubePlayerMode == "video")
        }
    }

    fun startPhotoCaptureFromIntent() {
        val act = activityRef?.get()
        if (!IntruderCameraHelper.hasCameraPermission(getApplication())) {
            (act as? MainActivity)?.requestCameraPermission()
            return
        }
        _uiState.update { it.copy(photoCaptureActive = true, lastCapturedPhotoUri = null) }
    }

    fun onPhotoCapturedBytes(bytes: ByteArray) {
        viewModelScope.launch {
            val savedUri = withContext(Dispatchers.IO) {
                IntruderCameraHelper.saveUserPhotoToGallery(getApplication(), bytes)
            }
            val doneReply = "Ho gaya Boss, picture khich di hai, Gallery me check kar sakte ho"
            _uiState.update { cur ->
                val moodName = ZoyaCatalogs.getMood(cur.selectedMoodId).name
                val updatedMsgs = (cur.chatMessages + ChatMessage(
                    id = System.currentTimeMillis().toString(),
                    isUser = false,
                    text = doneReply,
                    timestamp = System.currentTimeMillis(),
                    moodName = moodName,
                    actionBadge = "Camera • Gallery Saved"
                )).takeLast(80)
                cur.copy(
                    lastCapturedPhotoUri = savedUri.ifBlank { "saved" },
                    lastLiveReply = doneReply,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Photo Saved", doneReply, true),
                    chatMessages = updatedMsgs
                )
            }
            persist()
            speakText(doneReply)
        }
    }

    fun openCapturedPhotoInGallery() {
        val uri = _uiState.value.lastCapturedPhotoUri
        hardware.openGalleryForPhoto(uri, activityRef?.get())
    }

    fun closePhotoCapture() {
        _uiState.update { it.copy(photoCaptureActive = false, lastCapturedPhotoUri = null) }
    }

    // Voice Lock
    fun setVoiceLockConfig(enabled: Boolean, pin: String, secretWord: String) {
        _uiState.update {
            it.copy(
                voiceLockEnabled = enabled,
                voiceLockPin = pin.ifBlank { "4747" },
                voiceLockSecretWord = secretWord.ifBlank { "Khul ja Zoya" }
            )
        }
        persist()
    }

    fun lockPhoneOverlay() {
        val systemLocked = hardware.lockPhoneWithDeviceAdminOrAccessibility()
        if (!systemLocked) {
            _uiState.update { it.copy(isPhoneLocked = true) }
            if (!hardware.isDeviceAdminActive()) {
                hardware.requestDeviceAdminActivation(activityRef?.get())
            }
        }
        speakText("Ho gaya Boss, Phone Lock kar diya hai")
    }

    fun dismissSosEmergencyModal() {
        _uiState.update { it.copy(sosEmergencyActive = false) }
    }

    fun tryPinUnlock(pin: String): Boolean {
        return if (pin == _uiState.value.voiceLockPin) {
            _uiState.update { it.copy(isPhoneLocked = false) }
            speakText("Welcome back ${_uiState.value.userName}!")
            true
        } else false
    }

    fun tryVoiceUnlock(spoken: String): Boolean {
        val secret = _uiState.value.voiceLockSecretWord.lowercase()
        return if (spoken.lowercase().contains(secret) || spoken.contains(_uiState.value.voiceLockPin)) {
            _uiState.update { it.copy(isPhoneLocked = false) }
            speakText("Secret word matched! Phone unlock ho gaya.")
            true
        } else {
            speakText("Secret word match nahi hua.")
            false
        }
    }

    // Memories
    fun addMemory(fact: String) {
        if (fact.isBlank()) return
        addMemoryInternal(fact.trim())
        persist()
    }

    private fun addMemoryInternal(fact: String) {
        val clean = fact.trim()
        if (clean.isBlank()) return
        if (_uiState.value.memories.any { it.fact.equals(clean, ignoreCase = true) }) return
        val item = MemoryFact("m_${System.currentTimeMillis()}", clean, System.currentTimeMillis())
        val nextMemories = listOf(item) + _uiState.value.memories
        _uiState.update { it.copy(memories = nextMemories) }
        ZoyaMemoryFileStore.saveMemories(getApplication(), nextMemories)
    }

    fun deleteMemory(id: String) {
        val nextMemories = _uiState.value.memories.filterNot { m -> m.id == id }
        _uiState.update { it.copy(memories = nextMemories) }
        ZoyaMemoryFileStore.saveMemories(getApplication(), nextMemories)
        persist()
    }

    // Reminders
    fun addReminder(title: String, timeText: String, speakConfirmation: Boolean = true) {
        if (title.isBlank()) return
        val rawTime = timeText.ifBlank { "1 min" }
        val (displayTime, triggerAt) = ZoyaReminderScheduler.parseSchedule(rawTime)
        val info = ZoyaReminderScheduler.formatNaturalReminder(title)
        val item = ReminderItem(
            id = "r_${System.currentTimeMillis()}",
            title = info.savedTitle,
            timeText = displayTime,
            enabled = true,
            triggerAtMillis = triggerAt
        )
        _uiState.update { it.copy(reminders = listOf(item) + it.reminders) }
        persist()
        ZoyaReminderScheduler.syncAll(getApplication(), _uiState.value.reminders)
        if (speakConfirmation) {
            val msg = info.confirmationReply
            _uiState.update {
                it.copy(
                    lastLiveReply = msg,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Reminder • $displayTime", msg, true)
                )
            }
            speakText(msg)
        }
    }

    fun toggleReminder(id: String) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                reminders = state.reminders.map { rem ->
                    if (rem.id == id) {
                        val nextEnabled = !rem.enabled
                        val nextTrigger = if (nextEnabled && rem.triggerAtMillis <= now) {
                            ZoyaReminderScheduler.parseSchedule(rem.timeText, now).second
                        } else {
                            rem.triggerAtMillis
                        }
                        rem.copy(enabled = nextEnabled, triggerAtMillis = nextTrigger)
                    } else rem
                }
            )
        }
        persist()
        ZoyaReminderScheduler.syncAll(getApplication(), _uiState.value.reminders)
    }

    fun deleteReminder(id: String) {
        ZoyaReminderScheduler.cancelReminder(getApplication(), id)
        _uiState.update { it.copy(reminders = it.reminders.filterNot { r -> r.id == id }) }
        persist()
    }

    private fun checkDueReminders() {
        val now = System.currentTimeMillis()
        val list = _uiState.value.reminders
        for (rem in list) {
            if (!rem.enabled) continue
            val dueAt = if (rem.triggerAtMillis > 0L) {
                rem.triggerAtMillis
            } else {
                ZoyaReminderScheduler.parseSchedule(rem.timeText, now).second
            }
            if (now >= dueAt && now - dueAt <= 45_000L) {
                val fireKey = "${rem.id}_${dueAt / 60_000L}"
                if (!firedReminderKeys.contains(fireKey)) {
                    triggerReminderAlert(rem, fireKey = fireKey, playRingtone = true)
                    break
                }
            }
        }
    }

    fun triggerReminderAlert(rem: ReminderItem, fireKey: String? = null, playRingtone: Boolean = true) {
        if (firedReminderKeys.size > 120) firedReminderKeys.clear()
        val key = fireKey ?: "${rem.id}_${System.currentTimeMillis() / 60_000L}"
        firedReminderKeys.add(key)

        // Shift next occurrence 24h ahead so same reminder doesn't immediately re-fire
        val nextDayTrigger = (if (rem.triggerAtMillis > 0L) rem.triggerAtMillis else System.currentTimeMillis()) + 86_400_000L
        if (_uiState.value.reminders.any { it.id == rem.id }) {
            _uiState.update { state ->
                state.copy(
                    reminders = state.reminders.map {
                        if (it.id == rem.id) it.copy(triggerAtMillis = nextDayTrigger) else it
                    }
                )
            }
            persist()
            ZoyaReminderScheduler.syncAll(getApplication(), _uiState.value.reminders)
        }

        if (playRingtone) {
            ZoyaReminderReceiver.startAlarmRingtone(getApplication())
        }
        val info = ZoyaReminderScheduler.formatNaturalReminder(rem.title)
        val spoken = ZoyaReminderScheduler.pickNaturalAlertSpeech(rem.title)
        val cleanRem = rem.copy(title = info.savedTitle)
        _uiState.update {
            it.copy(
                activeReminderAlert = cleanRem,
                lastLiveReply = spoken,
                voiceBanner = com.example.data.VoiceOverlayBanner("Reminder • ${rem.timeText}", spoken, true)
            )
        }
        speakText(spoken)
    }

    fun onReminderIntent(id: String, title: String, timeText: String, fromReceiverBroadcast: Boolean) {
        val rawRem = _uiState.value.reminders.firstOrNull { it.id == id }
            ?: ReminderItem(
                id = id.ifBlank { "rem_${System.currentTimeMillis()}" },
                title = title.ifBlank { "Reminder" },
                timeText = timeText.ifBlank { "Now" },
                enabled = true,
                triggerAtMillis = System.currentTimeMillis()
            )
        val info = ZoyaReminderScheduler.formatNaturalReminder(rawRem.title)
        val rem = rawRem.copy(title = info.savedTitle)
        val minuteKey = "${rem.id}_${System.currentTimeMillis() / 60_000L}"
        val alreadyFired = firedReminderKeys.contains(minuteKey)
        firedReminderKeys.add(minuteKey)
        val spoken = ZoyaReminderScheduler.pickNaturalAlertSpeech(rawRem.title)

        _uiState.update {
            it.copy(
                activeReminderAlert = rem,
                lastLiveReply = spoken,
                voiceBanner = com.example.data.VoiceOverlayBanner("Reminder • ${rem.timeText}", spoken, true)
            )
        }
        if (!alreadyFired && !fromReceiverBroadcast && isAppInForeground) {
            speakText(spoken)
        }
    }

    fun dismissActiveReminder() {
        ZoyaReminderReceiver.stopAlarmRingtone()
        hardware.stopSpeaking()
        _uiState.update { it.copy(activeReminderAlert = null) }
    }

    fun snoozeActiveReminder(minutes: Int = 5) {
        ZoyaReminderReceiver.stopAlarmRingtone()
        hardware.stopSpeaking()
        val current = _uiState.value.activeReminderAlert
        _uiState.update { it.copy(activeReminderAlert = null) }
        if (current != null) {
            addReminder(current.title, "$minutes min", speakConfirmation = false)
            val msg = "Theek hai Boss, $minutes minute baad phir yaad dila dungi."
            _uiState.update {
                it.copy(
                    lastLiveReply = msg,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Snooze $minutes min", msg, true)
                )
            }
            speakText(msg)
        }
    }

    fun testReminderRing(title: String) {
        val clean = title.trim().ifBlank { "Paani peena hai" }
        val testItem = ReminderItem(
            id = "test_${System.currentTimeMillis()}",
            title = clean,
            timeText = "Now",
            enabled = true,
            triggerAtMillis = System.currentTimeMillis()
        )
        triggerReminderAlert(testItem, playRingtone = true)
    }

    // Auto Reply & Announcer & Good Morning
    fun updateAutoReplyRule(appName: String, enabled: Boolean, template: String) {
        _uiState.update { state ->
            state.copy(
                autoReplyRules = state.autoReplyRules.map {
                    if (it.appName == appName) AutoReplyRule(appName, enabled, template) else it
                }
            )
        }
        persist()
    }

    fun setGoodMorningEnabled(enabled: Boolean) {
        _uiState.update { it.copy(goodMorningEnabled = enabled) }
        persist()
    }

    fun setMessageAnnouncerEnabled(enabled: Boolean) {
        _uiState.update { it.copy(messageAnnouncerEnabled = enabled) }
        persist()
    }

    // Battery Announcer + Charge Target Alerts
    private fun readBatterySnapshot(app: Application): Pair<Int, Boolean> {
        val statusIntent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val levelRaw = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (statusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (levelRaw >= 0) ((levelRaw * 100f) / scale).toInt().coerceIn(0, 100) else 60
        val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    fun updateLiveBatteryState(level: Int, charging: Boolean) {
        val snap = hardware.readBatteryDoctorSnapshot()
        _uiState.update {
            it.copy(
                batteryLevel = level.coerceIn(0, 100),
                isCharging = charging,
                batteryBackupText = snap.backupLabel,
                batteryTempC = snap.tempC,
                batteryHealthLabel = snap.healthLabel
            )
        }
    }

    fun refreshBatteryDoctor() {
        viewModelScope.launch {
            val (snap, usageGranted, draining) = withContext(Dispatchers.IO) {
                val s = hardware.readBatteryDoctorSnapshot()
                val granted = hardware.hasUsageStatsPermission()
                val apps = hardware.getBatteryDrainingApps(6)
                Triple(s, granted, apps)
            }
            _uiState.update {
                it.copy(
                    batteryLevel = snap.level,
                    isCharging = snap.isCharging,
                    batteryBackupText = snap.backupLabel,
                    batteryTempC = snap.tempC,
                    batteryHealthLabel = snap.healthLabel,
                    usageAccessGranted = usageGranted,
                    batteryDrainingApps = draining
                )
            }
        }
    }

    fun openUsageStatsSettings() {
        hardware.openUsageStatsSettings()
    }

    fun scanCoolerApps() {
        _uiState.update { it.copy(coolerIsScanning = true, coolerCooledRecently = false) }
        viewModelScope.launch {
            val (snap, apps) = withContext(Dispatchers.IO) {
                hardware.readBatteryDoctorSnapshot() to hardware.getCoolerBackgroundApps(8)
            }
            _uiState.update {
                it.copy(
                    batteryTempC = snap.tempC,
                    batteryHealthLabel = snap.healthLabel,
                    coolerApps = apps,
                    coolerIsScanning = false,
                    coolerCooledRecently = false
                )
            }
        }
    }

    fun toggleCoolerAppSelection(appId: String) {
        _uiState.update { cur ->
            cur.copy(
                coolerApps = cur.coolerApps.map {
                    if (it.id == appId) it.copy(selected = !it.selected) else it
                }
            )
        }
    }

    fun coolDownSelectedApps() {
        val selectedPkgs = _uiState.value.coolerApps.filter { it.selected }.map { it.packageName }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                hardware.coolDownPhone(selectedPkgs)
            }
            val currentTemp = _uiState.value.batteryTempC
            _uiState.update { cur ->
                cur.copy(
                    coolerApps = cur.coolerApps.filterNot { it.selected },
                    coolerCooledRecently = true,
                    batteryTempC = (currentTemp - 2.4f).coerceAtLeast(29.5f),
                    lastLiveReply = res.reply,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Phone Cooler", res.reply, true)
                )
            }
            speakText(res.reply)
        }
    }

    fun onBatteryAnnouncementFromService(text: String, level: Int, charging: Boolean) {
        _uiState.update {
            it.copy(
                batteryLevel = level.coerceIn(0, 100),
                isCharging = charging,
                lastLiveReply = text,
                voiceBanner = com.example.data.VoiceOverlayBanner("Battery ${level}%", text, true)
            )
        }
    }

    fun onBatteryTargetsClearedFromService() {
        _uiState.update { it.copy(batteryTargetLevels = emptyList()) }
    }

    fun setBatteryVoiceEnabled(enabled: Boolean) {
        _uiState.update { it.copy(batteryVoiceEnabled = enabled) }
        persist()
    }

    fun setPrimaryBatteryTarget(percent: Int, speakConfirmation: Boolean = true) {
        val clean = (((percent.coerceIn(20, 100) - 20) / 5f).let { kotlin.math.round(it).toInt() * 5 + 20 }).coerceIn(20, 100)
        _uiState.update { it.copy(batteryTargetLevels = listOf(clean)) }
        persist()
        BatteryAnnouncerService.startMonitor(getApplication())
        if (speakConfirmation) {
            val reply = "Ho gaya Boss, jaise hi ${clean}% hoga, main turant bata dungi."
            _uiState.update {
                it.copy(
                    lastLiveReply = reply,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Charge Target ${clean}%", reply, true)
                )
            }
            if (_uiState.value.batteryVoiceEnabled) {
                speakText(reply)
            }
        }
    }

    fun toggleBatteryTarget(percent: Int) {
        setPrimaryBatteryTarget(percent, speakConfirmation = true)
    }

    fun setBatteryTargetsFromVoice(levels: List<Int>): String {
        val clean = levels.filter { it in 1..100 }.distinct().sorted()
        if (clean.isEmpty()) return "Boss, koi valid percentage batao jaise 60% ya 80%."
        _uiState.update { it.copy(batteryTargetLevels = clean) }
        persist()
        BatteryAnnouncerService.startMonitor(getApplication())
        val label = if (clean.size == 1) {
            "${clean.first()}%"
        } else {
            clean.dropLast(1).joinToString(", ") { "${it}%" } + " aur ${clean.last()}%"
        }
        return "Ho gaya Boss, jaise hi $label hoga, main turant bata dungi."
    }

    fun simulateBatteryLevel(level: Int, charging: Boolean) {
        val app = getApplication<Application>()
        val intent = Intent(app, BatteryAnnouncerService::class.java).apply {
            action = BatteryAnnouncerService.ACTION_SIMULATE_BATTERY
            putExtra(BatteryAnnouncerService.EXTRA_BATTERY_LEVEL, level.coerceIn(0, 100))
            putExtra(BatteryAnnouncerService.EXTRA_IS_CHARGING, charging)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(app, intent)
        } else {
            app.startService(intent)
        }
    }

    fun readRealNotifications(): String {
        val spoken = hardware.readRealNotifications()
        _uiState.update {
            it.copy(
                lastLiveReply = spoken,
                voiceBanner = com.example.data.VoiceOverlayBanner("Notifications", spoken, true)
            )
        }
        speakText(spoken)
        return spoken
    }

    fun testNotificationReply(replyMessage: String = "Haan Boss, abhi thodi der me baat karte hain") {
        val outcome = hardware.replyToNotification("__last__", replyMessage, activityRef?.get())
        _uiState.update {
            it.copy(
                lastLiveReply = outcome.reply,
                voiceBanner = com.example.data.VoiceOverlayBanner("Notification Reply", outcome.reply, true)
            )
        }
        speakText(outcome.reply)
    }

    fun clearChatHistory(speakFeedback: Boolean = false) {
        val msg = "Kar di hu Boss, saari history mita di hai"
        _uiState.update {
            it.copy(
                chatMessages = emptyList(),
                lastLiveReply = if (speakFeedback) msg else it.lastLiveReply,
                voiceBanner = if (speakFeedback) com.example.data.VoiceOverlayBanner("Saari History Mitao", msg, true) else it.voiceBanner
            )
        }
        persist()
        if (speakFeedback) {
            speakText(msg)
        }
    }

    fun setScreenPermissionEnabled(enabled: Boolean, openAccessibilityIfNeeded: Boolean = true) {
        val checked = hardware.checkAllPermissions().toMutableMap()
        val a11yReady = checked["accessibility"] == true
        checked["screen_scanner"] = enabled && a11yReady
        checked["touch_control"] = _uiState.value.touchControlEnabled && a11yReady
        _uiState.update {
            it.copy(
                screenPermissionEnabled = enabled,
                permissionGrantedMap = checked
            )
        }
        persist()
        if (enabled && !a11yReady && openAccessibilityIfNeeded) {
            hardware.openSpecialPermissionSettings("accessibility")
        }
    }

    fun setTouchControlEnabled(enabled: Boolean, openAccessibilityIfNeeded: Boolean = true) {
        val checked = hardware.checkAllPermissions().toMutableMap()
        val a11yReady = checked["accessibility"] == true
        checked["screen_scanner"] = _uiState.value.screenPermissionEnabled && a11yReady
        checked["touch_control"] = enabled && a11yReady
        if (!enabled) {
            hardware.hideTouchPointer()
        }
        _uiState.update {
            it.copy(
                touchControlEnabled = enabled,
                touchPointerVisible = if (!enabled) false else it.touchPointerVisible,
                touchPendingTapLabel = if (!enabled) null else it.touchPendingTapLabel,
                permissionGrantedMap = checked
            )
        }
        persist()
        if (enabled && !a11yReady && openAccessibilityIfNeeded) {
            speakText("Isse Zoya aapke bolne par screen pe tap / type kar payegi")
            hardware.openSpecialPermissionSettings("accessibility")
        }
    }

    fun toggleTouchPointerFromUi(show: Boolean): String {
        val enabled = _uiState.value.touchControlEnabled
        val res = if (show) {
            hardware.showTouchPointer(enabled)
        } else {
            hardware.hideTouchPointer()
        }
        _uiState.update {
            it.copy(
                touchPointerVisible = if (show) res.executed else false,
                touchPendingTapLabel = if (!show) null else it.touchPendingTapLabel
            )
        }
        return res.reply
    }

    fun moveTouchPointerFromUi(direction: String, strong: Boolean = false): String {
        val res = hardware.moveTouchPointer(_uiState.value.touchControlEnabled, direction, strong)
        if (res.executed) {
            _uiState.update { it.copy(touchPointerVisible = true) }
        }
        return res.reply
    }

    fun prepareTouchTapFromUi(target: String = ""): String {
        val res = hardware.prepareTouchTap(_uiState.value.touchControlEnabled, target)
        if (res.executed) {
            _uiState.update {
                it.copy(
                    touchPointerVisible = true,
                    touchPendingTapLabel = target.ifBlank { "Yahan" }
                )
            }
            speakText(res.reply)
        } else {
            speakText(res.reply)
        }
        return res.reply
    }

    fun confirmPendingTouchTapFromUi(): String {
        val res = hardware.confirmTouchTap(_uiState.value.touchControlEnabled)
        _uiState.update {
            it.copy(
                touchPendingTapLabel = null,
                touchPointerVisible = ZoyaAccessibilityService.instance?.isScreenPointerVisible() == true
            )
        }
        speakText(res.reply)
        return res.reply
    }

    fun cancelPendingTouchTapFromUi(): String {
        val res = hardware.cancelTouchTap()
        _uiState.update { it.copy(touchPendingTapLabel = null) }
        speakText(res.reply)
        return res.reply
    }

    fun typeWithTouchControlFromUi(text: String): String {
        val res = hardware.typeWithTouchControl(_uiState.value.touchControlEnabled, text)
        if (res.executed) {
            _uiState.update { it.copy(touchPointerVisible = true) }
        }
        speakText(res.reply)
        return res.reply
    }

    fun clearWithTouchControlFromUi(): String {
        val res = hardware.clearWithTouchControl(_uiState.value.touchControlEnabled)
        speakText(res.reply)
        return res.reply
    }

    fun scrollWithTouchControlFromUi(scrollUp: Boolean): String {
        val res = hardware.scrollWithTouchControl(_uiState.value.touchControlEnabled, scrollUp)
        speakText(res.reply)
        return res.reply
    }

    fun backWithTouchControlFromUi(): String {
        val res = hardware.backWithTouchControl(_uiState.value.touchControlEnabled)
        speakText(res.reply)
        return res.reply
    }

    fun isOfflineEffective(state: ZoyaUiState = _uiState.value): Boolean =
        !state.isDeviceOnline || state.offlineModeDemo

    private fun handleConnectivityChanged(online: Boolean) {
        val prevState = _uiState.value
        val wasOffline = isOfflineEffective(prevState)
        _uiState.update { it.copy(isDeviceOnline = online) }
        val nowOffline = isOfflineEffective(_uiState.value)
        if (!wasOffline && nowOffline) {
            val welcome = ZoyaCommandEngine.OFFLINE_WELCOME_SPEECH
            _uiState.update {
                it.copy(
                    lastLiveReply = welcome,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Offline FULL Mode", welcome, true)
                )
            }
            if (isAppInForeground) {
                speakText(welcome)
            }
        } else if (wasOffline && !nowOffline) {
            val queued = pendingNetCommand
            pendingNetCommand = null
            if (!queued.isNullOrBlank()) {
                sendMessage(queued, speakReply = true, fromVoiceLoop = false)
            }
        }
    }

    fun setOfflineModeDemo(enabled: Boolean) {
        val wasOffline = isOfflineEffective(_uiState.value)
        _uiState.update { it.copy(offlineModeDemo = enabled) }
        persist()
        val nowOffline = isOfflineEffective(_uiState.value)
        if (!wasOffline && nowOffline) {
            val welcome = ZoyaCommandEngine.OFFLINE_WELCOME_SPEECH
            _uiState.update {
                it.copy(
                    lastLiveReply = welcome,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Offline FULL Mode", welcome, true)
                )
            }
            speakText(welcome)
        } else if (wasOffline && !nowOffline) {
            val queued = pendingNetCommand
            pendingNetCommand = null
            if (!queued.isNullOrBlank()) {
                sendMessage(queued, speakReply = true, fromVoiceLoop = false)
            }
        }
    }

    fun unlockAppFromCard(appName: String) {
        val targetLower = appName.trim().lowercase(Locale.ROOT)
        _uiState.update { cur ->
            val remaining = cur.lockedApps.filterNot { it.lowercase(Locale.ROOT) == targetLower }
            ZoyaAccessibilityService.lockedAppNames = remaining.map { it.lowercase(Locale.ROOT) }.toSet()
            cur.copy(
                lockedApps = remaining,
                lastLiveReply = "Kar di hu Boss",
                voiceBanner = com.example.data.VoiceOverlayBanner("App Unlock", "$appName unlock kar di hu Boss", true)
            )
        }
        persist()
        speakText("Kar di hu Boss")
    }

    fun refreshDownloadTracker() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { hardware.queryActiveDownloadProgress() }
            _uiState.update {
                it.copy(
                    downloadActive = info.active,
                    downloadProgressPercent = info.percent,
                    downloadFileName = info.title
                )
            }
        }
    }

    fun startDownloadWatch() {
        _uiState.update { it.copy(downloadWatchActive = true) }
        downloadWatcherJob?.cancel()
        downloadWatcherJob = viewModelScope.launch {
            while (isActive && _uiState.value.downloadWatchActive) {
                val info = withContext(Dispatchers.IO) { hardware.queryActiveDownloadProgress() }
                _uiState.update {
                    it.copy(
                        downloadActive = info.active,
                        downloadProgressPercent = info.percent,
                        downloadFileName = info.title
                    )
                }
                if (info.completed || info.percent >= 100) {
                    val doneMsg = "Boss, Download Complete Successfully ho gaya hai, check kar lijiye"
                    _uiState.update { cur ->
                        val moodName = ZoyaCatalogs.getMood(cur.selectedMoodId).name
                        val updatedMsgs = (cur.chatMessages + ChatMessage(
                            id = System.currentTimeMillis().toString(),
                            isUser = false,
                            text = doneMsg,
                            timestamp = System.currentTimeMillis(),
                            moodName = moodName,
                            actionBadge = "Download Tracker"
                        )).takeLast(80)
                        cur.copy(
                            downloadWatchActive = false,
                            downloadActive = false,
                            downloadProgressPercent = 100,
                            lastLiveReply = doneMsg,
                            voiceBanner = com.example.data.VoiceOverlayBanner("Download Complete", doneMsg, true),
                            chatMessages = updatedMsgs
                        )
                    }
                    persist()
                    speakText(doneMsg)
                    break
                }
                delay(1500L)
            }
        }
    }

    fun stopDownloadWatch() {
        downloadWatcherJob?.cancel()
        _uiState.update { it.copy(downloadWatchActive = false) }
    }

    private fun startPlayStoreInstallWatcher(
        spec: DeviceHardwareHelper.PlayStoreAppSpec,
        wasAlreadyInstalled: Boolean
    ) {
        playStoreWatchJob?.cancel()
        playStoreWatchJob = viewModelScope.launch {
            var checks = 0
            while (isActive && checks < 200) {
                delay(1500L)
                checks++
                val cur = _uiState.value
                if (cur.playStoreDownloadApp == null || cur.playStoreDownloadCompleted) break

                val installedNow = !spec.packageName.isNullOrBlank() &&
                    withContext(Dispatchers.IO) { hardware.isPackageInstalled(spec.packageName) }
                val playScreen = hardware.readPlayStoreLiveStatus(spec.appName)

                val nextPct = when {
                    (!wasAlreadyInstalled && installedNow) || playScreen?.isCompleted == true -> 100
                    playScreen?.percent != null -> playScreen.percent.coerceIn(cur.playStoreDownloadProgress, 99)
                    playScreen?.isDownloading == true -> (cur.playStoreDownloadProgress + 8).coerceAtMost(92)
                    else -> cur.playStoreDownloadProgress
                }
                val nextStatus = when {
                    nextPct >= 100 -> "${spec.appName} Download Complete ✓"
                    playScreen?.percent != null -> "Play Store • ${playScreen.percent}% Downloading..."
                    playScreen?.isDownloading == true -> "Play Store • Installing ${spec.appName}..."
                    else -> "Play Store khula hai • Install pe tap karte hi track ho jayega"
                }

                _uiState.update {
                    it.copy(
                        playStoreDownloadProgress = nextPct,
                        playStoreDownloadStatus = nextStatus,
                        downloadProgressPercent = nextPct
                    )
                }

                val isCompleted = (!wasAlreadyInstalled && installedNow) ||
                    (playScreen?.inPlayStore == true && playScreen.isCompleted)

                if (isCompleted) {
                    val doneMsg = "Ho gaya Boss, ${spec.appName} Download ho gaya hai, khol du kya?"
                    _uiState.update { stateNow ->
                        val moodName = ZoyaCatalogs.getMood(stateNow.selectedMoodId).name
                        val updatedMsgs = (stateNow.chatMessages + ChatMessage(
                            id = "a_${System.currentTimeMillis()}",
                            isUser = false,
                            text = doneMsg,
                            timestamp = System.currentTimeMillis(),
                            moodName = moodName,
                            actionBadge = "Play Store"
                        )).takeLast(80)
                        stateNow.copy(
                            playStoreDownloadProgress = 100,
                            playStoreDownloadCompleted = true,
                            playStoreDownloadStatus = "${spec.appName} Download Complete ✓",
                            playStoreWatchActive = false,
                            pendingOpenDownloadedApp = spec.appName,
                            downloadActive = false,
                            downloadProgressPercent = 100,
                            lastLiveReply = doneMsg,
                            voiceBanner = com.example.data.VoiceOverlayBanner("Play Store Complete", doneMsg, true),
                            chatMessages = updatedMsgs
                        )
                    }
                    persist()
                    speakText(doneMsg)
                    break
                }
            }
        }
    }

    fun togglePlayStoreWatch() {
        val cur = _uiState.value
        val appName = cur.playStoreDownloadApp ?: return
        val next = !cur.playStoreWatchActive
        _uiState.update { it.copy(playStoreWatchActive = next) }
        if (next && !cur.playStoreDownloadCompleted) {
            val spec = hardware.resolvePlayStoreAppSpec(appName)
            val already = hardware.isPackageInstalled(spec.packageName)
            startPlayStoreInstallWatcher(spec, already)
            speakText("Theek hai Boss, hote hi bata dungi")
        }
    }

    fun openDownloadedPlayStoreApp() {
        val appName = _uiState.value.playStoreDownloadApp ?: _uiState.value.pendingOpenDownloadedApp ?: return
        _uiState.update { it.copy(pendingOpenDownloadedApp = null) }
        val res = hardware.appOpener(appName, activityRef?.get())
        speakText(res.reply)
    }

    fun openPlayStoreDownloadExternally() {
        val appName = _uiState.value.playStoreDownloadApp ?: return
        hardware.openPlayStoreDownload(appName, activityRef?.get())
    }

    fun closePlayStoreDownloadModal() {
        playStoreWatchJob?.cancel()
        _uiState.update {
            it.copy(
                playStoreDownloadApp = null,
                playStoreDownloadPackage = null,
                playStoreDownloadProgress = 0,
                playStoreDownloadStatus = "",
                playStoreWatchActive = false,
                playStoreDownloadCompleted = false
            )
        }
    }

    fun triggerScreenScanFromUi() {
        val enabled = _uiState.value.screenPermissionEnabled
        val res = hardware.scanCurrentScreen(enabled)
        _uiState.update {
            it.copy(
                lastScreenScanSummary = res.reply,
                lastLiveReply = res.reply,
                voiceBanner = com.example.data.VoiceOverlayBanner("Screen Scanner", res.reply, true)
            )
        }
        speakText(res.reply)
    }

    fun triggerReadPageTextFromUi() {
        val enabled = _uiState.value.screenPermissionEnabled
        val res = hardware.readCurrentScreenText(enabled)
        _uiState.update {
            it.copy(
                lastScreenScanSummary = res.reply,
                lastLiveReply = res.reply,
                voiceBanner = com.example.data.VoiceOverlayBanner("Page Reader", res.reply, true)
            )
        }
        speakText(res.reply)
    }

    fun triggerScreenshotFromUi() {
        val enabled = _uiState.value.screenPermissionEnabled
        hardware.captureRealScreenshotToGallery(enabled) { ok, msg, uri ->
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        lastScreenshotUri = uri ?: it.lastScreenshotUri,
                        lastLiveReply = msg,
                        voiceBanner = com.example.data.VoiceOverlayBanner(
                            if (ok) "Screenshot Saved" else "Screen Permission",
                            msg,
                            true
                        )
                    )
                }
                speakText(msg)
            }
        }
    }

    fun triggerMoodSupport(moodKey: String, activity: Activity? = null): String {
        val label = when (moodKey) {
            "udaas" -> "Zoya, udaas hu"
            "gussa" -> "Zoya, gussa aa raha hai"
            "neend" -> "Zoya, neend nahi aa rahi"
            "bore" -> "Zoya, bore ho raha hu"
            else -> "Zoya, mood check"
        }
        val res = executeAction("mood_$moodKey", activity)
        _uiState.update {
            it.copy(
                lastLiveReply = res.reply,
                voiceBanner = com.example.data.VoiceOverlayBanner(label, res.reply, true)
            )
        }
        speakText(res.reply)
        return res.reply
    }

    private suspend fun executeActionAutoPlay(action: String, activity: Activity?): ActionExecutionResult {
        return try {
            executeActionAutoPlayInternal(action, activity)
        } catch (t: Throwable) {
            val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Action failed"
            ZoyaCrashHandler.recordError(
                context = getApplication(),
                sourceTag = "ZoyaViewModel.executeActionAutoPlay($action)",
                throwable = t,
                showToastMessage = "Error: $errMsg"
            )
            hardware.showToast("Error: $errMsg")
            ActionExecutionResult(false, "Babu, kuch error aa gaya: $errMsg")
        }
    }

    private suspend fun executeActionAutoPlayInternal(action: String, activity: Activity?): ActionExecutionResult {
        if (action == "mood_udaas") {
            val song = ZoyaCatalogs.pickFreshMoodSong()
            val curState = _uiState.value
            val isOffline = curState.offlineModeDemo || !curState.isDeviceOnline
            val tracks = hardware.searchVidmateDownloads("")
            if (isOffline && tracks.isNotEmpty()) {
                val idx = ZoyaCatalogs.pickFreshVidmateTrackIndex(tracks.size)
                val chosen = tracks[idx]
                startMiniPlayerPlaylist(tracks, idx)
                return ActionExecutionResult(
                    true,
                    "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi ${chosen.title} chala rahi hu ❤️"
                )
            }
            val outcome = hardware.openYouTubeAutoPlay(song, activity, isVideo = false)
            if (outcome.executed) {
                val queue = hardware.buildYouTubeSuggestions(song, isVideo = false)
                _uiState.update {
                    it.copy(
                        youtubePlayerQuery = song,
                        youtubePlayerMode = "music",
                        youtubeQueue = queue,
                        youtubeQueueIndex = 0
                    )
                }
                return ActionExecutionResult(
                    true,
                    "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi $song chala rahi hu ❤️"
                )
            }
            return outcome
        }
        if (action.startsWith("youtube_search:")) {
            val query = action.removePrefix("youtube_search:").trim()
            val outcome = hardware.openYouTubeAutoPlay(query, activity, isVideo = false)
            if (outcome.executed) {
                val queue = hardware.buildYouTubeSuggestions(query, isVideo = false)
                _uiState.update {
                    it.copy(
                        youtubePlayerQuery = query,
                        youtubePlayerMode = "music",
                        youtubeQueue = queue,
                        youtubeQueueIndex = 0
                    )
                }
            }
            return outcome
        }
        if (action.startsWith("play_video:")) {
            val query = action.removePrefix("play_video:").trim().ifBlank { "funny video" }
            val outcome = hardware.openYouTubeAutoPlay(query, activity, isVideo = true)
            if (outcome.executed) {
                val queue = hardware.buildYouTubeSuggestions(query, isVideo = true)
                _uiState.update {
                    it.copy(
                        youtubePlayerQuery = query,
                        youtubePlayerMode = "video",
                        youtubeQueue = queue,
                        youtubeQueueIndex = 0
                    )
                }
            }
            return outcome
        }
        if (action.startsWith("whatsapp:")) {
            val parts = action.removePrefix("whatsapp:").split(":", limit = 2)
            val recipient = parts.getOrNull(0)?.trim().orEmpty()
            val msg = parts.getOrNull(1)?.trim().orEmpty()
            return hardware.sendWhatsAppWithVerification(recipient, msg, activity)
        }
        if (action.startsWith("play_music:")) {
            val query = action.removePrefix("play_music:").trim()
            if (query.isBlank()) {
                val phoneTracks = withContext(Dispatchers.IO) {
                    hardware.getPlayAllPhoneTracks("", shuffleIfNoName = true)
                }
                if (phoneTracks.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        startMiniPlayerPlaylist(phoneTracks, 0)
                    }
                    if (_uiState.value.miniPlayerPlaying) {
                        return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
                    }
                }
                return hardware.playPhoneMusicPlayAll(activity)
            }
            return if (!isOfflineEffective(_uiState.value)) {
                hardware.openMusicPlayerAutoPlay(query, activity)
            } else {
                val localTracks = withContext(Dispatchers.IO) {
                    hardware.getPlayAllPhoneTracks(query, shuffleIfNoName = false)
                }
                if (localTracks.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        startMiniPlayerPlaylist(localTracks, 0)
                    }
                    if (_uiState.value.miniPlayerPlaying) {
                        return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
                    }
                }
                withContext(Dispatchers.Main) {
                    hardware.playOfflineMusic(query, activity)
                }
            }
        }
        return executeAction(action, activity)
    }

    private fun executeAction(action: String, activity: Activity?): ActionExecutionResult {
        return try {
            executeActionInternal(action, activity)
        } catch (t: Throwable) {
            val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Action failed"
            ZoyaCrashHandler.recordError(
                context = getApplication(),
                sourceTag = "ZoyaViewModel.executeAction($action)",
                throwable = t,
                showToastMessage = "Error: $errMsg"
            )
            hardware.showToast("Error: $errMsg")
            ActionExecutionResult(false, "Babu, kuch error aa gaya: $errMsg")
        }
    }

    private fun executeActionInternal(action: String, activity: Activity?): ActionExecutionResult {
        when (action) {
            "good_morning_briefing" -> {
                val greeting = buildLocalMorningGreeting()
                _uiState.update { it.copy(lastBriefingText = greeting, apiErrorBanner = null) }
                return ActionExecutionResult(true, greeting)
            }
            "touch_guard_on" -> {
                return armTouchGuardInternal(activity, speakReply = false)
            }
            "touch_guard_off" -> {
                return disarmTouchGuardInternal(speakReply = false)
            }
            "check_intruder" -> {
                return checkIntruderStatusFromVoice()
            }
            "edge_lighting_on" -> {
                setEdgeLighting(enabled = true)
                return ActionExecutionResult(true, "Ho gaya Boss, Edge lighting on kar di!")
            }
            "edge_lighting_off" -> {
                setEdgeLighting(enabled = false)
                return ActionExecutionResult(true, "Ho gaya Boss, Edge lighting off kar di!")
            }
            "open_floating_orb" -> {
                setFloatingOrbOverlay(true)
                return if (Settings.canDrawOverlays(getApplication())) {
                    ActionExecutionResult(true, "Ho gaya Boss, Floating Orb har screen par active hai")
                } else {
                    ActionExecutionResult(true, "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
                }
            }
            "battery_status" -> {
                val snap = hardware.readBatteryDoctorSnapshot()
                _uiState.update {
                    it.copy(
                        batteryLevel = snap.level,
                        isCharging = snap.isCharging,
                        batteryBackupText = snap.backupLabel,
                        batteryTempC = snap.tempC,
                        batteryHealthLabel = snap.healthLabel
                    )
                }
                return ActionExecutionResult(true, snap.spokenStatus)
            }
            "open_battery_announcer" -> {
                navigateTo(AppScreen.BATTERY_ANNOUNCER)
                return ActionExecutionResult(
                    true,
                    "Ho gaya Boss, Battery Doctor khol diya. Abhi ${_uiState.value.batteryLevel}% charge hai."
                )
            }
            "open_phone_cooler" -> {
                navigateTo(AppScreen.PHONE_COOLER)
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
            "mood_udaas" -> {
                val song = ZoyaCatalogs.pickFreshMoodSong()
                val curState = _uiState.value
                val isOffline = curState.offlineModeDemo || !curState.isDeviceOnline
                val tracks = hardware.searchVidmateDownloads("")
                if (isOffline && tracks.isNotEmpty()) {
                    val idx = ZoyaCatalogs.pickFreshVidmateTrackIndex(tracks.size)
                    val chosen = tracks[idx]
                    startMiniPlayerPlaylist(tracks, idx)
                    return ActionExecutionResult(
                        true,
                        "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi ${chosen.title} chala rahi hu ❤️"
                    )
                }
                val outcome = hardware.openYouTubeSearch(song, activity, isVideo = false)
                if (outcome.executed) {
                    val queue = hardware.buildYouTubeSuggestions(song, isVideo = false)
                    _uiState.update {
                        it.copy(
                            youtubePlayerQuery = song,
                            youtubePlayerMode = "music",
                            youtubeQueue = queue,
                            youtubeQueueIndex = 0
                        )
                    }
                    return ActionExecutionResult(
                        true,
                        "Are Boss, kya hua? Main hu na yaha... chalo ek pyara sa gaana sunati hu, man halka ho jayega. Abhi $song chala rahi hu ❤️"
                    )
                }
                return outcome
            }
            "mood_gussa" -> {
                val joke = ZoyaCatalogs.pickFreshHindiJoke()
                return ActionExecutionResult(
                    true,
                    "Shant ho jao Boss, gussa sehat ke liye achha nahi... Ek deep saans lo, main ek funny joke sunati hu... $joke"
                )
            }
            "mood_neend" -> {
                val story = ZoyaCatalogs.pickFreshBedtimeStory()
                return ActionExecutionResult(
                    true,
                    "Chalo Boss, main aapko neend wali pyari si kahani sunati hu... aaram se so jaiye... $story"
                )
            }
            "mood_bore" -> {
                val act = ZoyaCatalogs.pickFreshBoreActivity()
                return ActionExecutionResult(
                    true,
                    "Bore? Main hote hue? Chalo ek mast wala game khelte hai... ya gaana sunte hai! $act"
                )
            }
            "mood_game_play" -> {
                val act = ZoyaCatalogs.pickFreshBoreActivity()
                return ActionExecutionResult(true, "Haha, Chalo Boss, maza aayega! $act")
            }
            "ask_user_name" -> {
                val memName = _uiState.value.memories
                    .mapNotNull { Regex("(?i)^(?:naam|user\\s+ka\\s+naam)\\s*:\\s*(.+)$").find(it.fact)?.groupValues?.getOrNull(1)?.trim() }
                    .firstOrNull { it.isNotBlank() }
                val savedName = memName ?: _uiState.value.userName.ifBlank { "Suraj Boss" }
                return ActionExecutionResult(true, "Aapka naam $savedName hai Boss! Main kabhi nahi bhoolti.")
            }
            "find_my_phone" -> {
                startFindMyPhone(activity)
                return ActionExecutionResult(true, "Boss mai yaha hu! Yaha hu! Idhar dekho!")
            }
            "stop_find_my_phone" -> {
                stopFindMyPhone(speakReply = false)
                return ActionExecutionResult(true, "Mil gaya na Boss? Maine bola tha mai yahi hu 😎")
            }
            "open_auto_care" -> {
                navigateTo(AppScreen.AUTO_CARE)
                return ActionExecutionResult(true, "Ho gaya Boss, Auto Care Mission khol diya!")
            }
            "auto_care_on" -> {
                setAutoCareEnabled(true, speakFeedback = false)
                return ActionExecutionResult(true, "Ho gaya Boss, Auto Care Mission ON kar diya. Aapka dhyan rakhungi!")
            }
            "auto_care_off" -> {
                setAutoCareEnabled(false, speakFeedback = false)
                return ActionExecutionResult(true, "Ho gaya Boss, Auto Care Mission OFF kar diya.")
            }
            "call_ask_number" -> {
                _uiState.update { it.copy(awaitingDialNumber = true, pendingCallConfirmNumber = null) }
                return ActionExecutionResult(true, "Kaunsa number dial karna hai Boss? Number boliye.")
            }
            "call_cancelled" -> {
                _uiState.update { it.copy(awaitingDialNumber = false, pendingCallConfirmNumber = null) }
                return ActionExecutionResult(true, "Theek hai Boss, call cancel kar di.")
            }
            "vidmate_cancelled" -> {
                _uiState.update { it.copy(pendingVidmateOnlineQuery = null) }
                return ActionExecutionResult(true, "Theek hai Boss.")
            }
            "call_answer" -> {
                _uiState.update { it.copy(incomingCallActive = false) }
                return hardware.answerIncomingCallWithSpeaker()
            }
            "call_reject" -> {
                _uiState.update { it.copy(incomingCallActive = false) }
                return hardware.endIncomingCall()
            }
            "take_photo" -> {
                if (!IntruderCameraHelper.hasCameraPermission(getApplication())) {
                    (activity as? MainActivity)?.requestCameraPermission()
                    return ActionExecutionResult(false, "Boss, Permission de do? Camera permission allow karein")
                }
                _uiState.update { it.copy(photoCaptureActive = true, lastCapturedPhotoUri = null) }
                return ActionExecutionResult(true, "Ok Boss, thik hai Boss, abhi khich deti hu")
            }
            "enable_screen_permission" -> {
                setScreenPermissionEnabled(true, openAccessibilityIfNeeded = true)
                return if (hardware.isScreenScannerPermissionReady(true)) {
                    ActionExecutionResult(true, "Ho gaya Boss, Screen Dekhne Ki Permission ON kar di hai")
                } else {
                    ActionExecutionResult(
                        true,
                        "Boss, Accessibility settings khol di hai, wahan Zoya ko ON kar do taaki main screen dekh saku"
                    )
                }
            }
            "open_screen_scanner" -> {
                navigateTo(AppScreen.SCREEN_SCANNER)
                return ActionExecutionResult(true, "Ho gaya Boss, Screen Scanner khol diya!")
            }
            "enable_touch_control" -> {
                setTouchControlEnabled(true, openAccessibilityIfNeeded = true)
                return if (hardware.isTouchControlPermissionReady(true)) {
                    ActionExecutionResult(
                        true,
                        "Ho gaya Boss, Zoya Touch Control ON kar diya! Ab main aapke bolne par screen pe tap / type kar sakti hu"
                    )
                } else {
                    ActionExecutionResult(
                        true,
                        "Boss, Accessibility settings khol di hai, wahan Zoya Touch Control ON karo. Isse Zoya aapke bolne par screen pe tap / type kar payegi"
                    )
                }
            }
            "disable_touch_control" -> {
                setTouchControlEnabled(false, openAccessibilityIfNeeded = false)
                return ActionExecutionResult(true, "Ho gaya Boss, Zoya Touch Control OFF kar diya")
            }
            "open_touch_control" -> {
                navigateTo(AppScreen.TOUCH_CONTROL)
                return ActionExecutionResult(true, "Ho gaya Boss, Zoya Touch Control khol diya!")
            }
            "screen_scan" -> {
                val res = hardware.scanCurrentScreen(_uiState.value.screenPermissionEnabled)
                _uiState.update { it.copy(lastScreenScanSummary = res.reply) }
                return res
            }
            "read_screen_text" -> {
                val res = hardware.readCurrentScreenText(_uiState.value.screenPermissionEnabled)
                _uiState.update { it.copy(lastScreenScanSummary = res.reply) }
                return res
            }
            "take_screenshot" -> {
                val enabled = _uiState.value.screenPermissionEnabled
                if (!enabled || !hardware.isScreenScannerPermissionReady(enabled)) {
                    if (enabled) hardware.openSpecialPermissionSettings("accessibility")
                    return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
                }
                hardware.captureRealScreenshotToGallery(enabled) { ok, msg, uri ->
                    viewModelScope.launch {
                        if (ok && !uri.isNullOrBlank()) {
                            _uiState.update { it.copy(lastScreenshotUri = uri) }
                        } else if (!ok) {
                            _uiState.update { it.copy(apiErrorBanner = msg) }
                        }
                    }
                }
                return ActionExecutionResult(
                    true,
                    "Ho gaya Boss, Screenshot le liya hai, Gallery me save kar diya hai"
                )
            }
            "download_watch" -> {
                val cur = _uiState.value
                if (!cur.playStoreDownloadApp.isNullOrBlank() && !cur.playStoreDownloadCompleted) {
                    val spec = hardware.resolvePlayStoreAppSpec(cur.playStoreDownloadApp)
                    _uiState.update { it.copy(playStoreWatchActive = true) }
                    if (playStoreWatchJob?.isActive != true) {
                        startPlayStoreInstallWatcher(spec, hardware.isPackageInstalled(spec.packageName))
                    }
                    return ActionExecutionResult(true, "Theek hai Boss, hote hi bata dungi")
                }
                startDownloadWatch()
                return ActionExecutionResult(
                    true,
                    "Theek hai Boss, jaise hi Download complete hoga main bata dungi, aap aaram karo"
                )
            }
            "cancel_open_downloaded_app" -> {
                _uiState.update { it.copy(pendingOpenDownloadedApp = null) }
                return ActionExecutionResult(true, "Theek hai Boss, jab bolenge tab khol dungi")
            }
            "download_status" -> {
                val info = hardware.queryActiveDownloadProgress()
                _uiState.update {
                    it.copy(
                        downloadActive = info.active,
                        downloadProgressPercent = info.percent,
                        downloadFileName = info.title
                    )
                }
                val reply = when {
                    info.completed || info.percent >= 100 ->
                        "Boss, Download Complete Successfully ho gaya hai, check kar lijiye"
                    info.active ->
                        "Boss, abhi ${info.percent}% Download hua hai"
                    else ->
                        "Boss, abhi koi active download nahi dikh raha hai"
                }
                return ActionExecutionResult(true, reply)
            }
            "hide_zoya" -> {
                hardware.setAppHiddenFromLauncher(true)
                _uiState.update { it.copy(isHiddenMode = true) }
                persist()
                viewModelScope.launch {
                    delay(1200)
                    hardware.goToHomeScreen(activity)
                }
                return ActionExecutionResult(true, "Theek hai Boss, chhup gayi")
            }
            "unhide_zoya" -> {
                hardware.setAppHiddenFromLauncher(false)
                _uiState.update { it.copy(isHiddenMode = false) }
                persist()
                return ActionExecutionResult(true, "Aa gayi Boss, main yahin hu!")
            }
            "sos_emergency" -> {
                val sos = hardware.triggerSosEmergency(activity)
                _uiState.update {
                    it.copy(
                        sosEmergencyActive = true,
                        sosRecipientName = sos.recipientLabel,
                        sosLocationText = sos.locationText,
                        sosMapUrl = sos.mapUrl,
                        sosSmsSent = sos.smsSent,
                        sosWhatsappSent = sos.whatsappSent
                    )
                }
                return ActionExecutionResult(true, sos.spokenReply)
            }
        }
        if (action.startsWith("call_confirm_number:")) {
            val num = action.removePrefix("call_confirm_number:").trim()
            _uiState.update { it.copy(awaitingDialNumber = false, pendingCallConfirmNumber = num) }
            return ActionExecutionResult(true, "$num pe call kar du Boss?")
        }
        if (action.startsWith("call_direct:")) {
            val num = action.removePrefix("call_direct:").trim()
            _uiState.update { it.copy(awaitingDialNumber = false, pendingCallConfirmNumber = null) }
            return hardware.callDirectNumber(num, activity)
        }
        if (action.startsWith("vidmate_local:")) {
            val query = action.removePrefix("vidmate_local:").trim()
            if (!hardware.hasMediaReadPermission()) {
                (activity as? MainActivity)?.requestMediaPermissions()
            }
            val tracks = hardware.searchVidmateDownloads(query)
            return if (tracks.isNotEmpty()) {
                _uiState.update { it.copy(pendingVidmateOnlineQuery = null) }
                startMiniPlayerPlaylist(tracks, 0)
                ActionExecutionResult(true, "Mil gaya Boss, aapka downloaded gaana baja rahi hu")
            } else {
                _uiState.update { it.copy(pendingVidmateOnlineQuery = query) }
                ActionExecutionResult(false, "Boss, ye gaana download me nahi mila, online baja du kya?")
            }
        }
        if (action.startsWith("vidmate_online:")) {
            val query = action.removePrefix("vidmate_online:").trim()
            _uiState.update { it.copy(pendingVidmateOnlineQuery = null) }
            return hardware.openVidmateOnlineSearch(query, activity)
        }
        if (action.startsWith("youtube_search:")) {
            val query = action.removePrefix("youtube_search:").trim()
            val outcome = hardware.openYouTubeSearch(query, activity, isVideo = false)
            if (outcome.executed) {
                val queue = hardware.buildYouTubeSuggestions(query, isVideo = false)
                _uiState.update {
                    it.copy(
                        youtubePlayerQuery = query,
                        youtubePlayerMode = "music",
                        youtubeQueue = queue,
                        youtubeQueueIndex = 0
                    )
                }
            }
            return outcome
        }
        if (action.startsWith("play_video:")) {
            val query = action.removePrefix("play_video:").trim().ifBlank { "funny video" }
            val outcome = hardware.openYouTubeSearch(query, activity, isVideo = true)
            if (outcome.executed) {
                val queue = hardware.buildYouTubeSuggestions(query, isVideo = true)
                _uiState.update {
                    it.copy(
                        youtubePlayerQuery = query,
                        youtubePlayerMode = "video",
                        youtubeQueue = queue,
                        youtubeQueueIndex = 0
                    )
                }
            }
            return outcome
        }
        if (action.startsWith("play_store_download:")) {
            val rawApp = action.removePrefix("play_store_download:").trim()
            val spec = hardware.resolvePlayStoreAppSpec(rawApp)
            val wasAlreadyInstalled = hardware.isPackageInstalled(spec.packageName)
            hardware.openPlayStoreDownload(spec.appName, activity)
            val initialPct = if (wasAlreadyInstalled) 85 else 15
            _uiState.update {
                it.copy(
                    playStoreDownloadApp = spec.appName,
                    playStoreDownloadPackage = spec.packageName,
                    playStoreDownloadProgress = initialPct,
                    playStoreDownloadStatus = if (wasAlreadyInstalled) {
                        "Play Store khul gaya • Checking ${spec.appName}"
                    } else {
                        "Play Store khul gaya • Downloading ${spec.appName}"
                    },
                    playStoreWatchActive = true,
                    playStoreDownloadCompleted = false,
                    pendingOpenDownloadedApp = null,
                    downloadActive = true,
                    downloadFileName = spec.appName,
                    downloadProgressPercent = initialPct
                )
            }
            startPlayStoreInstallWatcher(spec, wasAlreadyInstalled)
            return ActionExecutionResult(
                true,
                "Yes Boss, abhi kar deti hu, ${spec.appName} download kar rahi hu"
            )
        }
        if (action.startsWith("app_lock:")) {
            val targetRaw = action.removePrefix("app_lock:").trim()
            val target = ZoyaCommandEngine.normalizeAppLockTarget(targetRaw)
            if (target.isNotBlank()) {
                _uiState.update { cur ->
                    val exists = cur.lockedApps.any { it.equals(target, ignoreCase = true) }
                    val updated = if (exists) cur.lockedApps else cur.lockedApps + target
                    ZoyaAccessibilityService.lockedAppNames = updated.map { it.lowercase(Locale.ROOT) }.toSet()
                    cur.copy(lockedApps = updated)
                }
                persist()
                return ActionExecutionResult(true, "Kar di hu Boss")
            }
        }
        if (action.startsWith("app_unlock:")) {
            val targetRaw = action.removePrefix("app_unlock:").trim()
            val targetLower = targetRaw.lowercase(Locale.ROOT)
            _uiState.update { cur ->
                val updated = cur.lockedApps.filterNot {
                    it.lowercase(Locale.ROOT) == targetLower ||
                        it.lowercase(Locale.ROOT).contains(targetLower) ||
                        targetLower.contains(it.lowercase(Locale.ROOT))
                }
                ZoyaAccessibilityService.lockedAppNames = updated.map { it.lowercase(Locale.ROOT) }.toSet()
                cur.copy(lockedApps = updated)
            }
            persist()
            return ActionExecutionResult(true, "Kar di hu Boss")
        }
        if (action.startsWith("open_downloaded_app:")) {
            val appName = action.removePrefix("open_downloaded_app:").trim()
            val lockedMatch = _uiState.value.lockedApps.firstOrNull {
                it.equals(appName, ignoreCase = true) ||
                    appName.lowercase(Locale.ROOT).contains(it.lowercase(Locale.ROOT)) ||
                    it.lowercase(Locale.ROOT).contains(appName.lowercase(Locale.ROOT))
            }
            if (lockedMatch != null) {
                return ActionExecutionResult(false, "Boss, $lockedMatch lock hai! Kholne ke liye bolo: $lockedMatch unlock kar do")
            }
            _uiState.update { it.copy(pendingOpenDownloadedApp = null) }
            return hardware.appOpener(appName, activity)
        }
        if (action.startsWith("open_app:")) {
            val appName = action.removePrefix("open_app:").trim()
            val lockedMatch = _uiState.value.lockedApps.firstOrNull {
                it.equals(appName, ignoreCase = true) ||
                    appName.lowercase(Locale.ROOT).contains(it.lowercase(Locale.ROOT)) ||
                    it.lowercase(Locale.ROOT).contains(appName.lowercase(Locale.ROOT))
            }
            if (lockedMatch != null) {
                return ActionExecutionResult(false, "Boss, $lockedMatch lock hai! Kholne ke liye bolo: $lockedMatch unlock kar do")
            }
            return hardware.appOpener(appName, activity)
        }
        if (action.startsWith("play_music:")) {
            val query = action.removePrefix("play_music:").trim()
            val localTracks = hardware.getPlayAllPhoneTracks(query, shuffleIfNoName = query.isBlank())
            if (localTracks.isNotEmpty()) {
                startMiniPlayerPlaylist(localTracks, 0)
                if (_uiState.value.miniPlayerPlaying) {
                    return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
                }
            }
            return if (query.isBlank() || isOfflineEffective(_uiState.value)) {
                hardware.playOfflineMusic(query, activity)
            } else {
                hardware.openMusicPlayer(query, activity)
            }
        }
        if (action == "stop_music") {
            closeMiniPlayer()
            closeYouTubePlayer()
            return hardware.stopExternalOrLocalMedia()
        }
        if (action == "next_song") {
            val cur = _uiState.value
            return when {
                cur.youtubeQueue.isNotEmpty() -> {
                    nextYouTubeQueueItem()
                    ActionExecutionResult(true, if (isOfflineEffective(cur)) "Chala di hu Boss" else "Ho gaya Boss, agla gaana chala diya")
                }
                cur.miniPlayerPlaylist.isNotEmpty() -> {
                    nextMiniPlayerTrack()
                    ActionExecutionResult(true, if (isOfflineEffective(cur)) "Chala di hu Boss" else "Ho gaya Boss, agla gaana chala diya")
                }
                else -> hardware.skipToNextMediaTrack()
            }
        }
        if (action.startsWith("save_user_name:")) {
            val cleanName = action.removePrefix("save_user_name:").trim()
            if (cleanName.isNotBlank()) {
                val formatted = cleanName.split(Regex("\\s+")).joinToString(" ") { w ->
                    w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                }
                _uiState.update { cur ->
                    val filtered = cur.memories.filterNot {
                        Regex("(?i)^(?:naam|user\\s+ka\\s+naam)\\s*:").containsMatchIn(it.fact)
                    }
                    cur.copy(
                        userName = formatted,
                        memories = listOf(MemoryFact("m_name_${System.currentTimeMillis()}", "Naam: $formatted", System.currentTimeMillis())) + filtered
                    )
                }
                persist()
                return ActionExecutionResult(true, "Theek hai $formatted Boss! Maine yaad rakh liya, aapka naam $formatted hai.")
            }
        }
        if (action.startsWith("set_battery_target:")) {
            val levels = action.removePrefix("set_battery_target:")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..100 }
                .distinct()
                .sorted()
            if (levels.isNotEmpty()) {
                val reply = setBatteryTargetsFromVoice(levels)
                return ActionExecutionResult(true, reply)
            }
        }

        val outcome = ZoyaCommandEngine.executeAction(
            action = action,
            hardware = hardware,
            activity = activity,
            onReminderAdded = { title, time -> addReminder(title, time, speakConfirmation = false) },
            onNavigateScreen = { screen -> navigateTo(screen) },
            onHardwareFlagChange = { flag, enabled ->
                when (flag) {
                    "torch" -> _uiState.update { it.copy(hardwareState = it.hardwareState.copy(torchEnabled = enabled)) }
                    "bluetooth" -> _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = enabled)) }
                    "wifi" -> _uiState.update { it.copy(hardwareState = it.hardwareState.copy(wifiEnabled = enabled)) }
                    "hide_mode" -> {
                        _uiState.update { it.copy(isHiddenMode = enabled) }
                        persist()
                    }
                    "lock_overlay" -> if (enabled) {
                        viewModelScope.launch {
                            delay(350)
                            _uiState.update { it.copy(isPhoneLocked = true) }
                        }
                    }
                }
            },
            touchControlEnabled = _uiState.value.touchControlEnabled
        )

        if (action == "brightness_full") {
            _uiState.update { it.copy(hardwareState = it.hardwareState.copy(brightness = 1.0f)) }
        } else if (action == "brightness_low") {
            _uiState.update { it.copy(hardwareState = it.hardwareState.copy(brightness = 0.25f)) }
        }

        if (action == "touch_confirm_tap" || action == "touch_cancel_tap" || action == "touch_pointer_hide") {
            _uiState.update {
                it.copy(
                    touchPendingTapLabel = null,
                    touchPointerVisible = ZoyaAccessibilityService.instance?.isScreenPointerVisible() == true
                )
            }
        } else if ((action.startsWith("touch_prepare_tap:") || action == "touch_prepare_send") && outcome.executed) {
            val lbl = if (action == "touch_prepare_send") "Send" else action.removePrefix("touch_prepare_tap:").trim().ifBlank { "Yahan" }
            _uiState.update {
                it.copy(
                    touchPendingTapLabel = lbl,
                    touchPointerVisible = true
                )
            }
        } else if ((action == "touch_pointer_show" || action.startsWith("touch_pointer_move:") || action.startsWith("touch_type:")) && outcome.executed) {
            _uiState.update { it.copy(touchPointerVisible = true) }
        }

        return outcome
    }

    // Auto Care Mission + Persona Auto Talk
    fun setAutoCareEnabled(enabled: Boolean, speakFeedback: Boolean = false) {
        _uiState.update {
            it.copy(
                autoCareEnabled = enabled,
                autoCareWarningStage = if (!enabled) 0 else it.autoCareWarningStage
            )
        }
        if (!enabled) {
            autoCareContinueTestJob?.cancel()
            autoCareLastWarningTestJob?.cancel()
        }
        persist()
        AutoCareService.syncService(getApplication(), enabled)
        if (speakFeedback) {
            val msg = if (enabled) {
                "Auto Care Mission ON ho gaya Boss! Ab aapki aankhon aur sehat ka poora dhyan rakhungi."
            } else {
                "Auto Care Mission OFF kar diya Boss."
            }
            speakText(msg)
        }
    }

    fun setAutoCareReminderEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoCareReminderEnabled = enabled) }
        persist()
    }

    fun setAutoCareNight11PmEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoCareNight11PmEnabled = enabled) }
        persist()
    }

    fun setAutoCareScreenAutoOffEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoCareScreenAutoOffEnabled = enabled) }
        persist()
    }

    fun setAutoCareThresholdMinutes(minutes: Int) {
        val clean = if (minutes in listOf(30, 45, 60)) minutes else 45
        _uiState.update { it.copy(autoCareThresholdMinutes = clean) }
        persist()
    }

    fun onAutoCareStateFromService(
        continuousMinutes: Int,
        stage: Int,
        title: String,
        message: String,
        personaLabel: String,
        isNightTrigger: Boolean,
        breakLockUntilMs: Long
    ) {
        _uiState.update { cur ->
            cur.copy(
                autoCareContinuousMinutes = continuousMinutes.coerceAtLeast(0),
                autoCareWarningStage = stage,
                autoCareWarningTitle = if (title.isNotBlank()) title else cur.autoCareWarningTitle,
                autoCareWarningMessage = if (message.isNotBlank()) message else cur.autoCareWarningMessage,
                autoCareWarningPersonaName = if (personaLabel.isNotBlank()) personaLabel else cur.autoCareWarningPersonaName,
                autoCareIsNightTrigger = isNightTrigger,
                autoCareBreakLockUntilMs = breakLockUntilMs,
                lastLiveReply = if (stage > 0 && message.isNotBlank()) message else cur.lastLiveReply,
                voiceBanner = if (stage > 0 && message.isNotBlank()) {
                    com.example.data.VoiceOverlayBanner("Auto Care", message, true)
                } else cur.voiceBanner
            )
        }
    }

    fun onAutoCareTakeBreak() {
        isAutoCareTestFlow = false
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        AutoCareService.sendAction(getApplication(), AutoCareService.ACTION_USER_TAKE_BREAK)
        val reply = AutoCarePersonaHelper.BREAK_CONFIRM_SPEECH
        _uiState.update {
            it.copy(
                autoCareWarningStage = 0,
                autoCareContinuousMinutes = 0,
                autoCareBreakLockUntilMs = 0L,
                lastLiveReply = reply,
                voiceBanner = com.example.data.VoiceOverlayBanner("5 Min Break", reply, true)
            )
        }
        speakText(reply)
    }

    fun onAutoCareContinue() {
        AutoCareService.sendAction(getApplication(), AutoCareService.ACTION_USER_CONTINUE)
        val wasFromTest = isAutoCareTestFlow
        isAutoCareTestFlow = false
        _uiState.update { it.copy(autoCareWarningStage = 0) }
        if (wasFromTest) {
            autoCareContinueTestJob?.cancel()
            autoCareContinueTestJob = viewModelScope.launch {
                delay(10_000L)
                triggerAutoCareLastWarning(isTest = true)
            }
        }
    }

    fun dismissAutoCareBreakLock() {
        isAutoCareTestFlow = false
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        AutoCareService.sendAction(getApplication(), AutoCareService.ACTION_DISMISS_BREAK_LOCK)
        _uiState.update {
            it.copy(
                autoCareBreakLockUntilMs = 0L,
                autoCareWarningStage = 0,
                autoCareContinuousMinutes = 0
            )
        }
    }

    fun resetAutoCareTimer() {
        isAutoCareTestFlow = false
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        AutoCareService.sendAction(getApplication(), AutoCareService.ACTION_RESET_TIMER)
        _uiState.update {
            it.copy(
                autoCareContinuousMinutes = 0,
                autoCareWarningStage = 0,
                autoCareBreakLockUntilMs = 0L
            )
        }
    }

    fun triggerAutoCareTestWarning(forceNightCare: Boolean = false) {
        val state = _uiState.value
        val speech = AutoCarePersonaHelper.getAutoCareSpeech(
            selectedMoodId = state.selectedMoodId,
            thresholdMinutes = state.autoCareThresholdMinutes,
            forceNightCare = forceNightCare
        )
        val title = if (forceNightCare || speech.isNightWindow) "Night Care • Break Le Lo Boss?" else "Break Le Lo Boss?"
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        isAutoCareTestFlow = true

        _uiState.update {
            it.copy(
                autoCareWarningStage = 1,
                autoCareWarningTitle = title,
                autoCareWarningMessage = speech.message,
                autoCareWarningPersonaName = speech.effectivePersonaLabel,
                autoCareIsNightTrigger = forceNightCare || speech.isNightWindow,
                lastLiveReply = speech.message,
                voiceBanner = com.example.data.VoiceOverlayBanner("Auto Care • ${speech.effectivePersonaLabel}", speech.message, true)
            )
        }
        speakText(speech.message)
    }

    fun triggerAutoCareLastWarning(isTest: Boolean = true) {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(AutoCarePersonaHelper.resolvePersonaId(state.selectedMoodId))
        val msg = AutoCarePersonaHelper.LAST_WARNING_SPEECH
        _uiState.update {
            it.copy(
                autoCareWarningStage = 2,
                autoCareWarningTitle = if (isTest) "Last Warning (Test) • 1 Min Left!" else "Last Warning • 1 Min Left!",
                autoCareWarningMessage = msg,
                autoCareWarningPersonaName = "${mood.emoji} ${mood.name}",
                lastLiveReply = msg,
                voiceBanner = com.example.data.VoiceOverlayBanner("Last Warning Boss!", msg, true)
            )
        }
        speakText(msg)
        autoCareLastWarningTestJob?.cancel()
        autoCareLastWarningTestJob = viewModelScope.launch {
            delay(if (isTest) 12_000L else 60_000L)
            if (_uiState.value.autoCareWarningStage == 2) {
                triggerAutoCareForcedBreakNow()
            }
        }
    }

    fun triggerAutoCareForcedBreakNow() {
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        val state = _uiState.value
        if (!state.autoCareScreenAutoOffEnabled) {
            val speech = AutoCarePersonaHelper.getAutoCareSpeech(
                selectedMoodId = state.selectedMoodId,
                thresholdMinutes = state.autoCareThresholdMinutes
            )
            _uiState.update {
                it.copy(
                    autoCareWarningStage = 0,
                    lastLiveReply = speech.message,
                    voiceBanner = com.example.data.VoiceOverlayBanner("Auto Care Voice Reminder", speech.message, true)
                )
            }
            speakText(speech.message)
            return
        }

        val lockUntil = System.currentTimeMillis() + 5 * 60_000L
        val speakMsg = AutoCarePersonaHelper.SCREEN_OFF_SPEECH
        _uiState.update {
            it.copy(
                autoCareWarningStage = 0,
                autoCareContinuousMinutes = 0,
                autoCareBreakLockUntilMs = lockUntil,
                lastLiveReply = speakMsg,
                voiceBanner = com.example.data.VoiceOverlayBanner("Break Time Boss!", AutoCarePersonaHelper.BREAK_LOCK_TEXT, true)
            )
        }
        speakText(speakMsg)
        viewModelScope.launch {
            delay(1800L)
            hardware.lockPhoneWithAccessibility()
        }
    }

    override fun onCleared() {
        super.onCleared()
        reminderWatcherJob?.cancel()
        downloadWatcherJob?.cancel()
        playStoreWatchJob?.cancel()
        autoCareContinueTestJob?.cancel()
        autoCareLastWarningTestJob?.cancel()
        ZoyaReminderReceiver.stopAlarmRingtone()
        hardware.unregisterNetworkCallback(networkCallback)
        networkCallback = null
        hardware.stopFindMyPhone()
        hardware.stopLocalMediaPlayer()
        hardware.release()
    }
}
