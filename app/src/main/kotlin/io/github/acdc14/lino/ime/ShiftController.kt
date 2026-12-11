package io.github.acdc14.lino.ime

import io.github.acdc14.lino.theme.ShiftState

/**
 * Shift rules (typing/R5): tap → one-shot shift; a second tap within [doubleTapTimeout] → caps
 * lock; tap in caps lock → off. Auto-capitalization (editing/R3) turns the one-shot shift on and
 * off through [auto]; a manual tap overrides it until the next letter. Times come from the
 * caller, so tests drive the clock.
 */
class ShiftController(private val doubleTapTimeout: Long) {
    var state = ShiftState.OFF
        private set

    private var lastTap = NEVER

    /** The current [ShiftState.ON] was set by [auto], not by a tap. */
    private var automatic = false

    /** The last tap turned an automatic shift off. */
    private var autoOff = false

    /** A tap since the last letter: [auto] leaves the state alone. */
    private var manual = false

    fun tap(now: Long): ShiftState {
        val fromAuto = automatic && state == ShiftState.ON
        state =
            when (state) {
                // Tapping an automatic shift off and on again quickly is still a double tap.
                ShiftState.OFF -> if (autoOff && now - lastTap <= doubleTapTimeout) ShiftState.CAPS_LOCK else ShiftState.ON

                ShiftState.ON -> if (!fromAuto && now - lastTap <= doubleTapTimeout) ShiftState.CAPS_LOCK else ShiftState.OFF

                ShiftState.CAPS_LOCK -> ShiftState.OFF
            }
        autoOff = fromAuto
        lastTap = if (state == ShiftState.CAPS_LOCK) NEVER else now
        automatic = false
        manual = true
        return state
    }

    /** A character was typed: a one-shot shift ends. Returns whether the state changed. */
    fun afterCharacter(): Boolean {
        manual = false
        if (state != ShiftState.ON) return false
        state = ShiftState.OFF
        automatic = false
        return true
    }

    /** Auto-capitalization wants shift [on] at the cursor. Returns whether the state changed. */
    fun auto(on: Boolean): Boolean {
        if (manual || state == ShiftState.CAPS_LOCK) return false
        val next = if (on) ShiftState.ON else ShiftState.OFF
        if (next == state) return false
        state = next
        automatic = on
        return true
    }

    fun reset() {
        state = ShiftState.OFF
        lastTap = NEVER
        automatic = false
        autoOff = false
        manual = false
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE / 2
    }
}
