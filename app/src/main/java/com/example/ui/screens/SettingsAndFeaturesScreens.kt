package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaActionSound
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.ApiKeyStatus
import com.example.data.AppScreen
import com.example.data.EdgeStyle
import com.example.data.IntruderLog
import com.example.data.LocalMediaTrack
import com.example.data.PermissionSpec
import com.example.data.ReminderItem
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import com.example.data.ZoyaTheme
import com.example.data.ZoyaUiState
import com.example.system.AutoCarePersonaHelper
import com.example.system.ZoyaAccessibilityService
import com.example.system.ZoyaNotificationService
import com.example.ui.ZoyaViewModel
import com.example.ui.components.EdgeLightingOverlay
import com.example.ui.components.ZoyaCardSurface
import com.example.ui.components.ZoyaIconBadge
import com.example.ui.components.ZoyaSubScreenTopBar
import com.example.ui.components.ZoyaToggleRow
import com.example.ui.components.ZoyaWaveformStrip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SettingsMenuEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val target: AppScreen
)

@Composable
fun SettingsScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val allowedCount = state.permissionGrantedMap.values.count { it }
    val activeMood = ZoyaCatalogs.getMood(state.selectedMoodId)
    val memKb = (state.memories.sumOf { it.fact.length } + 400) / 30 + 10
    var historyClearedDone by remember { mutableStateOf(false) }
    var moodCardExpanded by remember { mutableStateOf(false) }
    var selectedQuickMood by remember { mutableStateOf<String?>(null) }
    var moodCardReply by remember { mutableStateOf<String?>(null) }
    val settingsContext = LocalContext.current
    val settingsActivity = settingsContext as? android.app.Activity

    val items = listOf(
        SettingsMenuEntry("Voice se Unlock / Lock", "PIN/pattern, secret word", Icons.Rounded.Lock, AppScreen.VOICE_LOCK),
        SettingsMenuEntry("Call Assistant (v5.0)", "Real call naam + utha lo / kaat do", Icons.Rounded.Call, AppScreen.CALL_ASSISTANT),
        SettingsMenuEntry("Reminders (v4.7)", "\"8 baje yaad dilana\" (${state.reminders.size})", Icons.Rounded.Alarm, AppScreen.REMINDERS),
        SettingsMenuEntry("Good Morning Briefing", "roz subah Zoya ki awaaz", Icons.Rounded.WbSunny, AppScreen.GOOD_MORNING),
        SettingsMenuEntry(
            "Awaaz, Speed & Overlay",
            "${if (state.geminiTtsEnabled) "Preview Wali Voice (Cloud + Google Best)" else state.ttsReadiness.activeVoiceLabel} • ${String.format(Locale.US, "%.2fx", state.speechRate)} • Pitch ${String.format(Locale.US, "%.2f", state.speechPitch)}",
            Icons.Rounded.GraphicEq,
            AppScreen.VOICE_SPEED_OVERLAY
        ),
        SettingsMenuEntry("Persona & Mood", "27 moods • Active: ${activeMood.name}", Icons.Rounded.Favorite, AppScreen.PERSONA_MOOD),
        SettingsMenuEntry("Themes (UI)", "32 themes • ${theme.name}", Icons.Rounded.Palette, AppScreen.THEMES),
        SettingsMenuEntry("Avatar, 3D & Overlays", "6 avatars, 3D, overlays", Icons.Rounded.Face, AppScreen.AVATAR_3D),
        SettingsMenuEntry("Edge Lighting Studio", "5 styles • ${state.edgeStyle.label}", Icons.Rounded.AutoAwesome, AppScreen.EDGE_LIGHTING),
        SettingsMenuEntry("Message Announcer", "Zoya message padhti hai", Icons.Rounded.NotificationsActive, AppScreen.MESSAGE_ANNOUNCER),
        SettingsMenuEntry(
            "Battery Doctor & Announcer",
            "${state.batteryLevel}% • ${state.batteryBackupText}",
            Icons.Rounded.BatteryChargingFull,
            AppScreen.BATTERY_ANNOUNCER
        ),
        SettingsMenuEntry(
            "Phone Cooler",
            "Faltu background apps band karein • ${String.format(Locale.US, "%.1f°C", state.batteryTempC)}",
            Icons.Rounded.AcUnit,
            AppScreen.PHONE_COOLER
        ),
        SettingsMenuEntry(
            "Screen Scanner & Download",
            "${if (state.screenPermissionEnabled) "Permission ON" else "Permission OFF"} • Scan, Screenshot & Tracker",
            Icons.Rounded.Visibility,
            AppScreen.SCREEN_SCANNER
        ),
        SettingsMenuEntry(
            "Zoya Touch Control",
            "${if (state.touchControlEnabled && state.permissionGrantedMap["accessibility"] == true) "ON ✓" else "OFF"} • Voice se Tap, Pointer & Type",
            Icons.Rounded.TouchApp,
            AppScreen.TOUCH_CONTROL
        ),
        SettingsMenuEntry(
            "Auto Care Mission",
            "${if (state.autoCareEnabled) "ON" else "OFF"} • ${state.autoCareThresholdMinutes}m break + Night 11PM",
            Icons.Rounded.HealthAndSafety,
            AppScreen.AUTO_CARE
        ),
        SettingsMenuEntry("Touch Guard (anti-theft)", "phone chhuye to alarm", Icons.Rounded.Shield, AppScreen.TOUCH_GUARD),
        SettingsMenuEntry("Auto Reply", "WhatsApp, Telegram, Instagram, SMS", Icons.AutoMirrored.Rounded.Message, AppScreen.AUTO_REPLY),
        SettingsMenuEntry("Whiteboard", "Drawing + AI drawing", Icons.Rounded.Brush, AppScreen.WHITEBOARD),
        SettingsMenuEntry("Permissions", "$allowedCount/${ZoyaCatalogs.permissions.size} allowed", Icons.Rounded.Security, AppScreen.PERMISSIONS),
        SettingsMenuEntry(
            "Gemini AI & models",
            "${state.selectedModel} • Free Offline + Zero Billing",
            Icons.Rounded.Tune,
            AppScreen.GEMINI_MODELS
        ),
        SettingsMenuEntry("Memory", "$memKb KB / 20 MB", Icons.Rounded.Memory, AppScreen.MEMORY),
        SettingsMenuEntry("Creator Links & License", "Suraj Boss • YouTube, IG, WA", Icons.Rounded.VerifiedUser, AppScreen.CREATOR_LINKS)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Settings",
            subtitle = "Zoya - Banayi Suraj Ne",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val isDark = state.hardwareState.darkMode
                val isOfflineOn = state.offlineModeDemo || !state.isDeviceOnline
                ZoyaCardSurface(theme = theme, highlighted = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Zoya Settings",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )

                        // 0. Preview Wali Voice (Gemini/Cloud TTS + Google Hindi India Female Best Quality)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.RecordVoiceOver, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Preview Wali Voice (Cute Awaaz)",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Cloud TTS + Google Hindi India Female Best Quality • ${String.format(Locale.US, "%.2fx", state.speechRate)} • Pitch ${String.format(Locale.US, "%.2f", state.speechPitch)}",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = state.cuteVoiceEnabled && state.geminiTtsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) viewModel.activatePreviewCuteVoice(speakSample = true)
                                    else viewModel.setCuteVoiceEnabled(false)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF10B981)
                                )
                            )
                        }

                        Button(
                            onClick = { viewModel.activatePreviewCuteVoice(speakSample = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Preview Wali Voice Lagao ✨",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // 1. Offline Google Best Quality Fallback Status (Kadak System TTS permanently disabled)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .clickable { viewModel.navigateTo(AppScreen.VOICE_SPEED_OVERLAY) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.GraphicEq, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google TTS Best Quality (Auto Backup)",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${state.ttsReadiness.activeVoiceLabel} • Kadak System TTS OFF ✓",
                                    color = Color.White.copy(alpha = 0.62f),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // 2. Language: Hindi / English
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.Language, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Language", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Hindi / English", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    TalkLanguage.HINDI to "Hindi",
                                    TalkLanguage.ENGLISH to "English"
                                ).forEach { (langVal, langLabel) ->
                                    val selected = state.selectedLanguage == langVal
                                    Surface(
                                        color = if (selected) theme.accent else Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { viewModel.selectLanguage(langVal) }
                                    ) {
                                        Text(
                                            text = langLabel,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Always Listening: ON / OFF
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.Mic, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Always Listening: ${if (state.alwaysListeningEnabled) "ON" else "OFF"}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Hands-free voice capture",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = state.alwaysListeningEnabled,
                                onCheckedChange = { viewModel.toggleAlwaysListening(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF10B981)
                                )
                            )
                        }

                        // 3b. iPhone Siri Mode (Hey Siri ON): Beep + Silent Listen across all apps
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.RecordVoiceOver, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "iPhone Siri Mode (Hey Siri ${if (state.wakeWordEnabled) "ON" else "OFF"})",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "\"Hey Siri\" bolte hi Beep baje aur silent sune, har app pe ready rahe",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = state.wakeWordEnabled,
                                onCheckedChange = { viewModel.setSiriModeEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = theme.accent
                                )
                            )
                        }

                        // 4. Theme: Dark / Light
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.DarkMode, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Theme", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Dark / Light", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(true to "Dark", false to "Light").forEach { (darkVal, label) ->
                                    val selected = isDark == darkVal
                                    Surface(
                                        color = if (selected) theme.accent else Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.clickable { viewModel.setDarkMode(darkVal, speakFeedback = false) }
                                    ) {
                                        Text(
                                            text = label,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Offline Mode: ON / OFF
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.WifiOff, theme = theme)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Mode: ${if (isOfflineOn) "ON" else "OFF"}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Net na ho tab bhi Zoya full kaam kare",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = state.offlineModeDemo,
                                onCheckedChange = { viewModel.setOfflineModeDemo(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFFFF9800)
                                )
                            )
                        }

                        // 6. History Clear: Saari History Mitao
                        Button(
                            onClick = {
                                viewModel.clearChatHistory(speakFeedback = true)
                                historyClearedDone = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (historyClearedDone) "Saari History Mitao ✓" else "Saari History Mitao",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // 7. About: Zoya - Banayi Suraj Ne
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("About", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = "Zoya - Banayi Suraj Ne",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            item {
                ZoyaCardSurface(theme = theme, highlighted = moodCardExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { moodCardExpanded = !moodCardExpanded }
                        ) {
                            ZoyaIconBadge(icon = Icons.Rounded.Favorite, theme = theme)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mood - Kaisa Lag Raha Hai?",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (moodCardExpanded) "Apna mood chuno Boss, Zoya saath hai ❤️" else "Click karo: Udaas / Gussa / Neend / Bore",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Toggle Mood Card",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = moodCardExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val rowOne = listOf(
                                    Triple("udaas", "😔 Udaas", Color(0xFFEC4899)),
                                    Triple("gussa", "😤 Gussa", Color(0xFFF97316))
                                )
                                val rowTwo = listOf(
                                    Triple("neend", "😴 Neend", Color(0xFF6366F1)),
                                    Triple("bore", "🥱 Bore", Color(0xFF10B981))
                                )
                                listOf(rowOne, rowTwo).forEach { pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        pair.forEach { (key, label, tint) ->
                                            val isSelected = selectedQuickMood == key
                                            Surface(
                                                color = if (isSelected) tint else tint.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, if (isSelected) tint else tint.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        selectedQuickMood = key
                                                        moodCardReply = viewModel.triggerMoodSupport(key, settingsActivity)
                                                    }
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        color = Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                moodCardReply?.let { reply ->
                                    Surface(
                                        color = Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Zoya: $reply",
                                            color = Color.White.copy(alpha = 0.94f),
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                val a11yGranted = state.permissionGrantedMap["accessibility"] == true
                val ready = state.screenPermissionEnabled && a11yGranted
                ZoyaCardSurface(
                    theme = theme,
                    highlighted = !ready
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(
                                icon = if (ready) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                theme = theme
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Screen Dekhne Ki Permission",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        ready -> "ON hai • Zoya aapki screen dekh, padh aur screenshot le sakti hai"
                                        state.screenPermissionEnabled && !a11yGranted -> "Accessibility Service me Zoya ko ON karein"
                                        else -> "OFF hai • Screen scan aur screenshot ke liye permission ON karein"
                                    },
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    viewModel.setScreenPermissionEnabled(
                                        enabled = !state.screenPermissionEnabled,
                                        openAccessibilityIfNeeded = true
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (ready) Color(0xFF10B981) else theme.accent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (ready) "Screen Permission ON Hai ✓" else "Screen Dekhne Ki Permission ON Karo",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (state.screenPermissionEnabled && !a11yGranted) {
                                Button(
                                    onClick = { viewModel.hardware.openSpecialPermissionSettings("accessibility") },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceBorder),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Accessibility", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            items(items) { entry ->
                ZoyaCardSurface(theme = theme, onClick = { viewModel.navigateTo(entry.target) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaIconBadge(icon = entry.icon, theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.subtitle,
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var lastTappedPermId by remember { mutableStateOf<String?>(null) }
    var pendingConfirmSpec by remember { mutableStateOf<PermissionSpec?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.refreshPermissions()
        val anyDenied = results.values.any { !it }
        if (anyDenied) {
            if (lastTappedPermId == "notifications") {
                viewModel.hardware.openSpecialPermissionSettings("notifications_settings")
            } else {
                viewModel.hardware.openSpecialPermissionSettings("app_info")
            }
        }
    }

    fun executePermissionGrant(spec: PermissionSpec) {
        lastTappedPermId = spec.id
        if (spec.id == "screen_scanner") {
            viewModel.setScreenPermissionEnabled(
                enabled = !state.screenPermissionEnabled,
                openAccessibilityIfNeeded = true
            )
        } else if (spec.id == "touch_control") {
            viewModel.setTouchControlEnabled(
                enabled = !state.touchControlEnabled,
                openAccessibilityIfNeeded = true
            )
        } else if (spec.id == "notifications" && state.permissionGrantedMap[spec.id] == true) {
            viewModel.hardware.openSpecialPermissionSettings("notifications_settings")
        } else if (spec.manifestPermissions.isNotEmpty()) {
            launcher.launch(spec.manifestPermissions.toTypedArray())
        } else if (spec.id == "notifications") {
            viewModel.hardware.openSpecialPermissionSettings("notifications_settings")
        } else if (spec.specialKind != null) {
            viewModel.hardware.openSpecialPermissionSettings(spec.specialKind)
        }
    }

    val allowedCount = ZoyaCatalogs.permissions.count { state.permissionGrantedMap[it.id] == true }
    val allOk = allowedCount == ZoyaCatalogs.permissions.size
    val needsRestrictedHint =
        state.permissionGrantedMap["notification_access"] != true ||
            state.permissionGrantedMap["accessibility"] != true

    fun iconForPerm(id: String): ImageVector = when (id) {
        "mic" -> Icons.Rounded.Mic
        "notifications" -> Icons.Rounded.Notifications
        "contacts_call_sms" -> Icons.Rounded.Contacts
        "camera" -> Icons.Rounded.CameraAlt
        "bluetooth" -> Icons.Rounded.Bluetooth
        "accessibility" -> Icons.Rounded.SettingsApplications
        "touch_control" -> Icons.Rounded.TouchApp
        "notification_access" -> Icons.Rounded.NotificationsActive
        "overlay" -> Icons.Rounded.Layers
        "battery" -> Icons.Rounded.BatteryChargingFull
        "alarms" -> Icons.Rounded.Alarm
        "full_screen_alarm" -> Icons.Rounded.Warning
        "media_storage" -> Icons.Rounded.LibraryMusic
        "usage_stats" -> Icons.Rounded.BatteryChargingFull
        "screen_scanner" -> Icons.Rounded.Visibility
        else -> Icons.Rounded.WbSunny
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Permissions",
            subtitle = "v5.0 • by Suraj Boss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val totalPerms = ZoyaCatalogs.permissions.size
                Surface(
                    color = if (allOk) Color(0xFF0E3A26).copy(alpha = 0.85f) else theme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (allOk) Color(0xFF10B981).copy(alpha = 0.55f) else theme.accent.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (allOk) "$totalPerms/$totalPerms allowed • sab theek" else "Boss, Permission de do? ($allowedCount/$totalPerms allowed)",
                        color = if (allOk) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                }
            }

            if (needsRestrictedHint) {
                item {
                    ZoyaCardSurface(
                        theme = theme,
                        onClick = { viewModel.hardware.openSpecialPermissionSettings("app_info") }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Android 13/14+ Notification Access Restricted?",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Agar toggle band/disabled dikhe to yahan tap karke App Info kholen → upar ⋮ menu → 'Allow restricted settings' dabaye.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }

            if (viewModel.hardware.isXiaomiMiuiDevice()) {
                item {
                    ZoyaCardSurface(theme = theme) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Xiaomi / MIUI Background Protection",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "YouTube / WhatsApp ke upar Zoya lagatar sunti rahe iske liye Autostart ON, Battery 'No restrictions', aur Background pop-up Allow rakhein.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Surface(
                                    color = theme.accent,
                                    shape = CircleShape,
                                    modifier = Modifier.clickable {
                                        viewModel.hardware.openMiuiAutostartSettings()
                                    }
                                ) {
                                    Text(
                                        text = "Open MIUI Autostart",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    color = Color(0xFF1E293B),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable {
                                        viewModel.hardware.openMiuiBatterySaverSettings()
                                    }
                                ) {
                                    Text(
                                        text = "Battery: No Restrictions",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    color = Color(0xFF1E293B),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable {
                                        viewModel.hardware.openMiuiPopupOverlaySettings()
                                    }
                                ) {
                                    Text(
                                        text = "Background Pop-up",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(ZoyaCatalogs.permissions) { spec ->
                val granted = state.permissionGrantedMap[spec.id] == true
                ZoyaCardSurface(
                    theme = theme,
                    highlighted = !granted,
                    onClick = {
                        if (!granted) {
                            pendingConfirmSpec = spec
                            viewModel.speakText("Boss, Permission de do?")
                        } else {
                            executePermissionGrant(spec)
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaIconBadge(icon = iconForPerm(spec.id), theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(spec.subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
                        }
                        if (granted) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Allowed",
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Surface(
                                color = theme.accent,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Allow",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmSpec?.let { spec ->
        AlertDialog(
            onDismissRequest = { pendingConfirmSpec = null },
            containerColor = theme.surface,
            title = {
                Text(
                    text = "Boss, Permission de do?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (spec.id == "touch_control" || spec.id == "accessibility") {
                        "${spec.title}: Isse Zoya aapke bolne par screen pe tap / type kar payegi"
                    } else {
                        "${spec.title}: ${spec.subtitle}"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = spec
                        pendingConfirmSpec = null
                        executePermissionGrant(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                ) {
                    Text("Haan, Allow Karo", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmSpec = null }) {
                    Text("Abhi Nahi", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

@Composable
fun PersonaMoodScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Persona & Mood",
            subtitle = "v4.7 • by Suraj Boss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Text(
            text = "Girlfriend moods • 27",
            color = theme.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(ZoyaCatalogs.moods) { mood ->
                val selected = state.selectedMoodId == mood.id
                Surface(
                    color = if (selected) theme.accent.copy(alpha = 0.25f) else theme.surface.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) theme.accent else theme.surfaceBorder.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.clickable { viewModel.selectMood(mood.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Text(mood.emoji, fontSize = 15.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mood.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemesScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Themes (UI)",
            subtitle = "32 themes • Live preview",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(ZoyaCatalogs.themes) { item ->
                val selected = state.selectedThemeId == item.id
                Surface(
                    color = item.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) item.accent else item.surfaceBorder),
                    modifier = Modifier.clickable { viewModel.selectTheme(item.id) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(item.bgTop, item.accent)))
                            )
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(item.accentSecondary)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = item.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(item.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun Avatar3DScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val activeAvatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Avatar, 3D & Overlays",
            subtitle = "6 avatars • 3D orb • Floating overlay",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Showcase center selected avatar + flanking avatars (matches screenshot 33eeabdc)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = activeAvatar.drawableRes),
                contentDescription = activeAvatar.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(146.dp)
                    .clip(CircleShape)
                    .border(3.dp, theme.accent, CircleShape)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(activeAvatar.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(activeAvatar.tagline, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            ZoyaCatalogs.avatars.forEach { av ->
                val selected = av.id == state.selectedAvatarId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { viewModel.selectAvatar(av.id) }
                ) {
                    Image(
                        painter = painterResource(id = av.drawableRes),
                        contentDescription = av.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (selected) 76.dp else 64.dp)
                            .clip(CircleShape)
                            .border(if (selected) 3.dp else 1.dp, if (selected) theme.accent else Color.White.copy(alpha = 0.25f), CircleShape)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(av.name, color = Color.White, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            ZoyaToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "iPhone Siri Mode (Hey Siri)",
                subtitle = "Beep wake + silent far-field mic over WhatsApp, YouTube & Games",
                checked = state.wakeWordEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setSiriModeEnabled(it) }
            )
            ZoyaToggleRow(
                icon = Icons.Rounded.Layers,
                title = "Riya Floating Overlay",
                subtitle = "Compact floating icon to talk or type without leaving any app",
                checked = state.floatingOrbOverlay,
                theme = theme,
                onCheckedChange = { viewModel.setFloatingOrbOverlay(it) }
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun EdgeLightingStudioScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Edge Lighting Studio",
            subtitle = "Screen ke kinaare chamkein",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Live Lock-Screen Preview Card (matches screenshot bcaaa956)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF0A0606))
            ) {
                EdgeLightingOverlay(
                    enabled = state.edgeLightingEnabled,
                    style = state.edgeStyle,
                    colorHex = state.edgeColorHex,
                    speed = state.edgeSpeed,
                    thickness = state.edgeThickness
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Text("5:30", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light)
                    Surface(
                        color = Color(0xFF1F1616).copy(alpha = 0.9f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF22C55E))
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("WhatsApp • Ali", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Bhai video kab aa rahi hai?", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                            }
                        }
                    }
                    Text(
                        text = "${state.edgeStyle.label} • Edge Lighting Studio",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Edge Lighting Active",
                subtitle = "Glow border around entire app",
                checked = state.edgeLightingEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setEdgeLighting(enabled = it) }
            )

            // 5 Styles selector
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                EdgeStyle.entries.forEach { style ->
                    val selected = state.edgeStyle == style
                    Surface(
                        color = if (selected) theme.accent else theme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.3f) else theme.surfaceBorder),
                        modifier = Modifier.clickable { viewModel.setEdgeLighting(style = style) }
                    ) {
                        Text(
                            text = style.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // 6 Color presets + Speed + Motai sliders (matches bcaaa956)
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaCatalogs.edgeColorPresets.forEach { hex ->
                            val selected = state.edgeColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.setEdgeLighting(colorHex = hex) }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Speed", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.width(64.dp))
                        Slider(
                            value = state.edgeSpeed,
                            onValueChange = { viewModel.setEdgeLighting(speed = it) },
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Motai", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.width(64.dp))
                        Slider(
                            value = state.edgeThickness,
                            onValueChange = { viewModel.setEdgeLighting(thickness = it) },
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDecodedIntruderBitmap(photoPath: String): Bitmap? {
    var bmp by remember(photoPath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photoPath) {
        bmp = if (photoPath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(photoPath)
                    if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)
                }.getOrNull()
            }
        }
    }
    return bmp
}

@Composable
fun TouchGuardScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }
    val hasCameraPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.speakCute("Camera permission mil gayi Boss! Ab main intruder photo khinch sakti hoon.", "hindi")
        }
    }

    val selectedLog = remember(state.selectedIntruderLogId, state.intruderLogs) {
        state.intruderLogs.firstOrNull { it.id == state.selectedIntruderLogId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Touch Guard (anti-theft)",
            subtitle = "\"Mere phone ka dhyan rakhna\" · Silent Front Photo + Gallery",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!hasCameraPermission) {
                item {
                    ZoyaCardSurface(
                        theme = theme,
                        highlighted = true,
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            ZoyaIconBadge(icon = Icons.Rounded.CameraAlt, theme = theme, bgColor = Color(0xFFF59E0B))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Camera Permission Zaroori Hai",
                                    color = Color(0xFFFBBF24),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Boss camera ki permission de do, tabhi photo khinch paungi",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.sp
                                )
                            }
                            TextButton(onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Allow", color = theme.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                ZoyaCardSurface(theme = theme, highlighted = state.touchGuardArmed) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.touchGuardArmed) Color(0xFFEF4444).copy(alpha = 0.22f)
                                    else theme.accent.copy(alpha = 0.18f)
                                )
                                .border(
                                    2.dp,
                                    if (state.touchGuardArmed) Color(0xFFEF4444) else theme.accent,
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (state.touchGuardArmed) Color(0xFFEF4444) else theme.accent,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (state.touchGuardArmed) "TOUCH GUARD ARMED" else "Touch Guard Ready",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Phone hile (Accel > 3.0) ya Screen ON ho toh front camera chupchap photo khinch kar DCIM/Zoya Guard me save karta hai.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (!hasCameraPermission) {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                    viewModel.toggleTouchGuard()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.touchGuardArmed) Color(0xFFEF4444) else theme.accent
                                )
                            ) {
                                Text(if (state.touchGuardArmed) "Disarm Guard" else "Arm Touch Guard", color = Color.White)
                            }
                            Button(
                                onClick = { viewModel.simulateTouchGuardTrigger() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f))
                            ) {
                                Text("Test Siren + Photo", color = Color.White)
                            }
                        }
                    }
                }
            }

            if (state.intruderLogs.isEmpty()) {
                item {
                    Surface(
                        color = Color(0xFF064E3B).copy(alpha = 0.42f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF10B981).copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981).copy(alpha = 0.22f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Phone Safe",
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No Intruder Found - Phone Safe",
                                    color = Color(0xFF6EE7B7),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Aapke jaane ke baad kisi ne aapke phone ko touch nahi kiya.",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    val latest = state.intruderLogs.first()
                    val latestBitmap = rememberDecodedIntruderBitmap(latest.photoPath)
                    Surface(
                        color = Color(0xFF450A0A).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectIntruderLog(latest.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Latest Intruder Alert · Tap photo to zoom",
                                    color = Color(0xFFFECACA),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                                ) {
                                    if (latestBitmap != null) {
                                        Image(
                                            bitmap = latestBitmap.asImageBitmap(),
                                            contentDescription = "Latest Intruder Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.55f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = latest.detail,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Date: ${dateFmt.format(Date(latest.timestamp))} · Time: ${timeFmt.format(Date(latest.timestamp))}",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "Speed: ${String.format(Locale.US, "%.1f", latest.gForce)} m/s² · ${latest.triggerSource}",
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (latest.galleryUri.isNotBlank()) {
                                        Text(
                                            text = "Saved in Gallery: DCIM/Zoya Guard",
                                            color = Color(0xFF6EE7B7),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Intruder Log (${state.intruderLogs.size})",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (state.intruderLogs.isEmpty()) {
                item {
                    ZoyaCardSurface(theme = theme) {
                        Text(
                            text = "Abhi tak koi intruder event record nahi hua.",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(state.intruderLogs, key = { it.id }) { log ->
                    val thumb = rememberDecodedIntruderBitmap(log.photoPath)
                    ZoyaCardSurface(
                        theme = theme,
                        onClick = { viewModel.selectIntruderLog(log.id) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.18f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Intruder thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFEF4444))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.detail, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${dateFmt.format(Date(log.timestamp))} • ${timeFmt.format(Date(log.timestamp))}",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "Speed ${String.format(Locale.US, "%.1f", log.gForce)} m/s² • ${log.triggerSource}" +
                                        if (log.photoPath.isNotBlank()) " • Photo Ready" else "",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { viewModel.deleteIntruderLog(log.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete log", tint = Color.White.copy(alpha = 0.55f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedLog != null) {
        IntruderPhotoDialog(
            log = selectedLog,
            theme = theme,
            dateFmt = dateFmt,
            timeFmt = timeFmt,
            onDismiss = { viewModel.selectIntruderLog(null) },
            onDelete = { viewModel.deleteIntruderLog(selectedLog.id) }
        )
    }
}

@Composable
private fun IntruderPhotoDialog(
    log: IntruderLog,
    theme: ZoyaTheme,
    dateFmt: SimpleDateFormat,
    timeFmt: SimpleDateFormat,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val fullBmp = rememberDecodedIntruderBitmap(log.photoPath)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF140B10),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Intruder Capture Details",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                ) {
                    if (fullBmp != null) {
                        Image(
                            bitmap = fullBmp.asImageBitmap(),
                            contentDescription = "Full Intruder Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Is event ke saath photo file nahi mili.",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(log.detail, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Date: ${dateFmt.format(Date(log.timestamp))} · Time: ${timeFmt.format(Date(log.timestamp))}",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
                Text(
                    text = "Speed: ${String.format(Locale.US, "%.1f", log.gForce)} m/s² · Trigger: ${log.triggerSource}",
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp
                )
                if (log.galleryUri.isNotBlank()) {
                    Text(
                        text = "Gallery Album: DCIM/Zoya Guard",
                        color = Color(0xFF6EE7B7),
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Delete", color = Color(0xFFFCA5A5))
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun TouchGuardAlarmOverlay(
    onDisarm: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF5A0606), Color(0xFF280303), Color(0xFF140101)))
            )
            .padding(24.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFF3B30), modifier = Modifier.size(86.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text("ALARM!", color = Color(0xFFFF3B30), fontSize = 36.sp, fontWeight = FontWeight.Black)
            Text("Siren • Motion Detected • Intruder Logged", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            Spacer(modifier = Modifier.height(34.dp))
            Button(
                onClick = onDisarm,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("STOP SIREN & UNLOCK", color = Color(0xFF5A0606), fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
fun FindMyPhoneOverlay(
    onStop: () -> Unit
) {
    val flashTransition = rememberInfiniteTransition(label = "findPhoneFlash")
    val flashAlpha by flashTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "findPhoneFlashAlpha"
    )
    val pulseScale by flashTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "findPhonePulse"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A0502))
            .clickable(onClick = onStop)
    ) {
        // Flashing radiant background layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFF4D00).copy(alpha = flashAlpha * 0.85f),
                            Color(0xFFFF7A18).copy(alpha = flashAlpha * 0.55f),
                            Color(0xFFB91C1C).copy(alpha = flashAlpha * 0.78f)
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size((108f * pulseScale).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f + flashAlpha * 0.14f))
                    .border(3.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Phone Yaha Hai",
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "BOSS MAI YAHA HU! 📱",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 42.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "🔊 Full Alarm  •  🔦 Flash 5x  •  📳 Vibrate 3x",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(34.dp))

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onStop)
            ) {
                Text(
                    text = "MIL GAYA! TAP TO STOP",
                    color = Color(0xFF9A1B00),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Screen pe kahin bhi tap karein ya bolein \"Mil gaya Zoya\"",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun CallAssistantScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var testName by remember { mutableStateOf("Ammi") }
    val context = LocalContext.current
    val hostActivity = context as? MainActivity
    val callPermGranted = state.permissionGrantedMap["contacts_call_sms"] == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Call Assistant (v5.0)",
            subtitle = "Real Call Naam + Hands-Free Utha lo / Kaat do",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Real Call Permissions Status Card
            ZoyaCardSurface(theme = theme, highlighted = !callPermGranted) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (callPermGranted) "Real Call Permissions Ready ✅" else "Call Permissions Required ⚠️",
                            color = if (callPermGranted) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = "READ_CONTACTS, READ_PHONE_STATE, READ_CALL_LOG, CALL_PHONE, ANSWER_PHONE_CALLS — real incoming call par Zoya naam 2 baar bolegi.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    if (!callPermGranted) {
                        Button(
                            onClick = { hostActivity?.requestCallPermissions() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Call Permissions", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.Call,
                title = "Real Caller Name Announcer",
                subtitle = "Incoming call pe Contact naam / Unknown number 2x bole",
                checked = state.callAssistantEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setCallAssistant(it, state.callAutoAnswerSpeaker) }
            )
            ZoyaToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "Auto-answer + Speaker",
                subtitle = "Hands-free \"Utha lo\" / \"Kaat do\" voice control",
                checked = state.callAutoAnswerSpeaker,
                theme = theme,
                onCheckedChange = { viewModel.setCallAssistant(state.callAssistantEnabled, it) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Real Voice Commands", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("• \"Hey Zoya, Ammi ko call lagao\" → Direct real call", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                    Text("• \"Hey Zoya, 9876543210 pe call karo\" → Confirm karke call", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                    Text("• Call aane par: \"Utha lo\" (Speaker ON) / \"Kaat do\"", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Live Incoming Call Simulator", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = "Incoming call test karein — real call par bhi Zoya naam 2x bolegi",
                        color = Color(0xFF34D399),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = testName,
                        onValueChange = { testName = it },
                        label = { Text("Caller Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.triggerTestIncomingCall(testName.ifBlank { "Ammi" }, "+91 98765 43210") },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Simulate Incoming Call", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { viewModel.triggerTestIncomingCall("Unknown Number", "9876543210") },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Unknown", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingCallOverlay(
    callerName: String,
    callerNumber: String,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A241E), Color(0xFF071512), Color(0xFF040A08))))
            .padding(28.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 36.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Incoming call", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                Spacer(modifier = Modifier.height(28.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2D5E52).copy(alpha = 0.45f))
                        .border(2.dp, Color(0xFF4ADE80).copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Face, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(callerName, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Mobile • $callerNumber", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable(onClick = onReject)
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "Kaat do", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Kaat do", color = Color.White, fontSize = 13.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                            .clickable(onClick = onAccept)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Utha lo", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Utha lo", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun GoodMorningScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var nameInput by remember { mutableStateOf(state.userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Good Morning",
            subtitle = "Roz subah briefing",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Briefing Card matching screenshot 673e687a
            ZoyaCardSurface(theme = theme, highlighted = true) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val nowClock = remember(state.lastBriefingText, state.isSpeaking) {
                        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
                    }
                    Text(nowClock, color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Light)
                    Text("Morning Briefing Preview", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        color = Color(0xFF1A0D0B),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFBBF24))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Good Morning, ${state.userName}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("Active Reminders: ${state.reminders.count { it.enabled }}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = theme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text("Mausam", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                                    Text("24°C, saaf", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                            if (state.lastBriefingText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = theme.accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.lastBriefingText,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            ZoyaWaveformStrip(color = theme.accent, isAnimating = state.isSpeaking, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { viewModel.playGoodMorningBriefing() },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isThinking) "Preparing briefing..." else "Play Good Morning Briefing",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.WbSunny,
                title = "Daily Morning Briefing",
                subtitle = "Roz subah Zoya ki awaaz mein update",
                checked = state.goodMorningEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setGoodMorningEnabled(it) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aapka Naam", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { viewModel.updateUserName(nameInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                        ) {
                            Text("Save", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MemoryScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var newMemory by remember { mutableStateOf("") }
    val kbUsed = (state.memories.sumOf { it.fact.length } + 280) / 25 + 8

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Memory",
            subtitle = "\"Zoya Memory\" file • App band hone ke baad bhi yaad",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ZoyaCardSurface(theme = theme) {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$kbUsed KB / 20 MB", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Zoya ko yaad hai", color = theme.accent, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (kbUsed / 500f).coerceIn(0.05f, 1f) },
                            color = theme.accent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMemory,
                        onValueChange = { newMemory = it },
                        placeholder = { Text("Nayi baat yaad karwayein...", color = Color.White.copy(alpha = 0.45f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newMemory.isNotBlank()) {
                                viewModel.addMemory(newMemory)
                                newMemory = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                    ) {
                        Text("Add", color = Color.White)
                    }
                }
            }

            items(state.memories, key = { it.id }) { mem ->
                ZoyaCardSurface(theme = theme) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZoyaIconBadge(icon = Icons.Rounded.Psychology, theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(mem.fact, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceLockScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var pinInput by remember { mutableStateOf(state.voiceLockPin) }
    var secretInput by remember { mutableStateOf(state.voiceLockSecretWord) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Voice se Unlock / Lock",
            subtitle = "PIN/pattern, secret word",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaToggleRow(
                icon = Icons.Rounded.Lock,
                title = "Voice Lock Enabled",
                subtitle = "Secret word ya PIN se unlock",
                checked = state.voiceLockEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setVoiceLockConfig(it, pinInput, secretInput) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6) pinInput = it },
                        label = { Text("Backup PIN") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        label = { Text("Secret Voice Word") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.setVoiceLockConfig(state.voiceLockEnabled, pinInput, secretInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Config", color = Color.White)
                        }
                        Button(
                            onClick = { viewModel.lockPhoneOverlay() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Lock Now", color = Color.White)
                        }
                    }
                }
            }

            val adminActive = remember(state.isPhoneLocked, state.currentScreen) {
                viewModel.hardware.isDeviceAdminActive()
            }
            ZoyaCardSurface(theme = theme) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZoyaIconBadge(icon = Icons.Rounded.Security, theme = theme)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Device Admin (Real Phone Lock)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            if (adminActive) "Active ✓ — \"Phone Lock Karo\" se real screen lock hogi"
                            else "Activate karein taaki Device Admin se real screen lock ho",
                            color = if (adminActive) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp
                        )
                    }
                    if (!adminActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { viewModel.hardware.requestDeviceAdminActivation(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                        ) {
                            Text("Enable", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneLockOverlay(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var pinEntry by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A090B), Color(0xFF0E0507), Color(0xFF070203))))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 32.dp)
        ) {
            val liveClock = remember {
                java.text.SimpleDateFormat("h:mm", java.util.Locale.getDefault()).format(java.util.Date())
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text(liveClock, color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light)
                Text("Zoya Voice Lock • Say \"${state.voiceLockSecretWord}\"", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedTextField(
                    value = pinEntry,
                    onValueChange = {
                        pinEntry = it
                        wrongPin = false
                        if (it == state.voiceLockPin) {
                            viewModel.tryPinUnlock(it)
                        }
                    },
                    label = { Text("Enter PIN (default ${state.voiceLockPin})") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = theme.accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrongPin) {
                    Text("PIN match nahi hua", color = Color(0xFFEF4444), fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.startVoiceCapture(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Voice Unlock", color = Color.White)
                    }
                    Button(
                        onClick = {
                            if (!viewModel.tryPinUnlock(pinEntry)) wrongPin = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Unlock", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun RemindersScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("1 min") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Reminders (v4.7)",
            subtitle = "\"10 sec / 1 min / 8 baje yaad dilana\"",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ZoyaCardSurface(theme = theme) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Reminder Title") },
                            placeholder = { Text("Paani peena hai", color = Color.White.copy(alpha = 0.45f)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = time,
                                onValueChange = { time = it },
                                label = { Text("Time (10 sec / 1 min / 08:00 PM)") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = theme.accent,
                                    unfocusedBorderColor = theme.surfaceBorder
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (title.isNotBlank()) {
                                        viewModel.addReminder(title, time)
                                        title = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                            ) {
                                Text("Add", color = Color.White)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("10 sec", "1 min", "5 min").forEach { preset ->
                                Surface(
                                    color = if (time == preset) theme.accent.copy(alpha = 0.28f) else theme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (time == preset) theme.accent else theme.surfaceBorder),
                                    modifier = Modifier.clickable { time = preset }
                                ) {
                                    Text(
                                        text = "+$preset",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    viewModel.testReminderRing(title.ifBlank { "Paani peena hai" })
                                }
                            ) {
                                Text("Ring & Speak Now", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(state.reminders, key = { it.id }) { rem ->
                ZoyaCardSurface(theme = theme) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZoyaIconBadge(icon = Icons.Rounded.Alarm, theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rem.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(rem.timeText, color = theme.accent, fontSize = 12.sp)
                        }
                        Switch(
                            checked = rem.enabled,
                            onCheckedChange = { viewModel.toggleReminder(rem.id) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF10B981))
                        )
                        IconButton(onClick = { viewModel.deleteReminder(rem.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color.White.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReminderRingOverlay(
    reminder: ReminderItem,
    assistantName: String,
    theme: ZoyaTheme,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val reminderCopy = remember(reminder.title) {
        com.example.system.ZoyaReminderScheduler.formatNaturalReminder(reminder.title)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xF01C0B0E), Color(0xF50B0507))))
            .padding(24.dp)
    ) {
        Surface(
            color = theme.surface,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.5.dp, theme.accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(theme.accent.copy(alpha = 0.22f))
                        .border(2.dp, theme.accent, CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "$assistantName Reminder",
                    color = theme.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = reminderCopy.alarmTitle,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = reminderCopy.alarmSubtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = reminder.timeText,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onSnooze,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Snooze 5 min", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Band Karo", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AutoReplyScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Auto Reply",
            subtitle = "WhatsApp, Telegram, Instagram, SMS",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(state.autoReplyRules) { rule ->
                var draft by remember(rule.appName) { mutableStateOf(rule.template) }
                ZoyaCardSurface(theme = theme) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZoyaIconBadge(icon = Icons.AutoMirrored.Rounded.Message, theme = theme)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(rule.appName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { viewModel.updateAutoReplyRule(rule.appName, it, draft) },
                                colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF10B981))
                            )
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = {
                                draft = it
                                viewModel.updateAutoReplyRule(rule.appName, rule.enabled, it)
                            },
                            label = { Text("Auto-Reply Template") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MessageAnnouncerScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val context = LocalContext.current
    val listenerEnabled = state.permissionGrantedMap["notification_access"] == true ||
        ZoyaNotificationService.hasNotificationListenerPermission(context)
    var replyDraft by remember { mutableStateOf("Ok Boss, abhi thodi der me aa raha hoon") }
    var lastStatusText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        ZoyaSubScreenTopBar(
            title = "Message Announcer",
            subtitle = "Notification Read + Direct Reply",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaCardSurface(theme = theme, highlighted = listenerEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ZoyaIconBadge(icon = Icons.Rounded.NotificationsActive, theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (listenerEnabled) "Service: CONNECTED" else "Service: NOT CONNECTED",
                                color = if (listenerEnabled) Color(0xFF10B981) else Color(0xFFF59E0B),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "WhatsApp, Telegram, SMS & Instagram listener",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (!listenerEnabled) {
                        TextButton(
                            onClick = { viewModel.hardware.openSpecialPermissionSettings("notification_listener") }
                        ) {
                            Text("Enable", color = theme.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Read Incoming Messages",
                subtitle = "WhatsApp, Telegram, SMS aane par Zoya padh kar sunayegi",
                checked = state.messageAnnouncerEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setMessageAnnouncerEnabled(it) }
            )

            OutlinedTextField(
                value = replyDraft,
                onValueChange = { replyDraft = it },
                label = { Text("Quick Test Reply Text") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = theme.surfaceBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        lastStatusText = viewModel.readRealNotifications()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Notifications Padho", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = {
                        viewModel.testNotificationReply(replyDraft)
                        lastStatusText = viewModel.uiState.value.lastLiveReply
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Test Reply", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (lastStatusText.isNotBlank()) {
                ZoyaCardSurface(theme = theme) {
                    Text(
                        text = lastStatusText,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
fun BatteryAnnouncerScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val pct = state.batteryLevel.coerceIn(0, 100)
    val isCharging = state.isCharging
    val infiniteTransition = rememberInfiniteTransition(label = "batteryWave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isCharging) 1800 else 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val quickChips = listOf(60, 80, 100)
    var sliderTarget by remember { mutableIntStateOf((state.batteryTargetLevels.lastOrNull() ?: 60).coerceIn(20, 100)) }
    LaunchedEffect(state.batteryTargetLevels) {
        val synced = state.batteryTargetLevels.lastOrNull()
        if (synced != null) {
            sliderTarget = synced.coerceIn(20, 100)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
    ) {
        ZoyaSubScreenTopBar(
            title = "Battery Doctor & Announcer",
            subtitle = "Backup time + Top draining apps + Charge alerts",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            LaunchedEffect(Unit) {
                viewModel.refreshBatteryDoctor()
            }
            ZoyaCardSurface(theme = theme, highlighted = isCharging) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(164.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val circlePath = Path().apply {
                                addOval(
                                    androidx.compose.ui.geometry.Rect(
                                        cx - r,
                                        cy - r,
                                        cx + r,
                                        cy + r
                                    )
                                )
                            }
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = r
                            )
                            clipPath(circlePath) {
                                val fillTop = size.height * (1f - (pct / 100f))
                                val waveAmp = if (isCharging) 8.dp.toPx() else 4.dp.toPx()
                                val wavePath = Path().apply {
                                    moveTo(0f, size.height)
                                    lineTo(0f, fillTop)
                                    var x = 0f
                                    while (x <= size.width) {
                                        val angle = (x / size.width) * 2f * Math.PI + wavePhase
                                        val y = fillTop + kotlin.math.sin(angle).toFloat() * waveAmp
                                        lineTo(x, y)
                                        x += 6f
                                    }
                                    lineTo(size.width, size.height)
                                    close()
                                }
                                drawPath(
                                    path = wavePath,
                                    brush = Brush.verticalGradient(
                                        if (pct >= 100) {
                                            listOf(Color(0xFF34D399), Color(0xFF059669))
                                        } else if (isCharging) {
                                            listOf(theme.accent, Color(0xFF10B981))
                                        } else {
                                            listOf(theme.accentSecondary, theme.accent)
                                        }
                                    )
                                )
                            }
                            drawCircle(
                                color = if (isCharging) Color(0xFF10B981) else theme.accent,
                                radius = r - 2.dp.toPx(),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (isCharging) Icons.Rounded.Bolt else Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "${pct}%",
                                color = Color.White,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (isCharging) (if (pct >= 100) "Full Charge" else "Charging...") else "On Battery",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isCharging) {
                            "Har 10% badhne par aur target pe Zoya alert degi"
                        } else {
                            "Estimated backup: ${state.batteryBackupText}"
                        },
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                Text("Kitni Der Chalegi", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, maxLines = 1)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = state.batteryBackupText,
                                    color = Color(0xFF34D399),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            ) {
                                Text("Temp / Health", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, maxLines = 1)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${String.format(Locale.US, "%.1f°C", state.batteryTempC)} • ${state.batteryHealthLabel}",
                                    color = if (state.batteryTempC >= 38f) Color(0xFFFBBF24) else Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Battery Doctor: Top Battery Draining Apps + Phone Cooler CTA
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zyada Battery Kha Rahi Apps",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (state.usageAccessGranted) {
                                    "Real Android UsageStats data"
                                } else {
                                    "Active apps list (real usage ke liye Usage Access Allow karein)"
                                },
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { viewModel.refreshBatteryDoctor() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = theme.accent)
                        }
                    }

                    if (!state.usageAccessGranted) {
                        Button(
                            onClick = { viewModel.openUsageStatsSettings() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Usage Access (Real App Drain)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    state.batteryDrainingApps.forEach { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = app.name,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${app.drainPercent}%",
                                        color = theme.accent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${app.usageText} • ${app.category}",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 10.5.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (app.drainPercent / 60f).coerceIn(0.08f, 1f) },
                                    color = theme.accent,
                                    trackColor = Color.White.copy(alpha = 0.1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.navigateTo(AppScreen.PHONE_COOLER) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Phone Cooler Kholo (Background Apps Band)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "Bol ke batana ON / OFF",
                subtitle = if (state.batteryVoiceEnabled) {
                    "ON: Zoya awaaz + notification dono se batayegi"
                } else {
                    "OFF: Sirf Notification aayega, awaaz nahi"
                },
                checked = state.batteryVoiceEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setBatteryVoiceEnabled(it) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Top row: "Charge Target" left in white bold, selected % right in big orange
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Charge Target",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${sliderTarget}%",
                            color = Color(0xFFFF7A18),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    // Brightness-style horizontal slider: Orange Gradient left + Dark Grey right + White vertical thumb handle
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                    val stepped = ((frac * 80f / 5f).roundToInt() * 5 + 20).coerceIn(20, 100)
                                    sliderTarget = stepped
                                    viewModel.setPrimaryBatteryTarget(stepped, speakConfirmation = true)
                                }
                            }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        viewModel.setPrimaryBatteryTarget(sliderTarget, speakConfirmation = true)
                                    }
                                ) { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val frac = (change.position.x / w).coerceIn(0f, 1f)
                                    val stepped = ((frac * 80f / 5f).roundToInt() * 5 + 20).coerceIn(20, 100)
                                    if (stepped != sliderTarget) {
                                        sliderTarget = stepped
                                        viewModel.setPrimaryBatteryTarget(stepped, speakConfirmation = false)
                                    }
                                }
                            }
                    ) {
                        val fraction = ((sliderTarget - 20) / 80f).coerceIn(0f, 1f)
                        val trackWidthPx = with(density) { maxWidth.toPx() }
                        val thumbWidthPx = with(density) { 6.dp.toPx() }
                        val thumbOffsetPx = ((trackWidthPx - thumbWidthPx) * fraction).roundToInt()

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF2D2D35))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFFF4D00),
                                                Color(0xFFFF7A18),
                                                Color(0xFFFFA53B)
                                            )
                                        )
                                    )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(thumbOffsetPx, 0) }
                                .width(6.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White)
                                .border(0.5.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                        )
                    }

                    // 3 small quick chips in one row: 60%, 80%, 100%
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        quickChips.forEach { chipPct ->
                            val isChipActive = state.batteryTargetLevels.contains(chipPct)
                            Surface(
                                color = if (isChipActive) Color(0xFF10B981) else Color(0xFF22222A),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isChipActive) Color(0xFF34D399) else theme.surfaceBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        sliderTarget = chipPct
                                        viewModel.setPrimaryBatteryTarget(chipPct, speakConfirmation = true)
                                    }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (isChipActive) "${chipPct}% ACTIVE" else "${chipPct}%",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Green active target line
                    if (state.batteryTargetLevels.isNotEmpty()) {
                        val listText = state.batteryTargetLevels.joinToString(", ") { "${it}%" }
                        val spokenTargetText = if (state.batteryTargetLevels.size == 1) {
                            "${state.batteryTargetLevels.first()}%"
                        } else {
                            state.batteryTargetLevels.dropLast(1).joinToString(", ") { "${it}%" } +
                                " aur ${state.batteryTargetLevels.last()}%"
                        }
                        Text(
                            text = "Active Target: $listText - $spokenTargetText hote hi bata dungi",
                            color = Color(0xFF6EE7B7),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Slider drag karein ya 60% / 80% / 100% chip tap karke target set karein",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick Test Alerts",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.simulateBatteryLevel(20, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Plug 20%", color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val next = (pct + 10).coerceAtMost(90)
                                viewModel.simulateBatteryLevel(next, true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+10%", color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { viewModel.simulateBatteryLevel(100, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("100%", color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                        Button(
                            onClick = { viewModel.simulateBatteryLevel(pct, false) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.75f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Unplug", color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneCoolerScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    LaunchedEffect(Unit) {
        viewModel.scanCoolerApps()
    }

    val selectedCount = state.coolerApps.count { it.selected }
    val totalRam = state.coolerApps.filter { it.selected }.sumOf { it.ramMb }
    val temp = state.batteryTempC
    val tempStatus = when {
        state.coolerCooledRecently || temp < 35f -> "Thanda & Safe"
        temp < 38.5f -> "Halka Garam"
        else -> "Garam Ho Raha Hai"
    }
    val tempColor = when {
        state.coolerCooledRecently || temp < 35f -> Color(0xFF38BDF8)
        temp < 38.5f -> Color(0xFFFBBF24)
        else -> Color(0xFFEF4444)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
    ) {
        ZoyaSubScreenTopBar(
            title = "Phone Cooler",
            subtitle = "Faltu background apps band karke thanda karein",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaCardSurface(theme = theme, highlighted = state.coolerCooledRecently) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(tempColor.copy(alpha = 0.16f))
                            .border(2.dp, tempColor, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (state.coolerCooledRecently) Icons.Rounded.AcUnit else Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = tempColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${String.format(Locale.US, "%.1f°C", temp)} • $tempStatus",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (state.coolerCooledRecently) {
                                "Ho gaya Boss, phone thanda kar diya hai"
                            } else {
                                "${state.coolerApps.size} background apps CPU & battery garam kar rahe hain (${totalRam} MB RAM)"
                            },
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Faltu Background Apps (${state.coolerApps.size})",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { viewModel.scanCoolerApps() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan", color = theme.accent, fontSize = 12.sp)
                        }
                    }

                    if (state.coolerIsScanning) {
                        Text(
                            text = "Scanning background apps...",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp
                        )
                    } else if (state.coolerApps.isEmpty()) {
                        Text(
                            text = "Sabhi faltu background apps band ho chuki hain. Phone ekdum cool hai!",
                            color = Color(0xFF6EE7B7),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        state.coolerApps.forEach { app ->
                            Surface(
                                color = Color.White.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (app.selected) theme.accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleCoolerAppSelection(app.id) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Checkbox(
                                        checked = app.selected,
                                        onCheckedChange = { viewModel.toggleCoolerAppSelection(app.id) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = theme.accent,
                                            uncheckedColor = Color.White.copy(alpha = 0.5f)
                                        )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${app.reason} • ${app.ramMb} MB RAM",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = "+${String.format(Locale.US, "%.1f°C", app.tempImpactC)}",
                                        color = Color(0xFFFBBF24),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.coolDownSelectedApps() },
                        enabled = selectedCount > 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            disabledContainerColor = Color.White.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedCount > 0) "Thanda Karo ($selectedCount Apps Band)" else "Phone Cool Hai",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceSpeedOverlayScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.refreshTtsReadiness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val hasOverlayPermission = android.provider.Settings.canDrawOverlays(context) ||
        state.permissionGrantedMap["overlay"] == true

    var rate by remember(state.speechRate) {
        mutableFloatStateOf(state.speechRate.coerceIn(0.60f, 1.50f))
    }
    var pitch by remember(state.speechPitch) {
        mutableFloatStateOf(state.speechPitch.coerceIn(0.75f, 1.50f))
    }

    val firstName = state.userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Suraj" } ?: "Suraj"
    val readiness = state.ttsReadiness

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Awaaz, Speed & Overlay",
            subtitle = "Preview Cloud TTS + Google Hindi India Female Best Quality",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Preview Wali Voice One-Tap Activation Card (Gemini / Cloud TTS + Google Hindi India Female Best Quality)
            ZoyaCardSurface(theme = theme, highlighted = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaIconBadge(icon = Icons.Rounded.AutoAwesome, theme = theme)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview Wali Voice (Same Cute Awaaz)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                            Text(
                                text = "Gemini Cloud TTS (Achernar) + Google Hindi India Female Best Quality • Pitch 1.08 • Speed 0.90x",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (state.geminiTtsEnabled) "Preview ON ✓" else "Google Best ✓",
                                color = Color(0xFF4ADE80),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = "Button dabate hi APK me bhi Preview wali pyaari awaaz chalu hogi. Agar Cloud TTS free me na chale to automatic Google TTS \"Hindi India - Female - Best Quality\" (Pitch 1.08, Speed 0.90x) select hogi — kadak System TTS kabhi nahi lagegi.",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.5.sp
                    )

                    Button(
                        onClick = {
                            rate = ZoyaPreferences.DEFAULT_SPEECH_RATE
                            pitch = ZoyaPreferences.DEFAULT_SPEECH_PITCH
                            viewModel.activatePreviewCuteVoice(speakSample = true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Preview Wali Voice",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Google TTS Best Quality & Offline Hindi Voice Readiness Card
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaIconBadge(icon = Icons.Rounded.RecordVoiceOver, theme = theme)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = readiness.engineLabel,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Active Voice: ${readiness.activeVoiceLabel}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (readiness.hindiOfflineAvailable) Color(0xFF10B981).copy(alpha = 0.22f)
                                    else Color(0xFFF59E0B).copy(alpha = 0.22f)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (readiness.hindiOfflineAvailable) "Offline Ready ✓" else "Install Hindi",
                                color = if (readiness.hindiOfflineAvailable) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = if (readiness.hindiOfflineAvailable) {
                            "Google TTS Hindi (India) Female Best Quality ready hai — bina internet bhi smooth Hindi & Hinglish bolegi."
                        } else {
                            "Best offline quality ke liye niche Voice Data dabakar Google TTS me Hindi (India) download karein."
                        },
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.5.sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.openPhoneTtsSettings() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Google TTS Settings",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { viewModel.openDownloadHindiVoiceData() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                        ) {
                            Text("Voice Data", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { viewModel.refreshTtsReadiness() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.10f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.Favorite,
                title = "Soft & Gentle Indian Female Preset",
                subtitle = "Speed 0.90x • Pitch 1.08 • Sweet, warm & calm",
                checked = state.cuteVoiceEnabled,
                theme = theme,
                onCheckedChange = { enabled ->
                    viewModel.setCuteVoiceEnabled(enabled)
                    if (enabled) {
                        rate = ZoyaPreferences.DEFAULT_SPEECH_RATE
                        pitch = ZoyaPreferences.DEFAULT_SPEECH_PITCH
                    }
                }
            )

            ZoyaToggleRow(
                icon = Icons.Rounded.GraphicEq,
                title = "Natural Pauses & Gentle Expression",
                subtitle = "Warm conversational phrasing in Hindi & Hinglish",
                checked = state.naturalPauseEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setNaturalPauseEnabled(it) }
            )

            // Installed Indian Female Voice Selector (Google TTS)
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Google TTS Indian Female Voice",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    val autoSelected = state.preferredTtsVoiceName.isBlank()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (autoSelected) theme.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f))
                            .border(1.dp, if (autoSelected) theme.accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .clickable { viewModel.selectPreferredTtsVoice("") }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto (Hindi India - Female - Best Quality)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Forces Google TTS highest-quality Hindi India Female voice (never robotic)", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
                        }
                        if (autoSelected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                        }
                    }

                    readiness.voices.take(8).forEach { voiceInfo ->
                        val selected = state.preferredTtsVoiceName == voiceInfo.name
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) theme.accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f))
                                .border(1.dp, if (selected) theme.accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectPreferredTtsVoice(voiceInfo.name) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(voiceInfo.label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                Text(
                                    text = "${voiceInfo.localeTag} • ${if (voiceInfo.isOffline) "Offline Ready" else "Online Voice"}",
                                    color = Color.White.copy(alpha = 0.60f),
                                    fontSize = 11.sp
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (readiness.voices.isEmpty()) {
                        Text(
                            text = "No extra voice packs listed yet — tap Download Hindi Voice above or Refresh.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Speech Rate & Voice Pitch Sliders
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Speech Rate: ${String.format(Locale.US, "%.2fx", rate)}",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                rate = ZoyaPreferences.DEFAULT_SPEECH_RATE
                                pitch = ZoyaPreferences.DEFAULT_SPEECH_PITCH
                                viewModel.setVoiceSettings(rate, pitch)
                            }
                        ) {
                            Text("Reset (0.90x / 1.08)", color = theme.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Slider(
                        value = rate,
                        onValueChange = {
                            rate = it
                            viewModel.setVoiceSettings(rate, pitch)
                        },
                        valueRange = 0.60f..1.50f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent)
                    )
                    Text(
                        text = "Voice Pitch: ${String.format(Locale.US, "%.2f", pitch)} ${if (pitch in 1.04f..1.16f) "(Soft Indian Female)" else ""}",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = pitch,
                        onValueChange = {
                            pitch = it
                            viewModel.setVoiceSettings(rate, pitch)
                        },
                        valueRange = 0.75f..1.50f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent)
                    )
                    Button(
                        onClick = {
                            val sample = if (state.selectedLanguage == com.example.data.TalkLanguage.ENGLISH) {
                                "Hi $firstName, I am Zoya. Take a gentle breath, I am right here beside you."
                            } else {
                                "Hii $firstName Mere Babu, kaise ho aap? Main Zoya hu, ekdum naram aur pyaari awaaz mein aapke saath hu."
                            }
                            viewModel.testZoyaVoice(sample)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Zoya Awaaz (Hindi / Hinglish)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                viewModel.testZoyaVoice(
                                    "Namaste $firstName Babu, aaj ka din kitna pyara hai na? Boliye main kya help karu?",
                                    com.example.data.TalkLanguage.HINDI
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Hinglish", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                viewModel.testZoyaVoice(
                                    "Hello $firstName, tell me anything you need. I am listening softly and calmly.",
                                    com.example.data.TalkLanguage.ENGLISH
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test English (IN)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (state.voiceTestStatus.isNotBlank()) {
                        Text(
                            text = state.voiceTestStatus,
                            color = Color(0xFF93C5FD),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Optional Style / Cloud Voice (Preserved)
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice Personality", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    ZoyaCatalogs.voicePersonalities.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { p ->
                                val active = state.voicePersonality == p
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) theme.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.05f))
                                        .border(1.dp, if (active) theme.accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                        .clickable { viewModel.selectVoicePersonality(p) }
                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    Text(p, color = Color.White, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                                }
                            }
                        }
                    }

                    Text("Speaking Tone", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    ZoyaCatalogs.voiceTones.forEach { t ->
                        val active = state.voiceTone == t
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) theme.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f))
                                .border(1.dp, if (active) theme.accent else Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.selectVoiceTone(t) }
                                .padding(vertical = 8.dp, horizontal = 10.dp)
                        ) {
                            Text(t, color = Color.White, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        }
                    }

                    ZoyaToggleRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Gemini / Cloud TTS (Preview Voice)",
                        subtitle = "ON • Same Preview voice (Achernar) + Google Hindi India Female fallback",
                        checked = state.geminiTtsEnabled,
                        theme = theme,
                        onCheckedChange = { viewModel.setGeminiTtsEnabled(it) }
                    )
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.Layers,
                title = "Riya Floating Overlay",
                subtitle = "Compact floating Zoya icon on top of every app screen",
                checked = state.floatingOrbOverlay,
                theme = theme,
                onCheckedChange = { viewModel.setFloatingOrbOverlay(it) }
            )

            if (state.floatingOrbOverlay && !hasOverlayPermission) {
                ZoyaCardSurface(
                    theme = theme,
                    highlighted = true,
                    onClick = { viewModel.hardware.openSpecialPermissionSettings("overlay") }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Display over other apps zaroori hai",
                                color = Color(0xFFFBBF24),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Boss, Floating Icon ke liye Display over other apps wali permission ON kar do, fir har app pe rahega",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = { viewModel.hardware.openSpecialPermissionSettings("overlay") }
                        ) {
                            Text("Allow", color = theme.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "iPhone Siri Mode (Hey Siri)",
                subtitle = "Wake beep + silent far-field listening across apps & screen off",
                checked = state.wakeWordEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setSiriModeEnabled(it) }
            )
        }
    }
}

@Composable
fun GeminiModelsScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val models = listOf(
        "free-local-brain" to "Zoya Free Local Brain (100% Offline • Zero Billing)",
        "gemini-3.8-flash-lite" to "Gemini 3.8 Flash Lite (New)",
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash Lite (Fast & Sweet)",
        "gemini-3.1-flash-lite" to "Gemini 3.1 Flash Lite (Ultra-Low Latency)",
        "gemini-4-hydrogen" to "Gemini 4 Hydrogen (Fast + Smart)",
        "gemini-4-neon" to "Gemini 4 Neon (Deep Reasoning)"
    )

    var modelMenuExpanded by remember { mutableStateOf(true) }

    val activeModelLabel = models.firstOrNull { it.first == state.selectedModel }?.second
        ?: state.selectedModel

    val (badgeLabel, badgeColor) = when (state.apiKeyStatus) {
        ApiKeyStatus.WORKING -> "Free & Ready" to Color(0xFF4ADE80)
        ApiKeyStatus.CHECKING -> "Checking..." to Color(0xFF60A5FA)
        ApiKeyStatus.INVALID -> "Offline Local Active" to Color(0xFFFBBF24)
        ApiKeyStatus.UNSET -> "Zero Billing" to Color(0xFF4ADE80)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Gemini AI & models",
            subtitle = "Permanently Free Mode • Built-in Indian Female Voice",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ZoyaCardSurface(theme = theme, highlighted = true) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Permanently Free • Zero Billing • No Subscription",
                        color = Color(0xFF4ADE80),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "• Works 100% Offline: Built-in Indian female voice (when Hindi pack installed), wake word, calls, SMS, alarms, reminders, Touch Guard + silent camera, Battery Doctor, Cooler, Touch Control tap/type, Screen Scanner, local music, memory & Hindi/Hinglish chat.\n• Needs Internet: Live weather forecast, YouTube/VidMate online search, Google web search, WhatsApp message delivery, open-world web answers, Cloud Camera Vision, and downloading Android Hindi voice packs.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            // Expandable Model Selector Row + Model List with Green Tick
            ZoyaCardSurface(
                theme = theme,
                highlighted = modelMenuExpanded,
                onClick = { modelMenuExpanded = !modelMenuExpanded }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ZoyaIconBadge(icon = Icons.Rounded.Tune, theme = theme)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Model",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = activeModelLabel,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (modelMenuExpanded) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight
                        },
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                }
            }

            AnimatedVisibility(visible = modelMenuExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    models.forEach { (id, desc) ->
                        val selected = state.selectedModel == id
                        ZoyaCardSurface(
                            theme = theme,
                            highlighted = selected,
                            onClick = {
                                viewModel.selectModel(id)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(id, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(desc, color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = Color(0xFF10B981))
                                }
                            }
                        }
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.Bolt,
                title = "Fast mode",
                subtitle = "Jaldi jawab",
                checked = state.fastMode,
                theme = theme,
                onCheckedChange = { viewModel.setFastMode(it) }
            )

            // Read-only Engine Status (No Secure Zoya Backend UI, No API Key Input in Client UI)
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Engine Status",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Active Model: ${state.selectedModel}",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.5.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = badgeLabel,
                                color = badgeColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = state.apiKeyStatusMessage,
                        color = badgeColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "API keys are never entered in client UI for security; standalone APK uses Free Local Brain + Built-in Android TTS offline, while web/server deployments configure GEMINI_API_KEY via server Secrets.",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun CreatorLinksScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)
    val currentBoss = state.userName.ifBlank { "Suraj Boss" }
    val currentChar = state.assistantName.ifBlank { "Zoya" }
    var bossDraft by remember(currentBoss) { mutableStateOf(currentBoss) }
    var charDraft by remember(currentChar) { mutableStateOf(currentChar) }
    var savedFlag by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZoyaSubScreenTopBar(
            title = "Creator Links",
            subtitle = "v4.7 • by $currentBoss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Spacer(modifier = Modifier.height(16.dp))

        Image(
            painter = painterResource(id = avatar.drawableRes),
            contentDescription = avatar.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .border(2.5.dp, theme.accent, CircleShape)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(currentBoss, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Creator • $currentChar AI v4.7", color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp)

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            CreatorBrandButton("YouTube", Color(0xFFE11D48)) {
                viewModel.hardware.openExternalUrl("https://www.youtube.com")
            }
            CreatorBrandButton("Instagram", Color(0xFFD946EF)) {
                viewModel.hardware.openExternalUrl("https://www.instagram.com")
            }
            CreatorBrandButton("Telegram", Color(0xFF0EA5E9)) {
                viewModel.hardware.openExternalUrl("https://t.me")
            }
            CreatorBrandButton("WhatsApp", Color(0xFF22C55E)) {
                viewModel.hardware.openWhatsAppMessage("Assalamualaikum! Checking out $currentChar AI v4.7")
            }

            Spacer(modifier = Modifier.height(8.dp))
            ZoyaCardSurface(theme = theme, onClick = { viewModel.navigateTo(AppScreen.CHAT_HISTORY) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZoyaIconBadge(icon = Icons.Rounded.VerifiedUser, theme = theme)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("License Active • Pro Edition", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Tap to open Chat History (${state.chatMessages.size} msgs)", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                }
            }

            // Boss & Character Name Settings Card
            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ZoyaIconBadge(icon = Icons.Rounded.Face, theme = theme)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Name Settings", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Boss aur Character ka naam badlein", color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp)
                        }
                        if (savedFlag) {
                            Text("Saved", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    OutlinedTextField(
                        value = bossDraft,
                        onValueChange = {
                            bossDraft = it
                            savedFlag = false
                        },
                        label = { Text("Boss Name (Aapka Naam)", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = charDraft,
                        onValueChange = {
                            charDraft = it
                            savedFlag = false
                        },
                        label = { Text("Character Name (AI Naam)", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val cleanBoss = bossDraft.trim().ifBlank { "Suraj Boss" }
                                val cleanChar = charDraft.trim().ifBlank { "Zoya" }
                                bossDraft = cleanBoss
                                charDraft = cleanChar
                                viewModel.updateNames(cleanBoss, cleanChar)
                                savedFlag = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Names", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                bossDraft = "Suraj Boss"
                                charDraft = "Zoya"
                                viewModel.updateNames("Suraj Boss", "Zoya")
                                savedFlag = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            Text("Reset", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CreatorBrandButton(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 14.dp)
        )
    }
}

@Composable
fun AutoCareScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val context = LocalContext.current
    val activeMood = ZoyaCatalogs.getMood(state.selectedMoodId)
    val previewSpeech = remember(state.selectedMoodId, state.autoCareThresholdMinutes) {
        AutoCarePersonaHelper.getAutoCareSpeech(
            selectedMoodId = state.selectedMoodId,
            thresholdMinutes = state.autoCareThresholdMinutes
        )
    }
    val hasAccessibility = ZoyaAccessibilityService.isServiceConnected || ZoyaAccessibilityService.instance != null
    val hasUsageStats = AutoCarePersonaHelper.hasUsageStatsPermission(context)

    val thresholdLabel = if (state.autoCareThresholdMinutes == 60) "1 Hour Reminder" else "${state.autoCareThresholdMinutes} Min Reminder"
    val progress = (state.autoCareContinuousMinutes.toFloat() / state.autoCareThresholdMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Auto Care Mission",
            subtitle = "Continuous usage guard + Persona talk",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Master Auto Care Hero Card
            Surface(
                color = theme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (state.autoCareEnabled) theme.accent.copy(alpha = 0.78f) else theme.surfaceBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(theme.accentSecondary, theme.accent))
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HealthAndSafety,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.autoCareEnabled) "Auto Care Mission ON" else "Auto Care Mission OFF",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (AutoCarePersonaHelper.isNightCareWindow()) {
                                    "Night Care Window (11 PM+ · 30m limit)"
                                } else {
                                    "Continuous screen-on monitor active"
                                },
                                color = theme.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Switch(
                            checked = state.autoCareEnabled,
                            onCheckedChange = { viewModel.setAutoCareEnabled(it, speakFeedback = true) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = theme.accent,
                                uncheckedThumbColor = Color.White.copy(alpha = 0.75f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.2f),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }

                    // Live Continuous Screen-On Progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Continuous Screen Time",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${state.autoCareContinuousMinutes} min / ${state.autoCareThresholdMinutes} min",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = theme.accent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Time Selector Pills (30 min / 45 min / 1 hour)
            Surface(
                color = theme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, theme.surfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Break Time Limit",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            30 to "30 min",
                            45 to "45 min",
                            60 to "1 hour"
                        ).forEach { (mins, label) ->
                            val selected = state.autoCareThresholdMinutes == mins
                            Surface(
                                color = if (selected) theme.accent else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setAutoCareThresholdMinutes(mins) }
                            ) {
                                Text(
                                    text = label,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3 Required Toggles
            ZoyaToggleRow(
                icon = Icons.Rounded.Timer,
                title = thresholdLabel,
                subtitle = "Lagatar ${state.autoCareThresholdMinutes} min use pe Zoya break bolti hai",
                checked = state.autoCareReminderEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setAutoCareReminderEnabled(it) }
            )

            ZoyaToggleRow(
                icon = Icons.Rounded.NightlightRound,
                title = "Night 11 PM Reminder",
                subtitle = "Raat 11 baje ke baad 30+ min usage pe Night Care alert",
                checked = state.autoCareNight11PmEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setAutoCareNight11PmEnabled(it) }
            )

            ZoyaToggleRow(
                icon = Icons.Rounded.Lock,
                title = "Screen Auto OFF",
                subtitle = "Last warning ke 1 min baad screen lock + 5 min Break Time",
                checked = state.autoCareScreenAutoOffEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setAutoCareScreenAutoOffEnabled(it) }
            )

            // Master Persona Link & Preview Card
            Surface(
                color = theme.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(activeMood.emoji, fontSize = 22.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active Persona: ${activeMood.name}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (state.selectedMoodId == "auto") {
                                    "Auto Mode • Day: Caring/Coach • Night: Sleepy/Desi Ammi (${previewSpeech.effectivePersonaLabel})"
                                } else {
                                    "Master Control: Persona & Mood screen se synced"
                                },
                                color = theme.accent,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "\"${previewSpeech.message}\"",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.speakText(previewSpeech.message) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Speak Style", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel.navigateTo(AppScreen.PERSONA_MOOD) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f)),
                            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Persona Badlein", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // System Permissions Quick Check (Accessibility for Lock Screen + Usage Stats)
            if ((state.autoCareScreenAutoOffEnabled && !hasAccessibility) || !hasUsageStats) {
                Surface(
                    color = Color(0xFF2D160B).copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Background Screen Lock & Stats Setup",
                            color = Color(0xFFFBBF24),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.autoCareScreenAutoOffEnabled && !hasAccessibility) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "System Screen OFF ke liye Accessibility Service ON karein.",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.hardware.openSpecialPermissionSettings("accessibility") }) {
                                    Text("Enable", color = theme.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (!hasUsageStats) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Accurate screen-on history ke liye Usage Access allow karein.",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                ) {
                                    Text("Allow", color = theme.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Escalation Test & Reset Panel
            Surface(
                color = theme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, theme.surfaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Test Auto Care Flow (3 Steps)",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.triggerAutoCareTestWarning(forceNightCare = false) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("1. Break Popup", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel.triggerAutoCareTestWarning(forceNightCare = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Night 11PM", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.triggerAutoCareLastWarning(isTest = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("2. Last Warn", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { viewModel.triggerAutoCareForcedBreakNow() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("3. Break Lock", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(
                        onClick = { viewModel.resetAutoCareTimer() },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset Screen-On Timer", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun AutoCareWarningOverlay(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    onBreak: () -> Unit,
    onContinue: () -> Unit
) {
    val isLastWarning = state.autoCareWarningStage >= 2
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)
    val accentCol = if (isLastWarning) Color(0xFFEF4444) else theme.accent

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(20.dp)
    ) {
        Surface(
            color = theme.bgMid,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(2.dp, accentCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(22.dp)
            ) {
                Image(
                    painter = painterResource(id = avatar.drawableRes),
                    contentDescription = "Zoya",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, accentCol, CircleShape)
                )

                Surface(
                    color = accentCol.copy(alpha = 0.2f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, accentCol.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (isLastWarning) "FINAL WARNING • 1 MIN" else state.autoCareWarningPersonaName.ifBlank { "Zoya Auto Care" },
                        color = if (isLastWarning) Color(0xFFFCA5A5) else theme.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = state.autoCareWarningTitle.ifBlank { "Break Le Lo Boss?" },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = state.autoCareWarningMessage,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onBreak,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "5 Min Break",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    if (!isLastWarning) {
                        Button(
                            onClick = onContinue,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Continue",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AutoCareBreakLockOverlay(
    lockUntilMs: Long,
    theme: ZoyaTheme,
    onBreakFinished: () -> Unit,
    onEmergencyUnlock: () -> Unit
) {
    var remainingSeconds by remember(lockUntilMs) {
        mutableIntStateOf(((lockUntilMs - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L).toInt())
    }

    LaunchedEffect(lockUntilMs) {
        while (true) {
            val remSec = ((lockUntilMs - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L).toInt()
            remainingSeconds = remSec
            if (remSec <= 0) {
                onBreakFinished()
                break
            }
            delay(1000L)
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeDisplay = String.format(Locale.US, "%02d:%02d", mins, secs)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF140705), Color(0xFF090303), Color(0xFF000000))
                )
            )
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(theme.accent.copy(alpha = 0.18f))
                    .border(2.dp, theme.accent, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(42.dp)
                )
            }

            Text(
                text = AutoCarePersonaHelper.BREAK_LOCK_TEXT,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Aankhon ko thoda aaram dein • 5 minute baad unlock ho jayega",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Surface(
                color = theme.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, theme.accent.copy(alpha = 0.65f))
            ) {
                Text(
                    text = timeDisplay,
                    color = theme.accent,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 34.dp, vertical = 14.dp)
                )
            }

            TextButton(onClick = onEmergencyUnlock) {
                Text(
                    text = "Emergency Unlock",
                    color = Color.White.copy(alpha = 0.35f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun ZoyaMiniPlayerBar(
    track: LocalMediaTrack,
    isPlaying: Boolean,
    trackIndex: Int,
    totalTracks: Int,
    theme: ZoyaTheme,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = theme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.2.dp, theme.accent.copy(alpha = 0.7f)),
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(theme.accent, theme.accentSecondary)))
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Vidmate Mini Player • ${trackIndex + 1}/$totalTracks",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(theme.accent)
                    .clickable(onClick = onTogglePlayPause)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ZoyaYouTubePlayerModal(
    query: String,
    mode: String = "music",
    queue: List<String> = emptyList(),
    activeIndex: Int = 0,
    theme: ZoyaTheme,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    onSelectQueueItem: (Int) -> Unit = {},
    onOpenExternal: () -> Unit,
    onClose: () -> Unit
) {
    val searchUrl = remember(query) {
        "https://m.youtube.com/results?search_query=${Uri.encode(query)}"
    }
    val isVideoMode = mode == "video"

    Dialog(onDismissRequest = onClose) {
        Surface(
            color = theme.bgMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, theme.accent.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(540.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(theme.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFFFF3B30),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isVideoMode) "YouTube Video Player" else "YouTube Music Player",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = query,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onOpenExternal) {
                        Text("YouTube App", color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadUrl(searchUrl)
                        }
                    },
                    update = { webView ->
                        if (webView.url != searchUrl) {
                            webView.loadUrl(searchUrl)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                if (queue.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.surface)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                        }
                        TextButton(onClick = { onSelectQueueItem((activeIndex + 1) % queue.size) }) {
                            Text(
                                text = if (isVideoMode) "Agla Video ▶" else "Agla Gaana ▶",
                                color = theme.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ZoyaPhotoCaptureOverlay(
    theme: ZoyaTheme,
    lastCapturedPhotoUri: String?,
    onCapturedBytes: (ByteArray) -> Unit,
    onOpenGallery: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var countdownStep by remember { mutableIntStateOf(3) }
    var showClickBanner by remember { mutableStateOf(false) }
    var flashVisible by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraReady by remember { mutableStateOf(false) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var captureRunKey by remember { mutableIntStateOf(0) }

    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    DisposableEffect(hasPermission, lensFacing) {
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    cameraReady = true
                }.onFailure {
                    captureError = it.message ?: "Camera start nahi ho paya"
                }
            }, executor)
        }
        onDispose {}
    }

    LaunchedEffect(hasPermission, cameraReady, captureRunKey) {
        if (!hasPermission || !cameraReady || capturedBitmap != null) return@LaunchedEffect
        captureError = null
        showClickBanner = false
        countdownStep = 3
        // Give initial TTS "Ok Boss, thik hai Boss, abhi khich deti hu" time to start cleanly
        delay(1700L)
        val sound = runCatching { MediaActionSound() }.getOrNull()
        runCatching { sound?.load(MediaActionSound.SHUTTER_CLICK) }
        countdownStep = 3
        delay(850L)
        countdownStep = 2
        delay(850L)
        countdownStep = 1
        delay(850L)
        countdownStep = 0
        showClickBanner = true
        flashVisible = true
        runCatching { sound?.play(MediaActionSound.SHUTTER_CLICK) }

        val executor = ContextCompat.getMainExecutor(context)
        imageCapture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val buffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                image.close()
                capturedBitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                onCapturedBytes(bytes)
                runCatching { sound?.release() }
            }

            override fun onError(exception: ImageCaptureException) {
                captureError = exception.message ?: "Photo capture failed"
                showClickBanner = false
                flashVisible = false
                runCatching { sound?.release() }
            }
        })
        delay(220L)
        flashVisible = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = theme.accent)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Zoya Smart Camera",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (capturedBitmap != null) "Gallery me save ho gayi ✅" else "3... 2... 1... Click!",
                        color = if (capturedBitmap != null) Color(0xFF4ADE80) else theme.accent,
                        fontSize = 12.sp
                    )
                }
                if (hasPermission && capturedBitmap == null) {
                    IconButton(onClick = {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else CameraSelector.LENS_FACING_BACK
                    }) {
                        Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip", tint = Color.White)
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF10121C))
                    .border(1.4.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !hasPermission -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = theme.accent, modifier = Modifier.size(52.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Photo khichne ke liye Camera permission allow karein",
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                            ) {
                                Text("Allow Camera", color = Color.White)
                            }
                        }
                    }
                    capturedBitmap != null -> {
                        Image(
                            bitmap = capturedBitmap!!.asImageBitmap(),
                            contentDescription = "Captured Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    }
                }

                if (hasPermission && capturedBitmap == null && countdownStep > 0) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        border = BorderStroke(2.dp, theme.accent),
                        modifier = Modifier.size(110.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = countdownStep.toString(),
                                color = Color.White,
                                fontSize = 48.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                if (showClickBanner && capturedBitmap == null) {
                    Surface(
                        color = theme.accent,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Click! 📸",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                        )
                    }
                }

                if (flashVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }

            if (!captureError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = captureError!!, color = Color(0xFFF87171), fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (capturedBitmap != null) {
                Text(
                    text = "Ho gaya Boss, picture khich di hai, Gallery me check kar sakte ho",
                    color = Color.White,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            capturedBitmap = null
                            showClickBanner = false
                            captureRunKey++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retake", color = Color.White)
                    }
                    Button(
                        onClick = onOpenGallery,
                        enabled = !lastCapturedPhotoUri.isNullOrBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", color = Color.White)
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Done", color = Color.White)
                    }
                }
            } else {
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun ScreenScannerScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val a11yGranted = state.permissionGrantedMap["accessibility"] == true
    val permissionReady = state.screenPermissionEnabled && a11yGranted

    LaunchedEffect(Unit) {
        viewModel.refreshPermissions()
        viewModel.refreshDownloadTracker()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Screen Scanner (9B)",
            subtitle = "Real Accessibility Screen Scan, Screenshot & Download Tracker",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ZoyaCardSurface(theme = theme, highlighted = !permissionReady) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ZoyaIconBadge(
                            icon = if (permissionReady) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            theme = theme
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Screen Dekhne Ki Permission",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    permissionReady -> "Active • Zoya har app aur page ko scan kar sakti hai"
                                    state.screenPermissionEnabled && !a11yGranted -> "Accessibility service ON karein taaki screen visible nodes mil sake"
                                    else -> "Permission OFF hai • Screen dekhne ke liye button dabaye"
                                },
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.setScreenPermissionEnabled(
                                enabled = !state.screenPermissionEnabled,
                                openAccessibilityIfNeeded = true
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (permissionReady) Color(0xFF10B981) else theme.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (permissionReady) "Screen Dekhne Ki Permission ON Hai ✓" else "Screen Dekhne Ki Permission ON Karo",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Live Screen Scanner & Screenshot",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.triggerScreenScanFromUi() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Screen Scan", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { viewModel.triggerReadPageTextFromUi() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accentSecondary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Page Padho", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { viewModel.triggerScreenshotFromUi() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Screenshot Lo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (!state.lastScreenshotUri.isNullOrBlank()) {
                            Button(
                                onClick = {
                                    viewModel.hardware.openGalleryForPhoto(state.lastScreenshotUri, null)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gallery", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }

                    if (state.lastScreenScanSummary.isNotBlank()) {
                        Surface(
                            color = theme.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, theme.surfaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.lastScreenScanSummary,
                                color = Color.White,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Download Tracker",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    state.downloadActive -> "${state.downloadFileName.ifBlank { "Active Download" }} • ${state.downloadProgressPercent}%"
                                    state.downloadProgressPercent >= 100 -> "${state.downloadFileName.ifBlank { "Download" }} • 100% Complete"
                                    else -> "DownloadManager aur active screen se track karta hai"
                                },
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { viewModel.refreshDownloadTracker() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (state.downloadProgressPercent.coerceIn(0, 100)) / 100f },
                        color = theme.accent,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )

                    Button(
                        onClick = {
                            if (state.downloadWatchActive) {
                                viewModel.stopDownloadWatch()
                            } else {
                                viewModel.startDownloadWatch()
                                viewModel.speakText("Theek hai Boss, jaise hi Download complete hoga main bata dungi, aap aaram karo")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.downloadWatchActive) Color(0xFF16A34A) else theme.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (state.downloadWatchActive) {
                                "Monitoring ON ✓ Complete hone par bataungi"
                            } else {
                                "Download Complete Ho Jaye To Batana"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ZoyaPlayStoreDownloadModal(
    appName: String,
    packageName: String?,
    progress: Int,
    statusText: String,
    watchActive: Boolean,
    completed: Boolean,
    theme: ZoyaTheme,
    onToggleWatch: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onOpenApp: () -> Unit,
    onClose: () -> Unit
) {
    val pct = progress.coerceIn(0, 100)
    Dialog(onDismissRequest = onClose) {
        Surface(
            color = theme.bgMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, Color(0xFF10B981).copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.2f))
                            .border(1.dp, Color(0xFF10B981).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    ) {
                        Icon(
                            imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Play Store",
                            color = Color(0xFF6EE7B7),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = appName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!packageName.isNullOrBlank()) {
                            Text(
                                text = packageName,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText.ifBlank {
                                if (completed) "$appName Download Complete ✓" else "Downloading $appName..."
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$pct%",
                            color = Color(0xFF34D399),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        color = Color(0xFF10B981),
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (completed) {
                        Button(
                            onClick = onOpenApp,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open $appName", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onToggleWatch,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (watchActive) Color(0xFF047857) else theme.accent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (watchActive) "Hote Hi Bataungi ✓" else "Hote Hi Batana",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = onOpenPlayStore,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Play Store", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun ZoyaSosEmergencyModal(
    recipientName: String,
    locationText: String,
    mapUrl: String,
    smsSent: Boolean,
    whatsappSent: Boolean,
    theme: ZoyaTheme,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF180A0E),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFF87171))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "SOS Emergency • Location Sent",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.75f))
                    }
                }
                Text(
                    "Ho gaya Boss, Location $recipientName ko bhej di hai",
                    color = Color(0xFF6EE7B7),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
                Surface(
                    color = Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text("GPS: $locationText", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(mapUrl, color = Color(0xFF7DD3FC), fontSize = 11.5.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "SMS: ${if (smsSent) "Sent ✓" else "WhatsApp Fallback"} • WhatsApp: ${if (whatsappSent) "Opened ✓" else "Ready"}",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp
                        )
                    }
                }
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TouchControlScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val a11yReady = state.permissionGrantedMap["accessibility"] == true
    val touchReady = state.touchControlEnabled && a11yReady
    var showPermissionExplainDialog by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var testInputText by remember { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.refreshPermissions()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Zoya Touch Control",
            subtitle = "Voice se Screen Tap, Pointer & Type",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ZoyaCardSurface(theme = theme, highlighted = !touchReady) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ZoyaIconBadge(
                            icon = Icons.Rounded.TouchApp,
                            theme = theme
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zoya Touch Control (Accessibility)",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    touchReady -> "ON ✓ • Isse Zoya aapke bolne par screen pe tap / type kar sakti hai"
                                    state.touchControlEnabled && !a11yReady -> "Accessibility Permission OFF hai • Bina permission ke ye feature kaam nahi karega"
                                    else -> "OFF • Isse Zoya aapke bolne par screen pe tap / type kar payegi"
                                },
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (state.touchControlEnabled) {
                                viewModel.setTouchControlEnabled(false, openAccessibilityIfNeeded = false)
                                statusFeedback = "Zoya Touch Control OFF kar diya Boss."
                            } else if (!a11yReady) {
                                showPermissionExplainDialog = true
                            } else {
                                viewModel.setTouchControlEnabled(true, openAccessibilityIfNeeded = false)
                                statusFeedback = "Zoya Touch Control ON ho gaya Boss!"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (touchReady) Color(0xFF10B981) else theme.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                touchReady -> "Zoya Touch Control ON Hai ✓ (Tap to OFF)"
                                state.touchControlEnabled && !a11yReady -> "Accessibility Settings Mein Zoya ON Karo"
                                else -> "Zoya Touch Control ON Karo"
                            },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.touchPendingTapLabel != null) {
                ZoyaCardSurface(theme = theme, highlighted = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Yahan tap kar du Boss? (${state.touchPendingTapLabel})",
                            color = Color(0xFFFBBF24),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    statusFeedback = viewModel.confirmPendingTouchTapFromUi()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Haan, Tap Karo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    statusFeedback = viewModel.cancelPendingTouchTapFromUi()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Nahi, Cancel", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Screen Pointer / Cursor",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = if (state.touchPointerVisible) Color(0xFF10B981).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (state.touchPointerVisible) "Visible" else "Hidden",
                                color = if (state.touchPointerVisible) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            statusFeedback = viewModel.toggleTouchPointerFromUi(!state.touchPointerVisible)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.touchPointerVisible) Color(0xFF475569) else theme.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (state.touchPointerVisible) "Pointer Hatao" else "Screen Pointer Dikhao",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { statusFeedback = viewModel.moveTouchPointerFromUi("up") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("↑ Upar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { statusFeedback = viewModel.moveTouchPointerFromUi("left") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("← Left", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { statusFeedback = viewModel.prepareTouchTapFromUi("") },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text("Tap Kar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { statusFeedback = viewModel.moveTouchPointerFromUi("right") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Right →", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { statusFeedback = viewModel.moveTouchPointerFromUi("down") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("↓ Neeche", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Type, Delete & Navigation Controls",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = testInputText,
                        onValueChange = { testInputText = it },
                        placeholder = {
                            Text("Yahan text likhein (e.g. Suraj ya hello)", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val txt = testInputText.ifBlank { "Suraj" }
                                statusFeedback = viewModel.typeWithTouchControlFromUi(txt)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Type Karo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                statusFeedback = viewModel.clearWithTouchControlFromUi()
                                testInputText = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Saaf / Delete", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { statusFeedback = viewModel.scrollWithTouchControlFromUi(scrollUp = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Upar Scroll", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { statusFeedback = viewModel.scrollWithTouchControlFromUi(scrollUp = false) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Neeche Scroll", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { statusFeedback = viewModel.backWithTouchControlFromUi() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Wapas Ja (Back)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                statusFeedback = viewModel.hardware.goToHomeScreen().reply
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Home Pe Ja", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            statusFeedback?.let { msg ->
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = Color(0xFF6EE7B7),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Voice Commands (Safety: Tap se pehle puchhegi)",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val commands = listOf(
                        "• \"Pointer dikhao\" / \"Thoda upar / neeche / left / right\" / \"Pointer hatao\"",
                        "• \"Yahan tap kar\" / \"Ispe click kar\" / \"Search pe tap kar\"",
                        "• \"Us photo pe tap kar\" / \"Us video pe tap kar\"",
                        "• \"Yahan likh de - Suraj\" / \"Is box me type kar - hello\"",
                        "• \"Ye delete kar de / Saaf kar de\" / \"Bhej de / Send kar de\"",
                        "• \"Upar scroll kar\" / \"Neeche scroll kar\" / \"Wapas ja\" / \"Home pe ja\""
                    )
                    commands.forEach { line ->
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }

    if (showPermissionExplainDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionExplainDialog = false },
            containerColor = theme.surface,
            title = {
                Text(
                    text = "Zoya Touch Control Permission",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Isse Zoya aapke bolne par screen pe tap / type kar payegi. Permission ke bina ye feature kaam nahi karega.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionExplainDialog = false
                        viewModel.setTouchControlEnabled(true, openAccessibilityIfNeeded = true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                ) {
                    Text("Accessibility ON Karo", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionExplainDialog = false }) {
                    Text("Abhi Nahi", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}






