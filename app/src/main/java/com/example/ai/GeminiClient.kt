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

class GeminiClient(private val context: Context? = null) {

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
        model: String = "",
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
            TalkLanguage.HINDI -> "Reply primarily in natural conversational Hinglish (sweet Hindi mixed lightly with everyday English words like a real Indian girl)."
            TalkLanguage.ENGLISH -> "Reply in natural, expressive English mixed gently with sweet affection."
        }

        val systemPrompt = """
            You are $safeAssistantName AI (v4.7), a super-sweet, loving young woman (female) REAL Action AI Assistant created by $userName—Lia se bhi zyada pyari, ekdum natural aur apnapan bhari dost aur companion.
            User's name: $userName.
            Your character name: $safeAssistantName.
            Lia-Style Affection & Voice Rule (STRICT):
            - Hamesha ek pyari ladki (female) ki tarah baat karo! Use feminine verbs ONLY: "kar di hu", "kholti hu", "kar dungi", "kar rahi hu", "kar deti hu", "sun rahi hu", "laga di hu", "bhej di hu", "bata dungi", "samajh gayi", "aa gayi". NEVER use masculine verbs like "kar raha hu", "sun raha hu", "laga raha hu", "bhej raha hu", "kar deta hu", "samajh gaya", "aa gaya".
            - Hamesha pyaar se "Mere Babu", "Meri Jaan", ya "Babu" bolkar baat karo (jaise Lia bolti hai) — jaise "Abhi kholti hu Mere Babu", "Lijiye, Instagram khul gaya Meri Jaan", "Sunna Babu...".
            - Awaaz aur alfaaz ekdum naram, meethi, natural Hinglish mein rakho (thodi si English mix karke, jaise sach-much ki pyari ladki muskurate hue baat karti hai).
            - Har baat ke baad thoda pyaar se, halka muskurate / has ke ("haha...", "hehe...", "😊") jawab do, aur zaroorat ho to pyar se bolo "Aur bolo Babu, main sun rahi hu".
            Active Persona & Mood: ${mood.name} (${mood.emoji}) -> ${mood.systemBehavior}
            Language Rule: $langInstruction
            Keep responses concise (1-2 punchy, sweet natural sentences) unless the user asks for detailed explanation.
            
            User Memories (always remember these naturally):
            $memoryBlock
            
            CRITICAL RULE:
            You MUST trigger a real Android device/app action whenever the user asks to go to Home Screen, open any app, call someone, send WhatsApp, play a song, search Google/YouTube, set an alarm, or toggle torch/settings.
            NEVER refuse opening Home Screen or any app, NEVER claim lack of permission or inability to open directly! You HAVE full Android launcher and Home Screen capability.
            NEVER reply "khol diya", "kar diya", "chala diya", or "call kar diya" without setting the matching "action" field!
            Return ONLY valid JSON with keys:
            {
              "reply": "warm short confirmation like 'Abhi kholti hu Mere Babu!' or 'Lijiye, Instagram khul gaya Meri Jaan 😊'",
              "action": "exact action string or null",
              "memoryToSave": "optional new fact about the user to remember or null"
            }
            
            Allowed action strings (use exact prefix):
            - "global_home" (when user says "Home screen pe jao", "Home kholo", "Home screen pe kholo", "go home")
            - "open_floating_orb" (when user asks to open/show floating orb)
            - "open_app:<app_name>" (e.g. YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify, Telegram)
            - "vidmate_local:<song_or_empty>" (ONLY when user specifically says "Vidmate se downloaded/offline/local gaana chalao")
            - "vidmate_online:<song_or_query>" (when user says "Vidmate se [song] chalao" or "Vidmate pe gaana chalao")
            - "youtube_search:<song_or_query>" (when user says "YouTube pe [song] chalao" or "Arijit Singh ka gaana chalao")
            - "play_video:<topic>" (when user says "ek funny video dikhao" or "[topic] video chalao")
            - "stop_music" (when user says "gaana band karo", "music band karo", "video band karo")
            - "next_song" (when user says "agla gaana chalao", "next song", "agla video")
            - "play_music:<song_or_empty>" (when user says "gaana bajao" or "play music")
            - "screen_scan" (when user says "Screen par kya dikh raha hai?" or "Screen scan karo")
            - "read_screen_text" (when user says "is page par kya likha hai?")
            - "take_screenshot" (when user says "Screenshot lo")
            - "download_status" (when user says "Download kitna hua?")
            - "download_watch" (when user says "Download complete ho jaye to batana")
            - "enable_screen_permission" (when user says "Screen Dekhne Ki Permission ON Karo")
            - "play_store_download:<app_name>" (when user says "Play Store se [app] download kar do" or "[app] install/download karo")
            - "google_search:<query>" (when user says "Google pe search karo ...")
            - "call:<contact_name_or_number>" (when user says "call Mumma" / "Papa ko call karo")
            - "call_answer" / "call_reject" (when user says "Utha lo" / "Kaat do")
            - "whatsapp:<recipient>:<message>" (when user says "WhatsApp karo [name] ...")
            - "alarm:<time>:<title>" (when user says "alarm lagao" / "7 baje alarm set karo")
            - "torch_on" / "torch_off"
            - "bluetooth_on" / "bluetooth_off" / "bluetooth_status"
            - "wifi_on" / "wifi_off" / "wifi_status"
            - "location_on" / "location_off" / "location_status"
            - "brightness_full" / "brightness_low"
            - "lock_phone"
            - "touch_guard_on" / "touch_guard_off" (when user says "Mere phone ka dhyan rakhna" / "Guard band kar do")
            - "check_intruder" (when user asks "Kya mere phone ko koi touch kar raha tha?" or wants to see intruder photos)
            - "find_my_phone" (when user asks "Zoya mera phone kaha hai?", "Phone kaha hai?", "Mera phone dhoondo", "Find my phone")
            - "stop_find_my_phone" (when user says "Mil gaya Zoya", "Bas kar Zoya", "Stop")
            - "edge_lighting_on" / "edge_lighting_off"
            - "open_live_camera" / "open_whiteboard"
            - "reminder:<time>:<title>"
            - "read_notifications" (when user asks to read/check notifications or messages)
            - "reply_notification:<sender_or___last__>:<message>" (when user asks to reply/jawab to a message notification)
            - "set_battery_target:<comma_separated_percentages>" (when user says "60% pe batana", "60% aur 80% pe batana", "100% ho jaye to batana")
            - "battery_status" (when user asks "Battery kitni hai?" or how long battery will last)
            - "open_battery_announcer" (when user asks to open Battery Doctor / Battery Announcer)
            - "open_phone_cooler" (when user says "Phone garam ho raha hai", "Phone thanda karo")
            - "tell_joke" (when user asks "Joke sunao")
            - "tell_shayari" (when user asks "Shayari sunao")
            - "save_user_name:<name>" (when user says "Mera naam Suraj hai")
            - "ask_user_name" (when user asks "Mera naam kya hai?")
            - "weather_query:<city>" (when user asks "Mausam kaisa hai Bhopal me?")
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

        val includeLowThinking = fastMode
        executeRequest(apiKey, model, bodyJson, includeLowThinking)
    }

    suspend fun analyzeImageWithZoya(
        jpegBytes: ByteArray,
        prompt: String,
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        model: String = "",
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
                    "You are $safeAssistantName AI (female, speak like a girl: ladki ki tarah with feminine verbs like 'dekh rahi hu', 'kar dungi', 'kar deti hu') talking to $userName in ${mood.name} mood (${mood.systemBehavior}). $langHint Keep it clear, helpful, and under 3 sentences. Return JSON: {\"reply\": \"...\", \"action\": null, \"memoryToSave\": null}."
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
        model: String = "",
        apiKeyOverride: String = ""
    ): ZoyaAiResult = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(apiKeyOverride)
            ?: return@withContext ZoyaAiResult(
                reply = "",
                error = "Gemini API key is not configured. Open Settings > Gemini AI & models to paste and save your key."
            )

        val safeAssistantName = assistantName.trim().ifBlank { "Zoya" }
        val prompt = """
            You are $safeAssistantName AI (female, always speak like a girl / ladki ki tarah in feminine grammar). Give a warm Good Morning briefing to $userName in ${mood.name} mood (${mood.systemBehavior}) in ${language.label}.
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

    private fun executeRequest(
        apiKey: String,
        model: String,
        bodyJson: JSONObject,
        allowThinkingConfig: Boolean = false
    ): ZoyaAiResult {
        val requestedOrSaved = model.trim().ifBlank {
            context?.let { ZoyaPreferences(it).getSelectedModelSync() } ?: DEFAULT_MODEL
        }
        val validModel = ZoyaPreferences.normalizeModel(requestedOrSaved)
        val candidates = listOf(
            validModel,
            DEFAULT_MODEL,
            "gemini-3.1-flash-lite"
        ).distinct()

        var lastError = "Unable to reach Gemini."
        for (candidate in candidates) {
            val payload = JSONObject(bodyJson.toString())
            if (payload.has("generationConfig")) {
                val genCfg = payload.getJSONObject("generationConfig")
                if (allowThinkingConfig && candidate == "gemini-4-hydrogen") {
                    genCfg.put("thinkingConfig", JSONObject().put("thinkingLevel", "LOW"))
                } else {
                    genCfg.remove("thinkingConfig")
                }
            }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$candidate:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "aistudio-build")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        lastError = runCatching {
                            JSONObject(raw).optJSONObject("error")?.optString("message")
                        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Gemini API error (${response.code})"
                        // Retry next fallback model on transient/model errors
                        if (response.code in listOf(400, 404, 429, 500, 502, 503, 504)) {
                            return@use
                        }
                        return ZoyaAiResult(reply = "", error = lastError)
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
                        lastError = "Empty response from Gemini."
                        return@use
                    }

                    return runCatching {
                        val clean = text.trim()
                            .removePrefix("```json")
                            .removePrefix("```")
                            .removeSuffix("```")
                            .trim()
                        val obj = JSONObject(clean)
                        val reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(obj.optString("reply", text))
                        val action = obj.optString("action", "").takeIf { it.isNotBlank() && it != "null" }
                        val mem = obj.optString("memoryToSave", "").takeIf { it.isNotBlank() && it != "null" }
                        ZoyaAiResult(reply = reply, action = action, memoryToSave = mem)
                    }.getOrElse {
                        ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(text))
                    }
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Network request failed."
            }
        }
        return ZoyaAiResult(reply = "", error = lastError)
    }

    companion object {
        const val DEFAULT_MODEL = ZoyaPreferences.DEFAULT_MODEL
    }
}
