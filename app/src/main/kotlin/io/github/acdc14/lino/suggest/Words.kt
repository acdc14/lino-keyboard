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

    /** Right before the letters, these make them a piece of something else: a code, a tag, an address, a hyphenated word. */
    private const val JOINERS = "@#_/\\-"
    const val HYPHEN = '-'

    /** Enough text before a word for [startsFragment]: quotes may come between. */
    const val FRAGMENT_LOOKBEHIND = 8

    /**
     * Whether letters that start a word right after [before] are a fragment, not a word (autocorrect/R2, learning/R2).
     * Right after other letters, as when a selected end is replaced, they are the rest of something too.
     */
    fun startsFragment(before: CharSequence?): Boolean =
        before?.trimEnd(*APOSTROPHES)?.lastOrNull()?.let { it.isDigit() || it in JOINERS || isWordChar(it) } == true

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

    /** The word [text] around the cursor, [before] and [after] of its characters on each side (suggestions/R13). */
    data class Around(val text: String, val before: Int, val after: Int)

    /**
     * The word the cursor is inside of, between [before] and [after]; null at a word's start or end. Apostrophes at
     * its ends aren't part of it. Nor is there one when a side reaches [LOOKBEHIND]: it may be cut.
     */
    fun around(before: CharSequence?, after: CharSequence?): Around? {
        val left = before?.takeLastWhile(::isWordChar)?.trimStart(*APOSTROPHES) ?: return null
        val right = after?.takeWhile(::isWordChar)?.trimEnd(*APOSTROPHES) ?: return null
        if (left.isEmpty() || right.isEmpty() || left.length >= LOOKBEHIND || right.length >= LOOKBEHIND) return null
        return Around("$left$right", left.length, right.length)
    }

    /**
     * The strip's three slots (suggestions/R5): the typed word, then the best two candidates; a
     * candidate equal to the typed word is not repeated. A pending [correction] takes the center
     * slot (autocorrect/R2). Suggested [corrections] take the slots left, and the right one when it
     * is reserved for them (suggestions/R12); with the add icon ([addable]) in the center, the first
     * goes on the right (learning/R6). Empty strings are empty slots.
     */
    fun slots(
        typed: String,
        candidates: List<String>,
        correction: String? = null,
        corrections: SuggestedCorrections.Found = SuggestedCorrections.Found.NONE,
        addable: Boolean = false
    ): List<String> {
        if (typed.isEmpty()) return EMPTY
        val others = (listOfNotNull(correction) + candidates).filter { it != typed }.distinct()
        val fixes = corrections.words.filter { it != typed && it !in others }
        if (others.isEmpty() && addable) return listOf(typed, "", fixes.getOrElse(0) { "" })
        val reserved = corrections.reserved && correction == null && fixes.isNotEmpty()
        val shown = if (reserved) others.take(1) + fixes else others + fixes
        return listOf(typed, shown.getOrElse(0) { "" }, shown.getOrElse(1) { "" })
    }

    /** Whether [a] and [b] are one word at two moments of its writing: letters added or deleted at a single place. */
    fun sameWriting(a: String, b: String): Boolean {
        val shorter = minOf(a.length, b.length)
        return shorter > 0 && a.commonPrefixWith(b).length + a.commonSuffixWith(b).length >= shorter
    }

    /** Chars that end a word and may trigger autocorrect after it (autocorrect/R2), besides space and Enter. */
    private const val PUNCTUATION = ".,;:!?)]}\"»”…"

    fun isSeparator(text: String): Boolean = text.length == 1 && text[0] in PUNCTUATION

    const val SLOTS = 3
    private val EMPTY = List(SLOTS) { "" }
}
