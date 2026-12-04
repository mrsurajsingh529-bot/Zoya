package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaTheme
import com.example.data.ZoyaUiState
import com.example.ui.ZoyaViewModel
import com.example.ui.components.ZoyaAvatarOrb
import com.example.ui.components.ZoyaCardSurface
import com.example.ui.components.ZoyaSubScreenTopBar
import com.example.ui.components.ZoyaWaveformStrip
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GeminiLiveTalkScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val activity = LocalContext.current as? Activity
    val avatar = ZoyaCatalogs.getAvatar(state.selectedAvatarId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZoyaSubScreenTopBar(
            title = "${state.assistantName.ifBlank { "Zoya" }} • Live",
            subtitle = if (state.alwaysListeningEnabled) "Always Listening ON • Hands-Free" else "Always Listening OFF",
            theme = theme,
            onBack = { viewModel.navigateBack() },
            trailing = {
                Surface(
                    color = if (state.alwaysListeningEnabled) Color(0xFF10B981).copy(alpha = 0.2f) else theme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.alwaysListeningEnabled) Color(0xFF10B981) else Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.clickable { viewModel.toggleAlwaysListening() }
                ) {
                    Text(
                        text = if (state.alwaysListeningEnabled) "ON" else "OFF",
                        color = if (state.alwaysListeningEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        )

        Spacer(modifier = Modifier.weight(0.5f))

        ZoyaAvatarOrb(
            avatar = avatar,
            theme = theme,
            isActive = state.alwaysListeningEnabled || state.isListening || state.isSpeaking || state.isThinking,
            orb3DEnabled = state.orb3DEnabled,
            showSideEqualizer = false,
            orbSize = 158.dp,
            onClick = { viewModel.startVoiceCapture(activity) }
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Urdu / Hindi / English selector buttons (matching screenshot 30bb810d)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            TalkLanguage.entries.forEach { lang ->
                val selected = state.selectedLanguage == lang
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) Color.White.copy(alpha = 0.4f) else theme.accent.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (selected) Brush.linearGradient(listOf(theme.accentSecondary, theme.accent))
                            else Brush.linearGradient(listOf(theme.surface, theme.surface))
                        )
                        .clickable { viewModel.selectLanguage(lang) }
                ) {
                    Text(
                        text = lang.nativeLabel,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 11.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Transcript & reply card
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            if (state.lastLiveTranscript.isNotBlank()) {
                Text(
                    text = "\"${state.lastLiveTranscript}\"",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = when {
                    state.voiceUnderstoodFlash && (state.isThinking || state.lastLiveReply.isBlank()) -> "Samajh gayi Mere Babu, abhi kar deti hu"
                    state.isThinking -> "Zoya jawab tayyar kar rahi hai..."
                    state.isSpeaking -> state.lastLiveReply.ifBlank { "Zoya bol rahi hai..." }
                    state.conversationModeActive -> "Aur bolo Babu, main sun rahi hu (${state.conversationSecondsLeft}s)"
                    state.alwaysListeningEnabled -> state.lastLiveReply.ifBlank { "Aur bolo Babu, main sun rahi hu" }
                    state.isListening -> "Aur bolo Babu, main sun rahi hu"
                    state.voiceUnderstoodFlash -> "Samajh gayi Mere Babu, abhi kar deti hu"
                    state.lastLiveReply.isNotBlank() -> state.lastLiveReply
                    else -> "Always Listening ON karein hands-free baat karne ke liye."
                },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            if (!state.apiErrorBanner.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.apiErrorBanner,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.7f))

        // Live Mic Indicator / Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (state.alwaysListeningEnabled || state.isListening) listOf(Color(0xFF10B981), Color(0xFF059669))
                        else listOf(theme.accentSecondary, theme.accent)
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                .clickable { viewModel.startVoiceCapture(activity) }
        ) {
            if (state.isThinking) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
            } else {
                Icon(
                    imageVector = if (!state.alwaysListeningEnabled && state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = "Listening",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = when {
                state.voiceUnderstoodFlash -> "Samajh gayi Mere Babu, abhi kar deti hu"
                state.alwaysListeningEnabled || state.isListening -> "Aur bolo Babu, main sun rahi hu"
                else -> "Always Listening OFF"
            },
            color = if (state.alwaysListeningEnabled || state.isListening) Color(0xFF34D399) else Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        ZoyaWaveformStrip(
            color = theme.accent,
            isAnimating = state.alwaysListeningEnabled || state.isListening || state.isSpeaking,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 40.dp, vertical = 14.dp)
        )
    }
}

@Composable
fun ChatHistoryScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val activity = LocalContext.current as? Activity
    var draft by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.chatMessages.size, state.isThinking, state.apiErrorBanner) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Chat History",
            subtitle = when {
                state.isThinking -> "${state.assistantName.ifBlank { "Zoya" }} jawab likh rahi hai..."
                state.isSpeaking -> "${state.assistantName.ifBlank { "Zoya" }} bol rahi hai..."
                else -> "${state.chatMessages.size} messages saved"
            },
            theme = theme,
            onBack = { viewModel.navigateBack() },
            trailing = {
                if (state.chatMessages.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearChatHistory() }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = Color.White)
                    }
                }
            }
        )

        if (state.chatMessages.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Abhi koi baat nahi hui.\nNeeche message likhein ya mic se baat karein!",
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.chatMessages, key = { it.id }) { msg ->
                    val isErr = !msg.isUser && msg.actionBadge == "error"
                    Row(
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = when {
                                msg.isUser -> theme.accent
                                isErr -> Color(0xFF7F1D1D).copy(alpha = 0.85f)
                                else -> theme.surface
                            },
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    msg.isUser -> Color.White.copy(alpha = 0.2f)
                                    isErr -> Color(0xFFF87171).copy(alpha = 0.6f)
                                    else -> theme.surfaceBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth(0.84f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.text,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${if (msg.isUser) state.userName else "${state.assistantName.ifBlank { "Zoya" }} (${msg.moodName})"} · ${fmt.format(Date(msg.timestamp))}",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
                if (state.isThinking) {
                    item(key = "thinking_row") {
                        Surface(
                            color = theme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${state.assistantName.ifBlank { "Zoya" }} jawab likh rahi hai...",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!state.apiErrorBanner.isNullOrBlank()) {
            Surface(
                color = Color(0xFF7F1D1D).copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Error: ${state.apiErrorBanner}",
                    color = Color(0xFFFEE2E2),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Input bar
        Surface(
            color = theme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, theme.surfaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (draft.isEmpty()) {
                        Text("Message Zoya...", color = Color.White.copy(alpha = 0.45f), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = { viewModel.startVoiceCapture(activity) }) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Voice", tint = theme.accent)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(theme.accent)
                        .clickable {
                            if (draft.isNotBlank()) {
                                viewModel.sendMessage(draft, activity)
                                draft = ""
                            }
                        }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private data class StrokeSegment(
    val points: List<Offset>,
    val color: Color,
    val width: Float
)

@Composable
fun WhiteboardScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val strokes = remember { mutableStateListOf<StrokeSegment>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(Color(0xFFFF6A1A)) }
    var brushWidth by remember { mutableFloatStateOf(10f) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 800)) }
    var aiAnalysis by remember { mutableStateOf<String?>(null) }

    val palette = listOf(
        Color.White,
        Color(0xFFFF6A1A),
        Color(0xFFFF2A6D),
        Color(0xFF00E5FF),
        Color(0xFF22C55E),
        Color(0xFFFACC15)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Whiteboard",
            subtitle = "Drawing + AI Vision Solver",
            theme = theme,
            onBack = { viewModel.navigateBack() },
            trailing = {
                Row {
                    IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = Color.White)
                    }
                    IconButton(onClick = {
                        strokes.clear()
                        aiAnalysis = null
                    }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = Color.White)
                    }
                }
            }
        )

        // Color & size toolbar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selectedColor == color) 3.dp else 1.dp,
                                color = if (selectedColor == color) theme.accent else Color.White.copy(alpha = 0.3f),
                                shape = CircleShape
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(6f to "S", 12f to "M", 20f to "L").forEach { (w, lbl) ->
                    Surface(
                        color = if (brushWidth == w) theme.accent else theme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { brushWidth = w }
                    ) {
                        Text(
                            text = lbl,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Drawing Canvas
        Surface(
            color = Color(0xFF120908),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, theme.surfaceBorder),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(selectedColor, brushWidth) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentPoints = listOf(offset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPoints = currentPoints + change.position
                            },
                            onDragEnd = {
                                if (currentPoints.isNotEmpty()) {
                                    strokes.add(StrokeSegment(currentPoints, selectedColor, brushWidth))
                                    currentPoints = emptyList()
                                }
                            }
                        )
                    }
            ) {
                fun drawSeg(pts: List<Offset>, col: Color, w: Float) {
                    if (pts.size < 2) return
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, col, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                strokes.forEach { drawSeg(it.points, it.color, it.width) }
                drawSeg(currentPoints, selectedColor, brushWidth)
            }
        }

        if (!aiAnalysis.isNullOrBlank()) {
            ZoyaCardSurface(
                theme = theme,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(text = aiAnalysis!!, color = Color.White, fontSize = 13.sp)
            }
        }

        Button(
            onClick = {
                val bmp = Bitmap.createBitmap(
                    canvasSize.width.coerceAtLeast(100),
                    canvasSize.height.coerceAtLeast(100),
                    Bitmap.Config.ARGB_8888
                )
                val c = AndroidCanvas(bmp)
                c.drawColor(android.graphics.Color.rgb(18, 9, 8))
                strokes.forEach { seg ->
                    if (seg.points.size >= 2) {
                        val p = AndroidPath().apply {
                            moveTo(seg.points.first().x, seg.points.first().y)
                            seg.points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        val paint = AndroidPaint().apply {
                            color = seg.color.toArgb()
                            strokeWidth = seg.width
                            style = AndroidPaint.Style.STROKE
                            strokeCap = AndroidPaint.Cap.ROUND
                            strokeJoin = AndroidPaint.Join.ROUND
                            isAntiAlias = true
                        }
                        c.drawPath(p, paint)
                    }
                }
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                viewModel.analyzeImageBytes(
                    baos.toByteArray(),
                    "Look at this whiteboard drawing or math/text written by the user. Explain, solve, or respond warmly."
                ) { reply ->
                    aiAnalysis = reply
                }
            },
            enabled = strokes.isNotEmpty() && !state.isThinking,
            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.isThinking) "Zoya dekh rahi hai..." else "Ask Zoya to Read / Solve",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun LiveCameraScreen(
    state: ZoyaUiState,
    theme: ZoyaTheme,
    viewModel: ZoyaViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var visionResult by remember { mutableStateOf<String?>(null) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        viewModel.refreshPermissions()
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
                }
            }, executor)
        }
        onDispose {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ZoyaSubScreenTopBar(
            title = "Live Camera",
            subtitle = "Zoya dekhti hai • Multimodal Vision",
            theme = theme,
            onBack = { viewModel.navigateBack() },
            trailing = {
                if (hasPermission) {
                    IconButton(onClick = {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else CameraSelector.LENS_FACING_BACK
                    }) {
                        Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip Camera", tint = Color.White)
                    }
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(theme.surface)
                .border(1.dp, theme.surfaceBorder, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hasPermission) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = theme.accent, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Live Camera: Zoya dekhti hai",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Camera permission allow karein taake Zoya aapke aas-paas ki cheezein dekh kar bata sake.",
                        color = Color.White.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { launcher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent)
                    ) {
                        Text("Allow Camera", color = Color.White)
                    }
                }
            }
        }

        if (!visionResult.isNullOrBlank()) {
            ZoyaCardSurface(
                theme = theme,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(text = visionResult!!, color = Color.White, fontSize = 13.sp)
            }
        }

        Button(
            onClick = {
                val executor = ContextCompat.getMainExecutor(context)
                imageCapture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        image.close()
                        viewModel.analyzeImageBytes(
                            bytes,
                            "Describe what you see in this photo and respond helpfully to the user."
                        ) { reply ->
                            visionResult = reply
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        visionResult = "Camera capture failed: ${exception.message}"
                    }
                })
            },
            enabled = hasPermission && !state.isThinking,
            colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.isThinking) "Zoya dekh rahi hai..." else "Capture & Ask Zoya",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
