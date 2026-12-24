/*
 * Adapted from FlorisBoard's StatisticalGlideTypingClassifier, with another way to compare paths.
 * Copyright (C) 2025 The FlorisBoard Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.learning.LearnedIndex
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Compares a stroke with the path of each word that starts and ends near it (glide/R1). As in
 * FlorisBoard, words are discarded by their ends and length, and the fit counts with the word's
 * frequency. The fit itself is the cheapest way to give every letter, in order, a point of the stroke:
 * - how far each letter's key is from its point, squared;
 * - how far the stroke strays from the straight line between two letters, squared;
 * - how much longer or shorter than that line the stroke is.
 *
 * All in keys. The words are first ordered by a cost that the full one can't be below, so only those
 * that could still get in are compared in full. Keeps work arrays: one thread at a time.
 */
class PathRecognizer(private val dictionary: Dictionary, private val keys: GlideKeys) : GlideRecognizer {
    private val paths = WordPaths(dictionary, keys)

    /** From each key to each other, in keys. */
    private val lines =
        FloatArray(keys.size * keys.size) {
            val a = it / keys.size
            val b = it % keys.size
            hypot(keys.x(a) - keys.x(b), keys.y(a) - keys.y(b))
        }

    /** The stroke at even steps, in keys: [points] of them, [step] apart. */
    private val xs = FloatArray(MAX_POINTS)
    private val ys = FloatArray(MAX_POINTS)
    private var points = 0
    private var step = 0f

    /** Per key, the squared distance to each point and the least of them. */
    private val distances = Array(keys.size) { FloatArray(MAX_POINTS) }
    private val nearest = FloatArray(keys.size)

    /** Per pair of keys, [strays] once it has been needed for this stroke. */
    private val strays = arrayOfNulls<FloatArray>(keys.size * keys.size)
    private val strayed = BooleanArray(keys.size * keys.size)

    private val path = IntArray(WordPaths.MAX_KEYS)
    private var costs = FloatArray(MAX_POINTS)
    private var previous = FloatArray(MAX_POINTS)

    private var candidates = LongArray(START_CANDIDATES)
    private var candidateCount = 0

    /** Words compared in full for the last stroke (glide/R2). */
    internal var compared = 0
        private set

    override fun recognize(stroke: Stroke, learned: LearnedIndex, offensive: Boolean): List<String> {
        compared = 0
        if (!sample(stroke)) return emptyList()
        val own = learned.suggested()
        measureKeys()
        collect(own, offensive)
        return best(own).also { forget() }
    }

    /** Nothing of the stroke stays in the work arrays: it is typed text. */
    private fun forget() {
        xs.fill(0f)
        ys.fill(0f)
        distances.forEach { it.fill(0f) }
        nearest.fill(0f)
        strays.forEach { it?.fill(0f) }
        costs.fill(0f)
        previous.fill(0f)
        path.fill(0)
        candidates.fill(0L, 0, candidateCount)
    }

    /** Reads [stroke] at even steps; false when it is only a point. */
    private fun sample(stroke: Stroke): Boolean {
        var length = 0f
        for (i in 1 until stroke.size) length += pieceLength(stroke, i)
        if (length < MIN_LENGTH) return false
        points = (length / STEP).toInt().coerceIn(MIN_POINTS, MAX_POINTS)
        step = length / (points - 1)
        var end = 1
        var before = 0f
        var piece = pieceLength(stroke, end)
        for (i in 0 until points) {
            while (end < stroke.size - 1 && before + piece < i * step) {
                before += piece
                piece = pieceLength(stroke, ++end)
            }
            val part = if (piece > 0f) ((i * step - before) / piece).coerceIn(0f, 1f) else 0f
            xs[i] = (stroke.x(end - 1) + part * (stroke.x(end) - stroke.x(end - 1))) / keys.width
            ys[i] = (stroke.y(end - 1) + part * (stroke.y(end) - stroke.y(end - 1))) / keys.height
        }
        return true
    }

    private fun pieceLength(stroke: Stroke, i: Int) =
        hypot((stroke.x(i) - stroke.x(i - 1)) / keys.width, (stroke.y(i) - stroke.y(i - 1)) / keys.height)

