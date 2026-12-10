package io.github.acdc14.lino.theme

import kotlin.math.roundToLong

/** Cubic-bezier control points, consumed as PathInterpolator (Canvas) or CubicBezierEasing (Compose). */
data class Easing(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

object MotionTokens {
    const val SHORT_MS = 150L
    const val MEDIUM_MS = 250L
    const val LONG_MS = 400L

    val STANDARD = Easing(0.2f, 0f, 0f, 1f)
    val ENTER = Easing(0f, 0f, 0f, 1f)
    val EXIT = Easing(0.3f, 0f, 1f, 1f)
}

/**
 * Durations resolved against the system animator scale (`ANIMATOR_DURATION_SCALE`):
 * scale 0 makes every transition instant. Popups never animate in, so key feedback
 * lands in the same frame.
 */
class Motion(animatorScale: Float) {
    private val scale = animatorScale.coerceAtLeast(0f)

    val short: Long = scaled(MotionTokens.SHORT_MS)
    val medium: Long = scaled(MotionTokens.MEDIUM_MS)
    val long: Long = scaled(MotionTokens.LONG_MS)

    val popupEnter: Long = 0L
    val popupExit: Long = short
    val panelSwap: Long = short

    private fun scaled(ms: Long) = (ms * scale).roundToLong()
}
