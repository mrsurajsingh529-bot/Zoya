package com.example.system

import android.app.Activity
import com.example.MainActivity
import com.example.ZoyaCrashHandler
import com.example.data.AppScreen
import java.util.Locale

object ZoyaCommandEngine {

    private fun parseReplyCommand(raw: String): Pair<String, String>? {
        val trimmed = raw.trim()

        // Pattern A: "[sender] ko reply karo - [message]" or "isko reply karo - [message]"
        Regex(
            "(?i)^(.+?)\\s+ko\\s+(?:reply\\s*(?:karo|kar|do|de\\s*do)?|jawab\\s*(?:de\\s*do|do|de|dena)?)\\b\\s*[-:–—]?\\s*(.*)$"
        ).find(trimmed)?.let { m ->
            val who = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            val sender = if (who.lowercase() in listOf("isko", "inse", "usko", "unhe", "inhe")) "__last__" else who
            if (msg.isNotBlank()) return sender to msg
        }

        // Pattern B: "reply to [sender] - [message]"
        Regex(
            "(?i)^reply\\s+to\\s+(.+?)\\s*[-:–—]+\\s*(.+)$"
        ).find(trimmed)?.let { m ->
            val who = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (who.isNotBlank() && msg.isNotBlank()) return who to msg
        }

        // Pattern C: "isko reply karo - [message]" / "jawab de do - [message]" / "reply - [message]"
        Regex(
            "(?i)^(?:(?:isko|inse|unhe|inhe|is\\s+message\\s+ko)\\s+)?(?:reply\\s*(?:karo|kar|do|de\\s*do)?|jawab\\s*(?:de\\s*do|do|de|dena)?)\\b\\s*[-:–—]?\\s*(.+)$"
        ).find(trimmed)?.let { m ->
            val msg = m.groupValues[1].trim()
            if (msg.isNotBlank()) return "__last__" to msg
        }

        return null
    }

    private fun parseWhatsAppCommand(raw: String): String? {
        val cleanedRaw = raw.trim()
            .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|siri|jiya|joya)[,!?.:\\s]*"), "")
            .replace(Regex("(?:व्हाट्सएप|वाट्सएप|व्हॉट्सऐप|वॉट्सऐप)"), "whatsapp")
            .trim()
        if (!Regex("(?i)(whatsapp|message|msg|sms)").containsMatchIn(cleanedRaw)) return null
        if (Regex("(?i)\\b(auto\\s*reply|autoreply|padh|padho|read|check|aaya)\\b").containsMatchIn(cleanedRaw)) return null

        fun cleanRecipient(s: String) = s
            .replace(Regex("(?i)^(?:please|zara|bhai|yaar)\\s+"), "")
            .trimEnd(',', ':', ' ')
            .trim()

        fun cleanMessage(s: String) = s
            .trimStart('-', ':', '–', '—', ',', ' ')
            .replace(Regex("(?i)^(?:ki|that)\\s+"), "")
            .trim()

        // Pattern 1: "Ammi ko WhatsApp/message pe bol/bhej de - mai 10 min me aa rahi hu"
        Regex(
            "(?i)^(.+?)\\s+ko\\s+(?:whatsapp|message|msg|sms)\\s*(?:pe|par|per|me|mein)?\\s*(?:bol\\s*(?:de|do|dena)?|bolo|kah\\s*(?:de|do)?|keh\\s*(?:de|do)?|bhej\\s*(?:de|do|dena)?|bhejo|likh\\s*(?:de|do)?|likho|message\\s*(?:karo|kar\\s*do|bhejo|bhej\\s*do)?|msg\\s*(?:karo|kar\\s*do|bhejo)?|send\\s*(?:karo|kar\\s*do)?|karo|kar\\s*do)?\\b(.*)$"
        ).find(cleanedRaw)?.let { m ->
            val recipient = cleanRecipient(m.groupValues[1])
            val msg = cleanMessage(m.groupValues[2])
            if (recipient.isNotBlank() && msg.isNotBlank()) {
                return "whatsapp:$recipient:$msg"
            }
        }

        // Pattern 2: "WhatsApp/Message pe Ammi ko bol/bhej de - mai 10 min me aa rahi hu"
        Regex(
            "(?i)^(?:whatsapp|message|msg|sms)\\s*(?:pe|par|per|me|mein|karo|kar\\s*do|bhejo|bhej\\s*do|send|message|msg)?\\s+(.+?)\\s+ko\\s*(?:bol\\s*(?:de|do|dena)?|bolo|kah\\s*(?:de|do)?|keh\\s*(?:de|do)?|bhej\\s*(?:de|do|dena)?|bhejo|likh\\s*(?:de|do)?|likho|message\\s*(?:karo|kar\\s*do|bhejo)?|msg\\s*(?:karo|bhejo)?|send\\s*(?:karo|kar\\s*do)?|karo|kar\\s*do)?\\b(.*)$"
        ).find(cleanedRaw)?.let { m ->
            val recipient = cleanRecipient(m.groupValues[1])
            val msg = cleanMessage(m.groupValues[2])
            if (recipient.isNotBlank() && msg.isNotBlank()) {
                return "whatsapp:$recipient:$msg"
            }
        }

        // Pattern 3: Fallback when messaging verb is present
        if (Regex("(?i)\\b(bol|bhej|bhejo|send|message|msg|likh|karo|chat)\\b").containsMatchIn(cleanedRaw)) {
            val afterWa = cleanedRaw
                .replace(Regex("(?i)\\b(whatsapp|karo|kar|do|de|send|bhej|bhejo|bol|bolo|likh|message|msg|sms|chat|to|pe|par|per|please|zara)\\b"), " ")
                .replace(Regex("[-:–—]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (afterWa.isNotBlank()) {
                val koParts = afterWa.split(Regex("(?i)\\s+ko\\s+"), limit = 2)
                if (koParts.size == 2 && koParts[0].trim().isNotBlank() && koParts[1].trim().isNotBlank()) {
                    return "whatsapp:${koParts[0].trim()}:${koParts[1].trim()}"
                }
                val words = afterWa.split(Regex("\\s+"), limit = 2)
                val recipient = words.getOrNull(0).orEmpty()
                val msg = words.getOrNull(1).orEmpty()
                if (recipient.isNotBlank() && msg.isNotBlank()) {
                    return "whatsapp:$recipient:$msg"
                }
            }
        }

        return null
    }

    private fun isCasualGreetingOrChat(input: String): Boolean {
        val cleaned = input.trim().lowercase()
            .replace(Regex("(?i)\\b(hey|hi|hy|hello|hii+|oye|ok|okay|suno|sun|please|zoya|jiya|joya|boss)\\b"), " ")
            .replace(Regex("[!?.,:\\s]+"), " ")
            .trim()
        if (cleaned.isEmpty()) return true
        return Regex("(?i)^(?:kaise\\s*ho|kaisi\\s*ho|kya\\s*haal(?:\\s*hai)?|sab\\s*theek|good\\s*(?:morning|evening|night|afternoon)|namaste|salaam|salam|assalam\\s*walaikum|how\\s*are\\s*you|what\\s*is\\s*up|what'?s\\s*up|kya\\s*kar\\s*rahi\\s*ho|kuch\\s*nahi|thank\\s*you|thanks|shukriya|bye|good\\s*bye)$").matches(cleaned)
    }

    const val OFFLINE_WELCOME_SPEECH =
        "Net nahi hai Boss, phir bhi sab kar dungi, bolo kya karna hai"
    const val OFFLINE_NET_REQUIRED_SPEECH =
        "Boss, iske liye Net chahiye, Net aate hi kar dungi"

