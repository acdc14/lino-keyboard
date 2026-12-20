package io.github.acdc14.lino.ime

/**
 * When a symbols page goes back to the letters by itself (editing/R7), from what is typed on it.
 * Only the kind of the last character is kept, in memory. The pads need no exception: they have
 * no space and none of the characters that return at once.
 */
class BackToLetters {
    private enum class Last { NONE, NUMBER, SYMBOL }

    private var last = Last.NONE

    /** Only spaces since the last digit: an operator now belongs to a sum. */
    private var afterDigit = false

    /** [text] was typed on a symbols page; true when the letters return at once. */
    fun typed(text: String): Boolean {
        val digit = text.all(Char::isDigit)
        last = if (digit || (afterDigit && text in OPERATORS)) Last.NUMBER else Last.SYMBOL
        afterDigit = digit
        return text in AT_ONCE
    }

    /** A space was typed on a symbols page; true when the letters return. */
    fun space(): Boolean {
        val returns = last == Last.SYMBOL
        last = Last.NONE
        return returns
    }

    /** Something was deleted, or the letters are shown: what was typed before no longer counts. */
    fun forget() {
        last = Last.NONE
        afterDigit = false
    }

    private companion object {
        val AT_ONCE = setOf("¿", "¡", "'")
        val OPERATORS = setOf("+", "-", "×", "÷", "*", "/", "=")
    }
}
