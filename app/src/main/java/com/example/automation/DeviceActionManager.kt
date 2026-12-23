package com.example.automation

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat

enum class ActionType {
    CALL,
    SMS,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    VOLUME_NORMAL,
    SET_ALARM,
    SET_TIMER,
    OPEN_APP,
    OPEN_URL,
    DEVICE_STATUS,
    SPEAK,
    VIBRATE,
    MEDIA_CONTROL,
    SYSTEM_SETTING,
    WEB_SEARCH,
    SOS_EMERGENCY,
    GO_HOME,
    GO_BACK,
    NONE
}

data class InstalledAppInfo(
    val name: String,
    val packageName: String
)

data class ExecutionResult(
    val success: Boolean,
    val feedbackMessage: String,
    val details: String? = null
)

data class DeviceStatusInfo(
    val batteryLevel: Int,
    val isCharging: Boolean,
    val ringerMode: String,
    val isFlashlightOn: Boolean,
    val timeFormatted: String
)

class DeviceActionManager(private val context: Context) {
    private val tag = "DeviceActionManager"
    private var isTorchOn: Boolean = false

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    /**
     * Executes phone call. Uses direct ACTION_CALL if permission granted, otherwise dials via ACTION_DIAL.
     */
    fun makePhoneCall(rawNumber: String): ExecutionResult {
        val cleanNumber = rawNumber.replace(Regex("[^0-9+]"), "")
        if (cleanNumber.isBlank()) {
            return ExecutionResult(false, "অবৈধ ফোন নম্বর দেওয়া হয়েছে")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        return try {
            val intent = if (hasCallPermission) {
                Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            val msg = if (hasCallPermission) {
                "$cleanNumber নম্বরে সরাসরি কল দেওয়া হচ্ছে..."
            } else {
                "$cleanNumber নম্বরের জন্য ডায়ালার চালু করা হয়েছে (কল পারমিশন প্রয়োজন)"
            }
            ExecutionResult(true, msg, cleanNumber)
        } catch (e: Exception) {
            Log.e(tag, "Failed to initiate call", e)
            ExecutionResult(false, "কল শুরু করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Composes SMS with target phone and prefilled text
     */
    fun sendSms(rawNumber: String, messageText: String): ExecutionResult {
        val cleanNumber = rawNumber.replace(Regex("[^0-9+]"), "")
        return try {
            val uri = if (cleanNumber.isNotBlank()) Uri.parse("smsto:$cleanNumber") else Uri.parse("smsto:")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", messageText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "$cleanNumber নম্বরে এসএমএস প্রেরণের স্ক্রিন খোলা হয়েছে: \"$messageText\"")
        } catch (e: Exception) {
            Log.e(tag, "Failed to open SMS composer", e)
            ExecutionResult(false, "মেসেজ পাঠানো সম্ভব হয়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Toggles phone flashlight on/off
     */
    fun toggleFlashlight(enable: Boolean): ExecutionResult {
        return try {
            val manager = cameraManager ?: return ExecutionResult(false, "ক্যামেরা সার্ভিস অনুপস্থিত")
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: manager.cameraIdList.firstOrNull()

            if (cameraId == null) {
                return ExecutionResult(false, "ফোনে ফ্ল্যাশলাইট পাওয়া যায়নি")
            }

            manager.setTorchMode(cameraId, enable)
            isTorchOn = enable
            val msg = if (enable) "ফ্ল্যাশলাইট চালু করা হয়েছে 🔦" else "ফ্ল্যাশলাইট বন্ধ করা হয়েছে 💡"
            ExecutionResult(true, msg)
        } catch (e: Exception) {
            Log.e(tag, "Failed to toggle flashlight", e)
            ExecutionResult(false, "ফ্ল্যাশলাইট নিয়ন্ত্রণ ব্যর্থ: ${e.localizedMessage}")
        }
    }

    fun isFlashlightActive(): Boolean = isTorchOn

    /**
     * Adjusts volume up, down, or sets ringer mode
     */
    fun adjustVolume(direction: String): ExecutionResult {
        val am = audioManager ?: return ExecutionResult(false, "অডিও ম্যানেজার পাওয়া যায়নি")
        return try {
            when (direction.uppercase()) {
                "UP", "RAISE" -> {
                    am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    ExecutionResult(true, "ভলিউম বাড়ানো হয়েছে 🔊")
                }
                "DOWN", "LOWER" -> {
                    am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    ExecutionResult(true, "ভলিউম কমানো হয়েছে 🔉")
                }
                "MUTE", "SILENT" -> {
                    try {
                        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                        ExecutionResult(true, "ফোন নীরব/ভাইব্রেট মোডে রাখা হয়েছে 🔕")
                    } catch (_: SecurityException) {
                        am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                        ExecutionResult(true, "রিং ও মিডিয়া সাউন্ড মিউট করা হয়েছে 🔕")
                    }
                }
                "NORMAL", "RING" -> {
                    try {
                        am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        ExecutionResult(true, "সাধারণ রিংগার মোড চালু করা হয়েছে 🔔")
                    } catch (_: SecurityException) {
                        am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                        ExecutionResult(true, "সাউন্ড আনমিউট করা হয়েছে 🔔")
                    }
                }
                else -> ExecutionResult(false, "অজানা ভলিউম নির্দেশ")
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to adjust volume", e)
            ExecutionResult(false, "ভলিউম পরিবর্তন করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Media Playback controls (Play, Pause, Next, Previous)
     */
    fun controlMedia(command: String): ExecutionResult {
        val am = audioManager ?: return ExecutionResult(false, "অডিও সার্ভিস পাওয়া যায়নি")
        return try {
            val keyCode = when (command.uppercase()) {
                "PLAY", "RESUME" -> KeyEvent.KEYCODE_MEDIA_PLAY
                "PAUSE" -> KeyEvent.KEYCODE_MEDIA_PAUSE
                "PLAY_PAUSE", "TOGGLE" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
                "PREVIOUS", "PREV" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            }

            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            ExecutionResult(true, "মিডিয়া কমান্ড কার্যকর: $command 🎵")
        } catch (e: Exception) {
            Log.e(tag, "Media control failed", e)
            ExecutionResult(false, "মিডিয়া নিয়ন্ত্রণ করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Device vibration
     */
    fun vibrate(durationMs: Long = 300): ExecutionResult {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
            ExecutionResult(true, "ফোন ভাইব্রেট হয়েছে 📳")
        } catch (e: Exception) {
            Log.e(tag, "Vibration failed", e)
            ExecutionResult(false, "ভাইব্রেশন ব্যর্থ")
        }
    }

    /**
     * Sets system alarm clock
     */
    fun setAlarm(hour: Int, minute: Int, message: String): ExecutionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Aura AI Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val timeStr = String.format(java.util.Locale.US, "%02d:%02d", hour, minute)
            ExecutionResult(true, "$timeStr সময়ে অ্যালার্ম সেট করা হয়েছে ⏰ ($message)")
        } catch (e: Exception) {
            Log.e(tag, "Failed to set alarm", e)
            ExecutionResult(false, "অ্যালার্ম সেট করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Sets system countdown timer
     */
    fun setTimer(durationSeconds: Int, message: String): ExecutionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Aura AI Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val min = durationSeconds / 60
            val sec = durationSeconds % 60
            val label = if (min > 0) "$min মিনিট $sec সেকেন্ড" else "$sec সেকেন্ড"
            ExecutionResult(true, "$label এর টাইমার শুরু করা হয়েছে ⏱️")
        } catch (e: Exception) {
            Log.e(tag, "Failed to set timer", e)
            ExecutionResult(false, "টাইমার সেট করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Launches specific Android system settings pages directly
     */
    fun openSystemSetting(settingType: String): ExecutionResult {
        return try {
            val action = when (settingType.lowercase()) {
                "wifi", "ওয়াইফাই" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth", "ব্লুটুথ" -> Settings.ACTION_BLUETOOTH_SETTINGS
                "display", "brightness", "ডিসপ্লে", "আলো" -> Settings.ACTION_DISPLAY_SETTINGS
                "sound", "সাউন্ড", "রিংটোন" -> Settings.ACTION_SOUND_SETTINGS
                "battery", "ব্যাটারি" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                "airplane", "বিমান মোড" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
                "hotspot", "হটস্পট", "tethering" -> Settings.ACTION_WIRELESS_SETTINGS
                "location", "লোকেশন", "জিপিএস" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
                "storage", "স্টোরেজ", "মেমোরি" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                "date", "time", "সময়", "তারিখ" -> Settings.ACTION_DATE_SETTINGS
                "notifications", "নোটিফিকেশন" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
                "security", "লক", "সিকিউরিটি" -> Settings.ACTION_SECURITY_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }
            val intent = Intent(action).apply {
                if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                // Fallback to general Android Settings if OEM doesn't support specific panel
                context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
            ExecutionResult(true, "$settingType সেটিংস পেজ খোলা হয়েছে ⚙️")
        } catch (e: Exception) {
            Log.e(tag, "Failed to open setting $settingType", e)
            ExecutionResult(false, "সেটিংস খোলা সম্ভব হয়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Opens native and third-party apps by name or package
     */
    fun openApp(targetApp: String, query: String? = null): ExecutionResult {
        val lower = targetApp.lowercase().trim()
        return try {
            val intent: Intent? = when {
                lower.contains("camera") || lower.contains("ক্যামেরা") -> {
                    Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("settings") || lower.contains("সেটিংস") -> {
                    Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("wifi") || lower.contains("ওয়াইফাই") -> {
                    Intent(Settings.ACTION_WIFI_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("bluetooth") || lower.contains("ব্লুটুথ") -> {
                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("clock") || lower.contains("alarms") || lower.contains("ঘড়ি") -> {
                    Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("calculator") || lower.contains("ক্যালকুলেটর") -> {
                    context.packageManager.getLaunchIntentForPackage("com.google.android.calculator")
                        ?: context.packageManager.getLaunchIntentForPackage("com.sec.android.app.popupcalculator")
                        ?: context.packageManager.getLaunchIntentForPackage("com.android.calculator2")
                        ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                }
                lower.contains("youtube") || lower.contains("ইউটিউব") -> {
                    if (!query.isNullOrBlank()) {
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    } else {
                        context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    }
                }
                lower.contains("whatsapp") || lower.contains("হোয়াটসঅ্যাপ") -> {
                    context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.whatsapp")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("facebook") || lower.contains("ফেসবুক") -> {
                    context.packageManager.getLaunchIntentForPackage("com.facebook.katana")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("spotify") || lower.contains("স্পটিফাই") -> {
                    context.packageManager.getLaunchIntentForPackage("com.spotify.music")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("maps") || lower.contains("ম্যাপ") -> {
                    val uri = if (!query.isNullOrBlank()) Uri.parse("geo:0,0?q=${Uri.encode(query)}") else Uri.parse("geo:0,0?q=")
                    Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("gmail") || lower.contains("ইমেইল") -> {
                    context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("mailto:")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("playstore") || lower.contains("প্লে স্টোর") -> {
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                lower.contains("browser") || lower.contains("ব্রাউজার") || lower.contains("chrome") -> {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                }
                else -> {
                    // Dynamic package search
                    context.packageManager.getLaunchIntentForPackage(targetApp)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            }

            if (intent != null) {
                context.startActivity(intent)
                ExecutionResult(true, "$targetApp অ্যাপ চালু করা হয়েছে 📱")
            } else {
                // Fallback to Google Play Store search for the requested app
                val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=${Uri.encode(targetApp)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(playIntent)
                ExecutionResult(true, "$targetApp খুঁজে পেতে প্লে স্টোর খোলা হয়েছে")
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to open app $targetApp", e)
            ExecutionResult(false, "$targetApp চালু করা সম্ভব হয়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Web Search
     */
    fun searchWeb(query: String): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "\"$query\" লিখে গুগল সার্চ করা হচ্ছে 🌐")
        } catch (e: Exception) {
            openUrl("https://www.google.com/search?q=${Uri.encode(query)}")
        }
    }

    /**
     * Creates a Calendar Reminder event
     */
    fun addCalendarEvent(title: String, description: String = ""): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, System.currentTimeMillis() + 3600000)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "ক্যালেন্ডারে ইভেন্ট যোগ করার পেজ খোলা হয়েছে 📅: $title")
        } catch (e: Exception) {
            Log.e(tag, "Failed to add calendar event", e)
            ExecutionResult(false, "ক্যালেন্ডার ওপেন করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Opens web URL
     */
    fun openUrl(url: String): ExecutionResult {
        return try {
            val formatted = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formatted)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult(true, "ওয়েবসাইট ওপেন করা হয়েছে: $formatted 🌐")
        } catch (e: Exception) {
            Log.e(tag, "Failed to open URL", e)
            ExecutionResult(false, "লিঙ্ক ওপেন করা যায়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Clipboard text copy
     */
    fun copyToClipboard(label: String, text: String): ExecutionResult {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = ClipData.newPlainText(label, text)
            clipboard?.setPrimaryClip(clip)
            ExecutionResult(true, "ক্লিপবোর্ডে কপি করা হয়েছে 📋")
        } catch (e: Exception) {
            ExecutionResult(false, "কপি ব্যর্থ হয়েছে")
        }
    }

    /**
     * Emergency SOS Protocol: Flashlight strobe, strong vibration, and call 999
     */
    fun triggerSosEmergency(contactNumber: String = "999"): ExecutionResult {
        toggleFlashlight(true)
        vibrate(1500)
        return makePhoneCall(contactNumber)
    }

    /**
     * Fetches current battery and device telemetry
     */
    fun getDeviceStatus(): DeviceStatusInfo {
        val batteryStatus: Intent? = try {
            IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
                context.registerReceiver(null, filter)
            }
        } catch (_: Exception) {
            null
        }
        val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = if (level >= 0 && scale > 0) {
            (level * 100 / scale)
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 75
        }
        val status: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (bm?.isCharging == true)

        val ringerText = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "সাইলেন্ট (Silent)"
            AudioManager.RINGER_MODE_VIBRATE -> "ভাইব্রেট (Vibrate)"
            else -> "রিংগার চালু (Normal)"
        }

        val currentTime = java.text.SimpleDateFormat("hh:mm a, dd MMM", java.util.Locale.getDefault())
            .format(java.util.Date())

        return DeviceStatusInfo(
            batteryLevel = batteryPct,
            isCharging = isCharging,
            ringerMode = ringerText,
            isFlashlightOn = isTorchOn,
            timeFormatted = currentTime
        )
    }

    /**
     * Minimizes app / Goes to Android Home screen (ক্লোজ করা / হোমে যাওয়া)
     */
    fun goToHomeScreen(): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            ExecutionResult(true, "হোম স্ক্রিনে ফিরে যাওয়া হয়েছে 🏠 (অ্যাপ ক্লোজ/মিনিমাইজ)")
        } catch (e: Exception) {
            ExecutionResult(false, "হোম স্ক্রিনে যাওয়া সম্ভব হয়নি: ${e.localizedMessage}")
        }
    }

    /**
     * Scans and returns all launchable installed apps on the device
     */
    fun getInstalledApps(): List<InstalledAppInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveList.mapNotNull { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                if (pkg != context.packageName) {
                    InstalledAppInfo(label, pkg)
                } else null
            }.distinctBy { it.packageName }.sortedBy { it.name }
        } catch (e: Exception) {
            Log.e(tag, "Failed to query installed apps", e)
            emptyList()
        }
    }

    /**
     * Opens an app directly by package name
     */
    fun openAppByPackage(packageName: String): ExecutionResult {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                ExecutionResult(true, "অ্যাপ চালু করা হয়েছে 📱")
            } else {
                val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(playIntent)
                ExecutionResult(true, "অ্যাপটি ইন্সটল করতে প্লে স্টোর খোলা হয়েছে")
            }
        } catch (e: Exception) {
            ExecutionResult(false, "অ্যাপ চালু করা যায়নি: ${e.localizedMessage}")
        }
    }
}