    private fun measureKeys() {
        strayed.fill(false)
        for (key in 0 until keys.size) {
            var least = Float.MAX_VALUE
            for (i in 0 until points) {
                val dx = xs[i] - keys.x(key)
                val dy = ys[i] - keys.y(key)
                val d = dx * dx + dy * dy
                distances[key][i] = d
                if (d < least) least = d
            }
            nearest[key] = least
        }
    }

    /** Gathers the words that could fit, each with the least it can cost. Learned ones are numbered after the dictionary's. */
    private fun collect(own: List<Pair<String, Int>>, offensive: Boolean) {
        candidateCount = 0
        var near = 0
        for (key in 0 until keys.size) if (nearest[key] <= REACH * REACH) near = near or WordPaths.bit(key)
        for (first in 0 until keys.size) {
            if (!startsNear(first)) continue
            for (last in 0 until keys.size) {
                if (!endsNear(last)) continue
                paths.between(first, last, near) { word ->
                    if (offensive || !dictionary.isOffensive(word)) add(word, paths.read(word, path), dictionary.frequency(word))
                }
            }
        }
        own.forEachIndexed { i, (word, frequency) ->
            val n = paths.read(word, path)
            if (n > 0 && startsNear(path[0]) && endsNear(path[n - 1])) add(dictionary.size + i, n, frequency)
        }
        candidates.sort(0, candidateCount)
    }

    private fun startsNear(key: Int) = distances[key][0] <= REACH * REACH

    private fun endsNear(key: Int) = distances[key][points - 1] <= REACH * REACH

    /** Adds the word whose [n] keys are in [path], unless the stroke can't draw it. */
    private fun add(word: Int, n: Int, frequency: Int) {
        var least = distances[path[0]][0] + distances[path[n - 1]][points - 1]
        var straight = 0f
        for (k in 1 until n) {
            if (nearest[path[k]] > REACH * REACH) return
            if (k < n - 1) least += nearest[path[k]]
            straight += line(path[k - 1], path[k])
        }
        least += LENGTH_COST * abs((points - 1) * step - straight)
        if (least > worstFit(n)) return
        if (candidateCount == candidates.size) candidates = candidates.copyOf(candidateCount * 2)
        // Ordered by cost, then by word: the dictionary's before the learned ones.
        candidates[candidateCount++] = (((least + rarity(frequency)) * COST_SCALE).toLong() shl WORD_BITS) or word.toLong()
    }

    private fun best(own: List<Pair<String, Int>>): List<String> {
        val words = ArrayList<String>(GlideRecognizer.MAX_RESULTS + 1)
        val totals = ArrayList<Float>(GlideRecognizer.MAX_RESULTS + 1)
        val most = max(FEW_WORDS, (dictionary.size + own.size) / COMPARED_SHARE)
        for (c in 0 until candidateCount) {
            val limit = if (words.size == GlideRecognizer.MAX_RESULTS) totals.last() else Float.MAX_VALUE
            if (compared == most || (candidates[c] shr WORD_BITS) / COST_SCALE >= limit) break
            val i = (candidates[c] and WORD_MASK).toInt()
            val learned = own.getOrNull(i - dictionary.size)
            val n = if (learned == null) paths.read(i, path) else paths.read(learned.first, path)
            val rarity = rarity(learned?.second ?: dictionary.frequency(i))
            compared++
            val fit = fit(n, minOf(worstFit(n), limit - rarity))
            if (fit == NO_FIT) continue
            val word = learned?.first ?: dictionary.word(i)
            if (word in words) continue
            val at = totals.indexOfFirst { fit + rarity < it }.let { if (it < 0) words.size else it }
            words.add(at, word)
            totals.add(at, fit + rarity)
            if (words.size > GlideRecognizer.MAX_RESULTS) {
                words.removeAt(words.lastIndex)
                totals.removeAt(totals.lastIndex)
            }
        }
        return words
    }

