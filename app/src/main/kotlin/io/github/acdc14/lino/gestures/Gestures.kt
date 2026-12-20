package io.github.acdc14.lino.gestures

import android.icu.text.BreakIterator

/** Text rules of the cursor and word-delete gestures (gestures/R1, R2, R4): pure, nothing kept. */
object Gestures {
    /** Text read around the cursor per gesture step: enough for one long grapheme (emoji sequences). */
    const val GRAPHEME_LOOKAROUND = 16

    /** Text read before the cursor for word deletion; words further back can't be selected in one gesture. */
    const val WORDS_LOOKBEHIND = 2048

    /**
     * Chars the cursor moves for [steps] graphemes: negative into [before] (the text ending at the
     * cursor), positive into [after]; stops at the text bounds.
     */
    fun cursorOffset(before: CharSequence, after: CharSequence, steps: Int): Int {
        if (steps == 0) return 0
        val graphemes = BreakIterator.getCharacterInstance()
        return if (steps < 0) {
            graphemes.setText(before.toString())
            var at = before.length
            repeat(-steps) { if (at > 0) at = graphemes.preceding(at).coerceAtLeast(0) }
            at - before.length
        } else {
            graphemes.setText(after.toString())
            var at = 0
            repeat(steps) { if (at < after.length) at = graphemes.following(at).let { if (it == BreakIterator.DONE) after.length else it } }
            at
        }
    }

    /**
     * Chars that [steps] of the delete gesture take at the end of [before]: a whole word each, with the spaces
     * after it ("dos tres" for 2 in "uno dos tres"), or a part of an address, as [addresses] says.
     */
    fun wordsLength(before: CharSequence, steps: Int, addresses: AddressParts.Scope = AddressParts.Scope.NONE): Int {
        var at = before.length
        var left = steps
        while (left > 0 && at > 0) {
            while (at > 0 && before[at - 1].isWhitespace()) at--
            var start = at
            while (start > 0 && !before[start - 1].isWhitespace()) start--
            val byParts =
                when (addresses) {
                    AddressParts.Scope.NONE -> false
                    AddressParts.Scope.DETECTED -> AddressParts.isAddress(before.substring(start, at))
                    AddressParts.Scope.ALL -> true
                }
            var parts = if (byParts) AddressParts.STEPS else 0
            while (parts > 0 && left > 0 && at > start) {
                at = AddressParts.lastPart(before, start, at)
                parts--
                left--
            }
            if (left > 0 && at > start) {
                at = start
                left--
            }
        }
        return before.length - at
    }
}
