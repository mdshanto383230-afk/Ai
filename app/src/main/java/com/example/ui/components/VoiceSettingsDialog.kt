package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AuraDarkSurface
import com.example.ui.theme.AuraDarkSurfaceVariant
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.AuraTertiary
import com.example.ui.theme.AuraWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.voice.FemaleVoicePreset
import com.example.voice.VoiceOption
import com.example.voice.VoiceSettings
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsDialog(
    voiceSettings: VoiceSettings,
    availableVoices: List<VoiceOption>,
    hasBengaliVoice: Boolean,
    activeVoiceLabel: String,
    isGfMode: Boolean,
    onSelectPreset: (FemaleVoicePreset) -> Unit,
    onPitchChange: (Float) -> Unit,
    onRateChange: (Float) -> Unit,
    onSelectVoice: (String) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onContinuousModeChange: (Boolean) -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onListeningLanguageChange: (String) -> Unit,
    onTestVoice: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .testTag("voice_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = AuraDarkSurface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AuraTertiary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = AuraTertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "মেয়ে কণ্ঠ ও শোনা সেটিংস",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeVoiceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isGfMode) AuraTertiary else CyanAccent
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_voice_settings_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Bengali voice availability warning if missing
                    if (!hasBengaliVoice) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AuraWarning.copy(alpha = 0.14f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = AuraWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "বাংলা ভয়েস ডেটা পাওয়া যায়নি",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = AuraWarning
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "আরও সুন্দর বাংলা মেয়ে কণ্ঠের জন্য ফোনের TTS সেটিংস থেকে Google Speech Services এ বাংলা (বাংলাদেশ/ভারত) ভয়েস ডাউনলোড করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onOpenTtsSettings,
                                    modifier = Modifier.testTag("open_tts_settings_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("TTS সেটিংস খুলুন")
                                }
                            }
                        }
                    }

                    // Test Female Voice CTA
                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_female_voice_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isGfMode) AuraTertiary else AuraPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("মেয়ে কণ্ঠ টেস্ট করে শুনুন", fontWeight = FontWeight.SemiBold)
                    }

                    // Wake Word Toggle ("হেই ওরা")
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AuraDarkSurfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoiceSwitchRow(
                                title = "\"হেই ওরা\" ডাকলে সাড়া দাও",
                                subtitle = "অ্যাপ খোলা অবস্থায় \"হেই ওরা\" বললেই উত্তর দেবে ও শুনবে",
                                checked = voiceSettings.wakeWordEnabled,
                                accentColor = EmeraldGreen,
                                testTag = "wake_word_switch",
                                onCheckedChange = onWakeWordChange
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            VoiceSwitchRow(
                                title = "স্বয়ংক্রিয়ভাবে কথা বলো",
                                subtitle = "প্রতিটি উত্তর নিজেই মেয়ে কণ্ঠে পড়ে শোনাবে",
                                checked = voiceSettings.autoSpeak,
                                accentColor = AuraTertiary,
                                testTag = "auto_speak_switch",
                                onCheckedChange = onAutoSpeakChange
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            VoiceSwitchRow(
                                title = "টানা কথোপকথন মোড",
                                subtitle = "উত্তর বলা শেষ হলেই আবার শোনার জন্য মাইক চালু হবে",
                                checked = voiceSettings.continuousMode,
                                accentColor = CyanAccent,
                                testTag = "continuous_mode_switch",
                                onCheckedChange = onContinuousModeChange
                            )
                        }
                    }

                    // Female Voice Presets
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "কণ্ঠের ধরন (মেয়ে কণ্ঠ প্রিসেট)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FemaleVoicePreset.entries.forEach { preset ->
                                val selected = voiceSettings.preset == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPreset(preset) },
                                    label = { Text(preset.label, fontSize = 12.sp) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AuraTertiary.copy(alpha = 0.25f),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = AuraTertiary
                                    ),
                                    modifier = Modifier.testTag("preset_${preset.id}")
                                )
                            }
                        }
                    }

                    // Pitch & Speed Sliders
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AuraDarkSurfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("কণ্ঠের সুর (পিচ)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = String.format(Locale.US, "%.2fx", voiceSettings.pitch),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraTertiary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = voiceSettings.pitch,
                                onValueChange = onPitchChange,
                                valueRange = 0.85f..1.55f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AuraTertiary,
                                    activeTrackColor = AuraTertiary
                                ),
                                modifier = Modifier.testTag("voice_pitch_slider")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("কথার গতি", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = String.format(Locale.US, "%.2fx", voiceSettings.speechRate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = voiceSettings.speechRate,
                                onValueChange = onRateChange,
                                valueRange = 0.70f..1.30f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyanAccent,
                                    activeTrackColor = CyanAccent
                                ),
                                modifier = Modifier.testTag("voice_rate_slider")
                            )
                        }
                    }

                    // Listening Language Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "কথা শোনার ভাষা",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "bn-BD" to "বাংলা (BD)",
                                "bn-IN" to "বাংলা (IN)",
                                "en-US" to "English"
                            ).forEach { (code, label) ->
                                FilterChip(
                                    selected = voiceSettings.listeningLanguage == code,
                                    onClick = { onListeningLanguageChange(code) },
                                    label = { Text(label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanAccent.copy(alpha = 0.2f),
                                        selectedLabelColor = CyanAccent
                                    ),
                                    modifier = Modifier.testTag("lang_$code")
                                )
                            }
                        }
                    }

                    // Installed Voices List
                    if (availableVoices.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "ফোনে থাকা ভয়েস বেছে নিন",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AuraDarkSurfaceVariant
                            ) {
                                Column {
                                    availableVoices.take(8).forEachIndexed { index, option ->
                                        val isSelected = voiceSettings.selectedVoiceId == option.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable { onSelectVoice(option.id) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = { onSelectVoice(option.id) },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = AuraTertiary
                                                )
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = option.displayName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                            if (option.isLikelyFemale) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "মেয়ে কণ্ঠ",
                                                    tint = AuraTertiary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (index < availableVoices.take(8).lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
