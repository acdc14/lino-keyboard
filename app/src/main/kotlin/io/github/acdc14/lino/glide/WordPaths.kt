package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary

/**
 * The keys each word of [dictionary] passes over [keys], and the words by their first and last key,
 * so that a stroke only looks at those that start and end near it. Paths aren't kept: they are read
 * from the dictionary's letters each time.
 */
internal class WordPaths(private val dictionary: Dictionary, private val keys: GlideKeys) {
    /** Where the words of each first and last key start in [order]. */
    private val starts = IntArray(keys.size * keys.size + 1)
    private val order: IntArray

    /** The keys of each word in [order], a [bit] each: a word with one out of reach is passed over without reading it. */
    private val sets: IntArray

    init {
        val path = IntArray(MAX_KEYS)
        val bucket = IntArray(dictionary.size)
        val set = IntArray(dictionary.size)
        for (i in bucket.indices) {
            val n = read(i, path)
            bucket[i] = if (n == 0) NO_PATH else bucket(path[0], path[n - 1])
            if (n > 0) starts[bucket[i] + 1]++
            for (k in 0 until n) set[i] = set[i] or bit(path[k])
        }
        for (b in 1 until starts.size) starts[b] += starts[b - 1]
        order = IntArray(starts.last())
        sets = IntArray(order.size)
        val next = starts.copyOf()
        for (i in bucket.indices) {
            if (bucket[i] == NO_PATH) continue
            val at = next[bucket[i]]++
            order[at] = i
            sets[at] = set[i]
        }
    }

    private fun bucket(first: Int, last: Int) = first * keys.size + last

    /** Calls [use] with each word that starts on key [first], ends on key [last] and stays on the [near] keys, a [bit] each. */
    inline fun between(first: Int, last: Int, near: Int, use: (Int) -> Unit) {
        for (o in starts[bucket(first, last)] until starts[bucket(first, last) + 1]) if (sets[o] and near.inv() == 0) use(order[o])
    }

    /** Writes word [i]'s keys to [out] and returns how many; 0 when it can't be drawn. */
    fun read(i: Int, out: IntArray): Int = read(dictionary.length(i), out) { dictionary.char(i, it) }

    fun read(word: String, out: IntArray): Int = read(word.length, out) { word[it] }

    /** A doubled letter is one key; a word needs two letters, all of them on the page (glide/R1). */
    private inline fun read(length: Int, out: IntArray, char: (Int) -> Char): Int {
        var n = 0
        var letters = 0
        for (c in 0 until length) {
            val key = keys.of(char(c))
            if (key == GlideKeys.SKIPPED) continue
            if (key == GlideKeys.NONE) return 0
            letters++
            if (n > 0 && out[n - 1] == key) continue
            if (n == out.size) return 0
            out[n++] = key
        }
        return if (letters < MIN_LETTERS) 0 else n
    }

    companion object {
        /** Keys in the longest word that is recognized. */
        const val MAX_KEYS = 32

        /** Past 32 letters two keys share a bit, which only passes over fewer words. */
        fun bit(key: Int): Int = 1 shl (key % Int.SIZE_BITS)

        private const val MIN_LETTERS = 2
        private const val NO_PATH = -1
    }
}
