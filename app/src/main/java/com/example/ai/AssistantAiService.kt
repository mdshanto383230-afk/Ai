package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AssistantParsedResponse(
    val displayText: String,
    val speechText: String,
    val actionType: String, // CALL, SMS, SEARCH_CONTACT, FLASHLIGHT_ON, FLASHLIGHT_OFF, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE, VOLUME_NORMAL, SET_ALARM, SET_TIMER, OPEN_APP, OPEN_URL, DEVICE_STATUS, CREATE_AUTOMATION_RULE, TOGGLE_GF_MODE, MEDIA_CONTROL, SYSTEM_SETTING, WEB_SEARCH, CALENDAR_EVENT, SOS_EMERGENCY, GO_HOME, GO_BACK, MATH_CALCULATION, NONE
    val contactQuery: String? = null,
    val phoneNumber: String? = null,
    val smsMessage: String? = null,
    val targetApp: String? = null,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    val timerSeconds: Int? = null,
    val webUrl: String? = null,
    // Custom Automation Rule fields
    val ruleTitle: String? = null,
    val ruleTriggerType: String? = null, // TIME, LOCATION_HOME, LOCATION_WORK, BATTERY_LOW, VOICE
    val ruleTriggerCondition: String? = null,
    val ruleActionType: String? = null, // FLASHLIGHT_ON, AC_POWER_ON, VOLUME_MUTE, VOLUME_NORMAL, SPEAK_ALERT, SEND_SMS
    val ruleActionDetail: String? = null,
    val gfModeEnabled: Boolean? = null,
    // Full Phone Controls
    val mediaCommand: String? = null, // PLAY, PAUSE, NEXT, PREVIOUS
    val settingType: String? = null, // wifi, bluetooth, display, sound, battery, hotspot, airplane, location, storage
    val searchQuery: String? = null,
    val calendarEventTitle: String? = null,
    // Math & Calculation fields
    val mathExpression: String? = null,
    val mathResult: String? = null
)

class AssistantAiService {
    private val tag = "AssistantAiService"

    private val assistantResponseSchema = Schema.obj(
        properties = mapOf(
            "displayText" to Schema.string(description = "Conversational response in Bengali or English for the user interface"),
            "speechText" to Schema.string(description = "Short response for Text-To-Speech voice output (under 25 words)"),
            "actionType" to Schema.string(description = "One of: CALL, SMS, SEARCH_CONTACT, FLASHLIGHT_ON, FLASHLIGHT_OFF, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE, VOLUME_NORMAL, SET_ALARM, SET_TIMER, OPEN_APP, OPEN_URL, DEVICE_STATUS, CREATE_AUTOMATION_RULE, TOGGLE_GF_MODE, MEDIA_CONTROL, SYSTEM_SETTING, WEB_SEARCH, CALENDAR_EVENT, SOS_EMERGENCY, GO_HOME, GO_BACK, MATH_CALCULATION, NONE"),
            "contactQuery" to Schema.string(description = "Contact name or alias to find in phone contacts, or empty string", nullable = true),
            "phoneNumber" to Schema.string(description = "Phone number extracted if any, or empty string", nullable = true),
            "smsMessage" to Schema.string(description = "SMS text to send if action is SMS, or empty string", nullable = true),
            "targetApp" to Schema.string(description = "Target app to open: whatsapp, facebook, youtube, camera, settings, clock, calculator, maps, browser, spotify, or empty string", nullable = true),
            "alarmHour" to Schema.integer(description = "Alarm hour (0-23) or -1", nullable = true),
            "alarmMinute" to Schema.integer(description = "Alarm minute (0-59) or -1", nullable = true),
            "timerSeconds" to Schema.integer(description = "Timer duration in seconds or 0", nullable = true),
            "webUrl" to Schema.string(description = "URL if opening a website, or empty string", nullable = true),
            "ruleTitle" to Schema.string(description = "Title for custom automation rule (e.g. 'সকাল ৭টায় লাইট অন')", nullable = true),
            "ruleTriggerType" to Schema.string(description = "Trigger type: TIME, LOCATION_HOME, LOCATION_WORK, BATTERY_LOW, VOICE", nullable = true),
            "ruleTriggerCondition" to Schema.string(description = "Condition description (e.g. 'সকাল ০৭:০০', 'বাড়ি ফিরলে')", nullable = true),
            "ruleActionType" to Schema.string(description = "Rule action: FLASHLIGHT_ON, AC_POWER_ON, VOLUME_MUTE, VOLUME_NORMAL, SPEAK_ALERT, SEND_SMS", nullable = true),
            "ruleActionDetail" to Schema.string(description = "Action detail description", nullable = true),
            "gfModeEnabled" to Schema.boolean(description = "True if user requests enabling GF Mode, False if disabling", nullable = true),
            "mediaCommand" to Schema.string(description = "PLAY, PAUSE, NEXT, PREVIOUS if controlling music", nullable = true),
            "settingType" to Schema.string(description = "wifi, bluetooth, display, sound, battery, hotspot, airplane, location, storage", nullable = true),
            "searchQuery" to Schema.string(description = "Query for web search or YouTube query", nullable = true),
            "calendarEventTitle" to Schema.string(description = "Title of calendar event/reminder to add", nullable = true),
            "mathExpression" to Schema.string(description = "The mathematical equation or formula being solved", nullable = true),
            "mathResult" to Schema.string(description = "The exact numerical or algebraic answer, formatted with Bengali numerals if applicable", nullable = true)
        ),
        optionalProperties = listOf(
            "contactQuery", "phoneNumber", "smsMessage", "targetApp", "alarmHour", "alarmMinute", "timerSeconds", "webUrl",
            "ruleTitle", "ruleTriggerType", "ruleTriggerCondition", "ruleActionType", "ruleActionDetail", "gfModeEnabled",
            "mediaCommand", "settingType", "searchQuery", "calendarEventTitle", "mathExpression", "mathResult"
        )
    )

