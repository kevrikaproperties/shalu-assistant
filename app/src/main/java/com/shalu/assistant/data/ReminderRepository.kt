package com.shalu.assistant.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ReminderRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = ShaluDatabase.get(appContext).reminderDao()

    fun observe(): Flow<List<ReminderEntity>> = dao.observeAll()
    suspend fun add(title: String, dueAtMillis: Long, mood: String = ""): Long =
        dao.insert(ReminderEntity(title = title, dueAtMillis = dueAtMillis, mood = mood))
    suspend fun complete(id: Long) = dao.complete(id)
    suspend fun delete(id: Long) = dao.delete(id)

    // Local Room is the source of truth. When Firebase is configured and signed in,
    // pull remote rows then upload local rows. All network failures are handled by the caller.
    suspend fun syncToCloud() {
        if (FirebaseApp.getApps(appContext).isEmpty()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val collection = FirebaseFirestore.getInstance()
            .collection("users").document(user.uid).collection("reminders")

        val remoteRows = collection.get().await().documents.mapNotNull { doc ->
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
        if (remoteRows.isNotEmpty()) dao.upsertAll(remoteRows)

        dao.changedSince(0L).forEach { item ->
            collection.document(item.id.toString()).set(
                mapOf(
                    "title" to item.title,
                    "dueAtMillis" to item.dueAtMillis,
                    "mood" to item.mood,
                    "completed" to item.completed,
                    "updatedAtMillis" to item.updatedAtMillis
                )
            ).await()
        }
    }
}
