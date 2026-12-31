package io.github.acdc14.lino.theme

import android.view.animation.PathInterpolator

/**
 * What leaves the keyboard goes from whole to nothing with the exit easing (theme/R7). Its time starts with the first
 * frame that draws it, so a slow one doesn't eat it. Allocation-free after it is made.
 */
class FadeOut {
    private val easing = MotionTokens.EXIT.run { PathInterpolator(x1, y1, x2, y2) }
    private var lasts = 0L
    private var since = NOT_DRAWN

    val running: Boolean get() = lasts > 0L

    /** Starts it anew, for [ms]; 0 (animations off) leaves nothing to draw. */
    fun start(ms: Long) {
        lasts = ms
        since = NOT_DRAWN
    }

    fun end() {
        lasts = 0L
    }

    /** How opaque what leaves is in the frame drawn at [now], 0 to 255: at 0 the fade is over. */
    fun alpha(now: Long): Int {
        if (!running) return 0
        if (since == NOT_DRAWN) since = now
        val gone = easing.getInterpolation(((now - since).toFloat() / lasts).coerceIn(0f, 1f))
        return (OPAQUE * (1f - gone)).toInt().also { if (it == 0) end() }
    }

    companion object {
        /** Not faded at all yet. */
        const val OPAQUE = 255
        private const val NOT_DRAWN = -1L
    }
}
