package com.daddyssafety.parent.theme

import com.daddyssafety.core.designsystem.theme.DarkSafetyTokens
import com.daddyssafety.core.designsystem.theme.LightSafetyTokens
import com.daddyssafety.core.designsystem.theme.SafetyThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyThemeModeTest {

    @Test
    fun fromStorageKey_defaultsToDarkAndResolvesValidModes() {
        assertEquals(SafetyThemeMode.DARK, SafetyThemeMode.fromStorageKey(null))
        assertEquals(SafetyThemeMode.DARK, SafetyThemeMode.fromStorageKey("unknown"))
        assertEquals(SafetyThemeMode.LIGHT, SafetyThemeMode.fromStorageKey("light"))
        assertEquals(SafetyThemeMode.SYSTEM, SafetyThemeMode.fromStorageKey("SYSTEM"))
    }

    @Test
    fun themeTokens_exposeCorrectDarkAndLightFlags() {
        assertTrue(DarkSafetyTokens.isDark)
        assertFalse(LightSafetyTokens.isDark)
    }
}