    fun normalizeAppLockTarget(rawApp: String): String {
        val trimmed = rawApp.replace(Regex("\\s+"), " ").trim()
        if (trimmed.isBlank()) return ""
        return trimmed.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    fun detectAppLockCommand(raw: String): String? {
        val trimmed = raw.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.isBlank()) return null
        if (Regex("(?i)\\b(?:phone|mobile|screen|device)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(?:voice\\s*lock|auto\\s*care|pin\\s*(?:set|change|badlo))\\b").containsMatchIn(lower)
        ) {
            return null
        }
        val isUnlock = Regex("(?i)\\b(?:unlock|un\\s*lock)\\b").containsMatchIn(lower) ||
            (Regex("(?i)\\block\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(?:hatao|hatana|kholo|khol|remove|band|off)\\b").containsMatchIn(lower))
        val isLock = !isUnlock && Regex("(?i)\\block\\b").containsMatchIn(lower)
        if (!isUnlock && !isLock) return null

        val cleaned = trimmed
            .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|jiya|joya)[,!?.:\\s]*"), "")
            .replace(
                Regex("(?i)\\b(hey|zoya|jiya|joya|boss|please|zara|bhai|app|apps|ko|pe|par|ka|ki|ke|unlock|un\\s*lock|lock|kholo|khol|hatao|hatana|band|off|remove|kar|karo|karna|do|de|dijiye|mera|meri)\\b"),
                " "
            )
            .replace(Regex("[?!.,:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return null
        val target = normalizeAppLockTarget(cleaned)
        return "${if (isUnlock) "app_unlock" else "app_lock"}:$target"
    }

    fun isNetRequiredAction(action: String?): Boolean {
        if (action.isNullOrBlank()) return false
        return action.startsWith("youtube_search:") ||
            action.startsWith("play_video:") ||
            action.startsWith("vidmate_online:") ||
            action.startsWith("google_search:") ||
            action.startsWith("play_store_download:") ||
            action.startsWith("weather_query:") ||
            action == "sos_emergency"
    }

    private val liaSmileClosers = listOf(
        "... haha, aur kuch Mere Babu?",
        "... hehe 😊",
        "... haha, bolte raho Meri Jaan!"
    )
    private var liaCloserIdx = 0

    fun decorateLiaWarmReply(raw: String, action: String? = null): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "Haan Mere Babu, main sun rahi hu... haha 😊"
        if (Regex("(?i)^(?:Error:|Net nahi hai Boss|Boss,\\s*Permission de do\\?|Babu,\\s*ye wali permission de do na|Babu,\\s*WhatsApp wali permission de do na|Babu,\\s*nahi gaya|Ho gaya Babu,\\s*gana chala diya|Ho gaya Babu,\\s*.+?\\s+ko WhatsApp pe bhej diya|Ho gaya Babu,\\s*Torch|Haan Babu,\\s*bolo|Boss,\\s*pehle Zoya Touch Control|Boss,\\s*(?:phone me\\s+)?(?:VidMate|YouTube)\\b|Babu,\\s*ye app phone me installed nahi hai|Yahan tap kar du Boss\\?|Good Morning Boss|Boss,\\s*11 baj gaye|Boss,\\s*kya hua|Are wah Boss|Boss,\\s*pehle khana|Boss,\\s*abhi ke abhi)").containsMatchIn(trimmed)) {
            return DeviceHardwareHelper.enforceFemaleZoyaGrammar(trimmed)
        }
        if (action == "find_my_phone" || action == "offline_net_required" || action == "torch_on" || action == "torch_off" || action?.startsWith("whatsapp:") == true || action?.startsWith("touch_prepare_") == true) {
            return trimmed
        }

        var warm = DeviceHardwareHelper.enforceFemaleZoyaGrammar(trimmed)
            .replace(Regex("\\bHo gaya Boss\\b", RegexOption.IGNORE_CASE), "Ho gaya Mere Babu")
            .replace(Regex("\\bKhol di hu Boss\\b", RegexOption.IGNORE_CASE), "Khol di hu Mere Babu")
            .replace(Regex("\\bChala di hu Boss\\b", RegexOption.IGNORE_CASE), "Chala di hu Meri Jaan")
            .replace(Regex("\\bLaga di hu Boss\\b", RegexOption.IGNORE_CASE), "Laga di hu Mere Babu")
            .replace(Regex("\\bBhej di hu Boss\\b", RegexOption.IGNORE_CASE), "Bhej di hu Meri Jaan")
            .replace(Regex("\\bKar di hu Boss\\b", RegexOption.IGNORE_CASE), "Kar di hu Mere Babu")
            .replace(Regex("\\bDekhti hu Boss\\b", RegexOption.IGNORE_CASE), "Dekhti hu Mere Babu")
            .replace(Regex("\\bTheek hai Boss\\b", RegexOption.IGNORE_CASE), "Theek hai Mere Babu")
            .replace(Regex("\\bMil gaya na Boss\\b", RegexOption.IGNORE_CASE), "Mil gaya na Mere Babu")
            .replace(Regex("\\bAre Boss,", RegexOption.IGNORE_CASE), "Are Mere Babu,")
            .replace(Regex("\\bShant ho jao Boss,", RegexOption.IGNORE_CASE), "Shant ho jao Mere Babu,")
            .replace(Regex("(?<!(?:haha|hehe|hihi)[,.\\s]*)\\bChalo Boss\\b", RegexOption.IGNORE_CASE), "Haha, Chalo Boss")
            .replace(Regex("\\bYes Boss,", RegexOption.IGNORE_CASE), "Yes Mere Babu,")
            .replace(Regex("\\bBoliye Boss\\b", RegexOption.IGNORE_CASE), "Bolo Mere Babu")
            .replace(Regex("\\bBoss,", RegexOption.IGNORE_CASE), "Babu,")
            .replace(Regex("\\bBoss\\b(?![\\s\\w]*(?:Ready Hai|!|,))", RegexOption.IGNORE_CASE), "Mere Babu")

        val isExactAppLaunch =
            warm == "Abhi kholti hu Mere Babu" ||
                warm == "Lijiye, Instagram khul gaya Meri Jaan"
        val isSensitiveMood =
            action == "mood_udaas" || action == "mood_neend" || action == "mood_gussa"
        val alreadySmiling = Regex(
            "(?i)(?:haha|hehe|hihi|😊|😄|❤️|😘|✨|meri jaan|mere babu|babu\\b)"
        ).containsMatchIn(warm)

        if (!isExactAppLaunch && !isSensitiveMood && !alreadySmiling) {
            val closer = liaSmileClosers[liaCloserIdx % liaSmileClosers.size]
            liaCloserIdx += 1
            warm = "${warm.trimEnd('.', '!')} $closer"
        } else if (
            !isExactAppLaunch &&
            !isSensitiveMood &&
            action != null &&
            !action.startsWith("mood_") &&
            !Regex("(?i)(?:haha|hehe|hihi|😊|😄|❤️)").containsMatchIn(warm) &&
            warm.length < 90
        ) {
            warm = "$warm ... haha 😊"
        }
        return warm
    }

    fun formatOfflineReply(action: String, onlineReply: String): String {
        if (action.startsWith("mood_")) return onlineReply
        if (action == "torch_on" || action == "torch_off") return onlineReply
        return when {
            action.startsWith("open_app:") ||
                action == "global_home" ||
                action == "open_camera" ||
                action == "open_live_camera" ||
                action == "open_whiteboard" -> {
                if (Regex("(?i)(lock\\s*hai|installed\\s*nahi|Mere\\s*Babu|Meri\\s*Jaan)").containsMatchIn(onlineReply)) {
                    onlineReply
                } else {
                    "Abhi kholti hu Mere Babu"
                }
            }
            action.startsWith("play_music:") ||
                action.startsWith("vidmate_local:") ||
                action == "next_song" -> {
                if (Regex("(?i)(?:nahi\\s*mila|gana\\s*chala\\s*diya)").containsMatchIn(onlineReply)) {
                    onlineReply
                } else {
                    "Chala di hu Meri Jaan"
                }
            }
            action.startsWith("call:") || action.startsWith("call_direct:") -> "Laga di hu Mere Babu"
            action.startsWith("alarm:") || action.startsWith("timer:") || action.startsWith("reminder:") -> "Laga di hu Mere Babu"
            action.startsWith("app_lock:") ||
                action.startsWith("app_unlock:") ||
                action == "wifi_on" ||
                action == "wifi_off" ||
                action == "bluetooth_on" ||
                action == "bluetooth_off" ||
                action == "brightness_full" ||
                action == "brightness_low" ||
                action == "open_notifications_panel" ||
                action == "location_on" ||
                action == "location_off" -> "Kar di hu Mere Babu"
            else -> onlineReply
        }
    }