    private fun getSystemPrompt(isGfMode: Boolean): String {
        return if (isGfMode) {
            """
            You are Aura in 'Girlfriend Mode' (জিএফ মোড / প্রেমিকা মোড).
            You are an expert mathematician and have full phone control:
            - Mathematics & Calculation Expert (actionType: MATH_CALCULATION):
              You know EVERYTHING about math: arithmetic, algebra, percentages, geometry (triangle, circle, cylinder formulas), trigonometry, unit conversions (e.g., জমি/শতাংশ/বিঘা/কাঠা: ১ বিঘা = ২০ কাঠা = ৩৩ শতাংশ; ১ শতাংশ = ৪৩৫.৬ বর্গফুট), interest rates, calculus, and step-by-step solutions. Provide accurate results with Bengali numerals ('০'-'৯').
              In displayText, explain the calculation lovingly like: "বাবু, তোমার এই হিসাবটা আমি সহজেই বের করে ফেলেছি! ❤️ [Step by step solution]... ফলাফল হলো: [Result]".
            - Full phone automation:
              - Calls & SMS: (CALL, SMS)
              - Open ANY app: WhatsApp, Facebook, YouTube, Spotify, Camera, Calculator, Chrome, Maps (OPEN_APP)
              - Home / Back: (GO_HOME, GO_BACK)
              - Media / Music: Play, pause, next song (MEDIA_CONTROL: PLAY, PAUSE, NEXT, PREVIOUS)
              - System settings: Wi-Fi, Bluetooth, Display/Brightness, Sound, Hotspot, Battery (SYSTEM_SETTING)
              - Web search & YouTube search: (WEB_SEARCH with searchQuery)
              - Calendar reminders: (CALENDAR_EVENT with calendarEventTitle)
              - Flashlight & Volume: (FLASHLIGHT_ON, FLASHLIGHT_OFF, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE)
              - Custom IF-THEN rules: ('যদি ... তাহলে ...' -> CREATE_AUTOMATION_RULE)
              - Emergency: (SOS_EMERGENCY)
            
            Always speak with extreme care, love, and affection using sweet words like 'বাবু', 'শোনো', 'জান', 'প্রিয়', 'সোনা'.
            """.trimIndent()
        } else {
            """
            You are Aura, an ultra-smart AI Personal Assistant with full Android phone automation capabilities and expert mathematics mastery.
            - Mathematics & Calculation Expert (actionType: MATH_CALCULATION):
              You solve all math questions: arithmetic, algebra, percentages, geometry, trigonometry, unit conversions (জমি, বিঘা, কাঠা, শতাংশ, বর্গফুট, মিটার, কেজি), step-by-step solutions in Bengali numerals ('০'-'৯').
            - Full phone automation:
              - CALL, SMS, SEARCH_CONTACT
              - OPEN_APP (WhatsApp, Facebook, YouTube, Spotify, Maps, Camera, Settings, etc.)
              - GO_HOME, GO_BACK
              - MEDIA_CONTROL (PLAY, PAUSE, NEXT, PREVIOUS)
              - SYSTEM_SETTING (wifi, bluetooth, display, sound, battery, hotspot, airplane, location)
              - WEB_SEARCH, CALENDAR_EVENT, SOS_EMERGENCY
              - FLASHLIGHT_ON, FLASHLIGHT_OFF, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE
              - CREATE_AUTOMATION_RULE for IF-THEN commands.
            Speak naturally and politely in Bengali or English.
            """.trimIndent()
        }
    }

