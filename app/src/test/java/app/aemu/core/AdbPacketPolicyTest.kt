package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbPacketPolicyTest {
    @Test fun acceptsOnlyBoundedPacketsWithCorrectMagic() {
        assertTrue(AdbPacketPolicy.validHeader(0x4e584e43, 0, 0x4e584e43.inv()))
        assertTrue(AdbPacketPolicy.validHeader(0x4e584e43, AdbPacketPolicy.MAX_PACKET_BYTES, 0x4e584e43.inv()))
        assertFalse(AdbPacketPolicy.validHeader(0x4e584e43, -1, 0x4e584e43.inv()))
        assertFalse(AdbPacketPolicy.validHeader(0x4e584e43, AdbPacketPolicy.MAX_PACKET_BYTES + 1, 0x4e584e43.inv()))
        assertFalse(AdbPacketPolicy.validHeader(0x4e584e43, 0, 0))
    }

    @Test fun checksumUsesUnsignedBytesAndWrapsAsAnInt() {
        assertEquals(510, AdbPacketPolicy.checksum(byteArrayOf(0xff.toByte(), 0xff.toByte())))
        assertEquals(0, AdbPacketPolicy.checksum(byteArrayOf()))
    }

    @Test fun boundsNestedSyncLengthsBeforeAllocation() {
        assertTrue(AdbPacketPolicy.validSyncArgumentLength(AdbPacketPolicy.MAX_SYNC_ARGUMENT_BYTES))
        assertFalse(AdbPacketPolicy.validSyncArgumentLength(-1))
        assertFalse(AdbPacketPolicy.validSyncArgumentLength(AdbPacketPolicy.MAX_SYNC_ARGUMENT_BYTES + 1))
        assertTrue(AdbPacketPolicy.validSyncDataLength(AdbPacketPolicy.MAX_SYNC_DATA_BYTES))
        assertFalse(AdbPacketPolicy.validSyncDataLength(AdbPacketPolicy.MAX_SYNC_DATA_BYTES + 1))
    }
}
