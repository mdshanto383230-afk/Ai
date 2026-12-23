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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AutomationRoutine
import com.example.data.model.CustomAutomationRule
import com.example.ui.theme.AuraError
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.viewmodel.AssistantViewModel

@Composable
fun AutomationsScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val routines by viewModel.routines.collectAsState()
    val customRules by viewModel.customRules.collectAsState()
    val isGfMode by viewModel.isGfMode.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Custom IF-THEN Rules, 1: Preset Routines
    var showAddRuleDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("automations_screen")
    ) {
        // Tab switcher
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("কাস্টম রুলস (${customRules.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("প্রিসেট রুটিনসমূহ (${routines.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            )
        }

        if (selectedTab == 0) {
            // Custom IF-THEN Automation Rules
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = AuraPrimary.copy(alpha = 0.15f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (isGfMode) "শর্তভিত্তিক অটোমেশন (যদি... তাহলে...)" else "IF-THEN স্মার্ট রুল ইঞ্জিন",
                                    fontWeight = FontWeight.Bold,
                                    color = CyanAccent,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "ভয়েসে বলুন: \"যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো\" অথবা \"যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো\"—Aura নিজে থেকেই রুল তৈরি করে নেবে!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(customRules, key = { it.id }) { rule ->
                        CustomRuleCard(
                            rule = rule,
                            onToggleEnabled = { viewModel.toggleCustomRule(rule) },
                            onTestClick = { viewModel.testTriggerCustomRule(rule) },
                            onDeleteClick = { viewModel.deleteCustomRule(rule) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(60.dp))
                    }
                }

                FloatingActionButton(
                    onClick = { showAddRuleDialog = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .testTag("add_custom_rule_fab"),
                    containerColor = AuraPrimary,
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Rule")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("নতুন রুল যোগ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Built-in Automation Routines
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(routines, key = { it.id }) { routine ->
                    RoutineCard(
                        routine = routine,
                        onRunClick = { viewModel.runRoutine(routine) }
                    )
                }
            }
        }
    }

    // Add Custom Rule Dialog
    if (showAddRuleDialog) {
        var rulePrompt by remember { mutableStateOf("যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো") }
        var ruleTitle by remember { mutableStateOf("বাড়ি ফিরলে এসি চালু") }
        var selectedTrigger by remember { mutableStateOf("LOCATION_HOME") } // TIME, LOCATION_HOME, BATTERY_LOW
        var selectedAction by remember { mutableStateOf("AC_POWER_ON") } // FLASHLIGHT_ON, AC_POWER_ON, VOLUME_MUTE

        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text("নতুন কাস্টম অটোমেশন রুল") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "আপনার শর্ত ও অ্যাকশন লিখুন বা উদাহরণ থেকে বেছে নিন:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = rulePrompt,
                        onValueChange = {
                            rulePrompt = it
                            if (it.contains("লাইট")) {
                                ruleTitle = "সকাল ৭টায় লাইট অন"
                                selectedAction = "FLASHLIGHT_ON"
                                selectedTrigger = "TIME"
                            } else if (it.contains("এসি") || it.contains("বাড়ি")) {
                                ruleTitle = "বাড়ি ফিরলে এসি চালু"
                                selectedAction = "AC_POWER_ON"
                                selectedTrigger = "LOCATION_HOME"
                            }
                        },
                        label = { Text("ভয়েস বা টেক্সট রুল (যেমন: যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো)") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )

                    Text(
                        text = "দ্রুত টেমপ্লেট নির্বাচন করুন:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyanAccent
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedAction == "FLASHLIGHT_ON",
                            onClick = {
                                rulePrompt = "যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো"
                                ruleTitle = "সকাল ৭টায় লাইট অন"
                                selectedTrigger = "TIME"
                                selectedAction = "FLASHLIGHT_ON"
                            },
                            label = { Text("💡 সকাল ৭টায় লাইট", fontSize = 11.sp) }
                        )

                        FilterChip(
                            selected = selectedAction == "AC_POWER_ON",
                            onClick = {
                                rulePrompt = "যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো"
                                ruleTitle = "বাড়ি ফিরলে এসি চালু"
                                selectedTrigger = "LOCATION_HOME"
                                selectedAction = "AC_POWER_ON"
                            },
                            label = { Text("❄️ বাড়ি ফিরলে এসি", fontSize = 11.sp) }
                        )
                    }

                    OutlinedTextField(
                        value = ruleTitle,
                        onValueChange = { ruleTitle = it },
                        label = { Text("রুলের শিরোনাম (Title)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (ruleTitle.isNotBlank()) {
                            val triggerCond = if (selectedTrigger == "TIME") "সকাল ০৭:০০" else "বাড়ি ফিরলে"
                            val actDetail = if (selectedAction == "AC_POWER_ON") "স্মার্ট এসি চালু (২৪°C)" else "ফ্ল্যাশলাইট অন করো"
                            viewModel.addCustomRule(
                                title = ruleTitle,
                                triggerType = selectedTrigger,
                                triggerCondition = triggerCond,
                                actionType = selectedAction,
                                actionDetail = actDetail,
                                originalPrompt = rulePrompt
                            )
                            showAddRuleDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuraPrimary)
                ) {
                    Text("রুল তৈরি করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddRuleDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun CustomRuleCard(
    rule: CustomAutomationRule,
    onToggleEnabled: () -> Unit,
    onTestClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val iconVector: ImageVector = when (rule.actionType) {
        "FLASHLIGHT_ON" -> Icons.Default.FlashOn
        "AC_POWER_ON" -> Icons.Default.AcUnit
        "VOLUME_MUTE" -> Icons.Default.VolumeMute
        else -> Icons.Default.NotificationsActive
    }

    val iconColor = when (rule.actionType) {
        "FLASHLIGHT_ON" -> Color(0xFFF39C12)
        "AC_POWER_ON" -> CyanAccent
        "VOLUME_MUTE" -> Color(0xFF9B59B6)
        else -> EmeraldGreen
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_rule_card_${rule.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(iconColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "\"${rule.originalPrompt}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EmeraldGreen,
                        checkedTrackColor = EmeraldGreen.copy(alpha = 0.4f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Trigger & Action Details Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Trigger pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AuraPrimary.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (rule.triggerType == "TIME") Icons.Default.Schedule else Icons.Default.Home,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "যদি: ${rule.triggerCondition}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanAccent
                        )
                    }
                }

                // Action pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconColor.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "তাহলে: ${rule.actionDetail}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = iconColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Actions row: Test Trigger & Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ElevatedButton(
                    onClick = onTestClick,
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = iconColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("test_rule_${rule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Test Trigger",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("এখনই টেস্ট করুন (Test)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RoutineCard(
    routine: AutomationRoutine,
    onRunClick: () -> Unit
) {
    val isEmergency = routine.iconName == "sos"
    val iconVector: ImageVector = when (routine.iconName) {
        "wb_sunny" -> Icons.Default.WbSunny
        "bedtime" -> Icons.Default.Bedtime
        "work" -> Icons.Default.Work
        "sos" -> Icons.Default.Warning
        else -> Icons.Default.PlayArrow
    }

    val iconColor = when (routine.iconName) {
        "wb_sunny" -> Color(0xFFF39C12)
        "bedtime" -> Color(0xFF9B59B6)
        "work" -> Color(0xFF3498DB)
        "sos" -> AuraError
        else -> AuraPrimary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_card_${routine.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isEmergency) AuraError.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.banglaTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = routine.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            ElevatedButton(
                onClick = onRunClick,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = if (isEmergency) AuraError else AuraPrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Run",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("চালু", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
