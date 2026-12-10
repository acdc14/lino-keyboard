package io.github.acdc14.lino.ime

import io.github.acdc14.lino.theme.ShiftState

/**
 * Shift rules (typing/R5): tap → one-shot shift; a second tap within [doubleTapTimeout] → caps
 * lock; tap in caps lock → off. Times come from the caller, so tests drive the clock.
 */
class ShiftController(private val doubleTapTimeout: Long) {
    var state = ShiftState.OFF
        private set

    private var lastTap = 0L

    fun tap(now: Long): ShiftState {
        state =
            when (state) {
                ShiftState.OFF -> ShiftState.ON
                ShiftState.ON -> if (now - lastTap <= doubleTapTimeout) ShiftState.CAPS_LOCK else ShiftState.OFF
                ShiftState.CAPS_LOCK -> ShiftState.OFF
            }
        lastTap = now
        return state
    }

    /** A character was typed: a one-shot shift ends. Returns whether the state changed. */
    fun afterCharacter(): Boolean {
        if (state != ShiftState.ON) return false
        state = ShiftState.OFF
        return true
    }

    fun reset() {
        state = ShiftState.OFF
    }
}
