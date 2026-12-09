package com.example.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

enum class AppScreen {
    HOME,
    LIVE_TALK,
    CHAT_HISTORY,
    WHITEBOARD,
    LIVE_CAMERA,
    SETTINGS,
    PERMISSIONS,
    PERSONA_MOOD,
    THEMES,
    AVATAR_3D,
    EDGE_LIGHTING,
    TOUCH_GUARD,
    CALL_ASSISTANT,
    GOOD_MORNING,
    MEMORY,
    VOICE_LOCK,
    REMINDERS,
    AUTO_REPLY,
    MESSAGE_ANNOUNCER,
    BATTERY_ANNOUNCER,
    PHONE_COOLER,
    VOICE_SPEED_OVERLAY,
    GEMINI_MODELS,
    DEVICE_CONTROLS,
    AUTO_CARE,
    SCREEN_SCANNER,
    TOUCH_CONTROL,
    CREATOR_LINKS
}

enum class TalkLanguage(val label: String, val nativeLabel: String, val localeTag: String) {
    URDU("Urdu", "اردو", "ur-PK"),
    HINDI("Hindi", "Hindi", "hi-IN"),
    ENGLISH("English", "English", "en-US")
}

enum class EdgeStyle(val label: String) {
    NEON("Neon"),
    RAINBOW("Rainbow"),
    PULSE("Pulse"),
    AURORA("Aurora"),
    EMBER("Ember")
}

data class ZoyaTheme(
    val id: String,
    val name: String,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceBorder: Color,
    val accent: Color,
    val accentSecondary: Color,
    val glow: Color
)

data class ZoyaAvatar(
    val id: String,
    val name: String,
    val tagline: String,
    @DrawableRes val drawableRes: Int,
    val ringColor: Color
)

data class ZoyaMood(
    val id: String,
    val name: String,
    val emoji: String,
    val systemBehavior: String,
    val sampleGreeting: String
)

data class PermissionSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val manifestPermissions: List<String> = emptyList(),
    val specialKind: String? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long,
    val moodName: String = "Bestie",
    val actionBadge: String? = null
)

data class MemoryFact(
    val id: String,
    val fact: String,
    val createdAt: Long
)

data class ReminderItem(
    val id: String,
    val title: String,
    val timeText: String,
    val enabled: Boolean = true,
    val triggerAtMillis: Long = 0L
)

data class IntruderLog(
    val id: String,
    val timestamp: Long,
    val detail: String,
    val gForce: Float,
    val photoPath: String = "",
    val galleryUri: String = "",
    val triggerSource: String = "Motion"
)

data class AutoReplyRule(
    val appName: String,
    val enabled: Boolean,
    val template: String
)

data class LocalMediaTrack(
    val id: String,
    val title: String,
    val pathOrUri: String,
    val isVideo: Boolean = false
)

data class BatteryAppDrainItem(
    val id: String,
    val name: String,
    val packageName: String,
    val drainPercent: Int,
    val usageText: String,
    val category: String
)

data class CoolerAppItem(
    val id: String,
    val name: String,
    val packageName: String,
    val ramMb: Int,
    val tempImpactC: Float,
    val reason: String,
    val selected: Boolean = true
)

data class DeviceHardwareState(
    val wifiEnabled: Boolean = true,
    val bluetoothEnabled: Boolean = false,
    val torchEnabled: Boolean = false,
    val soundOn: Boolean = true,
    val darkMode: Boolean = true,
    val autoRotate: Boolean = false,
    val brightness: Float = 0.72f
)

