package app.aemu.core

/**
 * Bounds for the ADB wire protocol and its nested sync protocol.
 *
 * The network endpoint is intentionally loopback-only until ADB AUTH and trusted-key
 * management are implemented. Packet limits remain necessary even for local clients:
 * a local process must not be able to force unbounded allocations or thread creation.
 */
internal object AdbPacketPolicy {
    const val MAX_PACKET_BYTES = 1 shl 20
    const val MAX_SYNC_ARGUMENT_BYTES = 64 shl 10
    const val MAX_SYNC_DATA_BYTES = 1 shl 20
    const val MAX_CONNECTIONS = 4
    const val MAX_STREAMS_PER_CONNECTION = 8
    const val MAX_QUEUED_PACKETS_PER_STREAM = 2
    const val HANDSHAKE_READ_TIMEOUT_MS = 30_000
    const val MAX_SERVICE_NAME_BYTES = 4 shl 10

    fun validHeader(command: Int, length: Int, magic: Int): Boolean =
        length in 0..MAX_PACKET_BYTES && magic == command.inv()

    fun checksum(data: ByteArray): Int {
        var sum = 0
        for (byte in data) sum += byte.toInt() and 0xff
        return sum
    }

    fun validSyncArgumentLength(length: Int): Boolean =
        length in 0..MAX_SYNC_ARGUMENT_BYTES

    fun validSyncDataLength(length: Int): Boolean =
        length in 0..MAX_SYNC_DATA_BYTES
}
