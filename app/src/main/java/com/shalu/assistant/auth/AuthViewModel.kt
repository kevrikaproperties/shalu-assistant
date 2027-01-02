package com.shalu.assistant.auth

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.shalu.assistant.data.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val phone: String = "",
    val verificationId: String? = null,
    val emailLinkSent: Boolean = false,
    val emailVerified: Boolean = false,
    val phoneCodeSent: Boolean = false,
    val authenticated: Boolean = false,
    val loading: Boolean = false,
    val message: String = ""
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val users: UserRepository = UserRepository()
) : ViewModel() {
    private val existingUser = repository.currentUser
    private val _state = MutableStateFlow(AuthUiState(
        email = existingUser?.email ?: repository.savedEmail.orEmpty(),
        phone = existingUser?.phoneNumber.orEmpty(),
        emailVerified = existingUser?.isEmailVerified == true,
        authenticated = existingUser?.phoneNumber != null
    ))
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun updateEmail(value: String) { _state.value = _state.value.copy(email = value) }
    fun updatePassword(value: String) { _state.value = _state.value.copy(password = value) }

    fun createEmailPasswordAccount() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.createEmailPasswordAccount(_state.value.email, _state.value.password) }
                .onSuccess { user -> _state.value = _state.value.copy(loading = false,
                    email = user.email.orEmpty(), password = "",
                    message = "Verification email sent. Verify it, then sign in here with your email and password.") }
                .onFailure { _state.value = _state.value.copy(loading = false, message = firebaseError(it)) }
        }
    }

    fun signInWithEmailPassword() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.signInWithEmailPassword(_state.value.email, _state.value.password) }
                .onSuccess { user -> _state.value = _state.value.copy(loading = false,
                    email = user.email.orEmpty(), emailVerified = user.isEmailVerified,
                    message = "Email/password sign-in successful. Now verify your mobile number.") }
                .onFailure { e -> _state.value = _state.value.copy(loading = false, message = firebaseError(e)) }
        }
    }

    private fun firebaseError(e: Throwable): String {
        val authError = e as? com.google.firebase.auth.FirebaseAuthException
        return if (authError != null) "${authError.errorCode}: ${authError.localizedMessage ?: "Firebase Auth failed"}"
        else (e.localizedMessage ?: "Authentication failed.")
    }
    fun updatePhone(value: String) { _state.value = _state.value.copy(phone = value) }

    fun sendEmailLink(hostingDomain: String, packageName: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.sendEmailSignInLink(_state.value.email, hostingDomain, packageName) }
                .onSuccess { _state.value = _state.value.copy(loading = false, emailLinkSent = true,
                    message = "Email sign-in link sent. Open your email and tap the SHALU link.") }
                .onFailure { _state.value = _state.value.copy(loading = false, message = firebaseError(it)) }
        }
    }

    fun completeEmailLink(link: String) {
        val email = _state.value.email.ifBlank { repository.savedEmail.orEmpty() }
        if (email.isBlank()) {
            _state.value = _state.value.copy(message = "Enter the email used to request the sign-in link.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.completeEmailSignIn(email, link) }
                .onSuccess { _state.value = _state.value.copy(loading = false, email = it.email.orEmpty(),
                    emailVerified = it.isEmailVerified, message = "Email verified. Now verify your mobile number.") }
                .onFailure { _state.value = _state.value.copy(loading = false, message = firebaseError(it)) }
        }
    }

    fun sendPhoneOtp(activity: Activity) {
        val phone = _state.value.phone.trim()
        if (!phone.startsWith("+")) {
            _state.value = _state.value.copy(message = "Use international format, e.g. +919876543210.")
            return
        }
        _state.value = _state.value.copy(loading = true, message = "")
        try {
            repository.startPhoneVerification(activity, phone, object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    viewModelScope.launch { linkPhoneCredential(credential) }
                }
                override fun onVerificationFailed(e: FirebaseException) {
                    _state.value = _state.value.copy(loading = false, message = e.localizedMessage ?: "Phone verification failed.")
                }
                override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                    _state.value = _state.value.copy(loading = false, verificationId = id,
                        phoneCodeSent = true, message = "SMS code sent.")
                }
            })
        } catch (e: Exception) {
            _state.value = _state.value.copy(loading = false, message = e.localizedMessage ?: "Could not start verification.")
        }
    }

    fun verifySmsCode(code: String) {
        val id = _state.value.verificationId
        if (id.isNullOrBlank() || code.length != 6) {
            _state.value = _state.value.copy(message = "Enter the six-digit SMS code.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.linkPhoneNumber(id, code) }
                .onSuccess { finishAccount(it.phoneNumber.orEmpty()) }
                .onFailure { _state.value = _state.value.copy(loading = false,
                    message = it.localizedMessage ?: "Incorrect or expired code.") }
        }
    }

    private suspend fun linkPhoneCredential(credential: PhoneAuthCredential) {
        _state.value = _state.value.copy(loading = true, message = "")
        runCatching { repository.linkPhoneCredential(credential) }
            .onSuccess { finishAccount(it.phoneNumber.orEmpty()) }
            .onFailure { _state.value = _state.value.copy(loading = false,
                message = it.localizedMessage ?: "Could not link this phone number.") }
    }

    private suspend fun finishAccount(phone: String) {
        val user = repository.currentUser
        if (user == null) {
            _state.value = _state.value.copy(loading = false, message = "Please sign in again.")
            return
        }
        runCatching { user.getIdToken(true).await(); users.saveVerifiedUser(user, phone) }
            .onSuccess { _state.value = _state.value.copy(loading = false, authenticated = true,
                emailVerified = true, phoneCodeSent = false,
                message = "Email and phone verified. SHALU Personal is ready.") }
            .onFailure { _state.value = _state.value.copy(loading = false,
                message = it.localizedMessage ?: "Could not save user profile.") }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                        val repository = AuthRepository(context.applicationContext)
                        return AuthViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }

    fun signOut() {
        repository.signOut()
        _state.value = AuthUiState()
    }
}
