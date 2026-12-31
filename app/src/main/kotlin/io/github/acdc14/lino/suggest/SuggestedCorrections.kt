package io.github.acdc14.lino.suggest

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.Fold
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.learning.LearnedIndex

/**
 * The words the strip offers for a mistyped one (suggestions/R12): pure, no IO. First the words
 * one typo away from the whole typed word; then, when nothing continues what was typed, the most
 * likely words that start one typo away from it. Words are compared folded ([Fold]). It only
 * suggests: what autocorrect applies is [Autocorrect]'s.
 */
object SuggestedCorrections {
    /** Shorter words get none. */
    const val MIN_LETTERS = 3

    /** Shorter words aren't completed after a typo: too many words start like them. */
    const val MIN_LETTERS_TO_COMPLETE = 4

    /** Lowest dictionary frequency (0–255) offered. */
    const val MIN_FREQUENCY = 40

    /** How much more frequent a correction must be than a typed word the dictionary knows. */
    const val KNOWN_WORD_LEAD = 40

    /** A letter changed for one on a neighbour key counts as this much more frequent. */
    const val NEIGHBOUR_BONUS = 20

    /** How much more frequent than the best completion the best correction must be to take its neighbour's slot. */
    const val RESERVED_LEAD = 40

    /** What each typo takes from the frequency of the words that continue the corrected start. */
    const val COST_NEIGHBOUR = 50
    const val COST_OTHER_LETTER = 100
    const val COST_MISSING = 106
    const val COST_MISSING_FIRST = 120
    const val COST_MISSING_DOUBLE = 78
    const val COST_SWAPPED = 127
    const val COST_EXTRA = 164
    const val COST_EXTRA_DOUBLE = 125

    private const val MAX = 2

    /** Up to two [words], best first. [reserved]: the first one takes the right slot even from a second completion. */
    data class Found(val words: List<String>, val reserved: Boolean) {
        companion object {
            val NONE = Found(emptyList(), false)
        }
    }

    /** A word that may be offered; [score] is its frequency with its typo's bonus or cost. */
    internal class Scored(val word: String, val frequency: Int, val score: Int) {
        val folded = Fold.word(word)
    }

    private val BEST_FIRST =
        compareByDescending<Scored> { it.score }.thenByDescending { it.frequency }.thenBy(Fold.ORDER) { it.word }.thenBy { it.word }

    /** Corrections for [typed], whose completions are [completions] with their frequencies, best first; [search] runs once if the dictionary is searched. */
    fun find(
        dictionary: Dictionary,
        typed: String,
        completions: List<Pair<String, Int>>,
        neighbours: KeyNeighbours,
        learned: LearnedIndex = LearnedIndex.EMPTY,
        offensive: Boolean = false,
        search: () -> Unit = {}
    ): Found {
        if (typed.length < MIN_LETTERS || !typed.all(Char::isLetter) || learned.isLearned(typed)) return Found.NONE
        val same = dictionary.exactRange(typed)
        if (!same.isEmpty() && typed.length == MIN_LETTERS) return Found.NONE
        search()
        val key = Fold.word(typed)
        val offered = completions.mapTo(HashSet()) { Fold.word(it.first) }
        val minimum = if (same.isEmpty()) 0 else same.maxOf(dictionary::frequency) + KNOWN_WORD_LEAD
        val whole = whole(dictionary, key, minimum, neighbours, learned, offensive).filter { it.folded !in offered }.take(MAX)
        val continued = completions.isNotEmpty() || !dictionary.prefixRange(typed).isEmpty()
        val started =
            if (whole.size == MAX || continued || typed.length < MIN_LETTERS_TO_COMPLETE) {
                emptyList()
            } else {
                completed(dictionary, key, neighbours, offensive, whole.mapTo(HashSet()) { it.folded })
            }
        val others = completions.filter { it.first != typed }
        val reserved = whole.isNotEmpty() && others.isNotEmpty() && whole.first().frequency - others.first().second >= RESERVED_LEAD
        val words = (whole + started).take(MAX).map { SuggestionEngine.casePattern(typed, it.word) }
        return Found(words, reserved)
    }

