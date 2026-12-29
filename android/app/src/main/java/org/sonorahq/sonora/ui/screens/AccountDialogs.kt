package org.sonorahq.sonora.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.sonorahq.sonora.core.*
import org.sonorahq.sonora.model.PendingSignIn
import org.sonorahq.sonora.ui.components.WebSignInDialog
import org.sonorahq.sonora.ui.theme.LocalSonoraPalette

@Composable
fun ServiceSignInChooserDialog(
    service: Service,
    onDismiss: () -> Unit,
    onSubmit: (SignInRequest) -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val hasCredentials = service.methods.contains(SignInMethod.CREDENTIALS)
    var showServerForm by remember { mutableStateOf(hasCredentials && service.methods.size == 1) }

    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var serverName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.popover,
        title = {
            Text(
                text = "Sign in to ${service.name}",
                style = MaterialTheme.typography.titleLarge,
                color = palette.foreground,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showServerForm) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Server URL (e.g. http://192.168.1.10:8096)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (service.quickConnect) "Password (optional for Quick Connect)" else "Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = serverName,
                        onValueChange = { serverName = it },
                        label = { Text("Display Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = "Choose how to connect to ${service.name}:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedForeground,
                    )
                    service.methods.forEach { method ->
                        val (label, desc) = when (method) {
                            SignInMethod.DEFAULT -> "Standard Sign-In" to "OAuth / device code flow"
                            SignInMethod.SECRET -> if (service.web != null) {
                                "Browser Sign-In" to "Sign in using built-in WebView"
                            } else {
                                "Token / Cookie Sign-In" to "Paste session secret"
                            }
                            SignInMethod.ANONYMOUS -> "Guest Mode" to "Browse & play without an account"
                            SignInMethod.CREDENTIALS -> "Server Login" to "Connect with URL, username & password"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.secondary)
                                .clickable {
                                    when (method) {
                                        SignInMethod.DEFAULT -> onSubmit(SignInRequest.Default)
                                        SignInMethod.ANONYMOUS -> onSubmit(SignInRequest.Anonymous)
                                        SignInMethod.SECRET -> onSubmit(SignInRequest.Secret)
                                        SignInMethod.CREDENTIALS -> showServerForm = true
                                    }
                                }
                                .padding(12.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (showServerForm) {
                Button(
                    onClick = {
                        onSubmit(
                            SignInRequest.Credentials(
                                server = serverUrl.trim(),
                                username = username.trim(),
                                password = password,
                                name = serverName.trim().ifBlank { null },
                            )
                        )
                    },
                    enabled = serverUrl.isNotBlank(),
                ) {
                    Text("Connect")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun PendingSignInOverlay(
    pending: PendingSignIn,
    onAnswer: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val context = LocalContext.current

    // If the prompt wants a WebView (cookie capture or browser OAuth window), show it directly!
    if (pending.webSpec != null) {
        WebSignInDialog(
            spec = pending.webSpec,
            onCaptured = onAnswer,
            onDismiss = onCancel,
        )
        return
    }

    var manualSecret by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.popover,
        title = {
            Text(
                text = "Signing in to ${pending.service.name}",
                style = MaterialTheme.typography.titleLarge,
                color = palette.foreground,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (pending.error != null) {
                    Text(
                        text = pending.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.statusError,
                    )
                } else if (pending.loading && pending.prompt == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Connecting to ${pending.service.name}…", color = palette.foreground)
                    }
                } else {
                    when (val p = pending.prompt) {
                        is SignInPrompt.Code -> {
                            Text(
                                text = "Enter this code on ${p.url}:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                            )
                            Text(
                                text = p.code,
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.primary,
                            )
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.url)))
                                    }
                                }
                            ) {
                                Text("Open Browser")
                            }
                        }
                        is SignInPrompt.Url -> {
                            Text(
                                text = "Complete sign-in in your browser:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                            )
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.url)))
                                    }
                                }
                            ) {
                                Text("Open Sign-In Page")
                            }
                        }
                        is SignInPrompt.Accounts -> {
                            Text(
                                text = "Select account / profile:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedForeground,
                            )
                            p.choices.forEach { choice ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.secondary)
                                        .clickable { onAnswer(choice.id) }
                                        .padding(10.dp),
                                ) {
                                    Text(choice.name, style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                                    choice.detail?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.mutedForeground)
                                    }
                                }
                            }
                        }
                        is SignInPrompt.Secret -> {
                            OutlinedTextField(
                                value = manualSecret,
                                onValueChange = { manualSecret = it },
                                label = { Text("Paste cookie / token") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { onAnswer(manualSecret.trim()) },
                                enabled = manualSecret.isNotBlank(),
                            ) {
                                Text("Submit")
                            }
                        }
                        else -> {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(if (pending.error != null) "Close" else "Cancel")
            }
        },
    )
}

@Composable
fun SleepTimerDialog(
    active: SleepTimer?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalSonoraPalette.current
    val options = listOf(
        0 to "End of current track",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        60 to "60 minutes",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.popover,
        title = { Text("Sleep Timer", color = palette.foreground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (mins, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.secondary)
                            .clickable {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.titleSmall, color = palette.foreground)
                    }
                }
                if (active != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onSelectMinutes(null)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Turn Off Timer")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
