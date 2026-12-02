package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.ReminderItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class NaturalReminderCopy(
    val savedTitle: String,
    val alarmTitle: String,
    val alarmSubtitle: String,
    val confirmationReply: String,
    val spokenPatterns: List<String>
)

object ZoyaReminderScheduler {

    fun formatNaturalReminder(rawTitle: String): NaturalReminderCopy {
        val cleanedPhrase = cleanRawReminderTitle(rawTitle)
        val savedTitle = toTitleCaseWords(cleanedPhrase)
        val alarmTitle = if (savedTitle.endsWith("Hai", ignoreCase = true)) {
            savedTitle
        } else {
            "$savedTitle Hai"
        }
        val obliqueCap = toObliquePhrase(cleanedPhrase)
        val actionClause = buildImperativeClause(cleanedPhrase)

        val pattern1 = "Boss! $obliqueCap ka waqt ho gaya hai, $actionClause!"
        val pattern2 = "Boss! Yaad hai na? $obliqueCap ka time ho gaya!"
        val pattern3 = "Boss! Chalo, $obliqueCap ka time ho gaya!"

        return NaturalReminderCopy(
            savedTitle = savedTitle,
            alarmTitle = alarmTitle,
            alarmSubtitle = "Boss! $obliqueCap ka waqt ho gaya hai!",
            confirmationReply = "Ho gaya Boss! $obliqueCap ke liye yaad dila dungi",
            spokenPatterns = listOf(pattern1, pattern2, pattern3)
        )
    }

    fun pickNaturalAlertSpeech(rawTitle: String): String {
        val patterns = formatNaturalReminder(rawTitle).spokenPatterns
        return patterns[Random.nextInt(patterns.size)]
    }

