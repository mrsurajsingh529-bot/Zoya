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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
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
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

data class ActionExecutionResult(
    val executed: Boolean,
    val reply: String
)

class DeviceHardwareHelper(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speakingCallback: ((Boolean) -> Unit)? = null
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

    fun speak(
        text: String,
        language: TalkLanguage,
        rate: Float,
        pitch: Float,
        cuteVoiceEnabled: Boolean = true,
        naturalPauseEnabled: Boolean = true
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
        naturalPauseEnabled: Boolean = true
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
            naturalPauseEnabled = naturalPauseEnabled
        )
    }

    fun stopSpeaking() {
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

    private fun launchIntent(intent: Intent, activity: Activity? = null): Boolean {
        return runCatching {
            if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                activity.startActivity(intent)
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            true
        }.getOrElse {
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    private fun launchPackageOrUrl(
        packages: List<String>,
        fallbackUrl: String?,
        activity: Activity? = null
    ): Pair<Boolean, Boolean> {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null && launchIntent(launchIntent, activity)) {
                return true to true // executed via native app
            }
            if (!fallbackUrl.isNullOrBlank()) {
                val targetedView = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).setPackage(pkg)
                if (launchIntent(targetedView, activity)) {
                    return true to true
                }
            }
        }
        if (!fallbackUrl.isNullOrBlank()) {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl))
            if (launchIntent(browserIntent, activity)) {
                return true to false // executed via browser fallback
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
        "youtube" to KnownAppSpec("YouTube", listOf("com.google.android.youtube"), "https://www.youtube.com"),
        "yt" to KnownAppSpec("YouTube", listOf("com.google.android.youtube"), "https://www.youtube.com"),
        "youtube music" to KnownAppSpec("YouTube Music", listOf("com.google.android.apps.youtube.music"), "https://music.youtube.com"),
        "yt music" to KnownAppSpec("YouTube Music", listOf("com.google.android.apps.youtube.music"), "https://music.youtube.com"),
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
        "telegram" to KnownAppSpec("Telegram", listOf("org.telegram.messenger", "com.telegram.messenger"), "https://t.me")
    )

    fun openApp(rawAppName: String, activity: Activity? = null): ActionExecutionResult {
        val cleaned = rawAppName.trim()
        val key = cleaned.lowercase(Locale.ROOT)

        if (key == "camera" || key == "cam") {
            val camOk = launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), activity) ||
                launchIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE), activity)
            return if (camOk) {
                ActionExecutionResult(true, "Ho gaya Boss, Camera khol diya!")
            } else {
                ActionExecutionResult(false, "Boss, Camera app open nahi ho paya.")
            }
        }

        if (key == "gallery" || key == "photos" || key == "photo") {
            val (ok, _) = launchPackageOrUrl(
                packages = listOf(
                    "com.google.android.apps.photos",
                    "com.sec.android.gallery3d",
                    "com.miui.gallery",
                    "com.coloros.gallery3d",
                    "com.vivo.gallery",
                    "com.oneplus.gallery"
                ),
                fallbackUrl = null,
                activity = activity
            )
            if (ok) return ActionExecutionResult(true, "Ho gaya Boss, Gallery khol di!")
            val mediaOk = launchIntent(
                Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
                activity
            )
            return if (mediaOk) {
                ActionExecutionResult(true, "Ho gaya Boss, Gallery khol di!")
            } else {
                ActionExecutionResult(false, "Boss, Gallery open nahi ho payi.")
            }
        }

        if (key == "settings" || key == "setting") {
            val ok = launchIntent(Intent(Settings.ACTION_SETTINGS), activity)
            return if (ok) {
                ActionExecutionResult(true, "Ho gaya Boss, Settings khol di!")
            } else {
                ActionExecutionResult(false, "Boss, Settings open nahi ho payi.")
            }
        }

        val known = knownApps[key]
        if (known != null) {
            val (ok, viaApp) = launchPackageOrUrl(known.packages, known.webUrl, activity)
            return if (ok) {
                val msg = if (viaApp) {
                    "Ho gaya Boss, ${known.displayName} khol diya!"
                } else {
                    "Ho gaya Boss, ${known.displayName} app phone mein nahi mila toh browser mein khol diya!"
                }
                ActionExecutionResult(true, msg)
            } else {
                ActionExecutionResult(false, "Boss, ${known.displayName} open nahi ho paya.")
            }
        }

        // Dynamic installed app launcher lookup by app label
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val matched = installed.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == key || label.contains(key)
        }
        if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null && launchIntent(launch, activity)) {
                val label = matched.loadLabel(pm).toString()
                return ActionExecutionResult(true, "Ho gaya Boss, $label khol diya!")
            }
        }

        val searchOk = launchIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(cleaned)}")),
            activity
        )
        return if (searchOk) {
            ActionExecutionResult(true, "Boss, $cleaned app nahi mila toh browser mein khol diya!")
        } else {
            ActionExecutionResult(false, "Boss, $cleaned open nahi ho paya.")
        }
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
        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val needle = raw.lowercase(Locale.ROOT)
            var bestMatch: Pair<String?, String?> = null to null
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val phoneNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val lowerName = displayName.lowercase(Locale.ROOT)
                    if (lowerName == needle && phoneNumber.isNotBlank()) {
                        return@use phoneNumber to displayName
                    }
                    if (bestMatch.first == null && (lowerName.contains(needle) || needle.contains(lowerName)) && phoneNumber.isNotBlank()) {
                        bestMatch = phoneNumber to displayName
                    }
                }
                bestMatch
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
                return ActionExecutionResult(true, "Ho gaya Boss, $display ko call laga rahi hoon!")
            }
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanDial)}"))
        return if (launchIntent(dialIntent, activity)) {
            ActionExecutionResult(true, "Boss, $display ka number dialer mein khol diya—direct call ke liye Call Phone permission allow karein.")
        } else {
            ActionExecutionResult(false, "Boss, $display ko call nahi lag payi.")
        }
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

        if (cleanRecipient.isNotBlank() && !cleanRecipient.equals("Contact", ignoreCase = true)) {
            val (resolvedNumber, matchedName) = resolveContactNumber(cleanRecipient)
            if (!resolvedNumber.isNullOrBlank()) {
                val waDigits = normalizeWhatsAppDigits(resolvedNumber)
                val url = "https://wa.me/$waDigits$encodedMsg"
                val (ok, _) = launchPackageOrUrl(listOf("com.whatsapp", "com.whatsapp.w4b"), url, activity)
                val label = matchedName ?: cleanRecipient
                return if (ok) {
                    ActionExecutionResult(true, "Ho gaya Boss, $label ki WhatsApp chat khol di!")
                } else {
                    ActionExecutionResult(false, "Boss, WhatsApp open nahi ho paya.")
                }
            }
        }

        val fallbackUrl = "https://wa.me/$encodedMsg"
        val (ok, _) = launchPackageOrUrl(listOf("com.whatsapp", "com.whatsapp.w4b"), fallbackUrl, activity)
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

    fun openYouTubeSearch(query: String, activity: Activity? = null): ActionExecutionResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return openApp("youtube", activity)
        val url = "https://www.youtube.com/results?search_query=${Uri.encode(cleanQuery)}"
        val (ok, _) = launchPackageOrUrl(listOf("com.google.android.youtube"), url, activity)
        return if (ok) {
            ActionExecutionResult(true, "Ho gaya Boss, YouTube par $cleanQuery chala diya!")
        } else {
            ActionExecutionResult(false, "Boss, YouTube search open nahi ho paya.")
        }
    }

    fun openMusicPlayer(query: String = "", activity: Activity? = null): ActionExecutionResult {
        val clean = query.trim()
        val pm = context.packageManager
        val hasSpotify = pm.getLaunchIntentForPackage("com.spotify.music") != null
        val hasYtMusic = pm.getLaunchIntentForPackage("com.google.android.apps.youtube.music") != null

        if (clean.isBlank()) {
            val (ok, _) = when {
                hasSpotify -> launchPackageOrUrl(listOf("com.spotify.music"), "https://open.spotify.com", activity)
                hasYtMusic -> launchPackageOrUrl(listOf("com.google.android.apps.youtube.music"), "https://music.youtube.com", activity)
                else -> launchPackageOrUrl(listOf("com.spotify.music", "com.google.android.apps.youtube.music"), "https://music.youtube.com", activity)
            }
            return if (ok) {
                val appLabel = if (hasSpotify) "Spotify" else "YouTube Music"
                ActionExecutionResult(true, "Ho gaya Boss, $appLabel khol diya!")
            } else {
                ActionExecutionResult(false, "Boss, Music player open nahi ho paya.")
            }
        }

        if (hasSpotify) {
            val spotifyUri = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:${Uri.encode(clean)}"))
                .setPackage("com.spotify.music")
            if (launchIntent(spotifyUri, activity)) {
                return ActionExecutionResult(true, "Ho gaya Boss, Spotify par $clean chala diya!")
            }
        }
        val ytMusicUrl = "https://music.youtube.com/search?q=${Uri.encode(clean)}"
        val (ok, _) = launchPackageOrUrl(listOf("com.google.android.apps.youtube.music"), ytMusicUrl, activity)
        return if (ok) {
            ActionExecutionResult(true, "Ho gaya Boss, YouTube Music par $clean chala diya!")
        } else {
            ActionExecutionResult(false, "Boss, music search open nahi ho paya.")
        }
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

    fun lockPhoneWithAccessibility(): Boolean {
        return ZoyaAccessibilityService.instance?.lockDeviceScreen() ?: false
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
