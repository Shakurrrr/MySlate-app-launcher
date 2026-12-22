package com.myslates.launcher.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.myslates.launcher.security.PasswordStore

@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var current by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    fun strongEnough(pw: String): Boolean = pw.length >= 6 // tighten if needed

    Column(modifier = modifier.fillMaxWidth().padding(24.dp)) {
        Text("Change Admin Password", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        if (PasswordStore.hasPassword(ctx)) {
            OutlinedTextField(
                value = current, onValueChange = { current = it },
                label = { Text("Current password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = newPw, onValueChange = { newPw = it },
            label = { Text("New password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = confirm, onValueChange = { confirm = it },
            label = { Text("Confirm new password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        Button(onClick = {
            if (PasswordStore.isLocked(ctx)) {
                msg = "Too many attempts. Try later."
                return@Button
            }
            if (newPw != confirm) {
                msg = "Passwords don’t match."
                return@Button
            }
            if (!strongEnough(newPw)) {
                msg = "Password is too weak."
                return@Button
            }
            if (PasswordStore.hasPassword(ctx)) {
                if (!PasswordStore.verify(ctx, current.toCharArray())) {
                    msg = "Current password is incorrect."
                    return@Button
                }
            }
            PasswordStore.setPassword(ctx, newPw.toCharArray())
            current = ""; newPw = ""; confirm = ""
            msg = "Password changed."
        }) { Text("Save") }

        msg?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = if (it.contains("changed")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) { Text("Back") }
    }
}