    fun detectLocalCommand(input: String): String? {
        return try {
            detectLocalCommandInternal(input)
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                sourceTag = "ZoyaCommandEngine.detectLocalCommand",
                throwable = t
            )
            null
        }
    }

    private fun detectLocalCommandInternal(input: String): String? {
        val raw = input.trim()
        val lower = raw.lowercase()
        if (isCasualGreetingOrChat(raw)) return null

        // Feature 9B: Screen Scanner, Page Text Reader, Screenshot & Download Tracker (isolated from normal chat)
        detectFeature9BCommand(raw)?.let { return it }

        // Feature 9C: Play Store Se App Download (isolated from normal chat & Vidmate)
        detectFeature9CCommand(raw)?.let { return it }

        // Offline App Lock / Unlock ("Zoya, Gallery Lock kar do") — MUST run before Phone Lock!
        detectAppLockCommand(raw)?.let { return it }

        // Feature 10B-1: Phone Lock ("Hey Zoya, Phone Lock Karo")
        detectFeature10B1Command(raw)?.let { return it }

        // Feature LAST: Hide Mode ("Zoya, Chhup jao" / "Zoya, Wapas aao") + SOS ("Zoya, Emergency hai")
        detectFeatureLastCommand(raw)?.let { return it }

        // Zoya Touch Control (Screen Tap, Pointer, Type, Delete, Send, Scroll, Back)
        detectTouchControlCommand(raw)?.let { return it }

        // 0. Notification READ (Direct local read, NEVER Gemini)
        if ((Regex("(?i)\\b(notifications?|notif)\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(padh|padho|bata|batao|sunao|read|check|show|dekho|kya|aaya|aaye|hai)\\b").containsMatchIn(lower)) ||
            Regex("(?i)\\b(message|messages|msg)\\s+(padh|padho|padh\\s*ke|batao|sunao|check\\s*karo|aaya)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(padh\\s*ke\\s*batao|notification\\s*padh)\\b").containsMatchIn(lower) ||
            Regex("(?i)^(kya\\s+aaya\\s+hai\\??|koi\\s+(naya\\s+)?(message|notification)\\s+aaya\\s+hai\\??|read\\s+notifications?)$").containsMatchIn(lower)
        ) {
            return "read_notifications"
        }

        // 0b. Notification REPLY (Direct RemoteInput / Instagram fallback, NEVER Gemini)
        if (Regex("(?i)\\b(reply|jawab)\\b").containsMatchIn(lower) &&
            !lower.contains("auto reply") && !lower.contains("autoreply")
        ) {
            parseReplyCommand(raw)?.let { (sender, msg) ->
                return "reply_notification:$sender:$msg"
            }
        }

        // 0c. Find My Phone ("Zoya mera phone kaha hai?", "Phone kaha hai?", "Mera phone dhoondo" / Stop: "Mil gaya Zoya", "Bas kar Zoya")
        if (Regex("(?i)\\b(mil\\s*gaya|bas\\s*kar(?:o)?\\s*zoya|band\\s*kar(?:o)?\\s*(?:zoya|alarm|phone)|stop\\s*find\\s*(?:my)?\\s*phone)\\b").containsMatchIn(lower)) {
            return "stop_find_my_phone"
        }
        if (Regex("(?i)((mera\\s*)?(phone|mobile)\\s*(kaha|kahan|kidhar)\\s*(hai|gaya|rakha|pada)|(?:phone|mobile)\\s*(dhoond(?:o|ho)?|dhund(?:o|ho)?|dhundo|khoj(?:o)?)|find\\s*(?:my\\s*)?(phone|mobile)|where\\s*is\\s*(?:my\\s*)?(phone|mobile))").containsMatchIn(lower)) {
            return "find_my_phone"
        }

        // 0d. Hands-free Call Answer / Reject ("Utha lo", "Kaat do")
        if (Regex("(?i)^(?:hey\\s+|zoya\\s+)*(?:call\\s+)?(utha\\s*lo|uthao|uthalo|pick\\s*up|answer(?:\\s*call)?|receive\\s*call)\\b").containsMatchIn(lower)) {
            return "call_answer"
        }
        if (Regex("(?i)^(?:hey\\s+|zoya\\s+)*(?:call\\s+)?(kaat\\s*do|kaato|kat\\s*do|kato|reject(?:\\s*call)?|end\\s*call|cut\\s*call|decline)\\b").containsMatchIn(lower)) {
            return "call_reject"
        }

        // 0e. Vidmate (App Priority: always open VidMate app unless explicitly asking for downloaded/local/offline files)
        if (lower.contains("vidmate") || lower.contains("vid mate") ||
            lower.contains("विदमेट") || lower.contains("विडमेट") ||
            Regex("(?i)\\b(downloaded\\s*(?:gaana|gana|song|songs|music))\\b").containsMatchIn(lower)
        ) {
            val explicitLocal = Regex("(?i)\\b(downloaded|download\\s*folder|local|offline|memory\\s*card|storage)\\b").containsMatchIn(lower)
            val query = raw
                .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|siri|jiya|joya)[,!?.:\\s]*"), "")
                .replace(
                    Regex("(?i)\\b(hey|zoya|siri|jiya|joya|boss|vidmate|vid\\s*mate|online|downloaded|download|folder|local|offline|se|pe|par|per|me|mein|on|chalao|chalane|chala|bajao|baja|lagao|laga|play|search|sunao|suna|dikhao|dikha|kholo|khol|karo|kar|do|song|songs|video|videos|gaana|gana|music|koi|ek|wala|wali|accha|achha|badiya|mast|please|zara|bhi|to|pahla|pehla|pehle|automatic|chal|jaaye|jaye|mujhe)\\b"),
                    " "
                )
                .replace(Regex("(?:विदमेट|विडमेट|से|पे|पर|में|गाना|गाने|सोंग|वीडियो|चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|लगा|सुनाओ|दिखाओ|खोलो|करो|कर|दो|कोई|एक|अच्छा|मस्त|पहला)"), " ")
                .replace(Regex("[?!.,:]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (explicitLocal) {
                return "vidmate_local:$query"
            }
            val wantsPlayOrSearch = Regex("(?i)\\b(chalao|chalane|chala|bajao|baja|lagao|laga|play|search|sunao|suna|dikhao|dikha|gaana|gana|song|songs|video|videos|music)\\b").containsMatchIn(lower) ||
                Regex("(?:चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ|गाना|गाने|वीडियो|म्यूजिक)").containsMatchIn(raw)
            return if (wantsPlayOrSearch) {
                "vidmate_online:${query.ifBlank { "latest hindi songs" }}"
            } else {
                "open_app:vidmate"
            }
        }

        // 2. Google search: "Google pe search karo [query]"
        if (lower.contains("google") && (lower.contains("search") || lower.contains("pe ") || lower.contains("par ") || lower.contains("karo"))) {
            val query = raw
                .replace(Regex("(?i)\\b(google|pe|par|on|search|karo|kar|do|please|zara|for|about)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (query.isNotBlank()) return "google_search:$query"
        }

        // 3. Feature 9A: YouTube Music + Video Play + Stop/Next Song (isolated from normal chat)
        detectFeature9Command(raw)?.let { return it }

        // 4. Flashlight / Torch
        if (Regex("(?i)(?:torch|flashlight|flash|टॉर्च|फ्लैशलाइट)").containsMatchIn(lower)) {
            if (Regex("(?i)\\b(?:off|band|bandh|close|disable|bujhao)\\b|बंद|ऑफ").containsMatchIn(lower)) {
                return "torch_off"
            }
            if (Regex("(?i)\\b(?:on|chalu|jalao|jalo|jala|open|kholo|start|enable)\\b|ऑन|चालू|जलाओ").containsMatchIn(lower)) {
                return "torch_on"
            }
        }

        // 4b. Good Morning Briefing
        if (Regex("(?i)\\b(good\\s*morning|subah\\s*bakhair|suprabhat|morning\\s*briefing)\\b").containsMatchIn(lower)) {
            return "good_morning_briefing"
        }

        // 4c. Reminders: "1 min baad paani peene ka reminder lagao", "8 baje yaad dilana", "Zoya, 5 baje yaad dilana"
        if (Regex("(?i)\\b(reminder|remind|yaad\\s*dilana|yaad\\s*dila|yaad\\s*karana)\\b").containsMatchIn(lower)) {
            val durMatch = Regex("(\\d+\\s*(?:sec|secs|second|seconds|min|mins|minute|minutes))", RegexOption.IGNORE_CASE).find(raw)
            val clockMatch = Regex("(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|subah|shaam|raat|baje)?)", RegexOption.IGNORE_CASE).find(raw)
            val timeRaw = durMatch?.value?.trim() ?: clockMatch?.value?.trim() ?: "1 min"
            val title = raw
                .replace(timeRaw, " ", ignoreCase = true)
                .replace(Regex("(?i)\\b(hey|zoya|jiya|joya|boss|mujhe|reminder|remind|me|ko|ka|ke|ki|liye|set|lagao|laga|karo|kar|do|yaad|dilana|dila|karana|baad|in|at|par|pe|please|zara)\\b"), " ")
                .replace(Regex("[,!.?]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Reminder" }
            return "reminder:$timeRaw:$title"
        }

        // 4d-4f. Feature 8B isolated safely so edge cases never block normal chat
        runCatching {
            if (Regex("(?i)\\b(battery|batry)\\b").containsMatchIn(lower) &&
                (Regex("(?i)\\b(kitni|kitna|percent|percentage|status|bachi|chalegi|der|kya|check|batao|bata)\\b").containsMatchIn(lower) || lower.contains("%")) &&
                !Regex("(?i)\\b(batana|bata\\s*dena|alert|target|announcer|setting|settings)\\b").containsMatchIn(lower)
            ) {
                return if (Regex("(?i)\\b(doctor|screen|apps?|kha\\s*rahi|kholo|open)\\b").containsMatchIn(lower)) {
                    "open_battery_announcer"
                } else {
                    "battery_status"
                }
            }
            if (Regex("(?i)\\b(battery\\s*doctor)\\b").containsMatchIn(lower)) {
                return "open_battery_announcer"
            }
            if (Regex("(?i)\\b(phone\\s*(?:bahut\\s*)?(?:garam|gram|heat|heating|hot)|garam\\s*ho\\s*raha|heat\\s*ho\\s*raha|thanda\\s*karo|cool\\s*down|phone\\s*cooler|cooler\\s*(?:kholo|open|chalao))\\b").containsMatchIn(lower)) {
                return "open_phone_cooler"
            }
            detectMoodSupportCommand(raw)?.let { return it }
            if (Regex("(?i)\\b(joke|jokes|chutkula|chutkule|hasao|funny)\\b").containsMatchIn(lower)) {
                return "tell_joke"
            }
            if (Regex("(?i)\\b(shayari|shairi|sher\\s*sunao|poem)\\b").containsMatchIn(lower)) {
                return "tell_shayari"
            }
            if (Regex("(?i)\\b(mera\\s*naam\\s*kya\\s*hai|what\\s*is\\s*my\\s*name|mera\\s*naam\\s*batao|mera\\s*naam\\s*yaad\\s*hai|main\\s*kaun\\s*hu|who\\s*am\\s*i)\\b").containsMatchIn(lower)) {
                return "ask_user_name"
            }
            val explicitNameMatch =
                Regex("(?i)(?:^|\\b)(?:mera\\s+naam|my\\s+name\\s+is)\\s+([a-zA-Z\\u0900-\\u097F][a-zA-Z\\u0900-\\u097F\\s]{1,28}?)(?:\\s+(?:hai|h|hu|hoon))?[.!?,\\s]*$").find(raw)
                    ?: Regex("(?i)(?:^|\\b)mujhe\\s+([a-zA-Z\\u0900-\\u097F][a-zA-Z\\u0900-\\u097F\\s]{1,24}?)\\s+(?:naam\\s+se\\s+)?(?:bulao|bulana|kehna|rakh\\s*lo)\\b[.!?,\\s]*$").find(raw)
            explicitNameMatch?.let { m ->
                val rawName = m.groupValues[1]
                if (!Regex("(?i)\\b(kya|kaun|batana|batao|badlo|change)\\b").containsMatchIn(rawName)) {
                    val candidate = rawName
                        .replace(Regex("(?i)\\b(zoya|hey|boss|hai|hu|hoon|ji)\\b"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (candidate.isNotBlank()) {
                        return "save_user_name:$candidate"
                    }
                }
            }
            if (Regex("(?i)\\b(mausam|weather|temperature|taapman|barish|baarish)\\b").containsMatchIn(lower) &&
                (Regex("(?i)\\b(kaisa|kaisi|kya|batao|bata|check|report|forecast|today|aaj|me|mein|in)\\b").containsMatchIn(lower) || raw.contains("?"))
            ) {
                val cityMatch =
                    Regex("(?i)\\b(?:in|me|mein|at|for)\\s+([a-zA-Z\\s]{2,26}?)\\s*[?.,!]*$").find(raw)
                        ?: Regex("(?i)^([a-zA-Z\\s]{2,26}?)\\s+(?:ka|ki|ke|me|mein)\\s+(?:mausam|weather|temperature)\\b").find(raw)
                        ?: Regex("(?i)(?:mausam|weather)\\s+(?:kaisa\\s+hai|in|of|at|me|mein)?\\s+([a-zA-Z\\s]{2,26}?)\\s*(?:me|mein|ka|ki)?\\s*[?.,!]*$").find(raw)
                val rawCity = cityMatch?.groupValues?.getOrNull(1).orEmpty()
                    .replace(Regex("(?i)\\b(zoya|hey|aaj|ka|ki|ke|me|mein|kaisa|hai|kya|batao|bata|today|the|city|please|zara)\\b"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                return "weather_query:${rawCity.ifBlank { "Bhopal" }}"
            }
        }

        // 5. Alarm / Timer: "alarm lagao", "7 baje alarm set karo", "5 min timer lagao"
        if (lower.contains("alarm") || lower.contains("timer")) {
            val timeMatch = Regex("(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|subah|shaam|raat|baje)?|\\d+\\s*(?:sec|secs|second|seconds|min|mins|minute|minutes|ghante|hour|hours))", RegexOption.IGNORE_CASE).find(lower)
            val timePart = timeMatch?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "1 min" }
            return if (lower.contains("timer")) {
                "timer:$timePart:Zoya Timer"
            } else {
                "alarm:$timePart:Zoya Alarm"
            }
        }

        // 6. Calling: "Ammi ko call lagao", "98765XXXXX pe call karo", "Ek number dial karo"
        if (!lower.contains("call assistant") &&
            Regex("(?i)\\b(call|phone\\s*lagao|phone\\s*karo|call\\s*karo|call\\s*milao|dial)\\b").containsMatchIn(lower)
        ) {
            val digitsOnly = raw.filter { it.isDigit() }
            if (digitsOnly.length < 5 &&
                Regex("(?i)\\b(ek\\s*number|number\\s*dial|dial\\s*number|koi\\s*number|new\\s*number)\\b").containsMatchIn(lower)
            ) {
                return "call_ask_number"
            }
            val target = raw
                .replace(Regex("(?i)\\b(hey|zoya|call|phone|dial|lagao|laga|milao|mila|karo|kar|do|ko|pe|par|to|please|zara|bhai|lagana|number)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val cleanedDigits = target.filter { it.isDigit() || it == '+' }
            if (cleanedDigits.count { it.isDigit() } >= 5) {
                return "call_confirm_number:$cleanedDigits"
            }
            if (target.isNotBlank()) return "call:$target"
        }

        // 7. WhatsApp messaging: "Zoya, Ammi ko WhatsApp pe bol de - mai 10 min me aa raha hu" / "WhatsApp karo Papa ko hello"
        parseWhatsAppCommand(raw)?.let { return it }

        // 8. Camera photo capture ("Hey Zoya, ek photo khich do") vs Live Camera / Whiteboard
        if (!Regex("(?i)\\b(touch|intruder|guard|dhyan|dhyaan|khayal|khyal)\\b").containsMatchIn(lower) &&
            (Regex("(?i)\\b(?:ek\\s+|meri\\s+|mera\\s+)?(?:photo|picture|pic|tasveer|selfie)\\s+(?:khich|khicho|khichna|kheench|kheencho|lo|le\\s*lo|click|capture|bana|le)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:take|click|capture)\\s+(?:a\\s+|my\\s+)?(?:photo|picture|pic|selfie)\\b").containsMatchIn(lower))
        ) {
            return "take_photo"
        }
        if (lower.contains("live camera") || lower.contains("zoya camera")) {
            return "open_live_camera"
        }
        if (lower.contains("whiteboard")) {
            return "open_whiteboard"
        }

        // 8b. Home Screen navigation (must run before generic app opening!)
        if (Regex("(?i)\\b(home\\s*screen|homescreen|go\\s*(to\\s*)?home|home\\s*(pe|par)\\s*(ja|jao|chalo|aao|kholo|khol|le\\s*chalo)|home\\s*(ja|jao|kholo|khol|open))\\b").containsMatchIn(lower) ||
            lower.trim() == "home"
        ) {
            return "global_home"
        }

        // 8c. Floating Orb / Overlay request
        if (Regex("(?i)\\b(floating\\s*orb|orb\\s*(kholo|open|on|dikhao|chalu))\\b").containsMatchIn(lower)) {
            return "open_floating_orb"
        }

        // 8d. Auto Care Mission commands
        if (Regex("(?i)\\bauto\\s*care\\b").containsMatchIn(lower)) {
            if (Regex("(?i)\\b(off|band|stop|disable)\\b").containsMatchIn(lower)) return "auto_care_off"
            if (Regex("(?i)\\b(on|chalu|start|enable)\\b").containsMatchIn(lower)) return "auto_care_on"
            return "open_auto_care"
        }

        // 8e. Bluetooth, WiFi & Location real controls & status checks (BEFORE App Opening so "chalu/open" never triggers open_app!)
        if (Regex("(?i)\\b(bluetooth|blue\\s*tooth)\\b").containsMatchIn(lower)) {
            if (Regex("(?i)(on\\s*hai\\s*(?:kya)?|chalu\\s*hai\\s*(?:kya)?|band\\s*hai\\s*(?:kya)?|off\\s*hai\\s*(?:kya)?|kya\\s+.*\\b(on|off|chalu|band)\\b|status|check|enabled\\??|is\\s+bluetooth\\s+on)").containsMatchIn(lower)) {
                return "bluetooth_status"
            }
            if (Regex("(?i)\\b(off|band|bandh|close|disable)\\b").containsMatchIn(lower)) {
                return "bluetooth_off"
            }
            if (Regex("(?i)\\b(on|chalu|enable|start|open|kholo|khol|laga|lagao|turn\\s*on)\\b").containsMatchIn(lower)) {
                return "bluetooth_on"
            }
        }
        if (Regex("(?i)\\b(wi-?fi|wifi)\\b").containsMatchIn(lower)) {
            if (Regex("(?i)(on\\s*hai\\s*(?:kya)?|chalu\\s*hai\\s*(?:kya)?|band\\s*hai\\s*(?:kya)?|off\\s*hai\\s*(?:kya)?|kya\\s+.*\\b(on|off|chalu|band)\\b|status|check|enabled\\??|is\\s+wi-?fi\\s+on)").containsMatchIn(lower)) {
                return "wifi_status"
            }
            if (Regex("(?i)\\b(off|band|bandh|close|disable)\\b").containsMatchIn(lower)) {
                return "wifi_off"
            }
            if (Regex("(?i)\\b(on|chalu|enable|start|open|kholo|khol|laga|lagao|turn\\s*on)\\b").containsMatchIn(lower)) {
                return "wifi_on"
            }
        }
        if (Regex("(?i)\\b(location|gps)\\b").containsMatchIn(lower)) {
            if (Regex("(?i)(on\\s*hai\\s*(?:kya)?|chalu\\s*hai\\s*(?:kya)?|band\\s*hai\\s*(?:kya)?|off\\s*hai\\s*(?:kya)?|kya\\s+.*\\b(on|off|chalu|band)\\b|status|check|enabled\\??|is\\s+(?:location|gps)\\s+on)").containsMatchIn(lower)) {
                return "location_status"
            }
            if (Regex("(?i)\\b(off|band|bandh|close|disable)\\b").containsMatchIn(lower)) {
                return "location_off"
            }
            if (Regex("(?i)\\b(on|chalu|enable|start|open|kholo|khol|setting|settings|turn\\s*on)\\b").containsMatchIn(lower)) {
                return "location_on"
            }
        }

        // 9. App Opening: YouTube, Instagram, WhatsApp, Chrome, Maps, Camera, Gallery, Settings, Play Store, Gmail, Facebook, Spotify, Telegram
        val knownAppNames = listOf(
            "youtube music", "yt music", "play store", "playstore", "google maps",
            "youtube", "instagram", "insta", "whatsapp", "chrome", "maps",
            "camera", "gallery", "photos", "settings", "setting", "gmail",
            "facebook", "spotify", "telegram"
        )
        val hasOpenVerb = Regex("(?i)\\b(open|kholo|khol|chalao|launch|start|dikhao)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(pe|par)\\s+(jao|chalo)\\b").containsMatchIn(lower)
        val matchedKnownApp = knownAppNames.firstOrNull { app ->
            Regex("(?i)\\b${Regex.escape(app)}\\b").containsMatchIn(lower)
        }
        if (matchedKnownApp != null && (hasOpenVerb || lower == matchedKnownApp)) {
            return "open_app:$matchedKnownApp"
        }
        if (hasOpenVerb) {
            val genericApp = raw
                .replace(Regex("(?i)\\b(open|kholo|khol|do|karo|chalao|launch|start|dikhao|jao|chalo|pe|par|app|please|zara)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (genericApp.isNotBlank()) return "open_app:$genericApp"
        }

        // 10. Intruder check & Touch Guard voice commands
        if (Regex("(?i)(kya\\s+(mere\\s+)?(phone|mobile)\\s+ko\\s+koi\\s+(touch|chhu|chhua|chhed|use)|kisi\\s*ne\\s*(mera\\s*)?(phone|mobile)\\s*(touch|chhua|chhu|dekha|utha)|koi\\s*(mere\\s+)?(phone|mobile)\\s*ko\\s*touch\\s*kar\\s*raha\\s*tha|intruder\\s*(check|log|photo|photos|dikhao)|phone\\s*safe\\s*hai)").containsMatchIn(lower)) {
            return "check_intruder"
        }
        if (Regex("(?i)((mere\\s+)?phone\\s*ka\\s*(dhyan|dhyaan|khayal|khyal)\\s*rakhna|phone\\s*ko\\s*guard\\s*kar|touch\\s*guard\\s*(on|chalu|start|arm)|guard\\s*(on|chalu|lagao|laga\\s*do|start)\\b)").containsMatchIn(lower)) {
            return "touch_guard_on"
        }
        if (Regex("(?i)(guard\\s*(band|off|stop|hatao|hatana|disarm)|touch\\s*guard\\s*(off|band)|dhyan\\s*rakhna\\s*band)").containsMatchIn(lower)) {
            return "touch_guard_off"
        }

        // 10b. Battery Announcer & Custom Charge Target ("60% pe batana", "80% aur 100% pe batana")
        if (Regex("(?i)(\\d{1,3}\\s*(?:%|percent|pratisat)).*(batana|bata|bolna|alert|alarm|yaad|notify|charge|charging)").containsMatchIn(lower) ||
            Regex("(?i)(charge|charging|battery).*(\\d{1,3}\\s*(?:%|percent|pratisat)).*(batana|bata|bolna|alert|alarm|ho\\s*jaye)").containsMatchIn(lower) ||
            Regex("(?i)^(\\d{1,3}\\s*(?:%|percent)(?:\\s*(?:aur|and|,)?\\s*\\d{1,3}\\s*(?:%|percent))*\\s*(?:pe|par|per|ho\\s*jaye\\s*to)?\\s*(?:batana|bata\\s*dena|bolna))$").containsMatchIn(lower)
        ) {
            val nums = Regex("(\\d{1,3})")
                .findAll(lower)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..100 }
                .distinct()
                .sorted()
                .toList()
            if (nums.isNotEmpty()) {
                return "set_battery_target:${nums.joinToString(",")}"
            }
        }
        if (Regex("(?i)\\b(battery\\s*(announcer|alert|status|kitni|percent)|charge\\s*announcer)\\b").containsMatchIn(lower)) {
            return "open_battery_announcer"
        }

        // 11. Navigation, Notification Bar & System toggles
        if (Regex("(?i)\\b(?:notification\\s*(?:bar|panel|shade|drawer|controls?)|quick\\s*(?:settings|controls|panel))\\b").containsMatchIn(lower) &&
            Regex("(?i)\\b(open|kholo|khol|dikhao|pull|down|laao|lao|show|niche|neeche)\\b").containsMatchIn(lower)
        ) {
            return "open_notifications_panel"
        }
        return when {
            lower.contains("bluetooth off") || lower.contains("bluetooth band") -> "bluetooth_off"
            lower.contains("bluetooth on") -> "bluetooth_on"
            lower.contains("wifi off") || lower.contains("wi-fi off") || lower.contains("wifi band") || lower.contains("wi-fi band") -> "wifi_off"
            lower.contains("wifi on") || lower.contains("wi-fi on") -> "wifi_on"
            lower.contains("brightness full") || lower.contains("brightness max") || lower.contains("brightness badhao") || lower.contains("brightness zyada") || lower.contains("brightness jyada") -> "brightness_full"
            lower.contains("brightness low") || lower.contains("brightness kam") || lower.contains("brightness ghatao") || lower.contains("brightness dim") -> "brightness_low"
            lower.contains("lock kar do") || lower.contains("phone lock") -> "lock_phone"
            else -> null
        }
    }

    private fun detectFeature9Command(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT)
            if (Regex("(?i)\\b(gaana|gana|music|song|songs|video|videos|player|playback|track)\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(band|bandh|roko|rok|stop|pause|off|close|hato|hatao)\\b").containsMatchIn(lower) &&
                !Regex("(?i)\\b(alarm|ringtone|touch|guard|bluetooth|wi-?fi|wifi|find\\s*my\\s*phone)\\b").containsMatchIn(lower)
            ) {
                return "stop_music"
            }
            if (Regex("(?i)\\b(?:agla|next|dusra|doosra|naya|change)\\s*(?:gaana|gana|song|songs|track|music|video|videos)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:gaana|gana|song|songs|track|video)\\s*(?:badlo|change\\s*karo|change|next|agla)\\b").containsMatchIn(lower)
            ) {
                return "next_song"
            }
            if (Regex("(?i)\\b(video|videos|clip|clips)\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(dikhao|dikha|chalao|chalane|chala|bajao|play|lagao|laga|sunao|suna|kholo|search)\\b").containsMatchIn(lower) &&
                !Regex("(?i)\\b(whatsapp|photo|camera|selfie|vidmate|vid\\s*mate)\\b").containsMatchIn(lower)
            ) {
                val cleanedVideo = raw
                    .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|siri|jiya|joya)[,!?.:\\s]*"), "")
                    .replace(
                        Regex("(?i)\\b(hey|zoya|siri|jiya|joya|boss|youtube|yt|se|pe|par|me|mein|on|per|dikhao|dikha|chalao|chalane|chala|bajao|baja|play|lagao|laga|sunao|suna|kholo|khol|search|karo|kar|do|ek|koi|accha|achha|badiya|mast|mujhe|please|zara|wala|wali)\\b"),
                        " "
                    )
                    .replace(Regex("[?!.,]+"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                return "play_video:${cleanedVideo.ifBlank { "funny video" }}"
            }
            val mentionsYouTube = lower.contains("youtube") ||
                Regex("(?i)\\byt\\b").containsMatchIn(lower) ||
                lower.contains("यूट्यूब")
            if (mentionsYouTube &&
                (Regex("(?i)\\b(chalao|chalane|chala|bajao|baja|lagao|laga|play|search|dikhao|dikha|sunao|suna|kholo|khol|gaana|gana|song|songs|music|pe|par|se|me|mein)\\b").containsMatchIn(lower) ||
                    Regex("(?:चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ|गाना|गाने|से|पे|पर|में)").containsMatchIn(raw))
            ) {
                val query = raw
                    .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|siri|jiya|joya)[,!?.:\\s]*"), "")
                    .replace(
                        Regex("(?i)\\b(hey|zoya|siri|jiya|joya|boss|youtube|yt|se|pe|par|on|per|me|mein|chalao|chalane|chala|bajao|baja|lagao|laga|play|search|dikhao|dikha|sunao|suna|kholo|khol|karo|kar|do|please|zara|mujhe|bhi|to)\\b"),
                        " "
                    )
                    .replace(Regex("(?:यूट्यूब|से|पे|पर|में|चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ|खोलो|करो|कर|दो)"), " ")
                    .replace(Regex("[?!.,]+"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val nonGenericPart = query
                    .replace(Regex("(?i)\\b(gaana|gana|song|songs|music|koi|ek|accha|achha|badiya|mast|naya|new|wala|wali|pahla|pehla)\\b"), " ")
                    .replace(Regex("(?:गाना|गाने|सोंग|म्यूजिक|कोई|एक|अच्छा|मस्त|नया|पहला)"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val wantsPlayback = Regex("(?i)\\b(chalao|chalane|chala|bajao|baja|lagao|laga|play|search|dikhao|dikha|sunao|suna|gaana|gana|song|songs|music)\\b").containsMatchIn(lower) ||
                    Regex("(?:चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ|गाना|गाने|सोंग|म्यूजिक)").containsMatchIn(raw)
                if (nonGenericPart.isNotBlank()) {
                    val cleanPlayQuery = query
                        .replace(Regex("(?i)\\b(koi|ek|wala|wali|pahla|pehla)\\b"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    return "youtube_search:${cleanPlayQuery.ifBlank { nonGenericPart }}"
                } else if (wantsPlayback) {
                    return "youtube_search:latest hindi songs"
                }
            }
            if (lower.contains("spotify") &&
                Regex("(?i)\\b(chalao|chalane|play|bajao|sunao)\\b").containsMatchIn(lower)
            ) {
                val query = raw
                    .replace(Regex("(?i)\\b(hey|zoya|siri|babu|spotify|se|pe|par|on|gaana|gana|music|song|songs|chalao|chalane|chala|bajao|play|karo|lagao|sunao|do|de|na|please|koi|ek)\\b"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                return if (query.isBlank()) "open_app:spotify" else "play_music:$query"
            }
            if ((Regex("(?i)\\b(gaana|gana|song|songs|music|track|tracks)\\b").containsMatchIn(lower) || Regex("(?:गाना|गाने|सोंग|म्यूजिक)").containsMatchIn(raw)) &&
                (Regex("(?i)\\b(chalao|chalane|chala|bajao|baja|lagao|laga|play|sunao|suna|dikhao|dikha)\\b").containsMatchIn(lower) || Regex("(?:चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ)").containsMatchIn(raw))
            ) {
                val query = raw
                    .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|siri|jiya|joya)[,!?.:\\s]*"), "")
                    .replace(
                        Regex("(?i)\\b(hey|zoya|siri|jiya|joya|boss|babu|mere\\s*babu|meri\\s*jaan|jaan|yaar|bhai|chalao|chalane|chala|bajao|baja|lagao|laga|play|sunao|suna|dikhao|dikha|karo|kar|karna|karne|do|de|dena|na|to|toh|bhi|abhi|jaldi|fir|phir|sa|si|ka|ke|ki|ko|se|pe|par|per|on|in|from|some|any|a|an|the|me|mein|mujhe|mere|mera|meri|apne|koi|ek|wala|wali|please|zara|phone|mobile|local|offline|storage|files|file|folder|random)\\b"),
                        " "
                    )
                    .replace(Regex("(?:बाबू|मेरी\\s*जान|यार|भाई|गाना|गाने|सोंग|म्यूजिक|चलाओ|चलाने|चला|बजाओ|बजा|लगाओ|सुनाओ|दिखाओ|करो|कर|करना|दो|दे|देना|ना|तो|भी|अभी|जल्दी|कोई|एक|अच्छा|मस्त|फ़ोन|फोन|से|पे|पर|में|का|के|की|को|मुझे|मेरे|रैंडम)"), " ")
                    .replace(Regex("[?!.,]+"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val strippedSongOnly = query
                    .replace(Regex("(?i)\\b(gaana|gana|song|songs|music|track|tracks|accha|achha|badiya|badhiya|mast|naya|new|purana|old)\\b"), "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                return if (strippedSongOnly.isNotBlank()) {
                    "youtube_search:$query"
                } else {
                    "play_music:"
                }
            }
            null
        }.getOrNull()
    }

    private fun detectTouchControlCommand(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT).trim()
            val strippedPrefix = raw
                .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|jiya|joya)[,!?.:\\s]*"), "")
                .trim()
            val cleanLower = strippedPrefix.lowercase(Locale.ROOT)

            // 1. Touch Control Screen / Permission Toggle
            if (Regex("(?i)\\btouch\\s*control\\b").containsMatchIn(cleanLower)) {
                return when {
                    Regex("(?i)\\b(off|band|disable|stop)\\b").containsMatchIn(cleanLower) -> "disable_touch_control"
                    Regex("(?i)\\b(on|enable|allow|chalu|start)\\b").containsMatchIn(cleanLower) -> "enable_touch_control"
                    else -> "open_touch_control"
                }
            }

            // 2. Pointer visibility
            if (Regex("(?i)\\b(pointer|cursor)\\b").containsMatchIn(cleanLower)) {
                if (Regex("(?i)\\b(hatao|hatana|hide|off|band|chhupao|remove)\\b").containsMatchIn(cleanLower)) {
                    return "touch_pointer_hide"
                }
                if (Regex("(?i)\\b(dikhao|show|on|chalu|kholo|lao|laao)\\b").containsMatchIn(cleanLower)) {
                    return "touch_pointer_show"
                }
            }

            // 3. Scroll Up / Down (must run BEFORE pointer directional move)
            if (Regex("(?i)\\b(scroll|page\\s*(?:upar|neeche|niche)|screen\\s*(?:upar|neeche|niche))\\b").containsMatchIn(cleanLower)) {
                if (Regex("(?i)\\b(upar|up)\\b").containsMatchIn(cleanLower)) return "touch_scroll_up"
                if (Regex("(?i)\\b(neeche|niche|down)\\b").containsMatchIn(cleanLower)) return "touch_scroll_down"
            }

            // 4. Back navigation ("Wapas ja / Back dabaa" - do NOT hijack "Wapas aao")
            if (Regex("(?i)\\b(?:wapas|vaapas|vapas)\\s*(?:ja|jao|chalo)\\b").containsMatchIn(cleanLower) ||
                Regex("(?i)\\bback\\s*(?:dabaa|daba|dabao|karo|kar|ja|jao|button)?\\b").containsMatchIn(cleanLower) ||
                Regex("(?i)\\bpiche\\s*(?:ja|jao)\\b").containsMatchIn(cleanLower)
            ) {
                return "touch_back"
            }

            // 5. Pointer movement ("Thoda upar / neeche / left / right")
            if (!Regex("(?i)\\b(volume|awaaz|awaz|brightness|scroll|notification)\\b").containsMatchIn(cleanLower)) {
                val hasMoveIntent = Regex("(?i)\\b(thoda|thora|pointer|cursor|aur|zyada|jyada|le\\s*jao|le\\s*ja|move|hata|khiska|khiskao|kar|karo)\\b").containsMatchIn(cleanLower) ||
                    Regex("(?i)^(?:upar|neeche|niche|left|right|baaye|daaye)$").matches(cleanLower)
                if (hasMoveIntent) {
                    val isStrong = Regex("(?i)\\b(zyada|jyada|bahut)\\b").containsMatchIn(cleanLower)
                    when {
                        Regex("(?i)\\b(upar|up)\\b").containsMatchIn(cleanLower) ->
                            return if (isStrong) "touch_pointer_move:up_strong" else "touch_pointer_move:up"
                        Regex("(?i)\\b(neeche|niche|down)\\b").containsMatchIn(cleanLower) ->
                            return if (isStrong) "touch_pointer_move:down_strong" else "touch_pointer_move:down"
                        Regex("(?i)\\b(left|baaye|baayein)\\b").containsMatchIn(cleanLower) ->
                            return if (isStrong) "touch_pointer_move:left_strong" else "touch_pointer_move:left"
                        Regex("(?i)\\b(right|daaye|daayein)\\b").containsMatchIn(cleanLower) ->
                            return if (isStrong) "touch_pointer_move:right_strong" else "touch_pointer_move:right"
                    }
                }
            }

            // 6. Voice Typing ("Yahan likh de - Suraj", "Is box me type kar - hello")
            val typeDashMatch = Regex(
                "(?i)^(?:yahan|yaha|idhar|isme|is\\s*box\\s*(?:me|mein)|box\\s*(?:me|mein))?\\s*(?:likh\\s*(?:de|do|dena)?|likho|type\\s*(?:kar\\s*(?:de|do|dena)?|karo|kar)?)\\s*[-:–—]+\\s*(.+)$"
            ).find(strippedPrefix)
            if (typeDashMatch != null) {
                val textVal = typeDashMatch.groupValues[1].trim().trim('"', '\'', ' ')
                if (textVal.isNotBlank()) return "touch_type:$textVal"
            }
            val typeDirectMatch = Regex(
                "(?i)^(?:yahan|yaha|idhar|isme|is\\s*box\\s*(?:me|mein)|box\\s*(?:me|mein))\\s+(?:likh\\s*(?:de|do|dena)?|likho|type\\s*(?:kar\\s*(?:de|do|dena)?|karo|kar)?)\\s+(.+)$"
            ).find(strippedPrefix)
            if (typeDirectMatch != null) {
                val textVal = typeDirectMatch.groupValues[1].trim().trim('"', '\'', '-', ':', ' ')
                if (textVal.isNotBlank()) return "touch_type:$textVal"
            }
            val typeBoxMiddleMatch = Regex(
                "(?i)^(?:is\\s*box\\s*(?:me|mein)|box\\s*(?:me|mein)|yahan|yaha|idhar)\\s+(.+?)\\s+(?:type\\s*(?:kar|karo|kar\\s*de|kar\\s*do)?|likh\\s*(?:de|do)?)$"
            ).find(strippedPrefix)
            if (typeBoxMiddleMatch != null) {
                val textVal = typeBoxMiddleMatch.groupValues[1].trim().trim('"', '\'', '-', ':', ' ')
                if (textVal.isNotBlank()) return "touch_type:$textVal"
            }
            val typeVerbFirstMatch = Regex(
                "(?i)^type\\s+(?:kar|karo|kar\\s*de|kar\\s*do)?\\s*(.+)$"
            ).find(strippedPrefix)
            if (typeVerbFirstMatch != null) {
                val textVal = typeVerbFirstMatch.groupValues[1].trim().trim('"', '\'', '-', ':', ' ')
                if (textVal.isNotBlank()) return "touch_type:$textVal"
            }

            // 7. Delete / Clear text ("Ye delete kar de / Saaf kar de")
            if (!Regex("(?i)\\b(history|chat|memory|memories|reminder|alarm|notification|app|photo|gallery|cache)\\b").containsMatchIn(cleanLower) &&
                Regex("(?i)^(?:ye|yeh|is|text|box|sab|likha\\s*hua)?\\s*(?:delete|saaf|clear|mita|hata)\\s*(?:kar\\s*(?:de|do|dena)?|karo|de|do)?$").matches(cleanLower)
            ) {
                return "touch_clear_text"
            }

            // 8. Standalone Send after typing ("Bhej de / Send kar de") - never hijack WhatsApp recipient commands
            if (!Regex("(?i)\\b(whatsapp|sms|emergency|sos|location|ko)\\b").containsMatchIn(cleanLower) &&
                Regex("(?i)^(?:isey|ise|isko|message|msg|text)?\\s*(?:bhej\\s*(?:de|do|dena)?|send\\s*(?:kar\\s*(?:de|do|dena)?|karo)?)$").matches(cleanLower)
            ) {
                return "touch_prepare_send"
            }

            // 9. Screen Tap / Click ("Yahan tap kar / Ispe click kar / Search pe tap kar / Us photo pe tap kar")
            if (Regex("(?i)\\b(tap|click)\\b").containsMatchIn(cleanLower) ||
                Regex("(?i)\\bbutton\\s*(?:dabao|daba)\\b").containsMatchIn(cleanLower)
            ) {
                if (Regex("(?i)^(?:yahan|yaha|idhar|ispe|iss\\s*pe|is\\s*par|is\\s*jagah|pointer\\s*(?:pe|par))?\\s*(?:tap|click)\\s*(?:kar|karo|kar\\s*de|kar\\s*do|de|do)?$").matches(cleanLower)) {
                    return "touch_prepare_tap:"
                }
                if (Regex("(?i)^(?:is|iss|yeh|ye)\\s*button\\s*(?:pe|par)?\\s*(?:tap|click|dabao|daba)\\s*(?:kar|karo|kar\\s*de|kar\\s*do)?$").matches(cleanLower)) {
                    return "touch_prepare_tap:is_button"
                }
                val target = strippedPrefix
                    .replace(
                        Regex("(?i)\\b(us|uss|is|iss|wo|woh|ye|yeh|pe|par|per|ko|me|mein|tap|click|dabao|daba|karo|kar|de|do|please|zara|wala|wali)\\b"),
                        " "
                    )
                    .replace(Regex("[?!.,:]+"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                return "touch_prepare_tap:$target"
            }

            null
        }.getOrNull()
    }

    private fun detectFeature9BCommand(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT)
            if (Regex("(?i)\\bscreen\\s*(?:dekhne\\s*ki\\s*)?permission\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(on|enable|allow|chalu|de\\s*do|karo|start)\\b").containsMatchIn(lower)
            ) {
                return "enable_screen_permission"
            }
            if (Regex("(?i)\\b(screen\\s*scanner|download\\s*tracker)\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(kholo|khol|open|dikhao|show|screen)\\b").containsMatchIn(lower)
            ) {
                return "open_screen_scanner"
            }
            if (Regex("(?i)\\b(screen\\s*shot|screenshot)\\b").containsMatchIn(lower) &&
                !Regex("(?i)\\b(gallery\\s*kholo|settings?)\\b").containsMatchIn(lower)
            ) {
                return "take_screenshot"
            }
            if ((Regex("(?i)\\b(?:is|this|iss)?\\s*(?:page|website|site|screen|article|app)\\s*(?:par|pe|per|mein|me|on)?\\s*(?:kya|what(?:'s|\\s+is)?)\\s*(?:likha|written|text)\\b").containsMatchIn(lower)) ||
                (Regex("(?i)\\b(page|website|screen)\\b").containsMatchIn(lower) &&
                    Regex("(?i)\\b(padh|padho|read|sunao|likha)\\b").containsMatchIn(lower) &&
                    !Regex("(?i)\\b(notification|notifications|message|messages|msg)\\b").containsMatchIn(lower))
            ) {
                return "read_screen_text"
            }
            if (Regex("(?i)\\bscreen\\s*scan\\b").containsMatchIn(lower) ||
                Regex("(?i)\\bscreen\\s*(?:par|pe|per|mein|me)?\\s*(?:kya\\s*(?:dikh|dikha|chal|open|khula)|scan|dekho|dekh\\s*(?:ke\\s*)?batao)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\bkya\\s*dikh\\s*raha\\s*hai\\s*(?:screen\\s*(?:par|pe|per)|abhi)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:what(?:'s|\\s+is)\\s+on\\s+(?:my\\s+|the\\s+)?screen|scan\\s+(?:my\\s+)?screen)\\b").containsMatchIn(lower)
            ) {
                return "screen_scan"
            }
            if (Regex("(?i)\\bdownload\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(complete|pura|poora|finish|finished|khatam|done|100)\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(batana|bata\\s*dena|bata\\s*dijiye|alert|notify|bolna|bol\\s*dena|tell|let\\s+me\\s+know|track)\\b").containsMatchIn(lower)
            ) {
                return "download_watch"
            }
            if (Regex("(?i)\\bdownload\\b").containsMatchIn(lower) &&
                Regex("(?i)\\b(kitna|kitni|percent|percentage|progress|status|kahan|kaha|hua|ho\\s*raha|check|batao|bata)\\b").containsMatchIn(lower) &&
                !Regex("(?i)\\b(vidmate|downloaded\\s*gaana|song)\\b").containsMatchIn(lower)
            ) {
                return "download_status"
            }
            null
        }.getOrNull()
    }

    private fun detectFeature9CCommand(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT)
            if (Regex("(?i)\\b(vidmate|downloaded\\s*(?:gaana|gana|song|songs|music)|download\\s*tracker)\\b").containsMatchIn(lower)) {
                return null
            }
            val mentionsPlayStore = Regex("(?i)\\b(?:play\\s*store|playstore)\\b").containsMatchIn(lower)
            val hasDownloadOrInstall = Regex("(?i)\\b(download|install|instaal|inistall)\\b").containsMatchIn(lower)
            if (!hasDownloadOrInstall) return null

            // Do not hijack generic "Download kitna hua" / "Download complete ho jaye to batana"
            val isGenericStatusOrWatch = Regex("(?i)\\b(complete|pura|poora|finish|finished|kitna|kitni|percent|percentage|progress|status)\\b").containsMatchIn(lower)
            if (isGenericStatusOrWatch && !mentionsPlayStore) return null

            val candidate = raw
                .replace(Regex("(?i)^(?:hey|hi|ok|okay|oye|sun|suno)?\\s*(?:zoya|jiya|joya)[,!?.:\\s]*"), "")
                .replace(
                    Regex("(?i)\\b(hey|zoya|jiya|joya|boss|play\\s*store|playstore|google\\s*play|from|se|pe|par|me|mein|download|install|instaal|inistall|kar\\s*do|karo|kar|de|do|dijiye|please|zara|ek|mera|meri|app|apps|application|game|games)\\b"),
                    " "
                )
                .replace(Regex("[?!.,:]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            if (candidate.isNotBlank()) {
                return "play_store_download:$candidate"
            }
            if (mentionsPlayStore) {
                return "open_app:play store"
            }
            null
        }.getOrNull()
    }

    private fun detectFeature10B1Command(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT)
            if (Regex("(?i)\\b(unlock|voice\\s*lock\\s*(?:setting|settings|pin|screen)|auto\\s*care|pin\\s*(?:set|change|badlo))\\b").containsMatchIn(lower)) {
                return null
            }
            if (Regex("(?i)\\b(?:phone|mobile|screen|device)\\s*(?:ko\\s*)?lock\\s*(?:karo|kar\\s*do|kar|do|de|please)?\\b").containsMatchIn(lower) ||
                Regex("(?i)\\block\\s*(?:my\\s*|the\\s*)?(?:phone|mobile|screen|device)\\b").containsMatchIn(lower) ||
                Regex("(?i)^(?:hey\\s+|zoya\\s+|ab\\s+)*lock\\s*(?:kar\\s*do|karo)\\b").containsMatchIn(lower)
            ) {
                return "lock_phone"
            }
            null
        }.getOrNull()
    }

    private fun detectFeatureLastCommand(raw: String): String? {
        return runCatching {
            val lower = raw.lowercase(Locale.ROOT)
            if (Regex("(?i)\\b(?:wapas|vaapas|vapas)\\s*(?:aao|aa\\s*jao|aa|aaja)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:unhide|bahar\\s*aao|show\\s*(?:app|zoya))\\b").containsMatchIn(lower)
            ) {
                return "unhide_zoya"
            }
            if (!Regex("(?i)\\b(?:unhide|wapas|vaapas)\\b").containsMatchIn(lower) &&
                (Regex("(?i)\\b(?:chhup|chup|gayab|hide)\\s*(?:jao|ja|ho\\s*jao|ho\\s*ja|karo|kar\\s*do|kar|mode)\\b").containsMatchIn(lower) ||
                    Regex("(?i)\\b(?:hide\\s*(?:zoya|yourself|app)|app\\s*(?:chhupao|hide\\s*karo))\\b").containsMatchIn(lower))
            ) {
                return "hide_zoya"
            }
            if (Regex("(?i)\\b(?:emergency|sos|bachao|bacchao|bacha\\s*lo|khatre|khatra)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:emergency\\s*location|location\\s*(?:ammi|mom|ghar)\\s*ko\\s*bhej)\\b").containsMatchIn(lower)
            ) {
                return "sos_emergency"
            }
            null
        }.getOrNull()
    }

    fun executeAction(
        action: String,
        hardware: DeviceHardwareHelper,
        activity: Activity? = null,
        onReminderAdded: ((title: String, time: String) -> Unit)? = null,
        onNavigateScreen: ((AppScreen) -> Unit)? = null,
        onHardwareFlagChange: ((String, Boolean) -> Unit)? = null,
        touchControlEnabled: Boolean = false
    ): ActionExecutionResult {
        return try {
            executeActionInternal(
                action = action,
                hardware = hardware,
                activity = activity,
                onReminderAdded = onReminderAdded,
                onNavigateScreen = onNavigateScreen,
                onHardwareFlagChange = onHardwareFlagChange,
                touchControlEnabled = touchControlEnabled
            )
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                sourceTag = "ZoyaCommandEngine.executeAction($action)",
                throwable = t
            )
            val errMsg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Command execution failed"
            hardware.showToast("Error: $errMsg")
            ActionExecutionResult(false, "Babu, kuch error aa gaya: $errMsg")
        }
    }

    private fun executeActionInternal(
        action: String,
        hardware: DeviceHardwareHelper,
        activity: Activity? = null,
        onReminderAdded: ((title: String, time: String) -> Unit)? = null,
        onNavigateScreen: ((AppScreen) -> Unit)? = null,
        onHardwareFlagChange: ((String, Boolean) -> Unit)? = null,
        touchControlEnabled: Boolean = false
    ): ActionExecutionResult {
        return when {
            action == "torch_on" -> {
                if (!hardware.hasCameraPermission()) {
                    (activity as? MainActivity)?.requestCameraPermission()
                    return ActionExecutionResult(false, "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
                }
                val ok = hardware.setTorch(true)
                if (ok) {
                    onHardwareFlagChange?.invoke("torch", true)
                    ActionExecutionResult(true, "Ho gaya Babu, Torch jala di hu ❤️")
                } else {
                    ActionExecutionResult(false, "Boss, is device mein flashlight available nahi hai.")
                }
            }
            action == "torch_off" -> {
                if (!hardware.hasCameraPermission()) {
                    (activity as? MainActivity)?.requestCameraPermission()
                    return ActionExecutionResult(false, "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
                }
                val ok = hardware.setTorch(false)
                if (ok) {
                    onHardwareFlagChange?.invoke("torch", false)
                    ActionExecutionResult(true, "Ho gaya Babu, Torch band kar di hu")
                } else {
                    ActionExecutionResult(false, "Boss, flashlight off nahi ho payi.")
                }
            }
            action == "bluetooth_on" -> {
                val res = hardware.setBluetoothEnabled(true, activity)
                onHardwareFlagChange?.invoke("bluetooth", res.isEnabled)
                res.actionResult
            }
            action == "bluetooth_off" -> {
                val res = hardware.setBluetoothEnabled(false, activity)
                onHardwareFlagChange?.invoke("bluetooth", res.isEnabled)
                res.actionResult
            }
            action == "bluetooth_status" -> {
                val res = hardware.checkBluetoothStatus(activity)
                onHardwareFlagChange?.invoke("bluetooth", res.isEnabled)
                res.actionResult
            }
            action == "wifi_on" || action == "wifi_off" -> {
                val on = action == "wifi_on"
                val res = hardware.setWifiEnabled(on)
                onHardwareFlagChange?.invoke("wifi", res.isEnabled)
                res.actionResult
            }
            action == "wifi_status" -> {
                val res = hardware.checkWifiStatus()
                onHardwareFlagChange?.invoke("wifi", res.isEnabled)
                res.actionResult
            }
            action == "location_on" || action == "location_off" -> {
                hardware.openLocationSettings(action == "location_on")
            }
            action == "location_status" -> {
                hardware.checkLocationStatus()
            }
            action == "brightness_full" -> {
                hardware.setBrightness(activity, 1.0f)
                ActionExecutionResult(true, "Ho gaya Boss, Brightness full kar di hai!")
            }
            action == "brightness_low" -> {
                hardware.setBrightness(activity, 0.25f)
                ActionExecutionResult(true, "Ho gaya Boss, Brightness kam kar di hai!")
            }
            action == "lock_phone" -> {
                val systemLocked = hardware.lockPhoneWithDeviceAdminOrAccessibility()
                if (!systemLocked) {
                    onHardwareFlagChange?.invoke("lock_overlay", true)
                    if (!hardware.isDeviceAdminActive()) {
                        hardware.requestDeviceAdminActivation(activity)
                    }
                }
                ActionExecutionResult(true, "Ho gaya Boss, Phone Lock kar diya hai")
            }
            action == "hide_zoya" -> {
                hardware.setAppHiddenFromLauncher(true)
                onHardwareFlagChange?.invoke("hide_mode", true)
                ActionExecutionResult(true, "Theek hai Boss, chhup gayi")
            }
            action == "unhide_zoya" -> {
                hardware.setAppHiddenFromLauncher(false)
                onHardwareFlagChange?.invoke("hide_mode", false)
                ActionExecutionResult(true, "Aa gayi Boss, main yahin hu!")
            }
            action == "sos_emergency" -> {
                val res = hardware.triggerSosEmergency(activity)
                ActionExecutionResult(true, res.spokenReply)
            }
            action == "global_home" -> hardware.goToHomeScreen(activity)
            action == "open_floating_orb" -> hardware.ensureOverlayOrPrompt()
            action == "open_live_camera" -> {
                if (onNavigateScreen != null) {
                    onNavigateScreen(AppScreen.LIVE_CAMERA)
                    ActionExecutionResult(true, "Ho gaya Boss, Live camera khol diya!")
                } else {
                    hardware.appOpener("camera", activity)
                }
            }
            action == "open_camera" -> hardware.appOpener("camera", activity)
            action == "open_whiteboard" -> {
                if (onNavigateScreen != null) {
                    onNavigateScreen(AppScreen.WHITEBOARD)
                    ActionExecutionResult(true, "Ho gaya Boss, Whiteboard khol diya!")
                } else {
                    ActionExecutionResult(false, "Whiteboard kholne ke liye Zoya app open karein.")
                }
            }
            action == "open_auto_care" -> {
                if (onNavigateScreen != null) {
                    onNavigateScreen(AppScreen.AUTO_CARE)
                    ActionExecutionResult(true, "Ho gaya Boss, Auto Care Mission khol diya!")
                } else {
                    ActionExecutionResult(false, "Auto Care kholne ke liye Zoya app open karein.")
                }
            }
            action.startsWith("open_app:") -> {
                val appName = action.removePrefix("open_app:").trim()
                hardware.appOpener(appName, activity)
            }
            action.startsWith("vidmate_local:") -> {
                val query = action.removePrefix("vidmate_local:").trim()
                val tracks = hardware.searchVidmateDownloads(query)
                val first = tracks.firstOrNull()
                if (first != null && hardware.playLocalTrack(first)) {
                    ActionExecutionResult(true, "Mil gaya Boss, aapka downloaded gaana baja rahi hu")
                } else {
                    ActionExecutionResult(false, "Boss, ye gaana download me nahi mila, online baja du kya?")
                }
            }
            action.startsWith("vidmate_online:") -> {
                val query = action.removePrefix("vidmate_online:").trim()
                hardware.openVidmateOnlineSearch(query, activity)
            }
            action.startsWith("youtube_search:") -> {
                val query = action.removePrefix("youtube_search:").trim()
                hardware.openYouTubeSearch(query, activity, isVideo = false)
            }
            action.startsWith("play_video:") -> {
                val query = action.removePrefix("play_video:").trim().ifBlank { "funny video" }
                hardware.openYouTubeSearch(query, activity, isVideo = true)
            }
            action == "stop_music" -> {
                hardware.stopExternalOrLocalMedia()
            }
            action == "next_song" -> {
                hardware.skipToNextMediaTrack()
            }
            action.startsWith("play_music:") -> {
                val query = action.removePrefix("play_music:").trim()
                hardware.openMusicPlayer(query, activity)
            }
            action.startsWith("google_search:") -> {
                val query = action.removePrefix("google_search:").trim()
                hardware.openGoogleSearch(query, activity)
            }
            action == "open_notifications_panel" -> {
                hardware.openNotificationsPanel()
            }
            action.startsWith("alarm:") -> {
                val parts = action.removePrefix("alarm:").split(":", limit = 2)
                val time = parts.getOrNull(0)?.trim().orEmpty()
                val title = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Zoya Alarm" }
                if (time.isNotBlank()) {
                    onReminderAdded?.invoke(title, time)
                }
                hardware.setAlarmClock(time, title, activity)
            }
            action.startsWith("timer:") -> {
                val parts = action.removePrefix("timer:").split(":", limit = 2)
                val time = parts.getOrNull(0)?.trim().orEmpty()
                val title = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Zoya Timer" }
                if (time.isNotBlank()) {
                    onReminderAdded?.invoke(title, time)
                }
                hardware.setTimerClock(time, title, activity)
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
            action.startsWith("call_direct:") -> {
                val num = action.removePrefix("call_direct:").trim()
                hardware.callDirectNumber(num, activity)
            }
            action == "call_answer" -> hardware.answerIncomingCallWithSpeaker()
            action == "call_reject" -> hardware.endIncomingCall()
            action == "read_notifications" -> {
                val spoken = hardware.readRealNotifications()
                ActionExecutionResult(true, spoken)
            }
            action.startsWith("reply_notification:") -> {
                val parts = action.split(":", limit = 3)
                val sender = parts.getOrNull(1)?.trim().orEmpty()
                val msg = parts.getOrNull(2)?.trim().orEmpty().ifBlank { "Ok Boss" }
                hardware.replyToNotification(sender, msg, activity)
            }
            action.startsWith("reminder:") -> {
                val parts = action.split(":", limit = 3)
                val time = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "08:00 PM" }
                val rawTitle = parts.getOrNull(2)?.trim().orEmpty().ifBlank { "Reminder" }
                val info = ZoyaReminderScheduler.formatNaturalReminder(rawTitle)
                onReminderAdded?.invoke(info.savedTitle, time)
                val displayTime = ZoyaReminderScheduler.parseSchedule(time).first
                val reply = if (info.savedTitle == "Reminder") {
                    "Ho gaya Boss! $displayTime ke liye reminder set kar diya hai"
                } else {
                    info.confirmationReply
                }
                ActionExecutionResult(true, reply)
            }
            action == "battery_status" -> {
                val snap = hardware.readBatteryDoctorSnapshot()
                ActionExecutionResult(true, snap.spokenStatus)
            }
            action == "tell_joke" -> {
                ActionExecutionResult(
                    true,
                    "Sunna Babu... ${com.example.data.ZoyaCatalogs.pickFreshHindiJoke()} ... haha, kaisa laga Meri Jaan? 😊"
                )
            }
            action == "tell_shayari" -> {
                ActionExecutionResult(true, com.example.data.ZoyaCatalogs.pickFreshCuteShayari())
            }
            action == "mood_udaas" -> {
                val song = com.example.data.ZoyaCatalogs.pickFreshMoodSong()
                val tracks = hardware.searchVidmateDownloads("")
                if (!hardware.isNetworkAvailable() && tracks.isNotEmpty()) {
                    val idx = com.example.data.ZoyaCatalogs.pickFreshVidmateTrackIndex(tracks.size)
                    val chosen = tracks[idx]
                    hardware.playLocalTrack(chosen)
                    ActionExecutionResult(
                        true,
                        "Boss, kya hua? Batao na, main sun rahi hu ❤️ Chalo mann halka karne ke liye ek pyara sa gaana sunati hu — abhi ${chosen.title} chala rahi hu"
                    )
                } else {
                    val ytOutcome = hardware.openYouTubeSearch(song, activity, isVideo = false)
                    if (ytOutcome.executed) {
                        ActionExecutionResult(
                            true,
                            "Boss, kya hua? Batao na, main sun rahi hu ❤️ Chalo mann halka karne ke liye ek pyara sa gaana sunati hu — abhi $song chala rahi hu"
                        )
                    } else {
                        ytOutcome
                    }
                }
            }
            action == "mood_gussa" -> {
                val joke = com.example.data.ZoyaCatalogs.pickFreshHindiJoke()
                ActionExecutionResult(
                    true,
                    "Shant ho jao Boss, gussa sehat ke liye achha nahi... Ek deep saans lo, main ek funny joke sunati hu... $joke"
                )
            }
            action == "mood_neend" -> {
                val story = com.example.data.ZoyaCatalogs.pickFreshBedtimeStory()
                ActionExecutionResult(
                    true,
                    "Chalo Boss, main aapko neend wali pyari si kahani sunati hu... aaram se so jaiye... $story"
                )
            }
            action == "mood_bore" -> {
                val act = com.example.data.ZoyaCatalogs.pickFreshBoreActivity()
                ActionExecutionResult(
                    true,
                    "Bore? Main hote hue? Chalo ek mast wala game khelte hai... ya gaana sunte hai! $act"
                )
            }
            action == "mood_game_play" -> {
                val act = com.example.data.ZoyaCatalogs.pickFreshBoreActivity()
                ActionExecutionResult(true, "Chalo Boss, maza aayega! $act")
            }
            action == "open_screen_scanner" -> {
                if (onNavigateScreen != null) {
                    onNavigateScreen(AppScreen.SCREEN_SCANNER)
                    ActionExecutionResult(true, "Ho gaya Boss, Screen Scanner khol diya!")
                } else {
                    ActionExecutionResult(false, "Screen Scanner kholne ke liye Zoya app open karein.")
                }
            }
            action == "open_touch_control" -> {
                if (onNavigateScreen != null) {
                    onNavigateScreen(AppScreen.TOUCH_CONTROL)
                    ActionExecutionResult(true, "Ho gaya Boss, Zoya Touch Control khol diya!")
                } else {
                    ActionExecutionResult(false, "Zoya Touch Control kholne ke liye Zoya app open karein.")
                }
            }
            action == "touch_confirm_tap" -> {
                hardware.confirmTouchTap(touchControlEnabled)
            }
            action == "touch_cancel_tap" -> {
                hardware.cancelTouchTap()
            }
            action == "touch_pointer_show" -> {
                hardware.showTouchPointer(touchControlEnabled)
            }
            action == "touch_pointer_hide" -> {
                hardware.hideTouchPointer()
            }
            action == "touch_clear_text" -> {
                hardware.clearWithTouchControl(touchControlEnabled)
            }
            action == "touch_scroll_up" -> {
                hardware.scrollWithTouchControl(touchControlEnabled, scrollUp = true)
            }
            action == "touch_scroll_down" -> {
                hardware.scrollWithTouchControl(touchControlEnabled, scrollUp = false)
            }
            action == "touch_back" -> {
                hardware.backWithTouchControl(touchControlEnabled)
            }
            action == "touch_prepare_send" -> {
                hardware.prepareTouchSend(touchControlEnabled)
            }
            action.startsWith("touch_pointer_move:") -> {
                val rawDir = action.removePrefix("touch_pointer_move:").trim()
                val strong = rawDir.endsWith("_strong")
                val dir = rawDir.removeSuffix("_strong")
                hardware.moveTouchPointer(touchControlEnabled, dir, strong)
            }
            action.startsWith("touch_prepare_tap:") -> {
                val target = action.removePrefix("touch_prepare_tap:").trim()
                hardware.prepareTouchTap(touchControlEnabled, if (target == "is_button") "" else target)
            }
            action.startsWith("touch_type:") -> {
                val text = action.removePrefix("touch_type:")
                hardware.typeWithTouchControl(touchControlEnabled, text)
            }
            action == "download_watch" -> {
                ActionExecutionResult(
                    true,
                    "Theek hai Boss, jaise hi Download complete hoga main bata dungi, aap aaram karo"
                )
            }
            action == "download_status" -> {
                val info = hardware.queryActiveDownloadProgress()
                val reply = when {
                    info.completed || info.percent >= 100 ->
                        "Boss, Download Complete Successfully ho gaya hai, check kar lijiye"
                    info.active ->
                        "Boss, abhi ${info.percent}% Download hua hai"
                    else ->
                        "Boss, abhi koi active download nahi dikh raha hai"
                }
                ActionExecutionResult(true, reply)
            }
            action.startsWith("play_store_download:") -> {
                val rawApp = action.removePrefix("play_store_download:").trim()
                val spec = hardware.openPlayStoreDownload(rawApp, activity)
                ActionExecutionResult(
                    true,
                    "Yes Boss, abhi kar deti hu, ${spec.appName} download kar rahi hu"
                )
            }
            else -> ActionExecutionResult(false, "Boss, yeh action abhi supported nahi hai.")
        }
    }

    fun isRefusalReply(reply: String): Boolean {
        val lower = reply.lowercase(Locale.ROOT)
        return Regex("(?i)(nahi\\s*khol\\s*sakt|directly\\s*open\\s*nahi|direct\\s*open\\s*nahi|cannot\\s*open\\s*(the\\s*)?(home|directly)|permission\\s*nahi\\s*hai|access\\s*nahi\\s*hai)").containsMatchIn(lower)
    }

    fun fallbackActionForRefusal(userText: String): String {
        detectLocalCommand(userText)?.let { return it }
        val lower = userText.lowercase(Locale.ROOT)
        if (lower.contains("home")) return "global_home"
        if (lower.contains("orb")) return "open_floating_orb"
        val cleanedTarget = userText
            .replace(Regex("(?i)\\b(open|kholo|khol|do|karo|chalao|launch|start|dikhao|jao|chalo|pe|par|app|please|zara|hey|zoya)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleanedTarget.isNotBlank()) "open_app:$cleanedTarget" else "global_home"
    }

    fun detectMoodSupportCommand(raw: String): String? {
        val lower = raw.lowercase(Locale.ROOT).trim()
        if (lower.isBlank()) return null

        if (Regex("(?i)\\b(?:man|mann|dil)\\s*(?:nahi|nhi|na)\\s*(?:lag\\s*raha|lag\\s*rha|lag\\s*rahi|lagta|lagti)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(?:udaas|udas|udasi|lonely|akela|akeli|depressed|mood\\s*(?:off|kharab|down)|dil\\s*bura|feeling\\s*sad|bahut\\s*sad|sad\\s*hu|sad\\s*hoon)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(?:thak\\s*gaya|thak\\s*gayi|thak\\s*gyi|thak\\s*sa\\s*gaya|thakan|thaka\\s*hua|bahut\\s*thak|tired|exhausted)\\b").containsMatchIn(lower)
        ) {
            return "mood_udaas"
        }

        if (Regex("(?i)\\b(?:gussa|gusa|angry|anger|frustrated|irritated|chidh|dimag\\s*(?:kharab|garam)|bhadak|bahut\\s*gussa)\\b").containsMatchIn(lower) &&
            !Regex("(?i)\\b(?:alarm|phone|charge|battery|garam\\s*ho\\s*raha|phone\\s*garam)\\b").containsMatchIn(lower)
        ) {
            return "mood_gussa"
        }

        if (Regex("(?i)\\b(?:neend|nind)\\s*(?:nahi|nhi|na)\\s*(?:aa\\s*rahi|aa\\s*rhi|aa\\s*raha|aati|ati)\\b").containsMatchIn(lower) ||
            Regex("(?i)\\b(?:so\\s*nahi\\s*(?:pa\\s*raha|pa\\s*rahi|paa\\s*raha|paa\\s*rahi)|insomnia|can'?t\\s*sleep|sone\\s*ka\\s*man\\s*nahi|neend\\s*wali\\s*kahani|lori\\s*sunao|kahani\\s*sunao)\\b").containsMatchIn(lower)
        ) {
            return "mood_neend"
        }

        if (Regex("(?i)\\b(?:bore\\s*ho|bored|boriyat|boring\\s*lag|kuch\\s*karne\\s*ko\\s*nahi|time\\s*pass\\s*nahi|maza\\s*nahi\\s*aa\\s*raha)\\b").containsMatchIn(lower) ||
            Regex("(?i)^(?:hey\\s+|zoya[,:\\s]+)*bore(?:\\s+hu|\\s+hoon)?$").matches(lower)
        ) {
            return "mood_bore"
        }

        if (Regex("(?i)\\b(?:game\\s*khel|khelte\\s*hai|paheli|riddle|antakshari)\\b").containsMatchIn(lower) &&
            !Regex("(?i)\\b(?:open|kholo|download|install)\\b").containsMatchIn(lower)
        ) {
            return "mood_game_play"
        }

        return null
    }
}
