package io.github.acdc14.lino.ime

import android.view.MotionEvent

/**
 * The finger a view that takes one at a time follows. One that goes down where the view takes none, as in a side
 * margin, doesn't count, so another can come after it (typing/R17).
 */
internal class OneFinger {
    private var id = NONE

    /** Where the followed finger was in the last event it took part in. */
    var x = 0f
        private set
    var y = 0f
        private set

    /** What [event] means for the followed finger, as the action of a gesture with a single one; [NONE] if nothing. */
    fun action(event: MotionEvent, takes: (Float) -> Boolean): Int = when (event.actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) id = NONE
            val i = event.actionIndex
            if (id == NONE && takes(event.getX(i))) {
                id = event.getPointerId(i)
                at(event, i, MotionEvent.ACTION_DOWN)
            } else {
                NONE
            }
        }

        MotionEvent.ACTION_MOVE -> {
            val i = if (id == NONE) NONE else event.findPointerIndex(id)
            if (i == NONE) NONE else at(event, i, MotionEvent.ACTION_MOVE)
        }

        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
            val i = event.actionIndex
            if (id != NONE && event.getPointerId(i) == id) {
                id = NONE
                at(event, i, MotionEvent.ACTION_UP)
            } else {
                NONE
            }
        }

        MotionEvent.ACTION_CANCEL -> {
            val followed = id != NONE
            id = NONE
            if (followed) MotionEvent.ACTION_CANCEL else NONE
        }

        else -> {
            NONE
        }
    }

    private fun at(event: MotionEvent, i: Int, action: Int): Int {
        x = event.getX(i)
        y = event.getY(i)
        return action
    }

    companion object {
        const val NONE = -1
    }
}
