package io.github.acdc14.lino.suggest

/** What counts as the word being typed (suggestions/R5, R7): pure text rules, no IO. */
object Words {
    /** Enough text before the cursor for any word the strip shows. */
    const val LOOKBEHIND = 48

    private val APOSTROPHES = charArrayOf('\'', '’')

    /** Letters and combining marks make words; an apostrophe continues one ("don't") but never starts it. */
    fun isWordChar(c: Char): Boolean = c.isLetter() || Character.getType(c) == Character.NON_SPACING_MARK.toInt() || c in APOSTROPHES

    /** Whether typing [text] after [word] keeps building the same word. */
    fun extends(word: String, text: String): Boolean =
        text.isNotEmpty() && text.all(::isWordChar) && (word.isNotEmpty() || text.first() !in APOSTROPHES)

    /**
     * The word that ends at the cursor: the word characters at the end of [before], not starting
     * with an apostrophe. Empty when the cursor sits inside a word ([after] starts with a word
     * character): the strip works on the word before the cursor only.
     */
    fun endingAt(before: CharSequence?, after: CharSequence?): String {
        if (before.isNullOrEmpty()) return ""
        if (!after.isNullOrEmpty() && isWordChar(after[0])) return ""
        var start = before.length
        while (start > 0 && isWordChar(before[start - 1])) start--
        while (start < before.length && before[start] in APOSTROPHES) start++
        return before.substring(start)
    }

    /**
     * The strip's three slots (suggestions/R5): the typed word, then the best two candidates; a
     * candidate equal to the typed word is not repeated. A pending [correction] takes the center
     * slot (autocorrect/R2). Empty strings are empty slots.
     */
    fun slots(typed: String, candidates: List<String>, correction: String? = null): List<String> {
        if (typed.isEmpty()) return EMPTY
        val others = (listOfNotNull(correction) + candidates).filter { it != typed }.distinct()
        return listOf(typed, others.getOrElse(0) { "" }, others.getOrElse(1) { "" })
    }

    /** Chars that end a word and may trigger autocorrect after it (autocorrect/R2), besides space and Enter. */
    private const val PUNCTUATION = ".,;:!?)]}\"»”…"

    fun isSeparator(text: String): Boolean = text.length == 1 && text[0] in PUNCTUATION

    const val SLOTS = 3
    private val EMPTY = List(SLOTS) { "" }
}
