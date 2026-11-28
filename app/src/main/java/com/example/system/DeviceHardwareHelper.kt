package com.example.system

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.TalkLanguage
import com.example.data.ZoyaCatalogs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class DeviceHardwareHelper(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speakingCallback: ((Boolean) -> Unit)? = null
    private var mediaPlayer: MediaPlayer? = null
    private var ttsJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var sirenJob: Job? = null
    private var sensorListener: SensorEventListener? = null

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun initTts(onSpeakingChanged: (Boolean) -> Unit) {
        speakingCallback = onSpeakingChanged
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId?.startsWith("zoya_say_") == true) {
                        onSpeakingChanged(true)
                    }
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId?.startsWith("zoya_end_") == true) {
                        onSpeakingChanged(false)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = onSpeakingChanged(false)
            })
        }
    }

    private val femaleVoiceHints = listOf(
        "swara", "heera", "hia", "hic", "hie", "female", "lekha", "kalpana",
        "veena", "aditi", "raveena", "tpf", "tpd", "sfg", "iob", "iom",
        "samantha", "victoria", "zira", "aria", "jenny", "woman", "girl", "natural"
    )

    private val maleOrRoboticHints = listOf(
        "male", "hid", "hmd", "madhur", "hemant", "prabhat", "espeak", "david", "mark", "guy"
    )

    private fun selectCuteFemaleVoice(locale: Locale) {
        val available = tts?.voices ?: return
        val langPrefix = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)

        val matchingVoices = available.filter { v ->
            val vLang = v.locale?.language?.lowercase(Locale.ROOT) == langPrefix
            val vCountry = v.locale?.country?.uppercase(Locale.ROOT) == country
            vLang && (country.isBlank() || vCountry)
        }.ifEmpty {
            available.filter { it.locale?.language?.lowercase(Locale.ROOT) == langPrefix }
        }

        val scored = matchingVoices.maxByOrNull { v ->
            val lower = v.name.lowercase(Locale.ROOT)
            var score = 0
            if (maleOrRoboticHints.any { lower.contains(it) }) score -= 100
            if (femaleVoiceHints.any { lower.contains(it) }) score += 80
            if (!v.isNetworkConnectionRequired) score += 15
            score += (v.quality / 50)
            score
        }

        if (scored != null) {
            tts?.voice = scored
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*_`~#]"), "")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitNaturalChunks(raw: String, naturalPause: Boolean): List<String> {
        val clean = sanitizeForSpeech(raw)
        if (clean.isBlank()) return emptyList()
        if (!naturalPause) return listOf(clean)
        return clean
            .split(Regex("(?<=[.!?।])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private suspend fun trySpeakElevenLabs(
        text: String,
        apiKey: String,
        voiceId: String,
        speed: Float
    ): Boolean {
        val safeKey = apiKey.trim()
        if (safeKey.isEmpty()) return false
        val safeVoiceId = if (Regex("^[A-Za-z0-9]{10,40}$").matches(voiceId.trim())) {
            voiceId.trim()
        } else {
            "21m00Tcm4TlvDq8ikWAM"
        }
        val pacedText = sanitizeForSpeech(text).replace(Regex("([.!?।])\\s+"), "$1 ... ")
        if (pacedText.isBlank()) return false

        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://api.elevenlabs.io/v1/text-to-speech/$safeVoiceId")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("xi-api-key", safeKey)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "audio/mpeg")
                }

                val payload = JSONObject().apply {
                    put("text", pacedText)
                    put("model_id", "eleven_multilingual_v2")
                    put("voice_settings", JSONObject().apply {
                        put("stability", 0.42)
                        put("similarity_boost", 0.82)
                        put("style", 0.35)
                        put("use_speaker_boost", true)
                        put("speed", speed.coerceIn(0.75f, 1.15f).toDouble())
                    })
                }.toString()

                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) return@runCatching false

                val audioBytes = conn.inputStream.use { it.readBytes() }
                if (audioBytes.size < 200) return@runCatching false

                val tempFile = File(context.cacheDir, "zoya_tts_${System.currentTimeMillis()}.mp3")
                tempFile.writeBytes(audioBytes)

                withContext(Dispatchers.Main) {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(tempFile.absolutePath)
                        setOnPreparedListener { mp ->
                            speakingCallback?.invoke(true)
                            mp.start()
                        }
                        setOnCompletionListener { mp ->
                            speakingCallback?.invoke(false)
                            mp.release()
                            if (mediaPlayer === mp) mediaPlayer = null
                            tempFile.delete()
                        }
                        setOnErrorListener { mp, _, _ ->
                            speakingCallback?.invoke(false)
                            mp.release()
                            if (mediaPlayer === mp) mediaPlayer = null
                            tempFile.delete()
                            true
                        }
                        prepareAsync()
                    }
                }
                true
            }.getOrDefault(false)
        }
    }

    fun speak(
        text: String,
        language: TalkLanguage,
        rate: Float,
        pitch: Float,
        cuteVoiceEnabled: Boolean = true,
        naturalPauseEnabled: Boolean = true,
        elevenLabsApiKey: String = "",
        elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM"
    ) {
        if (text.isBlank()) return
        stopSpeaking()

        val effectiveRate = if (cuteVoiceEnabled) {
            if (language == TalkLanguage.HINDI || language == TalkLanguage.URDU) 0.88f else 0.94f
        } else {
            rate
        }
        val effectivePitch = if (cuteVoiceEnabled) {
            if (language == TalkLanguage.HINDI || language == TalkLanguage.URDU) 1.06f else 1.10f
        } else {
            pitch
        }

        if (elevenLabsApiKey.isNotBlank()) {
            ttsJob = CoroutineScope(Dispatchers.Main).launch {
                val played = trySpeakElevenLabs(text, elevenLabsApiKey, elevenLabsVoiceId, effectiveRate)
                if (!played && isActive) {
                    speakLocalTts(text, language, effectiveRate, effectivePitch, naturalPauseEnabled)
                }
            }
            return
        }

        speakLocalTts(text, language, effectiveRate, effectivePitch, naturalPauseEnabled)
    }

    private fun speakLocalTts(
        text: String,
        language: TalkLanguage,
        rate: Float,
        pitch: Float,
        naturalPauseEnabled: Boolean
    ) {
        if (!ttsReady) return
        val locale = Locale.forLanguageTag(language.localeTag)
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.US)
        }
        selectCuteFemaleVoice(locale)

        tts?.setSpeechRate(rate.coerceIn(0.65f, 1.6f))
        tts?.setPitch(pitch.coerceIn(0.75f, 1.35f))

        val chunks = splitNaturalChunks(text, naturalPauseEnabled)
        if (chunks.isEmpty()) return

        val stamp = System.currentTimeMillis()
        chunks.forEachIndexed { idx, chunk ->
            val isFirst = idx == 0
            val isLast = idx == chunks.lastIndex
            val queueMode = if (isFirst) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utterId = if (isLast) "zoya_end_$stamp" else "zoya_say_${stamp}_$idx"
            if (isFirst) {
                speakingCallback?.invoke(true)
            }
            tts?.speak(chunk, queueMode, null, utterId)
            if (!isLast && naturalPauseEnabled) {
                tts?.playSilentUtterance(280L, TextToSpeech.QUEUE_ADD, "zoya_pause_${stamp}_$idx")
            }
        }
    }

    fun speakCute(
        text: String,
        lang: String,
        naturalPauseEnabled: Boolean = true,
        elevenLabsApiKey: String = "",
        elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM"
    ) {
        val talkLang = when (lang.lowercase(Locale.ROOT)) {
            "hindi" -> TalkLanguage.HINDI
            "urdu" -> TalkLanguage.URDU
            else -> TalkLanguage.ENGLISH
        }
        val rate = if (talkLang == TalkLanguage.ENGLISH) 0.94f else 0.88f
        val pitch = if (talkLang == TalkLanguage.ENGLISH) 1.10f else 1.06f
        speak(
            text = text,
            language = talkLang,
            rate = rate,
            pitch = pitch,
            cuteVoiceEnabled = true,
            naturalPauseEnabled = naturalPauseEnabled,
            elevenLabsApiKey = elevenLabsApiKey,
            elevenLabsVoiceId = elevenLabsVoiceId
        )
    }

    fun stopSpeaking() {
        ttsJob?.cancel()
        ttsJob = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        tts?.stop()
        speakingCallback?.invoke(false)
    }

    fun startListening(
        language: TalkLanguage,
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service unavailable on this device.")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya, dobara bolein."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                    else -> "Voice capture stopped ($error)."
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) onResult(spoken) else onError("Kuch samajh nahi aaya.")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) onPartial(partial)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun setTorch(enabled: Boolean): Boolean {
        return try {
            val camId = cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (camId != null) {
                cameraManager?.setTorchMode(camId, enabled)
                true
            } else false
        } catch (_: Exception) {
            false
        }
    }

    fun setBrightness(activity: Activity?, level: Float) {
        val clamped = level.coerceIn(0.05f, 1.0f)
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = clamped
            win.attributes = lp
        }
        if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (clamped * 255).toInt()
                )
            }
        }
    }

    fun setRingerSound(on: Boolean) {
        runCatching {
            if (on) {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            } else {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            }
        }
    }

    fun openWifiSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openWhatsAppMessage(message: String) {
        val encoded = Uri.encode(message)
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(waIntent) }
    }

    fun openDialer(contactOrNumber: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(contactOrNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun armTouchGuard(onIntruderDetected: (Float) -> Unit) {
        disarmTouchGuard()
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        var lastMag = 9.81f
        var warmUpSamples = 0
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                warmUpSamples++
                if (warmUpSamples > 6) {
                    val delta = abs(mag - lastMag)
                    if (delta > 3.2f) {
                        onIntruderDetected(delta)
                    }
                }
                lastMag = mag
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorListener = listener
        sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun disarmTouchGuard() {
        sensorListener?.let { sensorManager?.unregisterListener(it) }
        sensorListener = null
        stopSiren()
    }

    fun startSiren(scope: CoroutineScope) {
        stopSiren()
        vibratePulse()
        sirenJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val bufSamples = sampleRate / 10
            val buffer = ShortArray(bufSamples)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufSamples * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            runCatching { track.play() }
            var phase = 0.0
            var tick = 0
            while (isActive) {
                val freq = if ((tick / 4) % 2 == 0) 980.0 else 1380.0
                for (i in buffer.indices) {
                    buffer[i] = (sin(phase) * Short.MAX_VALUE * 0.55).toInt().toShort()
                    phase += 2.0 * Math.PI * freq / sampleRate
                }
                runCatching { track.write(buffer, 0, buffer.size) }
                tick++
                delay(60)
            }
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    fun stopSiren() {
        sirenJob?.cancel()
        sirenJob = null
    }

    private fun vibratePulse() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(450)
            }
        }
    }

    fun checkAllPermissions(): Map<String, Boolean> {
        val result = mutableMapOf<String, Boolean>()
        ZoyaCatalogs.permissions.forEach { spec ->
            val granted = when {
                spec.manifestPermissions.isNotEmpty() -> spec.manifestPermissions.all { perm ->
                    ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
                }
                spec.specialKind == "overlay" -> Settings.canDrawOverlays(context)
                spec.specialKind == "write_settings" -> Settings.System.canWrite(context)
                spec.specialKind == "battery" -> {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
                }
                spec.specialKind == "alarms" -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                        am?.canScheduleExactAlarms() ?: true
                    } else true
                }
                spec.specialKind == "notification_listener" -> {
                    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
                }
                spec.specialKind == "accessibility" -> isAccessibilityEnabled()
                spec.specialKind == "full_screen_intent" -> true
                else -> true
            }
            result[spec.id] = granted
        }
        return result
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.contains(context.packageName)
    }

    fun openSpecialPermissionSettings(specialKind: String) {
        val intent = when (specialKind) {
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "notification_listener" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            "overlay" -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            "battery" -> Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            )
            "alarms" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            }
            "write_settings" -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            "full_screen_intent" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }

    fun release() {
        disarmTouchGuard()
        stopListening()
        tts?.shutdown()
        tts = null
    }
}
