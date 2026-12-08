package app.aemu.core

/** Bounds and validates untrusted ADB wire-protocol packet metadata before payload allocation. */
internal object AdbPacketPolicy {
    const val MAX_PACKET_BYTES = 1024 * 1024
    const val MAX_SYNC_ARG_BYTES = 1024 * 1024
    const val MAX_SYNC_DATA_BYTES = 1024 * 1024

    fun validHeader(command: Int, length: Int, magic: Int): Boolean =
        magic == command.inv() && length in 0..MAX_PACKET_BYTES

    fun validChecksum(payload: ByteArray, checksum: Int): Boolean =
        payload.sumOf { it.toInt() and 0xff } == checksum

    fun validSyncArgumentLength(length: Int): Boolean =
        length in 0..MAX_SYNC_ARG_BYTES

    fun validSyncDataLength(length: Int): Boolean =
        length in 0..MAX_SYNC_DATA_BYTES
}
