package io.github.acdc14.lino.suggest

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.learning.LearnedIndex
import io.github.acdc14.lino.learning.LearnedStore
import io.github.acdc14.lino.learning.LearningPolicy
import java.util.concurrent.Executor

/**
 * Completions for the word being typed (suggestions/R3, R4, R6). Loading and lookups run on
 * [background]; results come back through [deliver] (the main thread), and a result for a word
 * that is no longer the latest request is dropped. Words are never logged; only [learn] stores
 * one, in [store], while learning is on (learning/R2).
 */
class SuggestionEngine(
    private val source: (String) -> ByteArray?,
    private val background: Executor,
    private val deliver: Executor,
    private val store: LearnedStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    /** The learned words store failed; learning and learned suggestions pause until the next reload. */
    private val onStoreError: (RuntimeException) -> Unit = {},
    private val onError: (String, Dictionary.Error) -> Unit = { _, _ -> }
) {
    @Volatile
    private var dictionary: Dictionary? = null

    @Volatile
    private var wanted: String? = null

    @Volatile
    private var latest = 0L

    @Volatile
    private var learning = false

    /** The active language's learned words, empty while learning is off (learning/R1). */
    @Volatile
    private var learned = LearnedIndex.EMPTY

    /** The language whose dictionary is loaded, if any. */
    val language: String? get() = dictionary?.language

    /** Makes [language]'s dictionary the active one: the previous is released at once, the new one loads off the main thread. */
    fun setLanguage(language: String) {
        if (wanted == language) return
        wanted = language
        dictionary = null
        learned = LearnedIndex.EMPTY
        background.execute {
            if (wanted != language) return@execute
            when (val result = Dictionary.read(source(language), language)) {
                is Dictionary.Result.Loaded -> if (wanted == language) dictionary = result.dictionary
                is Dictionary.Result.Failed -> onError(language, result.error)
            }
            reloadLearned(language)
        }
    }

    /**
     * Turns learning on or off (learning/R1). On, the learned words are read again off the main
     * thread, so deletions made in settings apply from the next show; off, they are not used.
     */
    fun setLearning(on: Boolean) {
        learning = on
        if (!on) learned = LearnedIndex.EMPTY
        val language = wanted ?: return
        if (on) background.execute { reloadLearned(language) }
    }

    /**
     * One committed use of [word] (learning/R2): stored unless the dictionary knows it or it isn't
     * a word. The caller has checked the field allows learning (learning/R3).
     */
    fun learn(word: String) {
        if (!learning || store == null) return
        // The language it was typed in, even if a switch comes before the task runs.
        val loaded = dictionary ?: return
        background.execute {
            if (!learning || !LearningPolicy.accepts(word) || !loaded.exactRange(word).isEmpty()) return@execute
            val form = learned.takeIf { wanted == loaded.language }?.form(word) ?: word
            val count = guarded { store.learn(loaded.language, form, clock()) } ?: return@execute
            if (learning && wanted == loaded.language) learned = learned.with(form, count)
        }
    }

    private fun reloadLearned(language: String) {
        if (!learning || store == null || wanted != language) return
        val counts = guarded { store.counts(language) } ?: return
        if (learning && wanted == language) learned = LearnedIndex(counts)
    }

    /** Store errors (Room, SQLite) never reach the keyboard: they are reported and the call is skipped. */
    private inline fun <T> guarded(block: () -> T): T? = try {
        block()
    } catch (e: RuntimeException) {
        onStoreError(e)
        null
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
            val known = learned
            val candidates = candidates(loaded, word, known)
            // Learned words are never corrected (learning/R2).
            val correction = if (correct && loaded != null && id == latest &&
                !known.isLearned(word)
            ) {
                Autocorrect.correction(loaded, word)
            } else {
                null
            }
            deliver.execute { if (id == latest) callback(candidates, correction) }
        }
    }

    companion object {
        const val MAX_CANDIDATES = 3

        /**
         * Up to [MAX_CANDIDATES] words starting with [word], most frequent first, in the typed case
         * pattern (suggestions/R4); [learned] words rank among the dictionary's (learning/R2).
         */
        fun candidates(dictionary: Dictionary?, word: String, learned: LearnedIndex = LearnedIndex.EMPTY): List<String> {
            if (word.isEmpty()) return emptyList()
            val fromDictionary = dictionary?.let { best(it, word) }.orEmpty()
            return (fromDictionary + learned.completions(word))
                .sortedByDescending { it.second }
                .map { casePattern(word, it.first) }
                .distinct()
                .take(MAX_CANDIDATES)
        }

        /** The dictionary's [MAX_CANDIDATES] most frequent words starting with [word], with their frequencies. */
        private fun best(dictionary: Dictionary, word: String): List<Pair<String, Int>> {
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
            return best.map { dictionary.word(it) to dictionary.frequency(it) }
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
