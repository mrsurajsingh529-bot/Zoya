package com.example.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

class ZoyaReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getStringExtra(EXTRA_REMINDER_ID).orEmpty().ifBlank { "rem_${System.currentTimeMillis()}" }
        val title = intent?.getStringExtra(EXTRA_REMINDER_TITLE).orEmpty().ifBlank { "Reminder" }
        val timeText = intent?.getStringExtra(EXTRA_REMINDER_TIME).orEmpty().ifBlank { "Now" }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZoyaAI:ReminderWakeLock")
        runCatching { wakeLock?.acquire(15_000L) }

        val reminderCopy = ZoyaReminderScheduler.formatNaturalReminder(title)

        startAlarmRingtone(context)
        postReminderNotification(context, id, reminderCopy.alarmTitle, reminderCopy.alarmSubtitle, timeText)

        // Notify foreground MainActivity / ViewModel if app is active
        val uiBroadcast = Intent(ACTION_REMINDER_FIRED).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_REMINDER_TITLE, reminderCopy.savedTitle)
            putExtra(EXTRA_REMINDER_TIME, timeText)
        }
        context.sendBroadcast(uiBroadcast)

        // Speak reminder aloud via TTS even when screen is locked or app is closed
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            runCatching {
                ZoyaPreferences(context.applicationContext).stateFlow.first()
            }
            val spoken = ZoyaReminderScheduler.pickNaturalAlertSpeech(title)

            speakReminderInReceiver(context.applicationContext, spoken) {
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                runCatching { pending.finish() }
            }
        }
    }

    private fun postReminderNotification(
        context: Context,
        id: String,
        alarmTitle: String,
        alarmSubtitle: String,
        timeText: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Zoya Reminders & Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Voice reminders and alarms from Zoya"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_REMINDER_TITLE, alarmTitle)
            putExtra(EXTRA_REMINDER_TIME, timeText)
        }
        val pi = PendingIntent.getActivity(
            context,
            id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$alarmTitle • $timeText")
            .setContentText(alarmSubtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .build()

        runCatching { nm.notify(id.hashCode(), notif) }
    }

    private fun speakReminderInReceiver(
        appContext: Context,
        spokenText: String,
        onComplete: () -> Unit
    ) {
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        var ttsRef: TextToSpeech? = null
        val finishOnce = {
            if (!finished) {
                finished = true
                runCatching {
                    ttsRef?.stop()
                    ttsRef?.shutdown()
                }
                onComplete()
            }
        }

        // Safety timeout so BroadcastReceiver never leaks ANR window
        handler.postDelayed({ finishOnce() }, 9500L)

        fun configureAndSpeak(tts: TextToSpeech) {
            val resLang = tts.setLanguage(Locale("hi", "IN"))
            if (resLang == TextToSpeech.LANG_MISSING_DATA || resLang == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault())
            }
            tts.setPitch(1.0f)
            tts.setSpeechRate(1.0f)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    handler.post { finishOnce() }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    handler.post { finishOnce() }
                }
            })
            val res = tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "zoya_rem_${System.currentTimeMillis()}")
            if (res == TextToSpeech.ERROR) {
                finishOnce()
            }
        }

        ttsRef = TextToSpeech(appContext) { status ->
            val current = ttsRef
            if (status == TextToSpeech.SUCCESS && current != null) {
                configureAndSpeak(current)
            } else {
                finishOnce()
            }
        }
    }

    companion object {
        const val ACTION_REMINDER_ALARM = "com.example.ACTION_REMINDER_ALARM"
        const val ACTION_REMINDER_FIRED = "com.example.ACTION_REMINDER_FIRED"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
        const val EXTRA_REMINDER_TIME = "extra_reminder_time"
        private const val CHANNEL_ID = "zoya_reminders_channel"

        @Volatile
        private var activeRingtone: Ringtone? = null

        fun startAlarmRingtone(context: Context) {
            stopAlarmRingtone()
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ring = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ring?.isLooping = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ring?.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                ring?.play()
                activeRingtone = ring
                Handler(Looper.getMainLooper()).postDelayed({ stopAlarmRingtone() }, 15_000L)
            }
        }

        fun stopAlarmRingtone() {
            runCatching { activeRingtone?.stop() }
            activeRingtone = null
        }
    }
}
