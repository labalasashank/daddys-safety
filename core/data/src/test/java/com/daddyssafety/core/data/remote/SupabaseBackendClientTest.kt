package com.daddyssafety.core.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SupabaseBackendClientTest {

    private fun fakeJwt(role: String): String {
        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"role":"$role"}""".toByteArray())
        return "$header.$payload.sig"
    }

    @Test
    fun validate_rejectsBlankCleartextAndServiceRoleKeys() {
        assertTrue(SupabaseConfigValidator.validate("", "").isFailure)
        assertTrue(SupabaseConfigValidator.validate("http://example.supabase.co", "anon-key").isFailure)
        assertTrue(SupabaseConfigValidator.validate("https://example.supabase.co", "sb_secret_abc").isFailure)
        assertTrue(SupabaseConfigValidator.validate("https://example.supabase.co", fakeJwt("service_role")).isFailure)
    }

    @Test
    fun validate_acceptsHttpsAnonAndLocalhostDev() {
        val okProd = SupabaseConfigValidator.validate("https://abc.supabase.co/", fakeJwt("anon"))
        assertTrue(okProd.isSuccess)
        assertEquals("https://abc.supabase.co", okProd.getOrThrow().first)

        assertTrue(SupabaseConfigValidator.validate("http://10.0.2.2:54321", fakeJwt("anon")).isSuccess)
    }

    @Test
    fun extractErrorMessage_parsesJsonErrorAndFallsBackToHttpCode() {
        assertEquals(
            "Invalid pairing token.",
            SupabaseConfigValidator.extractErrorMessage("""{"error":"Invalid pairing token."}""", 403)
        )
        assertEquals(
            "Request failed (HTTP 502).",
            SupabaseConfigValidator.extractErrorMessage("<html>bad gateway</html>", 502)
        )
    }
}
