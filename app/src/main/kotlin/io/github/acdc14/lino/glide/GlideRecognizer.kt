package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.learning.LearnedIndex

/** The words a glide can write (glide/R1): the [dictionary]'s, flagged ones only with [offensive], and the suggested [learned] ones. */
class GlideWords(val dictionary: Dictionary, val learned: LearnedIndex = LearnedIndex.EMPTY, val offensive: Boolean = false)

/**
 * Finds the words a stroke draws (glide/R1), for one dictionary and one placing of the keys. An
 * interface so that another recognizer can take the place of [PathRecognizer].
 */
interface GlideRecognizer {
    /** Up to [MAX_RESULTS] words, best first; empty when none fits. */
    fun recognize(stroke: Stroke, learned: LearnedIndex, offensive: Boolean): List<String>

    companion object {
        const val MAX_RESULTS = 3
    }
}
