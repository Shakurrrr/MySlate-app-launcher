package com.myslates.launcher.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.myslates.launcher.security.PasswordStore
import kotlinx.coroutines.delay

@Composable
fun AdminLoginDialog(
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var pwd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(PasswordStore.isLocked(ctx)) }
    var remaining by remember { mutableStateOf(PasswordStore.remainingLockMs(ctx)) }

    LaunchedEffect(locked) {
        while (locked) {
            remaining = PasswordStore.remainingLockMs(ctx)
            if (remaining <= 0) locked = false
            delay(500)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = !locked,
                onClick = {
                    if (!PasswordStore.hasPassword(ctx)) {
                        msg = "No admin password set. Set one in Settings."
                        return@TextButton
                    }
                    if (PasswordStore.verify(ctx, pwd.toCharArray())) {
                        pwd = ""
                        msg = null
                        onSuccess()
                    } else {
                        msg = "Incorrect password."
                    }
                }
            ) { Text("Unlock") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text("Admin Access") },
        text = {
            Column(modifier = modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !locked,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                when {
                    locked -> Text("Locked. Try again in ${remaining/1000}s.", color = MaterialTheme.colorScheme.error)
                    msg != null -> Text(msg!!, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}
