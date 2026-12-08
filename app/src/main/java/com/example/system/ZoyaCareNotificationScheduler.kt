package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.ZoyaPreferences
import java.util.Calendar

/**
 * Schedules Zoya's automatic daily care notifications (7:00 AM & 11:00 PM)
 * plus the 2-3 hour inactivity check-in notification.
 */
object ZoyaCareNotificationScheduler {

    const val INACTIVITY_MIN_MS = 2 * 60 * 60_000L          // 2 hours minimum silence
    const val INACTIVITY_DELAY_MS = 150 * 60_000L           // 2.5 hours check-in target

    private const val RC_MORNING_7AM = 7107
    private const val RC_NIGHT_11PM = 7111
    private const val RC_INACTIVITY = 7102

    fun syncAllSchedules(context: Context) {
        val appCtx = context.applicationContext
        scheduleMorning7Am(appCtx)
        scheduleNight11Pm(appCtx)

        val prefs = ZoyaPreferences(appCtx)
        var lastTalkMs = prefs.getLastUserInteractionMs()
        val now = System.currentTimeMillis()
        if (lastTalkMs <= 0L) {
            lastTalkMs = now
            prefs.recordUserInteraction(now)
        }
        val alreadyNotified = prefs.getInactivityNotifiedForMs() == lastTalkMs
        if (!alreadyNotified) {
            val targetAt = maxOf(now + 60_000L, lastTalkMs + INACTIVITY_DELAY_MS)
            scheduleInactivityAt(appCtx, targetAt)
        }
    }

    fun recordInteractionAndRescheduleInactivity(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val appCtx = context.applicationContext
        val prefs = ZoyaPreferences(appCtx)
        prefs.recordUserInteraction(nowMs)
        scheduleInactivityAt(appCtx, nowMs + INACTIVITY_DELAY_MS)
    }

    fun scheduleMorning7Am(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 10_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        scheduleExactOrAllowWhileIdle(
            context = context.applicationContext,
            action = ZoyaCareNotificationReceiver.ACTION_MORNING_7AM,
            requestCode = RC_MORNING_7AM,
            triggerAtMs = cal.timeInMillis
        )
    }

    fun scheduleNight11Pm(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 10_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        scheduleExactOrAllowWhileIdle(
            context = context.applicationContext,
            action = ZoyaCareNotificationReceiver.ACTION_NIGHT_11PM,
            requestCode = RC_NIGHT_11PM,
            triggerAtMs = cal.timeInMillis
        )
    }

    fun scheduleInactivityAt(context: Context, triggerAtMs: Long) {
        scheduleExactOrAllowWhileIdle(
            context = context.applicationContext,
            action = ZoyaCareNotificationReceiver.ACTION_INACTIVITY_CHECKIN,
            requestCode = RC_INACTIVITY,
            triggerAtMs = maxOf(System.currentTimeMillis() + 60_000L, triggerAtMs)
        )
    }

    private fun scheduleExactOrAllowWhileIdle(
        context: Context,
        action: String,
        requestCode: Int,
        triggerAtMs: Long
    ) {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ZoyaCareNotificationReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmMgr.canScheduleExactAlarms()) {
                alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmMgr.setExact(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }.onFailure {
            runCatching {
                alarmMgr.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }
}
