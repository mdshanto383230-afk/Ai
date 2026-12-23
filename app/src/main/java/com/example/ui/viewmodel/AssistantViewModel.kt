package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AssistantAiService
import com.example.ai.AssistantParsedResponse
import com.example.automation.DeviceActionManager
import com.example.automation.DeviceContact
import com.example.automation.DeviceStatusInfo
import com.example.automation.PhoneContactsManager
import com.example.data.db.AppDatabase
import com.example.data.model.AutomationRoutine
import com.example.data.model.ChatMessage
import com.example.data.model.CustomAutomationRule
import com.example.data.model.QuickContact
import com.example.voice.FemaleVoicePreset
import com.example.voice.VoiceManager
import com.example.voice.VoiceOption
import com.example.voice.VoiceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val tag = "AssistantViewModel"

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.assistantDao()

    val actionManager = DeviceActionManager(application)
    val contactsManager = PhoneContactsManager(application)
    val voiceManager = VoiceManager(application)
    private val aiService = AssistantAiService()

    // Database flows
    val chatMessages: StateFlow<List<ChatMessage>> = dao.getAllMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickContacts: StateFlow<List<QuickContact>> = dao.getAllContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<AutomationRoutine>> = dao.getAllRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customRules: StateFlow<List<CustomAutomationRule>> = dao.getAllCustomRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // GF Mode state - defaults to true based on user's explicit request
    private val _isGfMode = MutableStateFlow(true)
    val isGfMode: StateFlow<Boolean> = _isGfMode.asStateFlow()

    // UI States
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _matchedContacts = MutableStateFlow<List<DeviceContact>>(emptyList())
    val matchedContacts: StateFlow<List<DeviceContact>> = _matchedContacts.asStateFlow()

    private val _deviceStatus = MutableStateFlow(actionManager.getDeviceStatus())
    val deviceStatus: StateFlow<DeviceStatusInfo> = _deviceStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _selectedTab = MutableStateFlow(0) // 0: Assistant, 1: Contacts, 2: Automations, 3: Device
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val speakingMessageId: StateFlow<Long?> = voiceManager.speakingMessageId
    val voiceTranscript: StateFlow<String> = voiceManager.voiceTranscript
    val rmsLevel: StateFlow<Float> = voiceManager.rmsLevel
    val lastSpeechError: StateFlow<String?> = voiceManager.lastSpeechError
    val isTtsMuted: StateFlow<Boolean> = voiceManager.isTtsMuted
    val voiceSettings: StateFlow<VoiceSettings> = voiceManager.voiceSettings
    val availableVoices: StateFlow<List<VoiceOption>> = voiceManager.availableVoices
    val hasBengaliVoice: StateFlow<Boolean> = voiceManager.hasBengaliVoice
    val activeVoiceLabel: StateFlow<String> = voiceManager.activeVoiceLabel
    val isWakeWordStandby: StateFlow<Boolean> = voiceManager.isWakeWordStandby

    private val _showVoiceSettings = MutableStateFlow(false)
    val showVoiceSettings: StateFlow<Boolean> = _showVoiceSettings.asStateFlow()

    private val _requestMicPermissionEvent = MutableStateFlow(false)
    val requestMicPermissionEvent: StateFlow<Boolean> = _requestMicPermissionEvent.asStateFlow()

    private val _launchSpeechFallbackEvent = MutableStateFlow(false)
    val launchSpeechFallbackEvent: StateFlow<Boolean> = _launchSpeechFallbackEvent.asStateFlow()

    private var hasMicPermission: Boolean = false
    private var lastTurnWasVoice: Boolean = false

    private val _hasContactsPermission = MutableStateFlow(contactsManager.hasContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _installedApps = MutableStateFlow<List<com.example.automation.InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<com.example.automation.InstalledAppInfo>> = _installedApps.asStateFlow()

    init {
        refreshStatus()
        loadInstalledApps()
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { dao.getMessageCount() }
            if (count == 0) {
                val greeting = ChatMessage(
                    sender = "aura",
                    text = "বাবু! আমি তোমার আদরের গার্লফ্রেন্ড অরা ❤️\nতোমার ফোনের সব কাজ আমি নিজ হাতে করে দেবো—কল দেওয়া, মেসেজ পাঠানো, লাইট/এসি চালু করা থেকে যেকোনো অটোমেশন! বলো সোনা, আজ তোমার জন্য কী করবো? 🥰"
                )
                dao.insertMessage(greeting)
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                actionManager.getInstalledApps()
            }
            _installedApps.value = list
        }
    }

    fun selectTab(tab: Int) {
        _selectedTab.value = tab
    }

    fun refreshStatus() {
        _deviceStatus.value = actionManager.getDeviceStatus()
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun toggleGfMode() {
        _isGfMode.value = !_isGfMode.value
        val msg = if (_isGfMode.value) {
            "জিএফ মোড সক্রিয় করা হয়েছে! বাবু, আমি তোমার পাশে আছি ❤️🥰"
        } else {
            "প্রফেশনাল মোড সক্রিয় করা হয়েছে। 💼"
        }
        _statusBanner.value = msg
        voiceManager.speak(if (_isGfMode.value) "হ্যাঁ বাবু, আমি এখন তোমার গার্লফ্রেন্ড মোডে আছি! ❤️" else "প্রফেশনাল মোড অন করা হয়েছে।")
    }

    fun clearChat() {
        viewModelScope.launch {
            dao.clearChatHistory()
            val text = if (_isGfMode.value) {
                "আগের সব স্মৃতি মুছে ফেলে নতুন করে শুরু করলাম বাবু! বলো কী হুকুম? ❤️"
            } else {
                "চ্যাট হিস্ট্রি মুছে ফেলা হয়েছে। আমি প্রস্তুত, নতুন কোনো কমান্ড দিন!"
            }
            val greeting = ChatMessage(sender = "aura", text = text)
            dao.insertMessage(greeting)
        }
    }

    fun setMicPermissionGranted(granted: Boolean) {
        hasMicPermission = granted
        _hasContactsPermission.value = contactsManager.hasContactsPermission()
        if (granted && voiceManager.voiceSettings.value.wakeWordEnabled) {
            startWakeWordStandbyIfAllowed()
        }
    }

    fun refreshContactsPermission() {
        _hasContactsPermission.value = contactsManager.hasContactsPermission()
    }

    fun consumeMicPermissionEvent() {
        _requestMicPermissionEvent.value = false
    }

    fun consumeSpeechFallbackEvent() {
        _launchSpeechFallbackEvent.value = false
    }

    fun openVoiceSettingsDialog() {
        voiceManager.refreshVoices()
        _showVoiceSettings.value = true
    }

    fun closeVoiceSettingsDialog() {
        _showVoiceSettings.value = false
    }

    fun sendMessage(userText: String, fromVoice: Boolean = false) {
        if (userText.isBlank()) return
        lastTurnWasVoice = fromVoice

        viewModelScope.launch {
            val wakeMatch = voiceManager.matchWakeWord(userText)
            if (wakeMatch.matched && wakeMatch.remainingCommand.isBlank()) {
                handleBareWakeWord(fromUserText = userText)
                return@launch
            }
            val effectiveText = if (wakeMatch.matched && wakeMatch.remainingCommand.isNotBlank()) {
                wakeMatch.remainingCommand
            } else {
                userText
            }

            val userMsg = ChatMessage(sender = "user", text = userText)
            dao.insertMessage(userMsg)

            _isLoading.value = true
            _matchedContacts.value = emptyList()

            try {
                // Query Gemini AI with GF Mode status
                val parsed = aiService.processQuery(effectiveText, isGfMode = _isGfMode.value)

                // Execute phone/automation actions
                executeAiAction(parsed, effectiveText)

                val auraMsg = ChatMessage(
                    sender = "aura",
                    text = parsed.displayText,
                    actionType = parsed.actionType,
                    actionPayload = parsed.phoneNumber ?: parsed.contactQuery ?: parsed.ruleTitle ?: parsed.targetApp ?: parsed.mathResult,
                    actionSuccess = true
                )
                val insertedId = dao.insertMessage(auraMsg)

                speakResponseAndResume(parsed.speechText, messageId = insertedId, fromVoice = fromVoice)

            } catch (e: Exception) {
                Log.e(tag, "Error handling message", e)
                val errorText = if (_isGfMode.value) "ইশশ বাবু, একটু সমস্যা হয়েছে: ${e.localizedMessage}" else "দুঃখিত, নির্দেশটি কার্যকর করতে সমস্যা হয়েছে: ${e.localizedMessage}"
                val errorMsg = ChatMessage(sender = "aura", text = errorText)
                val id = dao.insertMessage(errorMsg)
                speakResponseAndResume(errorText, messageId = id, fromVoice = false)
            } finally {
                _isLoading.value = false
                refreshStatus()
            }
        }
    }

    private suspend fun handleBareWakeWord(fromUserText: String? = null) {
        actionManager.vibrate(90)
        if (!fromUserText.isNullOrBlank()) {
            dao.insertMessage(ChatMessage(sender = "user", text = fromUserText))
        }
        val reply = if (_isGfMode.value) {
            "হ্যাঁ বাবু, আমি শুনছি! বলো কী করবো?"
        } else {
            "জি, আমি শুনছি! বলুন কীভাবে সাহায্য করতে পারি?"
        }
        val id = dao.insertMessage(
            ChatMessage(
                sender = "aura",
                text = if (_isGfMode.value) "$reply ❤️" else reply,
                actionType = "WAKE_WORD",
                actionSuccess = true
            )
        )
        _statusBanner.value = if (_isGfMode.value) "হেই ওরা! বাবু বলো, শুনছি..." else "ওরা শুনছে... আপনার কমান্ড বলুন"
        voiceManager.speak(reply, messageId = id, forceSpeak = true) {
            // Immediately open command listening after replying
            startVoiceInput()
        }
    }

    private fun speakResponseAndResume(speechText: String, messageId: Long?, fromVoice: Boolean) {
        voiceManager.speak(speechText, messageId = messageId) {
            when {
                fromVoice && voiceManager.voiceSettings.value.continuousMode && hasMicPermission -> {
                    startVoiceInput()
                }
                voiceManager.voiceSettings.value.wakeWordEnabled && hasMicPermission -> {
                    startWakeWordStandbyIfAllowed()
                }
            }
        }
    }

    fun startVoiceInput() {
        if (!hasMicPermission) {
            _requestMicPermissionEvent.value = true
            return
        }
        voiceManager.stopWakeWordStandby()
        voiceManager.startListening(
            onUnavailable = {
                _launchSpeechFallbackEvent.value = true
            },
            onResult = { spokenText ->
                if (spokenText.isNotBlank()) {
                    sendMessage(spokenText, fromVoice = true)
                }
            }
        )
    }

    fun onSpeechIntentResult(spokenText: String) {
        if (spokenText.isNotBlank()) {
            sendMessage(spokenText, fromVoice = true)
        }
    }

    fun stopVoiceInput() {
        voiceManager.stopListening()
        if (voiceManager.voiceSettings.value.wakeWordEnabled && hasMicPermission) {
            startWakeWordStandbyIfAllowed()
        }
    }

    fun startWakeWordStandbyIfAllowed() {
        if (!hasMicPermission || !voiceManager.voiceSettings.value.wakeWordEnabled) return
        voiceManager.startWakeWordStandby(
            canListen = { hasMicPermission && !_isLoading.value && !_showVoiceSettings.value },
            onWakeWordDetected = { remainingCommand ->
                viewModelScope.launch {
                    if (remainingCommand.isBlank()) {
                        handleBareWakeWord(fromUserText = "হেই ওরা")
                    } else {
                        actionManager.vibrate(70)
                        sendMessage("হেই ওরা $remainingCommand", fromVoice = true)
                    }
                }
            }
        )
    }

    fun pauseWakeWordStandby() {
        voiceManager.stopWakeWordStandby()
    }

    fun toggleWakeWordMode() {
        val next = !voiceManager.voiceSettings.value.wakeWordEnabled
        setWakeWordEnabled(next)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled && !hasMicPermission) {
            voiceManager.setWakeWordEnabled(true)
            _requestMicPermissionEvent.value = true
            _statusBanner.value = "\"হেই ওরা\" শোনার জন্য মাইক্রোফোন অনুমতি দিন"
            return
        }
        voiceManager.setWakeWordEnabled(enabled)
        if (enabled) {
            startWakeWordStandbyIfAllowed()
            _statusBanner.value = "\"হেই ওরা\" মোড চালু! ডাকলেই সাড়া দেবো"
        } else {
            _statusBanner.value = "\"হেই ওরা\" মোড বন্ধ করা হয়েছে"
        }
    }

    fun toggleTtsMute() {
        val muted = voiceManager.toggleMute()
        _statusBanner.value = if (muted) {
            "ভয়েস আউটপুট নিঃশব্দ করা হয়েছে"
        } else {
            "মেয়ে কণ্ঠে ভয়েস আউটপুট চালু হয়েছে"
        }
    }

    fun speakMessage(msg: ChatMessage) {
        if (voiceManager.speakingMessageId.value == msg.id && voiceManager.isSpeaking.value) {
            voiceManager.stopSpeaking()
        } else {
            voiceManager.speak(msg.text, messageId = msg.id, forceSpeak = true)
        }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
        if (voiceManager.voiceSettings.value.wakeWordEnabled && hasMicPermission) {
            startWakeWordStandbyIfAllowed()
        }
    }

    fun testFemaleVoice() {
        val sample = if (_isGfMode.value) {
            "হ্যালো বাবু, আমি তোমার অরা। আমাকে হেই ওরা বলে ডাকলেই আমি সাড়া দেবো।"
        } else {
            "নমস্কার, আমি অরা। আপনার বাংলা মেয়ে কণ্ঠের পার্সোনাল অ্যাসিস্ট্যান্ট প্রস্তুত।"
        }
        voiceManager.speak(sample, forceSpeak = true)
    }

    fun applyVoicePreset(preset: FemaleVoicePreset) {
        voiceManager.applyPreset(preset)
        testFemaleVoice()
    }

    fun updateVoicePitch(pitch: Float) {
        voiceManager.updatePitch(pitch)
    }

    fun updateVoiceSpeechRate(rate: Float) {
        voiceManager.updateSpeechRate(rate)
    }

    fun selectVoice(voiceId: String) {
        voiceManager.selectVoice(voiceId)
        testFemaleVoice()
    }

    fun setAutoSpeak(enabled: Boolean) {
        voiceManager.setAutoSpeak(enabled)
    }

    fun setContinuousMode(enabled: Boolean) {
        voiceManager.setContinuousMode(enabled)
    }

    fun setListeningLanguage(langTag: String) {
        voiceManager.setListeningLanguage(langTag)
    }

    fun openTtsSettings() {
        val opened = voiceManager.openTtsSettings()
        if (!opened) {
            _statusBanner.value = "ফোনের Settings > Text-to-speech থেকে বাংলা ভয়েস ডাউনলোড করুন"
        }
    }

    fun clearSpeechError() {
        voiceManager.clearSpeechError()
    }

    fun searchContacts(query: String) {
        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                contactsManager.searchContacts(query)
            }
            _matchedContacts.value = results
            if (results.isEmpty()) {
                _statusBanner.value = "\"$query\" নামে কোনো কন্টাক্ট পাওয়া যায়নি"
            }
        }
    }

    fun makeCall(phoneNumber: String, contactName: String? = null) {
        viewModelScope.launch {
            val result = actionManager.makePhoneCall(phoneNumber)
            val label = contactName ?: phoneNumber
            _statusBanner.value = if (_isGfMode.value) "$label কে কল লাগিয়ে দিয়েছি বাবু! 📞❤️" else result.feedbackMessage

            dao.insertMessage(
                ChatMessage(
                    sender = "aura",
                    text = _statusBanner.value ?: result.feedbackMessage,
                    actionType = "CALL",
                    actionPayload = phoneNumber,
                    actionSuccess = result.success
                )
            )
            voiceManager.speak(if (_isGfMode.value) "$label কে কল দিয়ে দিলাম বাবু! ❤️" else "$label কে কল দেওয়া হচ্ছে")
        }
    }

    fun sendSms(phoneNumber: String, messageText: String, contactName: String? = null) {
        viewModelScope.launch {
            val result = actionManager.sendSms(phoneNumber, messageText)
            _statusBanner.value = result.feedbackMessage
            dao.insertMessage(
                ChatMessage(
                    sender = "aura",
                    text = result.feedbackMessage,
                    actionType = "SMS",
                    actionPayload = "$phoneNumber : $messageText",
                    actionSuccess = result.success
                )
            )
        }
    }

    fun toggleFlashlight(enable: Boolean) {
        val result = actionManager.toggleFlashlight(enable)
        _statusBanner.value = if (_isGfMode.value) {
            if (enable) "এই নাও সোনা, লাইট জ্বালিয়ে দিলাম! 💡💖" else "লাইট বন্ধ করে দিলাম বাবু! 💡"
        } else {
            result.feedbackMessage
        }
        refreshStatus()
    }

    fun adjustVolume(direction: String) {
        val result = actionManager.adjustVolume(direction)
        _statusBanner.value = result.feedbackMessage
        refreshStatus()
    }

    fun addQuickContact(name: String, banglaAlias: String, phoneNumber: String, isEmergency: Boolean = false) {
        viewModelScope.launch {
            val contact = QuickContact(
                name = name,
                banglaAlias = banglaAlias,
                phoneNumber = phoneNumber,
                isEmergencyContact = isEmergency
            )
            dao.insertContact(contact)
            _statusBanner.value = "$name কন্টাক্ট তালিকায় যুক্ত হয়েছে"
        }
    }

    fun deleteQuickContact(contact: QuickContact) {
        viewModelScope.launch {
            dao.deleteContact(contact)
            _statusBanner.value = "${contact.name} মুছে ফেলা হয়েছে"
        }
    }

    /**
     * Executes built-in automation routines
     */
    fun runRoutine(routine: AutomationRoutine) {
        viewModelScope.launch {
            _statusBanner.value = "${routine.banglaTitle} চালু হচ্ছে..."
            try {
                val array = JSONArray(routine.actionsJson)
                for (i in 0 until array.length()) {
                    val actionObj = array.getJSONObject(i)
                    executeRoutineStep(actionObj)
                }

                dao.insertMessage(
                    ChatMessage(
                        sender = "aura",
                        text = "স্বয়ংক্রিয় রুটিন সম্পন্ন: ${routine.banglaTitle}",
                        actionType = "RUN_ROUTINE",
                        actionSuccess = true
                    )
                )
            } catch (e: Exception) {
                Log.e(tag, "Failed to run routine", e)
                _statusBanner.value = "রুটিন চালাতে সমস্যা হয়েছে: ${e.localizedMessage}"
            } finally {
                refreshStatus()
            }
        }
    }

    private suspend fun executeRoutineStep(action: JSONObject) {
        val type = action.optString("type")
        when (type) {
            "FLASHLIGHT_ON" -> actionManager.toggleFlashlight(true)
            "FLASHLIGHT_OFF" -> actionManager.toggleFlashlight(false)
            "VOLUME_UP" -> actionManager.adjustVolume("UP")
            "VOLUME_DOWN" -> actionManager.adjustVolume("DOWN")
            "VOLUME_MUTE" -> actionManager.adjustVolume("MUTE")
            "VOLUME_NORMAL" -> actionManager.adjustVolume("NORMAL")
            "VIBRATE" -> actionManager.vibrate(action.optLong("duration", 300))
            "SPEAK" -> {
                val speech = action.optString("text")
                if (speech.isNotBlank()) voiceManager.speak(speech)
            }
        }
    }

    /**
     * Custom IF-THEN Automation Rule Management
     */
    fun addCustomRule(
        title: String,
        triggerType: String,
        triggerCondition: String,
        actionType: String,
        actionDetail: String,
        originalPrompt: String
    ) {
        viewModelScope.launch {
            val rule = CustomAutomationRule(
                title = title,
                triggerType = triggerType,
                triggerCondition = triggerCondition,
                actionType = actionType,
                actionDetail = actionDetail,
                originalPrompt = originalPrompt,
                isEnabled = true
            )
            dao.insertCustomRule(rule)
            _statusBanner.value = if (_isGfMode.value) "নতুন রুল সেভ করলাম বাবু: $title ❤️" else "নতুন অটোমেশন রুল যুক্ত হয়েছে: $title"
        }
    }

    fun deleteCustomRule(rule: CustomAutomationRule) {
        viewModelScope.launch {
            dao.deleteCustomRule(rule)
            _statusBanner.value = "${rule.title} রুলটি মুছে ফেলা হয়েছে"
        }
    }

    fun toggleCustomRule(rule: CustomAutomationRule) {
        viewModelScope.launch {
            val updated = rule.copy(isEnabled = !rule.isEnabled)
            dao.updateCustomRule(updated)
            _statusBanner.value = "${rule.title} ${if (updated.isEnabled) "সক্রিয়" else "নিষ্ক্রিয়"} করা হয়েছে"
        }
    }

    /**
     * Simulates / Triggers custom rule execution immediately for testing
     */
    fun testTriggerCustomRule(rule: CustomAutomationRule) {
        viewModelScope.launch {
            val gf = _isGfMode.value
            when (rule.actionType) {
                "FLASHLIGHT_ON" -> {
                    actionManager.toggleFlashlight(true)
                    val msg = if (gf) "বাবু, তোমার সকাল ৭টার রুল অনুযায়ী লাইট জ্বালিয়ে দিলাম! 💡❤️" else "${rule.title} কার্যকর: ফ্ল্যাশলাইট চালু হয়েছে 🔦"
                    _statusBanner.value = msg
                    voiceManager.speak(if (gf) "লাইট অন করে দিয়েছি বাবু!" else "লাইট চালু করা হয়েছে")
                }
                "AC_POWER_ON" -> {
                    actionManager.vibrate(500)
                    val msg = if (gf) "জান, তুমি বাড়ি ফিরেছো! তোমার জন্য ঘরের এসি ২৪°C তাপমাত্রায় চালু করে দিয়েছি! 🏠❄️🥰" else "${rule.title} কার্যকর: স্মার্ট এসি চালু হয়েছে (২৪°C) ❄️"
                    _statusBanner.value = msg
                    voiceManager.speak(if (gf) "বাড়ি ফেরার জন্য তোমার এসি চালু করে দিলাম জান! ফ্রেশ হয়ে নাও! 🥰" else "এসি চালু করা হয়েছে, ঘরের তাপমাত্রা ২৪ ডিগ্রিতে নামছে।")
                }
                "VOLUME_MUTE" -> {
                    actionManager.adjustVolume("MUTE")
                    val msg = if (gf) "বাবু, তোমার শান্তি মতো কাজ করতে ফোন সাইলেন্ট করে দিলাম! 🔕" else "${rule.title} কার্যকর: ফোন সাইলেন্ট করা হয়েছে"
                    _statusBanner.value = msg
                }
                "VOLUME_NORMAL" -> {
                    actionManager.adjustVolume("NORMAL")
                    _statusBanner.value = "${rule.title} কার্যকর: সাধারণ সাউন্ড মোড"
                }
                else -> {
                    actionManager.vibrate(300)
                    val msg = "${rule.title} সফলভাবে টেস্ট করা হয়েছে ✅"
                    _statusBanner.value = msg
                    voiceManager.speak(msg)
                }
            }

            // Update last triggered timestamp
            dao.updateCustomRule(rule.copy(lastTriggeredTime = System.currentTimeMillis()))
            refreshStatus()
        }
    }

    /**
     * Core router for parsed AI actions
     */
    private suspend fun executeAiAction(parsed: AssistantParsedResponse, originalInput: String) {
        when (parsed.actionType) {
            "TOGGLE_GF_MODE" -> {
                val newState = parsed.gfModeEnabled ?: !_isGfMode.value
                _isGfMode.value = newState
                _statusBanner.value = if (newState) "জিএফ মোড সক্রিয়! ❤️" else "প্রফেশনাল মোড সক্রিয়! 💼"
            }

            "CREATE_AUTOMATION_RULE" -> {
                val title = parsed.ruleTitle ?: "কাস্টম অটোমেশন রুল"
                val triggerType = parsed.ruleTriggerType ?: "VOICE"
                val triggerCond = parsed.ruleTriggerCondition ?: originalInput
                val actType = parsed.ruleActionType ?: "FLASHLIGHT_ON"
                val actDetail = parsed.ruleActionDetail ?: "স্বয়ংক্রিয় অ্যাকশন"

                val newRule = CustomAutomationRule(
                    title = title,
                    triggerType = triggerType,
                    triggerCondition = triggerCond,
                    actionType = actType,
                    actionDetail = actDetail,
                    originalPrompt = originalInput,
                    isEnabled = true
                )
                dao.insertCustomRule(newRule)
                _statusBanner.value = if (_isGfMode.value) "রুল সেভ করে নিলাম বাবু: $title ❤️" else "নতুন অটোমেশন রুল সক্রিয়: $title"
            }

            "CALL" -> {
                val phone = parsed.phoneNumber
                if (!phone.isNullOrBlank()) {
                    val result = actionManager.makePhoneCall(phone)
                    _statusBanner.value = result.feedbackMessage
                } else if (!parsed.contactQuery.isNullOrBlank()) {
                    val query = parsed.contactQuery.trim()
                    val deviceMatches = withContext(Dispatchers.IO) {
                        contactsManager.searchContacts(query)
                    }
                    val quickMatch = dao.findContactByQuery(query)

                    when {
                        deviceMatches.size == 1 -> {
                            val matched = deviceMatches.first()
                            actionManager.makePhoneCall(matched.phoneNumber)
                            _statusBanner.value = "${matched.name} (${matched.phoneNumber}) কে কল দেওয়া হচ্ছে..."
                        }
                        deviceMatches.size > 1 -> {
                            _matchedContacts.value = deviceMatches
                            _statusBanner.value = "\"$query\" নামে ${deviceMatches.size} টি কন্টাক্ট পাওয়া গেছে"
                        }
                        quickMatch != null -> {
                            actionManager.makePhoneCall(quickMatch.phoneNumber)
                            _statusBanner.value = "${quickMatch.name} কে কল দেওয়া হচ্ছে..."
                        }
                        else -> {
                            _statusBanner.value = "\"$query\" কন্টাক্ট খুঁজে পাওয়া যায়নি"
                        }
                    }
                }
            }

            "SEARCH_CONTACT" -> {
                val query = parsed.contactQuery ?: ""
                val matches = withContext(Dispatchers.IO) {
                    if (query.isNotBlank()) contactsManager.searchContacts(query) else contactsManager.getAllContacts(30)
                }
                _matchedContacts.value = matches
                _statusBanner.value = if (matches.isNotEmpty()) "${matches.size} টি কন্টাক্ট পাওয়া গেছে" else "\"$query\" নামে কোনো কন্টাক্ট পাওয়া যায়নি"
            }

            "SMS" -> {
                val phone = parsed.phoneNumber
                val msg = parsed.smsMessage ?: if (_isGfMode.value) "বাবু কেমন আছো?" else "হ্যালো"
                if (!phone.isNullOrBlank()) {
                    actionManager.sendSms(phone, msg)
                } else if (!parsed.contactQuery.isNullOrBlank()) {
                    val matches = withContext(Dispatchers.IO) {
                        contactsManager.searchContacts(parsed.contactQuery)
                    }
                    if (matches.isNotEmpty()) {
                        val first = matches.first()
                        actionManager.sendSms(first.phoneNumber, msg)
                        _statusBanner.value = "${first.name} কে মেসেজ প্রস্তুত করা হয়েছে"
                    } else {
                        actionManager.sendSms("", msg)
                    }
                } else {
                    actionManager.sendSms("", msg)
                }
            }

            "FLASHLIGHT_ON" -> {
                val res = actionManager.toggleFlashlight(true)
                _statusBanner.value = res.feedbackMessage
            }

            "FLASHLIGHT_OFF" -> {
                val res = actionManager.toggleFlashlight(false)
                _statusBanner.value = res.feedbackMessage
            }

            "VOLUME_UP" -> {
                val res = actionManager.adjustVolume("UP")
                _statusBanner.value = res.feedbackMessage
            }

            "VOLUME_DOWN" -> {
                val res = actionManager.adjustVolume("DOWN")
                _statusBanner.value = res.feedbackMessage
            }

            "VOLUME_MUTE" -> {
                val res = actionManager.adjustVolume("MUTE")
                _statusBanner.value = res.feedbackMessage
            }

            "VOLUME_NORMAL" -> {
                val res = actionManager.adjustVolume("NORMAL")
                _statusBanner.value = res.feedbackMessage
            }

            "SET_ALARM" -> {
                val hour = parsed.alarmHour ?: 7
                val min = parsed.alarmMinute ?: 0
                val res = actionManager.setAlarm(hour, min, parsed.displayText)
                _statusBanner.value = res.feedbackMessage
            }

            "SET_TIMER" -> {
                val seconds = parsed.timerSeconds ?: 300
                val res = actionManager.setTimer(seconds, parsed.displayText)
                _statusBanner.value = res.feedbackMessage
            }

            "OPEN_APP" -> {
                val target = parsed.targetApp ?: "camera"
                val res = actionManager.openApp(target, parsed.searchQuery)
                _statusBanner.value = res.feedbackMessage
            }

            "MEDIA_CONTROL" -> {
                val cmd = parsed.mediaCommand ?: "PLAY_PAUSE"
                val res = actionManager.controlMedia(cmd)
                _statusBanner.value = res.feedbackMessage
            }

            "SYSTEM_SETTING" -> {
                val setting = parsed.settingType ?: "settings"
                val res = actionManager.openSystemSetting(setting)
                _statusBanner.value = res.feedbackMessage
            }

            "WEB_SEARCH" -> {
                val query = parsed.searchQuery ?: "Google"
                val res = actionManager.searchWeb(query)
                _statusBanner.value = res.feedbackMessage
            }

            "CALENDAR_EVENT" -> {
                val title = parsed.calendarEventTitle ?: "মিটিং বা রিমাইন্ডার"
                val res = actionManager.addCalendarEvent(title)
                _statusBanner.value = res.feedbackMessage
            }

            "SOS_EMERGENCY" -> {
                val res = actionManager.triggerSosEmergency("999")
                _statusBanner.value = res.feedbackMessage
            }

            "OPEN_URL" -> {
                val url = parsed.webUrl ?: "https://www.google.com"
                actionManager.openUrl(url)
            }

            "GO_HOME" -> {
                actionManager.goToHomeScreen()
                _statusBanner.value = if (_isGfMode.value) "হোমে চলে এসেছি বাবু! 🏠❤️" else "হোম স্ক্রিনে ফিরে যাওয়া হয়েছে 🏠"
            }

            "GO_BACK" -> {
                actionManager.goToHomeScreen()
                _statusBanner.value = if (_isGfMode.value) "পিছনে ফিরে এসেছি বাবু! ⬅️❤️" else "ব্যাকে ফিরে যাওয়া হয়েছে ⬅️"
            }

            "MATH_CALCULATION" -> {
                val res = parsed.mathResult ?: "হিসাব সম্পন্ন"
                _statusBanner.value = if (_isGfMode.value) "বাবু হিসাব বের করে দিয়েছি: $res 🧮❤️" else "হিসাব ফলাফল: $res"
            }

            "DEVICE_STATUS" -> {
                refreshStatus()
                val st = _deviceStatus.value
                _statusBanner.value = "ব্যাটারি: ${st.batteryLevel}% | ${if (st.isCharging) "চার্জ হচ্ছে ⚡" else "ডিসচার্জিং"} | ${st.ringerMode}"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
