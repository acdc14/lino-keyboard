package io.github.acdc14.lino.ime

import android.icu.text.BreakIterator
import android.view.KeyEvent
import android.view.inputmethod.InputConnection

/** Edits sent through the [InputConnection]; nothing here keeps or logs the text (typing/R13). */
object Editing {
    private const val SPACE = " "

    /** After a picked word (suggestions/R13), [next] being the text that follows it: one space at the end of the text, or the one already there. */
    fun spaceAfterPick(ic: InputConnection, next: CharSequence?) {
        if (!next.isNullOrEmpty()) {
            if (!next.startsWith(SPACE)) return
            // Typed again instead of moving the cursor over it, which takes its position.
            ic.deleteSurroundingText(0, SPACE.length)
        }
        ic.commitText(SPACE, 1)
    }

    /** Enough text before the cursor to hold the longest emoji ZWJ or tag sequence. */
    private const val LOOKBEHIND = 64

    /** Deletes the selection, or one grapheme before the cursor (typing/R6). */
    fun deleteBackward(ic: InputConnection) {
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(LOOKBEHIND, 0)
        if (before.isNullOrEmpty()) {
            // Fields that don't expose their text (or are empty) still get a delete key.
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            return
        }
        val graphemes = BreakIterator.getCharacterInstance()
        graphemes.setText(before.toString())
        val start = graphemes.preceding(before.length).coerceAtLeast(0)
        ic.deleteSurroundingText(before.length - start, 0)
    }

    /** Whether a period may replace the space just typed after [before], the two characters before the cursor. */
    fun periodFits(before: CharSequence?): Boolean =
        before != null && before.length == 2 && before[1] == ' ' && Character.isLetterOrDigit(before[0])

    /** Replaces the space before the cursor with ". " in one edit (editing/R4). */
    fun spaceToPeriod(ic: InputConnection) {
        ic.beginBatchEdit()
        ic.deleteSurroundingText(1, 0)
        ic.commitText(PERIOD_SPACE, 1)
        ic.endBatchEdit()
    }

    private const val PERIOD_SPACE = ". "
}
