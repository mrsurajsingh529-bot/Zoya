package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EdgeStyle
import com.example.data.VoiceOverlayBanner
import com.example.data.ZoyaAvatar
import com.example.data.ZoyaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalZoyaDarkMode = compositionLocalOf { true }

fun resolveEffectiveTheme(theme: ZoyaTheme, isDarkMode: Boolean): ZoyaTheme {
    if (isDarkMode) return theme
    return theme.copy(
        bgTop = Color(0xFFF8FAFC),
        bgMid = Color(0xFFEEF2FF),
        bgBottom = Color(0xFFE2E8F0),
        surface = Color(0xFF1E293B),
        surfaceBorder = Color(0xFF94A3B8)
    )
}

@Composable
fun ZoyaAtmosphereBackground(
    theme: ZoyaTheme,
    isDarkMode: Boolean = LocalZoyaDarkMode.current,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(theme.bgTop, theme.bgMid, theme.bgBottom)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.glow.copy(alpha = if (isDarkMode) 0.22f else 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.16f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.2f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.accentSecondary.copy(alpha = if (isDarkMode) 0.14f else 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.65f),
                    radius = size.width * 0.75f
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width * 0.85f, size.height * 0.65f)
            )
        }
        content()
    }
}

@Composable
fun ZoyaSubScreenTopBar(
    title: String,
    subtitle: String = "v4.7 • by Suraj Boss",
    theme: ZoyaTheme,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val isDarkMode = LocalZoyaDarkMode.current
    val ink = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subInk = if (isDarkMode) Color.White.copy(alpha = 0.58f) else Color(0xFF475569)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!isDarkMode) {
                    Modifier.background(Color.White.copy(alpha = 0.78f))
                } else {
                    Modifier
                }
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = ink
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subInk,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun ZoyaAvatarOrb(
    avatar: ZoyaAvatar,
    theme: ZoyaTheme,
    isActive: Boolean,
    orb3DEnabled: Boolean,
    showSideEqualizer: Boolean = true,
    orbSize: Dp = 164.dp,
    onClick: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "orb")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 950 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val tilt by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tilt"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (showSideEqualizer) {
            VerticalEqualizerBars(
                color = theme.accent,
                secondary = theme.accentSecondary,
                phase = pulse,
                isActive = isActive,
                mirrored = false
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(orbSize + 44.dp)
                .clickable(onClick = onClick)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = orbSize.toPx() / 2f

                // Outer glow aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.accent.copy(alpha = if (isActive) 0.42f else 0.24f),
                            theme.accentSecondary.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseRadius + 46f
                    ),
                    radius = baseRadius + 46f,
                    center = center
                )

                // Expanding ring 1
                val r1 = baseRadius + 10f + (pulse * 22f)
                drawCircle(
                    color = theme.accent.copy(alpha = (1f - pulse) * 0.55f),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.5f)
                )

                // Inner glowing rim
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            theme.accent,
                            theme.accentSecondary,
                            avatar.ringColor,
                            theme.accent
                        )
                    ),
                    radius = baseRadius + 4f,
                    center = center,
                    style = Stroke(width = 5f)
                )
            }

            Image(
                painter = painterResource(id = avatar.drawableRes),
                contentDescription = avatar.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(orbSize)
                    .graphicsLayer {
                        if (orb3DEnabled) {
                            rotationY = tilt
                            cameraDistance = 14f * density
                            scaleX = if (isActive) 1.03f else 1f
                            scaleY = if (isActive) 1.03f else 1f
                        }
                    }
                    .clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            )
        }

        if (showSideEqualizer) {
            Spacer(modifier = Modifier.width(10.dp))
            VerticalEqualizerBars(
                color = theme.accent,
                secondary = theme.accentSecondary,
                phase = pulse,
                isActive = isActive,
                mirrored = true
            )
        }
    }
}

