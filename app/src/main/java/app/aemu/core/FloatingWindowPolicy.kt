package app.aemu.core

import kotlin.math.roundToInt

/** Aspect-ratio policy for Android Picture-in-Picture. */
object FloatingWindowPolicy {
    private const val RATIO_DENOMINATOR = 10_000
    private const val MAX_ASPECT_RATIO = 2.39
    private const val MIN_ASPECT_RATIO = 1.0 / MAX_ASPECT_RATIO

    /** Returns a PiP-safe aspect ratio as numerator/denominator, or null for an unmeasured view. */
    fun aspectRatio(width: Int, height: Int): Pair<Int, Int>? {
        if (width <= 0 || height <= 0) return null
        val ratio = (width.toDouble() / height.toDouble()).coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        return (ratio * RATIO_DENOMINATOR).roundToInt().coerceIn(4_185, 23_900) to RATIO_DENOMINATOR
    }
}