    private fun cleanRawReminderTitle(rawTitle: String): String {
        var text = rawTitle.trim()
        if (text.isBlank()) return "Reminder"

        val boilerplatePatterns = listOf(
            "(?i)\\bke\\s+liye\\s+yaad\\s+dila(?:na|ne)?\\s*(?:hai)?\\b",
            "(?i)\\bke\\s+liye\\s+yad\\s+dila(?:na|ne)?\\s*(?:hai)?\\b",
            "(?i)\\bke\\s+liye\\s+yaad\\s+kar(?:a)?na\\b",
            "(?i)\\bke\\s+liye\\s+remind(?:er)?\\b",
            "(?i)\\b(?:ka|ke|ki)\\s+reminder\\b",
            "(?i)\\byaad\\s+dila(?:na|ne|o|dena|do)?\\s*(?:hai)?\\b",
            "(?i)\\byad\\s+dila(?:na|ne|o|dena|do)?\\s*(?:hai)?\\b",
            "(?i)\\byaad\\s+kar(?:a)?na\\b",
            "(?i)\\byad\\s+kar(?:a)?na\\b",
            "(?i)\\bremind\\s+me\\s+(?:to|about|for)\\b",
            "(?i)\\bremind\\s+me\\b",
            "(?i)\\bset\\s+(?:a\\s+)?reminder\\s+(?:to|for|about)?\\b",
            "(?i)\\breminder\\s+(?:set\\s+)?(?:karo|karna|lagao|laga\\s*do)?\\b",
            "(?i)\\breminder\\b",
            "(?i)\\b(?:mujhe|mujhko|mereko|please|plz|zara|hey\\s+zoya|zoya|boss)\\b"
        )
        for (pattern in boilerplatePatterns) {
            text = text.replace(Regex(pattern), " ")
        }

        text = text.replace(Regex("\\s+"), " ").trim(' ', ',', '.', '-', ':', '!', '?')
        text = text.replace(Regex("(?i)\\s+(?:ke\\s+liye|ka|ke|ki|hai|hain)$"), "").trim()
        text = text.replace(Regex("(?i)^(?:to|for|about|ke\\s+liye|ka|ke|ki)\\s+"), "").trim()

        // Strip leading time-of-day word when an action follows, e.g. "Subah uthna hai" -> "uthna"
        Regex("(?i)^(?:subah|shaam|sham|raat|dopahar|morning|evening|night)\\s+(.+)$").find(text)?.let { m ->
            val rest = m.groupValues[1].trim()
            if (rest.isNotBlank()) text = rest
        }

        // Common English verb-object reordering ("Call Ammi" -> "Ammi ko call karna")
        Regex("(?i)^(?:call|phone|ring)\\s+(.+)$").find(text)?.let { m ->
            val target = m.groupValues[1]
                .replace(Regex("(?i)\\b(?:karo|karna|ko)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (target.isNotBlank()) {
                text = "${target.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }} ko call karna"
            }
        }
        Regex("(?i)^(?:message|msg|whatsapp|text)\\s+(.+)$").find(text)?.let { m ->
            val target = m.groupValues[1]
                .replace(Regex("(?i)\\b(?:karo|karna|ko|bhejna|bhejo)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (target.isNotBlank()) {
                text = "${target.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }} ko message karna"
            }
        }

        // Normalize common Hinglish spellings & forms ("Panee pine" -> "paani peena")
        val normalizedWords = text.split(Regex("\\s+")).filter { it.isNotBlank() }.map { word ->
            when (word.lowercase(Locale.ROOT)) {
                "panee", "pani", "paani" -> "paani"
                "pine", "peene", "pina", "peena" -> "peena"
                "khane", "khaane", "khana", "khaana" -> "khana"
                "dawa", "dava", "dawai", "davai" -> "dawai"
                "lene", "lena" -> "lena"
                "dene", "dena" -> "dena"
                "uthne", "uthna" -> "uthna"
                "sone", "sona" -> "sona"
                "jane", "jaane", "jana", "jaana" -> "jaana"
                "karne", "karna" -> "karna"
                "padhne", "parhne", "padhna" -> "padhna"
                "dekhne", "dekhna" -> "dekhna"
                "nahane", "nahana" -> "nahana"
                else -> word
            }
        }

        val finalPhrase = normalizedWords.joinToString(" ").trim()
        return finalPhrase.ifBlank { "Reminder" }
    }

    private fun toTitleCaseWords(phrase: String): String {
        return phrase.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { w ->
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
            .ifBlank { "Reminder" }
    }

    private fun toObliquePhrase(cleanedPhrase: String): String {
        val words = cleanedPhrase.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        if (words.isEmpty()) return "Reminder"
        val lastIdx = words.lastIndex
        val lastLower = words[lastIdx].lowercase(Locale.ROOT)
        if (lastLower.endsWith("na") && lastLower.length >= 4 && lastLower !in setOf("sona", "khana", "gaana", "bahana")) {
            words[lastIdx] = words[lastIdx].dropLast(2) + "ne"
        } else if (lastLower in setOf("sona", "khana", "jaana")) {
            words[lastIdx] = words[lastIdx].dropLast(2) + "ne"
        }
        val formatted = words.mapIndexed { idx, w ->
            if (idx == 0) {
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            } else if (w.firstOrNull()?.isUpperCase() == true) {
                w
            } else {
                w.lowercase(Locale.ROOT)
            }
        }.joinToString(" ")
        return formatted
    }

    private fun buildImperativeClause(cleanedPhrase: String): String {
        val lower = cleanedPhrase.lowercase(Locale.ROOT).trim()
        if (lower == "paani peena") return "paani pi lijiye"
        if (lower.endsWith(" peena")) {
            val obj = cleanedPhrase.dropLast(6).trim().lowercase(Locale.ROOT)
            return "$obj pi lijiye"
        }
        if (lower == "uthna") return "ab uth jaiye"
        if (lower == "sona") return "ab so jaiye"
        if (lower.endsWith(" khana")) {
            val obj = cleanedPhrase.dropLast(6).trim().lowercase(Locale.ROOT)
            return "$obj kha lijiye"
        }
        if (lower == "khana") return "khana kha lijiye"
        if (lower.endsWith(" lena")) {
            val obj = cleanedPhrase.dropLast(5).trim().lowercase(Locale.ROOT)
            return "$obj le lijiye"
        }
        if (lower.endsWith(" jaana") || lower.endsWith(" jana")) {
            val obj = cleanedPhrase.replace(Regex("(?i)\\s+(?:jaana|jana)$"), "").trim().lowercase(Locale.ROOT)
            return if (obj.isNotBlank()) "$obj chale jaiye" else "ab chale jaiye"
        }
        if (lower.endsWith(" karna")) {
            val prefix = cleanedPhrase.dropLast(6).trim()
            return "$prefix kar lijiye"
        }
        return "$lower kar lijiye"
    }

    fun parseSchedule(rawInput: String, nowMs: Long = System.currentTimeMillis()): Pair<String, Long> {
        val raw = rawInput.trim()
        val lower = raw.lowercase()
        val fmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH)

        Regex("(\\d+)\\s*(?:sec|secs|second|seconds)\\b").find(lower)?.let { m ->
            val secs = (m.groupValues[1].toLongOrNull() ?: 10L).coerceIn(5L, 3600L)
            val target = nowMs + secs * 1000L
            return fmt.format(Date(target)) to target
        }

        Regex("(\\d+)\\s*(?:min|mins|minute|minutes)\\b").find(lower)?.let { m ->
            val mins = (m.groupValues[1].toLongOrNull() ?: 1L).coerceIn(1L, 720L)
            val target = nowMs + mins * 60_000L
            return fmt.format(Date(target)) to target
        }

        Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|subah|morning|shaam|sham|evening|raat|night|baje)?", RegexOption.IGNORE_CASE)
            .find(lower)?.let { m ->
                var hour = m.groupValues[1].toIntOrNull() ?: 8
                val minute = (m.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
                val suffix = m.groupValues[3].lowercase()

                when (suffix) {
                    "pm", "shaam", "sham", "evening", "raat", "night" -> {
                        if (hour < 12) hour += 12
                    }
                    "am", "subah", "morning" -> {
                        if (hour == 12) hour = 0
                    }
                    else -> {
                        if (lower.contains("baje") && hour in 1..12) {
                            val calAm = Calendar.getInstance().apply {
                                timeInMillis = nowMs
                                set(Calendar.HOUR_OF_DAY, if (hour == 12) 0 else hour)
                                set(Calendar.MINUTE, minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            if (calAm.timeInMillis <= nowMs && hour < 12) {
                                hour += 12
                            }
                        }
                    }
                }

                hour = hour.coerceIn(0, 23)
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis < nowMs - 45_000L) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                val target = cal.timeInMillis
                return fmt.format(Date(target)) to target
            }

        val fallback = nowMs + 60_000L
        return (raw.ifBlank { fmt.format(Date(fallback)) }) to fallback
    }

    fun syncAll(context: Context, reminders: List<ReminderItem>) {
        reminders.forEach { item ->
            if (item.enabled) {
                scheduleReminder(context, item)
            } else {
                cancelReminder(context, item.id)
            }
        }
    }

    fun scheduleReminder(context: Context, item: ReminderItem) {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()
        val triggerAt = if (item.triggerAtMillis > now - 30_000L) {
            item.triggerAtMillis
        } else {
            parseSchedule(item.timeText, now).second
        }

        val pi = buildPendingIntent(context, item)
        val showIntent = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_ID, item.id)
                putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TITLE, item.title)
                putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TIME, item.timeText)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            val info = AlarmManager.AlarmClockInfo(triggerAt, showIntent)
            alarmMgr.setAlarmClock(info, pi)
        }.onFailure {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmMgr.canScheduleExactAlarms()) {
                    alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    alarmMgr.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }
        }
    }

    fun cancelReminder(context: Context, reminderId: String) {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ZoyaReminderReceiver::class.java).apply {
            action = ZoyaReminderReceiver.ACTION_REMINDER_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmMgr.cancel(pi)
            pi.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, item: ReminderItem): PendingIntent {
        val intent = Intent(context, ZoyaReminderReceiver::class.java).apply {
            action = ZoyaReminderReceiver.ACTION_REMINDER_ALARM
            putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_ID, item.id)
            putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TITLE, item.title)
            putExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TIME, item.timeText)
        }
        return PendingIntent.getBroadcast(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
