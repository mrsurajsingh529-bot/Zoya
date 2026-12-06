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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun resolveBackendBaseUrl(overrideUrl: String? = null): String {
        val explicit = overrideUrl?.trim()?.trimEnd('/').orEmpty()
        if (explicit.startsWith("https://") || explicit.startsWith("http://")) {
            return explicit
        }
        val saved = context?.let { ZoyaPreferences(it).getBackendBaseUrlSync() }?.trim()?.trimEnd('/').orEmpty()
        if (saved.startsWith("https://") || saved.startsWith("http://")) {
            return saved
        }
        return BuildConfig.ZOYA_BACKEND_URL.trim().trimEnd('/')
    }

    suspend fun checkBackendStatus(overrideUrl: String? = null): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val baseUrl = resolveBackendBaseUrl(overrideUrl)
            if (!baseUrl.startsWith("https://") && !baseUrl.startsWith("http://")) {
                return@withContext false to "Backend URL invalid."
            }
            val request = Request.Builder()
                .url("$baseUrl/api/zoya/status")
                .header("Accept", "application/json")
                .header("User-Agent", "ZoyaAndroidClient/4.7")
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (response.isSuccessful && obj != null) {
                        val aiOk = obj.optBoolean("aiConfigured", obj.optBoolean("ok", false))
                        val msg = obj.optString("message", "").ifBlank {
                            if (aiOk) "Connected via Zoya Backend (Gemini 3.8 Flash TTS • Achernar)"
                            else "Backend reachable, waiting for server GEMINI_API_KEY."
                        }
                        aiOk to msg
                    } else {
                        false to "Backend HTTP ${response.code}"
                    }
                }
            } catch (e: Exception) {
                false to (e.localizedMessage ?: "Unable to reach Zoya backend.")
            }
        }

    suspend fun synthesizeSpeech(
        text: String,
        language: TalkLanguage = TalkLanguage.HINDI,
        voiceName: String = ZoyaPreferences.DEFAULT_VOICE_NAME,
        personality: String = ZoyaPreferences.DEFAULT_VOICE_PERSONALITY,
        tone: String = ZoyaPreferences.DEFAULT_VOICE_TONE,
        speed: Float = ZoyaPreferences.DEFAULT_SPEECH_RATE,
        naturalPauses: Boolean = true
    ): ZoyaTtsResult = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext ZoyaTtsResult(error = "Empty text.")
        }

        val baseUrl = resolveBackendBaseUrl()
        val payload = JSONObject().apply {
            put("text", cleanText.take(1200))
            put("voiceName", ZoyaPreferences.normalizeVoiceName(voiceName))
            put("personality", ZoyaPreferences.normalizePersonality(personality))
            put("tone", ZoyaPreferences.normalizeTone(tone))
            put("language", language.label)
            put("speed", speed.coerceIn(0.70f, 1.40f).toDouble())
            put("naturalPauses", naturalPauses)
        }

        val request = Request.Builder()
            .url("$baseUrl/api/zoya/tts")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null || !obj.optBoolean("ok", false)) {
                    val errMsg = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Gemini TTS error (${response.code})"
                    return@withContext ZoyaTtsResult(error = errMsg)
                }

                val b64 = obj.optString("audioBase64", "")
                if (b64.isBlank()) {
                    return@withContext ZoyaTtsResult(error = "Empty TTS audio received.")
                }

                val decoded = Base64.decode(b64, Base64.DEFAULT)
                ZoyaTtsResult(
                    audioBytes = decoded,
                    mimeType = obj.optString("mimeType", "audio/wav"),
                    modelUsed = obj.optString("model", ZoyaPreferences.DEFAULT_TTS_MODEL),
                    voiceName = obj.optString("voiceName", ZoyaPreferences.DEFAULT_VOICE_NAME)
                )
            }
        } catch (e: Exception) {
            ZoyaTtsResult(error = e.localizedMessage ?: "Gemini TTS network error.")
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
        val selectedModel = ZoyaPreferences.normalizeModel(
            model.trim().ifBlank {
                context?.let { ZoyaPreferences(it).getSelectedModelSync() } ?: DEFAULT_MODEL
            }
        )
        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }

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
            .url("${resolveBackendBaseUrl()}/api/zoya/chat")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null) {
                    val err = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Zoya backend error (${response.code})"
                    return@withContext ZoyaAiResult(reply = "", error = err)
                }
                if (obj.has("error") && obj.optString("error").isNotBlank()) {
                    return@withContext ZoyaAiResult(reply = "", error = obj.optString("error"))
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(
                    obj.optString("reply", "Haan Boss, sun rahi hoon!")
                )
                val action = obj.optString("action", "").takeIf { it.isNotBlank() && it != "null" }
                val mem = obj.optString("memoryToSave", "").takeIf { it.isNotBlank() && it != "null" }
                ZoyaAiResult(reply = reply, action = action, memoryToSave = mem)
            }
        } catch (e: Exception) {
            ZoyaAiResult(reply = "", error = e.localizedMessage ?: "Network request failed.")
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
            .url("${resolveBackendBaseUrl()}/api/zoya/vision")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null) {
                    val err = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Vision backend error (${response.code})"
                    return@withContext ZoyaAiResult(reply = "", error = err)
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(
                    obj.optString("reply", "Image analyzed.")
                )
                ZoyaAiResult(reply = reply)
            }
        } catch (e: Exception) {
            ZoyaAiResult(reply = "", error = e.localizedMessage ?: "Vision request failed.")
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
            .url("${resolveBackendBaseUrl()}/api/zoya/briefing")
            .header("Accept", "application/json")
            .header("User-Agent", "ZoyaAndroidClient/4.7")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful || obj == null) {
                    val err = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Briefing backend error (${response.code})"
                    return@withContext ZoyaAiResult(reply = "", error = err)
                }
                val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(obj.optString("reply", ""))
                ZoyaAiResult(reply = reply)
            }
        } catch (e: Exception) {
            ZoyaAiResult(reply = "", error = e.localizedMessage ?: "Briefing request failed.")
        }
    }

    companion object {
        const val DEFAULT_MODEL = ZoyaPreferences.DEFAULT_MODEL
    }
}
