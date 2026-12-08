package app.aemu.core

import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.math.BigInteger
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64

/**
 * ADB AUTH public-key parsing and RSA/SHA-1 token verification.
 *
 * The wire public key is the Android adb RSAPublicKey struct:
 * len, n0inv, 64 little-endian modulus words, 64 Montgomery RR words, exponent.
 * Only modulus/exponent are needed for JCA verification; the precomputed words are
 * retained in the encoded key but are never trusted as verification inputs.
 */
internal object AdbAuth {
    private const val RSA_WORDS = 64
    private const val RSA_BYTES = RSA_WORDS * 4
    private const val STRUCT_BYTES = 4 + 4 + RSA_BYTES + RSA_BYTES + 4
    private const val MODULUS_OFFSET = 8
    private const val EXPONENT_OFFSET = MODULUS_OFFSET + RSA_BYTES

    fun canonicalPublicKey(value: String): String? {
        val token = value.trim().split(Regex("\\s+"), limit = 2).firstOrNull().orEmpty()
        if (token.isEmpty() || token.length > 2048) return null
        val blob = runCatching { Base64.getDecoder().decode(token) }.getOrNull() ?: return null
        if (blob.size != STRUCT_BYTES || readLe32(blob, 0) != RSA_WORDS.toLong()) return null
        val modulusBytes = blob.copyOfRange(MODULUS_OFFSET, MODULUS_OFFSET + RSA_BYTES).reversedArray()
        val modulus = BigInteger(1, modulusBytes)
        val exponentValue = readLe32(blob, EXPONENT_OFFSET)
        if (modulus.bitLength() != 2048 || !modulus.testBit(0) || exponentValue != 65537L) return null
        return token
    }

    fun normalizeKeys(values: Iterable<String>, limit: Int): List<String> =
        values.mapNotNull(::canonicalPublicKey).distinct().take(limit.coerceIn(0, 32))

    fun publicKey(value: String): RSAPublicKey? {
        val token = canonicalPublicKey(value) ?: return null
        val blob = runCatching { Base64.getDecoder().decode(token) }.getOrNull() ?: return null
        val modulus = BigInteger(1, blob.copyOfRange(MODULUS_OFFSET, MODULUS_OFFSET + RSA_BYTES).reversedArray())
        val exponent = BigInteger.valueOf(readLe32(blob, EXPONENT_OFFSET))
        return runCatching {
            KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(modulus, exponent)) as RSAPublicKey
        }.getOrNull()
    }

    /**
     * ADB's device verifies RSA_sign(NID_sha1, token, 20, ...): TOKEN is already
     * the SHA-1 digest input. Build the PKCS#1 v1.5 DigestInfo block directly
     * and perform the public RSA operation; do not hash the token a second time.
     */
    private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(
        0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
        0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
    )

    fun verify(token: ByteArray, signature: ByteArray, publicKeyText: String): Boolean {
        if (token.size != 20 || signature.size != 256) return false
        val key = publicKey(publicKeyText) ?: return false
        return runCatching {
            val signed = BigInteger(1, signature)
            if (signed >= key.modulus) return@runCatching false
            val raw = signed.modPow(key.publicExponent, key.modulus).toByteArray()
            val encoded = when {
                raw.size == 257 && raw[0] == 0.toByte() -> raw.copyOfRange(1, raw.size)
                raw.size < 256 -> ByteArray(256 - raw.size) + raw
                raw.size == 256 -> raw
                else -> return@runCatching false
            }
            if (encoded[0] != 0.toByte() || encoded[1] != 1.toByte()) return@runCatching false
            var separator = 2
            while (separator < encoded.size && encoded[separator] == 0xff.toByte()) separator++
            // PKCS#1 v1.5 requires at least eight 0xff padding bytes.
            if (separator < 10 || separator >= encoded.size || encoded[separator] != 0.toByte()) return@runCatching false
            val expected = SHA1_DIGEST_INFO_PREFIX + token
            val actual = encoded.copyOfRange(separator + 1, encoded.size)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    fun fingerprint(publicKeyText: String): String {
        val token = canonicalPublicKey(publicKeyText) ?: return "invalid"
        val blob = Base64.getDecoder().decode(token)
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        return digest.take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun readLe32(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xff) or
            ((bytes[offset + 1].toLong() and 0xff) shl 8) or
            ((bytes[offset + 2].toLong() and 0xff) shl 16) or
            ((bytes[offset + 3].toLong() and 0xff) shl 24)
}
