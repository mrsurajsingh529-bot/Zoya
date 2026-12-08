package com.example.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZoyaBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON"
        )
        if (action !in supportedActions) {
            return
        }
        val appCtx = context.applicationContext
        val hasAudio = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val state = ZoyaPreferences(appCtx).stateFlow.first()
                ZoyaReminderScheduler.syncAll(appCtx, state.reminders)
                ZoyaCareNotificationScheduler.syncAllSchedules(appCtx)
                BatteryAnnouncerService.startMonitor(appCtx)
                AutoCareService.syncService(appCtx, state.autoCareEnabled)
                if (state.floatingOrbOverlay && Settings.canDrawOverlays(appCtx)) {
                    FloatingOrbService.startOrb(appCtx)
                }
                if (hasAudio && (state.wakeWordEnabled || state.alwaysListeningEnabled)) {
                    ZoyaVoiceService.startStandbyOrListeningFromBackground(appCtx)
                }
            }
            pending.finish()
        }
    }
}
