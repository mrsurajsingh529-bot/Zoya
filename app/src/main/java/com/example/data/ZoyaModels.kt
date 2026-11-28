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
    VOICE_SPEED_OVERLAY,
    GEMINI_MODELS,
    DEVICE_CONTROLS,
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
    val enabled: Boolean = true
)

data class IntruderLog(
    val id: String,
    val timestamp: Long,
    val detail: String,
    val gForce: Float
)

data class AutoReplyRule(
    val appName: String,
    val enabled: Boolean,
    val template: String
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
    val visible: Boolean = true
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
    val wakeWordEnabled: Boolean = false,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val fastMode: Boolean = true,
    val selectedModel: String = "gemini-4-hydrogen",
    val geminiApiKey: String = "",
    val apiKeyStatus: ApiKeyStatus = ApiKeyStatus.UNSET,
    val apiKeyStatusMessage: String = "No key to check.",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM",
    val cuteVoiceEnabled: Boolean = true,
    val naturalPauseEnabled: Boolean = true,
    val speechRate: Float = 0.88f,
    val speechPitch: Float = 1.06f,
    val orb3DEnabled: Boolean = true,
    val floatingOrbOverlay: Boolean = false,
    val edgeLightingEnabled: Boolean = true,
    val edgeStyle: EdgeStyle = EdgeStyle.NEON,
    val edgeColorHex: Long = 0xFFA855F7,
    val edgeSpeed: Float = 0.75f,
    val edgeThickness: Float = 0.65f,
    val touchGuardArmed: Boolean = false,
    val touchGuardAlarmActive: Boolean = false,
    val callAssistantEnabled: Boolean = true,
    val callAutoAnswerSpeaker: Boolean = false,
    val incomingCallActive: Boolean = false,
    val incomingCallerName: String = "Ammi",
    val incomingCallerNumber: String = "+92 300 4829104",
    val goodMorningEnabled: Boolean = true,
    val messageAnnouncerEnabled: Boolean = true,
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
    val lastLiveTranscript: String = "",
    val lastLiveReply: String = "",
    val apiErrorBanner: String? = null
)
