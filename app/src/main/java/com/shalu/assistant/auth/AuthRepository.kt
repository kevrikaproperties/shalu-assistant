package com.shalu.assistant.auth

import android.app.Activity
import android.content.Context
import android.util.Patterns
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class AuthRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("shalu_auth", Context.MODE_PRIVATE)
    private val auth: FirebaseAuth?
        get() = if (FirebaseApp.getApps(app).isEmpty()) null else FirebaseAuth.getInstance()

    private fun requireAuth(): FirebaseAuth = requireNotNull(auth) {
        "Firebase is not configured. Check the app's Firebase project configuration."
    }

    val savedEmail: String? get() = prefs.getString("pending_email", null)
    val currentUser: FirebaseUser? get() = auth?.currentUser

    private fun validateEmail(email: String): String {
        val normalized = email.trim()
        require(Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            "Enter a valid email address."
        }
        return normalized
    }

    private fun isQuotaError(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any {
            val message = it.localizedMessage.orEmpty()
            val code = (it as? com.google.firebase.auth.FirebaseAuthException)?.errorCode.orEmpty()
            code.contains("TOO_MANY_REQUESTS", true) || code.contains("QUOTA", true) ||
                message.contains("quota", true) || message.contains("too many requests", true)
        }

    suspend fun createEmailPasswordAccount(email: String, password: String): FirebaseUser {
        val normalized = validateEmail(email)
        require(password.length >= 6) { "Password must be at least 6 characters." }
        val firebase = requireAuth()
        val user = requireNotNull(
            firebase.createUserWithEmailAndPassword(normalized, password).await().user
        )
        prefs.edit().putString("pending_email", normalized).apply()
        try {
            try {
                user.sendEmailVerification().await()
            } catch (error: Exception) {
                val message = if (isQuotaError(error)) {
                    "Account created successfully, but Firebase temporarily limited verification emails. Do not create another account. Wait for the email quota to reset, then sign in and request verification again."
                } else {
                    "Account created successfully, but the verification email could not be sent. Sign in and try sending the verification email again."
                }
                throw IllegalStateException(message, error)
            }
        } finally {
            // Never leave a newly created, unverified account session active.
            firebase.signOut()
        }
        return user
    }

    suspend fun signInWithEmailPassword(email: String, password: String): FirebaseUser {
        val normalized = validateEmail(email)
        require(password.isNotBlank()) { "Enter your password." }
        val firebase = requireAuth()
        prefs.edit().putString("pending_email", normalized).apply()
        val signedIn = requireNotNull(
            firebase.signInWithEmailAndPassword(normalized, password).await().user
        )
        // Refresh cached email-verification status. This never sends an email link.
        signedIn.reload().await()
        return firebase.currentUser ?: signedIn
    }

    suspend fun refreshCurrentUser(): FirebaseUser? {
        val firebase = requireAuth()
        val user = firebase.currentUser ?: return null
        user.reload().await()
        return firebase.currentUser
    }

    suspend fun resendEmailVerification() {
        val user = requireNotNull(requireAuth().currentUser) {
            "Sign in with your email and password before requesting a verification email."
        }
        user.reload().await()
        if (!user.isEmailVerified) user.sendEmailVerification().await()
    }

    suspend fun sendPasswordResetEmail(email: String) {
        val normalized = validateEmail(email)
        prefs.edit().putString("pending_email", normalized).apply()
        requireAuth().sendPasswordResetEmail(normalized).await()
    }

    fun startPhoneVerification(
        activity: Activity,
        phone: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
    ) {
        require(phone.matches(Regex("^\\+[1-9]\\d{7,14}$"))) {
            "Enter a valid international mobile number, e.g. +919876543210."
        }
        val firebase = requireAuth()
        val user = requireNotNull(firebase.currentUser) { "Sign in with email and password first." }
        require(user.isEmailVerified) { "Verify your email before verifying your mobile number." }
        PhoneAuthProvider.verifyPhoneNumber(
            PhoneAuthOptions.newBuilder(firebase)
                .setPhoneNumber(phone.trim())
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
                .build()
        )
    }

    suspend fun linkPhoneCredential(credential: PhoneAuthCredential): FirebaseUser {
        val user = requireNotNull(requireAuth().currentUser) { "Please sign in again." }
        user.reload().await()
        require(user.isEmailVerified) { "Verify your email before verifying your mobile number." }
        return requireNotNull(user.linkWithCredential(credential).await().user)
    }

    fun signOut() { auth?.signOut() }
}
