package com.example.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiClient
import com.example.data.ApiKeyStatus
import com.example.data.AppScreen
import com.example.data.AutoReplyRule
import com.example.data.ChatMessage
import com.example.data.EdgeStyle
import com.example.data.IntruderLog
import com.example.data.MemoryFact
import com.example.data.ReminderItem
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaUiState
import com.example.system.DeviceHardwareHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ZoyaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = ZoyaPreferences(application)
    private val gemini = GeminiClient()
    val hardware = DeviceHardwareHelper(application)

    private val backStack = ArrayDeque<AppScreen>()
    private val _uiState = MutableStateFlow(ZoyaUiState())
    val uiState: StateFlow<ZoyaUiState> = _uiState.asStateFlow()

    init {
        hardware.initTts { speaking ->
            _uiState.update { it.copy(isSpeaking = speaking) }
        }
        viewModelScope.launch {
            val loaded = prefs.stateFlow.first()
            val hasSavedKey = loaded.geminiApiKey.isNotBlank()
            _uiState.update {
                loaded.copy(
                    currentScreen = AppScreen.HOME,
                    permissionGrantedMap = hardware.checkAllPermissions(),
                    apiKeyStatus = if (hasSavedKey) ApiKeyStatus.WORKING else ApiKeyStatus.UNSET,
                    apiKeyStatusMessage = if (hasSavedKey) "Working • Saved on this phone." else "No key to check."
                )
            }
        }
    }

    private fun persist() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            prefs.saveSettings(snapshot)
        }
    }

    fun refreshPermissions() {
        _uiState.update { it.copy(permissionGrantedMap = hardware.checkAllPermissions()) }
    }

    fun navigateTo(screen: AppScreen) {
        val current = _uiState.value.currentScreen
        if (current != screen) {
            backStack.addLast(current)
            _uiState.update { it.copy(currentScreen = screen, apiErrorBanner = null) }
        }
    }

    fun navigateBack(): Boolean {
        if (_uiState.value.touchGuardAlarmActive) {
            dismissTouchGuardAlarm()
            return true
        }
        if (_uiState.value.incomingCallActive) {
            dismissIncomingCall()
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
    }

    fun selectMood(moodId: String) {
        val mood = ZoyaCatalogs.getMood(moodId)
        _uiState.update { it.copy(selectedMoodId = moodId) }
        persist()
        speakText(mood.sampleGreeting)
    }

    fun selectLanguage(lang: TalkLanguage) {
        _uiState.update { it.copy(selectedLanguage = lang) }
        persist()
    }

    fun toggleWakeWord() {
        val next = !_uiState.value.wakeWordEnabled
        _uiState.update { it.copy(wakeWordEnabled = next) }
        persist()
        if (next) {
            val charName = _uiState.value.assistantName.ifBlank { "Zoya" }
            speakText("Hey $charName wake word ab active hai.")
        }
    }

    fun setFastMode(enabled: Boolean) {
        _uiState.update { it.copy(fastMode = enabled) }
        persist()
    }

    fun selectModel(model: String) {
        _uiState.update { it.copy(selectedModel = model) }
        persist()
    }

    fun setGeminiApiKey(key: String) {
        val clean = key.trim()
        if (clean.isBlank()) {
            _uiState.update {
                it.copy(
                    geminiApiKey = "",
                    apiKeyStatus = ApiKeyStatus.UNSET,
                    apiKeyStatusMessage = "No key to check.",
                    apiErrorBanner = null
                )
            }
            persist()
            return
        }

        _uiState.update {
            it.copy(
                geminiApiKey = clean,
                apiKeyStatus = ApiKeyStatus.CHECKING,
                apiKeyStatusMessage = "Checking Gemini API key...",
                apiErrorBanner = null
            )
        }
        persist()

        viewModelScope.launch {
            val (ok, msg) = gemini.verifyApiKey(clean)
            if (_uiState.value.geminiApiKey == clean) {
                _uiState.update {
                    it.copy(
                        apiKeyStatus = if (ok) ApiKeyStatus.WORKING else ApiKeyStatus.INVALID,
                        apiKeyStatusMessage = msg
                    )
                }
            }
        }
    }

    fun setVoiceSettings(rate: Float, pitch: Float) {
        _uiState.update { it.copy(cuteVoiceEnabled = false, speechRate = rate, speechPitch = pitch) }
        persist()
    }

    fun setCuteVoiceEnabled(enabled: Boolean) {
        val lang = _uiState.value.selectedLanguage
        val isHindiOrUrdu = lang == TalkLanguage.HINDI || lang == TalkLanguage.URDU
        _uiState.update {
            it.copy(
                cuteVoiceEnabled = enabled,
                speechRate = if (enabled) (if (isHindiOrUrdu) 0.88f else 0.94f) else it.speechRate,
                speechPitch = if (enabled) (if (isHindiOrUrdu) 1.06f else 1.10f) else it.speechPitch
            )
        }
        persist()
    }

    fun setNaturalPauseEnabled(enabled: Boolean) {
        _uiState.update { it.copy(naturalPauseEnabled = enabled) }
        persist()
    }

    fun set3DOrb(enabled: Boolean) {
        _uiState.update { it.copy(orb3DEnabled = enabled) }
        persist()
    }

    fun setFloatingOrbOverlay(enabled: Boolean) {
        _uiState.update { it.copy(floatingOrbOverlay = enabled) }
        persist()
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

    fun sendMessage(text: String, activity: Activity? = null, speakReply: Boolean = true) {
        val clean = text.trim()
        if (clean.isBlank()) return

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

        val immediateAction = detectLocalCommand(clean)
        if (immediateAction != null) {
            val outcome = executeAction(immediateAction, activity)
            val replyText = outcome.reply
            val aiMsg = ChatMessage(
                id = "a_${System.currentTimeMillis()}",
                isUser = false,
                text = replyText,
                timestamp = System.currentTimeMillis(),
                moodName = mood.name,
                actionBadge = immediateAction
            )
            _uiState.update {
                it.copy(
                    isThinking = false,
                    chatMessages = it.chatMessages + aiMsg,
                    lastLiveReply = replyText,
                    voiceBanner = com.example.data.VoiceOverlayBanner(clean, replyText, true)
                )
            }
            persist()
            if (speakReply) {
                speakText(replyText)
            }
            return
        }

        viewModelScope.launch {
            val result = gemini.chatWithZoya(
                userText = clean,
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                memories = state.memories,
                history = state.chatMessages,
                model = state.selectedModel,
                fastMode = state.fastMode,
                apiKeyOverride = state.geminiApiKey
            )

            if (result.error != null) {
                val fallbackAction = detectLocalCommand(clean)
                val replyText = if (fallbackAction != null) {
                    executeAction(fallbackAction, activity).reply
                } else {
                    result.error
                }
                val aiMsg = ChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = replyText,
                    timestamp = System.currentTimeMillis(),
                    moodName = mood.name,
                    actionBadge = fallbackAction
                )
                _uiState.update {
                    it.copy(
                        isThinking = false,
                        chatMessages = it.chatMessages + aiMsg,
                        lastLiveReply = replyText,
                        apiErrorBanner = if (fallbackAction == null) result.error else null
                    )
                }
                if (fallbackAction != null && speakReply) speakText(replyText)
                persist()
                return@launch
            }

            var finalReply = result.reply
            val actionTag = result.action ?: detectLocalCommand(clean)
            if (actionTag != null) {
                val outcome = executeAction(actionTag, activity)
                finalReply = if (!outcome.executed || finalReply.isBlank()) {
                    outcome.reply
                } else {
                    outcome.reply
                }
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
            if (speakReply) {
                speakText(finalReply)
            }
        }
    }

    fun startVoiceCapture(activity: Activity? = null) {
        val state = _uiState.value
        if (state.isListening) {
            hardware.stopListening()
            _uiState.update { it.copy(isListening = false) }
            return
        }
        hardware.stopSpeaking()
        _uiState.update { it.copy(isListening = true, apiErrorBanner = null, lastLiveTranscript = "Sun rahi hoon...") }
        hardware.startListening(
            language = state.selectedLanguage,
            onPartial = { partial ->
                _uiState.update { it.copy(lastLiveTranscript = partial) }
            },
            onResult = { spoken ->
                _uiState.update { it.copy(isListening = false, lastLiveTranscript = spoken) }
                if (_uiState.value.isPhoneLocked) {
                    tryVoiceUnlock(spoken)
                } else {
                    sendMessage(spoken, activity, speakReply = true)
                }
            },
            onError = { err ->
                _uiState.update { it.copy(isListening = false, apiErrorBanner = err) }
            }
        )
    }

    fun analyzeImageBytes(jpegBytes: ByteArray, prompt: String, onDone: (String) -> Unit) {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        _uiState.update { it.copy(isThinking = true, apiErrorBanner = null) }
        viewModelScope.launch {
            val result = gemini.analyzeImageWithZoya(
                jpegBytes = jpegBytes,
                prompt = prompt,
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                model = state.selectedModel,
                apiKeyOverride = state.geminiApiKey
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

    fun playGoodMorningBriefing() {
        val state = _uiState.value
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        val remindersText = state.reminders.filter { it.enabled }
            .joinToString(", ") { "${it.title} at ${it.timeText}" }
            .ifBlank { "No pending reminders today" }

        _uiState.update { it.copy(isThinking = true, apiErrorBanner = null) }
        viewModelScope.launch {
            val result = gemini.generateMorningBriefing(
                userName = state.userName,
                assistantName = state.assistantName,
                mood = mood,
                language = state.selectedLanguage,
                remindersText = remindersText,
                model = state.selectedModel,
                apiKeyOverride = state.geminiApiKey
            )
            _uiState.update { it.copy(isThinking = false) }
            val text = if (result.error != null) {
                "Good morning ${state.userName}! Aaj mausam 24°C aur saaf hai. Aapke tasks: $remindersText."
            } else {
                result.reply
            }
            _uiState.update { it.copy(lastLiveReply = text) }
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
            naturalPauseEnabled = s.naturalPauseEnabled
        )
    }

    fun speakCute(text: String, lang: String) {
        val s = _uiState.value
        hardware.speakCute(
            text = text,
            lang = lang,
            naturalPauseEnabled = s.naturalPauseEnabled
        )
    }

    fun dismissVoiceBanner() {
        _uiState.update { it.copy(voiceBanner = null) }
    }

    // Hardware & Device Controls
    fun toggleWifi() {
        val next = !_uiState.value.hardwareState.wifiEnabled
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(wifiEnabled = next)) }
        hardware.openWifiSettings()
    }

    fun toggleBluetooth() {
        val next = !_uiState.value.hardwareState.bluetoothEnabled
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = next)) }
        val msg = if (next) "Bluetooth on kar diya." else "Bluetooth band kar diya."
        showDeviceActionBanner("Bluetooth ${if (next) "on" else "off"} karo", msg)
    }

    fun toggleTorch() {
        val next = !_uiState.value.hardwareState.torchEnabled
        hardware.setTorch(next)
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(torchEnabled = next)) }
        val msg = if (next) "Torch on kar di." else "Torch band kar di."
        showDeviceActionBanner("Torch ${if (next) "on" else "off"} karo", msg)
    }

    fun toggleSound() {
        val next = !_uiState.value.hardwareState.soundOn
        hardware.setRingerSound(next)
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(soundOn = next)) }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.hardwareState.darkMode
        _uiState.update { it.copy(hardwareState = it.hardwareState.copy(darkMode = next)) }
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

    // Touch Guard Anti-Theft
    fun toggleTouchGuard() {
        val arm = !_uiState.value.touchGuardArmed
        _uiState.update { it.copy(touchGuardArmed = arm) }
        if (arm) {
            speakText("Touch Guard active hai. Agar kisi ne phone chhua toh alarm bajega.")
            hardware.armTouchGuard { gForce ->
                if (_uiState.value.touchGuardArmed && !_uiState.value.touchGuardAlarmActive) {
                    triggerTouchGuardAlarm(gForce)
                }
            }
        } else {
            hardware.disarmTouchGuard()
            _uiState.update { it.copy(touchGuardAlarmActive = false) }
            speakText("Touch Guard off kar diya.")
        }
    }

    fun simulateTouchGuardTrigger() {
        triggerTouchGuardAlarm(4.8f)
    }

    private fun triggerTouchGuardAlarm(gForce: Float) {
        val newLog = IntruderLog(
            id = "intr_${System.currentTimeMillis()}",
            timestamp = System.currentTimeMillis(),
            detail = "Phone movement detected (Touch Guard)",
            gForce = gForce
        )
        _uiState.update {
            it.copy(
                touchGuardAlarmActive = true,
                intruderLogs = (listOf(newLog) + it.intruderLogs).take(30)
            )
        }
        persist()
        hardware.startSiren(viewModelScope)
    }

    fun dismissTouchGuardAlarm() {
        hardware.stopSiren()
        _uiState.update { it.copy(touchGuardAlarmActive = false, touchGuardArmed = false) }
        hardware.disarmTouchGuard()
    }

    // Call Assistant
    fun setCallAssistant(enabled: Boolean, autoAnswer: Boolean) {
        _uiState.update {
            it.copy(callAssistantEnabled = enabled, callAutoAnswerSpeaker = autoAnswer)
        }
        persist()
    }

    fun triggerTestIncomingCall(callerName: String = "Ammi", number: String = "+92 300 4829104") {
        _uiState.update {
            it.copy(
                incomingCallActive = true,
                incomingCallerName = callerName,
                incomingCallerNumber = number
            )
        }
        speakText("$callerName ki call aa rahi hai. Utha lo ya kaat do?")
    }

    fun acceptIncomingCall() {
        val caller = _uiState.value.incomingCallerName
        _uiState.update { it.copy(incomingCallActive = false) }
        speakText("$caller ki call speaker par utha li hai.")
    }

    fun dismissIncomingCall() {
        val caller = _uiState.value.incomingCallerName
        _uiState.update { it.copy(incomingCallActive = false) }
        speakText("$caller ki call kaat di.")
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
        _uiState.update { it.copy(isPhoneLocked = true) }
        speakText("Lock kar diya. Bye jaan!")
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
        val item = MemoryFact("m_${System.currentTimeMillis()}", fact, System.currentTimeMillis())
        _uiState.update { it.copy(memories = listOf(item) + it.memories) }
    }

    fun deleteMemory(id: String) {
        _uiState.update { it.copy(memories = it.memories.filterNot { m -> m.id == id }) }
        persist()
    }

    // Reminders
    fun addReminder(title: String, timeText: String) {
        if (title.isBlank()) return
        val item = ReminderItem("r_${System.currentTimeMillis()}", title.trim(), timeText.ifBlank { "08:00 PM" }, true)
        _uiState.update { it.copy(reminders = listOf(item) + it.reminders) }
        persist()
    }

    fun toggleReminder(id: String) {
        _uiState.update { state ->
            state.copy(reminders = state.reminders.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
        }
        persist()
    }

    fun deleteReminder(id: String) {
        _uiState.update { it.copy(reminders = it.reminders.filterNot { r -> r.id == id }) }
        persist()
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

    fun clearChatHistory() {
        _uiState.update { it.copy(chatMessages = emptyList()) }
        persist()
    }

    private fun detectLocalCommand(input: String): String? {
        val raw = input.trim()
        val lower = raw.lowercase()

        // 1. YouTube song/video search: "YouTube pe [song] chalao"
        if (lower.contains("youtube") && (
                lower.contains("chalao") || lower.contains("bajao") || lower.contains("lagao") ||
                    lower.contains("play") || lower.contains("search") || lower.contains("pe ") || lower.contains("par ")
                )
        ) {
            val query = raw
                .replace(Regex("(?i)\\b(youtube|yt|pe|par|on|per|chalao|chala|bajao|baja|lagao|laga|play|search|karo|kar|do|song|video|gaana|please|zara)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (query.isNotBlank()) return "youtube_search:$query"
        }

        // 2. Google search: "Google pe search karo [query]"
        if (lower.contains("google") && (lower.contains("search") || lower.contains("pe ") || lower.contains("par ") || lower.contains("karo"))) {
            val query = raw
                .replace(Regex("(?i)\\b(google|pe|par|on|search|karo|kar|do|please|zara|for|about)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (query.isNotBlank()) return "google_search:$query"
        }

        // 3. Music / Spotify: "gaana bajao", "play music", "Spotify pe ... chalao"
        if (lower.contains("gaana bajao") || lower.contains("gana bajao") || lower.contains("play music") ||
            lower.contains("music chalao") || lower.contains("song chalao") || lower.contains("song bajao") ||
            (lower.contains("spotify") && (lower.contains("chalao") || lower.contains("play") || lower.contains("bajao")))
        ) {
            val query = raw
                .replace(Regex("(?i)\\b(spotify|youtube music|yt music|pe|par|on|gaana|gana|music|song|chalao|bajao|play|karo|lagao|do|please)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return "play_music:$query"
        }

        // 4. Flashlight / Torch
        if (lower.contains("torch on") || lower.contains("flashlight on") || lower.contains("torch jalao") || lower.contains("light on")) {
            return "torch_on"
        }
        if (lower.contains("torch off") || lower.contains("torch band") || lower.contains("flashlight off") || lower.contains("light off")) {
            return "torch_off"
        }

        // 5. Alarm: "alarm lagao", "7 baje alarm set karo"
        if (lower.contains("alarm")) {
            val timeMatch = Regex("(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|subah|shaam|raat)?)").find(lower)
            val timePart = timeMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
            return "alarm:$timePart:Zoya Alarm"
        }

        // 6. Calling: "call Mumma", "Papa ko call karo"
        if (Regex("(?i)\\b(call|phone lagao|phone karo|call karo|call milao)\\b").containsMatchIn(lower)) {
            val target = raw
                .replace(Regex("(?i)\\b(call|phone|lagao|laga|milao|mila|karo|kar|do|ko|to|please|zara|bhai|lagana)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (target.isNotBlank()) return "call:$target"
        }

        // 7. WhatsApp messaging: "WhatsApp karo Papa ko hello"
        if (lower.contains("whatsapp") && (
                lower.contains("karo") || lower.contains("bhejo") || lower.contains("send") ||
                    lower.contains("message") || lower.contains("msg") || lower.contains("chat")
                )
        ) {
            val afterWa = raw
                .replace(Regex("(?i)\\b(whatsapp|karo|kar|do|send|bhejo|message|msg|chat|to|please|zara)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (afterWa.isNotBlank()) {
                val koParts = afterWa.split(Regex("(?i)\\s+ko\\s+"), limit = 2)
                return if (koParts.size == 2) {
                    "whatsapp:${koParts[0].trim()}:${koParts[1].trim()}"
                } else {
                    val words = afterWa.split(Regex("\\s+"), limit = 2)
                    val recipient = words.getOrNull(0).orEmpty()
                    val msg = words.getOrNull(1).orEmpty()
                    "whatsapp:$recipient:$msg"
                }
            }
            return "open_app:whatsapp"
        }

        // 8. Live Camera (internal Zoya screen) vs App Opening
        if (lower.contains("live camera") || lower.contains("zoya camera")) {
            return "open_live_camera"
        }
        if (lower.contains("whiteboard")) {
            return "open_whiteboard"
        }

        // 9. App Opening: YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify
        val knownAppNames = listOf(
            "youtube music", "yt music", "play store", "playstore", "google maps",
            "youtube", "instagram", "insta", "whatsapp", "chrome", "maps",
            "camera", "gallery", "photos", "settings", "setting", "gmail",
            "facebook", "spotify", "telegram"
        )
        val hasOpenVerb = Regex("(?i)\\b(open|kholo|khol|chalao|launch|start)\\b").containsMatchIn(lower)
        val matchedKnownApp = knownAppNames.firstOrNull { app ->
            Regex("(?i)\\b${Regex.escape(app)}\\b").containsMatchIn(lower)
        }
        if (matchedKnownApp != null && (hasOpenVerb || lower == matchedKnownApp)) {
            return "open_app:$matchedKnownApp"
        }
        if (hasOpenVerb) {
            val genericApp = raw
                .replace(Regex("(?i)\\b(open|kholo|khol|do|karo|chalao|launch|start|app|please|zara)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (genericApp.isNotBlank()) return "open_app:$genericApp"
        }

        // 10. System toggles
        return when {
            lower.contains("bluetooth off") || lower.contains("bluetooth band") -> "bluetooth_off"
            lower.contains("bluetooth on") -> "bluetooth_on"
            lower.contains("wifi off") || lower.contains("wi-fi off") -> "wifi_off"
            lower.contains("wifi on") || lower.contains("wi-fi on") -> "wifi_on"
            lower.contains("brightness full") || lower.contains("brightness max") -> "brightness_full"
            lower.contains("brightness low") || lower.contains("brightness kam") -> "brightness_low"
            lower.contains("lock kar do") || lower.contains("phone lock") -> "lock_phone"
            lower.contains("touch guard on") -> "touch_guard_on"
            lower.contains("touch guard off") -> "touch_guard_off"
            else -> null
        }
    }

    private fun executeAction(action: String, activity: Activity?): com.example.system.ActionExecutionResult {
        return when {
            action == "torch_on" -> {
                val ok = hardware.setTorch(true)
                if (ok) {
                    _uiState.update { it.copy(hardwareState = it.hardwareState.copy(torchEnabled = true)) }
                    com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Torch on kar di!")
                } else {
                    com.example.system.ActionExecutionResult(false, "Boss, is device mein flashlight available nahi hai.")
                }
            }
            action == "torch_off" -> {
                val ok = hardware.setTorch(false)
                if (ok) {
                    _uiState.update { it.copy(hardwareState = it.hardwareState.copy(torchEnabled = false)) }
                    com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Torch band kar di!")
                } else {
                    com.example.system.ActionExecutionResult(false, "Boss, flashlight off nahi ho payi.")
                }
            }
            action == "bluetooth_on" -> {
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = true)) }
                hardware.openBluetoothSettings()
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Bluetooth settings khol di hain!")
            }
            action == "bluetooth_off" -> {
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(bluetoothEnabled = false)) }
                hardware.openBluetoothSettings()
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Bluetooth band karne ke liye settings khol di!")
            }
            action == "wifi_on" || action == "wifi_off" -> {
                val on = action == "wifi_on"
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(wifiEnabled = on)) }
                hardware.openWifiSettings()
                com.example.system.ActionExecutionResult(
                    true,
                    if (on) "Ho gaya Boss, Wi-Fi panel khol diya!" else "Ho gaya Boss, Wi-Fi band karne ka panel khol diya!"
                )
            }
            action == "brightness_full" -> {
                hardware.setBrightness(activity, 1.0f)
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(brightness = 1.0f)) }
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Brightness full kar di hai!")
            }
            action == "brightness_low" -> {
                hardware.setBrightness(activity, 0.25f)
                _uiState.update { it.copy(hardwareState = it.hardwareState.copy(brightness = 0.25f)) }
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Brightness kam kar di hai!")
            }
            action == "lock_phone" -> {
                val systemLocked = hardware.lockPhoneWithAccessibility()
                if (!systemLocked) {
                    viewModelScope.launch {
                        delay(350)
                        _uiState.update { it.copy(isPhoneLocked = true) }
                    }
                }
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, phone lock kar diya!")
            }
            action == "touch_guard_on" -> {
                if (!_uiState.value.touchGuardArmed) toggleTouchGuard()
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Touch Guard active kar diya!")
            }
            action == "touch_guard_off" -> {
                if (_uiState.value.touchGuardArmed) toggleTouchGuard()
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Touch Guard band kar diya!")
            }
            action == "edge_lighting_on" -> {
                setEdgeLighting(enabled = true)
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Edge lighting on kar di!")
            }
            action == "edge_lighting_off" -> {
                setEdgeLighting(enabled = false)
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Edge lighting off kar di!")
            }
            action == "open_live_camera" -> {
                navigateTo(AppScreen.LIVE_CAMERA)
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Live camera khol diya!")
            }
            action == "open_camera" -> {
                hardware.openApp("camera", activity)
            }
            action == "open_whiteboard" -> {
                navigateTo(AppScreen.WHITEBOARD)
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, Whiteboard khol diya!")
            }
            action.startsWith("open_app:") -> {
                val appName = action.removePrefix("open_app:").trim()
                hardware.openApp(appName, activity)
            }
            action.startsWith("youtube_search:") -> {
                val query = action.removePrefix("youtube_search:").trim()
                hardware.openYouTubeSearch(query, activity)
            }
            action.startsWith("play_music:") -> {
                val query = action.removePrefix("play_music:").trim()
                hardware.openMusicPlayer(query, activity)
            }
            action.startsWith("google_search:") -> {
                val query = action.removePrefix("google_search:").trim()
                hardware.openGoogleSearch(query, activity)
            }
            action.startsWith("alarm:") -> {
                val parts = action.removePrefix("alarm:").split(":", limit = 2)
                val time = parts.getOrNull(0)?.trim().orEmpty()
                val title = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Zoya Alarm" }
                if (time.isNotBlank()) {
                    addReminder(title, time)
                }
                hardware.setAlarmClock(time, title, activity)
            }
            action.startsWith("whatsapp:") -> {
                val parts = action.removePrefix("whatsapp:").split(":", limit = 2)
                val recipient = parts.getOrNull(0)?.trim().orEmpty()
                val msg = parts.getOrNull(1)?.trim().orEmpty()
                hardware.sendWhatsApp(recipient, msg, activity)
            }
            action.startsWith("call:") -> {
                val target = action.removePrefix("call:").trim()
                hardware.callContact(target, activity)
            }
            action.startsWith("reminder:") -> {
                val parts = action.split(":", limit = 3)
                val time = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "08:00 PM" }
                val title = parts.getOrNull(2)?.trim().orEmpty().ifBlank { "Reminder" }
                addReminder(title, time)
                com.example.system.ActionExecutionResult(true, "Ho gaya Boss, $time ke liye reminder set kar diya: $title")
            }
            else -> com.example.system.ActionExecutionResult(false, "Boss, yeh action abhi supported nahi hai.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        hardware.release()
    }
}
