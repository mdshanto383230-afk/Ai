package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Chat messages history between the user and Aura AI assistant
 */
@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String, // "user", "aura", "system"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String? = null, // e.g., "CALL", "SMS", "FLASHLIGHT_ON", etc.
    val actionPayload: String? = null,
    val actionSuccess: Boolean? = null
)

/**
 * Saved quick contacts for voice-controlled calling and messaging
 */
@Entity(tableName = "quick_contacts")
data class QuickContact(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val banglaAlias: String = "", // e.g. "মা", "বাবা", "ভাই", "অফিস"
    val phoneNumber: String,
    val isEmergencyContact: Boolean = false,
    val callCount: Int = 0
)

/**
 * Automation routine definition
 */
@Entity(tableName = "automation_routines")
data class AutomationRoutine(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val banglaTitle: String,
    val description: String,
    val iconName: String, // e.g. "wb_sunny", "bedtime", "work", "sos"
    val actionsJson: String, // JSON list of actions: [{"type":"FLASHLIGHT_ON"}, {"type":"VOLUME_MUTE"}, etc.]
    val isSystemRoutine: Boolean = true,
    val isEnabled: Boolean = true
)

/**
 * Custom If-Then Automation Rule:
 * e.g., 'যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো' বা 'যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো'
 */
@Entity(tableName = "custom_automation_rules")
data class CustomAutomationRule(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val triggerType: String, // "TIME", "LOCATION_HOME", "LOCATION_WORK", "BATTERY_LOW", "VOICE"
    val triggerCondition: String, // "সকাল ৭:০০", "বাড়ি ফিরলে", "অফিসে গেলে", "ব্যাটারি < ২০%"
    val actionType: String, // "FLASHLIGHT_ON", "AC_POWER_ON", "VOLUME_MUTE", "VOLUME_NORMAL", "SPEAK_ALERT", "SEND_SMS"
    val actionDetail: String, // "ফ্ল্যাশলাইট অন", "স্মার্ট এসি চালু (২৪°C)", "সাইলেন্ট মোড", etc.
    val originalPrompt: String,
    val isEnabled: Boolean = true,
    val lastTriggeredTime: Long = 0
)

