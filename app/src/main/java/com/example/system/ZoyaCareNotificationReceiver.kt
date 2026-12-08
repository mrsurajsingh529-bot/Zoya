package com.example.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Fires Zoya's scheduled Good Morning (7:00 AM), Good Night (11:00 PM),
 * and 2-3 hour inactivity check-in notifications reliably even when the app is closed.
 */
class ZoyaCareNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appCtx = context.applicationContext
        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZoyaAI:CareNotifWakeLock")
        runCatching { wakeLock?.acquire(10_000L) }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val prefs = ZoyaPreferences(appCtx)
                val state = prefs.stateFlow.first()
                val now = System.currentTimeMillis()
                val dayStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

                when (action) {
                    ACTION_MORNING_7AM -> {
                        ZoyaCareNotificationScheduler.scheduleMorning7Am(appCtx, now + 60_000L)
                        if (state.goodMorningEnabled && prefs.getLastMorningNotifDay() != dayStamp) {
                            prefs.setLastMorningNotifDay(dayStamp)
                            prefs.setLastProactiveCareWindowKey("${dayStamp}_morning")
                            val msg = "Good Morning Boss, uth gaye?"
                            postCareNotification(appCtx, NOTIF_ID_MORNING, "Zoya ☀️", msg)
                            appendCareChatMessage(prefs, state, msg, "morning_7am_notif")
                            broadcastCareEvent(appCtx, msg, "morning_7am_notif")
                        }
                    }

                    ACTION_NIGHT_11PM -> {
                        ZoyaCareNotificationScheduler.scheduleNight11Pm(appCtx, now + 60_000L)
                        if (state.autoCareNight11PmEnabled && prefs.getLastNightNotifDay() != dayStamp) {
                            prefs.setLastNightNotifDay(dayStamp)
                            prefs.setLastProactiveCareWindowKey("${dayStamp}_night11")
                            val msg = "Boss, ab so jao, kal subah baat karenge"
                            postCareNotification(appCtx, NOTIF_ID_NIGHT, "Zoya 🌙", msg)
                            appendCareChatMessage(prefs, state, msg, "night_11pm_notif")
                            broadcastCareEvent(appCtx, msg, "night_11pm_notif")
                        }
                    }

                    ACTION_INACTIVITY_CHECKIN -> {
                        val lastTalk = prefs.getLastUserInteractionMs()
                        val elapsed = now - lastTalk
                        if (lastTalk > 0L && elapsed < ZoyaCareNotificationScheduler.INACTIVITY_MIN_MS) {
                            ZoyaCareNotificationScheduler.scheduleInactivityAt(
                                appCtx,
                                lastTalk + ZoyaCareNotificationScheduler.INACTIVITY_DELAY_MS
                            )
                        } else if (lastTalk > 0L && prefs.getInactivityNotifiedForMs() != lastTalk) {
                            val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
                            if (hour in 0..6) {
                                // Defer late-night miss notification until 8:00 AM
                                val wakeCal = Calendar.getInstance().apply {
                                    timeInMillis = now
                                    set(Calendar.HOUR_OF_DAY, 8)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                }
                                ZoyaCareNotificationScheduler.scheduleInactivityAt(appCtx, wakeCal.timeInMillis)
                            } else {
                                prefs.setInactivityNotifiedForMs(lastTalk)
                                val msg = "Boss, kaha ho? Me aapka wait kar rahi thi"
                                postCareNotification(appCtx, NOTIF_ID_INACTIVITY, "Zoya ❤️", msg)
                                appendCareChatMessage(prefs, state, msg, "inactivity_checkin_notif")
                                broadcastCareEvent(appCtx, msg, "inactivity_checkin_notif")
                            }
                        }
                    }
                }
            }
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
            runCatching { pending.finish() }
        }
    }

    private fun postCareNotification(context: Context, notifId: Int, title: String, body: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Zoya Daily Care & Check-ins",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Good Morning, Good Night & check-in notifications from Zoya"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CARE_MESSAGE, body)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching { nm.notify(notifId, notif) }
    }

    private suspend fun appendCareChatMessage(
        prefs: ZoyaPreferences,
        state: com.example.data.ZoyaUiState,
        msg: String,
        badge: String
    ) {
        val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
        val now = System.currentTimeMillis()
        val updated = state.copy(
            chatMessages = (state.chatMessages + ChatMessage(
                id = "a_care_${now}",
                isUser = false,
                text = msg,
                timestamp = now,
                moodName = mood.name,
                actionBadge = badge
            )).takeLast(60),
            lastLiveReply = msg
        )
        runCatching { prefs.saveSettings(updated) }
    }

    private fun broadcastCareEvent(context: Context, message: String, badge: String) {
        context.sendBroadcast(Intent(ACTION_CARE_NOTIF_FIRED).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CARE_MESSAGE, message)
            putExtra(EXTRA_CARE_BADGE, badge)
        })
    }

    companion object {
        const val ACTION_MORNING_7AM = "com.example.ACTION_ZOYA_MORNING_7AM"
        const val ACTION_NIGHT_11PM = "com.example.ACTION_ZOYA_NIGHT_11PM"
        const val ACTION_INACTIVITY_CHECKIN = "com.example.ACTION_ZOYA_INACTIVITY_CHECKIN"
        const val ACTION_CARE_NOTIF_FIRED = "com.example.ACTION_ZOYA_CARE_NOTIF_FIRED"
        const val EXTRA_CARE_MESSAGE = "extra_care_message"
        const val EXTRA_CARE_BADGE = "extra_care_badge"

        private const val CHANNEL_ID = "zoya_daily_care_channel"
        private const val NOTIF_ID_MORNING = 5701
        private const val NOTIF_ID_NIGHT = 5702
        private const val NOTIF_ID_INACTIVITY = 5703
    }
}
