package com.example.ai

import android.content.Context
import android.util.Base64
import com.example.BuildConfig
import com.example.data.ChatMessage
import com.example.data.MemoryFact
import com.example.data.TalkLanguage
import com.example.data.ZoyaMood
import com.example.data.ZoyaPreferences
import com.example.system.DeviceHardwareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ZoyaAiResult(
    val reply: String,
    val action: String? = null,
    val memoryToSave: String? = null,
    val error: String? = null
)

data class ZoyaTtsResult(
    val audioBytes: ByteArray? = null,
    val mimeType: String = "audio/wav",
    val modelUsed: String = ZoyaPreferences.DEFAULT_TTS_MODEL,
    val voiceName: String = ZoyaPreferences.DEFAULT_VOICE_NAME,
    val error: String? = null
)

class GeminiClient(private val context: Context? = null) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .writeTimeout(18, TimeUnit.SECONDS)
        .build()

    private val ttsClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(6000, TimeUnit.MILLISECONDS)
        .writeTimeout(4000, TimeUnit.MILLISECONDS)
        .build()

    @Volatile
    private var cloudTtsCooldownUntilMs: Long = 0L

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun resolveBackendBaseUrl(overrideUrl: String? = null): String {
        val explicit = overrideUrl?.trim()?.trimEnd('/').orEmpty()
        if (explicit.startsWith("https://") || explicit.startsWith("http://")) {
            return explicit
        }
        val stored = context?.let { runCatching { ZoyaPreferences(it).getBackendBaseUrlSync() }.getOrNull() }
            ?.trim()?.trimEnd('/').orEmpty()
        if (stored.startsWith("https://") || stored.startsWith("http://")) {
            return stored
        }
        val buildDefault = BuildConfig.ZOYA_BACKEND_URL.trim().trimEnd('/')
        if (buildDefault.startsWith("https://") || buildDefault.startsWith("http://")) {
            return buildDefault
        }
        return ZoyaPreferences.DEFAULT_PREVIEW_BACKEND_URL
    }

    fun hasCustomBackendConfigured(overrideUrl: String? = null): Boolean {
        return resolveBackendBaseUrl(overrideUrl).isNotBlank()
    }

    suspend fun checkBackendStatus(overrideUrl: String? = null): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val baseUrl = resolveBackendBaseUrl(overrideUrl)
            if (baseUrl.isBlank()) {
                return@withContext true to "Preview Voice Active • Google Hindi India Female Best Quality + Offline Brain"
            }
            val request = Request.Builder()
                .url("$baseUrl/api/zoya/status")
                .header("Accept", "application/json")
                .header("User-Agent", "ZoyaAndroidClient/4.7")
                .get()
                .build()

            try {
                ttsClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (response.isSuccessful && obj != null) {
                        val aiOk = obj.optBoolean("aiConfigured", obj.optBoolean("ok", false))
                        val msg = if (aiOk) {
                            "Preview Cloud Voice (Gemini TTS) Ready • Google Hindi Female Backup Active"
                        } else {
                            "Google Hindi India Female Best Quality Voice Active (Free & Offline)"
                        }
                        true to msg
                    } else {
                        true to "Google Hindi India Female Best Quality Voice Active (Free & Offline)"
                    }
                }
            } catch (_: Exception) {
                true to "Google Hindi India Female Best Quality Voice Active (Offline Ready)"
            }
        }

    fun clearCloudTtsCooldown() {
        cloudTtsCooldownUntilMs = 0L
    }

    suspend fun synthesizeSpeech(
        text: String,
        language: TalkLanguage = TalkLanguage.HINDI,
        voiceName: String = ZoyaPreferences.DEFAULT_VOICE_NAME,
        personality: String = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
        tone: String = ZoyaPreferences.DEFAULT_VOICE_TONE,
        speed: Float = ZoyaPreferences.DEFAULT_SPEECH_RATE,
        naturalPauses: Boolean = true,
        forceRetryCloud: Boolean = false
    ): ZoyaTtsResult = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext ZoyaTtsResult(error = "Empty text.")
        }

        val now = System.currentTimeMillis()
        if (!forceRetryCloud && now < cloudTtsCooldownUntilMs) {
            return@withContext ZoyaTtsResult(error = "Using Google Hindi India Female Best Quality voice.")
        }

        val baseUrl = resolveBackendBaseUrl()
        if (baseUrl.isBlank()) {
            return@withContext ZoyaTtsResult(
                error = "Google Hindi India Female Best Quality voice active."
            )
        }

        val payload = JSONObject().apply {
            put("text", cleanText.take(1200))
            put("voiceName", ZoyaPreferences.normalizeVoiceName(voiceName))
            put("personality", ZoyaPreferences.normalizePersonality(personality))
            put("tone", ZoyaPreferences.normalizeTone(tone))
            put("language", language.label)
            put("speed", speed.coerceIn(0.60f, 1.50f).toDouble())
            put("naturalPauses", naturalPauses)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/zoya/tts")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        try {
            ttsClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null || !obj.optBoolean("ok", false)) {
                    cloudTtsCooldownUntilMs = System.currentTimeMillis() + 45_000L
                    val errMsg = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Cloud TTS unavailable (${response.code}), using Google Hindi Female."
                    return@withContext ZoyaTtsResult(error = errMsg)
                }

                val b64 = obj.optString("audioBase64", "")
                if (b64.isBlank()) {
                    cloudTtsCooldownUntilMs = System.currentTimeMillis() + 45_000L
                    return@withContext ZoyaTtsResult(error = "Empty TTS audio received.")
                }

                cloudTtsCooldownUntilMs = 0L
                val decoded = Base64.decode(b64, Base64.DEFAULT)
                ZoyaTtsResult(
                    audioBytes = decoded,
                    mimeType = obj.optString("mimeType", "audio/wav"),
                    modelUsed = obj.optString("model", ZoyaPreferences.DEFAULT_TTS_MODEL),
                    voiceName = obj.optString("voiceName", ZoyaPreferences.DEFAULT_VOICE_NAME)
                )
            }
        } catch (_: Exception) {
            cloudTtsCooldownUntilMs = System.currentTimeMillis() + 45_000L
            ZoyaTtsResult(error = "Using Google Hindi India Female Best Quality voice.")
        }
    }

    suspend fun chatWithZoya(
        userText: String,
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        memories: List<MemoryFact>,
        history: List<ChatMessage>,
        model: String = "",
        fastMode: Boolean
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val baseUrl = resolveBackendBaseUrl()
        val selectedModel = ZoyaPreferences.normalizeModel(
            model.trim().ifBlank {
                context?.let { ZoyaPreferences(it).getSelectedModelSync() } ?: DEFAULT_MODEL
            }
        )
        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }

        // Permanently Free Offline-First Path:
        // When no optional custom server URL is configured (or when Local Free Mode is chosen),
        // respond cleanly without paid APIs or Cloud Run billing.
        if (baseUrl.isBlank() || selectedModel == ZoyaPreferences.FREE_LOCAL_MODEL) {
            return@withContext ZoyaOfflineBrain.reply(
                userText = userText,
                userName = userName,
                assistantName = safeAssistantName,
                mood = mood,
                language = language,
                memories = memories,
                history = history,
                isOnline = true
            )
        }

        val memoriesArray = JSONArray().apply {
            memories.forEach { mem ->
                put(JSONObject().apply { put("fact", mem.fact) })
            }
        }
        val historyArray = JSONArray().apply {
            history.takeLast(8).forEach { msg ->
                put(JSONObject().apply {
                    put("isUser", msg.isUser)
                    put("text", msg.text)
                })
            }
        }

        val bodyJson = JSONObject().apply {
            put("userText", userText)
            put("userName", userName)
            put("assistantName", safeAssistantName)
            put("moodName", mood.name)
            put("moodEmoji", mood.emoji)
            put("moodBehavior", mood.systemBehavior)
            put("language", language.label)
            put("memories", memoriesArray)
            put("history", historyArray)
            put("model", selectedModel)
            put("fastMode", fastMode)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/zoya/chat")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null || (obj.has("error") && obj.optString("error").isNotBlank())) {
                    return@withContext ZoyaOfflineBrain.reply(
                        userText = userText,
                        userName = userName,
                        assistantName = safeAssistantName,
                        mood = mood,
                        language = language,
                        memories = memories,
                        history = history,
                        isOnline = true
                    )
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(
                    obj.optString("reply", "Haan Boss, sun rahi hoon!")
                )
                val action = obj.optString("action", "").takeIf { it.isNotBlank() && it != "null" }
                val mem = obj.optString("memoryToSave", "").takeIf { it.isNotBlank() && it != "null" }
                ZoyaAiResult(reply = reply, action = action, memoryToSave = mem)
            }
        } catch (_: Exception) {
            ZoyaOfflineBrain.reply(
                userText = userText,
                userName = userName,
                assistantName = safeAssistantName,
                mood = mood,
                language = language,
                memories = memories,
                history = history,
                isOnline = true
            )
        }
    }

    suspend fun analyzeImageWithZoya(
        jpegBytes: ByteArray,
        prompt: String,
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        model: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val baseUrl = resolveBackendBaseUrl()
        val firstName = userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Suraj" } ?: "Suraj"
        if (baseUrl.isBlank()) {
            val honestMsg = if (language == TalkLanguage.ENGLISH) {
                "Photo captured, $firstName! Cloud AI image description cannot run offline or without an optional Vision server, because Zoya runs 100% free locally without paid APIs. You can use offline Screen Scanner or Camera Photo Capture anytime!"
            } else {
                "$firstName Boss, photo capture ho gayi hai! Lekin AI se photo ke andar ki cheezein explain karwana offline ya bina optional Vision server ke nahi chal sakta, kyunki Zoya ab 100% free local mode me hai (bina paid API ke). Offline me Camera Photo aur Screen Scanner poora kaam karte hain!"
            }
            return@withContext ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(honestMsg))
        }

        val selectedModel = ZoyaPreferences.normalizeModel(
            model.trim().ifBlank {
                context?.let { ZoyaPreferences(it).getSelectedModelSync() } ?: DEFAULT_MODEL
            }
        )
        val bodyJson = JSONObject().apply {
            put("imageBase64", Base64.encodeToString(jpegBytes, Base64.NO_WRAP))
            put("mimeType", "image/jpeg")
            put("prompt", prompt)
            put("userName", userName)
            put("assistantName", assistantName.trim().ifBlank { "Zoya" })
            put("moodName", mood.name)
            put("moodBehavior", mood.systemBehavior)
            put("language", language.label)
            put("model", selectedModel)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/zoya/vision")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null) {
                    val fallback = if (language == TalkLanguage.ENGLISH) {
                        "Photo captured, $firstName! Live AI vision server is unavailable right now — offline photo capture still works."
                    } else {
                        "$firstName Boss, photo capture ho gayi hai! Abhi Vision server reachable nahi hai — offline photo aur Screen Scanner available hain."
                    }
                    return@withContext ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(fallback))
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(
                    obj.optString("reply", "Image analyzed.")
                )
                ZoyaAiResult(reply = reply)
            }
        } catch (_: Exception) {
            val fallback = if (language == TalkLanguage.ENGLISH) {
                "Photo captured, $firstName! Live AI vision requires an active internet connection and optional Vision server."
            } else {
                "$firstName Boss, photo capture ho gayi hai! Cloud Camera AI Vision ke liye Internet aur optional Vision server chahiye hota hai."
            }
            ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(fallback))
        }
    }

    suspend fun generateMorningBriefing(
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        remindersText: String,
        model: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val baseUrl = resolveBackendBaseUrl()
        if (baseUrl.isBlank()) {
            return@withContext ZoyaAiResult(reply = "", error = null)
        }
        val selectedModel = ZoyaPreferences.normalizeModel(
            model.trim().ifBlank {
                context?.let { ZoyaPreferences(it).getSelectedModelSync() } ?: DEFAULT_MODEL
            }
        )
        val bodyJson = JSONObject().apply {
            put("userName", userName)
            put("assistantName", assistantName.trim().ifBlank { "Zoya" })
            put("moodName", mood.name)
            put("moodBehavior", mood.systemBehavior)
            put("language", language.label)
            put("remindersText", remindersText)
            put("model", selectedModel)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/zoya/briefing")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null) {
                    return@withContext ZoyaAiResult(reply = "", error = null)
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(obj.optString("reply", ""))
                ZoyaAiResult(reply = reply)
            }
        } catch (_: Exception) {
            ZoyaAiResult(reply = "", error = null)
        }
    }

    companion object {
        const val DEFAULT_MODEL = ZoyaPreferences.DEFAULT_MODEL
    }
}
