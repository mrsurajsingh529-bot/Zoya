package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "zoya_ai_prefs")

data class VoiceConfigSnapshot(
    val geminiTtsEnabled: Boolean = true,
    val systemVoiceHindiEnabled: Boolean = false,
    val voiceName: String = ZoyaPreferences.DEFAULT_VOICE_NAME,
    val preferredTtsVoiceName: String = "",
    val personality: String = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
    val tone: String = ZoyaPreferences.DEFAULT_VOICE_TONE,
    val speechRate: Float = ZoyaPreferences.DEFAULT_SPEECH_RATE,
    val speechPitch: Float = ZoyaPreferences.DEFAULT_SPEECH_PITCH,
    val cuteVoiceEnabled: Boolean = true,
    val naturalPauseEnabled: Boolean = true
)

class ZoyaPreferences(private val context: Context) {

    private val syncPrefs = context.getSharedPreferences("zoya_ai_prefs_sync", Context.MODE_PRIVATE)

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val THEME_ID = stringPreferencesKey("theme_id")
        val AVATAR_ID = stringPreferencesKey("avatar_id")
        val MOOD_ID = stringPreferencesKey("mood_id")
        val LANGUAGE = stringPreferencesKey("language")
        val WAKE_WORD = booleanPreferencesKey("wake_word")
        val ALWAYS_LISTENING = booleanPreferencesKey("always_listening")
        val FAST_MODE = booleanPreferencesKey("fast_mode")
        val MODEL = stringPreferencesKey("model")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
        val CUTE_VOICE = booleanPreferencesKey("cute_voice")
        val SYSTEM_VOICE_HINDI = booleanPreferencesKey("system_voice_hindi")
        val NATURAL_PAUSE = booleanPreferencesKey("natural_pause")
        val GEMINI_TTS_ENABLED = booleanPreferencesKey("gemini_tts_enabled")
        val GEMINI_VOICE_NAME = stringPreferencesKey("gemini_voice_name")
        val PREFERRED_TTS_VOICE = stringPreferencesKey("preferred_tts_voice")
        val VOICE_PERSONALITY = stringPreferencesKey("voice_personality")
        val VOICE_TONE = stringPreferencesKey("voice_tone")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val ORB_3D = booleanPreferencesKey("orb_3d")
        val FLOATING_ORB = booleanPreferencesKey("floating_orb")
        val EDGE_ENABLED = booleanPreferencesKey("edge_enabled")
        val EDGE_STYLE = stringPreferencesKey("edge_style")
        val EDGE_COLOR = longPreferencesKey("edge_color")
        val EDGE_SPEED = floatPreferencesKey("edge_speed")
        val EDGE_THICKNESS = floatPreferencesKey("edge_thickness")
        val CALL_ASSISTANT = booleanPreferencesKey("call_assistant")
        val CALL_AUTO_ANSWER = booleanPreferencesKey("call_auto_answer")
        val GOOD_MORNING = booleanPreferencesKey("good_morning")
        val MSG_ANNOUNCER = booleanPreferencesKey("msg_announcer")
        val BATTERY_VOICE_ENABLED = booleanPreferencesKey("battery_voice_enabled")
        val BATTERY_TARGETS_JSON = stringPreferencesKey("battery_targets_json")
        val AUTO_CARE_ENABLED = booleanPreferencesKey("auto_care_enabled")
        val AUTO_CARE_REMINDER = booleanPreferencesKey("auto_care_reminder_enabled")
        val AUTO_CARE_NIGHT_11PM = booleanPreferencesKey("auto_care_night_11pm_enabled")
        val AUTO_CARE_SCREEN_AUTO_OFF = booleanPreferencesKey("auto_care_screen_auto_off_enabled")
        val AUTO_CARE_THRESHOLD_MIN = intPreferencesKey("auto_care_threshold_minutes")
        val VOICE_LOCK = booleanPreferencesKey("voice_lock")
        val VOICE_PIN = stringPreferencesKey("voice_pin")
        val VOICE_SECRET = stringPreferencesKey("voice_secret")
        val TOUCH_GUARD_ARMED = booleanPreferencesKey("touch_guard_armed")
        val MEMORIES_JSON = stringPreferencesKey("memories_json")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val CHATS_JSON = stringPreferencesKey("chats_json")
        val INTRUDERS_JSON = stringPreferencesKey("intruders_json")
        val AUTOREPLY_JSON = stringPreferencesKey("autoreply_json")
        val SCREEN_PERMISSION_ENABLED = booleanPreferencesKey("screen_permission_enabled")
        val IS_HIDDEN_MODE = booleanPreferencesKey("is_hidden_mode")
        val OFFLINE_MODE_DEMO = booleanPreferencesKey("offline_mode_demo")
        val LOCKED_APPS_JSON = stringPreferencesKey("locked_apps_json")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val TOUCH_CONTROL_ENABLED = booleanPreferencesKey("touch_control_enabled")
    }

    val stateFlow: Flow<ZoyaUiState> = context.dataStore.data.map { prefs ->
        val voiceName = normalizeVoiceName(prefs[Keys.GEMINI_VOICE_NAME])
        val preferredTtsVoice = prefs[Keys.PREFERRED_TTS_VOICE]?.trim().orEmpty()
        val personality = normalizePersonality(prefs[Keys.VOICE_PERSONALITY])
        val tone = normalizeTone(prefs[Keys.VOICE_TONE])
        val ttsEnabled = prefs[Keys.GEMINI_TTS_ENABLED] ?: true
        val naturalPause = prefs[Keys.NATURAL_PAUSE] ?: true
        val speechRate = (prefs[Keys.SPEECH_RATE] ?: DEFAULT_SPEECH_RATE).coerceIn(0.60f, 1.50f)
        val speechPitch = (prefs[Keys.SPEECH_PITCH] ?: DEFAULT_SPEECH_PITCH).coerceIn(0.75f, 1.50f)
        val backendUrl = prefs[Keys.BACKEND_BASE_URL]?.trim()?.takeIf {
            it.startsWith("https://") || it.startsWith("http://")
        } ?: getBackendBaseUrlSync()

        ZoyaUiState(
            userName = prefs[Keys.USER_NAME] ?: "Suraj Boss",
            assistantName = prefs[Keys.ASSISTANT_NAME] ?: "Zoya",
            selectedThemeId = prefs[Keys.THEME_ID] ?: "obsidian_ember",
            selectedAvatarId = prefs[Keys.AVATAR_ID] ?: "zoya_classic",
            selectedMoodId = prefs[Keys.MOOD_ID] ?: "bestie",
            selectedLanguage = runCatching {
                TalkLanguage.valueOf(prefs[Keys.LANGUAGE] ?: TalkLanguage.HINDI.name)
            }.getOrDefault(TalkLanguage.HINDI),
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: true,
            alwaysListeningEnabled = prefs[Keys.ALWAYS_LISTENING] ?: true,
            fastMode = prefs[Keys.FAST_MODE] ?: true,
            selectedModel = normalizeModel(prefs[Keys.MODEL] ?: getSelectedModelSync()),
            backendBaseUrl = backendUrl,
            cuteVoiceEnabled = prefs[Keys.CUTE_VOICE] ?: true,
            systemVoiceHindiEnabled = false,
            naturalPauseEnabled = naturalPause,
            geminiTtsEnabled = ttsEnabled,
            geminiVoiceName = voiceName,
            preferredTtsVoiceName = preferredTtsVoice,
            voicePersonality = personality,
            voiceTone = tone,
            speechRate = speechRate,
            speechPitch = speechPitch,
            orb3DEnabled = prefs[Keys.ORB_3D] ?: true,
            floatingOrbOverlay = prefs[Keys.FLOATING_ORB] ?: true,
            edgeLightingEnabled = prefs[Keys.EDGE_ENABLED] ?: true,
            edgeStyle = runCatching {
                EdgeStyle.valueOf(prefs[Keys.EDGE_STYLE] ?: EdgeStyle.NEON.name)
            }.getOrDefault(EdgeStyle.NEON),
            edgeColorHex = prefs[Keys.EDGE_COLOR] ?: 0xFFA855F7,
            edgeSpeed = prefs[Keys.EDGE_SPEED] ?: 0.75f,
            edgeThickness = prefs[Keys.EDGE_THICKNESS] ?: 0.65f,
            touchGuardArmed = prefs[Keys.TOUCH_GUARD_ARMED] ?: false,
            callAssistantEnabled = prefs[Keys.CALL_ASSISTANT] ?: true,
            callAutoAnswerSpeaker = prefs[Keys.CALL_AUTO_ANSWER] ?: false,
            goodMorningEnabled = prefs[Keys.GOOD_MORNING] ?: true,
            messageAnnouncerEnabled = prefs[Keys.MSG_ANNOUNCER] ?: true,
            batteryVoiceEnabled = prefs[Keys.BATTERY_VOICE_ENABLED] ?: true,
            batteryTargetLevels = decodeBatteryTargets(prefs[Keys.BATTERY_TARGETS_JSON]),
            autoCareEnabled = prefs[Keys.AUTO_CARE_ENABLED] ?: true,
            autoCareReminderEnabled = prefs[Keys.AUTO_CARE_REMINDER] ?: true,
            autoCareNight11PmEnabled = prefs[Keys.AUTO_CARE_NIGHT_11PM] ?: true,
            autoCareScreenAutoOffEnabled = prefs[Keys.AUTO_CARE_SCREEN_AUTO_OFF] ?: true,
            autoCareThresholdMinutes = (prefs[Keys.AUTO_CARE_THRESHOLD_MIN] ?: 45).let { if (it in listOf(30, 45, 60)) it else 45 },
            voiceLockEnabled = prefs[Keys.VOICE_LOCK] ?: false,
            voiceLockPin = prefs[Keys.VOICE_PIN] ?: "4747",
            voiceLockSecretWord = prefs[Keys.VOICE_SECRET] ?: "Khul ja Zoya",
            memories = ZoyaMemoryFileStore.loadMemories(context, decodeMemories(prefs[Keys.MEMORIES_JSON])),
            reminders = decodeReminders(prefs[Keys.REMINDERS_JSON]),
            chatMessages = decodeChats(prefs[Keys.CHATS_JSON]),
            intruderLogs = decodeIntruders(prefs[Keys.INTRUDERS_JSON]),
            autoReplyRules = decodeAutoReplies(prefs[Keys.AUTOREPLY_JSON]),
            screenPermissionEnabled = prefs[Keys.SCREEN_PERMISSION_ENABLED] ?: false,
            isHiddenMode = prefs[Keys.IS_HIDDEN_MODE] ?: false,
            offlineModeDemo = prefs[Keys.OFFLINE_MODE_DEMO] ?: false,
            lockedApps = decodeStringList(prefs[Keys.LOCKED_APPS_JSON]),
            touchControlEnabled = prefs[Keys.TOUCH_CONTROL_ENABLED] ?: false,
            hardwareState = DeviceHardwareState(
                darkMode = prefs[Keys.DARK_MODE] ?: true
            )
        )
    }

    suspend fun saveSettings(state: ZoyaUiState) {
        val normalizedVoice = normalizeVoiceName(state.geminiVoiceName)
        val cleanPreferredTtsVoice = state.preferredTtsVoiceName.trim()
        val normalizedPersonality = normalizePersonality(state.voicePersonality)
        val normalizedTone = normalizeTone(state.voiceTone)
        val clampedRate = state.speechRate.coerceIn(0.60f, 1.50f)
        val clampedPitch = state.speechPitch.coerceIn(0.75f, 1.50f)
        setVoiceConfigSync(
            VoiceConfigSnapshot(
                geminiTtsEnabled = state.geminiTtsEnabled,
                systemVoiceHindiEnabled = false,
                voiceName = normalizedVoice,
                preferredTtsVoiceName = cleanPreferredTtsVoice,
                personality = normalizedPersonality,
                tone = normalizedTone,
                speechRate = clampedRate,
                speechPitch = clampedPitch,
                cuteVoiceEnabled = state.cuteVoiceEnabled,
                naturalPauseEnabled = state.naturalPauseEnabled
            )
        )
        setBackendBaseUrlSync(state.backendBaseUrl)
        ZoyaMemoryFileStore.saveMemories(context, state.memories)

        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = state.userName
            prefs[Keys.ASSISTANT_NAME] = state.assistantName
            prefs[Keys.THEME_ID] = state.selectedThemeId
            prefs[Keys.AVATAR_ID] = state.selectedAvatarId
            prefs[Keys.MOOD_ID] = state.selectedMoodId
            prefs[Keys.LANGUAGE] = state.selectedLanguage.name
            prefs[Keys.WAKE_WORD] = state.wakeWordEnabled
            prefs[Keys.ALWAYS_LISTENING] = state.alwaysListeningEnabled
            prefs[Keys.FAST_MODE] = state.fastMode
            val normalizedModel = normalizeModel(state.selectedModel)
            setSelectedModelSync(normalizedModel)
            prefs[Keys.MODEL] = normalizedModel
            prefs[Keys.BACKEND_BASE_URL] = state.backendBaseUrl.trim()
            prefs[Keys.CUTE_VOICE] = state.cuteVoiceEnabled
            prefs[Keys.SYSTEM_VOICE_HINDI] = false
            prefs[Keys.NATURAL_PAUSE] = state.naturalPauseEnabled
            prefs[Keys.GEMINI_TTS_ENABLED] = state.geminiTtsEnabled
            prefs[Keys.GEMINI_VOICE_NAME] = normalizedVoice
            prefs[Keys.PREFERRED_TTS_VOICE] = cleanPreferredTtsVoice
            prefs[Keys.VOICE_PERSONALITY] = normalizedPersonality
            prefs[Keys.VOICE_TONE] = normalizedTone
            prefs[Keys.SPEECH_RATE] = clampedRate
            prefs[Keys.SPEECH_PITCH] = clampedPitch
            prefs[Keys.ORB_3D] = state.orb3DEnabled
            prefs[Keys.FLOATING_ORB] = state.floatingOrbOverlay
            prefs[Keys.EDGE_ENABLED] = state.edgeLightingEnabled
            prefs[Keys.EDGE_STYLE] = state.edgeStyle.name
            prefs[Keys.EDGE_COLOR] = state.edgeColorHex
            prefs[Keys.EDGE_SPEED] = state.edgeSpeed
            prefs[Keys.EDGE_THICKNESS] = state.edgeThickness
            prefs[Keys.TOUCH_GUARD_ARMED] = state.touchGuardArmed
            prefs[Keys.CALL_ASSISTANT] = state.callAssistantEnabled
            prefs[Keys.CALL_AUTO_ANSWER] = state.callAutoAnswerSpeaker
            prefs[Keys.GOOD_MORNING] = state.goodMorningEnabled
            prefs[Keys.MSG_ANNOUNCER] = state.messageAnnouncerEnabled
            prefs[Keys.BATTERY_VOICE_ENABLED] = state.batteryVoiceEnabled
            prefs[Keys.BATTERY_TARGETS_JSON] = encodeBatteryTargets(state.batteryTargetLevels)
            prefs[Keys.AUTO_CARE_ENABLED] = state.autoCareEnabled
            prefs[Keys.AUTO_CARE_REMINDER] = state.autoCareReminderEnabled
            prefs[Keys.AUTO_CARE_NIGHT_11PM] = state.autoCareNight11PmEnabled
            prefs[Keys.AUTO_CARE_SCREEN_AUTO_OFF] = state.autoCareScreenAutoOffEnabled
            prefs[Keys.AUTO_CARE_THRESHOLD_MIN] = state.autoCareThresholdMinutes
            prefs[Keys.VOICE_LOCK] = state.voiceLockEnabled
            prefs[Keys.VOICE_PIN] = state.voiceLockPin
            prefs[Keys.VOICE_SECRET] = state.voiceLockSecretWord
            prefs[Keys.MEMORIES_JSON] = encodeMemories(state.memories)
            prefs[Keys.REMINDERS_JSON] = encodeReminders(state.reminders)
            prefs[Keys.CHATS_JSON] = encodeChats(state.chatMessages.takeLast(60))
            prefs[Keys.INTRUDERS_JSON] = encodeIntruders(state.intruderLogs.takeLast(30))
            prefs[Keys.AUTOREPLY_JSON] = encodeAutoReplies(state.autoReplyRules)
            prefs[Keys.SCREEN_PERMISSION_ENABLED] = state.screenPermissionEnabled
            prefs[Keys.IS_HIDDEN_MODE] = state.isHiddenMode
            prefs[Keys.OFFLINE_MODE_DEMO] = state.offlineModeDemo
            prefs[Keys.LOCKED_APPS_JSON] = encodeStringList(state.lockedApps)
            prefs[Keys.TOUCH_CONTROL_ENABLED] = state.touchControlEnabled
            prefs[Keys.DARK_MODE] = state.hardwareState.darkMode
        }
    }

    private fun encodeMemories(list: List<MemoryFact>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("fact", it.fact)
                put("createdAt", it.createdAt)
            })
        }
    }.toString()

    private fun decodeMemories(raw: String?): List<MemoryFact> {
        if (raw.isNullOrBlank()) return ZoyaCatalogs.defaultMemories
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MemoryFact(o.getString("id"), o.getString("fact"), o.getLong("createdAt"))
            }
        }.getOrDefault(ZoyaCatalogs.defaultMemories)
    }

    private fun encodeReminders(list: List<ReminderItem>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("timeText", it.timeText)
                put("enabled", it.enabled)
                put("triggerAtMillis", it.triggerAtMillis)
            })
        }
    }.toString()

    private fun decodeReminders(raw: String?): List<ReminderItem> {
        if (raw.isNullOrBlank()) return ZoyaCatalogs.defaultReminders
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ReminderItem(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    timeText = o.getString("timeText"),
                    enabled = o.getBoolean("enabled"),
                    triggerAtMillis = o.optLong("triggerAtMillis", 0L)
                )
            }
        }.getOrDefault(ZoyaCatalogs.defaultReminders)
    }

    private fun encodeChats(list: List<ChatMessage>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("isUser", it.isUser)
                put("text", it.text)
                put("timestamp", it.timestamp)
                put("moodName", it.moodName)
                put("actionBadge", it.actionBadge ?: "")
            })
        }
    }.toString()

    private fun decodeChats(raw: String?): List<ChatMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val badge = o.optString("actionBadge", "").ifBlank { null }
                ChatMessage(
                    id = o.getString("id"),
                    isUser = o.getBoolean("isUser"),
                    text = o.getString("text"),
                    timestamp = o.getLong("timestamp"),
                    moodName = o.optString("moodName", "Bestie"),
                    actionBadge = badge
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeIntruders(list: List<IntruderLog>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("timestamp", it.timestamp)
                put("detail", it.detail)
                put("gForce", it.gForce.toDouble())
                put("photoPath", it.photoPath)
                put("galleryUri", it.galleryUri)
                put("triggerSource", it.triggerSource)
            })
        }
    }.toString()

    private fun decodeIntruders(raw: String?): List<IntruderLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                IntruderLog(
                    id = o.getString("id"),
                    timestamp = o.getLong("timestamp"),
                    detail = o.getString("detail"),
                    gForce = o.getDouble("gForce").toFloat(),
                    photoPath = o.optString("photoPath", ""),
                    galleryUri = o.optString("galleryUri", ""),
                    triggerSource = o.optString("triggerSource", "Motion")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeAutoReplies(list: List<AutoReplyRule>): String = JSONArray().apply {
        list.forEach {
            put(JSONObject().apply {
                put("appName", it.appName)
                put("enabled", it.enabled)
                put("template", it.template)
            })
        }
    }.toString()

    private fun decodeAutoReplies(raw: String?): List<AutoReplyRule> {
        if (raw.isNullOrBlank()) return ZoyaCatalogs.defaultAutoReplies
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AutoReplyRule(o.getString("appName"), o.getBoolean("enabled"), o.getString("template"))
            }
        }.getOrDefault(ZoyaCatalogs.defaultAutoReplies)
    }

    private fun encodeBatteryTargets(list: List<Int>): String = JSONArray().apply {
        list.distinct().sorted().forEach { put(it) }
    }.toString()

    private fun decodeBatteryTargets(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optInt(i, -1).takeIf { it in 1..100 }
            }.distinct().sorted()
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String = JSONArray().apply {
        list.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.forEach { put(it) }
    }.toString()

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i, "").trim().ifBlank { null }
            }.distinctBy { it.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun getSelectedModelSync(): String {
        val raw = syncPrefs.getString(SYNC_MODEL_KEY, null)
        val normalized = normalizeModel(raw)
        if (!raw.isNullOrBlank() && raw != normalized) {
            syncPrefs.edit().putString(SYNC_MODEL_KEY, normalized).apply()
        }
        return normalized
    }

    fun setSelectedModelSync(model: String): String {
        val normalized = normalizeModel(model)
        syncPrefs.edit().putString(SYNC_MODEL_KEY, normalized).apply()
        return normalized
    }

    fun getBackendBaseUrlSync(): String {
        val saved = syncPrefs.getString(SYNC_BACKEND_URL_KEY, "")?.trim()?.trimEnd('/').orEmpty()
        return if (saved.startsWith("https://") || saved.startsWith("http://")) {
            saved
        } else {
            DEFAULT_PREVIEW_BACKEND_URL
        }
    }

    fun setBackendBaseUrlSync(url: String): String {
        val clean = url.trim().trimEnd('/')
        if (clean.startsWith("https://") || clean.startsWith("http://")) {
            syncPrefs.edit().putString(SYNC_BACKEND_URL_KEY, clean).apply()
            return clean
        }
        syncPrefs.edit().remove(SYNC_BACKEND_URL_KEY).apply()
        return DEFAULT_PREVIEW_BACKEND_URL
    }

    fun getVoiceConfigSync(): VoiceConfigSnapshot {
        return VoiceConfigSnapshot(
            geminiTtsEnabled = syncPrefs.getBoolean(SYNC_GEMINI_TTS_KEY, true),
            systemVoiceHindiEnabled = false,
            voiceName = normalizeVoiceName(syncPrefs.getString(SYNC_VOICE_NAME_KEY, DEFAULT_VOICE_NAME)),
            preferredTtsVoiceName = syncPrefs.getString(SYNC_PREFERRED_TTS_VOICE_KEY, "")?.trim().orEmpty(),
            personality = normalizePersonality(syncPrefs.getString(SYNC_VOICE_PERSONALITY_KEY, DEFAULT_VOICE_PERSONALITY)),
            tone = normalizeTone(syncPrefs.getString(SYNC_VOICE_TONE_KEY, DEFAULT_VOICE_TONE)),
            speechRate = syncPrefs.getFloat(SYNC_SPEECH_RATE_KEY, DEFAULT_SPEECH_RATE).coerceIn(0.60f, 1.50f),
            speechPitch = syncPrefs.getFloat(SYNC_SPEECH_PITCH_KEY, DEFAULT_SPEECH_PITCH).coerceIn(0.75f, 1.50f),
            cuteVoiceEnabled = syncPrefs.getBoolean(SYNC_CUTE_VOICE_KEY, true),
            naturalPauseEnabled = syncPrefs.getBoolean(SYNC_NATURAL_PAUSE_KEY, true)
        )
    }

    fun isCuteVoiceRestoredV1(): Boolean = syncPrefs.getBoolean(SYNC_CUTE_VOICE_RESTORED_V1_KEY, false)

    fun markCuteVoiceRestoredV1() {
        syncPrefs.edit().putBoolean(SYNC_CUTE_VOICE_RESTORED_V1_KEY, true).apply()
    }

    fun isPreviewVoiceRestoredV2(): Boolean = syncPrefs.getBoolean(SYNC_PREVIEW_VOICE_RESTORED_V2_KEY, false)

    fun markPreviewVoiceRestoredV2() {
        syncPrefs.edit().putBoolean(SYNC_PREVIEW_VOICE_RESTORED_V2_KEY, true).apply()
    }

    fun setVoiceConfigSync(config: VoiceConfigSnapshot) {
        syncPrefs.edit()
            .putBoolean(SYNC_GEMINI_TTS_KEY, config.geminiTtsEnabled)
            .putBoolean(SYNC_SYSTEM_VOICE_HINDI_KEY, false)
            .putString(SYNC_VOICE_NAME_KEY, normalizeVoiceName(config.voiceName))
            .putString(SYNC_PREFERRED_TTS_VOICE_KEY, config.preferredTtsVoiceName.trim())
            .putString(SYNC_VOICE_PERSONALITY_KEY, normalizePersonality(config.personality))
            .putString(SYNC_VOICE_TONE_KEY, normalizeTone(config.tone))
            .putFloat(SYNC_SPEECH_RATE_KEY, config.speechRate.coerceIn(0.60f, 1.50f))
            .putFloat(SYNC_SPEECH_PITCH_KEY, config.speechPitch.coerceIn(0.75f, 1.50f))
            .putBoolean(SYNC_CUTE_VOICE_KEY, config.cuteVoiceEnabled)
            .putBoolean(SYNC_NATURAL_PAUSE_KEY, config.naturalPauseEnabled)
            .apply()
    }

    fun getLastProactiveCareWindowKey(): String {
        return syncPrefs.getString(SYNC_PROACTIVE_CARE_WINDOW_KEY, "")?.trim().orEmpty()
    }

    fun setLastProactiveCareWindowKey(key: String) {
        syncPrefs.edit().putString(SYNC_PROACTIVE_CARE_WINDOW_KEY, key.trim()).apply()
    }

    fun recordUserInteraction(nowMs: Long = System.currentTimeMillis()) {
        syncPrefs.edit().putLong(SYNC_LAST_INTERACTION_MS_KEY, nowMs).apply()
    }

    fun getLastUserInteractionMs(): Long = syncPrefs.getLong(SYNC_LAST_INTERACTION_MS_KEY, 0L)

    fun getInactivityNotifiedForMs(): Long = syncPrefs.getLong(SYNC_INACTIVITY_NOTIFIED_FOR_KEY, -1L)

    fun setInactivityNotifiedForMs(interactionMs: Long) {
        syncPrefs.edit().putLong(SYNC_INACTIVITY_NOTIFIED_FOR_KEY, interactionMs).apply()
    }

    fun getLastMorningNotifDay(): String = syncPrefs.getString(SYNC_MORNING_NOTIF_DAY_KEY, "").orEmpty()

    fun setLastMorningNotifDay(day: String) {
        syncPrefs.edit().putString(SYNC_MORNING_NOTIF_DAY_KEY, day).apply()
    }

    fun getLastNightNotifDay(): String = syncPrefs.getString(SYNC_NIGHT_NOTIF_DAY_KEY, "").orEmpty()

    fun setLastNightNotifDay(day: String) {
        syncPrefs.edit().putString(SYNC_NIGHT_NOTIF_DAY_KEY, day).apply()
    }

    suspend fun saveSelectedModel(model: String): String {
        val normalized = setSelectedModelSync(model)
        runCatching {
            context.dataStore.edit { prefs ->
                prefs[Keys.MODEL] = normalized
            }
        }
        return normalized
    }

    suspend fun readSelectedModel(): String {
        val fromDataStore = runCatching {
            context.dataStore.data.map { prefs -> prefs[Keys.MODEL] }.first()
        }.getOrNull()
        val chosen = fromDataStore?.takeIf { it.isNotBlank() } ?: syncPrefs.getString(SYNC_MODEL_KEY, null)
        val normalized = normalizeModel(chosen)
        setSelectedModelSync(normalized)
        if (!fromDataStore.isNullOrBlank() && fromDataStore != normalized) {
            runCatching {
                context.dataStore.edit { prefs -> prefs[Keys.MODEL] = normalized }
            }
        }
        return normalized
    }

    companion object {
        const val FREE_LOCAL_MODEL = "free-local-brain"
        const val DEFAULT_MODEL = FREE_LOCAL_MODEL
        const val DEFAULT_TTS_MODEL = "gemini-3.8-flash-tts"
        const val DEFAULT_PREVIEW_BACKEND_URL = "https://ais-pre-z5553b265qo66qmmaapfk3-129933998084.asia-northeast1.run.app"
        const val DEFAULT_VOICE_NAME = "Achernar"
        const val DEFAULT_VOICE_PERSONALITY = "Soft and Gentle"
        const val DEFAULT_VOICE_TONE = "Sweet, warm, calm and friendly"
        const val DEFAULT_SPEECH_RATE = 0.90f
        const val DEFAULT_SPEECH_PITCH = 1.08f

        private const val SYNC_MODEL_KEY = "selected_model"
        private const val SYNC_BACKEND_URL_KEY = "backend_base_url"
        private const val SYNC_GEMINI_TTS_KEY = "gemini_tts_enabled"
        private const val SYNC_VOICE_NAME_KEY = "gemini_voice_name"
        private const val SYNC_PREFERRED_TTS_VOICE_KEY = "preferred_tts_voice"
        private const val SYNC_VOICE_PERSONALITY_KEY = "voice_personality"
        private const val SYNC_VOICE_TONE_KEY = "voice_tone"
        private const val SYNC_SPEECH_RATE_KEY = "speech_rate"
        private const val SYNC_SPEECH_PITCH_KEY = "speech_pitch"
        private const val SYNC_CUTE_VOICE_KEY = "cute_voice_enabled"
        private const val SYNC_CUTE_VOICE_RESTORED_V1_KEY = "cute_voice_restored_v1"
        private const val SYNC_PREVIEW_VOICE_RESTORED_V2_KEY = "preview_voice_restored_v2"
        private const val SYNC_SYSTEM_VOICE_HINDI_KEY = "system_voice_hindi_enabled"
        private const val SYNC_NATURAL_PAUSE_KEY = "natural_pause"
        private const val SYNC_PROACTIVE_CARE_WINDOW_KEY = "proactive_care_window_key"
        private const val SYNC_LAST_INTERACTION_MS_KEY = "last_user_interaction_ms"
        private const val SYNC_INACTIVITY_NOTIFIED_FOR_KEY = "inactivity_notified_for_ms"
        private const val SYNC_MORNING_NOTIF_DAY_KEY = "morning_notif_day"
        private const val SYNC_NIGHT_NOTIF_DAY_KEY = "night_notif_day"

        fun normalizeModel(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return when (clean) {
                FREE_LOCAL_MODEL,
                "gemini-3.8-flash-lite",
                "gemini-3.5-flash-lite",
                "gemini-3.1-flash-lite",
                "gemini-4-hydrogen",
                "gemini-4-neon" -> clean
                "3.8" -> "gemini-3.8-flash-lite"
                "3.5" -> "gemini-3.5-flash-lite"
                "3.1" -> "gemini-3.1-flash-lite"
                else -> DEFAULT_MODEL
            }
        }

        fun normalizeVoiceName(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return if (ZoyaCatalogs.geminiVoices.any { it.id.equals(clean, ignoreCase = true) }) {
                ZoyaCatalogs.geminiVoices.first { it.id.equals(clean, ignoreCase = true) }.id
            } else {
                DEFAULT_VOICE_NAME
            }
        }

        fun normalizePersonality(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return ZoyaCatalogs.voicePersonalities.firstOrNull { it.equals(clean, ignoreCase = true) }
                ?: DEFAULT_VOICE_PERSONALITY
        }

        fun normalizeTone(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return ZoyaCatalogs.voiceTones.firstOrNull { it.equals(clean, ignoreCase = true) }
                ?: DEFAULT_VOICE_TONE
        }
    }
}