@Composable
private fun VerticalEqualizerBars(
    color: Color,
    secondary: Color,
    phase: Float,
    isActive: Boolean,
    mirrored: Boolean
) {
    Canvas(modifier = Modifier.size(width = 52.dp, height = 140.dp)) {
        val cols = 6
        val colGap = size.width / cols
        for (c in 0 until cols) {
            val idx = if (mirrored) cols - 1 - c else c
            val x = c * colGap + colGap / 2f
            val wave = sin((phase * 2f * PI) + idx * 0.75).toFloat()
            val amp = if (isActive) 0.55f + 0.42f * wave else 0.25f + 0.18f * wave
            val halfH = (size.height * 0.44f) * amp.coerceIn(0.12f, 0.95f)
            val centerY = size.height / 2f
            drawLine(
                brush = Brush.verticalGradient(listOf(secondary, color, secondary)),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ZoyaWaveformStrip(
    color: Color,
    isAnimating: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (isAnimating) 900 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Canvas(modifier = modifier.height(34.dp)) {
        val bars = 32
        val step = size.width / bars
        val midY = size.height / 2f
        for (i in 0 until bars) {
            val distFromCenter = kotlin.math.abs(i - bars / 2f) / (bars / 2f)
            val envelope = (1f - distFromCenter * 0.72f).coerceIn(0.18f, 1f)
            val osc = (0.45f + 0.55f * sin(phase + i * 0.55f)).coerceIn(0.15f, 1f)
            val barH = size.height * envelope * (if (isAnimating) osc else 0.35f + 0.15f * osc)
            val x = i * step + step / 2f
            drawLine(
                color = color,
                start = Offset(x, midY - barH / 2f),
                end = Offset(x, midY + barH / 2f),
                strokeWidth = (step * 0.45f).coerceIn(3f, 7f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun EdgeLightingOverlay(
    enabled: Boolean,
    style: EdgeStyle,
    colorHex: Long,
    speed: Float,
    thickness: Float
) {
    if (!enabled) return
    val durationMs = ((1.4f - speed.coerceIn(0.1f, 1f)) * 2800).toInt().coerceIn(600, 3500)
    val infinite = rememberInfiniteTransition(label = "edge")
    val anim by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "edgeAnim"
    )

    val baseColor = Color(colorHex)
    val strokePxBase = 6f + thickness.coerceIn(0.1f, 1f) * 18f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val colors = when (style) {
            EdgeStyle.NEON -> listOf(Color(0xFFFF2A6D), baseColor, Color(0xFF00E5FF), Color(0xFFFF2A6D))
            EdgeStyle.RAINBOW -> listOf(
                Color(0xFFFF2A6D), Color(0xFFFF8A00), Color(0xFFFACC15),
                Color(0xFF22C55E), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFFFF2A6D)
            )
            EdgeStyle.PULSE -> {
                val alpha = 0.35f + 0.65f * ((sin(anim * 2f * PI) + 1.0) / 2.0).toFloat()
                listOf(baseColor.copy(alpha = alpha), baseColor.copy(alpha = alpha * 0.5f), baseColor.copy(alpha = alpha))
            }
            EdgeStyle.AURORA -> listOf(Color(0xFF22C55E), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFF22C55E))
            EdgeStyle.EMBER -> listOf(Color(0xFFFF3D54), Color(0xFFFF6A1A), Color(0xFFFBBF24), Color(0xFFFF3D54))
        }

        val shiftX = size.width * 0.5f + cos(anim * 2f * PI).toFloat() * size.width * 0.35f
        val shiftY = size.height * 0.5f + sin(anim * 2f * PI).toFloat() * size.height * 0.35f
        val brush = Brush.linearGradient(
            colors = colors,
            start = Offset(shiftX - size.width * 0.6f, shiftY - size.height * 0.6f),
            end = Offset(shiftX + size.width * 0.6f, shiftY + size.height * 0.6f)
        )

        // Outer soft glow
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(48f, 48f),
            style = Stroke(width = strokePxBase * 1.9f),
            alpha = 0.28f
        )
        // Core bright neon rim
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(48f, 48f),
            style = Stroke(width = strokePxBase),
            alpha = 0.92f
        )
    }
}

@Composable
fun ZoyaCardSurface(
    theme: ZoyaTheme,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        color = theme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) theme.accent else theme.surfaceBorder.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun ZoyaIconBadge(
    icon: ImageVector,
    theme: ZoyaTheme,
    tint: Color = Color.White,
    bgColor: Color = theme.accent
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor.copy(alpha = 0.9f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ZoyaToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    theme: ZoyaTheme,
    onCheckedChange: (Boolean) -> Unit
) {
    ZoyaCardSurface(theme = theme, onClick = { onCheckedChange(!checked) }) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ZoyaIconBadge(icon = icon, theme = theme)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF10B981),
                    uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
        }
    }
}

@Composable
fun ZoyaVoiceOverlayBanner(
    banner: VoiceOverlayBanner,
    avatar: ZoyaAvatar,
    theme: ZoyaTheme,
    isSpeaking: Boolean = true,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF160B09).copy(alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(onClick = onDismiss)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = avatar.drawableRes),
                    contentDescription = avatar.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, theme.accent, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Zoya", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(10.dp))
                ZoyaWaveformStrip(
                    color = theme.accent,
                    isAnimating = isSpeaking,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "\"${banner.userCommand}\"",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = banner.zoyaReply,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingOrbBubble(
    avatar: ZoyaAvatar,
    theme: ZoyaTheme,
    isMicOn: Boolean = true,
    isSpeaking: Boolean = false,
    isListening: Boolean = isMicOn,
    orb3DEnabled: Boolean = true,
    onTap: () -> Unit,
    onToggleMic: () -> Unit = {},
    onCloseOrb: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val containerSizeDp = 86.dp
    val orbSizeDp = 65.dp
    val containerPx = with(density) { containerSizeDp.toPx() }
    val padPx = with(density) { 8.dp.toPx() }
    val maxX = with(density) { configuration.screenWidthDp.dp.toPx() - containerPx - padPx }.coerceAtLeast(padPx)
    val maxY = with(density) { configuration.screenHeightDp.dp.toPx() - containerPx - 80.dp.toPx() }.coerceAtLeast(padPx)

    var offsetX by remember { mutableFloatStateOf(maxX) }
    var offsetY by remember { mutableFloatStateOf((maxY * 0.65f).coerceAtLeast(padPx)) }
    var showMenu by remember { mutableStateOf(false) }

    val animatedX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "orbSnapX"
    )

    val effectiveListening = isMicOn || isListening
    val isSleeping = !isSpeaking && !effectiveListening

    val stateScale by animateFloatAsState(
        targetValue = when {
            isSpeaking -> 1.05f
            isSleeping -> 0.78f
            else -> 1.0f
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "orbStateScale"
    )
    val stateAlpha by animateFloatAsState(
        targetValue = if (isSleeping) 0.48f else 1.0f,
        animationSpec = tween(durationMillis = 260),
        label = "orbStateAlpha"
    )

    val infinite = rememberInfiniteTransition(label = "floatingOrbAnim")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatingPulse"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatingWavePhase"
    )
    val tiltY by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatingTilt3D"
    )

    val pinkBorder = Color(0xFFFF4DA6)
    val orangeWave = Color(0xFFFF6A1A)
    val dimGrey = Color(0xFF6B7280)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(animatedX.roundToInt(), offsetY.roundToInt()) }
            .size(containerSizeDp)
            .graphicsLayer {
                scaleX = stateScale
                scaleY = stateScale
                alpha = stateAlpha
            }
            .pointerInput(maxX, maxY) {
                detectDragGestures(
                    onDragEnd = {
                        offsetX = if (offsetX < (padPx + maxX) / 2f) padPx else maxX
                    },
                    onDragCancel = {
                        offsetX = if (offsetX < (padPx + maxX) / 2f) padPx else maxX
                    }
                ) { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(padPx, maxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(padPx, maxY)
                }
            }
    ) {
        if (isSpeaking) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseR = (orbSizeDp.toPx() * 0.5f)
                val maxR = (size.minDimension * 0.5f) - 2f
                val w1 = ((sin(wavePhase.toDouble()) + 1.0) / 2.0).toFloat()
                val w2 = ((sin((wavePhase + PI * 0.7).toDouble()) + 1.0) / 2.0).toFloat()
                val waveBrush = Brush.sweepGradient(
                    colors = listOf(orangeWave, pinkBorder, Color(0xFFFF8A00), pinkBorder, orangeWave)
                )
                drawCircle(
                    brush = waveBrush,
                    radius = baseR + (maxR - baseR) * w1,
                    alpha = (0.85f * (1f - w1 * 0.55f)).coerceIn(0.18f, 0.9f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    brush = waveBrush,
                    radius = baseR + (maxR - baseR) * w2,
                    alpha = (0.72f * (1f - w2 * 0.6f)).coerceIn(0.12f, 0.75f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        } else if (effectiveListening) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(pinkBorder.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )
        }

        val activeBorderBrush = if (isSpeaking) {
            Brush.sweepGradient(listOf(orangeWave, pinkBorder, orangeWave))
        } else if (effectiveListening) {
            Brush.sweepGradient(listOf(pinkBorder, pinkBorder))
        } else {
            Brush.sweepGradient(listOf(dimGrey, dimGrey))
        }

        Box(
            modifier = Modifier
                .size(orbSizeDp)
                .graphicsLayer {
                    val dynamicScale = when {
                        isSpeaking -> 1.0f + 0.06f * kotlin.math.abs(sin(wavePhase))
                        effectiveListening -> pulseScale
                        else -> 1.0f
                    }
                    scaleX = dynamicScale
                    scaleY = dynamicScale
                    if (orb3DEnabled && !isSleeping) {
                        rotationY = tiltY
                        cameraDistance = 12f * density.density
                    }
                }
                .clip(CircleShape)
                .background(theme.surface)
                .border(3.dp, activeBorderBrush, CircleShape)
                .combinedClickable(
                    onClick = onTap,
                    onLongClick = { showMenu = true }
                )
        ) {
            Image(
                painter = painterResource(id = avatar.drawableRes),
                contentDescription = "Floating Zoya Orb",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
                .size(13.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isSpeaking -> orangeWave
                        effectiveListening -> Color(0xFF10B981)
                        else -> dimGrey
                    }
                )
                .border(2.dp, Color.White, CircleShape)
        )

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(if (isMicOn) "Mic OFF" else "Mic ON") },
                onClick = {
                    showMenu = false
                    onToggleMic()
                }
            )
            DropdownMenuItem(
                text = { Text("Close Orb", color = Color(0xFFEF4444)) },
                onClick = {
                    showMenu = false
                    onCloseOrb()
                }
            )
        }
    }
}
