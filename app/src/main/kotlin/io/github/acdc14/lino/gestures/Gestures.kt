package io.github.acdc14.lino.gestures

import android.icu.text.BreakIterator

/** Text rules of the cursor and word-delete gestures (gestures/R1, R2): pure, nothing kept. */
object Gestures {
    /** Text read around the cursor per gesture step: enough for one long grapheme (emoji sequences). */
    const val GRAPHEME_LOOKAROUND = 16

    /** Text read before the cursor for word deletion; words further back can't be selected in one gesture. */
    const val WORDS_LOOKBEHIND = 512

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

    /** Chars that [words] whole words take at the end of [before], with the spaces after each: "dos tres" for 2 in "uno dos tres". */
    fun wordsLength(before: CharSequence, words: Int): Int {
        var at = before.length
        repeat(words) {
            while (at > 0 && before[at - 1].isWhitespace()) at--
            while (at > 0 && !before[at - 1].isWhitespace()) at--
        }
        return before.length - at
    }
}
