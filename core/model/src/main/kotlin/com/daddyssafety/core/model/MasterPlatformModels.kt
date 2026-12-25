package com.daddyssafety.core.model

import kotlinx.serialization.Serializable

@Serializable
data class LocationHistoryPoint(
    val id: String,
    val familyId: String,
    val childId: String,
    val deviceId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val recordedAtEpochMs: Long = 0L
)

@Serializable
data class DigitalSafetyPolicy(
    val id: String,
    val familyId: String,
    val childId: String,
    val platformKey: String,
    val enabled: Boolean = true,
    val safeBrowsingMode: String = "STANDARD",
    val dailyLimitMinutes: Int? = null,
    val notes: String = ""
)

@Serializable
data class WebFilterRule(
    val id: String,
    val familyId: String,
    val childId: String,
    val domain: String,
    val action: String // "ALLOW" or "BLOCK"
)

@Serializable
data class EmergencyContact(
    val id: String,
    val familyId: String,
    val name: String,
    val phone: String,
    val relationship: String = ""
)

@Serializable
data class NotificationPreferences(
    val sosEnabled: Boolean = true,
    val geofenceEnabled: Boolean = true,
    val screenTimeEnabled: Boolean = true,
    val deviceStatusEnabled: Boolean = true,
    val requestsEnabled: Boolean = true
)

@Serializable
data class DeviceCommand(
    val id: String,
    val familyId: String,
    val deviceId: String,
    val commandType: String,
    val status: String,
    val createdAtEpochMs: Long = 0L,
    val executedAtEpochMs: Long? = null
)

/**
 * Deterministic client-side app category classifier based on package name & label.
 */
object AppCategoryClassifier {
    fun classify(packageName: String, appLabel: String = ""): String {
        val token = "${packageName.lowercase()} ${appLabel.lowercase()}"
        return when {
            listOf("youtube", "netflix", "twitch", "video", "spotify", "music", "media", "tiktok", "reels").any { it in token } -> "MEDIA"
            listOf("instagram", "facebook", "snapchat", "whatsapp", "telegram", "discord", "twitter", "x.com", "social", "reddit", "messenger").any { it in token } -> "SOCIAL"
            listOf("game", "roblox", "minecraft", "pubg", "freefire", "unity", "clash", "candy").any { it in token } -> "GAMES"
            listOf("chrome", "browser", "firefox", "opera", "brave", "edge").any { it in token } -> "BROWSER"
            listOf("edu", "school", "khan", "duolingo", "classroom", "docs", "notes", "calculator").any { it in token } -> "EDUCATION"
            else -> "OTHER"
        }
    }
}

/**
 * Pure domain validator for website allowlist/blocklist entries.
 */
object WebDomainValidator {
    private val DOMAIN_REGEX = Regex("^(?!-)[a-z0-9-]+(\\.[a-z0-9-]+)+$")

    fun normalize(raw: String): String = raw
        .trim()
        .lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore("/")
        .substringBefore("?")
        .removePrefix("www.")

    fun isValidDomain(raw: String): Boolean {
        val normalized = normalize(raw)
        return normalized.length in 4..253 && DOMAIN_REGEX.matches(normalized)
    }
}

data class CommunicationAppSummary(
    val packageName: String,
    val appLabel: String,
    val foregroundMillis: Long
)

data class CommunicationTimeReport(
    val totalMillis: Long,
    val todayMillis: Long,
    val byApp: List<CommunicationAppSummary>,
    val dailyTotals: List<Pair<String, Long>>
)

/**
 * Play-compliant analyzer extracting screen time spent inside Phone / Dialer and
 * calling/messaging apps strictly from UsageStatsManager records — zero READ_CALL_LOG,
 * zero audio recording, and zero access to private call or message content.
 */
object CommunicationTimeAnalyzer {
    private val KEYWORDS = listOf(
        "dialer", "phone", "telecom", "call", "truecaller",
        "whatsapp", "telegram", "signal", "viber", "skype",
        "meet", "zoom", "duo", "messenger", "discord", "teams", "imo"
    )

    fun isCommunicationApp(packageName: String, appLabel: String = ""): Boolean {
        val token = "${packageName.lowercase()} ${appLabel.lowercase()}"
        return KEYWORDS.any { it in token }
    }

    fun analyze(
        usage: List<AppUsageRecord>,
        todayDateKey: String
    ): CommunicationTimeReport {
        val commRows = usage.filter { isCommunicationApp(it.packageName, it.appLabel) && it.foregroundMillis > 0L }
        val total = commRows.sumOf { it.foregroundMillis }
        val today = commRows.filter { it.dateKey == todayDateKey }.sumOf { it.foregroundMillis }
        val byApp = commRows
            .groupBy { it.packageName }
            .map { (pkg, rows) ->
                CommunicationAppSummary(
                    packageName = pkg,
                    appLabel = rows.first().appLabel.ifBlank { pkg },
                    foregroundMillis = rows.sumOf { it.foregroundMillis }
                )
            }
            .sortedByDescending { it.foregroundMillis }
        val daily = commRows
            .groupBy { it.dateKey }
            .map { (dateKey, rows) -> dateKey to rows.sumOf { it.foregroundMillis } }
            .sortedBy { it.first }
            .takeLast(7)

        return CommunicationTimeReport(
            totalMillis = total,
            todayMillis = today,
            byApp = byApp,
            dailyTotals = daily
        )
    }
}
