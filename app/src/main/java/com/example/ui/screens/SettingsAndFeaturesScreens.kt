package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ApiKeyStatus
import com.example.data.AppScreen
import com.example.data.EdgeStyle
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaTheme
import com.example.data.ZoyaUiState
import com.example.ui.ZoyaViewModel
import com.example.ui.components.EdgeLightingOverlay
import com.example.ui.components.ZoyaCardSurface
import com.example.ui.components.ZoyaIconBadge
import com.example.ui.components.ZoyaSubScreenTopBar
import com.example.ui.components.ZoyaToggleRow
import com.example.ui.components.ZoyaWaveformStrip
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

    val items = listOf(
        SettingsMenuEntry("Voice se Unlock / Lock", "PIN/pattern, secret word", Icons.Rounded.Lock, AppScreen.VOICE_LOCK),
        SettingsMenuEntry("Call Assistant (v4.7)", "Naam + utha lo / kaat do", Icons.Rounded.Call, AppScreen.CALL_ASSISTANT),
        SettingsMenuEntry("Reminders (v4.7)", "\"8 baje yaad dilana\" (${state.reminders.size})", Icons.Rounded.Alarm, AppScreen.REMINDERS),
        SettingsMenuEntry("Good Morning Briefing", "roz subah Zoya ki awaaz", Icons.Rounded.WbSunny, AppScreen.GOOD_MORNING),
        SettingsMenuEntry("Awaaz, Speed & Overlay", "Voice, fast mode, orb", Icons.Rounded.GraphicEq, AppScreen.VOICE_SPEED_OVERLAY),
        SettingsMenuEntry("Persona & Mood", "27 moods • Active: ${activeMood.name}", Icons.Rounded.Favorite, AppScreen.PERSONA_MOOD),
        SettingsMenuEntry("Themes (UI)", "32 themes • ${theme.name}", Icons.Rounded.Palette, AppScreen.THEMES),
        SettingsMenuEntry("Avatar, 3D & Overlays", "6 avatars, 3D, overlays", Icons.Rounded.Face, AppScreen.AVATAR_3D),
        SettingsMenuEntry("Edge Lighting Studio", "5 styles • ${state.edgeStyle.label}", Icons.Rounded.AutoAwesome, AppScreen.EDGE_LIGHTING),
        SettingsMenuEntry("Message Announcer", "Zoya message padhti hai", Icons.Rounded.NotificationsActive, AppScreen.MESSAGE_ANNOUNCER),
        SettingsMenuEntry("Touch Guard (anti-theft)", "phone chhuye to alarm", Icons.Rounded.Shield, AppScreen.TOUCH_GUARD),
        SettingsMenuEntry("Auto Reply", "WhatsApp, Telegram, Instagram, SMS", Icons.AutoMirrored.Rounded.Message, AppScreen.AUTO_REPLY),
        SettingsMenuEntry("Whiteboard", "Drawing + AI drawing", Icons.Rounded.Brush, AppScreen.WHITEBOARD),
        SettingsMenuEntry("Permissions", "$allowedCount/12 allowed", Icons.Rounded.Security, AppScreen.PERMISSIONS),
        SettingsMenuEntry(
            "Gemini AI & models",
            "${state.selectedModel} • ${if (state.apiKeyStatus == ApiKeyStatus.WORKING) "Key working" else if (state.geminiApiKey.isNotBlank()) "Key saved" else "Add API key"}",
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
            subtitle = "v4.7 • by Suraj Boss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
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

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val allowedCount = ZoyaCatalogs.permissions.count { state.permissionGrantedMap[it.id] == true }
    val allOk = allowedCount == ZoyaCatalogs.permissions.size

    fun iconForPerm(id: String): ImageVector = when (id) {
        "mic" -> Icons.Rounded.Mic
        "notifications" -> Icons.Rounded.Notifications
        "contacts_call_sms" -> Icons.Rounded.Contacts
        "camera" -> Icons.Rounded.CameraAlt
        "bluetooth" -> Icons.Rounded.Bluetooth
        "accessibility" -> Icons.Rounded.SettingsApplications
        "notification_access" -> Icons.Rounded.NotificationsActive
        "overlay" -> Icons.Rounded.Layers
        "battery" -> Icons.Rounded.BatteryChargingFull
        "alarms" -> Icons.Rounded.Alarm
        "full_screen_alarm" -> Icons.Rounded.Warning
        else -> Icons.Rounded.WbSunny
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Permissions",
            subtitle = "v4.7 • by Suraj Boss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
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
                        text = if (allOk) "12/12 allowed • sab theek" else "$allowedCount/12 allowed • tap to fix",
                        color = if (allOk) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                }
            }

            items(ZoyaCatalogs.permissions) { spec ->
                val granted = state.permissionGrantedMap[spec.id] == true
                ZoyaCardSurface(
                    theme = theme,
                    highlighted = !granted,
                    onClick = {
                        if (spec.manifestPermissions.isNotEmpty()) {
                            launcher.launch(spec.manifestPermissions.toTypedArray())
                        } else if (spec.specialKind != null) {
                            viewModel.hardware.openSpecialPermissionSettings(spec.specialKind)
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
                icon = Icons.Rounded.AutoAwesome,
                title = "3D Orb Animation",
                subtitle = "Gentle 3D depth tilt and halo pulse",
                checked = state.orb3DEnabled,
                theme = theme,
                onCheckedChange = { viewModel.set3DOrb(it) }
            )
            ZoyaToggleRow(
                icon = Icons.Rounded.Layers,
                title = "Floating Orb Overlay",
                subtitle = "Draggable mini Zoya bubble across screens",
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
fun TouchGuardScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Touch Guard (anti-theft)",
            subtitle = "Anti-theft: siren + accelerometer + log",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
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
                            text = "Phone ko koi uthaye ya hilaye toh tez siren bajta hai.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.toggleTouchGuard() },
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
                                Text("Test Siren", color = Color.White)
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
                items(state.intruderLogs) { log ->
                    ZoyaCardSurface(theme = theme) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ZoyaIconBadge(icon = Icons.Rounded.Warning, theme = theme, bgColor = Color(0xFFEF4444))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.detail, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${fmt.format(Date(log.timestamp))} • Motion ${String.format(Locale.US, "%.1f", log.gForce)} m/s²",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                        }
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
fun CallAssistantScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    var testName by remember { mutableStateOf("Ammi") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Call Assistant (v4.7)",
            subtitle = "Naam bole, utha lo / kaat do",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaToggleRow(
                icon = Icons.Rounded.Call,
                title = "Caller Name Announcer",
                subtitle = "Caller ka naam Zoya ki awaaz mein",
                checked = state.callAssistantEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setCallAssistant(it, state.callAutoAnswerSpeaker) }
            )
            ZoyaToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "Auto-answer + Speaker",
                subtitle = "Hands-free \"Utha lo\" / \"Kaat do\"",
                checked = state.callAutoAnswerSpeaker,
                theme = theme,
                onCheckedChange = { viewModel.setCallAssistant(state.callAssistantEnabled, it) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Live Incoming Call Simulator", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
                    Button(
                        onClick = { viewModel.triggerTestIncomingCall(testName.ifBlank { "Ammi" }) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simulate Incoming Call", color = Color.White, fontWeight = FontWeight.Bold)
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
                    Text("5:30", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Light)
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
            subtitle = "Har baat yaad, 20 MB tak",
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("5:30", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light)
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
    var time by remember { mutableStateOf("08:00 PM") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Reminders (v4.7)",
            subtitle = "\"8 baje yaad dilana\"",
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
                                label = { Text("Time") },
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        ZoyaSubScreenTopBar(
            title = "Message Announcer",
            subtitle = "Zoya message padhti hai",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Read Incoming Messages",
                subtitle = "WhatsApp aur SMS aane par Zoya padh kar sunayegi",
                checked = state.messageAnnouncerEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setMessageAnnouncerEnabled(it) }
            )
            Button(
                onClick = { viewModel.speakText("Ali ka WhatsApp message aaya hai: Bhai video kab aa rahi hai?") },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test Message Announcement", color = Color.White, fontWeight = FontWeight.Bold)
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
    val isHindiOrUrdu = state.selectedLanguage == com.example.data.TalkLanguage.HINDI ||
        state.selectedLanguage == com.example.data.TalkLanguage.URDU
    val targetRate = if (state.cuteVoiceEnabled) (if (isHindiOrUrdu) 0.88f else 0.94f) else state.speechRate
    val targetPitch = if (state.cuteVoiceEnabled) (if (isHindiOrUrdu) 1.06f else 1.10f) else state.speechPitch
    var rate by remember(state.cuteVoiceEnabled, state.selectedLanguage, state.speechRate) {
        mutableFloatStateOf(targetRate)
    }
    var pitch by remember(state.cuteVoiceEnabled, state.selectedLanguage, state.speechPitch) {
        mutableFloatStateOf(targetPitch)
    }
    var elKeyInput by remember(state.elevenLabsApiKey) { mutableStateOf(state.elevenLabsApiKey) }
    var elVoiceInput by remember(state.elevenLabsVoiceId) { mutableStateOf(state.elevenLabsVoiceId) }
    var showElKey by remember { mutableStateOf(false) }

    val firstName = state.userName.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Suraj" } ?: "Suraj"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Awaaz, Speed & Overlay",
            subtitle = "Natural female voice & pauses",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            ZoyaToggleRow(
                icon = Icons.Rounded.Favorite,
                title = "Natural Hindi Female Voice",
                subtitle = "Real human tone · Hindi: 1.06 pitch, 0.88x (no robot)",
                checked = state.cuteVoiceEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setCuteVoiceEnabled(it) }
            )

            ZoyaToggleRow(
                icon = Icons.Rounded.GraphicEq,
                title = "Natural Sentence Pauses",
                subtitle = "Har sentence ke baad halka sa ruk kar bolegi",
                checked = state.naturalPauseEnabled,
                theme = theme,
                onCheckedChange = { viewModel.setNaturalPauseEnabled(it) }
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice Speed: ${String.format(Locale.US, "%.2fx", rate)}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = rate,
                        onValueChange = {
                            rate = it
                            viewModel.setVoiceSettings(rate, pitch)
                        },
                        valueRange = 0.7f..1.4f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent)
                    )
                    Text("Voice Pitch: ${String.format(Locale.US, "%.2f", pitch)}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = pitch,
                        onValueChange = {
                            pitch = it
                            viewModel.setVoiceSettings(rate, pitch)
                        },
                        valueRange = 0.8f..1.35f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = theme.accent)
                    )
                    Button(
                        onClick = {
                            val sample = if (state.selectedLanguage == com.example.data.TalkLanguage.ENGLISH) {
                                "Hii $firstName, how are you today? Take a small breath, I am right here with you."
                            } else {
                                "Hii $firstName, kaise ho aap? Main Zoya hoon, bilkul aapke saath."
                            }
                            viewModel.speakText(sample)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Zoya Awaaz", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                viewModel.speakCute(
                                    "Hii $firstName, kaise ho aap? Main Zoya hoon, bilkul real dost ki tarah baat kar rahi hoon.",
                                    "hindi"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Hindi Natural", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                viewModel.speakCute(
                                    "Hii $firstName, how are you? Tell me everything, I am listening carefully.",
                                    "english"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test English Natural", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Voice - ElevenLabs key (optional)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        "Ultra-realistic human AI voice · falls back to Android Hindi Female voice",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = elKeyInput,
                        onValueChange = { elKeyInput = it },
                        placeholder = { Text("Paste your ElevenLabs API key", color = Color.White.copy(alpha = 0.45f)) },
                        singleLine = true,
                        visualTransformation = if (showElKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showElKey = !showElKey }) {
                                Icon(
                                    imageVector = if (showElKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle ElevenLabs key visibility",
                                    tint = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = elVoiceInput,
                        onValueChange = { elVoiceInput = it },
                        label = { Text("ElevenLabs Voice ID", color = Color.White.copy(alpha = 0.65f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.setElevenLabsSettings(elKeyInput, elVoiceInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save ElevenLabs key", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            ZoyaToggleRow(
                icon = Icons.Rounded.Layers,
                title = "Floating Orb Overlay",
                subtitle = "Draggable mini Zoya button",
                checked = state.floatingOrbOverlay,
                theme = theme,
                onCheckedChange = { viewModel.setFloatingOrbOverlay(it) }
            )
            ZoyaToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "3D Avatar Orb",
                subtitle = "Animated 3D depth effect",
                checked = state.orb3DEnabled,
                theme = theme,
                onCheckedChange = { viewModel.set3DOrb(it) }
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
        "gemini-4-hydrogen" to "Gemini 4 Hydrogen (Fast + Smart)",
        "gemini-3.1-flash-lite" to "Gemini 3.1 Flash Lite (Ultra-Low Latency)",
        "gemini-4-neon" to "Gemini 4 Neon (Deep Reasoning)"
    )

    var apiKeyInput by remember { mutableStateOf(state.geminiApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(state.geminiApiKey) {
        if (apiKeyInput.isBlank() && state.geminiApiKey.isNotBlank()) {
            apiKeyInput = state.geminiApiKey
        }
    }

    val activeModelLabel = models.firstOrNull { it.first == state.selectedModel }?.second
        ?: state.selectedModel

    val (badgeLabel, badgeColor) = when (state.apiKeyStatus) {
        ApiKeyStatus.WORKING -> "Working" to Color(0xFF4ADE80)
        ApiKeyStatus.CHECKING -> "Checking..." to Color(0xFF60A5FA)
        ApiKeyStatus.INVALID -> "Not working" to Color(0xFFFBBF24)
        ApiKeyStatus.UNSET -> "Add a key" to Color(0xFFFBBF24)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        ZoyaSubScreenTopBar(
            title = "Gemini AI & models",
            subtitle = "v4.7 • by Suraj Boss",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = "Zoya talks through your own Gemini key. Stored only on this phone.",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp
            )

            ZoyaCardSurface(theme = theme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gemini API key",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "aistudio.google.com se free key",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.5.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.apiKeyStatus == ApiKeyStatus.WORKING) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.Warning
                                },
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

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = {
                            Text(
                                text = "Key yahan paste karo",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showKey) "Hide key" else "Show key",
                                    tint = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Black.copy(alpha = 0.34f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.34f),
                            focusedBorderColor = theme.accent,
                            unfocusedBorderColor = theme.surfaceBorder.copy(alpha = 0.9f),
                            cursorColor = theme.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(140.dp)
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(theme.accent, theme.accentSecondary)
                                    )
                                )
                                .clickable {
                                    val trimmed = apiKeyInput.trim()
                                    apiKeyInput = trimmed
                                    viewModel.setGeminiApiKey(trimmed)
                                }
                        ) {
                            Text(
                                text = "Save",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        if (state.geminiApiKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    apiKeyInput = ""
                                    viewModel.setGeminiApiKey("")
                                }
                            ) {
                                Text(
                                    text = "Clear",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = state.apiKeyStatusMessage,
                        color = badgeColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.hardware.openExternalUrl("https://aistudio.google.com/apikey")
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = "Get a free key at Google AI Studio",
                            color = theme.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                            color = Color.White.copy(alpha = 0.58f),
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
                                modelMenuExpanded = false
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(id, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(desc, color = Color.White.copy(alpha = 0.6f), fontSize = 11.5.sp)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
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
