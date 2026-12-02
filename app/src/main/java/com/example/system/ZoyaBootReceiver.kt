package com.example.system

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZoyaBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val state = ZoyaPreferences(context.applicationContext).stateFlow.first()
                ZoyaReminderScheduler.syncAll(context.applicationContext, state.reminders)
                BatteryAnnouncerService.startMonitor(context.applicationContext)
                AutoCareService.syncService(context.applicationContext, state.autoCareEnabled)
                if (state.floatingOrbOverlay) {
                    FloatingOrbService.startOrb(context.applicationContext)
                }
                if (hasAudio && (state.wakeWordEnabled || state.alwaysListeningEnabled || state.floatingOrbOverlay)) {
                    ZoyaVoiceService.startService(context.applicationContext, inForeground = false)
                }
            }
            pending.finish()
        }
    }
}
