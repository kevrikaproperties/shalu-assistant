package com.shalu.assistant.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ReminderRepository(context: Context) {
    private val dao = ShaluDatabase.get(context).reminderDao()
    fun observe(): Flow<List<ReminderEntity>> = dao.observeAll()

    suspend fun add(title: String, dueAtMillis: Long, mood: String = ""): Long =
        dao.insert(ReminderEntity(title = title, dueAtMillis = dueAtMillis, mood = mood))

    suspend fun complete(id: Long) = dao.complete(id)
    suspend fun delete(id: Long) = dao.delete(id)

    // Local Room is the source of truth. Cloud sync is best-effort and safely skipped
    // until google-services.json/Firebase sign-in are configured.
    suspend fun syncToCloud() {
        if (FirebaseApp.getApps(null).isEmpty()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val firestore = FirebaseFirestore.getInstance()
        dao.changedSince(0L).forEach { item ->
            firestore.collection("users").document(user.uid)
                .collection("reminders").document(item.id.toString())
                .set(mapOf(
                    "title" to item.title,
                    "dueAtMillis" to item.dueAtMillis,
                    "mood" to item.mood,
                    "completed" to item.completed,
                    "updatedAtMillis" to item.updatedAtMillis
                )).await()
        }
    }
}
