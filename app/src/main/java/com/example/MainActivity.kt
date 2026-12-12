package com.example

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreen
import com.example.data.VoiceOverlayBanner
import com.example.data.ZoyaCatalogs
import com.example.system.AutoCareService
import com.example.system.BatteryAnnouncerService
import com.example.system.DeviceHardwareHelper
import com.example.system.FloatingOrbService
import com.example.system.TouchGuardService
import com.example.system.ZoyaCallReceiver
import com.example.system.ZoyaReminderReceiver
import com.example.system.ZoyaVoiceService
import com.example.ui.ZoyaViewModel
import com.example.ui.components.EdgeLightingOverlay
import com.example.ui.components.FloatingOrbBubble
import com.example.ui.components.LocalZoyaDarkMode
import com.example.ui.components.ZoyaAtmosphereBackground
import com.example.ui.components.ZoyaVoiceOverlayBanner
import com.example.ui.components.resolveEffectiveTheme
import com.example.ui.screens.AutoCareBreakLockOverlay
import com.example.ui.screens.AutoCareScreen
import com.example.ui.screens.AutoCareWarningOverlay
import com.example.ui.screens.AutoReplyScreen
import com.example.ui.screens.Avatar3DScreen
import com.example.ui.screens.BatteryAnnouncerScreen
import com.example.ui.screens.CallAssistantScreen
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.CreatorLinksScreen
import com.example.ui.screens.DeviceControlsScreen
import com.example.ui.screens.EdgeLightingStudioScreen
import com.example.ui.screens.FindMyPhoneOverlay
import com.example.ui.screens.GeminiLiveTalkScreen
import com.example.ui.screens.GeminiModelsScreen
import com.example.ui.screens.GoodMorningScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.MessageAnnouncerScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.PersonaMoodScreen
import com.example.ui.screens.PhoneCoolerScreen
import com.example.ui.screens.PhoneLockOverlay
import com.example.ui.screens.ReminderRingOverlay
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ScreenScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.TouchControlScreen
import com.example.ui.screens.TouchGuardAlarmOverlay
import com.example.ui.screens.TouchGuardScreen
import com.example.ui.screens.VoiceLockScreen
import com.example.ui.screens.VoiceSpeedOverlayScreen
import com.example.ui.screens.WhiteboardScreen
import com.example.ui.screens.ZoyaDrawerContent
import com.example.ui.screens.ZoyaHomeScreen
import com.example.ui.screens.ZoyaMiniPlayerBar
import com.example.ui.screens.ZoyaPhotoCaptureOverlay
import com.example.ui.screens.ZoyaPlayStoreDownloadModal
import com.example.ui.screens.ZoyaSosEmergencyModal
import com.example.ui.screens.ZoyaYouTubePlayerModal
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var actionHelper: DeviceHardwareHelper

    private var batteryPromptShownThisSession = false
    private var pendingBluetoothAction: String? = null
    private var pendingWhatsAppAccessibilityPrompt: Boolean = false

    companion object {
        const val EXTRA_REQUEST_BLUETOOTH_ACTION = "extra_request_bluetooth_action"
        const val EXTRA_REQUEST_WHATSAPP_PERMISSIONS = "extra_request_whatsapp_permissions"
    }

    private val reminderUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ZoyaReminderReceiver.ACTION_REMINDER_FIRED) return
            val id = intent.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_ID).orEmpty()
            val title = intent.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TITLE).orEmpty()
            val time = intent.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TIME).orEmpty()
            runCatching {
                ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java]
                    .onReminderIntent(id, title, time, fromReceiverBroadcast = true)
            }
        }
    }

    private val intruderUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != TouchGuardService.ACTION_INTRUDER_CAPTURED) return
            runCatching {
                ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java].syncIntrudersFromPrefs()
            }
        }
    }

    private val findPhoneUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ZoyaVoiceService.ACTION_FIND_MY_PHONE_STATE) return
            val active = intent.getBooleanExtra(ZoyaVoiceService.EXTRA_FIND_ACTIVE, false)
            runCatching {
                ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java]
                    .setFindMyPhoneActiveFromService(active)
            }
        }
    }

    private val batteryUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val vm = runCatching { ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java] }.getOrNull() ?: return
            when (action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val pct = if (lvl >= 0) ((lvl * 100f) / scale).toInt().coerceIn(0, 100) else return
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val charging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    vm.updateLiveBatteryState(pct, charging)
                }
                BatteryAnnouncerService.ACTION_BATTERY_UI_UPDATE -> {
                    val pct = intent.getIntExtra(BatteryAnnouncerService.EXTRA_BATTERY_LEVEL, 60)
                    val charging = intent.getBooleanExtra(BatteryAnnouncerService.EXTRA_IS_CHARGING, false)
                    vm.updateLiveBatteryState(pct, charging)
                }
                BatteryAnnouncerService.ACTION_BATTERY_ANNOUNCEMENT -> {
                    val text = intent.getStringExtra(BatteryAnnouncerService.EXTRA_ANNOUNCEMENT_TEXT).orEmpty()
                    val pct = intent.getIntExtra(BatteryAnnouncerService.EXTRA_BATTERY_LEVEL, 60)
                    val charging = intent.getBooleanExtra(BatteryAnnouncerService.EXTRA_IS_CHARGING, false)
                    if (text.isNotBlank()) vm.onBatteryAnnouncementFromService(text, pct, charging)
                }
                BatteryAnnouncerService.ACTION_TARGETS_CLEARED -> {
                    vm.onBatteryTargetsClearedFromService()
                }
            }
        }
    }

    private val autoCareUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AutoCareService.ACTION_AUTO_CARE_UI_UPDATE) return
            runCatching {
                ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java]
                    .onAutoCareStateFromService(
                        continuousMinutes = intent.getIntExtra(AutoCareService.EXTRA_CONTINUOUS_MINUTES, 0),
                        stage = intent.getIntExtra(AutoCareService.EXTRA_AUTO_CARE_STAGE, 0),
                        title = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_TITLE).orEmpty(),
                        message = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_MESSAGE).orEmpty(),
                        personaLabel = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_PERSONA).orEmpty(),
                        isNightTrigger = intent.getBooleanExtra(AutoCareService.EXTRA_AUTO_CARE_IS_NIGHT, false),
                        breakLockUntilMs = intent.getLongExtra(AutoCareService.EXTRA_BREAK_LOCK_UNTIL_MS, 0L)
                    )
            }
        }
    }

    private val hardwareStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == BluetoothAdapter.ACTION_STATE_CHANGED || action == WifiManager.WIFI_STATE_CHANGED_ACTION) {
                runCatching {
                    ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java].syncRealHardwareState()
                }
            }
        }
    }

    private val realCallUiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ZoyaCallReceiver.ACTION_REAL_INCOMING_CALL) return
            val active = intent.getBooleanExtra(ZoyaCallReceiver.EXTRA_CALL_ACTIVE, false)
            val name = intent.getStringExtra(ZoyaCallReceiver.EXTRA_CALLER_NAME).orEmpty()
            val num = intent.getStringExtra(ZoyaCallReceiver.EXTRA_CALLER_NUMBER).orEmpty()
            runCatching {
                ViewModelProvider(this@MainActivity)[ZoyaViewModel::class.java]
                    .onRealIncomingCallUpdate(active, name, num)
            }
        }
    }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        runCatching {
            val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
            vm.refreshPermissions()
            vm.syncVoiceService(inForeground = true)
            if (Settings.canDrawOverlays(this)) {
                FloatingOrbService.ensureOrbAlive(this)
            }
        }
        requestBatteryOptimizationExemptionIfNeeded()
    }

    private val actionPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val wasWhatsAppFlow = pendingWhatsAppAccessibilityPrompt
        pendingWhatsAppAccessibilityPrompt = false
        runCatching {
            val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
            vm.refreshPermissions()
            vm.syncVoiceService(inForeground = true)
            if (results.values.any { !it }) {
                val msg = if (wasWhatsAppFlow) {
                    "Babu, WhatsApp wali permission de do na"
                } else {
                    "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
                }
                vm.speakText(msg)
            } else if (wasWhatsAppFlow && !actionHelper.isAccessibilityServiceReady()) {
                openAccessibilitySettings()
            }
        }
        if (!wasWhatsAppFlow && !requestOverlayPermissionIfNeeded()) {
            requestBatteryOptimizationExemptionIfNeeded()
        }
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val vm = runCatching { ViewModelProvider(this)[ZoyaViewModel::class.java] }.getOrNull()
        vm?.refreshPermissions()
        val grantedConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
        val pending = pendingBluetoothAction
        pendingBluetoothAction = null
        if (grantedConnect && pending != null) {
            vm?.completePendingBluetoothAction(pending)
        } else if (!grantedConnect && results.isNotEmpty()) {
            vm?.speakText("Boss, Bluetooth control ke liye Nearby Devices permission Allow karna zaroori hai.")
        }
    }

    private val bluetoothEnableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val enabled = actionHelper.isBluetoothEnabled()
        runCatching {
            ViewModelProvider(this)[ZoyaViewModel::class.java].onBluetoothSystemConsentResult(enabled)
        }
    }

    fun requestBluetoothPermissions(pendingAction: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].completePendingBluetoothAction(pendingAction)
            }
            return
        }
        val missing = listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        ).filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].completePendingBluetoothAction(pendingAction)
            }
        } else {
            pendingBluetoothAction = pendingAction
            bluetoothPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun requestBluetoothSystemEnable() {
        runCatching {
            bluetoothEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }

    fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            actionPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
        }
    }

    fun ensureFindPhonePermissions() {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) {
            actionPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun requestCallPermissions() {
        val needed = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.CALL_PHONE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            actionPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun requestMediaPermissions() {
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            actionPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ZoyaCrashHandler.install(applicationContext)
        actionHelper = DeviceHardwareHelper(this)
        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPerm) {
            ZoyaVoiceService.startService(this, inForeground = true)
            if (Settings.canDrawOverlays(this)) {
                FloatingOrbService.ensureOrbAlive(this)
            }
            requestBatteryOptimizationExemptionIfNeeded()
        }
        handleVoiceNotificationIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                ZoyaApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleVoiceNotificationIntent(intent)
    }

    private fun handleVoiceNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(FloatingOrbService.EXTRA_OPEN_HOME_CHAT, false) == true) {
            runCatching {
                val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
                vm.navigateTo(AppScreen.HOME)
            }
        }
        if (intent?.getBooleanExtra(ZoyaVoiceService.EXTRA_OPEN_CONVERSATION, false) == true) {
            runCatching {
                val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
                vm.activateConversationWindow(30)
                vm.scheduleContinuousMic(250L)
            }
        }
        if (intent?.getBooleanExtra(ZoyaVoiceService.EXTRA_REQUEST_AUDIO_PERMISSION, false) == true) {
            intent.removeExtra(ZoyaVoiceService.EXTRA_REQUEST_AUDIO_PERMISSION)
            val needed = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (needed.isNotEmpty()) {
                actionPermissionLauncher.launch(needed.toTypedArray())
            }
        }
        if (intent?.getBooleanExtra(ZoyaVoiceService.EXTRA_RESUME_LISTENING_FROM_NOTIFICATION, false) == true) {
            intent.removeExtra(ZoyaVoiceService.EXTRA_RESUME_LISTENING_FROM_NOTIFICATION)
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                val needed = buildList {
                    add(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.filter {
                    ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
                }
                if (needed.isNotEmpty()) {
                    actionPermissionLauncher.launch(needed.toTypedArray())
                }
            } else {
                runCatching {
                    ViewModelProvider(this)[ZoyaViewModel::class.java].resumeListeningFromNotification()
                }
                window?.decorView?.postDelayed({
                    runCatching { moveTaskToBack(true) }
                }, 350L)
            }
        }
        if (intent?.getBooleanExtra(TouchGuardService.EXTRA_OPEN_TOUCH_GUARD, false) == true) {
            runCatching {
                val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
                vm.syncIntrudersFromPrefs(selectLatest = true)
                vm.navigateTo(AppScreen.TOUCH_GUARD)
            }
        }
        if (intent?.getBooleanExtra(TouchGuardService.EXTRA_REQUEST_CAMERA, false) == true) {
            requestCameraPermission()
        }
        if (intent?.getBooleanExtra(BatteryAnnouncerService.EXTRA_OPEN_BATTERY_ANNOUNCER, false) == true) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].navigateTo(AppScreen.BATTERY_ANNOUNCER)
            }
        }
        if (intent?.getBooleanExtra(EXTRA_REQUEST_WHATSAPP_PERMISSIONS, false) == true) {
            intent.removeExtra(EXTRA_REQUEST_WHATSAPP_PERMISSIONS)
            requestWhatsAppPermissions()
        }
        val btAction = intent?.getStringExtra(EXTRA_REQUEST_BLUETOOTH_ACTION).orEmpty()
        if (btAction.isNotBlank()) {
            intent?.removeExtra(EXTRA_REQUEST_BLUETOOTH_ACTION)
            if (btAction == "enable_consent") {
                requestBluetoothSystemEnable()
            } else {
                requestBluetoothPermissions(btAction)
            }
        }
        if (intent?.getBooleanExtra(DeviceHardwareHelper.EXTRA_FIND_MY_PHONE, false) == true) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].setFindMyPhoneActiveFromService(true)
            }
        }
        if (intent?.getBooleanExtra(DeviceHardwareHelper.EXTRA_TAKE_PHOTO, false) == true) {
            intent.removeExtra(DeviceHardwareHelper.EXTRA_TAKE_PHOTO)
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].startPhotoCaptureFromIntent()
            }
        }
        if (intent?.getBooleanExtra(DeviceHardwareHelper.EXTRA_OPEN_PHONE_COOLER, false) == true) {
            intent.removeExtra(DeviceHardwareHelper.EXTRA_OPEN_PHONE_COOLER)
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].navigateTo(AppScreen.PHONE_COOLER)
            }
        }
        if (intent?.getBooleanExtra(AutoCareService.EXTRA_OPEN_AUTO_CARE, false) == true) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].navigateTo(AppScreen.AUTO_CARE)
            }
        }
        if (intent != null && (intent.hasExtra(AutoCareService.EXTRA_AUTO_CARE_STAGE) || intent.hasExtra(AutoCareService.EXTRA_BREAK_LOCK_UNTIL_MS))) {
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java].onAutoCareStateFromService(
                    continuousMinutes = intent.getIntExtra(AutoCareService.EXTRA_CONTINUOUS_MINUTES, 0),
                    stage = intent.getIntExtra(AutoCareService.EXTRA_AUTO_CARE_STAGE, 0),
                    title = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_TITLE).orEmpty(),
                    message = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_MESSAGE).orEmpty(),
                    personaLabel = intent.getStringExtra(AutoCareService.EXTRA_AUTO_CARE_PERSONA).orEmpty(),
                    isNightTrigger = intent.getBooleanExtra(AutoCareService.EXTRA_AUTO_CARE_IS_NIGHT, false),
                    breakLockUntilMs = intent.getLongExtra(AutoCareService.EXTRA_BREAK_LOCK_UNTIL_MS, 0L)
                )
            }
        }
        val remTitle = intent?.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TITLE).orEmpty()
        if (remTitle.isNotBlank()) {
            val remId = intent?.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_ID).orEmpty()
            val remTime = intent?.getStringExtra(ZoyaReminderReceiver.EXTRA_REMINDER_TIME).orEmpty()
            runCatching {
                ViewModelProvider(this)[ZoyaViewModel::class.java]
                    .onReminderIntent(remId, remTitle, remTime, fromReceiverBroadcast = false)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                reminderUiReceiver,
                IntentFilter(ZoyaReminderReceiver.ACTION_REMINDER_FIRED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                intruderUiReceiver,
                IntentFilter(TouchGuardService.ACTION_INTRUDER_CAPTURED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                findPhoneUiReceiver,
                IntentFilter(ZoyaVoiceService.ACTION_FIND_MY_PHONE_STATE),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatching {
            val batFilter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(BatteryAnnouncerService.ACTION_BATTERY_UI_UPDATE)
                addAction(BatteryAnnouncerService.ACTION_BATTERY_ANNOUNCEMENT)
                addAction(BatteryAnnouncerService.ACTION_TARGETS_CLEARED)
            }
            ContextCompat.registerReceiver(this, batteryUiReceiver, batFilter, ContextCompat.RECEIVER_EXPORTED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                autoCareUiReceiver,
                IntentFilter(AutoCareService.ACTION_AUTO_CARE_UI_UPDATE),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatching {
            val hwFilter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(this, hardwareStateReceiver, hwFilter, ContextCompat.RECEIVER_EXPORTED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                realCallUiReceiver,
                IntentFilter(ZoyaCallReceiver.ACTION_REAL_INCOMING_CALL),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatching {
            ViewModelProvider(this)[ZoyaViewModel::class.java].onAppForeground(this)
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            val vm = ViewModelProvider(this)[ZoyaViewModel::class.java]
            vm.refreshPermissions()
            vm.onAppForeground(this)
        }
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(reminderUiReceiver) }
        runCatching { unregisterReceiver(intruderUiReceiver) }
        runCatching { unregisterReceiver(findPhoneUiReceiver) }
        runCatching { unregisterReceiver(batteryUiReceiver) }
        runCatching { unregisterReceiver(autoCareUiReceiver) }
        runCatching { unregisterReceiver(hardwareStateReceiver) }
        runCatching { unregisterReceiver(realCallUiReceiver) }
        // Do NOT stop listening or ZoyaVoiceService here: notify service app moved to background
        // so it keeps wake-word recognition alive and shows the draggable floating bubble overlay.
        runCatching {
            ViewModelProvider(this)[ZoyaViewModel::class.java].onAppBackground()
        }
    }

    fun missingActionPermissions(): List<String> {
        return buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    fun requestWhatsAppPermissions() {
        val runtimeNeeded = listOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.SEND_SMS
        ).filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (runtimeNeeded.isNotEmpty()) {
            pendingWhatsAppAccessibilityPrompt = true
            actionPermissionLauncher.launch(runtimeNeeded.toTypedArray())
        } else if (!actionHelper.isAccessibilityServiceReady()) {
            openAccessibilitySettings()
        }
    }

    fun hasMissingActionPermissions(): Boolean = missingActionPermissions().isNotEmpty()

    fun hasMissingStartupPermissions(): Boolean {
        return missingActionPermissions().isNotEmpty() ||
            !Settings.canDrawOverlays(this) ||
            !actionHelper.isIgnoringBatteryOptimizations()
    }

    fun requestMissingActionPermissions(): Boolean {
        val needed = missingActionPermissions()
        return if (needed.isNotEmpty()) {
            actionPermissionLauncher.launch(needed.toTypedArray())
            true
        } else {
            false
        }
    }

    fun requestOverlayPermissionIfNeeded(): Boolean {
        if (Settings.canDrawOverlays(this)) return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            overlayPermissionLauncher.launch(intent)
            true
        }.getOrDefault(false)
    }

    fun startAllStartupPermissionsFlow() {
        val launchedRuntime = requestMissingActionPermissions()
        if (!launchedRuntime) {
            if (!requestOverlayPermissionIfNeeded()) {
                requestBatteryOptimizationExemptionIfNeeded()
            }
        }
    }

    fun requestBatteryOptimizationExemptionIfNeeded() {
        runCatching {
            if (batteryPromptShownThisSession) return
            if (!actionHelper.isIgnoringBatteryOptimizations()) {
                batteryPromptShownThisSession = true
                actionHelper.requestIgnoreBatteryOptimizations(this)
            }
        }.onFailure { t ->
            ZoyaCrashHandler.recordError(
                context = applicationContext,
                sourceTag = "MainActivity.requestBatteryOptimizationExemptionIfNeeded",
                throwable = t,
                showToastMessage = "Battery optimization dialog unavailable"
            )
        }
    }

    fun openExternalApp(appName: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.openApp(appName, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.openExternalApp", t, showToastMessage = "Unable to open $appName")
        com.example.system.ActionExecutionResult(false, "Unable to open $appName")
    }

    fun callByNameOrNumber(target: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.callContact(target, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.callByNameOrNumber", t, showToastMessage = "Call failed: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "Call failed")
    }

    fun sendWhatsAppToContact(recipient: String, message: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.sendWhatsApp(recipient, message, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.sendWhatsAppToContact", t, showToastMessage = "WhatsApp error: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "WhatsApp error")
    }

    fun playYouTubeSearch(query: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.openYouTubeSearch(query, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.playYouTubeSearch", t, showToastMessage = "YouTube error: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "YouTube error")
    }

    fun playMusicApp(query: String = ""): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.openMusicPlayer(query, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.playMusicApp", t, showToastMessage = "Music error: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "Music error")
    }

    fun searchOnGoogle(query: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.openGoogleSearch(query, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.searchOnGoogle", t, showToastMessage = "Search error: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "Search error")
    }

    fun setTorchState(enabled: Boolean): Boolean = runCatching {
        actionHelper.setTorch(enabled)
    }.getOrDefault(false)

    fun setDeviceAlarm(timeText: String, title: String): com.example.system.ActionExecutionResult = runCatching {
        actionHelper.setAlarmClock(timeText, title, this)
    }.getOrElse { t ->
        ZoyaCrashHandler.recordError(applicationContext, "MainActivity.setDeviceAlarm", t, showToastMessage = "Alarm error: ${t.localizedMessage ?: "Error"}")
        com.example.system.ActionExecutionResult(false, "Alarm error")
    }

    fun openAccessibilitySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { t ->
            ZoyaCrashHandler.recordError(applicationContext, "MainActivity.openAccessibilitySettings", t, showToastMessage = "Unable to open Accessibility Settings")
        }
    }

    fun openNotificationAccessSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { t ->
            ZoyaCrashHandler.recordError(applicationContext, "MainActivity.openNotificationAccessSettings", t, showToastMessage = "Unable to open Notification Settings")
        }
    }

    fun openAlarmClockScreen() {
        runCatching {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { t ->
            ZoyaCrashHandler.recordError(applicationContext, "MainActivity.openAlarmClockScreen", t, showToastMessage = "Unable to open Clock")
        }
    }

    fun openBrowserUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { t ->
            ZoyaCrashHandler.recordError(applicationContext, "MainActivity.openBrowserUrl", t, showToastMessage = "Unable to open link")
        }
    }
}

