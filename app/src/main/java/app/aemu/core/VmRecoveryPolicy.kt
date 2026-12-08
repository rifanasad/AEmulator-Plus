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
        return state.copy(
            attempts = attempts + 1,
            windowStartedAt = if (freshWindow) now else state.windowStartedAt,
            lastAttemptAt = now
        )
    }

    /** Delay before starting QEMU for attempts after the first; the service stays foreground meanwhile. */
    fun backoffMillis(attempt: Int): Long = when (attempt) {
        1 -> 0L
        2 -> 5_000L
        3 -> 15_000L
        else -> 15_000L
    }

    fun stable(state: VmRecoveryState, now: Long): VmRecoveryState =
        state.copy(attempts = 0, windowStartedAt = now, lastAttemptAt = 0L)
}
