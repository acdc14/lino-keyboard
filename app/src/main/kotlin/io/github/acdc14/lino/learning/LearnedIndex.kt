package io.github.acdc14.lino.learning

import io.github.acdc14.lino.dictionary.Fold

/**
 * One language's learned words in memory, for the typing path (learning/R2): prefix lookups like
 * the dictionary's (case- and accent-insensitive) and the autocorrect exception. Immutable.
 * [near] tells whether a word is one edit from a common dictionary word; it is asked once per
 * word, when the index is built, and only for counts where it decides (learning/R2).
 */
class LearnedIndex private constructor(
    private val counts: Map<String, Int>,
    /** The words that are suggested. */
    private val shown: Set<String>,
    private val near: (String) -> Boolean
) {
    constructor(counts: Map<String, Int>, near: (String) -> Boolean = { false }) :
        this(counts, counts.filterTo(HashMap()) { (word, count) -> LearningPolicy.suggested(count) { near(word) } }.keys, near)

    private val keys = counts.keys.sortedWith(Fold.ORDER)
    private val folded = keys.map(Fold::word)
    private val byLower = counts.keys.associateBy { it.lowercase() }

    /** The stored form of [word] if any case of it is stored, so "lino" counts towards "Lino". */
    fun form(word: String): String? = byLower[word.lowercase()]

    /** Uses of [word] (any case) so far; 0 when it isn't stored. */
    fun count(word: String): Int = form(word)?.let(counts::getValue) ?: 0

    /** Whether [word] is suggested, and so never autocorrected: stored and used as often as its threshold needs. */
    fun isLearned(word: String): Boolean = form(word)?.let { it in shown } == true

    /** Every word that is suggested, each with its ranking frequency. */
    fun suggested(): List<Pair<String, Int>> = ranked

    private val ranked by lazy { keys.filter { it in shown }.map { it to LearningPolicy.frequency(counts.getValue(it)) } }

    /** Learned words starting with [prefix], each with its ranking frequency. */
    fun completions(prefix: String): List<Pair<String, Int>> {
        if (prefix.isEmpty() || keys.isEmpty()) return emptyList()
        val key = Fold.word(prefix)
        var i = folded.binarySearch(key).let { if (it < 0) -it - 1 else it }
        val found = ArrayList<Pair<String, Int>>()
        while (i < keys.size && folded[i].startsWith(key)) {
            if (keys[i] in shown) found += keys[i] to LearningPolicy.frequency(counts.getValue(keys[i]))
            i++
        }
        return found
    }

    /** Only [word]'s nearness is asked again. */
    fun with(word: String, count: Int): LearnedIndex =
        LearnedIndex(counts + (word to count), if (LearningPolicy.suggested(count) { near(word) }) shown + word else shown - word, near)

    fun without(word: String): LearnedIndex = LearnedIndex(counts - word, shown - word, near)

    companion object {
        val EMPTY = LearnedIndex(emptyMap())
    }
}
