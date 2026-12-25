package io.github.acdc14.lino.glide

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** The line that follows a gliding finger and fades when it lifts (glide/R5). Drawing allocates nothing. */
class GlideTrail {
    private val path = Path()
    private var points = 0

    /** When the finger lifted, or [DRAWING]. */
    private var lifted = DRAWING
    private var fadeMs = 0L

    /** Adds the points [touch] got since the last call; the first ones start a new line. */
    fun follow(touch: GlideTouch) {
        if (lifted != DRAWING) clear()
        for (i in points until touch.points) if (i == 0) path.moveTo(touch.x(0), touch.y(0)) else path.lineTo(touch.x(i), touch.y(i))
        points = touch.points
    }

    /** The finger lifted at [now]: the line fades in [fadeMs], or is gone at once with 0 (animations off). */
    fun lift(now: Long, fadeMs: Long) {
        if (fadeMs <= 0L) return clear()
        lifted = now
        this.fadeMs = fadeMs
    }

    fun clear() {
        // Erased, not only emptied: the line is what was typed.
        path.reset()
        points = 0
        lifted = DRAWING
    }

    /** How much of the line shows at [now]: 1 while the finger is down, 0 when there is none. */
    fun strength(now: Long): Float = when {
        points == 0 -> 0f
        lifted == DRAWING -> 1f
        else -> (1f - (now - lifted).toFloat() / fadeMs).coerceIn(0f, 1f)
    }

    /** Draws the line as it is at [now]; true while it is fading and needs another frame. */
    fun draw(canvas: Canvas, paint: Paint, now: Long): Boolean {
        val strength = strength(now)
        if (strength <= 0f) {
            if (points > 0) clear()
            return false
        }
        paint.alpha = (strength * OPAQUE).toInt()
        canvas.drawPath(path, paint)
        return lifted != DRAWING
    }

    private companion object {
        const val DRAWING = -1L
        const val OPAQUE = 255
    }
}