    /** The words one typo away from [key], best first, one per folded form. */
    private fun whole(
        dictionary: Dictionary,
        key: String,
        minimum: Int,
        neighbours: KeyNeighbours,
        learned: LearnedIndex,
        offensive: Boolean
    ): List<Scored> {
        val found = ArrayList<Scored>()
        fun add(word: String, frequency: Int) {
            val bonus = if (neighbourTypo(key, Fold.word(word), neighbours)) NEIGHBOUR_BONUS else 0
            if (frequency >= minimum) found += Scored(word, frequency, frequency + bonus)
        }
        Autocorrect.within(dictionary, key, 1, offensive) { i, distance ->
            if (distance == 1 && dictionary.frequency(i) >= MIN_FREQUENCY) add(dictionary.word(i), dictionary.frequency(i))
        }
        learned.suggested().forEach { (word, frequency) -> if (oneTypo(key, Fold.word(word))) add(word, frequency) }
        return found.sortedWith(BEST_FIRST).distinctBy { it.folded }
    }

    /** Whether [word] is [typed] with one letter changed for one on a neighbour key. */
    private fun neighbourTypo(typed: String, word: String, neighbours: KeyNeighbours): Boolean {
        if (typed.length != word.length) return false
        val at = typed.indices.firstOrNull { typed[it] != word[it] } ?: return false
        return neighbours.adjacent(typed[at], word[at]) && typed.regionMatches(at + 1, word, at + 1, typed.length - at - 1)
    }

    /** Whether [a] and [b] are one typo apart: a letter missing, extra or changed, or two neighbours swapped. */
    private fun oneTypo(a: String, b: String): Boolean {
        val at = a.commonPrefixWith(b).length
        val tail = a.length - at
        fun rest(i: Int, j: Int) = a.length - i == b.length - j && a.regionMatches(i, b, j, a.length - i)
        return when (b.length - a.length) {
            1 -> rest(at, at + 1)
            -1 -> rest(at + 1, at)
            0 -> tail > 0 && (rest(at + 1, at + 1) || (tail > 1 && a[at] == b[at + 1] && a[at + 1] == b[at] && rest(at + 2, at + 2)))
            else -> false
        }
    }

    /** The best words that start one typo away from [key], without those in [skip]; [visit] counts them in tests. */
    internal fun completed(
        dictionary: Dictionary,
        key: String,
        neighbours: KeyNeighbours,
        offensive: Boolean,
        skip: Set<String>,
        visit: (() -> Unit)? = null
    ): List<Scored> {
        val best = ArrayList<Scored>(MAX + 1)
        for ((start, cost) in starts(key, neighbours)) {
            for (i in dictionary.prefixRange(start)) {
                visit?.invoke()
                val frequency = dictionary.frequency(i)
                if (frequency < MIN_FREQUENCY || (best.size == MAX && frequency - cost < best.last().score)) continue
                if (!offensive && dictionary.isOffensive(i)) continue
                val next = Scored(dictionary.word(i), frequency, frequency - cost)
                if (next.folded in skip) continue
                val known = best.indexOfFirst { it.folded == next.folded }
                if (known < 0) {
                    best += next
                } else if (BEST_FIRST.compare(next, best[known]) < 0) {
                    best[known] = next
                }
                best.sortWith(BEST_FIRST)
                if (best.size > MAX) best.removeAt(MAX)
            }
        }
        return best
    }

    /** Every start one typo away from [key], each with its cheapest cost. */
    internal fun starts(key: String, neighbours: KeyNeighbours): Map<String, Int> {
        val found = HashMap<String, Int>()
        fun add(start: String, cost: Int) {
            if (start != key) found.merge(start, cost, ::minOf)
        }
        for (i in key.indices) {
            val before = key.substring(0, i)
            val after = key.substring(i + 1)
            add(before + after, if (i > 0 && key[i - 1] == key[i]) COST_EXTRA_DOUBLE else COST_EXTRA)
            if (after.isNotEmpty()) add(before + after[0] + key[i] + after.substring(1), COST_SWAPPED)
            for (c in neighbours.letters) {
                add(before + c + after, if (neighbours.adjacent(key[i], c)) COST_NEIGHBOUR else COST_OTHER_LETTER)
                val missing =
                    when {
                        i == 0 -> COST_MISSING_FIRST
                        c == key[i] -> COST_MISSING_DOUBLE
                        else -> COST_MISSING
                    }
                add(before + c + key.substring(i), missing)
            }
        }
        return found
    }
}
