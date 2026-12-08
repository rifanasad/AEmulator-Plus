package app.aemu.core

/** Pure policy for bounded, back-off controlled recovery of a VM host process. */
internal data class VmRecoveryState(
    val imageId: String,
    val title: String,
    val recovery: Boolean,
    val lowPower: Boolean,
    val attempts: Int = 0,
    val windowStartedAt: Long = 0L,
    val lastAttemptAt: Long = 0L
)

internal object VmRecoveryPolicy {
    const val MAX_ATTEMPTS = 3
    const val WINDOW_MS = 10 * 60 * 1000L

    fun nextAttempt(state: VmRecoveryState, now: Long): VmRecoveryState? {
        if (state.imageId.isBlank() || now < 0L) return null
        val freshWindow = state.windowStartedAt <= 0L || now < state.windowStartedAt ||
            now - state.windowStartedAt >= WINDOW_MS
        val attempts = if (freshWindow) 0 else state.attempts.coerceAtLeast(0)
        if (attempts >= MAX_ATTEMPTS) return null
        val backoff = when (attempts) { 0 -> 0L; 1 -> 5_000L; else -> 15_000L }
        if (!freshWindow && state.lastAttemptAt > 0L && now - state.lastAttemptAt < backoff) return null
        return state.copy(
            attempts = attempts + 1,
            windowStartedAt = if (freshWindow) now else state.windowStartedAt,
            lastAttemptAt = now
        )
    }

    fun stable(state: VmRecoveryState, now: Long): VmRecoveryState =
        state.copy(attempts = 0, windowStartedAt = now, lastAttemptAt = 0L)
}
