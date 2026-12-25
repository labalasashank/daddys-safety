package com.daddyssafety.parent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.GradientHeroCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.parent.ui.ParentShellUiState

@Composable
fun ParentAuthScreen(
    uiState: ParentShellUiState,
    onSignIn: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onResetPassword: (String) -> Unit
) {
    val c = SafetyTheme.colors
    var isRegisterMode by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primaryBlue,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.cyan,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.cyan
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        GradientHeroCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ShieldLogo(size = 54.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = BrandInfo.PARENT_APP_NAME,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = BrandInfo.TAGLINE,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF7DD3FC)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.firebaseStatus.isConfigured) {
                        "Firebase Auth • ${uiState.firebaseStatus.projectId}"
                    } else {
                        "Firebase Not Configured"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0)
                )
                CapabilityBadge(
                    state = if (uiState.firebaseStatus.isConfigured) CapabilityState.IMPLEMENTED
                    else CapabilityState.NOT_CONFIGURED
                )
            }
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isRegisterMode,
                    onClick = { isRegisterMode = false },
                    label = { Text("Sign In") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.primaryBlue.copy(alpha = 0.25f),
                        selectedLabelColor = c.textPrimary
                    )
                )
                FilterChip(
                    selected = isRegisterMode,
                    onClick = { isRegisterMode = true },
                    label = { Text("Create Account") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.purple.copy(alpha = 0.25f),
                        selectedLabelColor = c.textPrimary
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isRegisterMode) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Rounded.Mail, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(if (isRegisterMode) "Password (8+ characters)" else "Password") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            uiState.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = err, style = MaterialTheme.typography.bodySmall, color = c.alert)
            }

            uiState.statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = c.safe)
            }

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryActionButton(
                text = if (isRegisterMode) "Create Parent Account" else "Sign In",
                onClick = {
                    if (isRegisterMode) onRegister(displayName, email, password)
                    else onSignIn(email, password)
                },
                enabled = !uiState.isBusy && uiState.firebaseStatus.isConfigured,
                icon = if (isRegisterMode) Icons.Rounded.PersonAdd else Icons.AutoMirrored.Rounded.Login,
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.isBusy) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = c.cyan
                    )
                    Spacer(modifier = Modifier.padding(start = 8.dp))
                    Text(
                        text = "Contacting Firebase Authentication...",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
            }

            if (!isRegisterMode) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = { onResetPassword(email) },
                    enabled = !uiState.isBusy && uiState.firebaseStatus.isConfigured
                ) {
                    Text(
                        text = "Forgot password? Send reset link",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.cyan
                    )
                }
            }
        }
    }
}
