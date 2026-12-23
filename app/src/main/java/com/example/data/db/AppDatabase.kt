package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AssistantDao
import com.example.data.model.AutomationRoutine
import com.example.data.model.ChatMessage
import com.example.data.model.CustomAutomationRule
import com.example.data.model.QuickContact
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [ChatMessage::class, QuickContact::class, AutomationRoutine::class, CustomAutomationRule::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun assistantDao(): AssistantDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aura_assistant_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Populate default routines, custom rules, and initial contacts
                            CoroutineScope(Dispatchers.IO).launch {
                                val dao = getDatabase(context).assistantDao()
                                prepopulateData(dao)
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun prepopulateData(dao: AssistantDao) {
            val defaultRoutines = listOf(
                AutomationRoutine(
                    id = 1,
                    title = "Morning Briefing",
                    banglaTitle = "সকালের ব্রিফিং ও প্রস্তুতি",
                    description = "শুভ সকাল বার্তা, ব্যাটারি চেক ও ভলিউম সক্রিয়করণ",
                    iconName = "wb_sunny",
                    actionsJson = """[{"type":"SPEAK","text":"শুভ সকাল! আপনার ফোন প্রস্তুত এবং ব্যাটারি চমৎকার অবস্থায় আছে। আজকের দিনটি সুন্দর কাটুক!"},{"type":"VOLUME_UP"},{"type":"FLASHLIGHT_OFF"}]""",
                    isSystemRoutine = true,
                    isEnabled = true
                ),
                AutomationRoutine(
                    id = 2,
                    title = "Night Sleep Routine",
                    banglaTitle = "রাতের রিলাক্স মোড",
                    description = "সাইলেন্ট মোড, ফ্ল্যাশলাইট বন্ধ ও শুভরাত্রি বার্তা",
                    iconName = "bedtime",
                    actionsJson = """[{"type":"VOLUME_MUTE"},{"type":"FLASHLIGHT_OFF"},{"type":"SPEAK","text":"শুভ রাত্রি! আপনার ফোন সাইলেন্ট মোডে রাখা হয়েছে। শান্তিময় ঘুম হোক।"}]""",
                    isSystemRoutine = true,
                    isEnabled = true
                ),
                AutomationRoutine(
                    id = 3,
                    title = "Work & Meeting Mode",
                    banglaTitle = "অফিস ও মিটিং মোড",
                    description = "ভলিউম ভাইব্রেশন মোড ও নীরব পরিবেশ",
                    iconName = "work",
                    actionsJson = """[{"type":"VOLUME_MUTE"},{"type":"VIBRATE","duration":200},{"type":"SPEAK","text":"মিটিং মোড চালু করা হয়েছে।"}]""",
                    isSystemRoutine = true,
                    isEnabled = true
                ),
                AutomationRoutine(
                    id = 4,
                    title = "Emergency SOS",
                    banglaTitle = "জরুরি এসওএস অ্যালার্ট",
                    description = "উচ্চ ভলিউম অ্যালার্ট এবং জরুরি নাম্বারে যোগাযোগ",
                    iconName = "sos",
                    actionsJson = """[{"type":"FLASHLIGHT_ON"},{"type":"VIBRATE","duration":1000},{"type":"SPEAK","text":"জরুরি মোড সক্রিয় করা হয়েছে!"}]""",
                    isSystemRoutine = true,
                    isEnabled = true
                )
            )
            dao.insertRoutines(defaultRoutines)

            // Initial custom IF-THEN automation rules requested by user
            val defaultCustomRules = listOf(
                CustomAutomationRule(
                    id = 1,
                    title = "সকাল ৭টায় লাইট অন",
                    triggerType = "TIME",
                    triggerCondition = "সকাল ০৭:০০",
                    actionType = "FLASHLIGHT_ON",
                    actionDetail = "ফ্ল্যাশলাইট অন করো",
                    originalPrompt = "যদি সকাল ৭টা বাজে, তাহলে লাইট অন করো",
                    isEnabled = true
                ),
                CustomAutomationRule(
                    id = 2,
                    title = "বাড়ি ফিরলে এসি চালু",
                    triggerType = "LOCATION_HOME",
                    triggerCondition = "বাড়ি ফিরলে",
                    actionType = "AC_POWER_ON",
                    actionDetail = "স্মার্ট এসি চালু (২৪°C)",
                    originalPrompt = "যদি আমি বাড়ি ফিরি, তাহলে এসি চালু করো",
                    isEnabled = true
                )
            )
            dao.insertCustomRules(defaultCustomRules)

            // Default initial contacts
            dao.insertContact(
                QuickContact(
                    id = 1,
                    name = "জরুরি সেবা (National SOS)",
                    banglaAlias = "জরুরি",
                    phoneNumber = "999",
                    isEmergencyContact = true
                )
            )
            dao.insertContact(
                QuickContact(
                    id = 2,
                    name = "মা (Ammu)",
                    banglaAlias = "মা",
                    phoneNumber = "01700000001",
                    isEmergencyContact = false
                )
            )
            dao.insertContact(
                QuickContact(
                    id = 3,
                    name = "বাবা (Abbu)",
                    banglaAlias = "বাবা",
                    phoneNumber = "01700000002",
                    isEmergencyContact = false
                )
            )
        }
    }
}
