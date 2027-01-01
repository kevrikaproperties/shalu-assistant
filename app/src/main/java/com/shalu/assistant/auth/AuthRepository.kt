package com.shalu.assistant.auth

import android.app.Activity
import android.content.Context
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class AuthRepository(context: Context, private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    private val prefs = context.applicationContext.getSharedPreferences("shalu_auth", Context.MODE_PRIVATE)
    val savedEmail: String? get() = prefs.getString("pending_email", null)
    val currentUser: FirebaseUser? get() = auth.currentUser

    suspend fun sendEmailSignInLink(email: String, hostingDomain: String, packageName: String) {
        require(email.isNotBlank()) { "Enter a valid email address." }
        require(hostingDomain.isNotBlank()) { "Firebase Hosting domain is not configured." }
        val settings = ActionCodeSettings.newBuilder()
            .setUrl("https://$hostingDomain/finishSignIn")
            .setHandleCodeInApp(true)
            .setAndroidPackageName(packageName, true, null)
            .build()
        auth.sendSignInLinkToEmail(email.trim(), settings).await()
        prefs.edit().putString("pending_email", email.trim()).apply()
    }

    fun isEmailSignInLink(link: String) = auth.isSignInWithEmailLink(link)

    suspend fun completeEmailSignIn(email: String, link: String): FirebaseUser {
        require(auth.isSignInWithEmailLink(link)) { "This is not a valid SHALU sign-in link." }
        return requireNotNull(auth.signInWithEmailLink(email.trim(), link).await().user)
    }

    fun startPhoneVerification(activity: Activity, phone: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks) {
        require(phone.startsWith("+")) { "Use international format, e.g. +919876543210." }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phone.trim()).setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity).setCallbacks(callbacks).build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun linkPhoneNumber(verificationId: String, code: String): FirebaseUser {
        val user = requireNotNull(auth.currentUser) { "Verify your email first." }
        val credential = PhoneAuthProvider.getCredential(verificationId, code.trim())
        val linked = user.linkWithCredential(credential).await().user
        return requireNotNull(linked).also {
            require(!it.phoneNumber.isNullOrBlank()) { "Phone verification did not complete." }
        }
    }

    suspend fun linkPhoneCredential(credential: PhoneAuthCredential): FirebaseUser {
        val user = requireNotNull(auth.currentUser) { "Verify your email first." }
        return requireNotNull(user.linkWithCredential(credential).await().user)
    }

    fun signOut() = auth.signOut()
}
