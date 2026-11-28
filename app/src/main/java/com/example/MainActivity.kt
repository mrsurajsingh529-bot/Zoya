package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreen
import com.example.data.ZoyaCatalogs
import com.example.ui.ZoyaViewModel
import com.example.ui.components.EdgeLightingOverlay
import com.example.ui.components.FloatingOrbBubble
import com.example.ui.components.ZoyaAtmosphereBackground
import com.example.ui.components.ZoyaVoiceOverlayBanner
import com.example.ui.screens.AutoReplyScreen
import com.example.ui.screens.Avatar3DScreen
import com.example.ui.screens.CallAssistantScreen
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.CreatorLinksScreen
import com.example.ui.screens.DeviceControlsScreen
import com.example.ui.screens.EdgeLightingStudioScreen
import com.example.ui.screens.GeminiLiveTalkScreen
import com.example.ui.screens.GeminiModelsScreen
import com.example.ui.screens.GoodMorningScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.MessageAnnouncerScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.PersonaMoodScreen
import com.example.ui.screens.PhoneLockOverlay
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.TouchGuardAlarmOverlay
import com.example.ui.screens.TouchGuardScreen
import com.example.ui.screens.VoiceLockScreen
import com.example.ui.screens.VoiceSpeedOverlayScreen
import com.example.ui.screens.WhiteboardScreen
import com.example.ui.screens.ZoyaDrawerContent
import com.example.ui.screens.ZoyaHomeScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
}

@Composable
fun ZoyaApp(viewModel: ZoyaViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = ZoyaCatalogs.getTheme(state.selectedThemeId)
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen || state.currentScreen != AppScreen.HOME || state.touchGuardAlarmActive || state.incomingCallActive) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            viewModel.navigateBack()
        }
    }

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
            ZoyaAtmosphereBackground(theme = theme) {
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
                        AppScreen.VOICE_SPEED_OVERLAY -> VoiceSpeedOverlayScreen(state, theme, viewModel)
                        AppScreen.GEMINI_MODELS -> GeminiModelsScreen(state, theme, viewModel)
                        AppScreen.DEVICE_CONTROLS -> DeviceControlsScreen(state, theme, viewModel)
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

                // Draggable Floating Zoya Orb Overlay
                if (state.floatingOrbOverlay) {
                    FloatingOrbBubble(
                        avatar = avatar,
                        theme = theme,
                        onTap = { viewModel.navigateTo(AppScreen.LIVE_TALK) }
                    )
                }

                // Bottom Voice Action Overlay Banner (WhatsApp, Torch, Bluetooth, etc.)
                val banner = state.voiceBanner
                if (banner != null && banner.visible) {
                    ZoyaVoiceOverlayBanner(
                        banner = banner,
                        avatar = avatar,
                        theme = theme,
                        onDismiss = { viewModel.dismissVoiceBanner() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    )
                }
            }
        }

        // Full-Screen Overlays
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
    }
}
