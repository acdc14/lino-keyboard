package io.github.acdc14.lino.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The style screen's changes (settings/R11, R12): kept in memory only, across rotation by the
 * activity's ViewModel, and gone with the process. [store] saves a style and returns what is
 * saved then; the activity sets it again after each rotation.
 */
class StyleEditor(saved: Style, var store: (Style) -> Style) {
    var saved by mutableStateOf(saved)
        private set

    /** The style tried on the screen and in its test field. */
    var draft by mutableStateOf(saved)
        private set

    /** The leave dialog is open. */
    var leaving by mutableStateOf(false)

    /** The test field's text, while the screen is open; never saved. */
    var text by mutableStateOf("")

    /** The changes a Discard dropped, until Undo or the next change. */
    private var discarded: Style? = null

    /** A change put back by hand is no change (settings/R11). */
    val changed: Boolean get() = draft != saved

    fun change(next: Style) {
        draft = next
        discarded = null
    }

    /** The screen opens: without changes it starts from what is stored now. */
    fun open(stored: Style) {
        if (!changed) {
            saved = stored
            draft = stored
        }
    }

    /** The activity is in front again, with [stored] in the store: changes not saved stay (settings/R12). */
    fun refresh(stored: Style) {
        if (changed) saved = stored else open(stored)
    }

    fun save() {
        saved = store(draft)
        draft = saved
        discarded = null
    }

    fun discard() {
        discarded = draft
        draft = saved
    }

    fun undo() {
        discarded?.let { draft = it }
        discarded = null
    }

    /** Leaving: the changes are dropped for good, and so is the test field's text. */
    fun close() {
        draft = saved
        discarded = null
        leaving = false
        text = ""
    }
}
