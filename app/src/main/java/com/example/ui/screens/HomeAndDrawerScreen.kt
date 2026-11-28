package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppScreen
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaTheme
import com.example.data.ZoyaUiState
import com.example.ui.ZoyaViewModel
import com.example.ui.components.ZoyaAvatarOrb
import com.example.ui.components.ZoyaCardSurface
import com.example.ui.components.ZoyaIconBadge
import com.example.ui.components.ZoyaSubScreenTopBar

@Composable
fun ZoyaDrawerContent(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    onNavigate: (AppScreen) -> Unit,
    onToggleWakeWord: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)

    ModalDrawerSheet(
        drawerContainerColor = theme.bgMid,
        drawerContentColor = Color.White,
        modifier = Modifier.width(296.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(listOf(theme.bgTop, theme.bgMid, theme.bgBottom))
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Drawer Header (matches screenshot 006a3b7a)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    painter = painterResource(id = avatar.drawableRes),
                    contentDescription = avatar.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .border(2.dp, theme.accent, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val charName = state.assistantName.ifBlank { "Zoya" }
                    val bossName = state.userName.ifBlank { "Suraj Boss" }
                    Text("$charName AI", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("v4.7 • by $bossName", color = theme.accent.copy(alpha = 0.9f), fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    WakeWordPill(
                        enabled = state.wakeWordEnabled,
                        theme = theme,
                        onClick = onToggleWakeWord
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(12.dp))

            val drawerItems = listOf(
                Triple("Home", Icons.Rounded.Home, AppScreen.HOME),
                Triple("Settings", Icons.Rounded.Settings, AppScreen.SETTINGS),
                Triple("Whiteboard", Icons.Rounded.Brush, AppScreen.WHITEBOARD),
                Triple("Live Camera", Icons.Rounded.CameraAlt, AppScreen.LIVE_CAMERA),
                Triple("Edge Lighting Studio", Icons.Rounded.AutoAwesome, AppScreen.EDGE_LIGHTING),
                Triple("Gemini Live Talk", Icons.Rounded.GraphicEq, AppScreen.LIVE_TALK),
                Triple("Chat History", Icons.Rounded.History, AppScreen.CHAT_HISTORY),
                Triple("Themes (UI)", Icons.Rounded.Palette, AppScreen.THEMES),
                Triple("Quick Controls", Icons.Rounded.Tune, AppScreen.DEVICE_CONTROLS)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                drawerItems.forEach { (label, icon, target) ->
                    val selected = state.currentScreen == target
                    Surface(
                        color = if (selected) theme.surface else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = if (selected) BorderStroke(1.dp, theme.accent.copy(alpha = 0.65f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onNavigate(target)
                                onCloseDrawer()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) theme.accent else theme.accent.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else theme.accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Hey Zoya quick toggle row in drawer
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleWakeWord)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.accent.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Hey Zoya (wake word)",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (state.wakeWordEnabled) "ON" else "OFF",
                            color = if (state.wakeWordEnabled) Color(0xFF10B981) else Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Crafted with love by Suraj Boss",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun WakeWordPill(
    enabled: Boolean,
    theme: ZoyaTheme,
    onClick: () -> Unit
) {
    Surface(
        color = if (enabled) Color(0xFF10B981).copy(alpha = 0.18f) else theme.surface.copy(alpha = 0.9f),
        shape = CircleShape,
        border = BorderStroke(
            1.dp,
            if (enabled) Color(0xFF10B981).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f)
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Color(0xFF10B981) else Color.White.copy(alpha = 0.45f))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (enabled) "ON" else "OFF",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ZoyaHomeScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel,
    onOpenDrawer: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)
    val mood = ZoyaCatalogs.getMood(state.selectedMoodId)
    var messageInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar matching screenshot 530387b4
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp)
        ) {
            Surface(
                color = theme.surface.copy(alpha = 0.85f),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onOpenDrawer)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = Color.White)
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = avatar.drawableRes),
                        contentDescription = "Zoya AI Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, theme.accent, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${state.assistantName.ifBlank { "Zoya" }} AI",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Your voice, my world",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 11.sp
                )
            }

            WakeWordPill(
                enabled = state.wakeWordEnabled,
                theme = theme,
                onClick = { viewModel.toggleWakeWord() }
            )
        }

        Spacer(modifier = Modifier.weight(0.55f))

        // Central Hero Avatar Orb with Equalizer Bars
        ZoyaAvatarOrb(
            avatar = avatar,
            theme = theme,
            isActive = state.isListening || state.isThinking || state.isSpeaking,
            orb3DEnabled = state.orb3DEnabled,
            showSideEqualizer = true,
            orbSize = 166.dp,
            onClick = { viewModel.navigateTo(AppScreen.LIVE_TALK) }
        )

        // Optional live reply / error preview bubble
        if (!state.apiErrorBanner.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = Color(0xFF451212).copy(alpha = 0.9f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f))
            ) {
                Text(
                    text = state.apiErrorBanner,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (state.lastLiveReply.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = theme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.navigateTo(AppScreen.CHAT_HISTORY) }
            ) {
                Text(
                    text = state.lastLiveReply,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.45f))

        // Quick Action Chips Row (Touch Guard, Whiteboard, Edge Lighting, Live Talk, Controls)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            QuickHomeChip(
                icon = Icons.Rounded.Shield,
                label = if (state.touchGuardArmed) "Guard ON" else "Touch Guard",
                highlighted = state.touchGuardArmed,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.TOUCH_GUARD) }
            )
            QuickHomeChip(
                icon = Icons.Rounded.Brush,
                label = "Whiteboard",
                highlighted = false,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.WHITEBOARD) }
            )
            QuickHomeChip(
                icon = Icons.Rounded.AutoAwesome,
                label = "Edge Lighting",
                highlighted = state.edgeLightingEnabled,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.EDGE_LIGHTING) }
            )
            QuickHomeChip(
                icon = Icons.Rounded.GraphicEq,
                label = "Live Talk",
                highlighted = false,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.LIVE_TALK) }
            )
            QuickHomeChip(
                icon = Icons.Rounded.Tune,
                label = "Controls",
                highlighted = false,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.DEVICE_CONTROLS) }
            )
            QuickHomeChip(
                icon = Icons.Rounded.WbSunny,
                label = "Briefing",
                highlighted = false,
                theme = theme,
                onClick = { viewModel.navigateTo(AppScreen.GOOD_MORNING) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Status & Mood Pill ("Hey Zoya bolo...  Bestie / Dost")
        Surface(
            color = theme.surface.copy(alpha = 0.85f),
            shape = CircleShape,
            border = BorderStroke(1.dp, theme.surfaceBorder.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.navigateTo(AppScreen.PERSONA_MOOD) }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(theme.accent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.isListening) state.lastLiveTranscript.ifBlank { "Sun rahi hoon..." }
                    else if (state.isThinking) "Zoya soch rahi hai..."
                    else "\"Hey Zoya\" bolo...",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${mood.emoji} ${mood.name}",
                    color = theme.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Type a message... Input Bar
        Surface(
            color = theme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, theme.surfaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (messageInput.isEmpty()) {
                        Text(
                            text = "Type a message...",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (messageInput.isNotBlank()) {
                                viewModel.sendMessage(messageInput, activity)
                                messageInput = ""
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(theme.accentSecondary, theme.accent)))
                        .clickable {
                            if (messageInput.isNotBlank()) {
                                viewModel.sendMessage(messageInput, activity)
                                messageInput = ""
                            }
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bottom Control Dock (Camera | Mic Orb | Chat History)
        Surface(
            color = theme.surface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 18.dp)
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { viewModel.navigateTo(AppScreen.LIVE_CAMERA) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Live Camera", tint = Color.White)
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (state.isListening) listOf(Color(0xFFEF4444), Color(0xFFFF2A6D))
                                else listOf(theme.accentSecondary, theme.accent)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable { viewModel.startVoiceCapture(activity) }
                ) {
                    Icon(
                        imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Tap to speak",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { viewModel.navigateTo(AppScreen.CHAT_HISTORY) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Chat History", tint = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (state.isListening) "Listening... Tap to stop" else "Tap to speak",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "Ready when you are",
            color = Color.White.copy(alpha = 0.42f),
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun QuickHomeChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    theme: ZoyaTheme,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) theme.accent.copy(alpha = 0.22f) else theme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) theme.accent else theme.surfaceBorder.copy(alpha = 0.7f)
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DeviceControlsScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val activity = LocalContext.current as? Activity
    val hw = state.hardwareState

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Device Controls",
            subtitle = "Torch, Brightness, Bluetooth & App Automation",
            theme = theme,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ControlTile(
                        icon = Icons.Rounded.Wifi,
                        title = "Wi-Fi",
                        active = hw.wifiEnabled,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleWifi() }
                    )
                    ControlTile(
                        icon = Icons.Rounded.Bluetooth,
                        title = "Bluetooth",
                        active = hw.bluetoothEnabled,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleBluetooth() }
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ControlTile(
                        icon = Icons.Rounded.FlashlightOn,
                        title = "Torch",
                        active = hw.torchEnabled,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleTorch() }
                    )
                    ControlTile(
                        icon = Icons.Rounded.VolumeUp,
                        title = "Sound",
                        active = hw.soundOn,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleSound() }
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ControlTile(
                        icon = Icons.Rounded.DarkMode,
                        title = "Dark mode",
                        active = hw.darkMode,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleDarkMode() }
                    )
                    ControlTile(
                        icon = Icons.Rounded.ScreenRotation,
                        title = "Rotate",
                        active = hw.autoRotate,
                        theme = theme,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleAutoRotate() }
                    )
                }
            }

            item {
                ZoyaCardSurface(theme = theme) {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Brightness", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("${(hw.brightness * 100).toInt()}%", color = theme.accent, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = hw.brightness,
                            onValueChange = { viewModel.updateBrightness(it, activity) },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = theme.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Voice & App Command Demos",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            val voicePresets = listOf(
                "Bluetooth off kar do" to { viewModel.sendMessage("Bluetooth off karo", activity) },
                "Torch on karo, aur brightness full" to {
                    viewModel.toggleTorch()
                    viewModel.updateBrightness(1.0f, activity)
                },
                "Ali ko WhatsApp karo, main das minute mein aa raha hoon" to {
                    viewModel.hardware.openWhatsAppMessage("Main das minute mein aa raha hoon")
                    viewModel.speakText("Message bhej diya jaan.")
                },
                "Ab phone lock kar do" to { viewModel.lockPhoneOverlay() }
            )

            items(voicePresets) { (cmd, action) ->
                ZoyaCardSurface(theme = theme, onClick = action) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZoyaIconBadge(icon = Icons.Rounded.Mic, theme = theme)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("\"$cmd\"", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlTile(
    icon: ImageVector,
    title: String,
    active: Boolean,
    theme: ZoyaTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) theme.accent else theme.surface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (active) Color.White.copy(alpha = 0.25f) else theme.surfaceBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(if (active) "On" else "Off", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }
    }
}
