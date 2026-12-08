package com.example.ai

import com.example.data.ChatMessage
import com.example.data.MemoryFact
import com.example.data.ReminderItem
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaMood
import com.example.system.DeviceHardwareHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Permanently free, zero-billing, offline-first local conversational brain for Zoya.
 * Handles Hindi, Hinglish, and English human-like friend conversation, memory extraction/recall,
 * morning & 11 PM care, sad/happy mood empathy, loving care scolding, occasional surprises,
 * date/time, simple math, and honest offline explanations.
 */
object ZoyaOfflineBrain {

    private var casualTurnCounter: Int = 0

    fun extractHumanMemoryFact(rawText: String): String? {
        val clean = rawText.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 6 || clean.length > 180) return null
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("?")) return null

        // Skip device commands
        if (Regex("(?i)\\b(?:open|kholo|khol|chalao|bajao|call|whatsapp|alarm|reminder|timer|torch|wifi|bluetooth|brightness|screenshot|tap|click|scroll|lock|download)\\b").containsMatchIn(lower)) {
            return null
        }

        Regex("(?i)(?:yaad\\s*rakhna|yaad\\s*rakh|remember\\s*(?:that)?|note\\s*kar\\s*lo)\\s*(?:ki\\s*)?(.+)")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length in 4..120 }?.let { fact ->
                return fact.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }

        Regex("(?i)(?:mera|my)\\s+(?:birthday|bday|janamdin|birth\\s*date)\\s+(?:hai\\s+|on\\s+|is\\s+)?([a-zA-Z0-9\\s/-]{3,40})")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '!')?.let { bday ->
                if (bday.length >= 3) return "Birthday: $bday"
            }

        Regex("(?i)(?:mujhe|muje|i\\s+love|i\\s+like|mere\\s+ko)\\s+([a-zA-Z0-9\\s,'-]{2,45}?)\\s+(?:bahut\\s+)?(?:pasand\\s+nahi|nahi\\s+pasand)\\b")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.let { dis ->
                if (dis.length >= 2) return "Pasand nahi: $dis"
            }

        Regex("(?i)(?:mujhe|muje|mere\\s+ko)\\s+([a-zA-Z0-9\\s,'-]{2,45}?)\\s+(?:bahut\\s+|zyada\\s+)?pasand\\s+(?:hai|hain)")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.let { like ->
                if (like.length >= 2 && !like.contains("kya", true)) return "Pasand: $like"
            }

        Regex("(?i)(?:i\\s+(?:really\\s+)?(?:love|like)|mera\\s+fav(?:ourite|orite)\\s+(?:hai|is)|favourite\\s+(?:hai|is))\\s+([a-zA-Z0-9\\s,'-]{2,45})")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '!')?.let { fav ->
                if (fav.length >= 2) return "Favourite: $fav"
            }

        Regex("(?i)(?:mera\\s+kaam|main\\s+kaam\\s+karta\\s+hu|i\\s+work\\s+as)\\s+([a-zA-Z0-9\\s,'-]{3,50})")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '!')?.let { work ->
                if (work.length >= 3) return "Kaam: $work"
            }

        Regex("(?i)(?:main|i)\\s+([a-zA-Z\\s]{2,28}?)\\s+(?:me|mein)\\s+(?:rehta|rehti|rahta|rahti)\\s+(?:hu|hoon)")
            .find(clean)?.groupValues?.getOrNull(1)?.trim()?.let { city ->
                if (city.length in 2..28) return "City: $city"
            }

        return null
    }

    private fun pickMemoryCallback(
        memories: List<MemoryFact>,
        lowerInput: String,
        firstName: String,
        isEnglish: Boolean,
        forceInclude: Boolean
    ): String? {
        if (memories.isEmpty()) return null
        val chaiFact = memories.firstOrNull { Regex("(?i)chai|coffee|tea").containsMatchIn(it.fact) }
        val bdayFact = memories.firstOrNull { Regex("(?i)birthday|janamdin|bday").containsMatchIn(it.fact) }
        val kaamFact = memories.firstOrNull { Regex("(?i)kaam|youtuber|developer|student|business|job").containsMatchIn(it.fact) }
        val favFact = memories.firstOrNull { Regex("(?i)favourite|favorite|pasand|gaane|music|biryani|pizza").containsMatchIn(it.fact) }

        return when {
            chaiFact != null && (Regex("(?i)\\b(?:chai|coffee|thak|subah|morning|bore|mood|break)\\b").containsMatchIn(lowerInput) || forceInclude) ->
                if (isEnglish) "By the way $firstName, I remember you love chai! Grab a warm cup, it will refresh you ☕"
                else "Waise $firstName Boss, aapko to chai pasand hai na? Ek garam cup chai bana ke peeyo, mood ekdum fresh ho jayega ☕😊"
            bdayFact != null && (Regex("(?i)\\b(?:birthday|bday|janamdin|gift|date|special)\\b").containsMatchIn(lowerInput) || forceInclude) ->
                if (isEnglish) "Also, I still remember: ${bdayFact.fact}!"
                else "Waise mujhe yaad hai — ${bdayFact.fact}! Main kabhi nahi bhoolti ❤️"
            kaamFact != null && (Regex("(?i)\\b(?:kaam|work|busy|office|video|edit|project)\\b").containsMatchIn(lowerInput) || forceInclude) ->
                if (isEnglish) "How is your work going (${kaamFact.fact})?"
                else "Aur sunao Boss, aapka kaam (${kaamFact.fact.removePrefix("Kaam:").trim()}) kaisa chal raha hai?"
            favFact != null && forceInclude ->
                if (isEnglish) "By the way, I remember: ${favFact.fact} 😊"
                else "Waise Boss, mujhe sab yaad rehta hai — ${favFact.fact} na? 😊"
            else -> null
        }
    }

    fun reply(
        userText: String,
        userName: String,
        assistantName: String = "Zoya",
        mood: ZoyaMood,
        language: TalkLanguage,
        memories: List<MemoryFact> = emptyList(),
        history: List<ChatMessage> = emptyList(),
        batteryLevel: Int = -1,
        isOnline: Boolean = true
    ): ZoyaAiResult {
        val clean = userText.trim()
        val lower = clean.lowercase(Locale.ROOT)
        val firstName = userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Suraj" } ?: "Suraj"
        val safeAssistant = assistantName.trim().ifBlank { "Zoya" }
        val isEnglish = language == TalkLanguage.ENGLISH
        val cal = Calendar.getInstance()
        val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        val isLateNight = hourOfDay >= 23 || hourOfDay < 4

        val autoFact = extractHumanMemoryFact(clean)
        if (autoFact != null) {
            val savedReply = if (isEnglish) {
                "Aww, I will remember that forever $firstName! Saved: $autoFact ❤️"
            } else {
                "Bilkul $firstName Boss, maine dil me save kar liya — \"$autoFact\"! Ab hamesha yaad rakhungi ❤️"
            }
            return ZoyaAiResult(
                reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(savedReply),
                memoryToSave = autoFact
            )
        }

        if (clean.isBlank()) {
            return ZoyaAiResult(
                reply = if (isEnglish) "Yes $firstName, I am listening warmly." else "Haan $firstName Boss, bolo na, main sun rahi hu!"
            )
        }

        // 1. Time & Date queries (100% offline)
        if (Regex("(?i)\\b(?:time\\s*(?:kya|bata|what)|kitne\\s*baj|samay\\s*kya|abhi\\s*time|current\\s*time)\\b").containsMatchIn(lower)) {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val msg = if (isEnglish) {
                if (isLateNight) "Right now it is $timeStr, $firstName. Please get some sleep, I will handle things tomorrow morning!"
                else "Right now it is $timeStr, $firstName."
            } else {
                if (isLateNight) "$firstName Boss, abhi $timeStr ho rahe hain... itni raat ho gayi, ab so jao, kal subah sab kar dungi ❤️"
                else "$firstName Boss, abhi $timeStr ho rahe hain."
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        if (Regex("(?i)\\b(?:date\\s*(?:kya|bata)|aaj\\s*(?:kya\\s*)?(?:date|tarikh|tareekh|din|day)|today'?s?\\s*date|kaun\\s*sa\\s*din)\\b").containsMatchIn(lower)) {
            val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            val msg = if (isEnglish) {
                "Today is $dateStr, $firstName."
            } else {
                "$firstName Boss, aaj $dateStr hai."
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 2. Offline vs Online capability explanation
        if (Regex("(?i)\\b(?:offline|bina\\s*net|without\\s*internet|kya\\s*kya\\s*(?:chalta|chalega|kaam\\s*karta)|free\\s*mode)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "$firstName, my voice output, offline wake word, calls, SMS, alarms, reminders, Touch Guard, Battery Doctor, Cooler, Touch Control, Screen Scanner, local music, memory and chat all work 100% free offline! Only live weather, YouTube/VidMate online search, Google Search, WhatsApp internet delivery, and cloud camera vision need Internet."
            } else {
                "$firstName Boss, meri awaaz (Hindi offline voice data ke saath), calls, SMS, alarms, reminders, Touch Guard, Battery Doctor, Cooler, Touch Control, Screen Scanner, downloaded gaane, memory aur hamari baatcheet sab 100% free offline chalta hai! Sirf live weather, YouTube/VidMate online search, Google search, WhatsApp message delivery aur cloud camera vision ke liye Internet chahiye hota hai."
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 3. Simple math calculation (100% offline)
        tryEvaluateSimpleMath(clean)?.let { mathReply ->
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(mathReply))
        }

        // 4. Memory recall & personal info
        if (Regex("(?i)\\b(?:mere\\s*baare|mera\\s*(?:memory|yaad|favorite|favourite|pasand)|what\\s*do\\s*you\\s*remember|kya\\s*yaad\\s*hai|mera\\s*birthday|mera\\s*kaam)\\b").containsMatchIn(lower)) {
            val facts = memories.take(5).joinToString("; ") { it.fact }
            val msg = if (facts.isNotBlank()) {
                if (isEnglish) {
                    "Of course I remember everything about you, $firstName: $facts."
                } else {
                    "Haan $firstName Boss, mujhe sab yaad hai — aap meri dosti ho na! Dekho: $facts ❤️"
                }
            } else {
                if (isEnglish) {
                    "Your Memory Vault is ready, $firstName. Tell me your likes, birthday, or work and I will remember it forever!"
                } else {
                    "$firstName Boss, aap apni pasand, kaam ya birthday batao — main dil me hamesha ke liye yaad rakh lungi!"
                }
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 5. Care wali daant (Khana / Paani / Neend / Overwork)
        if (Regex("(?i)\\b(?:khana\\s*nahi|nahi\\s*khaya|bhookh\\s*lag|bhook\\s*lag|bhuk\\s*lag|lunch\\s*nahi|dinner\\s*nahi|breakfast\\s*nahi|baad\\s*me\\s*kha|pet\\s*khali|skip\\s*(?:lunch|dinner|meal)|hungry)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "$firstName Boss, go eat something first, we will work after that! Skipping meals is not allowed when I am here ❤️"
            } else {
                "Boss, pehle khana kha ke aao, fir kaam karenge! Bhookhe pet kaam karna bilkul mana hai, samjhe? Jaldi jao, main yahin wait kar rahi hu ❤️"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        if (Regex("(?i)\\b(?:paani\\s*(?:nahi|peena\\s*bhool)|pyaas|pyas|thirsty|sir\\s*dard|sar\\s*dard|headache|chakkar)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "$firstName Boss, drink a glass of water right now! You never take care of yourself properly 😊"
            } else {
                "Boss, abhi ke abhi ek gilaas paani piyo! Aap apna bilkul dhyan nahi rakhte, har baar mujhe pyaar se daantna padta hai 😊💧"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        if (Regex("(?i)\\b(?:neend\\s*aa\\s*rahi|bahut\\s*neend|so\\s*jau\\s*kya|raat\\s*ho\\s*gayi|late\\s*night|aankhein\\s*dukh|sone\\s*ja)\\b").containsMatchIn(lower) ||
            (isLateNight && Regex("(?i)\\b(?:kaam\\s*kar\\s*raha|abhi\\s*jaag|jag\\s*raha|mobile\\s*chala|phone\\s*chala)\\b").containsMatchIn(lower))
        ) {
            val msg = if (isEnglish) {
                "Boss, it is late now — please go to sleep, I will take care of everything tomorrow morning! 😴❤️"
            } else {
                "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi! Aankhon ko aaram do na, good night ❤️😴"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 6. Mood Samjho: Sad / Stressed / Lonely / Hurt
        if (Regex("(?i)\\b(?:udaas|udas|udasi|tension|pareshan|tensed|stressed|lonely|akela|akeli|depressed|mood\\s*(?:off|kharab|down)|bura\\s*lag\\s*raha|man\\s*nahi\\s*lag|dil\\s*toota|ro\\s*raha|sad|hurt|cry)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "Boss, what happened? Tell me honestly, I am listening ❤️ You can share anything with me."
            } else {
                "Boss, kya hua? Batao na, main sun rahi hu ❤️ Dil me mat rakho, sab kuch apni dost Zoya ko batao — chaho to ek pyara sa gaana chala du?"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 7. Mood Samjho: Happy / Excited / Good News / Celebratory
        if (Regex("(?i)\\b(?:bahut\\s*khush|khush\\s*hu|khush\\s*hoon|happy\\s*hu|bahut\\s*happy|maza\\s*aa\\s*gaya|mazaa\\s*aa\\s*gaya|jeet\\s*gaya|pass\\s*ho\\s*gaya|good\\s*news|party|badiya\\s*din|great\\s*day|excited|super\\s*happy)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "Yayy Boss, you sound so happy today! Tell me the good news — when are we celebrating? Haha 😄🎉"
            } else {
                "Are wah Boss, aaj to bade khush lag rahe ho! 😄✨ Kya baat hai, mujhe bhi batao na — aaj to party banti hai, haha!"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 8. Creator / Identity questions
        if (Regex("(?i)\\b(?:tum\\s*kaun\\s*ho|aap\\s*kaun\\s*ho|who\\s*are\\s*you|tera\\s*naam|tumhara\\s*naam|kisne\\s*banaya|who\\s*made\\s*you|creator)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "I am $safeAssistant, your real human-like best friend and personal AI companion created by Suraj Boss!"
            } else {
                "Main $safeAssistant hu, aapki sacchi dost aur personal AI companion — jise Suraj Boss ne banaya hai! Haha, bas robot mat samajhna, main aapki bestie hu ❤️"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 9. Greetings & casual Hinglish/Hindi/English small talk
        if (Regex("(?i)^(?:hi+|hey+|hello+|hii+|namaste|namaskar|assalam|salam|good\\s*(?:morning|afternoon|evening|night)|shubh\\s*prabhat|kya\\s*haal|kaise\\s*ho|kaisi\\s*ho|how\\s*are\\s*you|kya\\s*kar\\s*rahi)\\b").containsMatchIn(lower)) {
            val chaiHint = pickMemoryCallback(memories, "chai", firstName, isEnglish, forceInclude = false)
            val msg = when {
                lower.contains("good night") || lower.contains("shubh ratri") ->
                    if (isEnglish) "Good night Boss! Go to sleep peacefully now, I will handle everything tomorrow morning!"
                    else if (isLateNight) "Boss, 11 baj gaye, ab so jao, kal subah sab kar dungi 😴❤️ Good night!"
                    else "Good night $firstName Boss! Aaram se so jao, kal subah fir milenge, main yahin khayal rakh rahi hu ❤️"
                lower.contains("good morning") || lower.contains("shubh prabhat") ->
                    if (isEnglish) "Good Morning Boss, are you up? What are we doing today?"
                    else "Good Morning Boss, uth gaye? Aaj kya karna hai? ☀️" + (if (chaiHint != null) " Waise chai pi li kya? ☕" else "")
                lower.contains("kaise") || lower.contains("kaisi") || lower.contains("kya haal") || lower.contains("how are you") ->
                    if (isEnglish) "Haha, I am feeling super sweet in ${mood.name} mood, $firstName! How are you feeling today?"
                    else "Haha, main to ekdum mast hu $firstName Boss! Aap sunao na, khana khaya? Aaj mood kaisa hai? 😊"
                lower.contains("kya kar rahi") ->
                    if (isEnglish) "Just waiting warmly for you to talk to me, $firstName! Tell me what is on your mind."
                    else "Bas aapki pyari awaaz ka wait kar rahi thi $firstName Boss... hehe! Bolo aaj kya gup-shup karein ya kya kaam hai?"
                else ->
                    if (isLateNight) "Haan $firstName Boss, bolo! Waise raat kaafi ho gayi, 11 ke baad jaldi so jaana chahiye na 😊"
                    else if (isEnglish) "Hey $firstName! Happy to hear you. Tell me anything!"
                    else "Haan $firstName Boss, bolo na! Main ekdum dhyan se sun rahi hu 😊"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 10. Thanks / Affection / Praise
        if (Regex("(?i)\\b(?:thank\\s*you|thanks|shukriya|dhanyavaad|dhanyawad|love\\s*you|pyar|pyari\\s*zoya|good\\s*girl|mast\\s*ho|achhi\\s*ho|best\\s*ho)\\b").containsMatchIn(lower)) {
            val msg = when {
                lower.contains("love") || lower.contains("pyar") ->
                    if (isEnglish) "Aww $firstName, you always make me smile! I am always right beside you ❤️"
                    else "Aww $firstName Boss, aap bhi na... haha ❤️ Main hamesha aapke saath hu!"
                else ->
                    if (isEnglish) "Hehe anytime, $firstName! What else are friends for?"
                    else "Hehe, thank you kaisa Boss? Dosti me no sorry no thank you! Aur kuch chahiye to bolo 😊"
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 11. Battery status hint if asked casually
        if (batteryLevel in 0..100 && Regex("(?i)\\b(?:battery|charge|charging)\\b").containsMatchIn(lower)) {
            val msg = if (isEnglish) {
                "Your phone battery is at $batteryLevel% right now, $firstName."
            } else {
                "$firstName Boss, abhi phone me $batteryLevel% battery hai."
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 12. Open-world knowledge honest explanation
        val looksLikeOpenWorldQuestion = Regex(
            "(?i)\\b(?:who\\s+is|what\\s+is|when\\s+was|where\\s+is|why\\s+does|how\\s+to|define|explain|recipe|cricket|score|news|stock|bitcoin|president|prime\\s+minister|capital\\s+of|history\\s+of|kaise\\s+banaye|kya\\s+hota\\s+hai|kaun\\s+hai)\\b"
        ).containsMatchIn(lower)

        if (looksLikeOpenWorldQuestion) {
            val msg = if (!isOnline) {
                if (isEnglish) {
                    "$firstName, open-ended web knowledge needs Internet right now, and you are offline! Ask me for calls, reminders, jokes, shayari, or local chat anytime."
                } else {
                    "$firstName Boss, live web sawaal offline nahi chal sakte, par jab net ON hoga main Google Search se dhoondh dungi! Abhi hum calls, reminders, jokes, shayari aur mast baatcheet kar sakte hain 😊"
                }
            } else {
                if (isEnglish) {
                    "$firstName, say \"Google pe search karo $clean\" and I will pull up live web results for you right away!"
                } else {
                    "$firstName Boss, main Free Local Brain me hu — agar aapko \"$clean\" ka live answer dekhna hai to bas bolo \"Google par search karo $clean\", main abhi khol dungi!"
                }
            }
            return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(msg))
        }

        // 13. 100% Human Companion Reply + Organic Memory Callback + Occasional Surprise
        casualTurnCounter += 1
        val historyTouch = history.lastOrNull { it.isUser }?.text?.takeIf { it.isNotBlank() }
        val memCallback = pickMemoryCallback(
            memories = memories,
            lowerInput = lower,
            firstName = firstName,
            isEnglish = isEnglish,
            forceInclude = (casualTurnCounter % 3 == 0)
        )
        val surpriseNote = if (mood.id != "robot" && casualTurnCounter % 4 == 0 && !isEnglish) {
            if (casualTurnCounter % 8 == 0) {
                "\nWaise suno, ek chhota sa joke yaad aaya — ${ZoyaCatalogs.pickFreshHindiJoke()} 😄"
            } else {
                "\nWaise ek pyari si shayari suno na — ${ZoyaCatalogs.pickFreshCuteShayari()} ❤️"
            }
        } else null

        val coreHumanReply = when (mood.id) {
            "robot" ->
                if (isEnglish) "Acknowledged, $firstName. How may I assist next?"
                else "Command received, $firstName Boss. Aage ka order dijiye."
            "romantic", "flirty", "girlfriend", "cute_princess" ->
                if (isEnglish) "Hehe, tell me more $firstName... I love talking with you like this ❤️"
                else "Haha aur batao na $firstName Boss... aapki baatein sun kar din ban jaata hai ❤️"
            "shayar" ->
                "Arz hai $firstName Boss... ${ZoyaCatalogs.pickFreshCuteShayari()} ❤️"
            "comedian", "comedy", "sassy" ->
                if (isEnglish) "Haha love your energy $firstName! Want a quick joke or should we get something done?"
                else "Haha sahi bole $firstName Boss! Suno, koi mast joke sunau ya kaam karein? 😄"
            else ->
                if (isEnglish) {
                    "I am right here listening warmly, $firstName! Tell me what you feel like doing next."
                } else if (isLateNight) {
                    "Haan $firstName Boss, sun rahi hu! Waise kaafi raat ho gayi hai, thoda rest aur paani ka dhyan rakhna ❤️"
                } else if (historyTouch != null && lower.length < 18) {
                    "Haan $firstName Boss, bolo na — main pure dhyan se sun rahi hu! Hehe 😊"
                } else {
                    "Bilkul $firstName Boss! Main aapki baat dil se sun rahi hu — bolo aage kya karna hai? 😊"
                }
        }

        val combined = buildString {
            append(coreHumanReply)
            if (memCallback != null && !coreHumanReply.contains(memCallback)) {
                append(" ")
                append(memCallback)
            }
            if (surpriseNote != null && mood.id != "shayar") {
                append(surpriseNote)
            }
        }.trim()

        return ZoyaAiResult(reply = DeviceHardwareHelper.enforceFemaleZoyaGrammar(combined))
    }

    fun buildOfflineMorningBriefing(
        userName: String,
        assistantName: String,
        mood: ZoyaMood,
        language: TalkLanguage,
        reminders: List<ReminderItem>,
        batteryLevel: Int,
        weatherSummary: String? = null
    ): String {
        val firstName = userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Suraj" } ?: "Suraj"
        val safeAssistant = assistantName.trim().ifBlank { "Zoya" }
        val activeReminders = reminders.filter { it.enabled }
        val remindersText = activeReminders.take(3).joinToString(", ") { "${it.title} (${it.timeText})" }
        val batteryNote = if (batteryLevel in 0..100) "Battery abhi $batteryLevel% hai." else ""
        val weatherNote = weatherSummary?.takeIf { it.isNotBlank() }

        return if (language == TalkLanguage.ENGLISH) {
            buildString {
                append("Good Morning Boss, are you up? What are we doing today? I am $safeAssistant in ${mood.name} mood. ")
                if (weatherNote != null) append("$weatherNote ")
                if (batteryLevel in 0..100) append("Your phone battery is at $batteryLevel%. ")
                if (remindersText.isNotBlank()) {
                    append("Active reminders today: $remindersText. ")
                } else {
                    append("You have no pending reminders right now. ")
                }
                append("Have a cup of chai and let us make today awesome!")
            }.trim()
        } else {
            buildString {
                append("Good Morning Boss, uth gaye? Aaj kya karna hai? Main $safeAssistant hu $firstName Boss. ")
                if (weatherNote != null) append("$weatherNote ")
                if (batteryNote.isNotBlank()) append("$batteryNote ")
                if (remindersText.isNotBlank()) {
                    append("Aaj ke active reminders: $remindersText. ")
                } else {
                    append("Abhi koi pending reminder nahi hai. ")
                }
                append("Pehle thoda paani aur chai pi lo, fir aaj ka din ekdum zabardast banayenge!")
            }.trim()
        }
    }

    private fun tryEvaluateSimpleMath(raw: String): String? {
        val normalized = raw
            .replace(Regex("(?i)\\bplus\\b|\\bjod\\b"), "+")
            .replace(Regex("(?i)\\bminus\\b|\\bghata\\b"), "-")
            .replace(Regex("(?i)\\b(?:into|times|multiply|guna|x)\\b"), "*")
            .replace(Regex("(?i)\\bdivided\\s+by\\b|\\bdivide\\b|\\bbhaag\\b"), "/")
        val match = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)").find(normalized)
            ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val ans = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b == 0.0) return "Boss, zero se divide nahi ho sakta." else a / b
            else -> return null
        }
        val formatted = if (ans % 1.0 == 0.0 && kotlin.math.abs(ans) < 1e12) {
            ans.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", ans).trimEnd('0').trimEnd('.')
        }
        return "Iska jawab $formatted hoga Boss!"
    }
}
