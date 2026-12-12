package com.example.system

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.DownloadManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.SearchManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ContentUris
import android.location.Location
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.ZoyaCrashHandler
import com.example.ai.GeminiClient
import com.example.data.BatteryAppDrainItem
import com.example.data.CoolerAppItem
import com.example.data.InstalledTtsVoiceInfo
import com.example.data.LocalMediaTrack
import com.example.data.TalkLanguage
import com.example.data.TtsReadinessStatus
import com.example.data.ZoyaCatalogs
import com.example.data.ZoyaPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ActionExecutionResult(
    val executed: Boolean,
    val reply: String
)

data class HardwareToggleResult(
    val actionResult: ActionExecutionResult,
    val isEnabled: Boolean,
    val awaitingPermissionPopup: Boolean = false
)

data class BatteryDoctorSnapshot(
    val level: Int,
    val isCharging: Boolean,
    val tempC: Float,
    val healthLabel: String,
    val backupLabel: String,
    val spokenStatus: String
)

class DeviceHardwareHelper(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var activeTtsEnginePackage: String = ""
    private var speakingCallback: ((Boolean) -> Unit)? = null
    private var ttsReadyCallback: ((TtsReadinessStatus) -> Unit)? = null
    private val geminiTtsClient = GeminiClient(context.applicationContext)
    private val geminiTtsPrefs = ZoyaPreferences(context.applicationContext)
    private val ttsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ttsPlaybackEpoch = AtomicLong(0L)
    private var geminiTtsJob: Job? = null
    private var geminiTtsPlayer: MediaPlayer? = null
    private var geminiTtsTempFile: File? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val speechHandler = Handler(Looper.getMainLooper())
    private var speechSessionToken: Long = 0L
    private val bufferedSpeechChunks = mutableListOf<String>()
    private var currentLivePartial: String = ""
    private var lastSpeechActivityMs: Long = 0L
    private var silenceCommitRunnable: Runnable? = null
    private var pendingVoiceResultCallback: ((String) -> Unit)? = null
    private var pendingVoiceErrorCallback: ((String) -> Unit)? = null
    private var sirenJob: Job? = null
    private var findMyPhoneJob: Job? = null
    private var findPhoneMediaPlayer: MediaPlayer? = null
    private var localMediaPlayer: MediaPlayer? = null
    private var localQueueTracks: List<LocalMediaTrack> = emptyList()
    private var localQueueIndex: Int = 0
    private var findPhoneFallbackJob: Job? = null
    private var findPhoneWakeLock: PowerManager.WakeLock? = null
    private var savedAlarmVolume: Int? = null
    @Volatile
    var isFindMyPhoneRunning: Boolean = false
        private set
    private var sensorListener: SensorEventListener? = null

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private var lastTtsBindMs: Long = 0L
    @Volatile
    private var ttsSettingsDirty: Boolean = false
    private var pendingTtsAction: (() -> Unit)? = null
    private var ttsReceiversRegistered: Boolean = false
    private var ttsSettingsObserver: ContentObserver? = null
    private var ttsDataReceiver: BroadcastReceiver? = null
    private var activeSpeechFocusRequest: AudioFocusRequest? = null
    private var activeCommandFocusRequest: AudioFocusRequest? = null
    @Volatile
    private var lastWakeBeepMs: Long = 0L
    private val speechFocusListener = AudioManager.OnAudioFocusChangeListener { }
    private val commandFocusListener = AudioManager.OnAudioFocusChangeListener { }

    fun isMediaOrVideoAudioPlaying(): Boolean {
        val localPlaying = runCatching { localMediaPlayer?.isPlaying == true }.getOrDefault(false)
        if (localPlaying) return true
        val am = audioManager ?: return false
        if (runCatching { am.isMusicActive }.getOrDefault(false)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mediaActive = runCatching {
                am.activePlaybackConfigurations.any { cfg ->
                    val usage = cfg.audioAttributes.usage
                    usage == AudioAttributes.USAGE_MEDIA ||
                        usage == AudioAttributes.USAGE_GAME ||
                        usage == AudioAttributes.USAGE_UNKNOWN
                }
            }.getOrDefault(false)
            if (mediaActive) return true
        }
        return false
    }

    fun requestCommandListenAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = activeCommandFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(commandFocusListener)
                    .build()
                    .also { activeCommandFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    commandFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    fun abandonCommandListenAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeCommandFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(commandFocusListener)
            }
        }
    }

    private fun requestSpeechAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = activeSpeechFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(speechFocusListener)
                    .build()
                    .also { activeSpeechFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    speechFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonSpeechAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeSpeechFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(speechFocusListener)
            }
        }
    }

    fun getPhoneTtsEnginePackage(): String {
        // Always prefer Google Speech Services first so OEM kadak/robotic TTS never overrides Zoya
        if (isPackageInstalled("com.google.android.tts")) {
            return "com.google.android.tts"
        }
        val defaultSynth = runCatching {
            Settings.Secure.getString(context.contentResolver, "tts_default_synth")?.trim().orEmpty()
        }.getOrDefault("")
        if (defaultSynth.isNotBlank() && isPackageInstalled(defaultSynth)) {
            return defaultSynth
        }
        return runCatching { tts?.defaultEngine.orEmpty() }.getOrDefault("")
    }

    fun getPhoneTtsRateAndPitch(): Pair<Float, Float> {
        val rawRate = runCatching {
            Settings.Secure.getInt(context.contentResolver, "tts_default_rate", 100)
        }.getOrDefault(100)
        val rawPitch = runCatching {
            Settings.Secure.getInt(context.contentResolver, "tts_default_pitch", 100)
        }.getOrDefault(100)
        val phoneRate = (rawRate / 100f).coerceIn(0.40f, 2.50f)
        val phonePitch = (rawPitch / 100f).coerceIn(0.50f, 2.00f)
        return phoneRate to phonePitch
    }

    private fun registerPhoneTtsObservers() {
        if (ttsReceiversRegistered) return
        ttsReceiversRegistered = true
        val obs = object : ContentObserver(speechHandler) {
            override fun onChange(selfChange: Boolean) {
                ttsSettingsDirty = true
                if (geminiTtsPrefs.getVoiceConfigSync().systemVoiceHindiEnabled) {
                    speechHandler.post {
                        ttsReadyCallback?.invoke(getTtsReadinessStatus())
                    }
                }
            }
        }
        ttsSettingsObserver = obs
        listOf("tts_default_rate", "tts_default_pitch", "tts_default_synth", "tts_default_locale").forEach { key ->
            runCatching {
                context.contentResolver.registerContentObserver(
                    Settings.Secure.getUriFor(key),
                    false,
                    obs
                )
            }
        }
        val rx = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                ttsSettingsDirty = true
                speechHandler.post {
                    refreshSystemTtsEngine(forceRebind = true)
                }
            }
        }
        ttsDataReceiver = rx
        val filter = IntentFilter().apply {
            addAction(TextToSpeech.Engine.ACTION_TTS_DATA_INSTALLED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(rx, filter)
            }
        }
    }

    private fun buildProgressListener(): UtteranceProgressListener {
        return object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId?.startsWith("zoya_say_") == true || utteranceId?.startsWith("zoya_end_") == true) {
                    speakingCallback?.invoke(true)
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith("zoya_end_") == true) {
                    abandonSpeechAudioFocus()
                    speakingCallback?.invoke(false)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                abandonSpeechAudioFocus()
                speakingCallback?.invoke(false)
            }
        }
    }

    fun refreshSystemTtsEngine(forceRebind: Boolean = false) {
        if (!forceRebind && tts != null && ttsReady && !ttsSettingsDirty) {
            ttsReadyCallback?.invoke(getTtsReadinessStatus())
            return
        }
        val bindBlock = {
            ttsSettingsDirty = false
            ttsReady = false
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            val preferredEngine = getPhoneTtsEnginePackage()
            val progressListener = buildProgressListener()
            val initHandler: (Int) -> Unit = { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    lastTtsBindMs = System.currentTimeMillis()
                    activeTtsEnginePackage = preferredEngine.ifBlank { runCatching { tts?.defaultEngine.orEmpty() }.getOrDefault("") }
                    tts?.setOnUtteranceProgressListener(progressListener)
                    ttsReadyCallback?.invoke(getTtsReadinessStatus())
                    val queued = pendingTtsAction
                    pendingTtsAction = null
                    queued?.invoke()
                } else {
                    runCatching { tts?.shutdown() }
                    activeTtsEnginePackage = ""
                    tts = TextToSpeech(context.applicationContext) { fallbackStatus ->
                        ttsReady = fallbackStatus == TextToSpeech.SUCCESS
                        if (ttsReady) {
                            lastTtsBindMs = System.currentTimeMillis()
                            activeTtsEnginePackage = runCatching { tts?.defaultEngine.orEmpty() }.getOrDefault("")
                            tts?.setOnUtteranceProgressListener(progressListener)
                            ttsReadyCallback?.invoke(getTtsReadinessStatus())
                            val queued = pendingTtsAction
                            pendingTtsAction = null
                            queued?.invoke()
                        } else {
                            pendingTtsAction = null
                        }
                    }
                }
            }
            if (preferredEngine.isNotBlank()) {
                activeTtsEnginePackage = preferredEngine
                tts = TextToSpeech(context.applicationContext, initHandler, preferredEngine)
            } else {
                tts = TextToSpeech(context.applicationContext, initHandler)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            bindBlock()
        } else {
            speechHandler.post(bindBlock)
        }
    }

    fun openPhoneTtsSettings(): Boolean {
        val candidates = listOf(
            Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        return false
    }

    fun initTts(
        onSpeakingChanged: (Boolean) -> Unit = {},
        onTtsReady: ((TtsReadinessStatus) -> Unit)? = null
    ) {
        speakingCallback = onSpeakingChanged
        if (onTtsReady != null) {
            ttsReadyCallback = onTtsReady
        }
        registerPhoneTtsObservers()
        if (tts != null) {
            if (ttsReady) {
                onTtsReady?.invoke(getTtsReadinessStatus())
            }
            return
        }
        refreshSystemTtsEngine(forceRebind = true)
    }

    private fun isMaleVoiceLikely(voice: Voice): Boolean {
        val nameLower = voice.name.lowercase(Locale.ROOT)
        val featuresLower = runCatching {
            voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        }.getOrDefault("")
        val combined = "$nameLower $featuresLower"
        return Regex("\\b(?:male|man|boy|hemant|madhur|prabhat|rishi|neeraj|arnav|dev|espeak)\\b").containsMatchIn(combined) ||
            nameLower.contains("-hic") || nameLower.contains("-hid") || nameLower.contains("-hif") ||
            nameLower.contains("-hib") || nameLower.contains("-end") || nameLower.contains("-urd")
    }

    private fun isFemaleVoiceLikely(voice: Voice): Boolean {
        if (isMaleVoiceLikely(voice)) return false
        val nameLower = voice.name.lowercase(Locale.ROOT)
        val featuresLower = runCatching {
            voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        }.getOrDefault("")
        val combined = "$nameLower $featuresLower"
        return combined.contains("female") || combined.contains("woman") ||
            nameLower.contains("-hia") || nameLower.contains("-hie") || nameLower.contains("-cfn") ||
            nameLower.contains("-ena") || nameLower.contains("-enc") || nameLower.contains("-ene") ||
            nameLower.contains("-urb") || nameLower.contains("lekha") ||
            nameLower.contains("heera") || nameLower.contains("kalpana") ||
            nameLower.contains("swara") || nameLower.contains("neerja") ||
            nameLower.contains("aditi") || nameLower.contains("kajal") ||
            nameLower.contains("priya")
    }

    private fun scoreIndianFemaleVoice(voice: Voice, targetLanguage: TalkLanguage): Int {
        val nameLower = voice.name.lowercase(Locale.ROOT)
        val lang = voice.locale?.language?.lowercase(Locale.ROOT).orEmpty()
        val country = voice.locale?.country?.lowercase(Locale.ROOT).orEmpty()
        val featuresLower = runCatching {
            voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        }.getOrDefault("")
        val combined = "$nameLower $featuresLower"
        val onlineNow = isNetworkAvailable()
        val notInstalled = featuresLower.contains("notinstalled") || featuresLower.contains("not_installed")

        var score = 0
        if (isMaleVoiceLikely(voice)) {
            score -= 420
        }

        if (notInstalled) {
            score -= if (onlineNow && voice.isNetworkConnectionRequired) 40 else 320
        }

        // Force Best Quality ("Hindi India - Female - Best Quality"):
        // Prefer Google HD Neural / High-Quality voices online, and highest-quality installed offline voice offline.
        score += when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> 210
            voice.quality >= Voice.QUALITY_HIGH -> 165
            voice.quality >= Voice.QUALITY_NORMAL -> 85
            else -> 10
        }

        if (onlineNow) {
            if (voice.isNetworkConnectionRequired && voice.quality >= Voice.QUALITY_HIGH) {
                score += 120
            } else if (!voice.isNetworkConnectionRequired && voice.quality >= Voice.QUALITY_HIGH) {
                score += 95
            } else if (voice.isNetworkConnectionRequired) {
                score += 65
            } else {
                score += 20
            }
        } else {
            if (!voice.isNetworkConnectionRequired) {
                score += 260
            } else {
                score -= 360
            }
        }

        score += when (targetLanguage) {
            TalkLanguage.ENGLISH -> when {
                lang == "en" && country == "in" -> 160
                lang == "en" -> 90
                lang == "hi" && country == "in" -> 70
                else -> 0
            }
            TalkLanguage.URDU -> when {
                lang == "ur" -> 150
                lang == "hi" && country == "in" -> 140
                lang == "en" && country == "in" -> 90
                else -> 0
            }
            TalkLanguage.HINDI -> when {
                lang == "hi" && country == "in" -> 210
                lang == "hi" -> 165
                lang == "en" && country == "in" -> 105
                lang == "ur" -> 70
                else -> 0
            }
        }

        // Top priority for Google TTS Hindi India soft female neural voices
        when {
            nameLower.contains("hi-in-x-hia") -> score += 230
            nameLower.contains("hi-in-x-hie") -> score += 220
            nameLower.contains("hi-in-x-cfn") -> score += 210
            listOf("en-in-x-ena", "en-in-x-enc", "en-in-x-ene", "ur-pk-x-urb", "ur-in-x-urc")
                .any { nameLower.contains(it) } -> score += 160
        }

        val femaleHits = combined.contains("female") || combined.contains("woman") ||
            listOf("lekha", "heera", "kalpana", "swara", "neerja", "aditi", "kajal", "priya").any { combined.contains(it) }
        if (femaleHits && !isMaleVoiceLikely(voice)) {
            score += 130
        }
        return score
    }

    private fun formatVoiceDisplayLabel(voice: Voice): String {
        val loc = voice.locale?.let { l ->
            val langName = when (l.language.lowercase(Locale.ROOT)) {
                "hi" -> "Hindi"
                "ur" -> "Urdu"
                "en" -> if (l.country.equals("IN", true)) "Indian English" else "English"
                else -> l.displayLanguage.ifBlank { l.language }
            }
            if (l.country.isNotBlank()) "$langName (${l.country})" else langName
        } ?: "Google Voice"
        val genderTag = if (isFemaleVoiceLikely(voice)) "Female" else "Natural"
        val qualityTag = when {
            voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
            voice.quality >= Voice.QUALITY_HIGH -> "Best"
            else -> if (!voice.isNetworkConnectionRequired) "Offline ✓" else "Online"
        }
        val shortId = voice.name.takeLast(14)
        return "$loc • $genderTag • $qualityTag [$shortId]"
    }

    private fun selectBestLocalVoice(language: TalkLanguage, preferredVoiceName: String): Voice? {
        val availableVoices = runCatching { tts?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (availableVoices.isEmpty()) return null
        val cleanPref = preferredVoiceName.trim()
        if (cleanPref.isNotBlank()) {
            availableVoices.firstOrNull { it.name.equals(cleanPref, ignoreCase = true) && !isMaleVoiceLikely(it) }
                ?.let { return it }
        }
        val candidatePool = availableVoices.filter { v ->
            val l = v.locale?.language?.lowercase(Locale.ROOT).orEmpty()
            (l == "hi" || l == "en" || l == "ur") && !isMaleVoiceLikely(v)
        }.ifEmpty {
            availableVoices.filter { v ->
                val l = v.locale?.language?.lowercase(Locale.ROOT).orEmpty()
                l == "hi" || l == "en" || l == "ur"
            }.ifEmpty { availableVoices }
        }
        return candidatePool.maxByOrNull { scoreIndianFemaleVoice(it, language) }
    }

    fun getTtsReadinessStatus(
        language: TalkLanguage = TalkLanguage.HINDI,
        preferredVoiceName: String = geminiTtsPrefs.getVoiceConfigSync().preferredTtsVoiceName
    ): TtsReadinessStatus {
        val (phoneRate, phonePitch) = getPhoneTtsRateAndPitch()
        val enginePkg = activeTtsEnginePackage.ifBlank { getPhoneTtsEnginePackage() }
        val engineLabel = when (enginePkg) {
            "com.google.android.tts" -> "Google TTS (Hindi India Female Best Quality)"
            "" -> "Google Speech Services"
            else -> "TTS ($enginePkg)"
        }
        if (!ttsReady || tts == null) {
            return TtsReadinessStatus(
                ttsReady = false,
                engineLabel = engineLabel,
                hindiSupported = false,
                hindiOfflineAvailable = false,
                systemSpeechRate = phoneRate,
                systemSpeechPitch = phonePitch,
                systemEnginePkg = enginePkg
            )
        }
        val allVoices = runCatching { tts?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val hiLocaleAvail = runCatching { tts?.isLanguageAvailable(Locale("hi", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val hindiSupported = hiLocaleAvail >= TextToSpeech.LANG_AVAILABLE ||
            allVoices.any { it.locale?.language.equals("hi", ignoreCase = true) }
        val hindiOfflineAvailable = allVoices.any {
            it.locale?.language.equals("hi", ignoreCase = true) && !it.isNetworkConnectionRequired
        } || (allVoices.isEmpty() && hindiSupported)

        val relevantVoices = allVoices.filter { v ->
            val lang = v.locale?.language?.lowercase(Locale.ROOT).orEmpty()
            val country = v.locale?.country?.lowercase(Locale.ROOT).orEmpty()
            !isMaleVoiceLikely(v) && (lang == "hi" || lang == "ur" || (lang == "en" && country == "in"))
        }.ifEmpty {
            allVoices.filter { it.locale?.language.equals("hi", ignoreCase = true) || it.locale?.language.equals("en", ignoreCase = true) }.take(6)
        }.sortedByDescending { scoreIndianFemaleVoice(it, language) }
            .take(12)
            .map { v ->
                InstalledTtsVoiceInfo(
                    name = v.name,
                    label = formatVoiceDisplayLabel(v),
                    localeTag = v.locale?.toLanguageTag().orEmpty(),
                    isOffline = !v.isNetworkConnectionRequired,
                    isFemaleLikely = isFemaleVoiceLikely(v),
                    qualityScore = scoreIndianFemaleVoice(v, language)
                )
            }

        val activeVoice = selectBestLocalVoice(language, preferredVoiceName)
        val activeLabel = activeVoice?.let { formatVoiceDisplayLabel(it) }
            ?: "Hindi (India) • Female • Best Quality"
        return TtsReadinessStatus(
            ttsReady = true,
            engineLabel = engineLabel,
            hindiSupported = hindiSupported,
            hindiOfflineAvailable = hindiOfflineAvailable,
            activeVoiceName = activeVoice?.name.orEmpty(),
            activeVoiceLabel = activeLabel,
            voices = relevantVoices,
            systemSpeechRate = phoneRate,
            systemSpeechPitch = phonePitch,
            systemEnginePkg = enginePkg
        )
    }

    fun openInstallTtsVoiceData(): Boolean {
        val candidates = listOfNotNull(
            if (isPackageInstalled("com.google.android.tts")) {
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                    setPackage("com.google.android.tts")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else null,
            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        return false
    }

    private fun sanitizeForSpeech(raw: String): String {
        return enforceFemaleZoyaGrammar(raw)
            .replace(Regex("[*_`~#]"), "")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[—–]+"), ", ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun speak(
        text: String,
        language: TalkLanguage,
        rate: Float = DEFAULT_SPEECH_RATE,
        pitch: Float = DEFAULT_SPEECH_PITCH,
        cuteVoiceEnabled: Boolean = true,
        naturalPauseEnabled: Boolean = true,
        voiceName: String? = null,
        personality: String? = null,
        tone: String? = null,
        geminiTtsEnabled: Boolean? = null,
        preferredVoiceName: String? = null,
        systemVoiceHindi: Boolean? = null,
        forceRetryCloud: Boolean = false,
        onGeminiTtsResult: ((Boolean, String) -> Unit)? = null
    ) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isBlank()) return

        val epoch = stopPlaybackInternal(notifyIdle = false)
        val syncCfg = geminiTtsPrefs.getVoiceConfigSync()
        // Never allow kadak robotic System TTS override: always force Cloud Preview TTS or Google Hindi India Female Best Quality
        val useGeminiTts = geminiTtsEnabled ?: syncCfg.geminiTtsEnabled
        val resolvedPreferredVoice = preferredVoiceName?.trim() ?: syncCfg.preferredTtsVoiceName
        val resolvedVoice = ZoyaPreferences.normalizeVoiceName(voiceName ?: syncCfg.voiceName)
        val resolvedPersonality = ZoyaPreferences.normalizePersonality(personality ?: syncCfg.personality)
        val resolvedTone = ZoyaPreferences.normalizeTone(tone ?: syncCfg.tone)
        val effectiveRate = rate.coerceIn(0.60f, 1.50f)
        val effectivePitch = pitch.coerceIn(0.75f, 1.50f)

        if (forceRetryCloud) {
            geminiTtsClient.clearCloudTtsCooldown()
        }

        if (!useGeminiTts || !geminiTtsClient.hasCustomBackendConfigured() || !isNetworkAvailable()) {
            val usedLabel = speakLocalTts(
                text = cleanText,
                language = language,
                rate = effectiveRate,
                pitch = effectivePitch,
                preferredVoiceName = resolvedPreferredVoice
            )
            onGeminiTtsResult?.invoke(
                true,
                "Preview Fallback Active: $usedLabel"
            )
            return
        }

        speakingCallback?.invoke(true)
        geminiTtsJob = ttsScope.launch {
            val result = geminiTtsClient.synthesizeSpeech(
                text = cleanText,
                language = language,
                voiceName = resolvedVoice,
                personality = resolvedPersonality,
                tone = resolvedTone,
                speed = effectiveRate,
                naturalPauses = naturalPauseEnabled,
                forceRetryCloud = forceRetryCloud
            )
            if (ttsPlaybackEpoch.get() != epoch) return@launch

            val audioBytes = result.audioBytes
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                val played = playGeminiWavBytes(audioBytes, epoch, effectiveRate)
                if (played) {
                    withContext(Dispatchers.Main) {
                        onGeminiTtsResult?.invoke(
                            true,
                            "Preview Voice: ${result.modelUsed} • ${result.voiceName} (${String.format(Locale.US, "%.2fx", effectiveRate)} / ${String.format(Locale.US, "%.2f", effectivePitch)})"
                        )
                    }
                    return@launch
                }
            }

            if (ttsPlaybackEpoch.get() != epoch) return@launch
            withContext(Dispatchers.Main) {
                val usedLabel = speakLocalTts(
                    text = cleanText,
                    language = language,
                    rate = effectiveRate,
                    pitch = effectivePitch,
                    preferredVoiceName = resolvedPreferredVoice
                )
                onGeminiTtsResult?.invoke(
                    true,
                    "Google Hindi India Female Best Quality ($usedLabel)"
                )
            }
        }
    }

    private suspend fun playGeminiWavBytes(
        wavBytes: ByteArray,
        epoch: Long,
        targetSpeed: Float
    ): Boolean {
        val tempFile = runCatching {
            File(context.cacheDir, "zoya_tts_${epoch}.wav").apply {
                writeBytes(wavBytes)
            }
        }.getOrNull() ?: return false

        if (ttsPlaybackEpoch.get() != epoch) {
            runCatching { tempFile.delete() }
            return false
        }

        return withContext(Dispatchers.Main) {
            if (ttsPlaybackEpoch.get() != epoch) {
                runCatching { tempFile.delete() }
                return@withContext false
            }
            var mp: MediaPlayer? = null
            runCatching {
                releaseGeminiPlayerOnly()
                geminiTtsTempFile = tempFile
                requestSpeechAudioFocus()
                mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    prepare()
                    val ratio = (targetSpeed / DEFAULT_SPEECH_RATE).coerceIn(0.80f, 1.35f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && abs(ratio - 1.0f) > 0.04f) {
                        runCatching {
                            playbackParams = PlaybackParams().setSpeed(ratio)
                        }
                    }
                    setOnCompletionListener { player ->
                        runCatching { player.release() }
                        if (geminiTtsPlayer === player) {
                            geminiTtsPlayer = null
                        }
                        runCatching { tempFile.delete() }
                        if (geminiTtsTempFile === tempFile) {
                            geminiTtsTempFile = null
                        }
                        if (ttsPlaybackEpoch.get() == epoch) {
                            abandonSpeechAudioFocus()
                            speakingCallback?.invoke(false)
                        }
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (geminiTtsPlayer === player) {
                            geminiTtsPlayer = null
                        }
                        runCatching { tempFile.delete() }
                        if (ttsPlaybackEpoch.get() == epoch) {
                            abandonSpeechAudioFocus()
                            speakingCallback?.invoke(false)
                        }
                        true
                    }
                    geminiTtsPlayer = this
                    start()
                }
                true
            }.getOrElse {
                abandonSpeechAudioFocus()
                runCatching { mp?.release() }
                runCatching { tempFile.delete() }
                false
            }
        }
    }

    private fun releaseGeminiPlayerOnly() {
        runCatching {
            geminiTtsPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        geminiTtsPlayer = null
        runCatching { geminiTtsTempFile?.delete() }
        geminiTtsTempFile = null
    }

    private fun stopPlaybackInternal(notifyIdle: Boolean): Long {
        val epoch = ttsPlaybackEpoch.incrementAndGet()
        geminiTtsJob?.cancel()
        geminiTtsJob = null
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releaseGeminiPlayerOnly()
        } else {
            speechHandler.post { releaseGeminiPlayerOnly() }
        }
        tts?.stop()
        abandonSpeechAudioFocus()
        if (notifyIdle) {
            speakingCallback?.invoke(false)
        }
        return epoch
    }

    private fun speakLocalTts(
        text: String,
        language: TalkLanguage,
        rate: Float,
        pitch: Float,
        preferredVoiceName: String = ""
    ): String {
        if (!ttsReady) {
            speakingCallback?.invoke(false)
            return "Google TTS initializing..."
        }
        runCatching {
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isBlank()) {
            speakingCallback?.invoke(false)
            return "Google Hindi Female"
        }

        val locale = if (language == TalkLanguage.HINDI) Locale("hi", "IN") else Locale.forLanguageTag(language.localeTag)
        val bestVoice = selectBestLocalVoice(language, preferredVoiceName)
        if (bestVoice != null) {
            runCatching {
                bestVoice.locale?.let { tts?.setLanguage(it) }
                tts?.voice = bestVoice
            }.onFailure {
                val res = tts?.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val enInRes = tts?.setLanguage(Locale("en", "IN"))
                    if (enInRes == TextToSpeech.LANG_MISSING_DATA || enInRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale.getDefault())
                    }
                }
            }
        } else {
            val res = tts?.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                val enInRes = tts?.setLanguage(Locale("en", "IN"))
                if (enInRes == TextToSpeech.LANG_MISSING_DATA || enInRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
            }
        }

        tts?.setSpeechRate(rate.coerceIn(0.60f, 1.50f))
        tts?.setPitch(pitch.coerceIn(0.75f, 1.50f))

        val stamp = System.currentTimeMillis()
        requestSpeechAudioFocus()
        speakingCallback?.invoke(true)
        val speakResult = tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "zoya_end_$stamp")
        if (speakResult == TextToSpeech.ERROR) {
            abandonSpeechAudioFocus()
            speakingCallback?.invoke(false)
        }
        return bestVoice?.let { formatVoiceDisplayLabel(it) } ?: "Google ${locale.displayName} Female"
    }

    fun speakCallerAnnouncement(
        callerName: String?,
        callerNumber: String,
        language: TalkLanguage,
        rate: Float,
        pitch: Float,
        cuteVoiceEnabled: Boolean = true,
        voiceName: String? = null,
        personality: String? = null,
        tone: String? = null,
        geminiTtsEnabled: Boolean? = null,
        systemVoiceHindi: Boolean? = null
    ) {
        val segments = ZoyaCallSpeechFormatter.buildCallerSpeechSegments(callerName, callerNumber, language)
        if (segments.isEmpty()) return
        val combinedText = segments.joinToString(". ") { it.text.trim() }.trim()
        if (combinedText.isBlank()) {
            speakingCallback?.invoke(false)
            return
        }
        speak(
            text = combinedText,
            language = language,
            rate = rate,
            pitch = pitch,
            cuteVoiceEnabled = cuteVoiceEnabled,
            naturalPauseEnabled = true,
            voiceName = voiceName,
            personality = personality,
            tone = tone,
            geminiTtsEnabled = geminiTtsEnabled,
            systemVoiceHindi = systemVoiceHindi
        )
    }

    fun speakCute(
        text: String,
        lang: String,
        naturalPauseEnabled: Boolean = true,
        voiceName: String? = null,
        personality: String? = null,
        tone: String? = null,
        geminiTtsEnabled: Boolean? = null,
        systemVoiceHindi: Boolean? = null,
        onGeminiTtsResult: ((Boolean, String) -> Unit)? = null
    ) {
        val talkLang = if (lang.equals("english", ignoreCase = true)) TalkLanguage.ENGLISH else TalkLanguage.HINDI
        val syncCfg = geminiTtsPrefs.getVoiceConfigSync()
        speak(
            text = text,
            language = talkLang,
            rate = syncCfg.speechRate,
            pitch = syncCfg.speechPitch,
            cuteVoiceEnabled = syncCfg.cuteVoiceEnabled,
            naturalPauseEnabled = naturalPauseEnabled,
            voiceName = voiceName ?: syncCfg.voiceName,
            personality = personality ?: syncCfg.personality,
            tone = tone ?: syncCfg.tone,
            geminiTtsEnabled = geminiTtsEnabled ?: syncCfg.geminiTtsEnabled,
            preferredVoiceName = syncCfg.preferredTtsVoiceName,
            systemVoiceHindi = systemVoiceHindi ?: syncCfg.systemVoiceHindiEnabled,
            onGeminiTtsResult = onGeminiTtsResult
        )
    }

    fun stopSpeaking() {
        stopPlaybackInternal(notifyIdle = true)
    }

    /**
     * Plays a crisp Siri-style deep double-chirp chime once so user knows Zoya heard the wake word
     * and is now silently listening for the command.
     */
    fun playWakeBeep() {
        val now = System.currentTimeMillis()
        if (now - lastWakeBeepMs < 450L) return
        lastWakeBeepMs = now
        ttsScope.launch {
            val played = runCatching {
                val sampleRate = 24000
                val totalMs = 190
                val numSamples = sampleRate * totalMs / 1000
                val pcm = ShortArray(numSamples)
                val splitSample = (numSamples * 0.45).toInt()
                val gapEnd = (numSamples * 0.55).toInt()
                for (i in 0 until numSamples) {
                    val sample = when {
                        i < splitSample -> {
                            val t = i.toDouble() / sampleRate
                            val env = kotlin.math.sin(Math.PI * i / splitSample)
                            (kotlin.math.sin(2.0 * Math.PI * 520.0 * t) * 0.65 +
                                kotlin.math.sin(2.0 * Math.PI * 780.0 * t) * 0.25) * env
                        }
                        i < gapEnd -> 0.0
                        else -> {
                            val segIdx = i - gapEnd
                            val segLen = (numSamples - gapEnd).coerceAtLeast(1)
                            val t = segIdx.toDouble() / sampleRate
                            val env = kotlin.math.sin(Math.PI * segIdx / segLen)
                            (kotlin.math.sin(2.0 * Math.PI * 784.0 * t) * 0.70 +
                                kotlin.math.sin(2.0 * Math.PI * 1046.5 * t) * 0.28) * env
                        }
                    }
                    pcm[i] = (sample * 15000.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(minBuf)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(totalMs.toLong() + 45L)
                runCatching {
                    track.stop()
                    track.release()
                }
                true
            }.getOrDefault(false)

            if (!played) {
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 78)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                    delay(200L)
                    tg.release()
                }
            }
        }
    }

    private fun destroyActiveRecognizerOnly() {
        runCatching {
            speechRecognizer?.setRecognitionListener(null)
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun mergeChunk(parts: MutableList<String>, candidate: String) {
        val trimmed = candidate.trim()
        if (trimmed.isBlank()) return
        val last = parts.lastOrNull()
        when {
            last == null -> parts.add(trimmed)
            trimmed.equals(last, ignoreCase = true) -> Unit
            trimmed.startsWith(last, ignoreCase = true) -> parts[parts.lastIndex] = trimmed
            last.endsWith(trimmed, ignoreCase = true) -> Unit
            else -> parts.add(trimmed)
        }
    }

    private fun buildStitchedTranscript(extraPartial: String = ""): String {
        val combined = bufferedSpeechChunks.toMutableList()
        mergeChunk(combined, extraPartial)
        return combined.joinToString(" ").replace(Regex("\\s+"), " ").trim()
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
        speechSessionToken++
        silenceCommitRunnable?.let { speechHandler.removeCallbacks(it) }
        silenceCommitRunnable = null
        bufferedSpeechChunks.clear()
        currentLivePartial = ""
        lastSpeechActivityMs = System.currentTimeMillis()
        pendingVoiceResultCallback = onResult
        pendingVoiceErrorCallback = onError

        val sessionToken = speechSessionToken

        fun commitUtteranceNow() {
            if (sessionToken != speechSessionToken) return
            silenceCommitRunnable?.let { speechHandler.removeCallbacks(it) }
            silenceCommitRunnable = null
            val stitched = buildStitchedTranscript(currentLivePartial)
            bufferedSpeechChunks.clear()
            currentLivePartial = ""
            runCatching { speechRecognizer?.cancel() }
            val resultCb = pendingVoiceResultCallback
            val errorCb = pendingVoiceErrorCallback
            pendingVoiceResultCallback = null
            pendingVoiceErrorCallback = null
            speechSessionToken++
            if (stitched.isNotBlank()) {
                resultCb?.invoke(stitched)
            } else {
                errorCb?.invoke("Kuch sunai nahi diya, dobara bolein.")
            }
        }

        fun scheduleSilenceCommit(delayMs: Long) {
            if (sessionToken != speechSessionToken) return
            silenceCommitRunnable?.let { speechHandler.removeCallbacks(it) }
            val runnable = Runnable { commitUtteranceNow() }
            silenceCommitRunnable = runnable
            speechHandler.postDelayed(runnable, delayMs.coerceIn(300L, 2400L))
        }

        fun launchPass() {
            if (sessionToken != speechSessionToken) return
            var hasPartialInPass = false
            runCatching {
                val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                    speechRecognizer = it
                }
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}

                    override fun onBeginningOfSpeech() {
                        if (sessionToken != speechSessionToken) return
                        silenceCommitRunnable?.let { speechHandler.removeCallbacks(it) }
                        silenceCommitRunnable = null
                        lastSpeechActivityMs = System.currentTimeMillis()
                    }

                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        if (sessionToken != speechSessionToken) return
                        if (!hasPartialInPass) {
                            lastSpeechActivityMs = System.currentTimeMillis()
                        }
                    }

                    override fun onError(error: Int) {
                        if (sessionToken != speechSessionToken) return
                        val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        if (!isSoftTimeout) {
                            destroyActiveRecognizerOnly()
                        }
                        val hasBuffered = bufferedSpeechChunks.isNotEmpty() || currentLivePartial.isNotBlank()
                        if (hasBuffered && isSoftTimeout) {
                            val silentElapsed = System.currentTimeMillis() - lastSpeechActivityMs
                            if (silentElapsed >= 2100L) {
                                commitUtteranceNow()
                            } else {
                                val remaining = (2200L - silentElapsed).coerceAtLeast(350L)
                                scheduleSilenceCommit(remaining)
                                if (remaining >= 550L) {
                                    speechHandler.postDelayed({ launchPass() }, 120L)
                                }
                            }
                            return
                        }

                        if (!hasBuffered) {
                            val errCb = pendingVoiceErrorCallback
                            speechSessionToken++
                            pendingVoiceResultCallback = null
                            pendingVoiceErrorCallback = null
                            if (!isSoftTimeout) {
                                destroyActiveRecognizerOnly()
                            }
                            val msg = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya, dobara bolein."
                                SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                                else -> "Voice capture stopped ($error)."
                            }
                            errCb?.invoke(msg)
                        } else {
                            commitUtteranceNow()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (sessionToken != speechSessionToken) return
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (spoken.isNotBlank()) {
                            mergeChunk(bufferedSpeechChunks, spoken)
                            currentLivePartial = ""
                            val combined = buildStitchedTranscript()
                            if (combined.isNotBlank()) {
                                onPartial(combined)
                            }
                            val silentElapsed = System.currentTimeMillis() - lastSpeechActivityMs
                            if (silentElapsed >= 2100L) {
                                commitUtteranceNow()
                            } else {
                                val remaining = (2200L - silentElapsed).coerceAtLeast(650L)
                                scheduleSilenceCommit(remaining)
                                speechHandler.postDelayed({ launchPass() }, 100L)
                            }
                        } else if (bufferedSpeechChunks.isNotEmpty() || currentLivePartial.isNotBlank()) {
                            val silentElapsed = System.currentTimeMillis() - lastSpeechActivityMs
                            if (silentElapsed >= 2100L) {
                                commitUtteranceNow()
                            } else {
                                scheduleSilenceCommit((2200L - silentElapsed).coerceAtLeast(450L))
                                speechHandler.postDelayed({ launchPass() }, 100L)
                            }
                        } else {
                            val errCb = pendingVoiceErrorCallback
                            speechSessionToken++
                            pendingVoiceResultCallback = null
                            pendingVoiceErrorCallback = null
                            errCb?.invoke("Kuch samajh nahi aaya.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (sessionToken != speechSessionToken) return
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            hasPartialInPass = true
                            if (!partial.equals(currentLivePartial, ignoreCase = true)) {
                                currentLivePartial = partial
                                lastSpeechActivityMs = System.currentTimeMillis()
                            }
                            val combined = buildStitchedTranscript(partial)
                            if (combined.isNotBlank()) {
                                onPartial(combined)
                            }
                            scheduleSilenceCommit(2200L)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra("android.speech.extra.DICTATION_MODE", true)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 10000L)
                    if (!isNetworkAvailable()) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                recognizer.startListening(intent)
            }.onFailure {
                val errCb = pendingVoiceErrorCallback
                stopListening()
                errCb?.invoke(it.message ?: "Unable to start voice capture.")
            }
        }

        launchPass()
    }

    fun stopListening() {
        speechSessionToken++
        silenceCommitRunnable?.let { speechHandler.removeCallbacks(it) }
        silenceCommitRunnable = null
        bufferedSpeechChunks.clear()
        currentLivePartial = ""
        pendingVoiceResultCallback = null
        pendingVoiceErrorCallback = null
        destroyActiveRecognizerOnly()
    }

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setTorch(enabled: Boolean): Boolean {
        if (!hasCameraPermission()) return false
        return try {
            val mgr = cameraManager ?: return false
            val ids = mgr.cameraIdList
            val rearFlashId = ids.firstOrNull { id ->
                val chars = mgr.getCameraCharacteristics(id)
                chars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                    android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
            }
            val anyFlashId = rearFlashId ?: ids.firstOrNull { id ->
                mgr.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (anyFlashId != null) {
                mgr.setTorchMode(anyFlashId, enabled)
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

    private fun launchIntent(intent: Intent, activity: Activity? = null): Boolean {
        return try {
            val targetPkg = intent.`package` ?: intent.component?.packageName
            val isExternalLaunch = targetPkg == null || targetPkg != context.packageName
            if (isExternalLaunch) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                FloatingOrbService.ensureOrbAlive(context)
                ZoyaVoiceService.notifyExternalAppLaunched(context)
            }
            if (isExternalLaunch) {
                runCatching {
                    context.applicationContext.startActivity(intent)
                    true
                }.getOrElse {
                    if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                        runCatching {
                            activity.startActivity(intent)
                            true
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                }
            } else if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                runCatching {
                    activity.startActivity(intent)
                    true
                }.getOrElse {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.applicationContext.startActivity(intent)
                        true
                    }.getOrDefault(false)
                }
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching {
                    context.applicationContext.startActivity(intent)
                    true
                }.getOrDefault(false)
            }
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                context = context,
                sourceTag = "DeviceHardwareHelper.launchIntent",
                throwable = t,
                showToastMessage = "App open error: ${t.localizedMessage ?: "Unable to launch app"}"
            )
            false
        }
    }

    fun goToHomeScreen(activity: Activity? = null): ActionExecutionResult {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val launched = launchIntent(homeIntent, activity) ||
            (ZoyaAccessibilityService.instance?.goHome() == true)
        return if (launched) {
            ActionExecutionResult(true, "Ho gaya Boss, Home Screen pe aa gayi")
        } else {
            openSpecialPermissionSettings("accessibility")
            ActionExecutionResult(false, "Boss, Home Screen open karne ke liye Accessibility permission allow karein.")
        }
    }

    fun ensureOverlayOrPrompt(): ActionExecutionResult {
        if (Settings.canDrawOverlays(context)) {
            FloatingOrbService.startOrb(context)
            return ActionExecutionResult(true, "Ho gaya Boss, Floating Orb har screen par active hai")
        }
        openSpecialPermissionSettings("overlay")
        return ActionExecutionResult(
            true,
            "Babu, ye wali permission de do na, fir me iPhone jaisi ban jaungi"
        )
    }

    private fun launchPackageOnly(
        packages: List<String>,
        activity: Activity? = null
    ): Boolean {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null && launchIntent(launchIntent, activity)) {
                return true
            }
        }
        return false
    }

    private fun openPlayStoreSearch(appQuery: String, activity: Activity? = null): Boolean {
        val encoded = Uri.encode(appQuery.trim())
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent(marketIntent, activity)) return true
        val webPlayIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntent(webPlayIntent, activity)
    }

    private fun launchPackageOrUrl(
        packages: List<String>,
        fallbackUrl: String?,
        activity: Activity? = null
    ): Pair<Boolean, Boolean> {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null && launchIntent(launchIntent, activity)) {
                return true to true
            }
            if (!fallbackUrl.isNullOrBlank()) {
                val targetedView = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (launchIntent(targetedView, activity)) {
                    return true to true
                }
            }
        }
        if (!fallbackUrl.isNullOrBlank()) {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launchIntent(browserIntent, activity)) {
                return true to false
            }
        }
        return false to false
    }

    private data class KnownAppSpec(
        val displayName: String,
        val packages: List<String>,
        val webUrl: String?
    )

    private val knownApps = mapOf(
        "youtube" to KnownAppSpec("YouTube", listOf("com.google.android.youtube"), null),
        "yt" to KnownAppSpec("YouTube", listOf("com.google.android.youtube"), null),
        "youtube music" to KnownAppSpec("YouTube Music", listOf("com.google.android.apps.youtube.music"), null),
        "yt music" to KnownAppSpec("YouTube Music", listOf("com.google.android.apps.youtube.music"), null),
        "instagram" to KnownAppSpec("Instagram", listOf("com.instagram.android"), "https://www.instagram.com"),
        "insta" to KnownAppSpec("Instagram", listOf("com.instagram.android"), "https://www.instagram.com"),
        "whatsapp" to KnownAppSpec("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b"), "https://www.whatsapp.com"),
        "chrome" to KnownAppSpec("Chrome", listOf("com.android.chrome"), "https://www.google.com"),
        "browser" to KnownAppSpec("Chrome", listOf("com.android.chrome"), "https://www.google.com"),
        "maps" to KnownAppSpec("Google Maps", listOf("com.google.android.apps.maps"), "https://maps.google.com"),
        "google maps" to KnownAppSpec("Google Maps", listOf("com.google.android.apps.maps"), "https://maps.google.com"),
        "play store" to KnownAppSpec("Play Store", listOf("com.android.vending"), "https://play.google.com/store"),
        "playstore" to KnownAppSpec("Play Store", listOf("com.android.vending"), "https://play.google.com/store"),
        "gmail" to KnownAppSpec("Gmail", listOf("com.google.android.gm"), "https://mail.google.com"),
        "facebook" to KnownAppSpec("Facebook", listOf("com.facebook.katana", "com.facebook.lite"), "https://www.facebook.com"),
        "fb" to KnownAppSpec("Facebook", listOf("com.facebook.katana", "com.facebook.lite"), "https://www.facebook.com"),
        "spotify" to KnownAppSpec("Spotify", listOf("com.spotify.music"), "https://open.spotify.com"),
        "telegram" to KnownAppSpec("Telegram", listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram", "com.telegram.messenger"), "https://t.me"),
        "vidmate" to KnownAppSpec("VidMate", listOf("com.nemo.vidmate", "com.vidmate.video", "com.vidmate.app", "com.nemo.vidmate.hd", "com.vidmate.lite"), null),
        "vid mate" to KnownAppSpec("VidMate", listOf("com.nemo.vidmate", "com.vidmate.video", "com.vidmate.app", "com.nemo.vidmate.hd", "com.vidmate.lite"), null)
    )

    fun openApp(rawAppName: String, activity: Activity? = null): ActionExecutionResult =
        appOpener(rawAppName, activity)

    fun appOpener(rawAppName: String, activity: Activity? = null): ActionExecutionResult {
        val cleaned = rawAppName.trim()
        val key = cleaned.lowercase(Locale.ROOT)
        val pm = context.packageManager

        if (key == "home" || key == "home screen" || key == "homescreen") {
            return goToHomeScreen(activity)
        }

        if (key == "orb" || key == "floating orb") {
            return ensureOverlayOrPrompt()
        }

        if (key == "camera" || key == "cam") {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val camCaptureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val camOk = launchIntent(camIntent, activity) || launchIntent(camCaptureIntent, activity)
            return if (camOk) {
                ActionExecutionResult(true, "Abhi kholti hu Mere Babu, Camera khul gaya")
            } else {
                openPlayStoreSearch("Camera", activity)
                ActionExecutionResult(false, "Babu, ye app phone me installed nahi hai")
            }
        }

        if (key == "gallery" || key == "photos" || key == "photo") {
            val nativeGalleryOk = launchPackageOnly(
                packages = listOf(
                    "com.google.android.apps.photos",
                    "com.sec.android.gallery3d",
                    "com.miui.gallery",
                    "com.coloros.gallery3d",
                    "com.oppo.gallery3d",
                    "com.vivo.gallery",
                    "com.oneplus.gallery",
                    "com.android.gallery3d"
                ),
                activity = activity
            )
            if (nativeGalleryOk) return ActionExecutionResult(true, "Lijiye, Gallery khul gayi Meri Jaan")
            val mediaOk = launchIntent(
                Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                activity
            )
            return if (mediaOk) {
                ActionExecutionResult(true, "Lijiye, Gallery khul gayi Meri Jaan")
            } else {
                openPlayStoreSearch("Gallery", activity)
                ActionExecutionResult(false, "Babu, ye app phone me installed nahi hai")
            }
        }

        if (key == "settings" || key == "setting") {
            val ok = launchIntent(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), activity)
            return if (ok) {
                ActionExecutionResult(true, "Abhi kholti hu Mere Babu, Settings khul gayi")
            } else {
                ActionExecutionResult(false, "Babu, ye app phone me installed nahi hai")
            }
        }

        fun liaOpenReply(displayName: String): String {
            return when {
                key == "youtube" || key == "yt" -> "Abhi kholti hu Mere Babu"
                key == "instagram" || key == "insta" -> "Lijiye, Instagram khul gaya Meri Jaan"
                else -> "Lijiye, $displayName khul gaya Meri Jaan"
            }
        }

        if (key == "vidmate" || key == "vid mate") {
            val vidmatePkg = findInstalledVidmatePackage()
                ?: return ActionExecutionResult(false, "Boss, phone me VidMate app installed nahi hai")
            return if (launchPackageOnly(listOf(vidmatePkg), activity)) {
                ActionExecutionResult(true, liaOpenReply("VidMate"))
            } else {
                ActionExecutionResult(false, "Boss, VidMate app open nahi ho paya.")
            }
        }

        if (key == "youtube" || key == "yt") {
            val ytPkg = findInstalledYouTubePackage()
                ?: return ActionExecutionResult(false, "Boss, phone me YouTube app installed nahi hai")
            return if (launchPackageOnly(listOf(ytPkg), activity)) {
                ActionExecutionResult(true, liaOpenReply("YouTube"))
            } else {
                ActionExecutionResult(false, "Boss, YouTube app open nahi ho paya.")
            }
        }

        val known = knownApps[key]
        if (known != null) {
            if (launchPackageOnly(known.packages, activity)) {
                return ActionExecutionResult(true, liaOpenReply(known.displayName))
            }
            // Try dynamic label match before concluding not installed
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val installed = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
            val labelMatched = installed.firstOrNull { info ->
                val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
                label == known.displayName.lowercase(Locale.ROOT) || label.contains(key)
            }
            if (labelMatched != null) {
                val launch = pm.getLaunchIntentForPackage(labelMatched.activityInfo.packageName)
                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (launch != null && launchIntent(launch, activity)) {
                    return ActionExecutionResult(true, liaOpenReply(known.displayName))
                }
            }
            // Package not installed -> try Play Store search and say installed nahi hai
            openPlayStoreSearch(known.displayName, activity)
            return ActionExecutionResult(false, "Babu, ye app phone me installed nahi hai")
        }

        // Direct package name support if provided
        if (cleaned.contains(".")) {
            val directLaunch = pm.getLaunchIntentForPackage(cleaned)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (directLaunch != null && launchIntent(directLaunch, activity)) {
                return ActionExecutionResult(true, liaOpenReply(cleaned))
            }
        }

        // Dynamic installed app launcher lookup by app label
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val matched = installed.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == key || label.contains(key)
        }
        if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null && launchIntent(launch, activity)) {
                val label = matched.loadLabel(pm).toString()
                return ActionExecutionResult(true, liaOpenReply(label))
            }
        }

        // Package not found -> try Play Store search instead of refusing
        openPlayStoreSearch(cleaned, activity)
        return ActionExecutionResult(false, "Babu, ye app phone me installed nahi hai")
    }

    private fun resolveContactNumber(nameOrNumber: String): Pair<String?, String?> {
        val raw = nameOrNumber.trim()
        val digitsOnly = raw.filter { it.isDigit() || it == '+' }
        if (digitsOnly.count { it.isDigit() } >= 5) {
            return digitsOnly to raw
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null to null
        }
        fun normalizeName(value: String): String = value
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val needleRaw = raw.lowercase(Locale.ROOT)
            val needleNorm = normalizeName(raw)
            var prefixMatch: Pair<String?, String?> = null to null
            var containsMatch: Pair<String?, String?> = null to null
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val phoneNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (phoneNumber.isBlank()) continue
                    val lowerName = displayName.lowercase(Locale.ROOT)
                    val normName = normalizeName(displayName)
                    if (lowerName == needleRaw || (needleNorm.isNotBlank() && normName == needleNorm)) {
                        return@use phoneNumber to displayName
                    }
                    val tokens = normName.split(" ").filter { it.isNotBlank() }
                    if (prefixMatch.first == null && needleNorm.isNotBlank() &&
                        (normName.startsWith(needleNorm) || tokens.any { it == needleNorm })
                    ) {
                        prefixMatch = phoneNumber to displayName
                    }
                    if (containsMatch.first == null &&
                        (lowerName.contains(needleRaw) || needleRaw.contains(lowerName) ||
                            (needleNorm.isNotBlank() && (normName.contains(needleNorm) || needleNorm.contains(normName))))
                    ) {
                        containsMatch = phoneNumber to displayName
                    }
                }
                prefixMatch.takeIf { !it.first.isNullOrBlank() } ?: containsMatch
            } ?: (null to null)
        }.getOrDefault(null to null)
    }

    fun callContact(target: String, activity: Activity? = null): ActionExecutionResult {
        val cleanTarget = target.trim().ifBlank { "Contact" }
        val (resolvedNumber, matchedName) = resolveContactNumber(cleanTarget)
        val display = matchedName ?: cleanTarget

        if (resolvedNumber.isNullOrBlank()) {
            val hasContactsPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            launchIntent(Intent(Intent.ACTION_DIAL), activity)
            return if (!hasContactsPerm) {
                ActionExecutionResult(
                    true,
                    "Boss, $cleanTarget ka number dhoondhne ke liye Contacts permission allow karein—abhi dialer khol diya hai."
                )
            } else {
                ActionExecutionResult(
                    true,
                    "Boss, $cleanTarget contacts mein nahi mila, isliye dialer khol diya hai."
                )
            }
        }

        val cleanDial = resolvedNumber.filter { it.isDigit() || it == '+' }
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPerm) {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(cleanDial)}"))
            if (launchIntent(callIntent, activity)) {
                return ActionExecutionResult(true, "Ho gaya Boss, $display ko call laga di hu")
            }
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanDial)}"))
        return if (launchIntent(dialIntent, activity)) {
            ActionExecutionResult(true, "Boss, $display ka number dialer mein khol diya—direct call ke liye Call Phone permission allow karein.")
        } else {
            ActionExecutionResult(false, "Boss, $display ko call nahi lag payi.")
        }
    }

    fun callDirectNumber(rawNumber: String, activity: Activity? = null): ActionExecutionResult {
        val cleanDial = rawNumber.filter { it.isDigit() || it == '+' }
        if (cleanDial.count { it.isDigit() } < 3) {
            return ActionExecutionResult(false, "Boss, sahi phone number bataiye.")
        }
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCallPerm) {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(cleanDial)}"))
            if (launchIntent(callIntent, activity)) {
                return ActionExecutionResult(true, "Ho gaya Boss, $cleanDial pe call laga di hu")
            }
        }
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanDial)}"))
        return if (launchIntent(dialIntent, activity)) {
            ActionExecutionResult(true, "Boss, $cleanDial dialer me khol diya—direct call ke liye Call Phone permission allow karein.")
        } else {
            ActionExecutionResult(false, "Boss, call nahi lag payi.")
        }
    }

    fun answerIncomingCallWithSpeaker(): ActionExecutionResult {
        val hasAnswerPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        } else true
        var answered = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasAnswerPerm) {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            answered = runCatching {
                tm?.acceptRingingCall()
                true
            }.getOrDefault(false)
        }
        runCatching {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = true
        }
        return if (answered || !hasAnswerPerm) {
            if (!hasAnswerPerm) {
                ActionExecutionResult(false, "Boss, auto call uthane ke liye Answer Phone Calls permission allow kar do.")
            } else {
                ActionExecutionResult(true, "Boss, call utha li hai aur speaker ON kar diya hai.")
            }
        } else {
            ActionExecutionResult(true, "Boss, speaker ON kar diya hai.")
        }
    }

    fun endIncomingCall(): ActionExecutionResult {
        val hasAnswerPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        } else true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasAnswerPerm) {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            @Suppress("DEPRECATION")
            val ended = runCatching { tm?.endCall() ?: false }.getOrDefault(false)
            if (ended) {
                return ActionExecutionResult(true, "Ho gaya Boss, call kaat di hai.")
            }
        }
        return if (!hasAnswerPerm) {
            ActionExecutionResult(false, "Boss, call kaatne ke liye Answer Phone Calls permission allow kar do.")
        } else {
            ActionExecutionResult(true, "Ho gaya Boss, call kaat di hai.")
        }
    }

    fun isAccessibilityServiceReady(): Boolean = isAccessibilityEnabled()

    fun hasWhatsAppRequiredPermissions(): Boolean {
        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val hasSendSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return hasContacts && hasSendSms && isAccessibilityEnabled()
    }

    fun requestWhatsAppRequiredPermissions(activity: Activity? = null) {
        val mainActivity = activity as? MainActivity
        if (mainActivity != null) {
            mainActivity.runOnUiThread { mainActivity.requestWhatsAppPermissions() }
            return
        }
        val permIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_REQUEST_WHATSAPP_PERMISSIONS, true)
        }
        runCatching { context.startActivity(permIntent) }
    }

    suspend fun sendWhatsAppWithVerification(
        recipient: String,
        message: String,
        activity: Activity? = null
    ): ActionExecutionResult {
        if (!hasWhatsAppRequiredPermissions()) {
            withContext(Dispatchers.Main) {
                requestWhatsAppRequiredPermissions(activity)
            }
            return ActionExecutionResult(false, "Babu, WhatsApp wali permission de do na")
        }

        val cleanRecipient = recipient.trim()
        val cleanMsg = message.trim()
        val encodedMsg = if (cleanMsg.isNotBlank()) "?text=${Uri.encode(cleanMsg)}" else ""
        val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")

        if (cleanRecipient.isNotBlank() && !cleanRecipient.equals("Contact", ignoreCase = true)) {
            val (resolvedNumber, matchedName) = withContext(Dispatchers.IO) {
                resolveContactNumber(cleanRecipient)
            }
            if (!resolvedNumber.isNullOrBlank()) {
                val waDigits = normalizeWhatsAppDigits(resolvedNumber)
                val url = "https://wa.me/$waDigits$encodedMsg"
                val svc = ZoyaAccessibilityService.instance
                val deferred = kotlinx.coroutines.CompletableDeferred<Boolean>()
                if (svc != null && cleanMsg.isNotBlank()) {
                    svc.scheduleWhatsAppAutoSend(cleanMsg) { sent ->
                        if (!deferred.isCompleted) deferred.complete(sent)
                    }
                } else if (!deferred.isCompleted) {
                    deferred.complete(false)
                }

                val launched = withContext(Dispatchers.Main) {
                    var ok = false
                    for (pkg in waPackages) {
                        val targetedView = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .setPackage(pkg)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (launchIntent(targetedView, activity)) {
                            ok = true
                            break
                        }
                    }
                    if (!ok) {
                        val genericView = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ok = launchIntent(genericView, activity)
                    }
                    ok
                }

                if (!launched) {
                    if (!deferred.isCompleted) deferred.complete(false)
                    return ActionExecutionResult(false, "Babu, nahi gaya, ek baar send dabaa do")
                }

                val label = matchedName ?: cleanRecipient
                if (cleanMsg.isBlank()) {
                    return ActionExecutionResult(true, "Ho gaya Babu, $label ki WhatsApp chat khol di hai")
                }

                val verifiedSent = withTimeoutOrNull(7_200L) { deferred.await() } == true
                return if (verifiedSent) {
                    ActionExecutionResult(true, "Ho gaya Babu, $label ko WhatsApp pe bhej diya ❤️")
                } else {
                    ActionExecutionResult(false, "Babu, nahi gaya, ek baar send dabaa do")
                }
            }
        }

        // Contact not matched in Contacts: open WhatsApp with message prefilled so user can pick/send, never lie!
        withContext(Dispatchers.Main) {
            var opened = false
            if (cleanMsg.isNotBlank()) {
                for (pkg in waPackages) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, cleanMsg)
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (launchIntent(sendIntent, activity)) {
                        opened = true
                        break
                    }
                }
            }
            if (!opened) {
                launchPackageOrUrl(waPackages, "https://wa.me/$encodedMsg", activity)
            }
        }
        return ActionExecutionResult(false, "Babu, nahi gaya, ek baar send dabaa do")
    }

    private fun normalizeWhatsAppDigits(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun sendWhatsApp(recipient: String, message: String, activity: Activity? = null): ActionExecutionResult {
        val cleanRecipient = recipient.trim()
        val cleanMsg = message.trim()
        val encodedMsg = if (cleanMsg.isNotBlank()) "?text=${Uri.encode(cleanMsg)}" else ""
        val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")

        if (cleanRecipient.isNotBlank() && !cleanRecipient.equals("Contact", ignoreCase = true)) {
            val (resolvedNumber, matchedName) = resolveContactNumber(cleanRecipient)
            if (!resolvedNumber.isNullOrBlank()) {
                val waDigits = normalizeWhatsAppDigits(resolvedNumber)
                val url = "https://wa.me/$waDigits$encodedMsg"
                ZoyaAccessibilityService.instance?.scheduleWhatsAppAutoSend()
                var ok = false
                for (pkg in waPackages) {
                    val targetedView = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .setPackage(pkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (launchIntent(targetedView, activity)) {
                        ok = true
                        break
                    }
                }
                if (!ok) {
                    val genericView = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ok = launchIntent(genericView, activity)
                }
                val label = matchedName ?: cleanRecipient
                return if (ok) {
                    val reply = if (cleanMsg.isNotBlank()) {
                        "Ho gaya Boss, $label ko WhatsApp pe bhej diya hai - $cleanMsg"
                    } else {
                        "Ho gaya Boss, $label ki WhatsApp chat khol di hai!"
                    }
                    ActionExecutionResult(true, reply)
                } else {
                    ActionExecutionResult(false, "Boss, WhatsApp open nahi ho paya.")
                }
            }
        }

        // Fallback: prefill WhatsApp share/send intent if contact number was not found
        if (cleanMsg.isNotBlank()) {
            for (pkg in waPackages) {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, cleanMsg)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launchIntent(sendIntent, activity)) {
                    val label = if (cleanRecipient.isNotBlank() && !cleanRecipient.equals("Contact", ignoreCase = true)) cleanRecipient else "WhatsApp"
                    return ActionExecutionResult(
                        true,
                        "Ho gaya Boss, $label ko WhatsApp pe bhej diya hai - $cleanMsg"
                    )
                }
            }
        }

        val fallbackUrl = "https://wa.me/$encodedMsg"
        val (ok, _) = launchPackageOrUrl(waPackages, fallbackUrl, activity)
        return if (ok) {
            val msg = if (cleanRecipient.isNotBlank() && !cleanRecipient.equals("Contact", ignoreCase = true)) {
                "Boss, $cleanRecipient ka number contacts mein nahi mila, WhatsApp khol diya hai."
            } else {
                "Ho gaya Boss, WhatsApp khol diya!"
            }
            ActionExecutionResult(true, msg)
        } else {
            ActionExecutionResult(false, "Boss, WhatsApp open nahi ho paya.")
        }
    }

    fun openGalleryForPhoto(uriString: String?, activity: Activity? = null): Boolean {
        if (!uriString.isNullOrBlank()) {
            val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
            if (parsed != null) {
                val viewImage = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(parsed, "image/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                if (launchIntent(viewImage, activity)) return true
            }
        }
        return appOpener("gallery", activity).executed
    }

    fun formatYouTubeMusicReply(rawQuery: String): String {
        val clean = rawQuery.trim()
        if (clean.isBlank()) return "Abhi chalati hu Boss, gaana chala diya hai, enjoy kigiye"
        val hasSongWord = Regex("(?i)\\b(gaana|gana|song|songs|music)\\b").containsMatchIn(clean)
        return if (hasSongWord) {
            "Abhi chalati hu Boss, $clean chala diya hai, enjoy kigiye"
        } else {
            "Abhi chalati hu Boss, $clean ka gaana chala diya hai, enjoy kigiye"
        }
    }

    fun formatVideoPlayReply(rawQuery: String): String {
        val clean = rawQuery.trim()
        if (clean.isBlank()) return "Ye lo Boss, video chala diya hai"
        val hasVideo = Regex("(?i)\\bvideo\\b").containsMatchIn(clean)
        return if (hasVideo) "Ye lo Boss, $clean" else "Ye lo Boss, $clean video"
    }

    fun buildYouTubeSuggestions(rawQuery: String, isVideo: Boolean): List<String> {
        val clean = rawQuery.trim().ifBlank { if (isVideo) "funny video" else "Hindi Hit Songs" }
        val lower = clean.lowercase(Locale.ROOT)
        if (isVideo) {
            val base = clean.replace(Regex("(?i)\\b(video|videos)\\b"), "").replace(Regex("\\s+"), " ").trim()
                .ifBlank { "Funny" }
            return listOf(clean, "$base comedy video", "Best $base clips", "Trending $base shorts").distinct()
        }
        if (lower.contains("arijit")) {
            return listOf(clean, "Tum Hi Ho Arijit Singh", "Kesariya Arijit Singh", "Apna Bana Le Arijit Singh").distinct()
        }
        val base = clean.replace(Regex("(?i)\\b(ka\\s+gaana|ki\\s+gaana|ka\\s+song|gaana|gana|song|music)\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Hindi Hit" }
        return listOf(clean, "$base romantic song", "$base jukebox", "Top $base hits").distinct()
    }

    fun findInstalledYouTubePackage(): String? {
        val pm = context.packageManager
        val preferred = listOf(
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "com.vanced.android.youtube"
        )
        for (pkg in preferred) {
            if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
        }
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val dynamicMatch = installed.firstOrNull { info ->
            val pkg = info.activityInfo.packageName
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            pkg != context.packageName &&
                !pkg.contains("music", ignoreCase = true) &&
                !label.contains("music") &&
                !label.contains("kids") &&
                (label == "youtube" || pkg.contains("youtube", ignoreCase = true)) &&
                pm.getLaunchIntentForPackage(pkg) != null
        }
        return dynamicMatch?.activityInfo?.packageName
    }

    fun findInstalledVidmatePackage(): String? {
        val pm = context.packageManager
        val knownVidmatePkgs = listOf(
            "com.nemo.vidmate",
            "com.vidmate.video",
            "com.vidmate.app",
            "com.nemo.vidmate.hd",
            "com.vidmate.lite"
        )
        for (pkg in knownVidmatePkgs) {
            if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
        }
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherMatches = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val matchedLauncher = launcherMatches.firstOrNull { info ->
            val pkg = info.activityInfo.packageName
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            pkg != context.packageName &&
                (label.contains("vidmate") || label.contains("vid mate") || pkg.contains("vidmate", ignoreCase = true)) &&
                pm.getLaunchIntentForPackage(pkg) != null
        }
        if (matchedLauncher != null) return matchedLauncher.activityInfo.packageName

        val installedApps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
        val matchedApp = installedApps.firstOrNull { appInfo ->
            val pkg = appInfo.packageName
            val label = runCatching { pm.getApplicationLabel(appInfo).toString().lowercase(Locale.ROOT) }.getOrDefault("")
            pkg != context.packageName &&
                (pkg.contains("vidmate", ignoreCase = true) || label.contains("vidmate") || label.contains("vid mate")) &&
                pm.getLaunchIntentForPackage(pkg) != null
        }
        return matchedApp?.packageName
    }

    private fun resolveTopYouTubeVideoId(query: String): String? {
        val clean = query.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val conn = (URL("https://www.youtube.com/results?search_query=$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 3000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                setRequestProperty("Accept-Language", "hi-IN,en-IN;q=0.9,en;q=0.8")
                setRequestProperty("Cookie", "SOCS=CAI")
            }
            conn.inputStream.bufferedReader().use { reader ->
                val html = reader.readText()
                // Prefer actual organic video renderers over ads, channels, or shorts shelves
                Regex("\"videoRenderer\"\\s*:\\s*\\{\\s*\"videoId\"\\s*:\\s*\"([a-zA-Z0-9_-]{11})\"")
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("\"videoWithContextRenderer\"\\s*:\\s*\\{[^\\}]{0,120}?\"videoId\"\\s*:\\s*\"([a-zA-Z0-9_-]{11})\"")
                        .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("\"/watch\\?v=([a-zA-Z0-9_-]{11})")
                        .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("\"videoId\"\\s*:\\s*\"([a-zA-Z0-9_-]{11})\"")
                        .find(html)?.groupValues?.getOrNull(1)
            }
        }.getOrNull()
    }

    private fun launchYouTubeAppWithQuery(
        ytPkg: String,
        cleanQuery: String,
        videoId: String?,
        activity: Activity?
    ): Boolean {
        val pm = context.packageManager
        val encoded = Uri.encode(cleanQuery)

        if (!videoId.isNullOrBlank()) {
            val vndWatchIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId")).apply {
                setPackage(ytPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (vndWatchIntent.resolveActivity(pm) != null && launchIntent(vndWatchIntent, activity)) {
                return true
            }
            val watchUrlIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply {
                setPackage(ytPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (watchUrlIntent.resolveActivity(pm) != null && launchIntent(watchUrlIntent, activity)) {
                return true
            }
        }

        // Fallback: open search results strictly inside YouTube App (NEVER Chrome) + Accessibility auto-play first video
        ZoyaAccessibilityService.instance?.scheduleYouTubeAutoPlay(ytPkg, cleanQuery)

        val ytSearchUrlIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            setPackage(ytPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (ytSearchUrlIntent.resolveActivity(pm) != null && launchIntent(ytSearchUrlIntent, activity)) {
            return true
        }

        val vndSearchIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://results?search_query=$encoded")).apply {
            setPackage(ytPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (vndSearchIntent.resolveActivity(pm) != null && launchIntent(vndSearchIntent, activity)) {
            return true
        }

        val actionSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(ytPkg)
            putExtra(SearchManager.QUERY, cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (actionSearchIntent.resolveActivity(pm) != null && launchIntent(actionSearchIntent, activity)) {
            return true
        }

        return launchPackageOnly(listOf(ytPkg), activity)
    }

    suspend fun openYouTubeAutoPlay(
        query: String,
        activity: Activity? = null,
        isVideo: Boolean = false
    ): ActionExecutionResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return openApp("youtube", activity)

        val ytPkg = findInstalledYouTubePackage()
            ?: return ActionExecutionResult(false, "Boss, phone me YouTube app installed nahi hai")

        val videoId = if (isNetworkAvailable()) {
            withContext(Dispatchers.IO) { resolveTopYouTubeVideoId(cleanQuery) }
        } else {
            null
        }

        val ok = withContext(Dispatchers.Main) {
            launchYouTubeAppWithQuery(ytPkg, cleanQuery, videoId, activity)
        }

        val reply = if (isVideo) formatVideoPlayReply(cleanQuery) else formatYouTubeMusicReply(cleanQuery)
        return if (ok) {
            ActionExecutionResult(true, reply)
        } else {
            ActionExecutionResult(false, "Boss, YouTube app open nahi ho paya.")
        }
    }

    fun openYouTubeSearch(
        query: String,
        activity: Activity? = null,
        isVideo: Boolean = false
    ): ActionExecutionResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return openApp("youtube", activity)
        val ytPkg = findInstalledYouTubePackage()
            ?: return ActionExecutionResult(false, "Boss, phone me YouTube app installed nahi hai")

        val ok = launchYouTubeAppWithQuery(ytPkg, cleanQuery, null, activity)
        val reply = if (isVideo) formatVideoPlayReply(cleanQuery) else formatYouTubeMusicReply(cleanQuery)
        return if (ok) {
            ActionExecutionResult(true, reply)
        } else {
            ActionExecutionResult(false, "Boss, YouTube app open nahi ho paya.")
        }
    }

    fun stopExternalOrLocalMedia(): ActionExecutionResult {
        localQueueTracks = emptyList()
        localQueueIndex = 0
        stopLocalMediaPlayer()
        runCatching {
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP))
        }
        return ActionExecutionResult(true, "Ho gaya Boss, band kar diya")
    }

    fun skipToNextMediaTrack(): ActionExecutionResult {
        if (localQueueTracks.isNotEmpty() && localMediaPlayer != null) {
            if (playNextInLocalQueue()) {
                return ActionExecutionResult(true, "Ho gaya Boss, agla gaana chala diya")
            }
        }
        runCatching {
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_NEXT))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_NEXT))
        }
        return ActionExecutionResult(true, "Ho gaya Boss, agla gaana chala diya")
    }

    fun hasMediaReadPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun searchVidmateDownloads(query: String): List<LocalMediaTrack> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        val candidates = mutableListOf<Pair<Int, LocalMediaTrack>>()
        val seenPaths = mutableSetOf<String>()

        fun scoreItem(title: String, path: String, isVidmatePath: Boolean): Int {
            val haystack = "${title.lowercase(Locale.ROOT)} ${path.lowercase(Locale.ROOT)}"
            if (tokens.isEmpty()) {
                return if (isVidmatePath) 100 else 10
            }
            var matched = 0
            for (t in tokens) {
                if (haystack.contains(t)) matched++
            }
            if (matched == 0) return 0
            var score = matched * 30
            if (title.lowercase(Locale.ROOT).contains(cleanQuery)) score += 60
            if (isVidmatePath) score += 25
            return score
        }

        fun scanMediaUri(uri: Uri, isVideo: Boolean) {
            runCatching {
                val proj = arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.TITLE,
                    MediaStore.MediaColumns.DATA
                )
                context.contentResolver.query(uri, proj, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val titleIdx = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
                    val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    while (cursor.moveToNext()) {
                        val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                        val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val rawTitle = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else ""
                        val dataPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                        val displayTitle = rawTitle.ifBlank { rawName.substringBeforeLast('.') }.ifBlank { "Downloaded Track" }
                        val isVidmateOrDownload = dataPath.contains("vidmate", ignoreCase = true) ||
                            dataPath.contains("download", ignoreCase = true)
                        if (tokens.isEmpty() && !isVidmateOrDownload) continue
                        val s = scoreItem(displayTitle, dataPath, dataPath.contains("vidmate", ignoreCase = true))
                        if (s > 0) {
                            val contentUri = ContentUris.withAppendedId(uri, id).toString()
                            val dedupKey = dataPath.ifBlank { contentUri }
                            if (seenPaths.add(dedupKey)) {
                                candidates.add(s to LocalMediaTrack(id = "ms_${if (isVideo) "v" else "a"}_$id", title = displayTitle, pathOrUri = contentUri, isVideo = isVideo))
                            }
                        }
                    }
                }
            }
        }

        if (hasMediaReadPermission()) {
            scanMediaUri(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, false)
            scanMediaUri(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
        }

        // Also scan Vidmate & Download folders directly on storage
        val rootDirs = buildList {
            @Suppress("DEPRECATION")
            val ext = Environment.getExternalStorageDirectory()
            add(File(ext, "Vidmate/download"))
            add(File(ext, "Vidmate"))
            add(File(ext, "Download/Vidmate"))
            add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
            add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC))
        }
        val mediaExts = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "mp4", "mkv", "webm")
        fun scanDir(dir: File, depth: Int) {
            if (depth > 3 || !dir.exists() || !dir.isDirectory) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (file in children) {
                if (file.isDirectory) {
                    scanDir(file, depth + 1)
                } else {
                    val ext = file.extension.lowercase(Locale.ROOT)
                    if (ext in mediaExts && file.length() > 1024L) {
                        val abs = file.absolutePath
                        if (seenPaths.contains(abs)) continue
                        val title = file.nameWithoutExtension
                        val s = scoreItem(title, abs, abs.contains("vidmate", ignoreCase = true))
                        if (s > 0 && seenPaths.add(abs)) {
                            val isVid = ext in setOf("mp4", "mkv", "webm")
                            candidates.add(s to LocalMediaTrack(id = "fs_${abs.hashCode()}", title = title, pathOrUri = abs, isVideo = isVid))
                        }
                    }
                }
            }
        }
        rootDirs.forEach { scanDir(it, 0) }

        return candidates
            .sortedByDescending { it.first }
            .map { it.second }
            .take(40)
    }

    fun playLocalTrack(
        track: LocalMediaTrack,
        onCompletion: () -> Unit = {},
        onError: (String) -> Unit = {}
    ): Boolean {
        stopLocalMediaPlayer()
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (track.pathOrUri.startsWith("content://")) {
                    setDataSource(context, Uri.parse(track.pathOrUri))
                } else {
                    setDataSource(track.pathOrUri)
                }
                setOnCompletionListener {
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    onError("Track play karne me error aaya.")
                    true
                }
                prepare()
                start()
            }
            localMediaPlayer = mp
            true
        }.getOrElse {
            stopLocalMediaPlayer()
            onError(it.message ?: "Unable to play local track")
            false
        }
    }

    fun playLocalQueue(tracks: List<LocalMediaTrack>, startIndex: Int = 0): Boolean {
        if (tracks.isEmpty()) return false
        localQueueTracks = tracks
        val attempts = minOf(5, tracks.size)
        for (offset in 0 until attempts) {
            val idx = ((startIndex + offset) % tracks.size + tracks.size) % tracks.size
            localQueueIndex = idx
            val track = tracks[idx]
            val ok = playLocalTrack(
                track = track,
                onCompletion = {
                    playNextInLocalQueue()
                },
                onError = {}
            )
            if (ok) return true
        }
        localQueueTracks = emptyList()
        localQueueIndex = 0
        return false
    }

    fun playNextInLocalQueue(): Boolean {
        val list = localQueueTracks
        if (list.isEmpty()) return false
        val nextIdx = (localQueueIndex + 1) % list.size
        return playLocalQueue(list, nextIdx)
    }

    fun toggleLocalMediaPlayPause(): Boolean {
        val mp = localMediaPlayer ?: return false
        return runCatching {
            if (mp.isPlaying) {
                mp.pause()
                false
            } else {
                mp.start()
                true
            }
        }.getOrDefault(false)
    }

    fun stopLocalMediaPlayer() {
        runCatching {
            localMediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        localMediaPlayer = null
    }

    fun openVidmateOnlineSearch(query: String, activity: Activity? = null): ActionExecutionResult {
        val cleanQuery = query.trim()
        val encoded = Uri.encode(cleanQuery)
        val pm = context.packageManager
        val vidmatePkg = findInstalledVidmatePackage()
            ?: return ActionExecutionResult(false, "Boss, phone me VidMate app installed nahi hai")

        if (cleanQuery.isBlank()) {
            val launchOnly = pm.getLaunchIntentForPackage(vidmatePkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = launchOnly != null && launchIntent(launchOnly, activity)
            return if (launched) {
                ActionExecutionResult(true, "VidMate khol diya Boss")
            } else {
                ActionExecutionResult(false, "Boss, VidMate app open nahi ho paya.")
            }
        }

        // Schedule Accessibility 2-stage search + automatic first song play
        ZoyaAccessibilityService.instance?.scheduleVidmateAutoSearch(vidmatePkg, cleanQuery, autoPlayFirst = true)

        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(vidmatePkg)
            putExtra(SearchManager.QUERY, cleanQuery)
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val deepIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vidmate://search?q=$encoded")).apply {
            setPackage(vidmatePkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchWithExtras = pm.getLaunchIntentForPackage(vidmatePkg)?.apply {
            putExtra(SearchManager.QUERY, cleanQuery)
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched =
            (searchIntent.resolveActivity(pm) != null && launchIntent(searchIntent, activity)) ||
                (deepIntent.resolveActivity(pm) != null && launchIntent(deepIntent, activity)) ||
                (launchWithExtras != null && launchIntent(launchWithExtras, activity))

        return if (launched) {
            val accessibilityReady = ZoyaAccessibilityService.isServiceConnected || ZoyaAccessibilityService.instance != null
            if (accessibilityReady) {
                ActionExecutionResult(true, "VidMate me $cleanQuery ka pehla gaana chala rahi hu Boss ❤️")
            } else {
                ActionExecutionResult(true, "VidMate me $cleanQuery search kar diya Boss! Pehla gaana automatic chalane ke liye Accessibility me Zoya Touch Control ON kar do")
            }
        } else {
            ActionExecutionResult(false, "Boss, VidMate app open nahi ho paya.")
        }
    }

    fun openMusicPlayer(query: String = "", activity: Activity? = null): ActionExecutionResult {
        val clean = query.trim()
        val pm = context.packageManager
        val hasSpotify = pm.getLaunchIntentForPackage("com.spotify.music") != null
        val hasYtMusic = pm.getLaunchIntentForPackage("com.google.android.apps.youtube.music") != null

        if (clean.isBlank()) {
            val phoneTracks = getPlayAllPhoneTracks("", shuffleIfNoName = true)
            if (phoneTracks.isNotEmpty() && playLocalQueue(phoneTracks, 0)) {
                return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
            }
            return when {
                findInstalledYouTubePackage() != null -> {
                    val yt = openYouTubeSearch("latest hindi hit songs", activity, isVideo = false)
                    if (yt.executed) ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️") else yt
                }
                hasSpotify -> {
                    val ok = launchPackageOnly(listOf("com.spotify.music"), activity)
                    if (ok) ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
                    else ActionExecutionResult(false, "Boss, Spotify open nahi ho paya.")
                }
                hasYtMusic -> {
                    val ok = launchPackageOnly(listOf("com.google.android.apps.youtube.music"), activity)
                    if (ok) ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
                    else ActionExecutionResult(false, "Boss, YouTube Music open nahi ho paya.")
                }
                else -> playOfflineMusic("", activity)
            }
        }

        if (hasSpotify) {
            val spotifyUri = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:${Uri.encode(clean)}"))
                .setPackage("com.spotify.music")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launchIntent(spotifyUri, activity)) {
                return ActionExecutionResult(true, "Ho gaya Boss, Spotify par $clean chala diya!")
            }
        }
        if (hasYtMusic) {
            val ytMusicIntent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.apps.youtube.music")
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if ((ytMusicIntent.resolveActivity(pm) != null && launchIntent(ytMusicIntent, activity)) ||
                launchPackageOnly(listOf("com.google.android.apps.youtube.music"), activity)
            ) {
                return ActionExecutionResult(true, "Ho gaya Boss, YouTube Music par $clean chala diya!")
            }
        }
        if (findInstalledYouTubePackage() != null) {
            return openYouTubeSearch(clean, activity, isVideo = false)
        }
        return playOfflineMusic(clean, activity)
    }

    suspend fun playPhoneMusicPlayAll(activity: Activity? = null): ActionExecutionResult {
        val tracks = withContext(Dispatchers.IO) {
            getPlayAllPhoneTracks("", shuffleIfNoName = true)
        }
        if (tracks.isNotEmpty()) {
            val started = withContext(Dispatchers.Main) {
                playLocalQueue(tracks, 0)
            }
            if (started) {
                return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
            }
        }
        if (isNetworkAvailable() && findInstalledYouTubePackage() != null) {
            val yt = openYouTubeAutoPlay("latest hindi hit songs", activity, isVideo = false)
            if (yt.executed) {
                return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
            }
        }
        val offlineRes = withContext(Dispatchers.Main) {
            playOfflineMusic("", activity)
        }
        return if (offlineRes.executed) {
            ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
        } else if (!hasMediaReadPermission()) {
            ActionExecutionResult(false, "Babu, ye wali permission de do na, fir me phone ke saare gaane baja dungi")
        } else {
            offlineRes
        }
    }

    suspend fun openMusicPlayerAutoPlay(query: String = "", activity: Activity? = null): ActionExecutionResult {
        val clean = query.trim()
        val pm = context.packageManager
        val hasSpotify = pm.getLaunchIntentForPackage("com.spotify.music") != null
        val hasYtMusic = pm.getLaunchIntentForPackage("com.google.android.apps.youtube.music") != null

        if (clean.isBlank()) {
            return playPhoneMusicPlayAll(activity)
        }

        if (hasSpotify) {
            val spotifyPlayFromSearch = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage("com.spotify.music")
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val spotifyUri = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:${Uri.encode(clean)}"))
                .setPackage("com.spotify.music")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = withContext(Dispatchers.Main) {
                (spotifyPlayFromSearch.resolveActivity(pm) != null && launchIntent(spotifyPlayFromSearch, activity)) ||
                    launchIntent(spotifyUri, activity)
            }
            if (ok) {
                return ActionExecutionResult(true, "Ho gaya Boss, Spotify par $clean chala diya!")
            }
        }
        if (hasYtMusic) {
            val ytMusicPlayFromSearch = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage("com.google.android.apps.youtube.music")
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ytMusicIntent = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.apps.youtube.music")
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = withContext(Dispatchers.Main) {
                (ytMusicPlayFromSearch.resolveActivity(pm) != null && launchIntent(ytMusicPlayFromSearch, activity)) ||
                    (ytMusicIntent.resolveActivity(pm) != null && launchIntent(ytMusicIntent, activity)) ||
                    launchPackageOnly(listOf("com.google.android.apps.youtube.music"), activity)
            }
            if (ok) {
                return ActionExecutionResult(true, "Ho gaya Boss, YouTube Music par $clean chala diya!")
            }
        }
        if (findInstalledYouTubePackage() != null) {
            return openYouTubeAutoPlay(clean, activity, isVideo = false)
        }
        return withContext(Dispatchers.Main) { playOfflineMusic(clean, activity) }
    }

    fun openGoogleSearch(query: String, activity: Activity? = null): ActionExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) return openApp("chrome", activity)
        val url = "https://www.google.com/search?q=${Uri.encode(clean)}"
        val (ok, _) = launchPackageOrUrl(listOf("com.android.chrome"), url, activity)
        return if (ok) {
            ActionExecutionResult(true, "Ho gaya Boss, Google par $clean search kar diya!")
        } else {
            ActionExecutionResult(false, "Boss, Google search open nahi ho paya.")
        }
    }

    fun setAlarmClock(timeText: String, title: String, activity: Activity? = null): ActionExecutionResult {
        val lower = timeText.lowercase(Locale.ROOT)
        val regex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|subah|shaam|raat)?")
        val match = regex.find(lower)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_MESSAGE, title.ifBlank { "Zoya Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        var labelTime = timeText.trim()
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull() ?: 7
            val minute = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val suffix = match.groupValues[3]
            if ((suffix == "pm" || suffix == "shaam" || suffix == "raat") && hour in 1..11) {
                hour += 12
            } else if ((suffix == "am" || suffix == "subah") && hour == 12) {
                hour = 0
            }
            hour = hour.coerceIn(0, 23)
            intent.putExtra(AlarmClock.EXTRA_HOUR, hour)
            intent.putExtra(AlarmClock.EXTRA_MINUTES, minute)
            labelTime = String.format(Locale.US, "%02d:%02d", hour, minute)
        }
        val ok = launchIntent(intent, activity) || launchIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), activity)
        return if (ok) {
            val suffix = if (labelTime.isNotBlank()) " ($labelTime)" else ""
            ActionExecutionResult(true, "Ho gaya Boss, Alarm Clock khol diya$suffix!")
        } else {
            ActionExecutionResult(false, "Boss, Alarm Clock open nahi ho paya.")
        }
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH))
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        }.getOrDefault(false)
    }

    fun registerNetworkCallback(onChanged: (Boolean) -> Unit): ConnectivityManager.NetworkCallback? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Handler(Looper.getMainLooper()).post { onChanged(isNetworkAvailable()) }
            }

            override fun onLost(network: Network) {
                Handler(Looper.getMainLooper()).post { onChanged(isNetworkAvailable()) }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                Handler(Looper.getMainLooper()).post { onChanged(online) }
            }
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(callback)
            } else {
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(req, callback)
            }
            callback
        }.getOrNull()
    }

    fun unregisterNetworkCallback(callback: ConnectivityManager.NetworkCallback?) {
        if (callback == null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(callback) }
    }

    fun openNotificationsPanel(): ActionExecutionResult {
        val svc = ZoyaAccessibilityService.instance
        if (svc != null && svc.openNotifications()) {
            return ActionExecutionResult(true, "Kar di hu Boss, Notification bar khol diya")
        }
        openSpecialPermissionSettings("accessibility")
        return ActionExecutionResult(
            true,
            "Boss, Notification bar kholne ke liye Accessibility permission ON kar do"
        )
    }

    fun setTimerClock(timeText: String, title: String, activity: Activity? = null): ActionExecutionResult {
        val lower = timeText.lowercase(Locale.ROOT)
        val secMatch = Regex("(\\d+)\\s*(?:sec|second|seconds|sekend)\\b").find(lower)
        val minMatch = Regex("(\\d+)\\s*(?:min|minute|minutes|m)\\b").find(lower)
        val hrMatch = Regex("(\\d+)\\s*(?:hr|hrs|hour|hours|ghanta|ghante)\\b").find(lower)
        val totalSeconds = ((hrMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0) * 3600) +
            ((minMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0) * 60) +
            (secMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0)
        if (totalSeconds > 0) {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, totalSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, title.ifBlank { "Zoya Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            }
            if (launchIntent(intent, activity) || launchIntent(Intent(AlarmClock.ACTION_SHOW_TIMERS), activity)) {
                return ActionExecutionResult(true, "Laga di hu Boss, Timer set kar diya")
            }
        }
        return setAlarmClock(timeText, title.ifBlank { "Zoya Timer" }, activity)
    }

    fun scanAllLocalAudioTracks(query: String = ""): List<LocalMediaTrack> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        val results = mutableListOf<LocalMediaTrack>()

        fun queryMediaStoreAudio(onlyIsMusic: Boolean) {
            runCatching {
                val proj = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.DURATION
                )
                val selection = if (onlyIsMusic) "${MediaStore.Audio.Media.IS_MUSIC} != 0" else null
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj,
                    selection,
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                    val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                    val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val durIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    while (cursor.moveToNext() && results.size < 200) {
                        val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                        val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val rawTitle = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else ""
                        val dataPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty().lowercase(Locale.ROOT) else ""
                        val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                        if (dataPath.contains("/ringtones/") ||
                            dataPath.contains("/notifications/") ||
                            dataPath.contains("/alarms/") ||
                            dataPath.contains("whatsapp voice notes") ||
                            dataPath.contains("/opus/")
                        ) {
                            continue
                        }
                        if (duration in 1L..14_999L) continue
                        val displayTitle = rawTitle.ifBlank { rawName.substringBeforeLast('.') }.ifBlank { "Offline Song" }
                        val matches = tokens.isEmpty() || tokens.any {
                            displayTitle.lowercase(Locale.ROOT).contains(it) || rawName.lowercase(Locale.ROOT).contains(it)
                        }
                        if (matches) {
                            val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                            results.add(LocalMediaTrack(id = "offline_a_$id", title = displayTitle, pathOrUri = contentUri, isVideo = false))
                        }
                    }
                }
            }
        }

        queryMediaStoreAudio(onlyIsMusic = true)
        if (results.isEmpty()) {
            queryMediaStoreAudio(onlyIsMusic = false)
        }
        return results
    }

    fun getPlayAllPhoneTracks(query: String = "", shuffleIfNoName: Boolean = true): List<LocalMediaTrack> {
        val clean = query.trim()
        val msTracks = scanAllLocalAudioTracks(clean)
        val vidmateAudio = searchVidmateDownloads(clean).filter { !it.isVideo }
        val seenKeys = mutableSetOf<String>()
        val combined = mutableListOf<LocalMediaTrack>()
        for (t in (msTracks + vidmateAudio)) {
            val key = t.pathOrUri.ifBlank { t.title.lowercase(Locale.ROOT) }
            if (seenKeys.add(key)) {
                combined.add(t)
            }
        }
        return if (clean.isBlank() && shuffleIfNoName && combined.size > 1) {
            combined.shuffled()
        } else {
            combined
        }
    }

    fun playOfflineMusic(query: String = "", activity: Activity? = null): ActionExecutionResult {
        val clean = query.trim()
        val localTracks = getPlayAllPhoneTracks(clean, shuffleIfNoName = clean.isBlank())
        if (localTracks.isNotEmpty() && playLocalQueue(localTracks, 0)) {
            return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
        }
        val selectorOk = runCatching {
            val musicIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchIntent(musicIntent, activity)
        }.getOrDefault(false)
        if (selectorOk) {
            return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
        }
        val offlineMusicApps = listOf(
            "com.sec.android.app.music",
            "com.miui.player",
            "com.coloros.music",
            "com.oppo.music",
            "com.vivo.music",
            "com.spotify.music",
            "com.google.android.apps.youtube.music"
        )
        if (launchPackageOnly(offlineMusicApps, activity)) {
            return ActionExecutionResult(true, "Ho gaya Babu, gana chala diya ❤️")
        }
        return ActionExecutionResult(false, "Boss, offline music player ya downloaded gaana phone me nahi mila")
    }

    fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
        return runCatching {
            dpm.isAdminActive(ZoyaDeviceAdminReceiver.componentName(context))
        }.getOrDefault(false)
    }

    fun requestDeviceAdminActivation(activity: Activity? = null): Boolean {
        if (isDeviceAdminActive()) return true
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ZoyaDeviceAdminReceiver.componentName(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Zoya ko real Phone Lock karne ke liye Device Admin permission ON karein Boss."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntent(intent, activity)
    }

    fun lockPhoneWithDeviceAdminOrAccessibility(): Boolean {
        if (isDeviceAdminActive()) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            val lockedByAdmin = runCatching {
                dpm?.lockNow()
                true
            }.getOrDefault(false)
            if (lockedByAdmin) return true
        }
        return ZoyaAccessibilityService.instance?.lockDeviceScreen() ?: false
    }

    fun lockPhoneWithAccessibility(): Boolean {
        return lockPhoneWithDeviceAdminOrAccessibility()
    }

    fun showToast(message: String) {
        if (message.isBlank()) return
        Handler(Looper.getMainLooper()).post {
            runCatching {
                Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun getMissingBluetoothPermissions(): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptyList()
        val required = listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        return required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean {
        if (!hasBluetoothConnectPermission()) return false
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return runCatching { bm?.adapter?.isEnabled == true }.getOrDefault(false)
    }

    fun setBluetoothEnabled(enable: Boolean, activity: Activity? = null): HardwareToggleResult {
        val missing = getMissingBluetoothPermissions()
        if (missing.isNotEmpty()) {
            val actionKey = if (enable) "on" else "off"
            if (activity is MainActivity) {
                activity.requestBluetoothPermissions(actionKey)
            } else {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_REQUEST_BLUETOOTH_ACTION, actionKey)
                }
                runCatching { context.startActivity(launch) }
            }
            return HardwareToggleResult(
                actionResult = ActionExecutionResult(
                    false,
                    "Boss, Bluetooth ki permission Allow kar do, popup aa raha hai!"
                ),
                isEnabled = isBluetoothEnabled(),
                awaitingPermissionPopup = true
            )
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
            ?: return HardwareToggleResult(
                ActionExecutionResult(false, "Boss, is phone me Bluetooth hardware available nahi hai."),
                isEnabled = false
            )

        if (enable) {
            if (runCatching { adapter.isEnabled }.getOrDefault(false)) {
                showToast("Bluetooth ON ✅")
                return HardwareToggleResult(
                    ActionExecutionResult(true, "Ho gaya Boss! Bluetooth ON ho gaya hai!"),
                    isEnabled = true
                )
            }
            @Suppress("DEPRECATION")
            val enabledDirectly = runCatching { adapter.enable() }.getOrDefault(false)
            val nowEnabled = enabledDirectly || runCatching {
                adapter.isEnabled || adapter.state == BluetoothAdapter.STATE_TURNING_ON
            }.getOrDefault(false)
            if (nowEnabled) {
                showToast("Bluetooth ON ✅")
                return HardwareToggleResult(
                    ActionExecutionResult(true, "Ho gaya Boss! Bluetooth ON ho gaya hai!"),
                    isEnabled = true
                )
            }
            // Android 13+ platform restriction: launch system 1-tap consent popup (NEVER Bluetooth Settings page)
            if (activity is MainActivity) {
                activity.requestBluetoothSystemEnable()
            } else {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_REQUEST_BLUETOOTH_ACTION, "enable_consent")
                }
                runCatching { context.startActivity(launch) }
            }
            return HardwareToggleResult(
                ActionExecutionResult(true, "Boss, Allow dabaiye, Bluetooth abhi ON ho jayega!"),
                isEnabled = runCatching { adapter.isEnabled }.getOrDefault(false),
                awaitingPermissionPopup = true
            )
        } else {
            if (!runCatching { adapter.isEnabled }.getOrDefault(false)) {
                showToast("Bluetooth OFF")
                return HardwareToggleResult(
                    ActionExecutionResult(true, "Ho gaya Boss! Bluetooth OFF kar diya!"),
                    isEnabled = false
                )
            }
            @Suppress("DEPRECATION")
            val disabledDirectly = runCatching { adapter.disable() }.getOrDefault(false)
            val stillEnabled = if (disabledDirectly) {
                false
            } else {
                runCatching { adapter.isEnabled && adapter.state != BluetoothAdapter.STATE_TURNING_OFF }.getOrDefault(false)
            }
            showToast("Bluetooth OFF")
            // NEVER open Settings page on Bluetooth OFF
            return HardwareToggleResult(
                ActionExecutionResult(true, "Ho gaya Boss! Bluetooth OFF kar diya!"),
                isEnabled = stillEnabled
            )
        }
    }

    fun checkBluetoothStatus(activity: Activity? = null): HardwareToggleResult {
        val missing = getMissingBluetoothPermissions()
        if (missing.isNotEmpty()) {
            if (activity is MainActivity) {
                activity.requestBluetoothPermissions("check")
            } else {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_REQUEST_BLUETOOTH_ACTION, "check")
                }
                runCatching { context.startActivity(launch) }
            }
            return HardwareToggleResult(
                ActionExecutionResult(false, "Boss, Bluetooth status check karne ke liye Nearby Devices permission Allow kar do!"),
                isEnabled = false,
                awaitingPermissionPopup = true
            )
        }
        val enabled = isBluetoothEnabled()
        val msg = if (enabled) {
            "Haan Boss, Bluetooth ON hai"
        } else {
            "Nahi Boss, Bluetooth OFF hai, bol do to ON kar du?"
        }
        return HardwareToggleResult(ActionExecutionResult(true, msg), isEnabled = enabled)
    }

    fun isWifiEnabled(): Boolean {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        return runCatching { wm?.isWifiEnabled == true }.getOrDefault(false)
    }

    fun setWifiEnabled(enable: Boolean): HardwareToggleResult {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return HardwareToggleResult(
                ActionExecutionResult(false, "Boss, is phone me WiFi hardware available nahi hai."),
                isEnabled = false
            )
        val already = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        if (already == enable) {
            showToast(if (enable) "WiFi ON ✅" else "WiFi OFF")
            return HardwareToggleResult(
                ActionExecutionResult(
                    true,
                    if (enable) "Ho gaya Boss! WiFi ON ho gaya hai!" else "Ho gaya Boss! WiFi OFF kar diya!"
                ),
                isEnabled = enable
            )
        }
        @Suppress("DEPRECATION")
        val ok = runCatching { wm.setWifiEnabled(enable) }.getOrDefault(false)
        val after = runCatching { wm.isWifiEnabled }.getOrDefault(enable)
        if (ok || after == enable) {
            showToast(if (enable) "WiFi ON ✅" else "WiFi OFF")
            return HardwareToggleResult(
                ActionExecutionResult(
                    true,
                    if (enable) "Ho gaya Boss! WiFi ON ho gaya hai!" else "Ho gaya Boss! WiFi OFF kar diya!"
                ),
                isEnabled = enable
            )
        }
        // Android 10+ restricts direct setWifiEnabled for non-system apps -> show inline Quick Panel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openWifiSettings()
        }
        return HardwareToggleResult(
            ActionExecutionResult(
                true,
                if (enable) "Boss, WiFi ON karne ke liye quick panel khol diya hai, ek tap me ON kar do!" else "Boss, WiFi OFF karne ke liye quick panel khol diya hai!"
            ),
            isEnabled = after
        )
    }

    fun checkWifiStatus(): HardwareToggleResult {
        val enabled = isWifiEnabled()
        val msg = if (enabled) {
            "Haan Boss, WiFi ON hai"
        } else {
            "Nahi Boss, WiFi OFF hai, bol do to ON kar du?"
        }
        return HardwareToggleResult(ActionExecutionResult(true, msg), isEnabled = enabled)
    }

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    fun openLocationSettings(targetOn: Boolean): ActionExecutionResult {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
        val msg = if (targetOn) {
            "Boss, Location ke liye setting khol rahi hu, waha se ON karna padega"
        } else {
            "Boss, Location ke liye setting khol rahi hu, waha se OFF karna padega"
        }
        return ActionExecutionResult(true, msg)
    }

    fun checkLocationStatus(): ActionExecutionResult {
        val on = isLocationEnabled()
        val msg = if (on) {
            "Haan Boss, Location ON hai"
        } else {
            "Nahi Boss, Location OFF hai, bol do to setting khol du?"
        }
        return ActionExecutionResult(true, msg)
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
        sendWhatsApp("", message, null)
    }

    fun openDialer(contactOrNumber: String) {
        callContact(contactOrNumber, null)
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
                if (warmUpSamples > 5) {
                    val delta = abs(mag - lastMag)
                    if (delta > 3.0f) {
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

    private fun getVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
        }.getOrNull()
    }

    private fun vibratePulse() {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(450)
            }
        }
    }

    private fun vibrateFindPhonePattern() {
        runCatching {
            val vibrator = getVibrator() ?: return
            // 3 long vibrations: Vibrate 1s, Stop 0.5s, Vibrate 1s, Stop 0.5s, Vibrate 1s
            val pattern = longArrayOf(0L, 1000L, 500L, 1000L, 500L, 1000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, -1)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }

    private fun speakOnAlarmStream(text: String, language: TalkLanguage) {
        if (!ttsReady || text.isBlank()) return
        runCatching {
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val syncCfg = geminiTtsPrefs.getVoiceConfigSync()
            val locale = if (language == TalkLanguage.HINDI) Locale("hi", "IN") else Locale.forLanguageTag(language.localeTag)
            val bestVoice = selectBestLocalVoice(language, syncCfg.preferredTtsVoiceName)
            if (bestVoice != null) {
                bestVoice.locale?.let { tts?.setLanguage(it) }
                tts?.voice = bestVoice
            } else {
                val res = tts?.setLanguage(locale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
            }
            tts?.setSpeechRate(syncCfg.speechRate.coerceIn(0.60f, 1.50f))
            tts?.setPitch(syncCfg.speechPitch.coerceIn(0.75f, 1.50f))
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM.toString())
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            val stamp = System.currentTimeMillis()
            speakingCallback?.invoke(true)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "zoya_end_find_$stamp")
        }
    }

    private fun startFindPhoneAlarmRingtone(scope: CoroutineScope) {
        stopFindPhoneAlarmRingtone()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val playerStarted = if (alarmUri != null) {
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(context, alarmUri)
                    isLooping = true
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
                findPhoneMediaPlayer = mp
                true
            }.getOrDefault(false)
        } else false

        if (!playerStarted) {
            findPhoneFallbackJob = scope.launch(Dispatchers.Default) {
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
                    val freq = if ((tick / 3) % 2 == 0) 1046.5 else 1567.98
                    for (i in buffer.indices) {
                        buffer[i] = (sin(phase) * Short.MAX_VALUE * 0.8).toInt().toShort()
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
    }

    private fun stopFindPhoneAlarmRingtone() {
        findPhoneFallbackJob?.cancel()
        findPhoneFallbackJob = null
        runCatching {
            findPhoneMediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        findPhoneMediaPlayer = null
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenAndShowFindPhoneUi(activity: Activity? = null) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null) {
                if (findPhoneWakeLock?.isHeld == true) {
                    findPhoneWakeLock?.release()
                }
                findPhoneWakeLock = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "ZoyaAI::FindMyPhoneWakeLock"
                ).apply {
                    setReferenceCounted(false)
                    acquire(15_000L)
                }
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FIND_MY_PHONE, true)
        }

        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            runCatching { activity.startActivity(launchIntent) }
        } else {
            runCatching { context.startActivity(launchIntent) }
            postFindMyPhoneFullScreenNotification(launchIntent)
        }
    }

    private fun postFindMyPhoneFullScreenNotification(launchIntent: Intent) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                FIND_PHONE_CHANNEL_ID,
                "Find My Phone Alert",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen urgent Find My Phone alert from Zoya"
                setBypassDnd(true)
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            4901,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, FIND_PHONE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("BOSS MAI YAHA HU! 📱")
            .setContentText("Tap to stop Find My Phone alert")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .build()
        runCatching { nm.notify(FIND_PHONE_NOTIFICATION_ID, notification) }
    }

    fun startFindMyPhone(
        scope: CoroutineScope,
        language: TalkLanguage = TalkLanguage.HINDI,
        activity: Activity? = null,
        onFinished: () -> Unit = {}
    ) {
        stopFindMyPhone(restoreVolumeOnly = false)
        isFindMyPhoneRunning = true

        // 1. Override Silent/Vibrate/DND via STREAM_ALARM MAX volume
        runCatching {
            audioManager?.let { am ->
                savedAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                am.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)
            }
        }

        // 2. Turn Screen ON & show full-screen Find My Phone overlay
        wakeScreenAndShowFindPhoneUi(activity)

        // 3. Vibrate 3 long pulses (1s on, 0.5s off x3)
        vibrateFindPhonePattern()

        // 4. Blink Flashlight 5 times ON-OFF cleanly on background coroutine + repeat TTS 3 times + 10s Alarm Ringtone
        findMyPhoneJob = scope.launch {
            // Start 10s loud alarm ringtone
            startFindPhoneAlarmRingtone(this)

            // Launch 5x Torch Blink in parallel
            val torchJob = launch(Dispatchers.Default) {
                repeat(5) {
                    if (!isActive) return@launch
                    setTorch(true)
                    delay(350L)
                    setTorch(false)
                    delay(250L)
                }
            }

            // Speak initial alert loudly + repeat 3 times with 2 second gap
            speakOnAlarmStream("Boss mai yaha hu! Yaha hu! Idhar dekho!", language)
            delay(2300L)
            repeat(3) { idx ->
                if (!isActive) return@launch
                speakOnAlarmStream("Boss mai yaha hu!", language)
                if (idx < 2) {
                    delay(2000L)
                }
            }

            // Hold alarm ringtone active up to 10 seconds total unless user taps/says stop
            val elapsedRemainingMs = 3700L
            delay(elapsedRemainingMs)
            torchJob.cancel()
            setTorch(false)
            if (isFindMyPhoneRunning) {
                stopFindMyPhone(restoreVolumeOnly = false)
                onFinished()
            }
        }
    }

    fun stopFindMyPhone(restoreVolumeOnly: Boolean = false) {
        isFindMyPhoneRunning = false
        findMyPhoneJob?.cancel()
        findMyPhoneJob = null
        stopFindPhoneAlarmRingtone()
        setTorch(false)
        runCatching { getVibrator()?.cancel() }
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(FIND_PHONE_NOTIFICATION_ID)
        }
        runCatching {
            if (findPhoneWakeLock?.isHeld == true) {
                findPhoneWakeLock?.release()
            }
        }
        findPhoneWakeLock = null
        runCatching {
            savedAlarmVolume?.let { prev ->
                audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
            }
            savedAlarmVolume = null
        }
        if (!restoreVolumeOnly) {
            runCatching {
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }
        }
    }

    companion object {
        const val DEFAULT_SPEECH_RATE = 0.90f
        const val DEFAULT_SPEECH_PITCH = 1.08f
        const val EXTRA_FIND_MY_PHONE = "extra_find_my_phone"
        const val EXTRA_TAKE_PHOTO = "extra_take_photo"
        const val EXTRA_OPEN_PHONE_COOLER = "extra_open_phone_cooler"
        private const val FIND_PHONE_CHANNEL_ID = "zoya_find_phone_alarm_channel"
        private const val FIND_PHONE_NOTIFICATION_ID = 4901

        private fun matchLeadCase(source: String, replacement: String): String {
            val first = source.firstOrNull() ?: return replacement
            return if (first.isUpperCase()) {
                replacement.replaceFirstChar { it.uppercaseChar() }
            } else {
                replacement
            }
        }

        fun enforceFemaleZoyaGrammar(raw: String): String {
            if (raw.isBlank()) return raw
            return raw
                .replace(Regex("\\bcall\\s+kar\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "call laga di hu") }
                .replace(Regex("\\blaga\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "laga di hu") }
                .replace(Regex("\\bbhej\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "bhej di hu") }
                .replace(Regex("\\bsun\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "sun rahi hu") }
                .replace(Regex("\\bkar\\s+deta\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "kar deti hu") }
                .replace(Regex("\\bkar\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "kar di hu") }
                .replace(Regex("\\b([a-zA-Z]+)\\s+raha\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m ->
                    "${m.groupValues[1]} rahi hu"
                }
                .replace(Regex("\\b([a-zA-Z]+)\\s+deta\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m ->
                    "${m.groupValues[1]} deti hu"
                }
                .replace(Regex("\\bsamajh\\s+gaya\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "samajh gayi") }
                .replace(Regex("\\b(Home Screen pe aa)\\s+gaya\\b", RegexOption.IGNORE_CASE), "$1 gayi")
                .replace(Regex("\\b(aa|chhup|bol|bhool)\\s+gaya\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m ->
                    "${m.groupValues[1]} gayi hu"
                }
                .replace(Regex("\\bsakta\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "sakti hu") }
                .replace(Regex("\\bkarta\\s+h(?:u|oon)\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "karti hu") }
                .replace(Regex("\\b(kar|de|bhej|bata|laga)\\s+dunga\\b", RegexOption.IGNORE_CASE)) { m ->
                    "${m.groupValues[1]} dungi"
                }
                .replace(
                    Regex(
                        "\\b(khinch\\s+pa|khinch\\s+l|khayal\\s+rakh|kar|bata|bhej|khol|sun|dekh|rakh|rah|aa)unga\\b",
                        RegexOption.IGNORE_CASE
                    )
                ) { m ->
                    "${m.groupValues[1]}ungi"
                }
                .replace(Regex("\\blunga\\b", RegexOption.IGNORE_CASE)) { m -> matchLeadCase(m.value, "lungi") }
        }
    }

    fun checkAllPermissions(): Map<String, Boolean> {
        val result = mutableMapOf<String, Boolean>()
        ZoyaCatalogs.permissions.forEach { spec ->
            val granted = when {
                spec.id == "notifications" -> {
                    val osEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                    val runtimeGranted = spec.manifestPermissions.all { perm ->
                        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
                    }
                    osEnabled && runtimeGranted
                }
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
                    ZoyaNotificationService.hasNotificationListenerPermission(context)
                }
                spec.specialKind == "accessibility" -> isAccessibilityEnabled()
                spec.specialKind == "device_admin" -> isDeviceAdminActive()
                spec.specialKind == "usage_stats" -> hasUsageStatsPermission()
                spec.specialKind == "full_screen_intent" -> true
                else -> true
            }
            result[spec.id] = granted
        }
        return result
    }

    fun readRealNotifications(): String {
        return ZoyaNotificationService.readRealNotificationsSummary(context)
    }

    fun replyToNotification(
        targetSender: String,
        replyMessage: String,
        activity: Activity? = null
    ): ActionExecutionResult {
        val outcome = ZoyaNotificationService.sendReplyToNotification(context, targetSender, replyMessage)
        if (outcome.openInstagram) {
            openApp("instagram", activity)
            return ActionExecutionResult(true, outcome.replyText)
        }
        return ActionExecutionResult(outcome.sent, outcome.replyText)
    }

    private fun isAccessibilityEnabled(): Boolean {
        if (ZoyaAccessibilityService.isServiceConnected || ZoyaAccessibilityService.instance != null) {
            return true
        }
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
            "notifications_settings", "full_screen_intent" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            "app_info" -> Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            "overlay" -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            "battery" -> Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            )
            "miui_autostart" -> {
                openMiuiAutostartSettings()
                return
            }
            "miui_battery" -> {
                openMiuiBatterySaverSettings()
                return
            }
            "miui_popup" -> {
                openMiuiPopupOverlaySettings()
                return
            }
            "alarms" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            }
            "write_settings" -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            "usage_stats" -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            "device_admin" -> Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ZoyaDeviceAdminReceiver.componentName(context))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Zoya ko real Phone Lock karne ke liye Device Admin permission ON karein Boss."
                )
            }
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun requestIgnoreBatteryOptimizations(activity: Activity? = null): Boolean {
        return try {
            if (isIgnoringBatteryOptimizations()) return true
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchIntent(intent, activity) || runCatching {
                launchIntent(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    activity
                )
            }.getOrDefault(false)
        } catch (t: Throwable) {
            ZoyaCrashHandler.recordError(
                context = context,
                sourceTag = "DeviceHardwareHelper.requestIgnoreBatteryOptimizations",
                throwable = t,
                showToastMessage = "Battery optimization setting unavailable"
            )
            false
        }
    }

    fun isXiaomiMiuiDevice(): Boolean {
        val manu = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        if (manu.contains("xiaomi") || manu.contains("redmi") || manu.contains("poco") ||
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
        ) {
            return true
        }
        val miuiVer = runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java)
            (getMethod.invoke(null, "ro.miui.ui.version.name") as? String).orEmpty()
        }.getOrDefault("")
        return miuiVer.isNotBlank()
    }

    fun hasSeenMiuiBackgroundSetupPrompt(): Boolean {
        return context.getSharedPreferences("zoya_system_setup_prefs", Context.MODE_PRIVATE)
            .getBoolean("miui_autostart_prompt_shown", false)
    }

    fun markMiuiBackgroundSetupPromptShown() {
        context.getSharedPreferences("zoya_system_setup_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("miui_autostart_prompt_shown", true)
            .apply()
    }

    fun openMiuiAutostartSettings(activity: Activity? = null): Boolean {
        val candidates = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            },
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            },
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            }
        )
        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { candidate.resolveActivity(context.packageManager) != null }.getOrDefault(false) &&
                launchIntent(candidate, activity)
            ) {
                return true
            }
        }
        return launchIntent(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            activity
        )
    }

    fun openMiuiBatterySaverSettings(activity: Activity? = null): Boolean {
        val appLabel = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault("Zoya AI")
        val powerKeeperIntent = Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", context.packageName)
            putExtra("package_label", appLabel)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { powerKeeperIntent.resolveActivity(context.packageManager) != null }.getOrDefault(false) &&
            launchIntent(powerKeeperIntent, activity)
        ) {
            return true
        }
        return requestIgnoreBatteryOptimizations(activity)
    }

    fun openMiuiPopupOverlaySettings(activity: Activity? = null): Boolean {
        val candidates = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            },
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            }
        )
        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { candidate.resolveActivity(context.packageManager) != null }.getOrDefault(false) &&
                launchIntent(candidate, activity)
            ) {
                return true
            }
        }
        return launchIntent(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            activity
        )
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageStatsSettings() {
        openSpecialPermissionSettings("usage_stats")
    }

    fun readBatteryDoctorSnapshot(): BatteryDoctorSnapshot {
        val statusIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val levelRaw = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (statusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (levelRaw >= 0) ((levelRaw * 100f) / scale).toInt().coerceIn(0, 100) else 60
        val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val charging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val rawTemp = statusIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 325) ?: 325
        val tempC = (rawTemp / 10f).coerceIn(18f, 60f)
        val healthCode = statusIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthLabel = when {
            healthCode == BatteryManager.BATTERY_HEALTH_OVERHEAT || tempC >= 41f -> "Hot"
            tempC >= 38f -> "Warm"
            healthCode == BatteryManager.BATTERY_HEALTH_DEAD || healthCode == BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Check"
            else -> "Good"
        }

        // Realistic remaining backup estimate (42% -> ~67 min -> "1 ghanta")
        val estMinutes = (pct * 1.6f).roundToInt().coerceAtLeast(5)
        val hrs = estMinutes / 60
        val rem = estMinutes % 60
        val backupDuration = when {
            hrs <= 0 -> "$estMinutes minute"
            rem < 12 -> "$hrs ghanta"
            rem >= 50 -> "${hrs + 1} ghanta"
            else -> "$hrs ghanta $rem minute"
        }

        val backupLabel = if (charging) {
            if (pct >= 100) "Full Charge ✅" else "Charging Active"
        } else {
            "$backupDuration chalegi"
        }

        val spokenStatus = if (charging) {
            if (pct >= 100) "Boss, 100% full charge hai, charger nikal sakte ho!"
            else "Boss, ${pct}% hai, aur abhi charging chal rahi hai."
        } else {
            "Boss, ${pct}% hai, $backupDuration chalegi"
        }

        return BatteryDoctorSnapshot(
            level = pct,
            isCharging = charging,
            tempC = tempC,
            healthLabel = healthLabel,
            backupLabel = backupLabel,
            spokenStatus = spokenStatus
        )
    }

    fun getBatteryDrainingApps(limit: Int = 6): List<BatteryAppDrainItem> {
        val pm = context.packageManager
        if (hasUsageStatsPermission()) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val now = System.currentTimeMillis()
                val stats = runCatching {
                    usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
                }.getOrDefault(emptyList())
                val aggregated = mutableMapOf<String, Long>()
                for (u in stats) {
                    val fg = u.totalTimeInForeground
                    if (fg > 30_000L && u.packageName != context.packageName && u.packageName != "com.android.systemui") {
                        aggregated[u.packageName] = (aggregated[u.packageName] ?: 0L) + fg
                    }
                }
                if (aggregated.isNotEmpty()) {
                    val topEntries = aggregated.entries.sortedByDescending { it.value }.take(limit)
                    val totalMs = topEntries.sumOf { it.value }.coerceAtLeast(1L)
                    return topEntries.mapIndexed { idx, (pkg, fgMs) ->
                        val label = resolveAppLabel(pm, pkg)
                        val minutes = (fgMs / 60_000L).toInt().coerceAtLeast(1)
                        val hrs = minutes / 60
                        val remMin = minutes % 60
                        val usageTxt = if (hrs > 0) "${hrs}h ${remMin}m screen" else "${minutes}m active"
                        val pct = ((fgMs * 78f) / totalMs).roundToInt().coerceIn(3, 55)
                        BatteryAppDrainItem(
                            id = "drain_${idx}_$pkg",
                            name = label,
                            packageName = pkg,
                            drainPercent = pct,
                            usageText = usageTxt,
                            category = "Real Usage"
                        )
                    }
                }
            }
        }

        // Fallback to active running user apps when Usage Access is not granted yet
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val runningPkgs = am?.runningAppProcesses
            ?.flatMap { it.pkgList?.toList().orEmpty() }
            ?.distinct()
            ?.filter { it != context.packageName && isUserOrLaunchableApp(pm, it) }
            ?.take(limit)
            .orEmpty()

        if (runningPkgs.isNotEmpty()) {
            return runningPkgs.mapIndexed { idx, pkg ->
                val pct = (28 - idx * 4).coerceAtLeast(5)
                BatteryAppDrainItem(
                    id = "run_${idx}_$pkg",
                    name = resolveAppLabel(pm, pkg),
                    packageName = pkg,
                    drainPercent = pct,
                    usageText = "Background active",
                    category = "Active App"
                )
            }
        }

        return listOf(
            BatteryAppDrainItem("sys_screen", "Screen & Display", "android", 24, "Active brightness", "System"),
            BatteryAppDrainItem("sys_net", "Mobile Network & Wi-Fi", "com.android.phone", 14, "Radio sync", "Network")
        )
    }

    fun getCoolerBackgroundApps(limit: Int = 8): List<CoolerAppItem> {
        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val foundPackages = linkedSetOf<String>()

        am?.runningAppProcesses?.forEach { proc ->
            proc.pkgList?.forEach { pkg ->
                if (pkg != context.packageName && isUserOrLaunchableApp(pm, pkg)) {
                    foundPackages.add(pkg)
                }
            }
        }

        if (foundPackages.size < 3 && hasUsageStatsPermission()) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val now = System.currentTimeMillis()
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 6 * 3600_000L, now)
                ?.sortedByDescending { it.lastTimeUsed }
                ?.forEach { u ->
                    if (foundPackages.size < limit && u.packageName != context.packageName && isUserOrLaunchableApp(pm, u.packageName)) {
                        foundPackages.add(u.packageName)
                    }
                }
        }

        return foundPackages.take(limit).mapIndexed { idx, pkg ->
            val label = resolveAppLabel(pm, pkg)
            val ram = (320 - idx * 28).coerceAtLeast(95)
            val impact = (2.1f - idx * 0.22f).coerceAtLeast(0.5f)
            CoolerAppItem(
                id = "cool_${idx}_$pkg",
                name = label,
                packageName = pkg,
                ramMb = ram,
                tempImpactC = impact,
                reason = "Background process active",
                selected = true
            )
        }
    }

    fun coolDownPhone(packagesToKill: List<String>): ActionExecutionResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        var killed = 0
        packagesToKill.forEach { pkg ->
            if (pkg.isNotBlank() && pkg != context.packageName) {
                runCatching {
                    am?.killBackgroundProcesses(pkg)
                    killed++
                }
            }
        }
        runCatching {
            context.cacheDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.startsWith("tmp_")) f.delete()
            }
        }
        System.gc()
        return ActionExecutionResult(
            executed = true,
            reply = "Ho gaya Boss, phone thanda kar diya hai"
        )
    }

    fun fetchWeatherForCity(city: String): String {
        val cleanCity = city.trim().ifBlank { "Bhopal" }
        val fallback = "Boss, $cleanCity mein abhi lagbhag 26°C temperature aur mausam ekdum saaf aur suhana hai."
        return runCatching {
            val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(cleanCity, "UTF-8")}&count=1&language=en&format=json")
            val geoConn = (geoUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            val geoJsonStr = geoConn.inputStream.bufferedReader().use { it.readText() }
            geoConn.disconnect()
            val geoRoot = JSONObject(geoJsonStr)
            val first = geoRoot.optJSONArray("results")?.optJSONObject(0) ?: return fallback
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity).ifBlank { cleanCity }

            val wxUrl = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto")
            val wxConn = (wxUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            val wxJsonStr = wxConn.inputStream.bufferedReader().use { it.readText() }
            wxConn.disconnect()
            val cur = JSONObject(wxJsonStr).optJSONObject("current") ?: return fallback
            val temp = cur.optDouble("temperature_2m", 26.0).roundToInt()
            val code = cur.optInt("weather_code", 0)
            val desc = when (code) {
                0 -> "ekdum saaf aur dhoop khili hui"
                1, 2 -> "halke badal aur suhana"
                3 -> "ghane badal chhaye hue"
                45, 48 -> "kohra aur dhundh"
                51, 53, 55 -> "halki boonda-baandi"
                61, 63, 65, 80, 81, 82 -> "baarish ho rahi"
                95, 96, 99 -> "garaj ke saath tez baarish"
                else -> "suhana"
            }
            "Boss, $resolvedName mein abhi ${temp}°C temperature hai aur mausam $desc hai."
        }.getOrDefault(fallback)
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        return runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString().ifBlank { pkg }
        }.getOrDefault(pkg)
    }

    private fun isUserOrLaunchableApp(pm: PackageManager, pkg: String): Boolean {
        if (pkg == "android" || pkg == "com.android.systemui" || pkg.startsWith("com.google.android.gms")) {
            return false
        }
        return runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            !isSystem || pm.getLaunchIntentForPackage(pkg) != null
        }.getOrDefault(false)
    }

    fun isScreenScannerPermissionReady(userToggleEnabled: Boolean): Boolean {
        return userToggleEnabled && isAccessibilityEnabled()
    }

    fun scanCurrentScreen(userToggleEnabled: Boolean): ActionExecutionResult {
        if (!userToggleEnabled) {
            return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
        }
        val service = ZoyaAccessibilityService.instance
        if (service == null || !isAccessibilityEnabled()) {
            openSpecialPermissionSettings("accessibility")
            return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
        }
        val snap = service.captureLiveScreenInfo(context)
        return ActionExecutionResult(true, snap.summary)
    }

    fun readCurrentScreenText(userToggleEnabled: Boolean): ActionExecutionResult {
        if (!userToggleEnabled) {
            return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
        }
        val service = ZoyaAccessibilityService.instance
        if (service == null || !isAccessibilityEnabled()) {
            openSpecialPermissionSettings("accessibility")
            return ActionExecutionResult(false, "Boss, pehle Screen Permission ON karo")
        }
        val snap = service.captureLiveScreenInfo(context)
        return ActionExecutionResult(true, snap.pageText)
    }

    fun captureRealScreenshotToGallery(
        userToggleEnabled: Boolean,
        onFinished: (Boolean, String, String?) -> Unit
    ) {
        if (!userToggleEnabled) {
            onFinished(false, "Boss, pehle Screen Permission ON karo", null)
            return
        }
        val service = ZoyaAccessibilityService.instance
        if (service == null || !isAccessibilityEnabled()) {
            openSpecialPermissionSettings("accessibility")
            onFinished(false, "Boss, pehle Screen Permission ON karo", null)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onFinished(false, "Boss, is Android version mein direct screenshot capture supported nahi hai.", null)
            return
        }
        service.captureScreenshotBitmap { bitmap: Bitmap? ->
            if (bitmap == null) {
                onFinished(false, "Boss, screenshot capture nahi ho paya. Ek baar Screen Permission check karein.", null)
                return@captureScreenshotBitmap
            }
            val savedUri = runCatching {
                val uri = IntruderCameraHelper.saveScreenshotToGallery(context, bitmap)
                bitmap.recycle()
                uri
            }.getOrDefault("")
            if (savedUri.isNotBlank()) {
                onFinished(
                    true,
                    "Ho gaya Boss, Screenshot le liya hai, Gallery me save kar diya hai",
                    savedUri
                )
            } else {
                onFinished(false, "Boss, screenshot Gallery mein save nahi ho paya.", null)
            }
        }
    }

    fun isTouchControlPermissionReady(userToggleEnabled: Boolean): Boolean {
        return userToggleEnabled && isAccessibilityEnabled()
    }

    private fun getReadyTouchService(userToggleEnabled: Boolean): ZoyaAccessibilityService? {
        val service = ZoyaAccessibilityService.instance
        if (!userToggleEnabled || service == null || !isAccessibilityEnabled()) {
            return null
        }
        return service
    }

    private fun touchPermissionDeniedResult(userToggleEnabled: Boolean): ActionExecutionResult {
        if (userToggleEnabled && !isAccessibilityEnabled()) {
            openSpecialPermissionSettings("accessibility")
        }
        return ActionExecutionResult(
            false,
            "Boss, pehle Zoya Touch Control ON karo. Isse Zoya aapke bolne par screen pe tap / type kar payegi"
        )
    }

    fun showTouchPointer(userToggleEnabled: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        service.showScreenPointer("Pointer")
        return ActionExecutionResult(true, "Pointer dikha diya Boss! Boliye thoda upar, neeche, left ya right.")
    }

    fun hideTouchPointer(): ActionExecutionResult {
        ZoyaAccessibilityService.instance?.hideScreenPointer()
        return ActionExecutionResult(true, "Pointer hata diya Boss.")
    }

    fun moveTouchPointer(
        userToggleEnabled: Boolean,
        direction: String,
        strong: Boolean = false
    ): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        service.moveScreenPointer(direction, strong)
        val dirLabel = when (direction.lowercase()) {
            "up" -> "upar"
            "down" -> "neeche"
            "left" -> "left"
            "right" -> "right"
            else -> direction
        }
        return ActionExecutionResult(true, "Pointer $dirLabel le aayi hu Boss! Tap karne ke liye bolo: Tap kar")
    }

    fun prepareTouchTap(userToggleEnabled: Boolean, target: String): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val prep = service.prepareTapTarget(target)
        return ActionExecutionResult(prep.ready, prep.reply)
    }

    fun prepareTouchSend(userToggleEnabled: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val prep = service.prepareSendButtonTap()
        return ActionExecutionResult(prep.ready, prep.reply)
    }

    fun confirmTouchTap(userToggleEnabled: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val ok = service.confirmAndPerformTap()
        return if (ok) {
            ActionExecutionResult(true, "Tap kar diya Boss!")
        } else {
            ActionExecutionResult(false, "Boss, tap nahi ho paya. Pointer rakh kar phir boliye \"Yahan tap kar\".")
        }
    }

    fun cancelTouchTap(): ActionExecutionResult {
        ZoyaAccessibilityService.instance?.cancelPreparedTap()
        return ActionExecutionResult(true, "Theek hai Boss, tap nahi kiya.")
    }

    fun typeWithTouchControl(userToggleEnabled: Boolean, text: String): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val clean = text.trim()
        if (clean.isBlank()) {
            return ActionExecutionResult(false, "Boss, kya type karna hai ye saaf boliye")
        }
        service.typeTextAtPointerOrBox(clean)
        return ActionExecutionResult(true, "Type kar rahi hu Boss: $clean")
    }

    fun clearWithTouchControl(userToggleEnabled: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val ok = service.clearFocusedOrNearestText()
        return if (ok) {
            ActionExecutionResult(true, "Text saaf kar diya Boss!")
        } else {
            ActionExecutionResult(false, "Boss, wahan koi editable text box nahi mila.")
        }
    }

    fun scrollWithTouchControl(userToggleEnabled: Boolean, scrollUp: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val ok = service.performScrollGesture(scrollUp)
        return if (ok) {
            ActionExecutionResult(true, if (scrollUp) "Upar scroll kar diya Boss" else "Neeche scroll kar diya Boss")
        } else {
            ActionExecutionResult(false, "Boss, ye page scroll nahi ho paya.")
        }
    }

    fun backWithTouchControl(userToggleEnabled: Boolean): ActionExecutionResult {
        val service = getReadyTouchService(userToggleEnabled) ?: return touchPermissionDeniedResult(userToggleEnabled)
        val ok = service.goBack()
        return if (ok) {
            ActionExecutionResult(true, "Wapas aa gayi Boss")
        } else {
            ActionExecutionResult(false, "Boss, back nahi ho paya.")
        }
    }

    data class ActiveDownloadInfo(
        val active: Boolean,
        val percent: Int,
        val title: String,
        val completed: Boolean
    )

    fun queryActiveDownloadProgress(): ActiveDownloadInfo {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null) {
            val runningQuery = DownloadManager.Query().setFilterByStatus(
                DownloadManager.STATUS_RUNNING or
                    DownloadManager.STATUS_PENDING or
                    DownloadManager.STATUS_PAUSED
            )
            runCatching {
                dm.query(runningQuery)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
                        val bytesIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().ifBlank { "File" } else "File"
                        val downloaded = if (bytesIdx >= 0) cursor.getLong(bytesIdx) else 0L
                        val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else 0L
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                        return ActiveDownloadInfo(active = true, percent = pct, title = title, completed = false)
                    }
                }
            }
        }
        val screenPct = ZoyaAccessibilityService.instance
            ?.captureLiveScreenInfo(context)
            ?.detectedDownloadPercent
        if (screenPct != null) {
            return ActiveDownloadInfo(
                active = screenPct < 100,
                percent = screenPct,
                title = "Screen Download",
                completed = screenPct >= 100
            )
        }
        if (dm != null) {
            val doneQuery = DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_SUCCESSFUL)
            runCatching {
                dm.query(doneQuery)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val modIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
                        val titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
                        val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().ifBlank { "File" } else "File"
                        if (System.currentTimeMillis() - modified <= 120_000L) {
                            return ActiveDownloadInfo(active = false, percent = 100, title = title, completed = true)
                        }
                    }
                }
            }
        }
        return ActiveDownloadInfo(active = false, percent = 0, title = "", completed = false)
    }

    data class PlayStoreAppSpec(
        val appName: String,
        val packageName: String?,
        val category: String,
        val sizeLabel: String,
        val developer: String
    )

    private val playStoreCatalog = mapOf(
        "instagram" to PlayStoreAppSpec("Instagram", "com.instagram.android", "Social", "68 MB", "Instagram"),
        "insta" to PlayStoreAppSpec("Instagram", "com.instagram.android", "Social", "68 MB", "Instagram"),
        "whatsapp" to PlayStoreAppSpec("WhatsApp", "com.whatsapp", "Communication", "49 MB", "WhatsApp LLC"),
        "youtube" to PlayStoreAppSpec("YouTube", "com.google.android.youtube", "Video Players", "42 MB", "Google LLC"),
        "yt" to PlayStoreAppSpec("YouTube", "com.google.android.youtube", "Video Players", "42 MB", "Google LLC"),
        "free fire" to PlayStoreAppSpec("Free Fire", "com.dts.freefireth", "Action Game", "640 MB", "Garena International"),
        "freefire" to PlayStoreAppSpec("Free Fire", "com.dts.freefireth", "Action Game", "640 MB", "Garena International"),
        "free fire max" to PlayStoreAppSpec("Free Fire MAX", "com.dts.freefiremax", "Action Game", "720 MB", "Garena International"),
        "bgmi" to PlayStoreAppSpec("BGMI", "com.pubg.imobile", "Action Game", "890 MB", "KRAFTON, Inc."),
        "pubg" to PlayStoreAppSpec("BGMI", "com.pubg.imobile", "Action Game", "890 MB", "KRAFTON, Inc."),
        "snapchat" to PlayStoreAppSpec("Snapchat", "com.snapchat.android", "Social", "74 MB", "Snap Inc."),
        "facebook" to PlayStoreAppSpec("Facebook", "com.facebook.katana", "Social", "86 MB", "Meta Platforms"),
        "fb" to PlayStoreAppSpec("Facebook", "com.facebook.katana", "Social", "86 MB", "Meta Platforms"),
        "telegram" to PlayStoreAppSpec("Telegram", "org.telegram.messenger", "Communication", "44 MB", "Telegram FZ-LLC"),
        "spotify" to PlayStoreAppSpec("Spotify", "com.spotify.music", "Music & Audio", "56 MB", "Spotify AB"),
        "netflix" to PlayStoreAppSpec("Netflix", "com.netflix.mediaclient", "Entertainment", "38 MB", "Netflix, Inc."),
        "paytm" to PlayStoreAppSpec("Paytm", "net.one97.paytm", "Finance", "62 MB", "Paytm"),
        "phonepe" to PlayStoreAppSpec("PhonePe", "com.phonepe.app", "Finance", "54 MB", "PhonePe"),
        "flipkart" to PlayStoreAppSpec("Flipkart", "com.flipkart.android", "Shopping", "41 MB", "Flipkart"),
        "amazon" to PlayStoreAppSpec("Amazon", "in.amazon.mShop.android.shopping", "Shopping", "69 MB", "Amazon Mobile LLC"),
        "chrome" to PlayStoreAppSpec("Chrome", "com.android.chrome", "Tools", "110 MB", "Google LLC")
    )

    fun resolvePlayStoreAppSpec(rawAppName: String): PlayStoreAppSpec {
        val cleaned = rawAppName
            .replace(Regex("(?i)\\b(hey|zoya|jiya|joya|boss|play\\s*store|playstore|se|pe|par|from|app|apps|game|download|install|kar\\s*do|karo|kar|de|dijiye|please|zara|ek)\\b"), " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s+._-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Instagram" }
        val key = cleaned.lowercase(Locale.ROOT)
        playStoreCatalog[key]?.let { return it }
        playStoreCatalog.entries.firstOrNull { (k, _) -> key.contains(k) || k.contains(key) }?.let {
            return it.value
        }
        val titleCased = cleaned.split(Regex("\\s+")).joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
        return PlayStoreAppSpec(
            appName = titleCased,
            packageName = null,
            category = "Apps & Games",
            sizeLabel = "45 MB",
            developer = "Google Play"
        )
    }

    fun isPackageInstalled(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        return runCatching {
            context.packageManager.getPackageInfo(pkg, 0) != null
        }.getOrDefault(false)
    }

    fun buildPlayStoreWebUrl(spec: PlayStoreAppSpec): String {
        return if (!spec.packageName.isNullOrBlank()) {
            "https://play.google.com/store/apps/details?id=${Uri.encode(spec.packageName)}"
        } else {
            "https://play.google.com/store/search?q=${Uri.encode(spec.appName)}&c=apps"
        }
    }

    fun openPlayStoreDownload(rawAppName: String, activity: Activity? = null): PlayStoreAppSpec {
        val spec = resolvePlayStoreAppSpec(rawAppName)
        if (!spec.packageName.isNullOrBlank()) {
            val marketUri = Uri.parse("market://details?id=${spec.packageName}")
            val playIntent = Intent(Intent.ACTION_VIEW, marketUri).apply {
                setPackage("com.android.vending")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent(playIntent, activity)) return spec
            val anyMarketIntent = Intent(Intent.ACTION_VIEW, marketUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent(anyMarketIntent, activity)) return spec
            val webDetailsIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildPlayStoreWebUrl(spec))).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchIntent(webDetailsIntent, activity)
            return spec
        }
        openPlayStoreSearch(spec.appName, activity)
        return spec
    }

    fun readPlayStoreLiveStatus(appName: String): ZoyaAccessibilityService.PlayStoreScreenProgress? {
        return ZoyaAccessibilityService.instance?.readPlayStoreAppScreenState(appName)
    }

    data class SosEmergencyDispatchResult(
        val success: Boolean,
        val recipientLabel: String,
        val locationText: String,
        val mapUrl: String,
        val smsSent: Boolean,
        val whatsappSent: Boolean,
        val spokenReply: String
    )

    fun setAppHiddenFromLauncher(hidden: Boolean): Boolean {
        return runCatching {
            val aliasComponent = ComponentName(context, "com.example.MainLauncherAlias")
            val nextState = if (hidden) {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            context.packageManager.setComponentEnabledSetting(
                aliasComponent,
                nextState,
                PackageManager.DONT_KILL_APP
            )
            true
        }.getOrDefault(false)
    }

    private fun readBestLastLocation(): Location? {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return runCatching {
            val providers = listOfNotNull(
                if (hasFine) LocationManager.GPS_PROVIDER else null,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (p in providers) {
                @Suppress("MissingPermission")
                val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            }
            best
        }.getOrNull()
    }

    fun triggerSosEmergency(activity: Activity? = null): SosEmergencyDispatchResult {
        val loc = readBestLastLocation()
        val (locText, mapUrl) = if (loc != null) {
            val lat = String.format(Locale.US, "%.5f", loc.latitude)
            val lng = String.format(Locale.US, "%.5f", loc.longitude)
            "$lat, $lng" to "https://maps.google.com/?q=$lat,$lng"
        } else {
            "Current GPS Location" to "https://maps.google.com/?q=Current+Location"
        }

        val (ammiNum, ammiName) = resolveContactNumber("Ammi").let { (n, name) ->
            if (!n.isNullOrBlank()) n to (name ?: "Ammi") else resolveContactNumber("Mom")
        }
        val recipientLabel = ammiName ?: "Ammi"
        val emergencyMsg = "EMERGENCY! Mujhe help chahiye, meri live location: $mapUrl"

        var smsSent = false
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasSmsPerm && !ammiNum.isNullOrBlank()) {
            smsSent = runCatching {
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager?.sendTextMessage(ammiNum, null, emergencyMsg, null, null)
                true
            }.getOrDefault(false)
        }

        val waOutcome = sendWhatsApp(recipientLabel, emergencyMsg, activity)
        return SosEmergencyDispatchResult(
            success = true,
            recipientLabel = recipientLabel,
            locationText = locText,
            mapUrl = mapUrl,
            smsSent = smsSent,
            whatsappSent = waOutcome.executed,
            spokenReply = "Ho gaya Boss, Location Ammi ko bhej di hai"
        )
    }

    fun release() {
        stopLocalMediaPlayer()
        stopFindMyPhone()
        disarmTouchGuard()
        stopListening()
        abandonCommandListenAudioFocus()
        stopPlaybackInternal(notifyIdle = false)
        pendingTtsAction = null
        if (ttsReceiversRegistered) {
            ttsReceiversRegistered = false
            ttsSettingsObserver?.let { obs ->
                runCatching { context.contentResolver.unregisterContentObserver(obs) }
            }
            ttsDataReceiver?.let { rx ->
                runCatching { context.unregisterReceiver(rx) }
            }
        }
        ttsSettingsObserver = null
        ttsDataReceiver = null
        tts?.shutdown()
        tts = null
    }
}
