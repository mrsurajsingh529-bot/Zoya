package com.example.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.IntruderLog
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

class TouchGuardService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefs: ZoyaPreferences
    private lateinit var hardware: DeviceHardwareHelper

    private var sensorManager: SensorManager? = null
    private var accelListener: SensorEventListener? = null
    private var lastTriggerMs: Long = 0L
    private var isCapturing: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                onIntruderTriggered(
                    gForce = 3.5f,
                    triggerSource = if (action == Intent.ACTION_USER_PRESENT) "Phone Unlock" else "Screen ON"
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isGuardServiceRunning = true
        prefs = ZoyaPreferences(applicationContext)
        hardware = DeviceHardwareHelper(applicationContext)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        createNotificationChannel()
        startGuardForeground()
        registerSensorsAndScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startGuardForeground()
        if (intent?.action == ACTION_STOP_GUARD) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startGuardForeground() {
        val notification = buildNotification(
            title = "Zoya Phone Guard Active",
            body = "Koi phone chuyega ya screen kholega to silent photo khinch lungi"
        )
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (hasCamera) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (hasCamera) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerSensorsAndScreenReceiver() {
        // 1. Accelerometer > 3.0 monitoring
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accel != null) {
            var lastMag = 9.81f
            var warmUpSamples = 0
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val mag = sqrt(x * x + y * y + z * z)
                    warmUpSamples++
                    if (warmUpSamples > 5) {
                        val delta = abs(mag - lastMag)
                        if (delta > 3.0f) {
                            onIntruderTriggered(gForce = delta, triggerSource = "Motion")
                        }
                    }
                    lastMag = mag
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            accelListener = listener
            sensorManager?.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        }

        // 2. Screen ON / Unlock detection
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    private fun onIntruderTriggered(gForce: Float, triggerSource: String) {
        val now = System.currentTimeMillis()
        if (isCapturing || now - lastTriggerMs < TRIGGER_COOLDOWN_MS) return
        lastTriggerMs = now
        isCapturing = true

        serviceScope.launch {
            try {
                val state = prefs.stateFlow.first()
                if (!state.touchGuardArmed) {
                    stopSelf()
                    return@launch
                }

                val captured = IntruderCameraHelper.captureSilentFrontPhoto(applicationContext)
                val newLog = IntruderLog(
                    id = "intr_$now",
                    timestamp = now,
                    detail = if (triggerSource == "Screen ON" || triggerSource == "Phone Unlock") {
                        "$triggerSource detected (Touch Guard)"
                    } else {
                        "Phone movement detected (Touch Guard)"
                    },
                    gForce = gForce,
                    photoPath = captured?.appFilePath.orEmpty(),
                    galleryUri = captured?.galleryUri.orEmpty(),
                    triggerSource = triggerSource
                )

                val updatedLogs = (listOf(newLog) + state.intruderLogs).take(40)
                prefs.saveSettings(state.copy(intruderLogs = updatedLogs))

                val broadcast = Intent(ACTION_INTRUDER_CAPTURED).apply {
                    setPackage(packageName)
                    putExtra(EXTRA_LOG_ID, newLog.id)
                }
                sendBroadcast(broadcast)

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        title = "Intruder Photo Captured!",
                        body = if (captured != null) "Silent front photo saved in Zoya Guard gallery" else "$triggerSource alert logged"
                    )
                )
            } finally {
                isCapturing = false
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zoya Phone Guard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors phone touch & screen wake for silent intruder photo capture"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TOUCH_GUARD, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            901,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    override fun onDestroy() {
        isGuardServiceRunning = false
        accelListener?.let { sensorManager?.unregisterListener(it) }
        accelListener = null
        runCatching { unregisterReceiver(screenReceiver) }
        hardware.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "zoya_touch_guard_channel"
        const val NOTIFICATION_ID = 4703
        const val ACTION_START_GUARD = "com.example.ACTION_START_TOUCH_GUARD"
        const val ACTION_STOP_GUARD = "com.example.ACTION_STOP_TOUCH_GUARD"
        const val ACTION_INTRUDER_CAPTURED = "com.example.ACTION_INTRUDER_CAPTURED"
        const val EXTRA_LOG_ID = "extra_intruder_log_id"
        const val EXTRA_OPEN_TOUCH_GUARD = "extra_open_touch_guard"
        const val EXTRA_REQUEST_CAMERA = "extra_request_camera"
        private const val TRIGGER_COOLDOWN_MS = 6_000L

        @Volatile
        var isGuardServiceRunning: Boolean = false
            private set

        fun startGuard(context: Context) {
            val intent = Intent(context, TouchGuardService::class.java).apply {
                action = ACTION_START_GUARD
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopGuard(context: Context) {
            runCatching {
                context.stopService(Intent(context, TouchGuardService::class.java))
            }
        }
    }
}
