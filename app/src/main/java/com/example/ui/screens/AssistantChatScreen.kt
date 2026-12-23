package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.components.AuraOrb
import com.example.ui.components.ContactItemCard
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.AuraTertiary
import com.example.ui.theme.AuraWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.viewmodel.AssistantViewModel

@Composable
fun AssistantChatScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.chatMessages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val speakingMessageId by viewModel.speakingMessageId.collectAsState()
    val voiceTranscript by viewModel.voiceTranscript.collectAsState()
    val rmsLevel by viewModel.rmsLevel.collectAsState()
    val lastSpeechError by viewModel.lastSpeechError.collectAsState()
    val isWakeWordStandby by viewModel.isWakeWordStandby.collectAsState()
    val voiceSettings by viewModel.voiceSettings.collectAsState()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsState()
    val matchedContacts by viewModel.matchedContacts.collectAsState()
    val isGfMode by viewModel.isGfMode.collectAsState()

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Scroll to bottom when new messages arrive
    LaunchedEffect(messages.size, matchedContacts.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val suggestionChips = listOf(
        "হেই ওরা",
        "🧮 ২৫০ এর ১৫% কত?",
        "📐 ত্রিভুজের ক্ষেত্রফল সূত্র",
        "📏 ১ বিঘা কত শতাংশ?",
        "🔢 ১২৫০ + ৪৭৫ - ৩২০",
        "💡 যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো",
        "❄️ যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো",
        "🏠 হোমে যাও",
        "⬅️ ব্যাকে যাও",
        if (isGfMode) "💼 প্রফেশনাল মোড" else "❤️ জিএফ মোড চালু",
        "🎵 গান চালাও",
        "⏸️ গান বন্ধ করো",
        "💬 হোয়াটসঅ্যাপ খোলো",
        "📶 ওয়াইফাই সেটিংস",
        "🎧 ব্লুটুথ সেটিংস",
        "📞 বাবাকে কল দাও",
        "🔍 কন্টাক্ট সার্চ রহিম",
        "🔦 ফ্ল্যাশলাইট অন",
        "🔋 ফোনের চার্জ কত?",
        "⏰ সকাল ৭টায় অ্যালার্ম",
        "✉️ মাকে এসএমএস পাঠাও",
        "🚨 জরুরি সাহায্য SOS"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("assistant_chat_screen")
    ) {
        // AI Orb Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AuraOrb(
                    size = 90.dp,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isLoading = isLoading,
                    isWakeWordStandby = isWakeWordStandby || voiceSettings.wakeWordEnabled,
                    isGfMode = isGfMode,
                    rmsLevel = rmsLevel,
                    onClick = {
                        when {
                            isSpeaking -> viewModel.stopSpeaking()
                            isListening -> viewModel.stopVoiceInput()
                            else -> viewModel.startVoiceInput()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                val statusText = when {
                    isListening -> if (isGfMode) "বাবু আমি শুনছি... বলো" else "শুনছি... (কথা বলুন)"
                    isSpeaking -> if (isGfMode) "অরা মেয়ে কণ্ঠে বলছে... (থামাতে ট্যাপ)" else "Aura বলছে... (থামাতে ট্যাপ)"
                    isLoading -> if (isGfMode) "তোমার জন্য কাজ করছি সোনা..." else "প্রসেস হচ্ছে..."
                    voiceSettings.wakeWordEnabled -> "\"হেই ওরা\" বলো বা ট্যাপ করো"
                    else -> if (isGfMode) "বাবু, কথা বলতে ট্যাপ করো" else "কথা বলতে ট্যাপ করুন"
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isListening -> CyanAccent
                        isSpeaking -> AuraTertiary
                        voiceSettings.wakeWordEnabled -> EmeraldGreen
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Female Voice Settings & "হেই ওরা" Wake Word Quick Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    FilterChip(
                        selected = voiceSettings.wakeWordEnabled,
                        onClick = { viewModel.toggleWakeWordMode() },
                        label = {
                            Text(
                                text = if (voiceSettings.wakeWordEnabled) "হেই ওরা: চালু" else "হেই ওরা",
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldGreen.copy(alpha = 0.22f),
                            selectedLabelColor = EmeraldGreen,
                            selectedLeadingIconColor = EmeraldGreen,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("wake_word_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = { viewModel.openVoiceSettingsDialog() },
                        label = {
                            Text(
                                text = activeVoiceLabel,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 160.dp)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = AuraTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AuraTertiary.copy(alpha = 0.14f),
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("open_voice_settings_chip")
                    )
                }
            }
        }

        // Live Voice Transcript Bar
        if (isListening && voiceTranscript.isNotBlank()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = CyanAccent.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Listening",
                        tint = CyanAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = voiceTranscript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Speech Error Feedback Bar
        if (!lastSpeechError.isNullOrBlank() && !isListening) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp),
                colors = CardDefaults.cardColors(containerColor = AuraWarning.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lastSpeechError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraWarning,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.clearSpeechError() }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = AuraWarning,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Quick Suggestion Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(suggestionChips) { chipText ->
                FilterChip(
                    selected = false,
                    onClick = { viewModel.sendMessage(chipText) },
                    label = { Text(chipText, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        // Chat Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isThisMsgSpeaking = isSpeaking && speakingMessageId == msg.id
                ChatMessageItem(
                    msg = msg,
                    isSpeakingThis = isThisMsgSpeaking,
                    onSpeakToggle = { viewModel.speakMessage(msg) }
                )
            }

            // Inline Matched Contacts from query or search
            if (matchedContacts.isNotEmpty()) {
                item {
                    Text(
                        text = "পাওয়া গেছে (${matchedContacts.size} টি কন্টাক্ট):",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                items(matchedContacts, key = { it.id + it.phoneNumber }) { contact ->
                    ContactItemCard(
                        name = contact.name,
                        phoneNumber = contact.phoneNumber,
                        onCallClick = { viewModel.makeCall(contact.phoneNumber, contact.name) },
                        onSmsClick = { viewModel.sendSms(contact.phoneNumber, "হ্যালো", contact.name) }
                    )
                }
            }

            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Aura AI চিন্তা করছে...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bottom Input Row
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Voice Mic Button
                FloatingActionButton(
                    onClick = {
                        when {
                            isSpeaking -> viewModel.stopSpeaking()
                            isListening -> viewModel.stopVoiceInput()
                            else -> viewModel.startVoiceInput()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_mic_btn"),
                    shape = CircleShape,
                    containerColor = when {
                        isListening -> EmeraldGreen
                        isSpeaking -> AuraTertiary
                        else -> AuraPrimary
                    },
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isListening -> Icons.Default.MicOff
                            isSpeaking -> Icons.Rounded.StopCircle
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Voice Input",
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Text Input Field
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_input_field"),
                    placeholder = {
                        Text(
                            "কী করতে চান বলুন বা লিখুন...",
                            fontSize = 14.sp
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 3,
                    singleLine = false,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textInput.isNotBlank()) {
                                viewModel.sendMessage(textInput)
                                textInput = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Send Button
                IconButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            viewModel.sendMessage(textInput)
                            textInput = ""
                        }
                    },
                    modifier = Modifier.testTag("assistant_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (textInput.isNotBlank()) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ChatMessageItem(
    msg: ChatMessage,
    isSpeakingThis: Boolean = false,
    onSpeakToggle: () -> Unit = {}
) {
    val isUser = msg.sender == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            // Aura Avatar
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(AuraPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = "Aura",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Card(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp
                ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isUser) AuraPrimary else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = if (isUser) 10.dp else 4.dp)) {
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                    )

                    if (!isUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (!msg.actionType.isNullOrBlank() && msg.actionType != "NONE") {
                                val badgeColor = when (msg.actionType) {
                                    "CALL", "WAKE_WORD" -> EmeraldGreen
                                    "SMS" -> CyanAccent
                                    "MATH_CALCULATION" -> Color(0xFF9C27B0)
                                    "GO_HOME", "GO_BACK" -> Color(0xFF00BCD4)
                                    "FLASHLIGHT_ON", "FLASHLIGHT_OFF" -> Color(0xFFF39C12)
                                    else -> AuraPrimary
                                }
                                val badgeLabel = when (msg.actionType) {
                                    "WAKE_WORD" -> "হেই ওরা"
                                    "MATH_CALCULATION" -> "গণিত হিসাব"
                                    "GO_HOME" -> "হোম স্ক্রিন"
                                    "GO_BACK" -> "ব্যাক নেভিগেশন"
                                    else -> "অ্যাকশন: ${msg.actionType}"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            // Replay / Stop button for female voice playback (48dp touch target)
                            IconButton(
                                onClick = onSpeakToggle,
                                modifier = Modifier.testTag("speak_msg_btn_${msg.id}")
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingThis) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isSpeakingThis) "কণ্ঠ থামান" else "মেয়ে কণ্ঠে শুনুন",
                                    tint = if (isSpeakingThis) AuraTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
