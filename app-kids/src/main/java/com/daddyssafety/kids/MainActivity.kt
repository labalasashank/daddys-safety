package com.daddyssafety.kids

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daddyssafety.core.data.local.ThemePreferences
import com.daddyssafety.core.designsystem.theme.DaddySafetyTheme
import com.daddyssafety.core.designsystem.theme.SafetyThemeMode
import com.daddyssafety.core.designsystem.theme.resolveIsDark
import com.daddyssafety.kids.ui.KidsAppShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var themePreferences: ThemePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val modeKey by themePreferences.themeModeKey.collectAsStateWithLifecycle(initialValue = "DARK")
            val themeMode = SafetyThemeMode.fromStorageKey(modeKey)
            val isDark = resolveIsDark(themeMode)

            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            DaddySafetyTheme(themeMode = themeMode) {
                KidsAppShell()
            }
        }
    }
}
