package io.github.acdc14.lino.glide

import android.view.MotionEvent
import kotlin.math.hypot

/**
 * The finger that may be gliding (glide/R3): one that went down on a letter. Its points are kept
 * from the start, and it becomes a glide once it is off that key and farther than a key's width from
 * where it went down. Memory only: the points are erased when it ends.
 */
class GlideTouch {
    private var stroke = Stroke()
    private var pointer = NONE
    private var key = NONE
    private var startX = 0f
    private var startY = 0f
    private var width = 0f

    /** The finger is drawing a word: its touches are no longer key presses. */
    var gliding = false
        private set

    /** [pointer] went down on the letter [key], [width] px wide. */
    fun down(pointer: Int, key: Int, width: Float, x: Float, y: Float, time: Long) {
        cancel()
        this.pointer = pointer
        this.key = key
        this.width = width
        startX = x
        startY = y
        stroke.add(x, y, time)
    }

    fun follows(pointer: Int): Boolean = pointer == this.pointer && pointer != NONE

    /** Adds the points of [event]'s pointer [i], over [key] now; true once it is a glide. */
    fun move(event: MotionEvent, i: Int, key: Int): Boolean {
        for (h in 0 until event.historySize) {
            stroke.add(
                event.getHistoricalX(i, h),
                event.getHistoricalY(i, h),
                event.getHistoricalEventTime(h)
            )
        }
        val x = event.getX(i)
        val y = event.getY(i)
        stroke.add(x, y, event.eventTime)
        if (!gliding && key != this.key && hypot(x - startX, y - startY) > width) gliding = true
        return gliding
    }

    /** Ends the glide and hands its stroke over; null when it never became one. */
    fun finish(): Stroke? {
        val drawn = if (gliding) stroke else null
        // Handed over, not copied: the next one starts on its own.
        if (drawn != null) stroke = Stroke()
        cancel()
        return drawn
    }

    /** Forgets the finger: nothing is written. */
    fun cancel() {
        stroke.clear()
        pointer = NONE
        key = NONE
        gliding = false
    }

    val points: Int get() = stroke.size

    fun x(i: Int): Float = stroke.x(i)

    fun y(i: Int): Float = stroke.y(i)

    private companion object {
        const val NONE = -1
    }
}
