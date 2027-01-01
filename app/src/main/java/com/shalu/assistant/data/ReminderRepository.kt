package com.shalu.assistant.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ReminderRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = ShaluDatabase.get(appContext)
    private val reminders = db.reminderDao()
    private val moods = db.moodDao()

    fun observe(): Flow<List<ReminderEntity>> = reminders.observeAll()
    fun observeMoods(): Flow<List<MoodEntryEntity>> = moods.observeAll()

    suspend fun add(title: String, dueAtMillis: Long, mood: String = ""): Long =
        reminders.insert(ReminderEntity(title = title, dueAtMillis = dueAtMillis, mood = mood))
    suspend fun complete(id: Long) = reminders.complete(id)
    suspend fun delete(id: Long) = reminders.delete(id)
    suspend fun addMood(mood: String, response: String): Long =
        moods.insert(MoodEntryEntity(mood = mood, response = response))

    // Room remains the source of truth; cloud sync is skipped until Firebase is configured.
    suspend fun syncToCloud() {
        if (FirebaseApp.getApps(appContext).isEmpty()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val root = FirebaseFirestore.getInstance().collection("users").document(user.uid)
        val reminderCollection = root.collection("reminders")
        val remoteReminders = reminderCollection.get().await().documents.mapNotNull { doc ->
            val id = doc.id.toLongOrNull() ?: return@mapNotNull null
            val title = doc.getString("title") ?: return@mapNotNull null
            ReminderEntity(
                id = id,
                title = title,
                dueAtMillis = doc.getLong("dueAtMillis") ?: 0L,
                mood = doc.getString("mood").orEmpty(),
                completed = doc.getBoolean("completed") ?: false,
                updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
            )
        }
        if (remoteReminders.isNotEmpty()) reminders.upsertAll(remoteReminders)
        reminders.changedSince(0L).forEach { item ->
            reminderCollection.document(item.id.toString()).set(
                mapOf(
                    "title" to item.title,
                    "dueAtMillis" to item.dueAtMillis,
                    "mood" to item.mood,
                    "completed" to item.completed,
                    "updatedAtMillis" to item.updatedAtMillis
                )
            ).await()
        }

        val moodCollection = root.collection("mood_checkins")
        val remoteMoods = moodCollection.get().await().documents.mapNotNull { doc ->
            val id = doc.id.toLongOrNull() ?: return@mapNotNull null
            val mood = doc.getString("mood") ?: return@mapNotNull null
            MoodEntryEntity(
                id = id,
                mood = mood,
                response = doc.getString("response").orEmpty(),
                createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
            )
        }
        if (remoteMoods.isNotEmpty()) moods.upsertAll(remoteMoods)
        moods.observeAll()
        // Upload locally stored mood entries. IDs are stable Room row IDs for this installation.
        val moodSnapshot = db.query("SELECT * FROM mood_entries", null)
        moodSnapshot.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow("id")
            val moodCol = cursor.getColumnIndexOrThrow("mood")
            val responseCol = cursor.getColumnIndexOrThrow("response")
            val timeCol = cursor.getColumnIndexOrThrow("createdAtMillis")
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                moodCollection.document(id.toString()).set(
                    mapOf(
                        "mood" to cursor.getString(moodCol),
                        "response" to cursor.getString(responseCol),
                        "createdAtMillis" to cursor.getLong(timeCol)
                    )
                ).await()
            }
        }
    }
}
