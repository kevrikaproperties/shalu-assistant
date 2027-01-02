package com.shalu.assistant.data

import com.google.firebase.auth.FirebaseUser
import java.util.Date

class UserRepository(private val firestore: FirestoreRepository = FirestoreRepository()) {
    suspend fun saveVerifiedUser(user: FirebaseUser, verifiedPhone: String) {
        require(!user.email.isNullOrBlank()) { "An email address is required." }
        require(user.isEmailVerified) { "Verify the email address before saving the verified profile." }
        require(verifiedPhone.isNotBlank()) { "Verified phone number is required." }

        val existingCreatedAt = runCatching {
            firestore.getUserProfile(user.uid)?.get("createdAt")
        }.getOrNull()
        val now = Date()
        val profile = mutableMapOf<String, Any?>(
            "uid" to user.uid,
            "email" to user.email,
            "emailVerified" to true,
            "phoneNumber" to verifiedPhone,
            "phoneVerified" to true,
            "displayName" to user.displayName,
            "updatedAt" to now,
            "accountStatus" to "active"
        )
        profile["createdAt"] = existingCreatedAt ?: now
        firestore.saveUserProfile(user.uid, profile)
    }

    suspend fun getProfile(uid: String): Map<String, Any>? = firestore.getUserProfile(uid)
}
