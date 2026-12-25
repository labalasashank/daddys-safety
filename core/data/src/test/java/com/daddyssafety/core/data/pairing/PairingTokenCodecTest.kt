package com.daddyssafety.core.data.pairing

import com.daddyssafety.core.model.PairingQrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingTokenCodecTest {

    @Test
    fun generateRawToken_producesUniqueUrlSafeTokens() {
        val t1 = PairingTokenCodec.generateRawToken()
        val t2 = PairingTokenCodec.generateRawToken()
        assertNotEquals(t1, t2)
        assertTrue(t1.length >= 24)
    }

    @Test
    fun sha256Hex_produces64LowercaseHexChars() {
        val hash = PairingTokenCodec.sha256Hex("sample-token-123456789")
        assertEquals(64, hash.length)
        assertTrue(hash.matches(Regex("^[a-f0-9]{64}$")))
    }

    @Test
    fun encodeDecodePayload_roundTripsCleanly() {
        val original = PairingQrPayload(
            version = 1,
            sessionId = "sess_abc",
            familyId = "fam_xyz",
            token = PairingTokenCodec.generateRawToken(),
            expiresAtEpochMs = 1_900_000_000_000L,
            childName = "Aarav"
        )
        val encoded = PairingTokenCodec.encodePayload(original)
        val decoded = PairingTokenCodec.decodePayload(encoded).getOrThrow()
        assertEquals(original, decoded)
    }

    @Test
    fun decodePayload_rejectsInvalidQrText() {
        assertTrue(PairingTokenCodec.decodePayload("not-a-json-qr").isFailure)
        assertTrue(
            PairingTokenCodec.decodePayload("""{"version":1,"sessionId":"","familyId":"f","token":"short"}""").isFailure
        )
    }
}
