package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterPlatformModelsTest {

    @Test
    fun appCategoryClassifier_groupsKnownPackages() {
        assertEquals("MEDIA", AppCategoryClassifier.classify("com.google.android.youtube", "YouTube"))
        assertEquals("SOCIAL", AppCategoryClassifier.classify("com.instagram.android", "Instagram"))
        assertEquals("GAMES", AppCategoryClassifier.classify("com.mojang.minecraftpe", "Minecraft"))
        assertEquals("BROWSER", AppCategoryClassifier.classify("com.android.chrome", "Chrome"))
        assertEquals("EDUCATION", AppCategoryClassifier.classify("com.duolingo", "Duolingo"))
        assertEquals("OTHER", AppCategoryClassifier.classify("com.example.utility", "Utility"))
    }

    @Test
    fun webDomainValidator_normalizesAndValidates() {
        assertEquals("example.com", WebDomainValidator.normalize("https://www.Example.com/path?a=1"))
        assertTrue(WebDomainValidator.isValidDomain("https://youtube.com/kids"))
        assertFalse(WebDomainValidator.isValidDomain("not a domain"))
        assertFalse(WebDomainValidator.isValidDomain("localhost"))
    }

    @Test
    fun communicationTimeAnalyzer_filtersAndAggregatesCallingAppsOnly() {
        val rows = listOf(
            AppUsageRecord("1", "dev", "com.google.android.dialer", "Phone", "2026-12-23", 600_000L),
            AppUsageRecord("2", "dev", "com.whatsapp", "WhatsApp", "2026-12-23", 1_200_000L),
            AppUsageRecord("3", "dev", "com.whatsapp", "WhatsApp", "2026-12-22", 300_000L),
            AppUsageRecord("4", "dev", "com.mojang.minecraftpe", "Minecraft", "2026-12-23", 2_000_000L)
        )
        val report = CommunicationTimeAnalyzer.analyze(rows, todayDateKey = "2026-12-23")
        assertEquals(2_100_000L, report.totalMillis)
        assertEquals(1_800_000L, report.todayMillis)
        assertEquals(2, report.byApp.size)
        assertEquals("WhatsApp", report.byApp.first().appLabel)
        assertEquals(listOf("2026-12-22" to 300_000L, "2026-12-23" to 1_800_000L), report.dailyTotals)
    }
}
