package com.shalu.assistant.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class FirestoreRepository {
    // Lazy so the app can launch and use Room before google-services.json is installed.
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    suspend fun saveUserProfile(uid: String, profile: Map<String, Any?>) {
        require(uid.isNotBlank()) { "A signed-in user is required." }
        db.collection("users").document(uid)
            .set(profile.filterValues { it != null }, SetOptions.merge()).await()
    }

    suspend fun getUserProfile(uid: String): Map<String, Any>? {
        require(uid.isNotBlank()) { "A signed-in user is required." }
        return db.collection("users").document(uid).get().await().data
    }
}
