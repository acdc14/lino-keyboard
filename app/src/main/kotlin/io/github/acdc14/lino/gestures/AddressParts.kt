package io.github.acdc14.lino.gestures

import io.github.acdc14.lino.field.LayoutKind

/** Web and email addresses go part by part in the delete gesture (gestures/R4): pure, nothing kept. */
object AddressParts {
    /** Which words of a field are addresses. */
    enum class Scope {
        NONE,

        /** The words that look like one: text fields. */
        DETECTED,

        /** Every word: web and email address fields. */
        ALL;

        companion object {
            fun of(kind: LayoutKind): Scope = when (kind) {
                LayoutKind.URL, LayoutKind.EMAIL -> ALL
                LayoutKind.TEXT -> DETECTED
                else -> NONE
            }
        }
    }

    /** Steps that take one part each; the next one takes all that is left of the address. */
    const val STEPS = 3

    private const val SEPARATORS = "/.?&=-@:#_"
    private const val OPENING = "([{<\"'«“¿¡"
    private const val CLOSING = ".,;:!?)]}>\"'»”…"
    private const val DOMAIN = "(?:[\\p{L}\\p{M}\\p{N}-]+\\.)+\\p{L}{2,}"
    private val ADDRESS = Regex("[A-Za-z][A-Za-z0-9+.-]*://.+|[^@]+@$DOMAIN|$DOMAIN(?:[/?#:].*)?")

    /** Whether [word], typed in plain text, is an address: the marks around it don't count. */
    fun isAddress(word: String): Boolean = ADDRESS.matches(word.trimStart { it in OPENING }.trimEnd { it in CLOSING })

    /** Where the last part of [text] between [start] and [end] begins: its closing separators and the name before them. */
    fun lastPart(text: CharSequence, start: Int, end: Int): Int {
        var at = end
        while (at > start && text[at - 1] in SEPARATORS) at--
        while (at > start && text[at - 1] !in SEPARATORS) at--
        return at
    }
}
