package com.shalu.assistant.ui.auth

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shalu.assistant.auth.AuthViewModel
import com.shalu.assistant.ui.ShaluAvatar

@Composable
fun LoginScreen(viewModel: AuthViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    Box(
        modifier = Modifier.fillMaxWidth().background(
            Brush.verticalGradient(listOf(Color(0xFFFFF5F8), Color(0xFFF1ECFC), Color(0xFFFFF9F3)))
        ).padding(20.dp).imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCFD)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShaluAvatar("wave", modifier = Modifier.size(104.dp), description = "SHALU portrait")
                Text("Welcome Back, Macha!", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF8F456B))
                Text("SHALU", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Surface(color = Color(0xFFECE5F8), shape = RoundedCornerShape(50)) {
                    Text(
                        "KEVRIKA PROPERTIES • TRICHY",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF55467F)
                    )
                }
                Text(
                    "Sign in with your email and password. Password sign-in never sends an email link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF655A64)
                )
                OutlinedTextField(
                    value = state.email,
                    onValueChange = viewModel::updateEmail,
                    label = { Text("Email address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!state.emailPasswordSignedIn) {
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::updatePassword,
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = viewModel::signInWithEmailPassword,
                        enabled = !state.loading && state.email.isNotBlank() && state.password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Sign in with Email / Password") }
                    OutlinedButton(
                        onClick = viewModel::createEmailPasswordAccount,
                        enabled = !state.loading && state.email.contains("@") && state.password.length >= 6,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF70415F))
                    ) {
                        Text("Create account & send verification email", color = Color(0xFF70415F))
                    }
                    TextButton(
                        onClick = viewModel::sendPasswordResetEmail,
                        enabled = !state.loading && state.email.contains("@")
                    ) { Text("Forgot password? Send reset email") }
                } else {
                    Text(
                        "Signed in as ${state.email}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF655A64)
                    )
                    if (!state.emailVerified) {
                        Text(
                            "Email verification is required before mobile verification. Open the verification email, then return here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF655A64)
                        )
                        Button(
                            onClick = viewModel::refreshEmailVerification,
                            enabled = !state.loading,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("I've verified my email — check now") }
                        OutlinedButton(
                            onClick = viewModel::resendEmailVerification,
                            enabled = !state.loading,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF70415F))
                        ) { Text("Resend verification email", color = Color(0xFF70415F)) }
                    } else {
                        Text(
                            "Email verified. Now verify your mobile number.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF655A64)
                        )
                        OutlinedTextField(
                            value = state.phone,
                            onValueChange = viewModel::updatePhone,
                            label = { Text("Mobile number (+91...)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { (context as? Activity)?.let(viewModel::sendPhoneOtp) },
                            enabled = !state.loading && state.phone.startsWith("+"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Send SMS OTP") }
                    }
                    TextButton(onClick = viewModel::signOut, enabled = !state.loading) {
                        Text("Use a different account")
                    }
                }
                if (state.loading) CircularProgressIndicator()
                if (state.message.isNotBlank()) {
                    Text(state.message, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
