package io.github.acdc14.lino.clipboard

import io.github.acdc14.lino.suggest.Words

/**
 * Tells the words that came from an inserted copy, which are neither learned nor corrected (clipboard/R3). In the
 * field they look like any other word before the cursor. It keeps their hashes, not the text, until [clear].
 */
class InsertedWords {
    private val hashes = HashSet<Int>()

    /** The word at the cursor holds, or touches, an insert: true until the user starts another word. */
    private var atCursor = false

    fun inserted(text: String) {
        atCursor = true
        var start = 0
        while (start < text.length) {
            var end = start
            while (end < text.length && Words.isWordChar(text[end])) end++
            if (end > start) hashes += hash(Words.endingAt(text.substring(start, end), null))
            start = end + 1
        }
    }

    /** The user types the first letter of a word. */
    fun wordStarted() {
        atCursor = false
    }

    operator fun contains(word: String): Boolean = atCursor || hash(word) in hashes

    fun clear() {
        atCursor = false
        hashes.clear()
    }

    private fun hash(word: String) = word.lowercase().hashCode()
}