data class VoiceOverlayBanner(
    val userCommand: String,
    val zoyaReply: String,
    val visible: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class GeminiVoiceOption(
    val id: String,
    val label: String,
    val description: String
)

data class InstalledTtsVoiceInfo(
    val name: String,
    val label: String,
    val localeTag: String,
    val isOffline: Boolean,
    val isFemaleLikely: Boolean,
    val qualityScore: Int
)

data class TtsReadinessStatus(
    val ttsReady: Boolean = false,
    val engineLabel: String = "Android Built-in TTS",
    val hindiSupported: Boolean = false,
    val hindiOfflineAvailable: Boolean = false,
    val activeVoiceName: String = "",
    val activeVoiceLabel: String = "Auto (Best Soft Indian Female)",
    val voices: List<InstalledTtsVoiceInfo> = emptyList(),
    val systemSpeechRate: Float = 1.0f,
    val systemSpeechPitch: Float = 1.0f,
    val systemEnginePkg: String = ""
)

enum class ApiKeyStatus {
    UNSET,
    CHECKING,
    WORKING,
    INVALID
}

data class ZoyaUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val userName: String = "Suraj Boss",
    val assistantName: String = "Zoya",
    val selectedThemeId: String = "obsidian_ember",
    val selectedAvatarId: String = "zoya_classic",
    val selectedMoodId: String = "bestie",
    val selectedLanguage: TalkLanguage = TalkLanguage.HINDI,
    val wakeWordEnabled: Boolean = true,
    val alwaysListeningEnabled: Boolean = true,
    val conversationModeActive: Boolean = false,
    val conversationSecondsLeft: Int = 0,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val fastMode: Boolean = true,
    val selectedModel: String = "free-local-brain",
    val backendBaseUrl: String = "",
    val apiKeyStatus: ApiKeyStatus = ApiKeyStatus.WORKING,
    val apiKeyStatusMessage: String = "Preview Cute Voice Ready • Cloud TTS + Google Hindi India Female Best Quality",
    val cuteVoiceEnabled: Boolean = true,
    val systemVoiceHindiEnabled: Boolean = false,
    val naturalPauseEnabled: Boolean = true,
    val geminiTtsEnabled: Boolean = true,
    val geminiVoiceName: String = "Achernar",
    val preferredTtsVoiceName: String = "",
    val ttsReadiness: TtsReadinessStatus = TtsReadinessStatus(),
    val voicePersonality: String = "Soft and Gentle",
    val voiceTone: String = "Sweet, warm, calm and friendly",
    val voiceTestStatus: String = "",
    val speechRate: Float = 0.90f,
    val speechPitch: Float = 1.08f,
    val orb3DEnabled: Boolean = true,
    val floatingOrbOverlay: Boolean = true,
    val edgeLightingEnabled: Boolean = true,
    val edgeStyle: EdgeStyle = EdgeStyle.NEON,
    val edgeColorHex: Long = 0xFFA855F7,
    val edgeSpeed: Float = 0.75f,
    val edgeThickness: Float = 0.65f,
    val touchGuardArmed: Boolean = false,
    val touchGuardAlarmActive: Boolean = false,
    val findMyPhoneActive: Boolean = false,
    val selectedIntruderLogId: String? = null,
    val callAssistantEnabled: Boolean = true,
    val callAutoAnswerSpeaker: Boolean = false,
    val incomingCallActive: Boolean = false,
    val incomingCallerName: String = "Ammi",
    val incomingCallerNumber: String = "+92 300 4829104",
    val goodMorningEnabled: Boolean = true,
    val messageAnnouncerEnabled: Boolean = true,
    val batteryVoiceEnabled: Boolean = true,
    val batteryTargetLevels: List<Int> = emptyList(),
    val batteryLevel: Int = 60,
    val isCharging: Boolean = false,
    val batteryBackupText: String = "1 ghanta 36 minute chalegi",
    val batteryTempC: Float = 32.8f,
    val batteryHealthLabel: String = "Good",
    val batteryDrainingApps: List<BatteryAppDrainItem> = emptyList(),
    val usageAccessGranted: Boolean = false,
    val coolerApps: List<CoolerAppItem> = emptyList(),
    val coolerCooledRecently: Boolean = false,
    val coolerIsScanning: Boolean = false,
    val autoCareEnabled: Boolean = true,
    val autoCareReminderEnabled: Boolean = true,
    val autoCareNight11PmEnabled: Boolean = true,
    val autoCareScreenAutoOffEnabled: Boolean = true,
    val autoCareThresholdMinutes: Int = 45,
    val autoCareContinuousMinutes: Int = 0,
    val autoCareWarningStage: Int = 0,
    val autoCareWarningTitle: String = "",
    val autoCareWarningMessage: String = "",
    val autoCareWarningPersonaName: String = "",
    val autoCareIsNightTrigger: Boolean = false,
    val autoCareBreakLockUntilMs: Long = 0L,
    val voiceLockEnabled: Boolean = false,
    val isPhoneLocked: Boolean = false,
    val voiceLockPin: String = "4747",
    val voiceLockSecretWord: String = "Khul ja Zoya",
    val chatMessages: List<ChatMessage> = emptyList(),
    val memories: List<MemoryFact> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val intruderLogs: List<IntruderLog> = emptyList(),
    val autoReplyRules: List<AutoReplyRule> = emptyList(),
    val permissionGrantedMap: Map<String, Boolean> = emptyMap(),
    val hardwareState: DeviceHardwareState = DeviceHardwareState(),
    val voiceBanner: VoiceOverlayBanner? = null,
    val activeReminderAlert: ReminderItem? = null,
    val lastBriefingText: String = "",
    val lastLiveTranscript: String = "",
    val lastLiveReply: String = "",
    val apiErrorBanner: String? = null,
    val miniPlayerTrack: LocalMediaTrack? = null,
    val miniPlayerPlaylist: List<LocalMediaTrack> = emptyList(),
    val miniPlayerIndex: Int = 0,
    val miniPlayerPlaying: Boolean = false,
    val youtubePlayerQuery: String? = null,
    val youtubePlayerMode: String = "music",
    val youtubeQueue: List<String> = emptyList(),
    val youtubeQueueIndex: Int = 0,
    val photoCaptureActive: Boolean = false,
    val lastCapturedPhotoUri: String? = null,
    val pendingCallConfirmNumber: String? = null,
    val awaitingDialNumber: Boolean = false,
    val pendingVidmateOnlineQuery: String? = null,
    val screenPermissionEnabled: Boolean = false,
    val lastScreenScanSummary: String = "",
    val lastScreenshotUri: String? = null,
    val downloadWatchActive: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val downloadFileName: String = "",
    val downloadActive: Boolean = false,
    val playStoreDownloadApp: String? = null,
    val playStoreDownloadPackage: String? = null,
    val playStoreDownloadProgress: Int = 0,
    val playStoreDownloadStatus: String = "",
    val playStoreWatchActive: Boolean = false,
    val playStoreDownloadCompleted: Boolean = false,
    val pendingOpenDownloadedApp: String? = null,
    val isHiddenMode: Boolean = false,
    val sosEmergencyActive: Boolean = false,
    val sosRecipientName: String = "Ammi",
    val sosLocationText: String = "",
    val sosMapUrl: String = "",
    val sosSmsSent: Boolean = false,
    val sosWhatsappSent: Boolean = false,
    val voiceUnderstoodFlash: Boolean = false,
    val offlineModeDemo: Boolean = false,
    val isDeviceOnline: Boolean = true,
    val lockedApps: List<String> = emptyList(),
    val touchControlEnabled: Boolean = false,
    val touchPointerVisible: Boolean = false,
    val touchPendingTapLabel: String? = null
)
