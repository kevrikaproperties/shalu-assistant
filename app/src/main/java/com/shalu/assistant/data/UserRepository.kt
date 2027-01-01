package com.shalu.assistant.data

import com.google.firebase.auth.FirebaseUser
import java.util.Date

class UserRepository(private val firestore: FirestoreRepository = FirestoreRepository()) {
    suspend fun saveVerifiedUser(user: FirebaseUser, verifiedPhone: String) {
        require(!user.email.isNullOrBlank()) { "An email address is required." }
        require(verifiedPhone.isNotBlank()) { "Verified phone number is required." }
        firestore.saveUserProfile(user.uid, mapOf(
            "uid" to user.uid,
            "email" to user.email,
            "emailVerified" to user.isEmailVerified,
            "phoneNumber" to verifiedPhone,
            "phoneVerified" to true,
            "displayName" to user.displayName,
            "createdAt" to Date(),
            "updatedAt" to Date(),
            "accountStatus" to "active"
        ))
    }

    suspend fun getProfile(uid: String): Map<String, Any>? = firestore.getUserProfile(uid)
}