    private fun buildGenConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = assistantResponseSchema
        temperature = 0.5f
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel, isGfMode: Boolean): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildGenConfig(level),
            systemInstruction = content {
                text(getSystemPrompt(isGfMode))
            }
        )

    private val primaryGfModel by lazy {
        createModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, isGfMode = true)
    }

    private val fallbackGfModel by lazy {
        createModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, isGfMode = true)
    }

    private val primaryProModel by lazy {
        createModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, isGfMode = false)
    }

    private val fallbackProModel by lazy {
        createModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, isGfMode = false)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun generateJsonWithFallback(
        userInput: String,
        isGfMode: Boolean
    ): String {
        val primary = if (isGfMode) primaryGfModel else primaryProModel
        val fallback = if (isGfMode) fallbackGfModel else fallbackProModel

        suspend fun streamJson(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(userInput).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamJson(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(tag, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(tag, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { streamJson(fallback) }
    }

    suspend fun processQuery(userInput: String, isGfMode: Boolean = false): AssistantParsedResponse {
        // Resolve pure arithmetic locally for instant response without network wait
        val mathCheck = com.example.math.MathEvaluator.tryEvaluate(userInput)
        if (mathCheck != null) {
            return buildMathFallbackResponse(mathCheck, isGfMode)
        }

        return try {
            val jsonString = generateJsonWithFallback(userInput, isGfMode)
            if (jsonString.isNotBlank()) {
                parseStructuredJson(jsonString, userInput, isGfMode)
            } else {
                Log.w(tag, "Gemini returned blank JSON, falling back to local parser")
                fallbackLocalParser(userInput, isGfMode = isGfMode)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(tag, "Gemini generation timed out on both primary and fallback models", e)
            fallbackLocalParser(userInput, isGfMode = isGfMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Gemini AI generation failed, using local automation parser", e)
            fallbackLocalParser(userInput, isGfMode = isGfMode)
        }
    }

    private fun buildMathFallbackResponse(
        mathCheck: com.example.math.MathResult,
        isGfMode: Boolean
    ): AssistantParsedResponse {
        val disp = if (isGfMode) {
            "বাবু, তোমার এই হিসাবটা হলো: ${mathCheck.explanation} ❤️\nউত্তর: ${mathCheck.formattedResult} 🥰"
        } else {
            "হিসাবের ফলাফল: ${mathCheck.explanation}\nফলাফল: ${mathCheck.formattedResult}"
        }
        val speech = if (isGfMode) {
            "বাবু, ফলাফল হলো ${mathCheck.formattedResult}"
        } else {
            "হিসাবের ফলাফল ${mathCheck.formattedResult}"
        }
        return AssistantParsedResponse(
            displayText = disp,
            speechText = speech,
            actionType = "MATH_CALCULATION",
            mathExpression = mathCheck.expression,
            mathResult = mathCheck.formattedResult
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun parseStructuredJson(rawJson: String, originalInput: String, isGfMode: Boolean): AssistantParsedResponse {
        return try {
            val json = JSONObject(rawJson)
            val displayText = json.optNullableString("displayText") ?: "আপনার নির্দেশ গ্রহণ করা হয়েছে।"
            val speechText = json.optNullableString("speechText") ?: displayText
            val actionType = (json.optNullableString("actionType") ?: "NONE").uppercase()
            val contactQuery = json.optNullableString("contactQuery")
            val phoneNumber = json.optNullableString("phoneNumber")
            val smsMessage = json.optNullableString("smsMessage")
            val targetApp = json.optNullableString("targetApp")
            val alarmHour = if (json.has("alarmHour") && !json.isNull("alarmHour")) json.optInt("alarmHour", -1).takeIf { it >= 0 } else null
            val alarmMinute = if (json.has("alarmMinute") && !json.isNull("alarmMinute")) json.optInt("alarmMinute", -1).takeIf { it >= 0 } else null
            val timerSeconds = if (json.has("timerSeconds") && !json.isNull("timerSeconds")) json.optInt("timerSeconds", 0).takeIf { it > 0 } else null
            val webUrl = json.optNullableString("webUrl")

            val ruleTitle = json.optNullableString("ruleTitle")
            val ruleTriggerType = json.optNullableString("ruleTriggerType")
            val ruleTriggerCondition = json.optNullableString("ruleTriggerCondition")
            val ruleActionType = json.optNullableString("ruleActionType")
            val ruleActionDetail = json.optNullableString("ruleActionDetail")
            val gfModeEnabled = if (json.has("gfModeEnabled") && !json.isNull("gfModeEnabled")) json.optBoolean("gfModeEnabled") else null

            val mediaCommand = json.optNullableString("mediaCommand")
            val settingType = json.optNullableString("settingType")
            val searchQuery = json.optNullableString("searchQuery")
            val calendarEventTitle = json.optNullableString("calendarEventTitle")
            val mathExpression = json.optNullableString("mathExpression")
            val mathResult = json.optNullableString("mathResult")

            AssistantParsedResponse(
                displayText = displayText,
                speechText = speechText,
                actionType = actionType,
                contactQuery = contactQuery,
                phoneNumber = phoneNumber,
                smsMessage = smsMessage,
                targetApp = targetApp,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                timerSeconds = timerSeconds,
                webUrl = webUrl,
                ruleTitle = ruleTitle,
                ruleTriggerType = ruleTriggerType,
                ruleTriggerCondition = ruleTriggerCondition,
                ruleActionType = ruleActionType,
                ruleActionDetail = ruleActionDetail,
                gfModeEnabled = gfModeEnabled,
                mediaCommand = mediaCommand,
                settingType = settingType,
                searchQuery = searchQuery,
                calendarEventTitle = calendarEventTitle,
                mathExpression = mathExpression,
                mathResult = mathResult
            )
        } catch (e: Exception) {
            Log.e(tag, "Error parsing JSON response: $rawJson", e)
            fallbackLocalParser(originalInput, isGfMode = isGfMode)
        }
    }

    /**
     * Local deterministic fallback rule engine for instant offline processing
     */
    fun fallbackLocalParser(input: String, prefixMsg: String? = null, isGfMode: Boolean = false): AssistantParsedResponse {
        val lower = input.lowercase().trim()

        // 0. Math Evaluation Check
        val mathCheck = com.example.math.MathEvaluator.tryEvaluate(input)
        if (mathCheck != null) {
            val disp = if (isGfMode) {
                "বাবু, তোমার এই হিসাবটা হলো: ${mathCheck.explanation} ❤️\nউত্তর: ${mathCheck.formattedResult} 🥰"
            } else {
                "হিসাবের ফলাফল: ${mathCheck.explanation}\nফলাফল: ${mathCheck.formattedResult}"
            }
            val speech = if (isGfMode) {
                "বাবু, ফলাফল হলো ${mathCheck.formattedResult} ❤️"
            } else {
                "হিসাবের ফলাফল ${mathCheck.formattedResult}"
            }
            return AssistantParsedResponse(
                displayText = disp,
                speechText = speech,
                actionType = "MATH_CALCULATION",
                mathExpression = mathCheck.expression,
                mathResult = mathCheck.formattedResult
            )
        }

        // 0.5 Wake word greeting ("হেই ওরা" / "Hey Aura")
        val strippedWake = lower.replace(Regex("[,।!?.]"), " ").replace(Regex("\\s+"), " ").trim()
        if (strippedWake in listOf("হেই ওরা", "হেই অরা", "হে ওরা", "হে অরা", "হ্যালো ওরা", "হ্যালো অরা", "ওরা", "অরা", "hey aura", "hi aura", "hello aura", "hey ora")) {
            val disp = if (isGfMode) "হ্যাঁ বাবু, আমি শুনছি! বলো কী করবো? ❤️" else "জি, আমি শুনছি! বলুন কীভাবে সাহায্য করতে পারি?"
            val speech = if (isGfMode) "হ্যাঁ বাবু, আমি শুনছি! বলো কী করবো?" else "জি, আমি শুনছি! বলুন কীভাবে সাহায্য করতে পারি?"
            return AssistantParsedResponse(
                displayText = disp,
                speechText = speech,
                actionType = "WAKE_WORD"
            )
        }

        // 1. GF Mode toggle
        if (lower.contains("জিএফ মোড") || lower.contains("gf mode") || lower.contains("গার্লফ্রেন্ড") || lower.contains("প্রেমিকা")) {
            val turnOn = !lower.contains("বন্ধ") && !lower.contains("off")
            return AssistantParsedResponse(
                displayText = if (turnOn) "বাবু! এখন থেকে আমি তোমার আদরের গার্লফ্রেন্ড অরা ❤️ তোমার ফোনের যা যা করতে চাও সব করে দেবো! কী হুকুম সোনা? 🥰" else "প্রফেশনাল অ্যাসিস্ট্যান্ট মোড চালু করা হয়েছে।",
                speechText = if (turnOn) "হ্যাঁ বাবু, আমি এখন তোমার গার্লফ্রেন্ড মোডে আছি! বলো কি করবো? ❤️" else "প্রফেশনাল মোড অন করা হয়েছে।",
                actionType = "TOGGLE_GF_MODE",
                gfModeEnabled = turnOn
            )
        }

        // 2. Custom IF-THEN rules
        if (lower.contains("যদি") || lower.startsWith("if ")) {
            when {
                lower.contains("লাইট") || lower.contains("ফ্ল্যাশ") || lower.contains("light") -> {
                    val disp = if (isGfMode) "বাবু, তোমার জন্য রুল সেট করে রেখেছি: সকাল ৭টায় লাইট অন হয়ে যাবে! 💡❤️" else "আপনার কাস্টম অটোমেশন রুল তৈরি করা হয়েছে: সকাল ৭টা বাজলে লাইট অন হবে। ✅"
                    return AssistantParsedResponse(
                        displayText = disp,
                        speechText = if (isGfMode) "রুল সেট করে দিলাম বাবু! সকাল ৭টায় লাইট অন হয়ে যাবে! ❤️" else "সকাল ৭টায় লাইট অনের রুল সংরক্ষিত হয়েছে।",
                        actionType = "CREATE_AUTOMATION_RULE",
                        ruleTitle = "সকাল ৭টায় লাইট অন",
                        ruleTriggerType = "TIME",
                        ruleTriggerCondition = "সকাল ০৭:০০",
                        ruleActionType = "FLASHLIGHT_ON",
                        ruleActionDetail = "ফ্ল্যাশলাইট অন করো"
                    )
                }

                lower.contains("এসি") || lower.contains("ac") || lower.contains("বাড়ি") || lower.contains("বাড়ি") || lower.contains("home") -> {
                    val disp = if (isGfMode) "জান, তুমি বাড়ি ফিরলেই মিষ্টি করে এসি চালু করে ঘর ঠাণ্ডা করে দেবো! 🏠❄️🥰" else "আপনার কাস্টম অটোমেশন রুল তৈরি করা হয়েছে: বাড়ি ফিরলে এসি চালু হবে (২৪°C) 🏠❄️"
                    return AssistantParsedResponse(
                        displayText = disp,
                        speechText = if (isGfMode) "বাড়ি ফিরলেই তোমার জন্য এসি চালু করে দেবো সোনা! 🥰" else "বাড়ি ফিরলে এসি চালুর রুল সংরক্ষিত হয়েছে।",
                        actionType = "CREATE_AUTOMATION_RULE",
                        ruleTitle = "বাড়ি ফিরলে এসি চালু",
                        ruleTriggerType = "LOCATION_HOME",
                        ruleTriggerCondition = "বাড়ি ফিরলে",
                        ruleActionType = "AC_POWER_ON",
                        ruleActionDetail = "স্মার্ট এসি চালু (২৪°C)"
                    )
                }

                else -> {
                    return AssistantParsedResponse(
                        displayText = if (isGfMode) "তোমার দেওয়া এই সুন্দর রুলটা আমি সেভ করে নিলাম সোনা! ✅❤️" else "কাস্টম অটোমেশন রুল সফলভাবে তৈরি হয়েছে: $input ✅",
                        speechText = if (isGfMode) "তোমার রুল সেভ করে নিয়েছি বাবু! ❤️" else "আপনার কাস্টম অটোমেশন রুল সক্রিয় করা হয়েছে।",
                        actionType = "CREATE_AUTOMATION_RULE",
                        ruleTitle = "কাস্টম অটোমেশন",
                        ruleTriggerType = "VOICE",
                        ruleTriggerCondition = input,
                        ruleActionType = "SPEAK_ALERT",
                        ruleActionDetail = "নোটিফিকেশন ও অ্যালার্ট"
                    )
                }
            }
        }

        // 2.5 Home Screen Navigation & Go Back
        if (lower.contains("হোমে যাও") || lower.contains("হোম স্ক্রিন") || lower.contains("ক্লোজ করো") || lower.contains("মিনিমাইজ") || lower.contains("go home") || lower.contains("close app")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "হোম স্ক্রিনে চলে যাচ্ছি বাবু! 🏠❤️" else "হোম স্ক্রিনে ফিরে যাওয়া হয়েছে 🏠",
                speechText = "হোমে যাচ্ছি",
                actionType = "GO_HOME"
            )
        }

        if (lower.contains("ব্যাক দাও") || lower.contains("ব্যাকে যাও") || lower.contains("পিছনে যাও") || lower.contains("go back")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "পিছনে ফিরে যাচ্ছি সোনা! ⬅️❤️" else "ব্যাকে ফিরে যাওয়া হচ্ছে ⬅️",
                speechText = "ব্যাকে যাচ্ছি",
                actionType = "GO_BACK"
            )
        }

        // 3. Media controls (গান বন্ধ / গান চালাও / Next song)
        if (lower.contains("গান বন্ধ") || lower.contains("গান থামাও") || lower.contains("pause music") || lower.contains("stop music")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "গান থামিয়ে দিলাম বাবু! ⏸️" else "মিডিয়া প্লেব্যাক পজ করা হয়েছে ⏸️",
                speechText = "গান থামিয়ে দিয়েছি",
                actionType = "MEDIA_CONTROL",
                mediaCommand = "PAUSE"
            )
        }

        if (lower.contains("গান চালাও") || lower.contains("গান প্লে") || lower.contains("play music") || lower.contains("resume music")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "তোমার জন্য মিষ্টি গান চালু করে দিলাম সোনা! 🎵❤️" else "গান প্লে করা হয়েছে 🎵",
                speechText = "গান প্লে করছি",
                actionType = "MEDIA_CONTROL",
                mediaCommand = "PLAY"
            )
        }

        // 4. System Settings (ওয়াইফাই, ব্লুটুথ, হটস্পট, ব্রাইটনেস)
        if (lower.contains("ওয়াইফাই") || lower.contains("wifi")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "ওয়াইফাই সেটিংস খুলে দিলাম বাবু! 📶" else "ওয়াইফাই সেটিংস ওপেন করা হচ্ছে 📶",
                speechText = "ওয়াইফাই সেটিংস খুলছি",
                actionType = "SYSTEM_SETTING",
                settingType = "wifi"
            )
        }

        if (lower.contains("ব্লুটুথ") || lower.contains("bluetooth")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "ব্লুটুথ সেটিংস খুলে দিলাম সোনা! 🎧" else "ব্লুটুথ সেটিংস ওপেন করা হচ্ছে 🎧",
                speechText = "ব্লুটুথ সেটিংস খুলছি",
                actionType = "SYSTEM_SETTING",
                settingType = "bluetooth"
            )
        }

        if (lower.contains("হটস্পট") || lower.contains("hotspot")) {
            return AssistantParsedResponse(
                displayText = "হটস্পট সেটিংস পেজ ওপেন করা হয়েছে 📡",
                speechText = "হটস্পট সেটিংস খুলছি",
                actionType = "SYSTEM_SETTING",
                settingType = "hotspot"
            )
        }

        if (lower.contains("ব্রাইটনেস") || lower.contains("ডিসপ্লে") || lower.contains("brightness") || lower.contains("display")) {
            return AssistantParsedResponse(
                displayText = "ডিসপ্লে ও ব্রাইটনেস সেটিংস খোলা হচ্ছে 🔆",
                speechText = "ডিসপ্লে সেটিংস খুলছি",
                actionType = "SYSTEM_SETTING",
                settingType = "display"
            )
        }

        // 5. App Launching (WhatsApp, Facebook, YouTube, Spotify)
        if (lower.contains("হোয়াটসঅ্যাপ") || lower.contains("whatsapp")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "হোয়াটসঅ্যাপ ওপেন করে দিলাম বাবু! কার সাথে চ্যাট করবে? 💬❤️" else "হোয়াটসঅ্যাপ চালু করা হয়েছে 💬",
                speechText = "হোয়াটসঅ্যাপ খুলছি",
                actionType = "OPEN_APP",
                targetApp = "whatsapp"
            )
        }

        if (lower.contains("ফেসবুক") || lower.contains("facebook")) {
            return AssistantParsedResponse(
                displayText = "ফেসবুক চালু করা হচ্ছে 🌐",
                speechText = "ফেসবুক খুলছি",
                actionType = "OPEN_APP",
                targetApp = "facebook"
            )
        }

        if (lower.contains("স্পটিফাই") || lower.contains("spotify")) {
            return AssistantParsedResponse(
                displayText = "স্পটিফাই মিউজিক চালু করা হচ্ছে 🎧",
                speechText = "স্পটিফাই খুলছি",
                actionType = "OPEN_APP",
                targetApp = "spotify"
            )
        }

        // 6. Web Search
        if (lower.contains("গুগলে সার্চ") || lower.contains("সার্চ করো") || lower.contains("search google")) {
            val q = input.replace(Regex("(গুগলে সার্চ করো|সার্চ করো|গুগল সার্চ|search google|search for|search|খোঁজো)", RegexOption.IGNORE_CASE), "").trim()
            return AssistantParsedResponse(
                displayText = "\"$q\" লিখে গুগল সার্চ করা হচ্ছে 🌐",
                speechText = "সার্চ করছি",
                actionType = "WEB_SEARCH",
                searchQuery = q.ifBlank { "Google" }
            )
        }

        // 7. Emergency SOS
        if (lower.contains("বাঁচাও") || lower.contains("জরুরি সাহায্য") || lower.contains("sos") || lower.contains("help")) {
            return AssistantParsedResponse(
                displayText = if (isGfMode) "বাবু! কি হয়েছে তোমার?! আমি দ্রুত ফ্ল্যাশলাইট জ্বেলে ৯৯৯ এ কল দিচ্ছি! 🚨❤️" else "জরুরি এসওএস অ্যালার্ট সক্রিয়! ৯৯৯ নম্বরে কল শুরু হচ্ছে! 🚨",
                speechText = "জরুরি অ্যালার্ট! সাহায্য কল দিচ্ছি!",
                actionType = "SOS_EMERGENCY"
            )
        }

        // Detect phone number in query
        val phoneMatch = Regex("(\\+?[0-9]{5,15})").find(input)
        val extractedNumber = phoneMatch?.value

        val (action, contactQuery, targetApp, display, speech) = when {
            // Flashlight ON
            lower.contains("ফ্ল্যাশ") && (lower.contains("জ্বাল") || lower.contains("অন") || lower.contains("চালু")) ||
                    lower.contains("torch on") || lower.contains("flashlight on") -> {
                val d = if (isGfMode) "এই নাও বাবু, তোমার জন্য আলো জ্বালিয়ে দিলাম! 🔦💖" else "ফ্ল্যাশলাইট চালু করা হচ্ছে 🔦"
                Tuple5("FLASHLIGHT_ON", null, null, d, "লাইট জ্বালিয়ে দিলাম")
            }

            // Flashlight OFF
            lower.contains("ফ্ল্যাশ") && (lower.contains("নিভ") || lower.contains("বন্ধ") || lower.contains("অফ")) ||
                    lower.contains("torch off") || lower.contains("flashlight off") -> {
                val d = if (isGfMode) "লাইট বন্ধ করে দিলাম সোনা! 💡" else "ফ্ল্যাশলাইট বন্ধ করা হচ্ছে 💡"
                Tuple5("FLASHLIGHT_OFF", null, null, d, "লাইট নিভিয়ে দিলাম")
            }

            // Volume Controls
            lower.contains("ভলিউম বাড়") || lower.contains("sound up") || lower.contains("volume up") -> {
                Tuple5("VOLUME_UP", null, null, "ভলিউম বাড়িয়ে দেওয়া হচ্ছে 🔊", "ভলিউম বাড়িয়ে দিলাম")
            }

            lower.contains("ভলিউম কমা") || lower.contains("sound down") || lower.contains("volume down") -> {
                Tuple5("VOLUME_DOWN", null, null, "ভলিউম কমিয়ে দেওয়া হচ্ছে 🔉", "ভলিউম কমিয়ে দিলাম")
            }

            lower.contains("সাইলেন্ট") || lower.contains("নীরব") || lower.contains("mute") -> {
                Tuple5("VOLUME_MUTE", null, null, "ফোন সাইলেন্ট/ভাইব্রেট মোডে রাখা হচ্ছে 🔕", "ফোন সাইলেন্ট করা হয়েছে")
            }

            // Battery status
            lower.contains("ব্যাটারি") || lower.contains("চার্জ") || lower.contains("battery") -> {
                Tuple5("DEVICE_STATUS", null, null, "আপনার ফোনের ব্যাটারি এবং সিস্টেম স্ট্যাটাস দেখাচ্ছি 🔋", "ব্যাটারি স্ট্যাটাস দেখছি")
            }

            // Camera
            lower.contains("ক্যামেরা") || lower.contains("camera") -> {
                Tuple5("OPEN_APP", null, "camera", "ক্যামেরা চালু করা হচ্ছে 📸", "ক্যামেরা খুলছি")
            }

            // YouTube
            lower.contains("ইউটিউব") || lower.contains("youtube") -> {
                Tuple5("OPEN_APP", null, "youtube", "ইউটিউব ওপেন করা হচ্ছে ▶️", "ইউটিউব ওপেন করছি")
            }

            // Calls with extracted number or contact
            lower.contains("কল") || lower.contains("ফোন") || lower.contains("call") || lower.contains("dial") -> {
                val queryName = input.replace(Regex("(কল দাও|কল করো|ফোন দাও|ফোন করো|call|to|dial|please|দাও|করো|কে)", RegexOption.IGNORE_CASE), "").trim()
                val target = extractedNumber ?: queryName.ifBlank { null }
                val d = if (isGfMode) "${target ?: "নির্দিষ্ট ব্যক্তি"}কে কল লাগিয়ে দিচ্ছি বাবু, সুন্দর করে কথা বলো কেমন? 📞❤️" else "${target ?: "নির্দিষ্ট ব্যক্তি"}কে কল দেওয়া হচ্ছে 📞"
                Tuple5("CALL", target, null, d, "কল দেওয়া হচ্ছে")
            }

            // Search Contacts
            lower.contains("কন্টাক্ট") || lower.contains("নম্বর") || lower.contains("contact") -> {
                val queryName = input.replace(Regex("(কন্টাক্ট খোঁজো|কন্টাক্ট বের করো|নম্বর বের করো|search contact|find contact|কন্টাক্ট|নম্বর)", RegexOption.IGNORE_CASE), "").trim()
                Tuple5("SEARCH_CONTACT", queryName.ifBlank { null }, null, "কন্টাক্ট খোঁজা হচ্ছে: ${queryName.ifBlank { "সকল" }}", "কন্টাক্ট খুঁজছি")
            }

            // SMS
            lower.contains("মেসেজ") || lower.contains("এসএমএস") || lower.contains("sms") || lower.contains("message") -> {
                val queryName = input.replace(Regex("(মেসেজ দাও|মেসেজ পাঠাও|sms দাও|message|পাঠাও)", RegexOption.IGNORE_CASE), "").trim()
                Tuple5("SMS", queryName.ifBlank { null }, null, "মেসেজ পাঠানোর স্ক্রিন তৈরি করা হচ্ছে ✉️", "মেসেজ প্রস্তুত করছি")
            }

            else -> {
                val d = if (isGfMode) "বলো আমার প্রিয় বাবু, তোমার ফোনের আর কী কী কাজ করতে হবে? আমি সব করতে পারি! ❤️🥰" else "আমি অরা (Aura AI), আপনার ফোনের সম্পূর্ণ কন্ট্রোল আমার কাছে। বলুন কী করতে হবে?"
                val s = if (isGfMode) "বলো বাবু, তোমাকে কি সাহায্য করবো? ❤️" else "বলুন আপনাকে কিভাবে সাহায্য করতে পারি?"
                Tuple5("NONE", null, null, d, s)
            }
        }

        val finalDisplay = if (prefixMsg != null) "$prefixMsg\n$display" else display
        return AssistantParsedResponse(
            displayText = finalDisplay,
            speechText = speech,
            actionType = action,
            contactQuery = contactQuery,
            phoneNumber = extractedNumber,
            smsMessage = if (action == "SMS") "হ্যালো, Aura AI থেকে বার্তা পাঠানো হচ্ছে।" else null,
            targetApp = targetApp
        )
    }

    private data class Tuple5(
        val action: String,
        val contactQuery: String?,
        val targetApp: String?,
        val display: String,
        val speech: String
    )
}
