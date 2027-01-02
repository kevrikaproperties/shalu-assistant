package com.shalu.assistant.auth

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.*
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class AuthRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("shalu_auth", Context.MODE_PRIVATE)
    private val auth: FirebaseAuth? get() =
        if (FirebaseApp.getApps(app).isEmpty()) null else FirebaseAuth.getInstance()
    private fun requireAuth() = requireNotNull(auth) {
        "Firebase is not configured. Add your own app/google-services.json to enable sign-in."
    }
    val savedEmail: String? get() = prefs.getString("pending_email", null)
    val currentUser: FirebaseUser? get() = auth?.currentUser

    suspend fun createEmailPasswordAccount(email: String, password: String): FirebaseUser {
        require(email.isNotBlank()) { "Enter your email address." }
        require(password.length >= 6) { "Password must be at least 6 characters." }
        val user = requireNotNull(requireAuth().createUserWithEmailAndPassword(email.trim(), password).await().user)
        user.sendEmailVerification().await()
        requireAuth().signOut()
        return user
    }
    suspend fun sendEmailSignInLink(email: String, hostingDomain: String, packageName: String) {
        require(email.isNotBlank()) { "Enter a valid email address." }
        require(hostingDomain.isNotBlank() && !hostingDomain.startsWith("YOUR_")) {
            "Configure your Firebase Hosting domain first."
        }
        val settings = ActionCodeSettings.newBuilder()
            .setUrl("https://$hostingDomain/")
            .setHandleCodeInApp(true)
            .setAndroidPackageName(packageName, true, null).build()
        requireAuth().sendSignInLinkToEmail(email.trim(), settings).await()
        prefs.edit().putString("pending_email", email.trim()).apply()
    }
    suspend fun signInWithEmailPassword(email: String, password: String): FirebaseUser {
        require(email.isNotBlank()) { "Enter your email address." }
        require(password.isNotBlank()) { "Enter your password." }
        val user = requireNotNull(requireAuth().signInWithEmailAndPassword(email.trim(), password).await().user)
        if (!com.shalu.assistant.BuildConfig.DEBUG) {
            require(user.isEmailVerified) { "Please verify your email from your inbox, then sign in again." }
        }
        return user
    }
    suspend fun completeEmailSignIn(email: String, link: String): FirebaseUser {
        val firebase = requireAuth()
        require(firebase.isSignInWithEmailLink(link)) { "Invalid SHALU sign-in link." }
        return requireNotNull(firebase.signInWithEmailLink(email.trim(), link).await().user)
    }
    fun startPhoneVerification(activity: Activity, phone: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks) {
        require(phone.startsWith("+")) { "Use international format, e.g. +919876543210." }
        PhoneAuthProvider.verifyPhoneNumber(
            PhoneAuthOptions.newBuilder(requireAuth()).setPhoneNumber(phone.trim())
                .setTimeout(60L, TimeUnit.SECONDS).setActivity(activity).setCallbacks(callbacks).build()
        )
    }
    suspend fun linkPhoneNumber(id: String, code: String): FirebaseUser {
        val user = requireNotNull(requireAuth().currentUser) { "Verify your email first." }
        return requireNotNull(user.linkWithCredential(
            PhoneAuthProvider.getCredential(id, code.trim())
        ).await().user)
    }
    suspend fun linkPhoneCredential(credential: PhoneAuthCredential): FirebaseUser {
        val user = requireNotNull(requireAuth().currentUser) { "Verify your email first." }
        return requireNotNull(user.linkWithCredential(credential).await().user)
    }
    fun signOut() { auth?.signOut() }
}
