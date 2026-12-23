package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AutomationRoutine
import com.example.data.model.ChatMessage
import com.example.data.model.QuickContact
import kotlinx.coroutines.flow.Flow

@Dao
interface AssistantDao {
    // Chat messages
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage): Long

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun getMessageCount(): Int

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatHistory()

    // Quick Contacts
    @Query("SELECT * FROM quick_contacts ORDER BY callCount DESC, name ASC")
    fun getAllContacts(): Flow<List<QuickContact>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: QuickContact): Long

    @Update
    suspend fun updateContact(contact: QuickContact)

    @Delete
    suspend fun deleteContact(contact: QuickContact)

    @Query("SELECT * FROM quick_contacts WHERE LOWER(name) LIKE '%' || LOWER(:query) || '%' OR banglaAlias LIKE '%' || :query || '%' LIMIT 1")
    suspend fun findContactByQuery(query: String): QuickContact?

    @Query("SELECT * FROM quick_contacts WHERE isEmergencyContact = 1 LIMIT 1")
    suspend fun getEmergencyContact(): QuickContact?

    // Automation Routines
    @Query("SELECT * FROM automation_routines ORDER BY id ASC")
    fun getAllRoutines(): Flow<List<AutomationRoutine>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: AutomationRoutine): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRoutines(routines: List<AutomationRoutine>)

    @Update
    suspend fun updateRoutine(routine: AutomationRoutine)

    @Delete
    suspend fun deleteRoutine(routine: AutomationRoutine)

    @Query("SELECT COUNT(*) FROM automation_routines")
    suspend fun getRoutineCount(): Int

    // Custom Automation Rules (IF-THEN)
    @Query("SELECT * FROM custom_automation_rules ORDER BY id DESC")
    fun getAllCustomRules(): Flow<List<com.example.data.model.CustomAutomationRule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomRule(rule: com.example.data.model.CustomAutomationRule): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCustomRules(rules: List<com.example.data.model.CustomAutomationRule>)

    @Update
    suspend fun updateCustomRule(rule: com.example.data.model.CustomAutomationRule)

    @Delete
    suspend fun deleteCustomRule(rule: com.example.data.model.CustomAutomationRule)
}
