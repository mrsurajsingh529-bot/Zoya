package com.example.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.TalkLanguage
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

data class CallerSpeechSegment(
    val text: String,
    val pauseAfterMs: Long
)

object ZoyaCallSpeechFormatter {

    private val hindiDigitWords = arrayOf(
        "Shoonya", "Ek", "Do", "Teen", "Chaar",
        "Paanch", "Chhe", "Saat", "Aath", "Nau"
    )

    private val englishDigitWords = arrayOf(
        "Zero", "One", "Two", "Three", "Four",
        "Five", "Six", "Seven", "Eight", "Nine"
    )

    fun isUnknownCallerName(name: String?): Boolean {
        val clean = name?.trim().orEmpty()
        if (clean.isBlank()) return true
        val lower = clean.lowercase(Locale.ROOT)
        if (lower == "unknown" || lower == "unknown number" || lower == "unknown caller" || lower == "private number") {
            return true
        }
        val nonSpace = clean.count { !it.isWhitespace() }
        val digitCount = clean.count { it.isDigit() }
        return digitCount >= 5 && nonSpace > 0 && digitCount * 2 >= nonSpace
    }

    fun digitWords(number: String, language: TalkLanguage): List<String> {
        val table = if (language == TalkLanguage.ENGLISH) englishDigitWords else hindiDigitWords
        return number.filter { it.isDigit() }.mapNotNull { ch ->
            val d = ch - '0'
            if (d in 0..9) table[d] else null
        }
    }

    fun formatReadableAnnouncement(
        callerName: String?,
        callerNumber: String,
        language: TalkLanguage
    ): String {
        val isEnglish = language == TalkLanguage.ENGLISH
        if (!isUnknownCallerName(callerName)) {
            val cleanName = callerName!!.trim()
            return if (isEnglish) {
                "Boss, $cleanName is calling"
            } else {
                "Boss, $cleanName ka call aaya hai"
            }
        }
        val effectiveNum = if (callerNumber.any { it.isDigit() }) callerNumber else callerName.orEmpty()
        val words = digitWords(effectiveNum, language)
        if (words.isEmpty()) {
            return if (isEnglish) "Boss, call from Unknown Number" else "Boss, Unknown Number se call aaya hai"
        }
        return if (isEnglish) {
            "Boss, call from Unknown Number — Number is: ${words.joinToString(", ")}"
        } else {
            "Boss, Unknown Number se call aaya hai — Number hai: ${words.joinToString(", ")}"
        }
    }

    fun buildCallerSpeechSegments(
        callerName: String?,
        callerNumber: String,
        language: TalkLanguage
    ): List<CallerSpeechSegment> {
        val isEnglish = language == TalkLanguage.ENGLISH
        if (!isUnknownCallerName(callerName)) {
            val cleanName = callerName!!.trim()
            val firstLine = if (isEnglish) "Boss, $cleanName is calling" else "Boss, $cleanName ka call aaya hai"
            val repeatLine = if (isEnglish) "$cleanName is calling" else "$cleanName ka call aaya hai"
            return listOf(
                CallerSpeechSegment(firstLine, 350L),
                CallerSpeechSegment(repeatLine, 350L),
                CallerSpeechSegment(repeatLine, 0L)
            )
        }

        val effectiveNum = if (callerNumber.any { it.isDigit() }) callerNumber else callerName.orEmpty()
        val digits = digitWords(effectiveNum, language)
        if (digits.isEmpty()) {
            val firstLine = if (isEnglish) "Boss, call from Unknown Number" else "Boss, Unknown Number se call aaya hai"
            val secondLine = if (isEnglish) "Call from Unknown Number" else "Unknown Number se call aaya hai"
            return listOf(
                CallerSpeechSegment(firstLine, 350L),
                CallerSpeechSegment(secondLine, 0L)
            )
        }

        val segments = mutableListOf<CallerSpeechSegment>()
        for (round in 0..1) {
            val intro = if (round == 0) {
                if (isEnglish) "Boss, Unknown Number is calling" else "Boss, Unknown Number se call aaya hai"
            } else {
                if (isEnglish) "Unknown Number is calling" else "Unknown Number se call aaya hai"
            }
            val prefix = if (isEnglish) "Number is" else "Number hai"
            segments.add(CallerSpeechSegment(intro, 200L))
            segments.add(CallerSpeechSegment(prefix, 150L))
            digits.forEachIndexed { idx, word ->
                val isLastInRound = idx == digits.lastIndex
                val pause = when {
                    !isLastInRound -> 150L
                    round == 0 -> 450L
                    else -> 0L
                }
                segments.add(CallerSpeechSegment(word, pause))
            }
        }
        return segments
    }
}

class ZoyaCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty().trim()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                val prefs = ZoyaPreferences(appCtx)
                val settings = prefs.stateFlow.first()

                when (state) {
                    TelephonyManager.EXTRA_STATE_RINGING -> {
                        if (!settings.callAssistantEnabled) return@launch
                        val now = System.currentTimeMillis()
                        if (rawNumber.isBlank() && now - lastRingingTimestampMs < 6000L && lastRingingNumber.isNotBlank()) {
                            return@launch
                        }
                        if (rawNumber.isNotBlank() && rawNumber == lastRingingNumber && now - lastRingingTimestampMs < 6000L) {
                            return@launch
                        }
                        lastRingingTimestampMs = now
                        lastRingingNumber = rawNumber

                        val contactName = resolveContactName(appCtx, rawNumber)
                        val displayTitle = contactName ?: if (rawNumber.isNotBlank()) "Unknown Number" else "Unknown Caller"
                        val spokenAnnouncement = ZoyaCallSpeechFormatter.formatReadableAnnouncement(
                            callerName = contactName,
                            callerNumber = rawNumber,
                            language = settings.selectedLanguage
                        )

                        appCtx.sendBroadcast(Intent(ACTION_REAL_INCOMING_CALL).apply {
                            setPackage(appCtx.packageName)
                            putExtra(EXTRA_CALL_ACTIVE, true)
                            putExtra(EXTRA_CALLER_NAME, displayTitle)
                            putExtra(EXTRA_CALLER_NUMBER, rawNumber.ifBlank { "Unknown" })
                            putExtra(EXTRA_CALL_ANNOUNCEMENT, spokenAnnouncement)
                        })

                        val svcIntent = Intent(appCtx, ZoyaVoiceService::class.java).apply {
                            action = ZoyaVoiceService.ACTION_INCOMING_CALL_RINGING
                            putExtra(EXTRA_CALLER_NAME, contactName ?: "Unknown Number")
                            putExtra(EXTRA_CALLER_NUMBER, rawNumber)
                            putExtra(EXTRA_CALL_ANNOUNCEMENT, spokenAnnouncement)
                        }
                        runCatching {
                            ContextCompat.startForegroundService(appCtx, svcIntent)
                        }
                    }

                    TelephonyManager.EXTRA_STATE_OFFHOOK,
                    TelephonyManager.EXTRA_STATE_IDLE -> {
                        lastRingingNumber = ""
                        lastRingingTimestampMs = 0L
                        appCtx.sendBroadcast(Intent(ACTION_REAL_INCOMING_CALL).apply {
                            setPackage(appCtx.packageName)
                            putExtra(EXTRA_CALL_ACTIVE, false)
                        })
                        ZoyaVoiceService.sendAction(appCtx, ZoyaVoiceService.ACTION_INCOMING_CALL_ENDED)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun resolveContactName(context: Context, number: String): String? {
        if (number.isBlank()) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else null
            }
        }.getOrNull()
    }

    companion object {
        const val ACTION_REAL_INCOMING_CALL = "com.example.action.REAL_INCOMING_CALL"
        const val EXTRA_CALL_ACTIVE = "extra_call_active"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_CALLER_NUMBER = "extra_caller_number"
        const val EXTRA_CALL_ANNOUNCEMENT = "extra_call_announcement"

        @Volatile
        private var lastRingingNumber: String = ""

        @Volatile
        private var lastRingingTimestampMs: Long = 0L
    }
}