    /**
     * What it costs to draw the [n] keys in [path] with the stroke, or [NO_FIT] from [limit] up. For
     * each key in turn, the cost of having it at each point, from the costs of the key before.
     */
    private fun fit(n: Int, limit: Float): Float {
        // What the keys still to come cost at least: a point that can't end under the limit is left out.
        var ahead = 0f
        for (k in 1 until n - 1) ahead += nearest[path[k]]
        val ends = points - 1
        if (n == 1) {
            val fit = distances[path[0]][0] + distances[path[0]][ends] + strays(path[0], path[0])[points] + LENGTH_COST * ends * step
            return if (fit < limit) fit else NO_FIT
        }
        costs.fill(NO_FIT, 0, points)
        costs[0] = distances[path[0]][0]
        var first = 0
        var last = 0
        for (k in 1 until n) {
            val swap = previous
            previous = costs
            costs = swap
            costs.fill(NO_FIT, 0, points)
            val strays = strays(path[k - 1], path[k])
            val line = line(path[k - 1], path[k])
            val longest = ((line + SLACK) / step).toInt()
            val shortest = max(0, ((line - SLACK) / step).toInt())
            if (k < n - 1) ahead -= nearest[path[k]]
            val room = limit - ahead
            var low = points
            var high = -1
            for (i in (if (k == n - 1) ends else first)..minOf(ends, last + longest)) {
                val here = distances[path[k]][i]
                var cheapest = room - here
                for (from in max(first, i - longest)..minOf(last, i - shortest)) {
                    if (previous[from] >= cheapest) continue
                    val cost = previous[from] + strays[i + 1] - strays[from + 1] + LENGTH_COST * abs((i - from) * step - line)
                    if (cost < cheapest) cheapest = cost
                }
                if (cheapest >= room - here) continue
                costs[i] = cheapest + here
                if (i < low) low = i
                high = i
            }
            if (high < 0) return NO_FIT
            first = low
            last = high
        }
        return costs[ends]
    }

    /** The distance from the stroke to the line from key [a] to key [b], squared and added up along the stroke: up to point `i - 1` at `i`. */
    private fun strays(a: Int, b: Int): FloatArray {
        val pair = a * keys.size + b
        val sums = strays[pair] ?: FloatArray(MAX_POINTS + 1).also { strays[pair] = it }
        if (strayed[pair]) return sums
        strayed[pair] = true
        val dx = keys.x(b) - keys.x(a)
        val dy = keys.y(b) - keys.y(a)
        val squared = dx * dx + dy * dy
        for (i in 0 until points) {
            val px = xs[i] - keys.x(a)
            val py = ys[i] - keys.y(a)
            val along = if (squared > 0f) ((px * dx + py * dy) / squared).coerceIn(0f, 1f) else 0f
            val ex = px - along * dx
            val ey = py - along * dy
            sums[i + 1] = sums[i] + (ex * ex + ey * ey) * step
        }
        return sums
    }

    private fun line(a: Int, b: Int) = lines[a * keys.size + b]

    private fun rarity(frequency: Int) = RARITY_COST * (MAX_FREQUENCY - frequency) / MAX_FREQUENCY

    /** Past this, a stroke doesn't draw a word of [n] keys at all. */
    private fun worstFit(n: Int) = WORST_FIT * (n + 1)

    // The costs and distances were tuned with FUTO's recorded swipes (docs/decisions.md).
    private companion object {
        const val MIN_LENGTH = 0.5f
        const val STEP = 0.35f
        const val MIN_POINTS = 12
        const val MAX_POINTS = 56

        /** How far from a letter's key the stroke may pass, in keys. */
        const val REACH = 1.6f

        /** How much the stroke between two letters may differ from the line, in keys. */
        const val SLACK = 2f
        const val LENGTH_COST = 0.5f
        const val RARITY_COST = 8f
        const val WORST_FIT = 1.5f
        const val MAX_FREQUENCY = 255f

        /** At most one word in this many is compared in full (glide/R2). */
        const val COMPARED_SHARE = 20

        /** Always compared: a share of a tiny dictionary would be nothing. */
        const val FEW_WORDS = 100
        const val START_CANDIDATES = 1024
        const val NO_FIT = Float.MAX_VALUE

        const val COST_SCALE = 1000f
        const val WORD_BITS = 32
        const val WORD_MASK = 0xFFFFFFFFL
    }
}
