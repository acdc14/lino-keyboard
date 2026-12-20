package io.github.acdc14.lino.autocorrect

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.Fold
import io.github.acdc14.lino.suggest.SuggestionEngine
import kotlin.math.abs

/**
 * Which word a typed word is corrected to when it ends (autocorrect/R2): pure, no IO. Words are
 * compared folded ([Fold]), so a missing accent costs nothing in the distance and is handled
 * apart: a dictionary word that only adds accents replaces the typed one when the typed form is
 * missing or clearly rarer.
 */
object Autocorrect {
    /** Shorter words get only accent fixes: one edit turns them into too many other words. */
    const val MIN_LETTERS_FOR_EDITS = 3

    /** Words up to this length allow [SHORT_DISTANCE] edits; longer ones [LONG_DISTANCE]. */
    const val SHORT_WORD = 4
    const val SHORT_DISTANCE = 1
    const val LONG_DISTANCE = 2

    /** Lowest frequency (0–255) a candidate at distance 1 or 2 needs to be applied. */
    const val MIN_FREQUENCY_ONE_EDIT = 80
    const val MIN_FREQUENCY_TWO_EDITS = 120

    /** The best candidate must beat the next one at the same distance by this much, or the choice is unclear. */
    const val CLEAR_LEAD = 10

    /** The accented form replaces a typed form in the dictionary only when it is this much more frequent. */
    const val ACCENT_MARGIN = 40

    /** The correction for [typed], in its case pattern, or null to leave it. */
    fun correction(dictionary: Dictionary, typed: String): String? {
        if (typed.isEmpty() || !typed.all(Char::isLetter)) return null
        val same = dictionary.exactRange(typed)
        val found =
            when {
                !same.isEmpty() -> accented(dictionary, typed, same)
                typed.length < MIN_LETTERS_FOR_EDITS -> null
                else -> nearest(dictionary, Fold.word(typed))
            }
        return found?.let { SuggestionEngine.casePattern(typed, it) }
    }

    /** A known word: corrected only to its accented form (autocorrect/R2, a missing accent). */
    private fun accented(dictionary: Dictionary, typed: String, same: IntRange): String? {
        val lower = typed.lowercase()
        var typedFrequency = -1
        var best = -1
        for (i in same) {
            if (dictionary.word(i).lowercase() == lower) typedFrequency = maxOf(typedFrequency, dictionary.frequency(i))
            if (!dictionary.isOffensive(i) && (best < 0 || dictionary.frequency(i) > dictionary.frequency(best))) best = i
        }
        if (best < 0) return null
        val word = dictionary.word(best)
        if (word.lowercase() == lower || !onlyAddsAccents(lower, word.lowercase())) return null
        val clearlyRarer = typedFrequency < 0 || dictionary.frequency(best) - typedFrequency >= ACCENT_MARGIN
        return word.takeIf { clearlyRarer }
    }

    /** Where [typed] and [word] differ (same folded form), [typed] has the plain letter. */
    private fun onlyAddsAccents(typed: String, word: String): Boolean =
        typed.indices.all { typed[it] == word[it] || Fold.char(typed[it]) == typed[it] }

    /**
     * Whether [typed] is one edit from a word autocorrect would correct it to on frequency alone
     * (learning/R2): such a word is likely a typo, so it needs more uses to be learned.
     */
    fun nearCommon(dictionary: Dictionary, typed: String): Boolean {
        if (typed.length < MIN_LETTERS_FOR_EDITS) return false
        var found = false
        within(dictionary, Fold.word(typed), SHORT_DISTANCE) { i, _ -> if (dictionary.frequency(i) >= MIN_FREQUENCY_ONE_EDIT) found = true }
        return found
    }

    /** The most frequent word within the allowed edit distance, if it is frequent enough and clearly ahead. */
    private fun nearest(dictionary: Dictionary, key: String): String? {
        val max = if (key.length <= SHORT_WORD) SHORT_DISTANCE else LONG_DISTANCE
        var best = Match()
        var second = Match()
        within(dictionary, key, max) { i, distance ->
            val match = Match(i, distance, dictionary.frequency(i))
            if (match.beats(best)) {
                second = if (best.distance == match.distance) best else Match()
                best = match
            } else if (match.distance == best.distance && match.beats(second)) {
                second = match
            }
        }
        if (best.index < 0) return null
        val minimum = if (best.distance <= SHORT_DISTANCE) MIN_FREQUENCY_ONE_EDIT else MIN_FREQUENCY_TWO_EDITS
        val clear = second.index < 0 || best.frequency - second.frequency >= CLEAR_LEAD
        return dictionary.word(best.index).takeIf { best.frequency >= minimum && clear }
    }

    /**
     * Calls [found] with each word ([offensive] ones only if asked) within [max] edits of [key] (optimal string
     * alignment: insert, delete, substitute, swap neighbours) and its distance. Walks the
     * dictionary in folded order, so neighbouring words share their prefix's rows, and skips every
     * word under a prefix that is already too far.
     */
    internal inline fun within(
        dictionary: Dictionary,
        key: String,
        max: Int,
        offensive: Boolean = false,
        found: (index: Int, distance: Int) -> Unit
    ) {
        val depth = key.length + max + 1
        val rows = Array(depth + 1) { IntArray(key.length + 1) }
        for (j in 0..key.length) rows[0][j] = j
        val path = CharArray(depth)
        var valid = 0
        var i = 0
        while (i < dictionary.size) {
            val length = dictionary.length(i)
            var d = 0
            while (d < valid && d < length && path[d] == dictionary.foldedChar(i, d)) d++
            var pruned = 0
            while (d < length) {
                path[d] = dictionary.foldedChar(i, d)
                d++
                if (row(rows, path, key, d) > max) {
                    pruned = d
                    break
                }
            }
            if (pruned > 0) {
                i = skip(dictionary, i, path, pruned)
                valid = pruned - 1
                continue
            }
            valid = length
            val distance = rows[length][key.length]
            if (distance <= max && abs(length - key.length) <= max && (offensive || !dictionary.isOffensive(i))) found(i, distance)
            i++
        }
    }

    /** Fills row [d] for `path[d - 1]` against [key]; returns the row's smallest value. */
    private fun row(rows: Array<IntArray>, path: CharArray, key: String, d: Int): Int {
        val above = rows[d - 1]
        val current = rows[d]
        val c = path[d - 1]
        current[0] = d
        var smallest = d
        for (j in 1..key.length) {
            var v = minOf(above[j] + 1, current[j - 1] + 1, above[j - 1] + if (c == key[j - 1]) 0 else 1)
            if (d > 1 && j > 1 && c == key[j - 2] && path[d - 2] == key[j - 1]) v = minOf(v, rows[d - 2][j - 2] + 1)
            current[j] = v
            if (v < smallest) smallest = v
        }
        return smallest
    }

    /** The first word after [from] that doesn't start with `path[0, length)`. */
    private fun skip(dictionary: Dictionary, from: Int, path: CharArray, length: Int): Int {
        var i = from + 1
        while (i < dictionary.size && dictionary.length(i) >= length &&
            (0 until length).all { dictionary.foldedChar(i, it) == path[it] }
        ) {
            i++
        }
        return i
    }

    private data class Match(val index: Int = -1, val distance: Int = Int.MAX_VALUE, val frequency: Int = -1) {
        fun beats(other: Match) = distance < other.distance || (distance == other.distance && frequency > other.frequency)
    }
}
