package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class FemaleVoicePreset(
    val id: String,
    val label: String,
    val pitch: Float,
    val speechRate: Float
) {
    SWEET_GF("sweet_gf", "মিষ্টি কণ্ঠ", 1.22f, 0.94f),
    SOFT_WARM("soft_warm", "নরম ও মায়াবী", 1.12f, 0.86f),
    BRIGHT_YOUNG("bright_young", "প্রাণবন্ত", 1.32f, 1.00f),
    NATURAL("natural", "স্বাভাবিক", 1.05f, 0.95f);

    companion object {
        fun fromId(id: String?): FemaleVoicePreset =
            entries.firstOrNull { it.id == id } ?: SWEET_GF
    }
}

data class VoiceOption(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isBengali: Boolean,
    val isLikelyFemale: Boolean,
    val isNetworkRequired: Boolean
)

data class VoiceSettings(
    val selectedVoiceId: String? = null,
    val preset: FemaleVoicePreset = FemaleVoicePreset.SWEET_GF,
    val pitch: Float = FemaleVoicePreset.SWEET_GF.pitch,
    val speechRate: Float = FemaleVoicePreset.SWEET_GF.speechRate,
    val autoSpeak: Boolean = true,
    val continuousMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val listeningLanguage: String = "bn-BD"
)

data class WakeWordMatch(
    val matched: Boolean,
    val remainingCommand: String
)

class VoiceManager(private val context: Context) : TextToSpeech.OnInitListener {
    private val tag = "VoiceManager"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = context.getSharedPreferences("aura_voice_prefs", Context.MODE_PRIVATE)

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var onSpeechDoneCallback: (() -> Unit)? = null
    private var activeUtteranceId: String? = null

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isWakeWordStandby = MutableStateFlow(false)
    val isWakeWordStandby: StateFlow<Boolean> = _isWakeWordStandby.asStateFlow()

    private val _voiceTranscript = MutableStateFlow("")
    val voiceTranscript: StateFlow<String> = _voiceTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _lastSpeechError = MutableStateFlow<String?>(null)
    val lastSpeechError: StateFlow<String?> = _lastSpeechError.asStateFlow()

    private val _isTtsMuted = MutableStateFlow(prefs.getBoolean(KEY_MUTED, false))
    val isTtsMuted: StateFlow<Boolean> = _isTtsMuted.asStateFlow()

    private val _hasBengaliVoice = MutableStateFlow(false)
    val hasBengaliVoice: StateFlow<Boolean> = _hasBengaliVoice.asStateFlow()

