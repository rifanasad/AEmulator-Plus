package app.aemu.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbPacketPolicyTest {
    @Test fun packetHeaderRejectsBadMagicAndOutOfRangeLengths() {
        val command = 0x434e5854
        assertTrue(AdbPacketPolicy.validHeader(command, 0, command.inv()))
        assertTrue(AdbPacketPolicy.validHeader(command, AdbPacketPolicy.MAX_PACKET_BYTES, command.inv()))
        assertFalse(AdbPacketPolicy.validHeader(command, -1, command.inv()))
        assertFalse(AdbPacketPolicy.validHeader(command, AdbPacketPolicy.MAX_PACKET_BYTES + 1, command.inv()))
        assertFalse(AdbPacketPolicy.validHeader(command, 0, 0))
    }

    @Test fun checksumUsesUnsignedPayloadBytes() {
        val payload = byteArrayOf(0xff.toByte(), 0x01, 0x00)
        assertTrue(AdbPacketPolicy.validChecksum(payload, 256))
        assertFalse(AdbPacketPolicy.validChecksum(payload, 255))
        assertTrue(AdbPacketPolicy.validChecksum(ByteArray(0), 0))
    }

    @Test fun syncLengthsAreBoundedBeforeAllocation() {
        assertTrue(AdbPacketPolicy.validSyncArgumentLength(0))
        assertTrue(AdbPacketPolicy.validSyncArgumentLength(AdbPacketPolicy.MAX_SYNC_ARG_BYTES))
        assertFalse(AdbPacketPolicy.validSyncArgumentLength(-1))
        assertFalse(AdbPacketPolicy.validSyncArgumentLength(AdbPacketPolicy.MAX_SYNC_ARG_BYTES + 1))
        assertTrue(AdbPacketPolicy.validSyncDataLength(AdbPacketPolicy.MAX_SYNC_DATA_BYTES))
        assertFalse(AdbPacketPolicy.validSyncDataLength(AdbPacketPolicy.MAX_SYNC_DATA_BYTES + 1))
    }
}
