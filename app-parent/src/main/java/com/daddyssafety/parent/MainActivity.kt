package com.daddyssafety.parent

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daddyssafety.core.data.local.ThemePreferences
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.SafetyBackground
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.theme.DaddySafetyTheme
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.designsystem.theme.SafetyThemeMode
import com.daddyssafety.core.designsystem.theme.resolveIsDark
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.parent.ui.ParentAppShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var themePreferences: ThemePreferences

    private var unlockedForSession by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val modeKey by themePreferences.themeModeKey.collectAsStateWithLifecycle(initialValue = "DARK")
            val lockEnabled by themePreferences.appLockEnabled.collectAsStateWithLifecycle(initialValue = false)
            val themeMode = SafetyThemeMode.fromStorageKey(modeKey)
            val isDark = resolveIsDark(themeMode)
            var lockError by remember { mutableStateOf<String?>(null) }

            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            fun promptUnlock() {
                val bm = BiometricManager.from(this@MainActivity)
                val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if (bm.canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
                    // Device has no screen lock/biometric enrolled; don't trap the user.
                    unlockedForSession = true
                    return
                }
                val executor = ContextCompat.getMainExecutor(this@MainActivity)
                val prompt = BiometricPrompt(
                    this@MainActivity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            lockError = null
                            unlockedForSession = true
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            lockError = errString.toString()
                        }
                    }
                )
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock ${BrandInfo.PARENT_APP_NAME}")
                    .setSubtitle("Verify your fingerprint, face, or device PIN")
                    .setAllowedAuthenticators(allowed)
                    .build()
                prompt.authenticate(info)
            }

            LaunchedEffect(lockEnabled, unlockedForSession) {
                if (lockEnabled && !unlockedForSession) {
                    promptUnlock()
                }
            }

            DaddySafetyTheme(themeMode = themeMode) {
                if (lockEnabled && !unlockedForSession) {
                    val c = SafetyTheme.colors
                    SafetyBackground {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GlassCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    ShieldLogo(size = 56.dp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Parent Console Locked",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = c.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = lockError ?: "Authenticate to protect family settings and child policies.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (lockError != null) c.alert else c.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    PrimaryActionButton(
                                        text = "Unlock with Biometric / PIN",
                                        onClick = ::promptUnlock,
                                        icon = Icons.Rounded.Lock,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ParentAppShell()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Re-lock whenever the parent leaves the app so kids can't reopen settings unauthenticated.
        unlockedForSession = false
    }
}
