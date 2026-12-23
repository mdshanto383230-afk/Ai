package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.VoiceSettingsDialog
import com.example.ui.theme.AuraDarkSurface
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.AuraTertiary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.viewmodel.AssistantViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val selectedTab by viewModel.selectedTab.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val deviceStatus by viewModel.deviceStatus.collectAsState()
    val isGfMode by viewModel.isGfMode.collectAsState()
    val isTtsMuted by viewModel.isTtsMuted.collectAsState()
    val showVoiceSettings by viewModel.showVoiceSettings.collectAsState()
    val voiceSettings by viewModel.voiceSettings.collectAsState()
    val availableVoices by viewModel.availableVoices.collectAsState()
    val hasBengaliVoice by viewModel.hasBengaliVoice.collectAsState()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsState()
    val requestMicPermissionEvent by viewModel.requestMicPermissionEvent.collectAsState()
    val launchSpeechFallbackEvent by viewModel.launchSpeechFallbackEvent.collectAsState()

    // Permissions launcher (initial app permissions)
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micGranted = result[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        viewModel.setMicPermissionGranted(micGranted)
        viewModel.refreshContactsPermission()
        viewModel.refreshStatus()
    }

    // Dedicated mic permission launcher for tapping Mic / enabling "হেই ওরা"
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setMicPermissionGranted(granted)
        if (granted && voiceSettings.wakeWordEnabled) {
            viewModel.startWakeWordStandbyIfAllowed()
        } else if (granted) {
            viewModel.startVoiceInput()
        }
    }

    // System speech recognition dialog fallback launcher
    val speechFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.onSpeechIntentResult(spoken)
            }
        }
    }

    LaunchedEffect(Unit) {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setMicPermissionGranted(alreadyGranted)

        permissionsLauncher.launch(
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CAMERA
            )
        )
    }

    LaunchedEffect(requestMicPermissionEvent) {
        if (requestMicPermissionEvent) {
            viewModel.consumeMicPermissionEvent()
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(launchSpeechFallbackEvent) {
        if (launchSpeechFallbackEvent) {
            viewModel.consumeSpeechFallbackEvent()
            try {
                speechFallbackLauncher.launch(viewModel.voiceManager.createSpeechFallbackIntent())
            } catch (_: Exception) {
                // No speech recognizer activity installed
            }
        }
    }

    // Pause/resume wake-word standby cleanly with app lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val micGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.setMicPermissionGranted(micGranted)
                    viewModel.refreshContactsPermission()
                    if (micGranted && voiceSettings.wakeWordEnabled) {
                        viewModel.startWakeWordStandbyIfAllowed()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseWakeWordStandby()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // BackHandler to return to home assistant tab
    BackHandler(enabled = selectedTab != 0) {
        viewModel.selectTab(0)
    }

    if (showVoiceSettings) {
        VoiceSettingsDialog(
            voiceSettings = voiceSettings,
            availableVoices = availableVoices,
            hasBengaliVoice = hasBengaliVoice,
            activeVoiceLabel = activeVoiceLabel,
            isGfMode = isGfMode,
            onSelectPreset = viewModel::applyVoicePreset,
            onPitchChange = viewModel::updateVoicePitch,
            onRateChange = viewModel::updateVoiceSpeechRate,
            onSelectVoice = viewModel::selectVoice,
            onAutoSpeakChange = viewModel::setAutoSpeak,
            onContinuousModeChange = viewModel::setContinuousMode,
            onWakeWordChange = viewModel::setWakeWordEnabled,
            onListeningLanguageChange = viewModel::setListeningLanguage,
            onTestVoice = viewModel::testFemaleVoice,
            onOpenTtsSettings = viewModel::openTtsSettings,
            onDismiss = viewModel::closeVoiceSettingsDialog
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (isGfMode) AuraTertiary else AuraPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isGfMode) "Aura AI (GF Mode)" else "Aura AI",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isGfMode) AuraTertiary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isGfMode) "তোমার আদরের প্রেমিকা ও সহকারী" else "স্মার্ট পার্সোনাল অ্যাসিস্ট্যান্ট",
                                fontSize = 10.sp,
                                color = if (isGfMode) AuraTertiary else CyanAccent
                            )
                        }
                    }
                },
                actions = {
                    // GF Mode Heart Toggle
                    IconButton(
                        onClick = { viewModel.toggleGfMode() },
                        modifier = Modifier.testTag("toggle_gf_mode_btn")
                    ) {
                        Icon(
                            imageVector = if (isGfMode) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle GF Mode",
                            tint = if (isGfMode) AuraTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Battery indicator
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Battery",
                            tint = EmeraldGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${deviceStatus.batteryLevel}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                    }

                    // Reactive TTS Mute toggle
                    IconButton(
                        onClick = { viewModel.toggleTtsMute() },
                        modifier = Modifier.testTag("toggle_tts_mute_btn")
                    ) {
                        Icon(
                            imageVector = if (isTtsMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isTtsMuted) "কণ্ঠ চালু করুন" else "কণ্ঠ মিউট করুন",
                            tint = if (isTtsMuted) MaterialTheme.colorScheme.onSurfaceVariant else AuraTertiary
                        )
                    }

                    // Clear Chat
                    IconButton(
                        onClick = { viewModel.clearChat() },
                        modifier = Modifier.testTag("clear_chat_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear Chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = AuraDarkSurface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = AuraDarkSurface,
                tonalElevation = 6.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    icon = { Icon(Icons.Default.SmartToy, contentDescription = "সহকারী") },
                    label = { Text("সহকারী", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = AuraPrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.testTag("nav_tab_assistant")
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    icon = { Icon(Icons.Default.Contacts, contentDescription = "কন্টাক্টস") },
                    label = { Text("কন্টাক্টস", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = AuraPrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.testTag("nav_tab_contacts")
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    icon = { Icon(Icons.Default.AutoFixHigh, contentDescription = "অটোমেশন") },
                    label = { Text("অটোমেশন", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = AuraPrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.testTag("nav_tab_automations")
                )

                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { viewModel.selectTab(3) },
                    icon = { Icon(Icons.Default.Smartphone, contentDescription = "ডিভাইস") },
                    label = { Text("ডিভাইস", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = AuraPrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.testTag("nav_tab_device")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            // Dismissible Action Status Banner
            if (!statusBanner.isNullOrBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = AuraPrimary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissBanner() },
                            modifier = Modifier.testTag("dismiss_banner_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Screen Tab Content
            when (selectedTab) {
                0 -> AssistantChatScreen(viewModel = viewModel)
                1 -> ContactsScreen(
                    viewModel = viewModel,
                    onRequestContactsPermission = {
                        permissionsLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.CALL_PHONE
                            )
                        )
                    }
                )
                2 -> AutomationsScreen(viewModel = viewModel)
                3 -> DeviceHubScreen(viewModel = viewModel)
            }
        }
    }
}