@Composable
fun ZoyaApp(viewModel: ZoyaViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rawTheme = ZoyaCatalogs.getTheme(state.selectedThemeId)
    val isDarkMode = state.hardwareState.darkMode
    val theme = resolveEffectiveTheme(rawTheme, isDarkMode)
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val hostActivity = LocalContext.current as? MainActivity
    var showStartupPermPrompt by remember { mutableStateOf(hostActivity?.hasMissingStartupPermissions() == true) }
    var showMiuiBackgroundPrompt by remember {
        mutableStateOf(
            hostActivity != null &&
                hostActivity.hasMissingStartupPermissions().not() &&
                viewModel.hardware.isXiaomiMiuiDevice() &&
                !viewModel.hardware.hasSeenMiuiBackgroundSetupPrompt()
        )
    }

    LaunchedEffect(isDarkMode) {
        val style = if (isDarkMode) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        hostActivity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    LaunchedEffect(showStartupPermPrompt) {
        if (showStartupPermPrompt) {
            viewModel.speakText("Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi")
        }
    }

    LaunchedEffect(
        state.findMyPhoneActive,
        state.touchGuardAlarmActive,
        state.autoCareWarningStage,
        state.autoCareBreakLockUntilMs
    ) {
        val active = state.findMyPhoneActive ||
            state.touchGuardAlarmActive ||
            state.autoCareWarningStage > 0 ||
            state.autoCareBreakLockUntilMs > System.currentTimeMillis()
        val win = hostActivity?.window ?: return@LaunchedEffect
        if (active) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                hostActivity.setShowWhenLocked(true)
                hostActivity.setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                win.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(enabled = drawerState.isOpen || state.currentScreen != AppScreen.HOME || state.findMyPhoneActive || state.touchGuardAlarmActive || state.incomingCallActive || state.activeReminderAlert != null || state.photoCaptureActive || state.autoCareWarningStage > 0 || state.autoCareBreakLockUntilMs > System.currentTimeMillis()) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else if (state.photoCaptureActive) {
            viewModel.closePhotoCapture()
        } else {
            viewModel.navigateBack()
        }
    }

    CompositionLocalProvider(LocalZoyaDarkMode provides isDarkMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = state.currentScreen == AppScreen.HOME && !state.isPhoneLocked && !state.touchGuardAlarmActive,
                drawerContent = {
                    ZoyaDrawerContent(
                        state = state,
                        theme = theme,
                        onNavigate = { viewModel.navigateTo(it) },
                        onToggleWakeWord = { viewModel.toggleWakeWord() },
                        onCloseDrawer = { scope.launch { drawerState.close() } }
                    )
                }
            ) {
                ZoyaAtmosphereBackground(theme = theme, isDarkMode = isDarkMode) {
                    AnimatedContent(
                        targetState = state.currentScreen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "zoyaScreen"
                    ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> ZoyaHomeScreen(
                            state = state,
                            theme = theme,
                            viewModel = viewModel,
                            onOpenDrawer = { scope.launch { drawerState.open() } }
                        )
                        AppScreen.LIVE_TALK -> GeminiLiveTalkScreen(state, theme, viewModel)
                        AppScreen.CHAT_HISTORY -> ChatHistoryScreen(state, theme, viewModel)
                        AppScreen.WHITEBOARD -> WhiteboardScreen(state, theme, viewModel)
                        AppScreen.LIVE_CAMERA -> LiveCameraScreen(state, theme, viewModel)
                        AppScreen.SETTINGS -> SettingsScreen(state, theme, viewModel)
                        AppScreen.PERMISSIONS -> PermissionsScreen(state, theme, viewModel)
                        AppScreen.PERSONA_MOOD -> PersonaMoodScreen(state, theme, viewModel)
                        AppScreen.THEMES -> ThemesScreen(state, theme, viewModel)
                        AppScreen.AVATAR_3D -> Avatar3DScreen(state, theme, viewModel)
                        AppScreen.EDGE_LIGHTING -> EdgeLightingStudioScreen(state, theme, viewModel)
                        AppScreen.TOUCH_GUARD -> TouchGuardScreen(state, theme, viewModel)
                        AppScreen.CALL_ASSISTANT -> CallAssistantScreen(state, theme, viewModel)
                        AppScreen.GOOD_MORNING -> GoodMorningScreen(state, theme, viewModel)
                        AppScreen.MEMORY -> MemoryScreen(state, theme, viewModel)
                        AppScreen.VOICE_LOCK -> VoiceLockScreen(state, theme, viewModel)
                        AppScreen.REMINDERS -> RemindersScreen(state, theme, viewModel)
                        AppScreen.AUTO_REPLY -> AutoReplyScreen(state, theme, viewModel)
                        AppScreen.MESSAGE_ANNOUNCER -> MessageAnnouncerScreen(state, theme, viewModel)
                        AppScreen.BATTERY_ANNOUNCER -> BatteryAnnouncerScreen(state, theme, viewModel)
                        AppScreen.PHONE_COOLER -> PhoneCoolerScreen(state, theme, viewModel)
                        AppScreen.VOICE_SPEED_OVERLAY -> VoiceSpeedOverlayScreen(state, theme, viewModel)
                        AppScreen.GEMINI_MODELS -> GeminiModelsScreen(state, theme, viewModel)
                        AppScreen.DEVICE_CONTROLS -> DeviceControlsScreen(state, theme, viewModel)
                        AppScreen.AUTO_CARE -> AutoCareScreen(state, theme, viewModel)
                        AppScreen.SCREEN_SCANNER -> ScreenScannerScreen(state, theme, viewModel)
                        AppScreen.TOUCH_CONTROL -> TouchControlScreen(state, theme, viewModel)
                        AppScreen.CREATOR_LINKS -> CreatorLinksScreen(state, theme, viewModel)
                    }
                }

                // Live Edge Lighting around outer screen
                if (state.edgeLightingEnabled && state.currentScreen != AppScreen.EDGE_LIGHTING) {
                    EdgeLightingOverlay(
                        enabled = true,
                        style = state.edgeStyle,
                        colorHex = state.edgeColorHex,
                        speed = state.edgeSpeed,
                        thickness = state.edgeThickness
                    )
                }

                // Draggable Floating Zoya Orb Overlay (in-app fallback if system overlay isn't active yet)
                val context = LocalContext.current
                val systemOrbActive = FloatingOrbService.isOrbServiceRunning && Settings.canDrawOverlays(context)
                if (state.floatingOrbOverlay && !systemOrbActive) {
                    FloatingOrbBubble(
                        avatar = avatar,
                        theme = theme,
                        isMicOn = state.alwaysListeningEnabled || state.wakeWordEnabled,
                        isSpeaking = state.isSpeaking,
                        isListening = state.isListening || state.alwaysListeningEnabled || state.wakeWordEnabled || state.conversationModeActive,
                        orb3DEnabled = false,
                        lastReply = state.lastLiveReply,
                        onTap = { viewModel.onOrbTapped(hostActivity) },
                        onSendMessage = { msg -> viewModel.sendMessage(msg, hostActivity, speakReply = true) },
                        onToggleMic = { viewModel.setSiriModeEnabled(!(state.alwaysListeningEnabled || state.wakeWordEnabled)) },
                        onCloseOrb = { viewModel.setFloatingOrbOverlay(false) }
                    )
                }

                // Bottom Voice Action Overlay Banner (auto-hides 2.5s after reply finishes with smooth slide-down)
                var displayedBanner by remember { mutableStateOf<VoiceOverlayBanner?>(null) }
                LaunchedEffect(state.voiceBanner) {
                    if (state.voiceBanner != null) {
                        displayedBanner = state.voiceBanner
                    }
                }
                AnimatedVisibility(
                    visible = state.voiceBanner?.visible == true,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(durationMillis = 240)
                    ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(durationMillis = 260)
                    ) + fadeOut(animationSpec = tween(durationMillis = 220)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                ) {
                    displayedBanner?.let { activeBanner ->
                        ZoyaVoiceOverlayBanner(
                            banner = activeBanner,
                            avatar = avatar,
                            theme = theme,
                            isSpeaking = state.isSpeaking,
                            onDismiss = { viewModel.dismissVoiceBanner() }
                        )
                    }
                }

                // In-App Vidmate Downloaded Mini Player
                state.miniPlayerTrack?.let { activeTrack ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    ) {
                        ZoyaMiniPlayerBar(
                            track = activeTrack,
                            isPlaying = state.miniPlayerPlaying,
                            trackIndex = state.miniPlayerIndex,
                            totalTracks = state.miniPlayerPlaylist.size,
                            theme = theme,
                            onTogglePlayPause = { viewModel.toggleMiniPlayerPlayPause() },
                            onNext = { viewModel.nextMiniPlayerTrack() },
                            onPrev = { viewModel.prevMiniPlayerTrack() },
                            onClose = { viewModel.closeMiniPlayer() }
                        )
                    }
                }
            }
        }

        // In-App YouTube Search & Player Modal
        state.youtubePlayerQuery?.let { ytQuery ->
            ZoyaYouTubePlayerModal(
                query = ytQuery,
                mode = state.youtubePlayerMode,
                queue = state.youtubeQueue,
                activeIndex = state.youtubeQueueIndex,
                theme = theme,
                onPrev = { viewModel.prevYouTubeQueueItem() },
                onNext = { viewModel.nextYouTubeQueueItem() },
                onSelectQueueItem = { idx -> viewModel.selectYouTubeQueueItem(idx) },
                onOpenExternal = { hostActivity?.playYouTubeSearch(ytQuery) },
                onClose = { viewModel.closeYouTubePlayer() }
            )
        }

        // In-App Camera Photo Capture Overlay (3... 2... 1... Click!)
        if (state.photoCaptureActive) {
            ZoyaPhotoCaptureOverlay(
                theme = theme,
                lastCapturedPhotoUri = state.lastCapturedPhotoUri,
                onCapturedBytes = { bytes -> viewModel.onPhotoCapturedBytes(bytes) },
                onOpenGallery = { viewModel.openCapturedPhotoInGallery() },
                onClose = { viewModel.closePhotoCapture() }
            )
        }

        // Play Store App Download Tracker Modal (Feature 9C)
        state.playStoreDownloadApp?.let { psApp ->
            ZoyaPlayStoreDownloadModal(
                appName = psApp,
                packageName = state.playStoreDownloadPackage,
                progress = state.playStoreDownloadProgress,
                statusText = state.playStoreDownloadStatus,
                watchActive = state.playStoreWatchActive,
                completed = state.playStoreDownloadCompleted,
                theme = theme,
                onToggleWatch = { viewModel.togglePlayStoreWatch() },
                onOpenPlayStore = { viewModel.openPlayStoreDownloadExternally() },
                onOpenApp = { viewModel.openDownloadedPlayStoreApp() },
                onClose = { viewModel.closePlayStoreDownloadModal() }
            )
        }

        // Full-Screen Overlays
        if (state.sosEmergencyActive) {
            ZoyaSosEmergencyModal(
                recipientName = state.sosRecipientName,
                locationText = state.sosLocationText,
                mapUrl = state.sosMapUrl,
                smsSent = state.sosSmsSent,
                whatsappSent = state.sosWhatsappSent,
                theme = theme,
                onClose = { viewModel.dismissSosEmergencyModal() }
            )
        }
        if (state.isPhoneLocked) {
            PhoneLockOverlay(state = state, theme = theme, viewModel = viewModel)
        }
        if (state.incomingCallActive) {
            IncomingCallOverlay(
                callerName = state.incomingCallerName,
                callerNumber = state.incomingCallerNumber,
                onAccept = { viewModel.acceptIncomingCall() },
                onReject = { viewModel.dismissIncomingCall() }
            )
        }
        if (state.touchGuardAlarmActive) {
            TouchGuardAlarmOverlay(onDisarm = { viewModel.dismissTouchGuardAlarm() })
        }
        if (state.findMyPhoneActive) {
            FindMyPhoneOverlay(onStop = { viewModel.stopFindMyPhone(speakReply = true) })
        }
        state.activeReminderAlert?.let { activeRem ->
            ReminderRingOverlay(
                reminder = activeRem,
                assistantName = state.assistantName,
                theme = theme,
                onDismiss = { viewModel.dismissActiveReminder() },
                onSnooze = { viewModel.snoozeActiveReminder(5) }
            )
        }
        if (state.autoCareWarningStage > 0) {
            AutoCareWarningOverlay(
                state = state,
                theme = theme,
                onBreak = { viewModel.onAutoCareTakeBreak() },
                onContinue = { viewModel.onAutoCareContinue() }
            )
        }
        if (state.autoCareBreakLockUntilMs > System.currentTimeMillis()) {
            AutoCareBreakLockOverlay(
                lockUntilMs = state.autoCareBreakLockUntilMs,
                theme = theme,
                onBreakFinished = { viewModel.dismissAutoCareBreakLock() },
                onEmergencyUnlock = { viewModel.dismissAutoCareBreakLock() }
            )
        }
        if (showStartupPermPrompt) {
            AlertDialog(
                onDismissRequest = { showStartupPermPrompt = false },
                containerColor = theme.surface,
                title = {
                    Text(
                        text = "Babu, Permission de do na ❤️",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Mic, Camera, Floating Bubble (Display over other apps) aur Battery Optimization Ignore ek saath allow kar do — fir me iPhone Siri jaisi har jagah kaam karungi!",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showStartupPermPrompt = false
                            hostActivity?.startAllStartupPermissionsFlow()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                    ) {
                        Text("Haan, Allow Karo", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartupPermPrompt = false }) {
                        Text("Baad Mein", color = Color.White.copy(alpha = 0.72f))
                    }
                }
            )
        }
        if (showMiuiBackgroundPrompt && !showStartupPermPrompt && !state.isPhoneLocked && !state.touchGuardAlarmActive && !state.findMyPhoneActive && !state.incomingCallActive) {
            AlertDialog(
                onDismissRequest = {
                    viewModel.hardware.markMiuiBackgroundSetupPromptShown()
                    showMiuiBackgroundPrompt = false
                },
                containerColor = theme.surface,
                title = {
                    Text(
                        text = "Xiaomi / MIUI Background Setup",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "YouTube ya WhatsApp kholne par Zoya band na ho iske liye MIUI Autostart ON aur Battery Saver 'No restrictions' par set karein:",
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 13.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.hardware.markMiuiBackgroundSetupPromptShown()
                                    viewModel.hardware.openMiuiAutostartSettings(hostActivity)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Autostart", color = Color.White, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.hardware.markMiuiBackgroundSetupPromptShown()
                                    viewModel.hardware.openMiuiBatterySaverSettings(hostActivity)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("No Battery Limit", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.hardware.markMiuiBackgroundSetupPromptShown()
                            showMiuiBackgroundPrompt = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                    ) {
                        Text("Samajh Gaya", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.hardware.markMiuiBackgroundSetupPromptShown()
                            showMiuiBackgroundPrompt = false
                        }
                    ) {
                        Text("Baad Mein", color = Color.White.copy(alpha = 0.72f))
                    }
                }
            )
        }
    }
    }
}
