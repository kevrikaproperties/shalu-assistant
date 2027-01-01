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

    suspend fun add(title: String, dueAtMillis: Long, mood: String = "", dailyRepeat: Boolean = false): Long =
        reminders.insert(ReminderEntity(title = title, dueAtMillis = dueAtMillis, mood = mood, dailyRepeat = dailyRepeat))
    suspend fun complete(id: Long) = reminders.complete(id)
    suspend fun delete(id: Long) {
        // Keep a local tombstone so an offline delete cannot be resurrected by the next cloud pull.
        reminders.softDelete(id)
        syncToCloud()
    }
    suspend fun addMood(mood: String, response: String): Long =
        moods.insert(MoodEntryEntity(mood = mood, response = response))

    // Local Room is the source of truth. Newer timestamps win during best-effort cloud merge.
    suspend fun syncToCloud() {
        if (FirebaseApp.getApps(appContext).isEmpty()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        user.getIdToken(true).await()
        val root = FirebaseFirestore.getInstance().collection("users").document(user.uid)
        val reminderCollection = root.collection("reminders")

        reminderCollection.get().await().documents.forEach { doc ->
            val id = doc.id.toLongOrNull() ?: return@forEach
            val title = doc.getString("title") ?: return@forEach
            val remote = ReminderEntity(
                id = id,
                title = title,
                dueAtMillis = doc.getLong("dueAtMillis") ?: 0L,
                mood = doc.getString("mood").orEmpty(),
                completed = doc.getBoolean("completed") ?: false,
                updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L,
                dailyRepeat = doc.getBoolean("dailyRepeat") ?: false,
                deletedAtMillis = doc.getLong("deletedAtMillis")
            )
            val local = reminders.findById(id)
            if (local == null || remote.updatedAtMillis > local.updatedAtMillis) {
                reminders.insert(remote)
            }
        }
        reminders.changedSince(0L).forEach { item ->
            reminderCollection.document(item.id.toString()).set(
                mapOf(
                    "title" to item.title,
                    "dueAtMillis" to item.dueAtMillis,
                    "mood" to item.mood,
                    "completed" to item.completed,
                    "dailyRepeat" to item.dailyRepeat,
                    "deletedAtMillis" to item.deletedAtMillis,
                    "updatedAtMillis" to item.updatedAtMillis
                )
            ).await()
        }

        val moodCollection = root.collection("mood_checkins")
        moodCollection.get().await().documents.forEach { doc ->
            val id = doc.id.toLongOrNull() ?: return@forEach
            val mood = doc.getString("mood") ?: return@forEach
            val remote = MoodEntryEntity(
                id = id,
                mood = mood,
                response = doc.getString("response").orEmpty(),
                createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
            )
            val local = moods.findById(id)
            if (local == null || remote.createdAtMillis > local.createdAtMillis) {
                moods.insert(remote)
            }
        }
        moods.getAll().forEach { entry ->
            moodCollection.document(entry.id.toString()).set(
                mapOf(
                    "mood" to entry.mood,
                    "response" to entry.response,
                    "createdAtMillis" to entry.createdAtMillis
                )
            ).await()
        }
    }
}
