package com.daddyssafety.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * User-selectable theme mode for Daddy's Safety.
 */
enum class SafetyThemeMode(val storageKey: String, val displayName: String) {
    SYSTEM("SYSTEM", "System Default"),
    DARK("DARK", "Midnight Shield (Dark)"),
    LIGHT("LIGHT", "Daylight Guard (Light)");

    companion object {
        fun fromStorageKey(value: String?): SafetyThemeMode =
            entries.firstOrNull { it.storageKey.equals(value, ignoreCase = true) } ?: DARK
    }
}

/**
 * Semantic color tokens shared by both Dark ("Midnight Shield") and Light ("Daylight Guard") themes.
 */
@Immutable
data class SafetyColorTokens(
    val isDark: Boolean,
    // Backgrounds & surfaces
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val navBar: Color,

    // ambient mesh glow alphas
    val meshBlue: Color,
    val meshPurple: Color,
    val meshCyan: Color,

    // Hero card gradient
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroBorderStart: Color,
    val heroBorderEnd: Color,

    // Primary accents
    val primaryBlue: Color,
    val cyan: Color,
    val purple: Color,
    val violet: Color,

    // Semantic statuses
    val safe: Color,
    val safeSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val alert: Color,
    val alertSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val purpleSoft: Color,

    // Typography
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onPrimary: Color
)

/**
 * "Midnight Shield" — Deep navy backgrounds, charcoal glass cards, electric blue & violet accents.
 */
val DarkSafetyTokens = SafetyColorTokens(
    isDark = true,
    background = Color(0xFF050912),
    surface = Color(0xFF0A1120),
    surfaceElevated = Color(0xFF0F182C),
    card = Color(0xFF131D33),
    cardElevated = Color(0xFF192542),
    border = Color(0xFF28385E),
    glassBorderTop = Color(0x664A86FF),
    glassBorderBottom = Color(0x338B5CF6),
    navBar = Color(0xF00A1120),
    meshBlue = Color(0x332F80FF),
    meshPurple = Color(0x2E8B5CF6),
    meshCyan = Color(0x1722D3EE),
    heroStart = Color(0xFF153166),
    heroMid = Color(0xFF281F5B),
    heroEnd = Color(0xFF131D33),
    heroBorderStart = Color(0xB32F80FF),
    heroBorderEnd = Color(0x8C8B5CF6),
    primaryBlue = Color(0xFF2F80FF),
    cyan = Color(0xFF22D3EE),
    purple = Color(0xFF8B5CF6),
    violet = Color(0xFFA855F7),
    safe = Color(0xFF10B981),
    safeSoft = Color(0x2610B981),
    warn = Color(0xFFF59E0B),
    warnSoft = Color(0x26F59E0B),
    alert = Color(0xFFEF4444),
    alertSoft = Color(0x26EF4444),
    info = Color(0xFF38BDF8),
    infoSoft = Color(0x2638BDF8),
    purpleSoft = Color(0x268B5CF6),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFA3B3CE),
    textMuted = Color(0xFF7082A3),
    onPrimary = Color(0xFFFFFFFF)
)

/**
 * "Daylight Guard" — Clean light slate canvas, white elevated cards, electric blue & indigo accents.
 */
val LightSafetyTokens = SafetyColorTokens(
    isDark = false,
    background = Color(0xFFF4F7FC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF3FB),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFF8FAFE),
    border = Color(0xFFDCE4F2),
    glassBorderTop = Color(0x551D6BFF),
    glassBorderBottom = Color(0x336D4AFF),
    navBar = Color(0xF5FFFFFF),
    meshBlue = Color(0x181D6BFF),
    meshPurple = Color(0x146D4AFF),
    meshCyan = Color(0x120891B2),
    heroStart = Color(0xFF1D4ED8),
    heroMid = Color(0xFF4F46E5),
    heroEnd = Color(0xFF1E3A8A),
    heroBorderStart = Color(0x6693C5FD),
    heroBorderEnd = Color(0x66C4B5FD),
    primaryBlue = Color(0xFF1D6BFF),
    cyan = Color(0xFF0284C7),
    purple = Color(0xFF6D4AFF),
    violet = Color(0xFF7C3AED),
    safe = Color(0xFF059669),
    safeSoft = Color(0x1A059669),
    warn = Color(0xFFD97706),
    warnSoft = Color(0x1AD97706),
    alert = Color(0xFFDC2626),
    alertSoft = Color(0x1ADC2626),
    info = Color(0xFF0284C7),
    infoSoft = Color(0x1A0284C7),
    purpleSoft = Color(0x1A6D4AFF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    onPrimary = Color(0xFFFFFFFF)
)

/**
 * Legacy static dark palette kept for backward compatibility.
 * Prefer [SafetyTheme.colors] in Compose UI so both Dark and Light themes apply automatically.
 */
object SafetyColors {
    val NavyVoid = Color(0xFF050912)
    val NavyDeep = Color(0xFF0A1120)
    val NavySurface = Color(0xFF0F182C)

    val CharcoalCard = Color(0xFF131D33)
    val CharcoalElevated = Color(0xFF192542)
    val CharcoalStroke = Color(0xFF28385E)
    val GlassFill = Color(0xCC131D33)
    val GlassBorderTop = Color(0x664A86FF)
    val GlassBorderBottom = Color(0x338B5CF6)

    val ElectricBlue = Color(0xFF2F80FF)
    val CyberCyan = Color(0xFF22D3EE)
    val NeonPurple = Color(0xFF8B5CF6)
    val PlasmaViolet = Color(0xFFA855F7)

    val SafeEmerald = Color(0xFF10B981)
    val SafeEmeraldSoft = Color(0x2610B981)
    val WarnAmber = Color(0xFFF59E0B)
    val WarnAmberSoft = Color(0x26F59E0B)
    val AlertCoral = Color(0xFFEF4444)
    val AlertCoralSoft = Color(0x26EF4444)
    val InfoSky = Color(0xFF38BDF8)
    val InfoSkySoft = Color(0x2638BDF8)
    val PurpleSoft = Color(0x268B5CF6)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFFA3B3CE)
    val TextMuted = Color(0xFF7082A3)
}
