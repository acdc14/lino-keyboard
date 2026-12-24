package io.github.acdc14.lino.theme

import androidx.annotation.DrawableRes
import io.github.acdc14.lino.R
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Shortcut

/** Semantic icon ids of the one icon set (theme/R10); keyboard and settings resolve icons only here. */
enum class Icon(@param:DrawableRes val res: Int) {
    SHIFT(R.drawable.ic_shift),
    SHIFT_ON(R.drawable.ic_shift_fill),
    CAPS_LOCK(R.drawable.ic_shift_lock_fill),
    DELETE(R.drawable.ic_backspace),
    RETURN(R.drawable.ic_keyboard_return),
    GO(R.drawable.ic_arrow_forward),
    SEARCH(R.drawable.ic_search),
    SEND(R.drawable.ic_send),
    NEXT(R.drawable.ic_keyboard_tab),
    PREVIOUS(R.drawable.ic_keyboard_tab_rtl),
    DONE(R.drawable.ic_check),
    GLOBE(R.drawable.ic_language),
    EMOJI(R.drawable.ic_mood),
    EMOJI_SEARCH(R.drawable.ic_search),
    BACK(R.drawable.ic_arrow_back),
    CHECK(R.drawable.ic_check),
    DELETE_ITEM(R.drawable.ic_delete),
    ADD_WORD(R.drawable.ic_add),
    WORD_ADDED(R.drawable.ic_check),
    SETTINGS(R.drawable.ic_settings),
    ONE_HANDED(R.drawable.ic_dock_to_right),
    CLIPBOARD(R.drawable.ic_content_paste),
    MOVE_LEFT(R.drawable.ic_chevron_left),
    MOVE_RIGHT(R.drawable.ic_chevron_right),
    FULL_SIZE(R.drawable.ic_open_in_full)
}

/** Which icon each key state and Enter action shows (theme/R12). */
object Icons {
    fun shift(state: ShiftState): Icon = when (state) {
        ShiftState.OFF -> Icon.SHIFT
        ShiftState.ON -> Icon.SHIFT_ON
        ShiftState.CAPS_LOCK -> Icon.CAPS_LOCK
    }

    fun enter(icon: EnterIcon): Icon = when (icon) {
        EnterIcon.RETURN -> Icon.RETURN
        EnterIcon.GO -> Icon.GO
        EnterIcon.SEARCH -> Icon.SEARCH
        EnterIcon.SEND -> Icon.SEND
        EnterIcon.NEXT -> Icon.NEXT
        EnterIcon.PREVIOUS -> Icon.PREVIOUS
        EnterIcon.DONE -> Icon.DONE
    }

    /** A key's icon by type and state; null for keys drawn as text (characters, layers, space). */
    fun forKey(type: Key.Type, shift: ShiftState, enter: EnterIcon): Icon? = when (type) {
        Key.Type.SHIFT -> shift(shift)
        Key.Type.ENTER -> enter(enter)
        Key.Type.DELETE -> Icon.DELETE
        Key.Type.EMOJI -> Icon.EMOJI
        else -> null
    }

    /** A long-press shortcut's icon (editing/R6). */
    fun shortcut(shortcut: Shortcut): Icon = when (shortcut) {
        Shortcut.SETTINGS -> Icon.SETTINGS
        Shortcut.LANGUAGE -> Icon.GLOBE
        Shortcut.ONE_HANDED -> Icon.ONE_HANDED
        Shortcut.CLIPBOARD -> Icon.CLIPBOARD
    }

    /** Shortcut icons also get an `onAccent` copy for the selected popup item. */
    val SHORTCUTS: Set<Icon> = Shortcut.entries.mapTo(HashSet(), ::shortcut)

    /** Icons drawn on the accent plate take `onAccent`; every other keyboard icon takes `text` (theme/R11). */
    val ON_ACCENT: Set<Icon> = EnterIcon.entries.mapTo(HashSet(), ::enter)
}