    private var isStandbyLoopActive = false
    private var consecutiveStandbyErrors = 0
    private var pendingStandbyRestart: Runnable? = null
    private var standbyCallback: ((String) -> Unit)? = null
    private var standbyCheckAllowed: (() -> Boolean)? = null
    private var speechSessionCounter = 0L

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _voiceSettings = MutableStateFlow(loadSettings())
    val voiceSettings: StateFlow<VoiceSettings> = _voiceSettings.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("মেয়ে কণ্ঠ প্রস্তুত হচ্ছে...")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(tag, "Failed to initialize TTS", e)
            _activeVoiceLabel.value = "ভয়েস ইঞ্জিন চালু করা যায়নি"
        }
    }

    private fun loadSettings(): VoiceSettings {
        val preset = FemaleVoicePreset.fromId(prefs.getString(KEY_PRESET, FemaleVoicePreset.SWEET_GF.id))
        return VoiceSettings(
            selectedVoiceId = prefs.getString(KEY_SELECTED_VOICE, null),
            preset = preset,
            pitch = prefs.getFloat(KEY_PITCH, preset.pitch).coerceIn(0.75f, 1.6f),
            speechRate = prefs.getFloat(KEY_RATE, preset.speechRate).coerceIn(0.65f, 1.4f),
            autoSpeak = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            continuousMode = prefs.getBoolean(KEY_CONTINUOUS, false),
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_WORD, false),
            listeningLanguage = prefs.getString(KEY_LISTEN_LANG, "bn-BD") ?: "bn-BD"
        )
    }

    private fun saveSettings(settings: VoiceSettings) {
        prefs.edit()
            .putString(KEY_SELECTED_VOICE, settings.selectedVoiceId)
            .putString(KEY_PRESET, settings.preset.id)
            .putFloat(KEY_PITCH, settings.pitch)
            .putFloat(KEY_RATE, settings.speechRate)
            .putBoolean(KEY_AUTO_SPEAK, settings.autoSpeak)
            .putBoolean(KEY_CONTINUOUS, settings.continuousMode)
            .putBoolean(KEY_WAKE_WORD, settings.wakeWordEnabled)
            .putString(KEY_LISTEN_LANG, settings.listeningLanguage)
            .apply()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            _isTtsReady.value = true
            configureVoicesAndApply()

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post {
                        if (utteranceId == activeUtteranceId) {
                            _isSpeaking.value = true
                        }
                    }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        if (utteranceId == activeUtteranceId) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            val cb = onSpeechDoneCallback
                            onSpeechDoneCallback = null
                            cb?.invoke()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        if (utteranceId == activeUtteranceId) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            onSpeechDoneCallback = null
                        }
                    }
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    mainHandler.post {
                        if (utteranceId == activeUtteranceId) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            onSpeechDoneCallback = null
                        }
                    }
                }
            })
        } else {
            Log.e(tag, "TTS init returned error code $status")
            _activeVoiceLabel.value = "TTS চালু হয়নি (সেটিংস দেখুন)"
        }
    }

    private fun configureVoicesAndApply() {
        val engine = tts ?: return
        val allVoices = try {
            engine.voices?.toList().orEmpty()
        } catch (e: Exception) {
            Log.w(tag, "Unable to read TTS voices", e)
            emptyList()
        }

        // Prioritize Bengali (BD & IN), then Hindi/English female voices
        val bengaliVoices = allVoices.filter { it.locale.language.equals("bn", ignoreCase = true) }
        _hasBengaliVoice.value = bengaliVoices.isNotEmpty() || isBengaliLocaleSupported(engine)

        val sortedVoices = (if (bengaliVoices.isNotEmpty()) {
            bengaliVoices + allVoices.filter {
                !it.locale.language.equals("bn", ignoreCase = true) &&
                    (it.locale.language.equals("hi", ignoreCase = true) ||
                        it.locale.language.equals("en", ignoreCase = true))
            }.take(8)
        } else {
            allVoices.filter {
                it.locale.language.equals("hi", ignoreCase = true) ||
                    it.locale.language.equals("en", ignoreCase = true)
            }.take(12)
        }).sortedWith(
            compareByDescending<Voice> { it.locale.language.equals("bn", ignoreCase = true) }
                .thenByDescending { isLikelyFemaleVoice(it) }
                .thenByDescending { it.locale.country.equals("BD", ignoreCase = true) }
                .thenBy { it.isNetworkConnectionRequired }
                .thenBy { it.name }
        )

        _availableVoices.value = sortedVoices.map { voice ->
            VoiceOption(
                id = voice.name,
                displayName = formatVoiceName(voice),
                localeTag = voice.locale.toLanguageTag(),
                isBengali = voice.locale.language.equals("bn", ignoreCase = true),
                isLikelyFemale = isLikelyFemaleVoice(voice),
                isNetworkRequired = voice.isNetworkConnectionRequired
            )
        }

        val currentSettings = _voiceSettings.value
        val savedVoice = currentSettings.selectedVoiceId?.let { id ->
            allVoices.firstOrNull { it.name == id }
        }
        val chosenVoice = savedVoice ?: pickBestFemaleVoice(allVoices)

        if (chosenVoice != null) {
            try {
                engine.voice = chosenVoice
                _activeVoiceLabel.value = buildVoiceBadgeLabel(chosenVoice, currentSettings.preset)
                if (savedVoice == null) {
                    val updated = currentSettings.copy(selectedVoiceId = chosenVoice.name)
                    _voiceSettings.value = updated
                    saveSettings(updated)
                }
            } catch (e: Exception) {
                Log.w(tag, "Failed to assign voice ${chosenVoice.name}", e)
                applyLocaleFallback(engine)
            }
        } else {
            applyLocaleFallback(engine)
        }

        engine.setPitch(currentSettings.pitch)
        engine.setSpeechRate(currentSettings.speechRate)
    }

    private fun isBengaliLocaleSupported(engine: TextToSpeech): Boolean {
        val bd = engine.isLanguageAvailable(Locale.forLanguageTag("bn-BD"))
        val ind = engine.isLanguageAvailable(Locale.forLanguageTag("bn-IN"))
        return bd >= TextToSpeech.LANG_AVAILABLE || ind >= TextToSpeech.LANG_AVAILABLE
    }

    private fun applyLocaleFallback(engine: TextToSpeech) {
        val localesToTry = listOf(
            Locale.forLanguageTag("bn-BD"),
            Locale.forLanguageTag("bn-IN"),
            Locale.forLanguageTag("bn"),
            Locale.getDefault()
        )
        var appliedLocale: Locale? = null
        for (loc in localesToTry) {
            val res = engine.setLanguage(loc)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                appliedLocale = loc
                break
            }
        }
        val isBn = appliedLocale?.language?.equals("bn", ignoreCase = true) == true
        _hasBengaliVoice.value = isBn
        _activeVoiceLabel.value = if (isBn) {
            "বাংলা মেয়ে কণ্ঠ • ${_voiceSettings.value.preset.label}"
        } else {
            "মেয়ে কণ্ঠ (বাংলা ডেটা ডাউনলোড করুন)"
        }
    }

    private fun pickBestFemaleVoice(voices: List<Voice>): Voice? {
        if (voices.isEmpty()) return null
        val scored = voices.mapNotNull { voice ->
            val lang = voice.locale.language.lowercase(Locale.ROOT)
            val country = voice.locale.country.uppercase(Locale.ROOT)
            val langScore = when {
                lang == "bn" && country == "BD" -> 100
                lang == "bn" && country == "IN" -> 90
                lang == "bn" -> 80
                lang == "hi" -> 30
                lang == "en" -> 20
                else -> 0
            }
            if (langScore == 0) return@mapNotNull null

            val femaleBonus = when {
                isLikelyFemaleVoice(voice) -> 50
                isLikelyMaleVoice(voice) -> -40
                else -> 10
            }
            val offlineBonus = if (!voice.isNetworkConnectionRequired) 12 else 0
            val qualityBonus = (voice.quality / 100).coerceIn(0, 5)
            voice to (langScore + femaleBonus + offlineBonus + qualityBonus)
        }
        return scored.maxByOrNull { it.second }?.first
    }

    /**
     * Heuristic tailored for Google Speech Services, Samsung TTS, and standard Android voices.
     * Note: On Google TTS, Bengali female voices commonly use `bn-bd-x-ban` or `bn-in-x-bnf` / `bna`
     * while male voices often use `bnd` / `bnm`.
     */
    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val name = voice.name.lowercase(Locale.ROOT)
        val features = voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        if (features.contains("female")) return true
        if (name.contains("female") || name.contains("woman") || name.contains("girl")) return true
        if (name.contains("sfg") || name.contains("iob") || name.contains("tpf") ||
            name.contains("ban") || name.contains("bnf") || name.contains("bna") ||
            name.contains("hia") || name.contains("hic") || name.contains("f00") ||
            name.contains("f01") || name.contains("f02") || name.contains("aditi") ||
            name.contains("neerja") || name.contains("swara") || name.contains("naba") ||
            name.contains("tanisha") || name.contains("priti")
        ) return true
        return false
    }

    private fun isLikelyMaleVoice(voice: Voice): Boolean {
        val name = voice.name.lowercase(Locale.ROOT)
        val features = voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        if (features.contains("male") && !features.contains("female")) return true
        if ((name.contains("male") && !name.contains("female")) || name.contains("man") || name.contains("boy")) {
            return true
        }
        if (name.contains("bnd") || name.contains("bnm") || name.contains("iom") ||
            name.contains("tpd") || name.contains("hid") || name.contains("m00") ||
            name.contains("m01") || name.contains("pradeep") || name.contains("bashkar")
        ) return true
        return false
    }

    private fun formatVoiceName(voice: Voice): String {
        val langLabel = when {
            voice.locale.language.equals("bn", true) && voice.locale.country.equals("BD", true) -> "বাংলা (BD)"
            voice.locale.language.equals("bn", true) && voice.locale.country.equals("IN", true) -> "বাংলা (IN)"
            voice.locale.language.equals("bn", true) -> "বাংলা"
            voice.locale.language.equals("hi", true) -> "হিন্দি"
            voice.locale.language.equals("en", true) -> "English (${voice.locale.country})"
            else -> voice.locale.displayName
        }
        val genderTag = when {
            isLikelyFemaleVoice(voice) -> "মেয়ে কণ্ঠ"
            isLikelyMaleVoice(voice) -> "পুরুষ কণ্ঠ"
            else -> "ভয়েস"
        }
        val shortCode = voice.name.substringAfterLast("-x-").take(6).uppercase(Locale.ROOT)
        val offlineTag = if (voice.isNetworkConnectionRequired) "অনলাইন" else "অফলাইন"
        return "$langLabel • $genderTag ($shortCode, $offlineTag)"
    }

    private fun buildVoiceBadgeLabel(voice: Voice, preset: FemaleVoicePreset): String {
        val lang = if (voice.locale.language.equals("bn", true)) "বাংলা" else voice.locale.language.uppercase(Locale.ROOT)
        val gender = if (isLikelyMaleVoice(voice)) "পুরুষ কণ্ঠ" else "মেয়ে কণ্ঠ"
        return "$lang $gender • ${preset.label}"
    }

    fun applyPreset(preset: FemaleVoicePreset) {
        val updated = _voiceSettings.value.copy(
            preset = preset,
            pitch = preset.pitch,
            speechRate = preset.speechRate
        )
        _voiceSettings.value = updated
        saveSettings(updated)
        tts?.setPitch(updated.pitch)
        tts?.setSpeechRate(updated.speechRate)
        refreshVoiceBadge()
    }

    fun updatePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.6f)
        val updated = _voiceSettings.value.copy(pitch = clamped)
        _voiceSettings.value = updated
        saveSettings(updated)
        tts?.setPitch(clamped)
    }

    fun updateSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.65f, 1.4f)
        val updated = _voiceSettings.value.copy(speechRate = clamped)
        _voiceSettings.value = updated
        saveSettings(updated)
        tts?.setSpeechRate(clamped)
    }

    fun selectVoice(voiceId: String) {
        val updated = _voiceSettings.value.copy(selectedVoiceId = voiceId)
        _voiceSettings.value = updated
        saveSettings(updated)
        val found = tts?.voices?.firstOrNull { it.name == voiceId }
        if (found != null) {
            try {
                tts?.voice = found
                _activeVoiceLabel.value = buildVoiceBadgeLabel(found, updated.preset)
            } catch (e: Exception) {
                Log.w(tag, "Failed to switch voice", e)
            }
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        val updated = _voiceSettings.value.copy(autoSpeak = enabled)
        _voiceSettings.value = updated
        saveSettings(updated)
    }

    fun setContinuousMode(enabled: Boolean) {
        val updated = _voiceSettings.value.copy(continuousMode = enabled)
        _voiceSettings.value = updated
        saveSettings(updated)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        val updated = _voiceSettings.value.copy(wakeWordEnabled = enabled)
        _voiceSettings.value = updated
        saveSettings(updated)
        if (!enabled) {
            stopWakeWordStandby()
        }
    }

    fun setListeningLanguage(langTag: String) {
        val updated = _voiceSettings.value.copy(listeningLanguage = langTag)
        _voiceSettings.value = updated
        saveSettings(updated)
    }

    fun setMuted(muted: Boolean) {
        _isTtsMuted.value = muted
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
        if (muted) {
            stopSpeaking()
        }
    }

    fun toggleMute(): Boolean {
        val next = !_isTtsMuted.value
        setMuted(next)
        return next
    }

    fun refreshVoices() {
        if (_isTtsReady.value) {
            configureVoicesAndApply()
        } else {
            initTts()
        }
    }

    private fun refreshVoiceBadge() {
        val engine = tts ?: return
        val current = engine.voice
        if (current != null) {
            _activeVoiceLabel.value = buildVoiceBadgeLabel(current, _voiceSettings.value.preset)
        }
    }

    /**
     * Strips markdown characters and Unicode emojis so TTS reads natural, sweet Bengali text
     * without pronouncing emoji descriptions like "red heart" or "sparkles".
     */
    fun cleanTextForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*#_`~\\[\\](){}|<>]"), " ")
            .replace(Regex("https?://\\S+"), "")
            .replace(
                Regex("[\\p{So}\\p{Cn}\\u200D\\uFE0F\\u2600-\\u27BF\\uE000-\\uF8FF]"),
                " "
            )
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun speak(
        text: String,
        messageId: Long? = null,
        forceSpeak: Boolean = false,
        onDone: (() -> Unit)? = null
    ) {
        if (!forceSpeak && (_isTtsMuted.value || !_voiceSettings.value.autoSpeak)) {
            onDone?.invoke()
            return
        }
        if (!_isTtsReady.value) {
            Log.w(tag, "TTS not ready yet")
            return
        }
        val cleanText = cleanTextForSpeech(text)
        if (cleanText.isBlank()) {
            onDone?.invoke()
            return
        }

        val engine = tts ?: return
        val settings = _voiceSettings.value
        val uttId = "aura_utt_${System.currentTimeMillis()}"
        activeUtteranceId = uttId
        onSpeechDoneCallback = onDone
        _speakingMessageId.value = messageId

        try {
            engine.setPitch(settings.pitch)
            engine.setSpeechRate(settings.speechRate)
            val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, uttId)
            if (result == TextToSpeech.SUCCESS) {
                _isSpeaking.value = true
            } else {
                _isSpeaking.value = false
                _speakingMessageId.value = null
                onSpeechDoneCallback = null
            }
        } catch (e: Exception) {
            Log.e(tag, "TTS speak failed", e)
            _isSpeaking.value = false
            _speakingMessageId.value = null
            onSpeechDoneCallback = null
        }
    }

    fun stopSpeaking() {
        try {
            onSpeechDoneCallback = null
            activeUtteranceId = null
            tts?.stop()
        } catch (e: Exception) {
            Log.e(tag, "Error stopping TTS", e)
        } finally {
            _isSpeaking.value = false
            _speakingMessageId.value = null
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun createSpeechFallbackIntent(): Intent {
        val lang = _voiceSettings.value.listeningLanguage
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Aura শুনছে... কথা বলুন")
        }
    }

    fun openTtsSettings(): Boolean {
        return try {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(tag, "Unable to open TTS settings", e)
            false
        }
    }

    fun clearSpeechError() {
        _lastSpeechError.value = null
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun startListening(
        onUnavailable: (() -> Unit)? = null,
        onResult: (String) -> Unit
    ) {
        _lastSpeechError.value = null
        if (!hasMicPermission()) {
            _lastSpeechError.value = "মাইক্রোফোন অনুমতি দেওয়া হয়নি"
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _lastSpeechError.value = "ভয়েস রিকগনিশন সেবা চালু হচ্ছে না"
            onUnavailable?.invoke()
            return
        }

        stopSpeaking()
        val mySession = ++speechSessionCounter

        mainHandler.post {
            if (mySession != speechSessionCounter) return@post
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)

                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        if (mySession != speechSessionCounter) return
                        _isListening.value = true
                        _voiceTranscript.value = "শুনছি... কথা বলো"
                        _rmsLevel.value = 0.05f
                    }

                    override fun onBeginningOfSpeech() {
                        if (mySession != speechSessionCounter) return
                        _voiceTranscript.value = "শুনছি..."
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        if (mySession != speechSessionCounter) return
                        val normalized = ((rmsdB + 2f) / 14f).coerceIn(0f, 1f)
                        _rmsLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        if (mySession != speechSessionCounter) return
                        _isListening.value = false
                        _rmsLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        if (mySession != speechSessionCounter) return
                        _isListening.value = false
                        _rmsLevel.value = 0f
                        _voiceTranscript.value = ""
                        val msg = mapSpeechErrorToBengali(error)
                        _lastSpeechError.value = msg
                        Log.w(tag, "Speech recognition error $error: $msg")
                        // On Android 15 devices where inline recognizer lacks language pack or blocks client, fall back to system dialog
                        if (error == 12 || error == 13 || error == 14) {
                            onUnavailable?.invoke()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (mySession != speechSessionCounter) return
                        _isListening.value = false
                        _rmsLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        _voiceTranscript.value = spoken
                        if (spoken.isNotBlank()) {
                            _lastSpeechError.value = null
                            onResult(spoken)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (mySession != speechSessionCounter) return
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                            _voiceTranscript.value = it
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val lang = _voiceSettings.value.listeningLanguage
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Aura শুনছে...")
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(tag, "Error starting voice recognition", e)
                _isListening.value = false
                _rmsLevel.value = 0f
                _lastSpeechError.value = "মাইক্রোফোন চালু করা যায়নি"
                onUnavailable?.invoke()
            }
        }
    }

    private fun mapSpeechErrorToBengali(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "অডিও রেকর্ড করতে সমস্যা হয়েছে"
        SpeechRecognizer.ERROR_CLIENT -> "ভয়েস সার্ভিস রিসেট হচ্ছে, আবার চেষ্টা করুন"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোন অনুমতি দেওয়া হয়নি"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ইন্টারনেট সংযোগ প্রয়োজন"
        SpeechRecognizer.ERROR_NO_MATCH -> "স্পষ্টভাবে শোনা যায়নি, আবার বলুন"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ভয়েস সার্ভিস ব্যস্ত, একটু পরে বলুন"
        SpeechRecognizer.ERROR_SERVER -> "সার্ভার সমস্যা, আবার চেষ্টা করুন"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি"
        12, 13 -> "ফোনে নির্বাচিত ভাষার অফলাইন প্যাক নেই, সিস্টেম ডায়ালগ খোলা হচ্ছে"
        14 -> "ভয়েস সার্ভার বিচ্ছিন্ন হয়েছে, আবার চেষ্টা করুন"
        15 -> "ভয়েস সার্ভিস ব্যস্ত (Too many requests), একটু অপেক্ষা করুন"
        else -> "শুনতে সমস্যা হয়েছে, আবার চেষ্টা করুন"
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.e(tag, "Error stopping listener", e)
            } finally {
                _isListening.value = false
                _rmsLevel.value = 0f
            }
        }
    }

    /**
     * Checks if spoken text contains the wake phrase "হেই ওরা" / "হেই অরা" / "Hey Aura"
     * and extracts any trailing command if the user spoke both together.
     */
    fun matchWakeWord(rawTranscript: String): WakeWordMatch {
        val normalized = rawTranscript
            .lowercase(Locale.ROOT)
            .replace(Regex("[,।!?.]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isBlank()) return WakeWordMatch(false, "")

        val phrases = listOf(
            "হেই ওরা", "হেই অরা", "হে ওরা", "হে অরা",
            "হ্যালো ওরা", "হ্যালো অরা", "হাই ওরা", "হাই অরা",
            "শুনছো ওরা", "শুনছো অরা", "শোনো ওরা", "শোনো অরা",
            "ওই ওরা", "ওই অরা", "এই ওরা", "এই অরা",
            "ওকে ওরা", "ওকে অরা", "আরে ওরা", "আরে অরা",
            "hey aura", "hi aura", "hello aura", "ok aura",
            "hey ora", "hi ora", "hello ora", "hey laura",
            "hei ora", "hei aura", "he ora", "he aura",
            "hay aura", "hay ora"
        )

        for (phrase in phrases) {
            if (normalized == phrase) {
                return WakeWordMatch(matched = true, remainingCommand = "")
            }
            val idx = normalized.indexOf(phrase)
            if (idx >= 0) {
                val after = normalized.substring(idx + phrase.length).trim()
                return WakeWordMatch(matched = true, remainingCommand = after)
            }
        }

        // Single-word direct call like just "ওরা" or "অরা" or "aura"
        if (normalized == "ওরা" || normalized == "অরা" || normalized == "aura" || normalized == "ora") {
            return WakeWordMatch(matched = true, remainingCommand = "")
        }

        return WakeWordMatch(false, "")
    }

    /**
     * Starts low-overhead foreground standby listening for "হেই ওরা" (Hey Aura).
     * Automatically pauses while Aura is speaking or executing active listening.
     */
    fun startWakeWordStandby(
        canListen: () -> Boolean = { true },
        onWakeWordDetected: (remainingCommand: String) -> Unit
    ) {
        standbyCallback = onWakeWordDetected
        standbyCheckAllowed = canListen
        if (!_voiceSettings.value.wakeWordEnabled) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isWakeWordStandby.value = false
            return
        }
        isStandbyLoopActive = true
        consecutiveStandbyErrors = 0
        scheduleStandbyCycle(delayMs = 250L)
    }

    fun stopWakeWordStandby() {
        isStandbyLoopActive = false
        _isWakeWordStandby.value = false
        pendingStandbyRestart?.let { mainHandler.removeCallbacks(it) }
        pendingStandbyRestart = null
        if (!_isListening.value) {
            mainHandler.post {
                try {
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                } catch (_: Exception) {}
            }
        }
    }

    private fun scheduleStandbyCycle(delayMs: Long) {
        pendingStandbyRestart?.let { mainHandler.removeCallbacks(it) }
        if (!isStandbyLoopActive || !_voiceSettings.value.wakeWordEnabled) {
            _isWakeWordStandby.value = false
            return
        }
        val runnable = Runnable { runStandbyListenOnce() }
        pendingStandbyRestart = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun runStandbyListenOnce() {
        if (!isStandbyLoopActive || !_voiceSettings.value.wakeWordEnabled || !hasMicPermission()) {
            _isWakeWordStandby.value = false
            return
        }
        if (_isSpeaking.value || _isListening.value || (standbyCheckAllowed?.invoke() == false)) {
            scheduleStandbyCycle(delayMs = 900L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isWakeWordStandby.value = false
            isStandbyLoopActive = false
            return
        }

        val mySession = ++speechSessionCounter

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            _isWakeWordStandby.value = true

            var triggered = false

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (triggered || mySession != speechSessionCounter) return
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        isStandbyLoopActive = false
                        _isWakeWordStandby.value = false
                        _lastSpeechError.value = "হেই ওরা শোনার জন্য মাইক্রোফোন অনুমতি দিন"
                        return
                    }
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        consecutiveStandbyErrors = 0
                        scheduleStandbyCycle(delayMs = 800L)
                    } else {
                        consecutiveStandbyErrors++
                        if (consecutiveStandbyErrors >= 5) {
                            _isWakeWordStandby.value = false
                            isStandbyLoopActive = false
                            Log.w(tag, "Stopping standby after repeated errors (last=$error)")
                        } else {
                            val backoff = if (error == 15 || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 3500L else 2200L
                            scheduleStandbyCycle(delayMs = backoff)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (triggered || mySession != speechSessionCounter) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    for (candidate in matches) {
                        val match = matchWakeWord(candidate)
                        if (match.matched && match.remainingCommand.isBlank()) {
                            continue
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (triggered || mySession != speechSessionCounter) return
                    consecutiveStandbyErrors = 0
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    for (candidate in matches) {
                        val match = matchWakeWord(candidate)
                        if (match.matched) {
                            triggered = true
                            _isWakeWordStandby.value = false
                            try {
                                speechRecognizer?.destroy()
                                speechRecognizer = null
                            } catch (_: Exception) {}
                            standbyCallback?.invoke(match.remainingCommand)
                            return
                        }
                    }
                    scheduleStandbyCycle(delayMs = 800L)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val lang = _voiceSettings.value.listeningLanguage
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.w(tag, "Standby listen cycle error", e)
            consecutiveStandbyErrors++
            if (consecutiveStandbyErrors < 6) {
                scheduleStandbyCycle(delayMs = 2500L)
            } else {
                isStandbyLoopActive = false
                _isWakeWordStandby.value = false
            }
        }
    }

    fun release() {
        mainHandler.post {
            try {
                isStandbyLoopActive = false
                pendingStandbyRestart?.let { mainHandler.removeCallbacks(it) }
                pendingStandbyRestart = null
                onSpeechDoneCallback = null
                tts?.stop()
                tts?.shutdown()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e(tag, "Error releasing voice manager", e)
            }
        }
    }

    companion object {
        private const val KEY_SELECTED_VOICE = "selected_voice_id"
        private const val KEY_PRESET = "voice_preset"
        private const val KEY_PITCH = "voice_pitch"
        private const val KEY_RATE = "voice_rate"
        private const val KEY_AUTO_SPEAK = "auto_speak"
        private const val KEY_CONTINUOUS = "continuous_mode"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_LISTEN_LANG = "listen_language"
        private const val KEY_MUTED = "tts_muted"
    }
}
