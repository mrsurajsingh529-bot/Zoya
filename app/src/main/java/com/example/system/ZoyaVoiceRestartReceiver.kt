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

class ZoyaVoiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_RESTART_VOICE_SERVICE) return
        val appCtx = context.applicationContext
        val hasAudio = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val state = ZoyaPreferences(appCtx).stateFlow.first()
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

    companion object {
        const val ACTION_RESTART_VOICE_SERVICE = "com.example.action.RESTART_VOICE_SERVICE"
    }
}
