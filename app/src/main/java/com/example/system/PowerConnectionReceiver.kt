package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_POWER_CONNECTED -> {
                BatteryAnnouncerService.startMonitor(
                    context.applicationContext,
                    BatteryAnnouncerService.ACTION_POWER_CONNECTED_EVENT
                )
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                BatteryAnnouncerService.startMonitor(
                    context.applicationContext,
                    BatteryAnnouncerService.ACTION_POWER_DISCONNECTED_EVENT
                )
            }
        }
    }
}
