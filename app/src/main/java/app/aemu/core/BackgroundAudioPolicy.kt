/* Added for AEmulator Plus, 2026-12-14: a guest that is making sound is not a guest to freeze. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

/**
 * Silence detection for the guest's PCM stream (`AudioOut`: 16-bit stereo, any sample rate).
 *
 * The guest's audio HAL keeps the FIFO open and keeps writing frames even when nothing is playing, so "bytes arrived"
 * says nothing about whether anyone can hear the machine. Digital silence is zero bytes, so a frame with at least one
 * non-zero byte is audible. The scan is a few microseconds per 4 KiB frame and only runs on frames that were read
 * anyway.
 */
object PcmActivity {
    /** True when the first [length] bytes of [buf] are not all zero. A length past the array is clamped. */
    fun isAudible(buf: ByteArray, length: Int): Boolean {
        val end = length.coerceIn(0, buf.size)
        for (i in 0 until end) if (buf[i] != 0.toByte()) return true
        return false
    }
}

/**
 * Whether a hidden machine may be frozen ([GuestFreezer]) right now.
 *
 * Pausing on hide saves the battery of a machine nobody watches, but a music player, a video or a call in the guest is
 * exactly the work people keep a machine running for in the background. While the guest was audible within
 * [AUDIBLE_WINDOW_MS] the freeze is deferred and re-checked every [RECHECK_MS], so the machine still gets its saving
 * once the sound stops — and a short pause between tracks does not freeze the player mid-playlist.
 */
object BackgroundAudioPolicy {
    /** How long after the last audible frame the guest still counts as "playing". */
    const val AUDIBLE_WINDOW_MS = 30_000L

    /** How often a deferred freeze looks again. */
    const val RECHECK_MS = 15_000L

    /** True when sound came out of the guest recently enough to keep it awake. */
    fun isAudible(lastAudibleAt: Long, now: Long): Boolean =
        lastAudibleAt > 0L && now >= lastAudibleAt && now - lastAudibleAt < AUDIBLE_WINDOW_MS
}
