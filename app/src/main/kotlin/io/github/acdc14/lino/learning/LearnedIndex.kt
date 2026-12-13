package io.github.acdc14.lino.learning

import io.github.acdc14.lino.dictionary.Fold

/**
 * One language's learned words in memory, for the typing path (learning/R2): prefix lookups like
 * the dictionary's (case- and accent-insensitive) and the autocorrect exception. Immutable.
 */
class LearnedIndex(private val counts: Map<String, Int>) {
    private val keys = counts.keys.sortedWith(Fold.ORDER)
    private val folded = keys.map(Fold::word)
    private val byLower = counts.keys.associateBy { it.lowercase() }

    /** The stored form of [word] if any case of it is stored, so "lino" counts towards "Lino". */
    fun form(word: String): String? = byLower[word.lowercase()]

    /** Whether [word] is suggested and never autocorrected: stored and used at least [LearningPolicy.MIN_COUNT] times. */
    fun isLearned(word: String): Boolean = form(word)?.let { counts.getValue(it) >= LearningPolicy.MIN_COUNT } == true

    /** Learned words starting with [prefix], each with its ranking frequency. */
    fun completions(prefix: String): List<Pair<String, Int>> {
        if (prefix.isEmpty() || keys.isEmpty()) return emptyList()
        val key = Fold.word(prefix)
        var i = folded.binarySearch(key).let { if (it < 0) -it - 1 else it }
        val found = ArrayList<Pair<String, Int>>()
        while (i < keys.size && folded[i].startsWith(key)) {
            val count = counts.getValue(keys[i])
            if (count >= LearningPolicy.MIN_COUNT) found += keys[i] to LearningPolicy.frequency(count)
            i++
        }
        return found
    }

    fun with(word: String, count: Int): LearnedIndex = LearnedIndex(counts + (word to count))

    companion object {
        val EMPTY = LearnedIndex(emptyMap())
    }
}
