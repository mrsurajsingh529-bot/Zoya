package com.example.ai

import android.util.Base64
import com.example.BuildConfig
import com.example.data.ChatMessage
import com.example.data.MemoryFact
import com.example.data.TalkLanguage
import com.example.data.ZoyaMood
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

class GeminiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun resolveApiKey(userProvidedKey: String? = null): String? {
        val custom = userProvidedKey?.trim().orEmpty()
        if (custom.isNotBlank() && custom != "MY_GEMINI_API_KEY" && custom != "null") {
            return custom
        }
        val key = BuildConfig.GEMINI_API_KEY.trim()
        return if (key.isBlank() || key == "MY_GEMINI_API_KEY" || key == "null") null else key
    }

    suspend fun verifyApiKey(rawKey: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank() || trimmed == "MY_GEMINI_API_KEY" || trimmed == "null") {
            return@withContext false to "No key to check."
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$trimmed"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "aistudio-build")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    true to "Working • Connected to Gemini."
                } else {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Key rejected (HTTP ${response.code})."
                    false to errMsg
                }
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "Network error while checking key.")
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
        model: String,
        fastMode: Boolean,
        apiKeyOverride: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(apiKeyOverride)
            ?: return@withContext ZoyaAiResult(
                reply = "",
                error = "Gemini API key is not configured. Open Settings > Gemini AI & models to paste and save your key."
            )

        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }
        val memoryBlock = if (memories.isEmpty()) "None yet." else memories.joinToString("\n") { "- ${it.fact}" }
        val langInstruction = when (language) {
            TalkLanguage.URDU -> "Reply primarily in natural Roman Urdu / conversational Urdu mixed lightly with English if natural."
            TalkLanguage.HINDI -> "Reply primarily in natural conversational Hinglish / Hindi (Roman script easy to read and speak)."
            TalkLanguage.ENGLISH -> "Reply in natural, expressive English."
        }

        val systemPrompt = """
            You are $safeAssistantName AI (v4.7), a REAL Action AI Assistant created by $userName—NOT just a chatbot.
            User's name: $userName.
            Your character name: $safeAssistantName.
            Active Persona & Mood: ${mood.name} (${mood.emoji}) -> ${mood.systemBehavior}
            Language Rule: $langInstruction
            Keep responses concise (1-2 punchy sentences) unless the user asks for detailed explanation.
            
            User Memories (always remember these naturally):
            $memoryBlock
            
            CRITICAL RULE:
            You MUST trigger a real Android device/app action whenever the user asks to open an app, call someone, send WhatsApp, play a song, search Google/YouTube, set an alarm, or toggle torch/settings.
            NEVER reply "khol diya", "kar diya", "chala diya", or "call kar diya" without setting the matching "action" field!
            Return ONLY valid JSON with keys:
            {
              "reply": "warm short confirmation like 'Ho gaya Boss, YouTube khol diya!'",
              "action": "exact action string or null",
              "memoryToSave": "optional new fact about the user to remember or null"
            }
            
            Allowed action strings (use exact prefix):
            - "open_app:<app_name>" (e.g. YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify)
            - "youtube_search:<song_or_query>" (when user says "YouTube pe [song] chalao")
            - "play_music:<song_or_empty>" (when user says "gaana bajao" or "play music")
            - "google_search:<query>" (when user says "Google pe search karo ...")
            - "call:<contact_name_or_number>" (when user says "call Mumma" / "Papa ko call karo")
            - "whatsapp:<recipient>:<message>" (when user says "WhatsApp karo [name] ...")
            - "alarm:<time>:<title>" (when user says "alarm lagao" / "7 baje alarm set karo")
            - "torch_on" / "torch_off"
            - "bluetooth_on" / "bluetooth_off"
            - "wifi_on" / "wifi_off"
            - "brightness_full" / "brightness_low"
            - "lock_phone"
            - "touch_guard_on" / "touch_guard_off"
            - "edge_lighting_on" / "edge_lighting_off"
            - "open_live_camera" / "open_whiteboard"
            - "reminder:<time>:<title>"
            If no device/app action is requested, set "action" to null.
            If user says "yaad rakhna" / "remember that...", put the concise fact in "memoryToSave".
        """.trimIndent()

        val contentsArray = JSONArray()
        history.takeLast(8).forEach { msg ->
            contentsArray.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
            })
        }
        contentsArray.put(JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", userText)))
        })

        val bodyJson = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            })
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                if (fastMode) {
                    put("thinkingConfig", JSONObject().put("thinkingLevel", "LOW"))
                }
            })
        }

        executeRequest(apiKey, model, bodyJson)
    }

    suspend fun analyzeImageWithZoya(
        jpegBytes: ByteArray,
        prompt: String,
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        model: String,
        apiKeyOverride: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(apiKeyOverride)
            ?: return@withContext ZoyaAiResult(
                reply = "",
                error = "Gemini API key is not configured. Open Settings > Gemini AI & models to paste and save your key."
            )

        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val langHint = when (language) {
            TalkLanguage.URDU -> "Reply in conversational Roman Urdu."
            TalkLanguage.HINDI -> "Reply in natural conversational Hindi/Hinglish."
            TalkLanguage.ENGLISH -> "Reply in natural English."
        }

        val bodyJson = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put(
                    "text",
                    "You are $safeAssistantName AI talking to $userName in ${mood.name} mood (${mood.systemBehavior}). $langHint Keep it clear, helpful, and under 3 sentences. Return JSON: {\"reply\": \"...\", \"action\": null, \"memoryToSave\": null}."
                )))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("inlineData", JSONObject().apply {
                            put("mimeType", "image/jpeg")
                            put("data", base64Image)
                        })
                    })
                    put(JSONObject().put("text", prompt))
                })
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        executeRequest(apiKey, model, bodyJson)
    }

    suspend fun generateMorningBriefing(
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        remindersText: String,
        model: String,
        apiKeyOverride: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(apiKeyOverride)
            ?: return@withContext ZoyaAiResult(
                reply = "",
                error = "Gemini API key is not configured. Open Settings > Gemini AI & models to paste and save your key."
            )

        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }
        val prompt = """
            You are $safeAssistantName AI. Give a warm Good Morning briefing to $userName in ${mood.name} mood (${mood.systemBehavior}) in ${language.label}.
            Mention today's weather is 24°C and clear, remind them of their tasks: $remindersText, and add an uplifting wish.
            Return JSON: {"reply": "...", "action": null, "memoryToSave": null}.
        """.trimIndent()

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }
        executeRequest(apiKey, model, bodyJson)
    }

    private fun executeRequest(apiKey: String, model: String, bodyJson: JSONObject): ZoyaAiResult {
        val validModel = when (model) {
            "gemini-4-hydrogen", "gemini-3.1-flash-lite", "gemini-4-neon" -> model
            else -> "gemini-4-hydrogen"
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$validModel:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "aistudio-build")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull() ?: "Gemini API error (${response.code})"
                    return ZoyaAiResult(reply = "", error = errMsg)
                }
                val root = JSONObject(raw)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()

                if (text.isBlank()) {
                    return ZoyaAiResult(reply = "", error = "Empty response from Gemini.")
                }

                runCatching {
                    val clean = text.trim()
                        .removePrefix("```json")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()
                    val obj = JSONObject(clean)
                    val reply = obj.optString("reply", text)
                    val action = obj.optString("action", "").takeIf { it.isNotBlank() && it != "null" }
                    val mem = obj.optString("memoryToSave", "").takeIf { it.isNotBlank() && it != "null" }
                    ZoyaAiResult(reply = reply, action = action, memoryToSave = mem)
                }.getOrElse {
                    ZoyaAiResult(reply = text)
                }
            }
        } catch (e: Exception) {
            ZoyaAiResult(reply = "", error = e.localizedMessage ?: "Network request failed.")
        }
    }
}
