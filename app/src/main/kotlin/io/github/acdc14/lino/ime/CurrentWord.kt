package io.github.acdc14.lino.ime

import android.icu.text.BreakIterator
import android.view.inputmethod.InputConnection
import io.github.acdc14.lino.suggest.Words

/**
 * The word before the cursor, kept as the field's composing text (suggestions/R7). Letters extend
 * it; anything else, a cursor move or a change made outside the keyboard ends it, and the word
 * ending at the new cursor (if any) becomes the composing text. Kept in memory only: never logged
 * or stored (typing/R13). [onChange] gets every new value.
 */
internal class CurrentWord(private val onChange: (String) -> Unit) {
    var word = ""
        private set

    /** The word is a piece of a code, a tag, an address or a hyphenated word: neither corrected nor learned (autocorrect/R2). */
    var fragment = false
        private set

    /** Types [text]; false when it ends the word instead, and the caller commits it. */
    fun type(ic: InputConnection, text: String): Boolean {
        if (!Words.extends(word, text)) {
            finish(ic)
            return false
        }
        set(word + text, if (word.isEmpty()) startsFragment(ic) else fragment)
        ic.setComposingText(word, 1)
        return true
    }

    /** Writes [text] whole as a new word (glide/R4); the one before it has ended. */
    fun write(ic: InputConnection, text: String) {
        set(text, startsFragment(ic))
        ic.setComposingText(text, 1)
    }

    /** Deletes the whole word. */
    fun remove(ic: InputConnection) {
        set("")
        ic.setComposingText("", 1)
        ic.finishComposingText()
    }

    /** Deletes the word's last grapheme; false when there is no word and the caller deletes. */
    fun delete(ic: InputConnection): Boolean {
        if (word.isEmpty()) return false
        val graphemes = BreakIterator.getCharacterInstance()
        graphemes.setText(word)
        set(word.substring(0, graphemes.preceding(word.length).coerceAtLeast(0)), fragment)
        ic.setComposingText(word, 1)
        if (word.isEmpty()) ic.finishComposingText()
        return true
    }

    /** Replaces the word with [replacement], ready for the next one (suggestions/R5, R13). */
    fun replace(ic: InputConnection, replacement: String) {
        ic.beginBatchEdit()
        val next = ic.getTextAfterCursor(1, 0)
        correct(ic, replacement)
        Editing.spaceAfterPick(ic, next)
        ic.endBatchEdit()
    }

    /** Replaces the word with [replacement] and ends it (autocorrect/R2). */
    fun correct(ic: InputConnection, replacement: String) {
        if (word.isEmpty()) ic.commitText(replacement, 1) else ic.setComposingText(replacement, 1)
        ic.finishComposingText()
        set("")
    }

    /** Leaves the word as plain text. */
    fun finish(ic: InputConnection?) {
        if (word.isEmpty()) return
        ic?.finishComposingText()
        set("")
    }

    /** Forgets the word without touching the field (a new field, or the keyboard restarted). */
    fun reset() = set("")

    /**
     * The field's selection changed. An update with the cursor at the end of a composing region
     * is our own typing; anything else (a tap elsewhere, the app replacing the text) ends the word
     * and takes the one ending at the new cursor.
     */
    fun selectionChanged(ic: InputConnection, selStart: Int, selEnd: Int, composingStart: Int, composingEnd: Int) {
        if (word.isNotEmpty() && composingStart >= 0 && composingEnd == selStart && selStart == selEnd) return
        if (word.isNotEmpty() || composingStart >= 0) ic.finishComposingText()
        if (selStart == selEnd && selStart >= 0) take(ic, selStart, ic.getTextBeforeCursor(Words.LOOKBEHIND, 0)) else set("")
    }

    /** The keyboard starts in a field, or returns to the letters, with the cursor at [position]: the word ending there goes on. */
    fun resume(ic: InputConnection, position: Int) {
        val before = ic.getTextBeforeCursor(Words.LOOKBEHIND, 0) ?: return
        // The text doesn't match the position: a report will tell.
        if (before.length < Words.LOOKBEHIND && before.length != position) return
        take(ic, position, before)
    }

    /** Takes the word at the end of [before], the text that ends at [cursor]. */
    private fun take(ic: InputConnection, cursor: Int, before: CharSequence?) {
        // A word longer than the text before the cursor: the report doesn't match the text, another follows.
        val found = Words.endingAt(before, ic.getTextAfterCursor(1, 0)).takeIf { it.length <= cursor }.orEmpty()
        if (found.isNotEmpty()) ic.setComposingRegion(cursor - found.length, cursor)
        set(found, found.isNotEmpty() && Words.startsFragment(before?.dropLast(found.length)))
    }

    private fun startsFragment(ic: InputConnection) = Words.startsFragment(ic.getTextBeforeCursor(Words.FRAGMENT_LOOKBEHIND, 0))

    /** Whether the field still has the word before the cursor; true without a word. */
    fun isIn(ic: InputConnection): Boolean = word.isEmpty() || ic.getTextBeforeCursor(word.length, 0)?.toString() == word

    private fun set(value: String, piece: Boolean = false) {
        val same = value == word && (piece == fragment || value.isEmpty())
        fragment = piece && value.isNotEmpty()
        if (same) return
        word = value
        onChange(value)
    }
}
