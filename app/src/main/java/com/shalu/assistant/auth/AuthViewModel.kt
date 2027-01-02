package com.shalu.assistant.auth

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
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
    val emailPasswordSignedIn: Boolean = false,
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
    private val _state = MutableStateFlow(
        AuthUiState(
            email = existingUser?.email ?: repository.savedEmail.orEmpty(),
            phone = existingUser?.phoneNumber.orEmpty(),
            emailPasswordSignedIn = existingUser != null,
            emailVerified = existingUser?.isEmailVerified == true,
            authenticated = existingUser?.let {
                it.isEmailVerified && !it.phoneNumber.isNullOrBlank()
            } == true
        )
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()
    private var phoneLinkInProgress = false

    init {
        if (existingUser != null) {
            viewModelScope.launch {
                runCatching { repository.refreshCurrentUser() }
                    .onSuccess { user ->
                        _state.value = _state.value.copy(
                            email = user?.email ?: _state.value.email,
                            phone = user?.phoneNumber.orEmpty(),
                            emailPasswordSignedIn = user != null,
                            emailVerified = user?.isEmailVerified == true,
                            authenticated = user?.let {
                                it.isEmailVerified && !it.phoneNumber.isNullOrBlank()
                            } == true
                        )
                    }
            }
        }
    }

    fun updateEmail(value: String) { _state.value = _state.value.copy(email = value) }
    fun updatePassword(value: String) { _state.value = _state.value.copy(password = value) }
    fun updatePhone(value: String) { _state.value = _state.value.copy(phone = value) }

    fun createEmailPasswordAccount() {
        val email = _state.value.email
        val password = _state.value.password
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.createEmailPasswordAccount(email, password) }
                .onSuccess { user ->
                    _state.value = _state.value.copy(
                        loading = false, email = user.email.orEmpty(), password = "",
                        emailPasswordSignedIn = false, emailVerified = false,
                        message = "Account created and verification email sent. Check your inbox, then sign in here with your password."
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                }
        }
    }

    fun signInWithEmailPassword() {
        val email = _state.value.email
        val password = _state.value.password
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.signInWithEmailPassword(email, password) }
                .onSuccess { user ->
                    val verified = user.isEmailVerified
                    val phone = user.phoneNumber.orEmpty()
                    _state.value = _state.value.copy(
                        loading = false, email = user.email.orEmpty(), password = "",
                        emailPasswordSignedIn = true, emailVerified = verified, phone = phone,
                        authenticated = verified && phone.isNotBlank(),
                        message = if (verified) {
                            if (phone.isBlank()) "Email verified. Now verify your mobile number."
                            else "Sign-in successful."
                        } else {
                            "Password sign-in successful. Verify your email, then tap 'I've verified my email' below. No email-link sign-in is used."
                        }
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                }
        }
    }

    fun refreshEmailVerification() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.refreshCurrentUser() }
                .onSuccess { user ->
                    if (user == null) {
                        _state.value = _state.value.copy(
                            loading = false, emailPasswordSignedIn = false,
                            message = "Your session ended. Sign in again with your email and password."
                        )
                    } else {
                        val verified = user.isEmailVerified
                        val phone = user.phoneNumber.orEmpty()
                        _state.value = _state.value.copy(
                            loading = false, email = user.email.orEmpty(), phone = phone,
                            emailPasswordSignedIn = true, emailVerified = verified,
                            authenticated = verified && phone.isNotBlank(),
                            message = if (verified) {
                                if (phone.isBlank()) "Email verified. Now verify your mobile number."
                                else "Email verification confirmed."
                            } else {
                                "Email is not verified yet. Open the verification email, then check again."
                            }
                        )
                    }
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                }
        }
    }

    fun resendEmailVerification() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.resendEmailVerification() }
                .onSuccess {
                    _state.value = _state.value.copy(
                        loading = false,
                        message = "Verification email request completed. Check your inbox and spam folder."
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                }
        }
    }

    fun sendPasswordResetEmail() {
        val email = _state.value.email
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = "")
            runCatching { repository.sendPasswordResetEmail(email) }
                .onSuccess {
                    _state.value = _state.value.copy(
                        loading = false,
                        message = "Password reset email sent. Open it to set a password, then return and sign in."
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                }
        }
    }

    private fun firebaseError(error: Throwable): String {
        val chain = generateSequence(error) { it.cause }.toList()
        val authError = chain.filterIsInstance<FirebaseAuthException>().firstOrNull()
        val code = authError?.errorCode.orEmpty()
        val detail = error.localizedMessage ?: authError?.localizedMessage ?: "Authentication failed."
        return when {
            error is IllegalStateException &&
                error.message?.startsWith("Account created successfully") == true ->
                error.message ?: detail
            code.contains("TOO_MANY_REQUESTS", true) || code.contains("QUOTA", true) ||
                chain.any { it.localizedMessage.orEmpty().contains("quota", true) } ->
                "Firebase temporarily limited email/SMS verification requests. Email/password sign-in does not send a sign-in link. Wait for the quota to reset before requesting another verification email or SMS."
            code.contains("EMAIL_ALREADY_IN_USE", true) ->
                "This email already has a SHALU account. Use Sign in with Email / Password instead of creating another account."
            code.contains("INVALID_EMAIL", true) -> "Enter a valid email address."
            code.contains("WEAK_PASSWORD", true) -> "Choose a password with at least 6 characters."
            code.contains("USER_NOT_FOUND", true) || code.contains("WRONG_PASSWORD", true) ||
                code.contains("INVALID_CREDENTIAL", true) ->
                "Email or password is incorrect. Check both fields and try again."
            code.contains("NETWORK", true) ->
                "Network connection failed. Check your internet connection and try again."
            else -> detail
        }
    }

    fun sendPhoneOtp(activity: Activity) {
        if (!_state.value.emailVerified) {
            _state.value = _state.value.copy(message = "Verify your email before requesting an SMS code.")
            return
        }
        val phone = _state.value.phone.trim()
        if (!phone.matches(Regex("^\\+[1-9]\\d{7,14}$"))) {
            _state.value = _state.value.copy(message = "Enter a valid international mobile number, e.g. +919876543210.")
            return
        }
        _state.value = _state.value.copy(loading = true, message = "")
        try {
            repository.startPhoneVerification(
                activity, phone,
                object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        viewModelScope.launch { linkPhoneCredential(credential) }
                    }
                    override fun onVerificationFailed(error: FirebaseException) {
                        _state.value = _state.value.copy(loading = false, message = firebaseError(error))
                    }
                    override fun onCodeSent(
                        id: String, token: PhoneAuthProvider.ForceResendingToken
                    ) {
                        _state.value = _state.value.copy(
                            loading = false, verificationId = id, phoneCodeSent = true,
                            message = "SMS code sent. Enter the six-digit code."
                        )
                    }
                    override fun onCodeAutoRetrievalTimeOut(id: String) {
                        if (!_state.value.authenticated) {
                            _state.value = _state.value.copy(
                                loading = false, verificationId = id, phoneCodeSent = true,
                                message = "Automatic SMS detection timed out. Enter the code from your messages."
                            )
                        }
                    }
                }
            )
        } catch (error: Exception) {
            _state.value = _state.value.copy(loading = false, message = firebaseError(error))
        }
    }

    fun changePhoneNumber() {
        phoneLinkInProgress = false
        _state.value = _state.value.copy(
            phoneCodeSent = false,
            verificationId = null,
            message = "Update your mobile number, then request a new SMS code."
        )
    }

    fun verifySmsCode(code: String) {
        val id = _state.value.verificationId
        if (id.isNullOrBlank() || !code.matches(Regex("^\\d{6}$"))) {
            _state.value = _state.value.copy(message = "Enter the six-digit SMS code.")
            return
        }
        val credential = runCatching { PhoneAuthProvider.getCredential(id, code.trim()) }
            .getOrElse {
                _state.value = _state.value.copy(loading = false, message = firebaseError(it))
                return
            }
        viewModelScope.launch { linkPhoneCredential(credential) }
    }

    private suspend fun linkPhoneCredential(credential: PhoneAuthCredential) {
        if (phoneLinkInProgress || _state.value.authenticated) return
        phoneLinkInProgress = true
        _state.value = _state.value.copy(loading = true, message = "")
        try {
            val user = repository.linkPhoneCredential(credential)
            finishAccount(user.phoneNumber.orEmpty())
        } catch (error: Exception) {
            phoneLinkInProgress = false
            _state.value = _state.value.copy(loading = false, message = firebaseError(error))
        }
    }

    private suspend fun finishAccount(phone: String) {
        val user = repository.currentUser
        if (user == null) {
            phoneLinkInProgress = false
            _state.value = _state.value.copy(
                loading = false,
                message = "Phone verification completed, but the sign-in session ended. Sign in again."
            )
            return
        }
        val profileSave = runCatching {
            user.getIdToken(true).await()
            users.saveVerifiedUser(user, phone)
        }
        phoneLinkInProgress = false
        _state.value = _state.value.copy(
            loading = false, email = user.email.orEmpty(), phone = phone,
            emailPasswordSignedIn = true, emailVerified = user.isEmailVerified,
            phoneCodeSent = false, verificationId = null,
            authenticated = user.isEmailVerified && phone.isNotBlank(),
            message = if (profileSave.isSuccess) {
                "Email and mobile verified. SHALU Personal is ready."
            } else {
                "Mobile verified. SHALU is ready; cloud profile sync is pending and will retry when possible."
            }
        )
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
        phoneLinkInProgress = false
        _state.value = AuthUiState(email = repository.savedEmail.orEmpty())
    }
}
