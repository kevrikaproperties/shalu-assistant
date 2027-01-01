package com.shalu.assistant.ui.auth

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.shalu.assistant.R
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shalu.assistant.auth.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    hostingDomain: String,
    emailLink: String? = null,
    onAuthenticated: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(emailLink) {
        if (!emailLink.isNullOrBlank()) viewModel.completeEmailLink(emailLink)
    }
    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }

    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(painter = painterResource(R.drawable.ic_shalu_launcher), contentDescription = "SHALU logo", modifier = Modifier.size(88.dp))
        Text("SHALU", style = MaterialTheme.typography.headlineMedium)
        Text("Your personal assistant • உங்களுக்கான துணை", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
        Text("Email verification uses a secure sign-in link, not an email OTP.")
        OutlinedTextField(
            value = state.email, onValueChange = viewModel::updateEmail,
            label = { Text("Email address") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { viewModel.sendEmailLink(hostingDomain, context.packageName) },
            enabled = !state.loading && !state.emailVerified, modifier = Modifier.fillMaxWidth()
        ) { Text("Send email sign-in link") }

        Text("Developer fallback — existing verified Email/Password test account")
        OutlinedTextField(
            value = state.password, onValueChange = viewModel::updatePassword,
            label = { Text("Test account password") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { viewModel.signInWithEmailPassword() },
            enabled = !state.loading, modifier = Modifier.fillMaxWidth()
        ) { Text("Sign in with Email/Password (Dev)") }

        if (state.emailVerified) {
            Text("Email verified. Now verify your mobile number.")
            OutlinedTextField(
                value = state.phone, onValueChange = viewModel::updatePhone,
                label = { Text("Mobile number (+91...)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { (context as? Activity)?.let(viewModel::sendPhoneOtp) },
                enabled = !state.loading, modifier = Modifier.fillMaxWidth()
            ) { Text("Send SMS OTP") }
        }
        if (state.loading) CircularProgressIndicator()
        if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.primary)
    }
}
