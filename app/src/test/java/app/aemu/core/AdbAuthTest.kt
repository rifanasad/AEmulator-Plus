package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import javax.crypto.Cipher
import java.util.Base64

class AdbAuthTest {
    private fun adbPublicKey(modulus: BigInteger, exponent: BigInteger): String {
        val blob = ByteArray(524)
        ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).putInt(64)
        val bigEndian = modulus.toByteArray().let { if (it.size == 257 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        require(bigEndian.size == 256)
        for (i in bigEndian.indices) blob[8 + i] = bigEndian[bigEndian.lastIndex - i]
        ByteBuffer.wrap(blob, 520, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(exponent.toInt())
        return Base64.getEncoder().withoutPadding().encodeToString(blob)
    }

    @Test fun parsesAndroidAdbRsaPublicKeyBlob() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val rsa = pair.public as java.security.interfaces.RSAPublicKey
        val line = adbPublicKey(rsa.modulus, rsa.publicExponent) + " test-host"
        val canonical = AdbAuth.canonicalPublicKey(line)
        assertNotNull(canonical)
        assertEquals(line.substringBefore(' '), canonical)
        assertNotNull(AdbAuth.publicKey(canonical!!))
        assertEquals(24, AdbAuth.fingerprint(line).length)
    }

    @Test fun verifiesAdbSha1RsaSignatureAndRejectsReplay() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val rsa = pair.public as java.security.interfaces.RSAPublicKey
        val key = adbPublicKey(rsa.modulus, rsa.publicExponent)
        val token = ByteArray(20) { it.toByte() }
        // ADB AUTH uses RSA_sign(NID_sha1, token, 20): the token is already
        // a SHA-1 digest, so the signature encodes its DigestInfo without hashing it again.
        val digestInfo = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
        ) + token
        val signer = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply {
            init(Cipher.ENCRYPT_MODE, pair.private)
        }
        val signature = signer.doFinal(digestInfo)
        assertTrue(AdbAuth.verify(token, signature, key))
        assertFalse(AdbAuth.verify(token + byteArrayOf(1), signature, key))
        assertFalse(AdbAuth.verify(ByteArray(20) { 1 }, signature, key))
    }

    @Test fun rejectsMalformedOrWeakPublicKeys() {
        assertNull(AdbAuth.canonicalPublicKey("not-a-key"))
        assertNull(AdbAuth.publicKey("not-a-key"))
        assertEquals("invalid", AdbAuth.fingerprint("not-a-key"))
        val malformed = Base64.getEncoder().encodeToString(ByteArray(524))
        assertNull(AdbAuth.canonicalPublicKey(malformed))
        assertFalse(AdbAuth.verify(ByteArray(19), ByteArray(256), malformed))
    }
}
