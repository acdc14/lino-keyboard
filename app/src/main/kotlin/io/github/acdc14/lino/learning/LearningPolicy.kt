package io.github.acdc14.lino.learning

/** Which typed words may be learned and how learned words rank (learning/R2): pure rules, no IO. */
object LearningPolicy {
    const val MIN_LETTERS = 2
    const val MAX_LETTERS = 48

    /** Uses before a learned word is suggested: one or two typos are not enough. */
    const val MIN_COUNT = 3

    /** Uses before a word one edit from a common dictionary word is suggested: it is likely a typo of it. */
    const val NEAR_TYPO_COUNT = 5

    /** Single-use words not used for this long are deleted (learning/R7). */
    const val EXPIRY_DAYS = 30
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** A learned word at [MIN_COUNT] ranks like a fairly common dictionary word (0–255); each further use adds [STEP]. */
    const val BASE_FREQUENCY = 150
    const val STEP = 10
    const val MAX_FREQUENCY = 255

    private val INNER = charArrayOf('\'', '’', '-')

    /** 2–48 letters, with apostrophes or hyphens only between letters; no digits or anything else. */
    fun accepts(word: String): Boolean {
        if (word.isEmpty() || !word.first().isLetter() || !word.last().isLetter()) return false
        var letters = 0
        for ((i, c) in word.withIndex()) {
            when {
                c.isLetter() -> letters++
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> Unit
                c in INNER -> if (word[i - 1] in INNER) return false
                else -> return false
            }
        }
        return letters in MIN_LETTERS..MAX_LETTERS
    }

    /** Uses [word] needs to be suggested; [near] says whether it is one edit from a common dictionary word. */
    fun threshold(near: Boolean): Int = if (near) NEAR_TYPO_COUNT else MIN_COUNT

    /** Whether a word used [count] times is suggested; [near] is only asked when the count is in between. */
    inline fun suggested(count: Int, near: () -> Boolean): Boolean = count >= NEAR_TYPO_COUNT || (count >= MIN_COUNT && !near())

    /** The dictionary-scale frequency a word used [count] times ranks with. */
    fun frequency(count: Int): Int = minOf(MAX_FREQUENCY, BASE_FREQUENCY + (count - MIN_COUNT) * STEP)
}
