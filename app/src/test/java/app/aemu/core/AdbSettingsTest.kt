package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.util.Base64

class AdbSettingsTest {
    private fun keyLine(): String {
        val rsa = (KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().public as java.security.interfaces.RSAPublicKey)
        val blob = ByteArray(524)
        ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).putInt(64)
        val modulus = rsa.modulus.toByteArray().let { if (it.size == 257 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        for (i in modulus.indices) blob[8 + i] = modulus[modulus.lastIndex - i]
        ByteBuffer.wrap(blob, 520, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(rsa.publicExponent.toInt())
        return Base64.getEncoder().withoutPadding().encodeToString(blob)
    }

    @Test fun approvedAndPendingKeysAreStoredPerVm() {
        val trusted = keyLine()
        val pending = keyLine()
        val restored = VmSettings.fromJson(
            VmSettings(adbTrustedKeys = listOf(trusted), adbPendingKeys = listOf(pending, pending)).toJson()
        )
        assertEquals(listOf(trusted), restored.adbTrustedKeys)
        assertEquals(listOf(pending), restored.adbPendingKeys)
    }

    @Test fun malformedKeysAreDroppedAndOldSettingsRemainUnauthenticated() {
        val malformed = org.json.JSONObject()
            .put("adbNet", true)
            .put("adbTrustedKeys", org.json.JSONArray().put("not-a-key"))
            .put("adbPendingKeys", org.json.JSONArray().put("bad"))
        val restored = VmSettings.fromJson(malformed)
        assertTrue(restored.adbNet)
        assertTrue(restored.adbTrustedKeys.isEmpty())
        assertTrue(restored.adbPendingKeys.isEmpty())
        assertTrue(VmSettings.fromJson(org.json.JSONObject()).adbTrustedKeys.isEmpty())
    }
}
