package io.github.acdc14.lino.ime

import io.github.acdc14.lino.theme.DockSide

/** One-handed mode's state (typing/R19) in the prefs store, by name; an invalid value reads as off and right. */
class OneHandedMode(private val read: (String) -> String?, private val write: (String, String) -> Unit) {
    /** The edge the keyboard is docked to, or null when the mode is off. */
    val dock: DockSide? get() = if (read(KEY_ON) == ON) side else null

    private val side: DockSide get() = if (read(KEY_SIDE) == LEFT) DockSide.LEFT else DockSide.RIGHT

    /** On, at the last side used; or off. Returns the new [dock]. */
    fun toggle(): DockSide? {
        write(KEY_ON, if (dock == null) ON else OFF)
        return dock
    }

    /** To the other edge. Returns the new [dock]. */
    fun changeSide(): DockSide? {
        write(KEY_SIDE, if (side == DockSide.LEFT) RIGHT else LEFT)
        return dock
    }

    companion object {
        const val KEY_ON = "one_handed"
        const val KEY_SIDE = "one_handed_side"
        const val ON = "on"
        const val OFF = "off"
        const val LEFT = "left"
        const val RIGHT = "right"
    }
}
