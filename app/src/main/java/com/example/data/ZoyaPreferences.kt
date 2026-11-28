package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "zoya_ai_prefs")

class ZoyaPreferences(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val THEME_ID = stringPreferencesKey("theme_id")
        val AVATAR_ID = stringPreferencesKey("avatar_id")
        val MOOD_ID = stringPreferencesKey("mood_id")
        val LANGUAGE = stringPreferencesKey("language")
        val WAKE_WORD = booleanPreferencesKey("wake_word")
        val FAST_MODE = booleanPreferencesKey("fast_mode")
        val MODEL = stringPreferencesKey("model")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val CUTE_VOICE = booleanPreferencesKey("cute_voice")
        val NATURAL_PAUSE = booleanPreferencesKey("natural_pause")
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
        val VOICE_LOCK = booleanPreferencesKey("voice_lock")
        val VOICE_PIN = stringPreferencesKey("voice_pin")
        val VOICE_SECRET = stringPreferencesKey("voice_secret")
        val MEMORIES_JSON = stringPreferencesKey("memories_json")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val CHATS_JSON = stringPreferencesKey("chats_json")
        val INTRUDERS_JSON = stringPreferencesKey("intruders_json")
        val AUTOREPLY_JSON = stringPreferencesKey("autoreply_json")
    }

    val stateFlow: Flow<ZoyaUiState> = context.dataStore.data.map { prefs ->
        ZoyaUiState(
            userName = prefs[Keys.USER_NAME] ?: "Suraj Boss",
            assistantName = prefs[Keys.ASSISTANT_NAME] ?: "Zoya",
            selectedThemeId = prefs[Keys.THEME_ID] ?: "obsidian_ember",
            selectedAvatarId = prefs[Keys.AVATAR_ID] ?: "zoya_classic",
            selectedMoodId = prefs[Keys.MOOD_ID] ?: "bestie",
            selectedLanguage = runCatching {
                TalkLanguage.valueOf(prefs[Keys.LANGUAGE] ?: TalkLanguage.HINDI.name)
            }.getOrDefault(TalkLanguage.HINDI),
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
            fastMode = prefs[Keys.FAST_MODE] ?: true,
            selectedModel = prefs[Keys.MODEL] ?: "gemini-4-hydrogen",
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID] ?: "21m00Tcm4TlvDq8ikWAM",
            cuteVoiceEnabled = prefs[Keys.CUTE_VOICE] ?: true,
            naturalPauseEnabled = prefs[Keys.NATURAL_PAUSE] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.88f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.06f,
            orb3DEnabled = prefs[Keys.ORB_3D] ?: true,
            floatingOrbOverlay = prefs[Keys.FLOATING_ORB] ?: false,
            edgeLightingEnabled = prefs[Keys.EDGE_ENABLED] ?: true,
            edgeStyle = runCatching {
                EdgeStyle.valueOf(prefs[Keys.EDGE_STYLE] ?: EdgeStyle.NEON.name)
            }.getOrDefault(EdgeStyle.NEON),
            edgeColorHex = prefs[Keys.EDGE_COLOR] ?: 0xFFA855F7,
            edgeSpeed = prefs[Keys.EDGE_SPEED] ?: 0.75f,
            edgeThickness = prefs[Keys.EDGE_THICKNESS] ?: 0.65f,
            callAssistantEnabled = prefs[Keys.CALL_ASSISTANT] ?: true,
            callAutoAnswerSpeaker = prefs[Keys.CALL_AUTO_ANSWER] ?: false,
            goodMorningEnabled = prefs[Keys.GOOD_MORNING] ?: true,
            messageAnnouncerEnabled = prefs[Keys.MSG_ANNOUNCER] ?: true,
            voiceLockEnabled = prefs[Keys.VOICE_LOCK] ?: false,
            voiceLockPin = prefs[Keys.VOICE_PIN] ?: "4747",
            voiceLockSecretWord = prefs[Keys.VOICE_SECRET] ?: "Khul ja Zoya",
            memories = decodeMemories(prefs[Keys.MEMORIES_JSON]),
            reminders = decodeReminders(prefs[Keys.REMINDERS_JSON]),
            chatMessages = decodeChats(prefs[Keys.CHATS_JSON]),
            intruderLogs = decodeIntruders(prefs[Keys.INTRUDERS_JSON]),
            autoReplyRules = decodeAutoReplies(prefs[Keys.AUTOREPLY_JSON])
        )
    }

    suspend fun saveSettings(state: ZoyaUiState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = state.userName
            prefs[Keys.ASSISTANT_NAME] = state.assistantName
            prefs[Keys.THEME_ID] = state.selectedThemeId
            prefs[Keys.AVATAR_ID] = state.selectedAvatarId
            prefs[Keys.MOOD_ID] = state.selectedMoodId
            prefs[Keys.LANGUAGE] = state.selectedLanguage.name
            prefs[Keys.WAKE_WORD] = state.wakeWordEnabled
            prefs[Keys.FAST_MODE] = state.fastMode
            prefs[Keys.MODEL] = state.selectedModel
            prefs[Keys.GEMINI_API_KEY] = state.geminiApiKey
            prefs[Keys.ELEVENLABS_API_KEY] = state.elevenLabsApiKey
            prefs[Keys.ELEVENLABS_VOICE_ID] = state.elevenLabsVoiceId
            prefs[Keys.CUTE_VOICE] = state.cuteVoiceEnabled
            prefs[Keys.NATURAL_PAUSE] = state.naturalPauseEnabled
            prefs[Keys.SPEECH_RATE] = state.speechRate
            prefs[Keys.SPEECH_PITCH] = state.speechPitch
            prefs[Keys.ORB_3D] = state.orb3DEnabled
            prefs[Keys.FLOATING_ORB] = state.floatingOrbOverlay
            prefs[Keys.EDGE_ENABLED] = state.edgeLightingEnabled
            prefs[Keys.EDGE_STYLE] = state.edgeStyle.name
            prefs[Keys.EDGE_COLOR] = state.edgeColorHex
            prefs[Keys.EDGE_SPEED] = state.edgeSpeed
            prefs[Keys.EDGE_THICKNESS] = state.edgeThickness
            prefs[Keys.CALL_ASSISTANT] = state.callAssistantEnabled
            prefs[Keys.CALL_AUTO_ANSWER] = state.callAutoAnswerSpeaker
            prefs[Keys.GOOD_MORNING] = state.goodMorningEnabled
            prefs[Keys.MSG_ANNOUNCER] = state.messageAnnouncerEnabled
            prefs[Keys.VOICE_LOCK] = state.voiceLockEnabled
            prefs[Keys.VOICE_PIN] = state.voiceLockPin
            prefs[Keys.VOICE_SECRET] = state.voiceLockSecretWord
            prefs[Keys.MEMORIES_JSON] = encodeMemories(state.memories)
            prefs[Keys.REMINDERS_JSON] = encodeReminders(state.reminders)
            prefs[Keys.CHATS_JSON] = encodeChats(state.chatMessages.takeLast(60))
            prefs[Keys.INTRUDERS_JSON] = encodeIntruders(state.intruderLogs.takeLast(30))
            prefs[Keys.AUTOREPLY_JSON] = encodeAutoReplies(state.autoReplyRules)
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
            })
        }
    }.toString()

    private fun decodeReminders(raw: String?): List<ReminderItem> {
        if (raw.isNullOrBlank()) return ZoyaCatalogs.defaultReminders
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ReminderItem(o.getString("id"), o.getString("title"), o.getString("timeText"), o.getBoolean("enabled"))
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
            })
        }
    }.toString()

    private fun decodeIntruders(raw: String?): List<IntruderLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                IntruderLog(o.getString("id"), o.getLong("timestamp"), o.getString("detail"), o.getDouble("gForce").toFloat())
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
}
