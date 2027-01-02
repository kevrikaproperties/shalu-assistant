package com.shalu.assistant.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shalu.assistant.auth.AuthViewModel

@Composable
fun OtpScreen(viewModel: AuthViewModel) {
    val state by viewModel.state.collectAsState()
    var code by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Verify your mobile number", style = MaterialTheme.typography.headlineSmall)
        Text("Enter the six-digit SMS code sent to ${state.phone}.")
        OutlinedTextField(
            value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
            label = { Text("SMS OTP") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { viewModel.verifySmsCode(code) },
            enabled = !state.loading && code.length == 6, modifier = Modifier.fillMaxWidth()
        ) { Text("Verify phone number") }
        if (state.loading) CircularProgressIndicator()
        if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.primary)
        TextButton(onClick = viewModel::changePhoneNumber, enabled = !state.loading) {
            Text("Change mobile number")
        }
    }
}
