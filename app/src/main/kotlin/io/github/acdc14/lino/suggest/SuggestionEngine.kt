package io.github.acdc14.lino.suggest

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.dictionary.Dictionary
import java.util.concurrent.Executor

/**
 * Completions for the word being typed (suggestions/R3, R4, R6). Loading and lookups run on
 * [background]; results come back through [deliver] (the main thread), and a result for a word
 * that is no longer the latest request is dropped. Words are never logged or stored.
 */
class SuggestionEngine(
    private val source: (String) -> ByteArray?,
    private val background: Executor,
    private val deliver: Executor,
    private val onError: (String, Dictionary.Error) -> Unit = { _, _ -> }
) {
    @Volatile
    private var dictionary: Dictionary? = null

    @Volatile
    private var wanted: String? = null

    @Volatile
    private var latest = 0L

    /** The language whose dictionary is loaded, if any. */
    val language: String? get() = dictionary?.language

    /** Makes [language]'s dictionary the active one: the previous is released at once, the new one loads off the main thread. */
    fun setLanguage(language: String) {
        if (wanted == language) return
        wanted = language
        dictionary = null
        background.execute {
            if (wanted != language) return@execute
            when (val result = Dictionary.read(source(language), language)) {
                is Dictionary.Result.Loaded -> if (wanted == language) dictionary = result.dictionary
                is Dictionary.Result.Failed -> onError(language, result.error)
            }
        }
    }

    /** Looks up [word] off the main thread; [callback] gets its candidates unless a newer lookup was asked for first. */
    fun lookup(word: String, callback: (List<String>) -> Unit) = lookup(word, correct = false) { candidates, _ -> callback(candidates) }

    /** As [lookup]; with [correct], [callback] also gets the word's autocorrection, if any (autocorrect/R2). */
    fun lookup(word: String, correct: Boolean, callback: (List<String>, String?) -> Unit) {
        val id = ++latest
        background.execute {
            // Superseded before it ran: skip the scan too.
            if (id != latest) return@execute
            val loaded = dictionary
            val candidates = loaded?.let { candidates(it, word) }.orEmpty()
            val correction = if (correct && loaded != null && id == latest) Autocorrect.correction(loaded, word) else null
            deliver.execute { if (id == latest) callback(candidates, correction) }
        }
    }

    companion object {
        const val MAX_CANDIDATES = 3

        /** Up to [MAX_CANDIDATES] words starting with [word], most frequent first, in the typed case pattern (suggestions/R4). */
        fun candidates(dictionary: Dictionary, word: String): List<String> {
            if (word.isEmpty()) return emptyList()
            val range = dictionary.prefixRange(word)
            val best = ArrayList<Int>(MAX_CANDIDATES + 1)
            for (i in range) {
                if (dictionary.isOffensive(i)) continue
                val at = best.indexOfFirst { dictionary.frequency(it) < dictionary.frequency(i) }
                if (at >= 0) {
                    best.add(at, i)
                } else if (best.size < MAX_CANDIDATES) {
                    best.add(i)
                }
                if (best.size > MAX_CANDIDATES) best.removeAt(MAX_CANDIDATES)
            }
            return best.map { casePattern(word, dictionary.word(it)) }.distinct()
        }

        /** ALL CAPS (two letters or more) and Capitalized typing carry over; lowercase keeps the dictionary's form. */
        fun casePattern(typed: String, word: String): String {
            val letters = typed.filter(Char::isLetter)
            return when {
                letters.length > 1 && letters.all(Char::isUpperCase) -> word.uppercase()
                typed.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercaseChar() }
                else -> word
            }
        }
    }
}
