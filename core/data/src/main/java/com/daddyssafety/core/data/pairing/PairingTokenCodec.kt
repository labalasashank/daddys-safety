package com.daddyssafety.core.data.pairing

import com.daddyssafety.core.model.PairingQrPayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Cryptographically strong single-use pairing token generator, SHA-256 hasher,
 * and QR payload serializer shared across Parent and Kids apps.
 */
object PairingTokenCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val secureRandom = SecureRandom()

    fun generateRawToken(byteCount: Int = 24): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun sha256Hex(rawToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encodePayload(payload: PairingQrPayload): String =
        json.encodeToString(payload)

    fun decodePayload(rawQrText: String): Result<PairingQrPayload> = runCatching {
        val parsed = json.decodeFromString<PairingQrPayload>(rawQrText.trim())
        require(parsed.version == 1) { "Unsupported pairing QR version (${parsed.version})." }
        require(parsed.sessionId.isNotBlank()) { "QR code is missing sessionId." }
        require(parsed.familyId.isNotBlank()) { "QR code is missing familyId." }
        require(parsed.token.length >= 16) { "QR code token is invalid." }
        parsed
    }
}
