package io.github.acdc14.lino.suggest

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.emoji.EmojiMatcher
import io.github.acdc14.lino.glide.GlideWords
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.learning.AddedWord
import io.github.acdc14.lino.learning.LearnedIndex
import io.github.acdc14.lino.learning.LearnedStore
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.learning.LearningPolicy
import java.util.concurrent.Executor

/**
 * Completions for the word being typed (suggestions/R3, R4, R6). Loading and lookups run on
 * [background]; results come back through [deliver] (the main thread), and a result for a word
 * that is no longer the latest request is dropped. Words are never logged; only [learn] (in
 * Automatic) and [add] (Manual or Automatic) store one, in [store] (learning/R1, R2, R6).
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

    /** Tests count the searches for corrections (suggestions/R12). */
    internal var onSearch: () -> Unit = {}

    @Volatile
    private var mode = LearningMode.OFF

    /** The last word added by hand, for its undo (learning/R6). Background thread only. */
    private var added: AddedWord? = null

    /** Whether a word is one edit from a common word of [nearLanguage]'s dictionary, kept across reloads. Background thread only. */
    private val nearCache = HashMap<String, Boolean>()
    private var nearLanguage: String? = null

    /** When the last expiry ran (learning/R7). Background thread only. */
    private var expired: Long? = null

    /** The active language's learned words, empty while learning is off (learning/R1). */
    @Volatile
    private var learned = LearnedIndex.EMPTY

    /** Matches words to emoji (suggestions/R8); null until the emoji catalog has loaded. */
    @Volatile
    var emoji: EmojiMatcher? = null

    /** Whether words flagged as offensive are offered (suggestions/R10); never by autocorrect. */
    @Volatile
    var offensiveWords = false

    /** The language whose dictionary is loaded, if any. */
    val language: String? get() = dictionary?.language

    /** What a glide can write now (glide/R1); null until the dictionary has loaded. */
    fun glideWords(): GlideWords? = dictionary?.let { GlideWords(it, learned, offensiveWords) }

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
            // The new language's emoji index, before its first word (suggestions/R8).
            if (wanted == language) emoji?.prepare(language)
        }
    }

    /**
     * Sets the learning mode (learning/R1). Manual or Automatic: the learned words are read again
     * off the main thread, so deletions made in settings apply from the next show; Off: they are
     * not used.
     */
    fun setLearning(mode: LearningMode) {
        this.mode = mode
        if (!mode.usesWords) learned = LearnedIndex.EMPTY
        val language = wanted ?: return
        if (mode.usesWords) background.execute { reloadLearned(language) }
    }

    /**
     * One committed use of [word] (learning/R2), in Automatic only: stored unless the dictionary
     * knows it, it isn't a word or the user deleted it (learning/R8). The caller has checked the field allows learning (learning/R3).
     */
    fun learn(word: String) {
        if (mode != LearningMode.AUTOMATIC || store == null) return
        // The language it was typed in, even if a switch comes before the task runs.
        val loaded = dictionary ?: return
        background.execute {
            if (mode != LearningMode.AUTOMATIC || !LearningPolicy.accepts(word) || !loaded.exactRange(word).isEmpty()) return@execute
            val form = learned.takeIf { wanted == loaded.language }?.form(word) ?: word
            val count = guarded { store.learn(loaded.language, form, clock()) } ?: return@execute
            if (mode.usesWords && wanted == loaded.language) learned = learned.with(form, count)
        }
    }

    /**
     * Whether [word] can be added by hand (learning/R6): Manual or Automatic, a word by R2's rules,
     * unknown to the dictionary (any case or accents) and not suggested yet. The caller checks the field.
     */
    fun addable(word: String): Boolean {
        val loaded = dictionary ?: return false
        return mode.usesWords && store != null && LearningPolicy.accepts(word) && loaded.exactRange(word).isEmpty() &&
            !learned.isLearned(word)
    }

    /** Adds [word] by hand (learning/R6): stored with the uses its threshold needs, so it is suggested at once. */
    fun add(word: String) {
        if (!addable(word)) return
        val loaded = dictionary ?: return
        background.execute {
            val language = loaded.language
            if (!mode.usesWords || wanted != language) return@execute
            val form = learned.form(word) ?: word
            guarded {
                val stored = store?.add(language, form, LearningPolicy.threshold(near(loaded)(form)), clock()) ?: return@execute
                added = stored
                if (mode.usesWords && wanted == language) learned = learned.with(form, stored.word.count)
            }
        }
    }

    /** Undoes the last [add] of [word]: its previous row comes back, or it is removed (learning/R6), deleted again if it was (learning/R8). */
    fun undoAdd(word: String) {
        background.execute {
            val last = added?.takeIf { it.word.word.equals(word, ignoreCase = true) } ?: return@execute
            added = null
            guarded {
                store?.undoAdd(last)
                val before = last.before
                if (mode.usesWords && wanted == last.word.language) {
                    learned = if (before != null) learned.with(before.word, before.count) else learned.without(last.word.word)
                }
            }
        }
    }

    /**
     * Deletes single-use words unused for [LearningPolicy.EXPIRY_DAYS] (learning/R7), off the main
     * thread and at most once a day, in every mode.
     */
    fun expire() {
        val s = store ?: return
        background.execute {
            val now = clock()
            val last = expired
            if (last != null && now - last < LearningPolicy.DAY_MS) return@execute
            expired = now
            guarded { s.expire(now - LearningPolicy.EXPIRY_DAYS * LearningPolicy.DAY_MS) }
        }
    }

    private fun reloadLearned(language: String) {
        if (!mode.usesWords || store == null || wanted != language) return
        val counts = guarded { store.counts(language) } ?: return
        val loaded = dictionary?.takeIf { it.language == language }
        if (mode.usesWords && wanted == language) learned = LearnedIndex(counts, near(loaded))
    }

    /** Nearness in [loaded]'s language, each word computed once (learning/R2): a reload on every show asks again for the same words. */
    private fun near(loaded: Dictionary?): (String) -> Boolean {
        if (loaded == null) return { false }
        if (nearLanguage != loaded.language) {
            nearCache.clear()
            nearLanguage = loaded.language
        }
        return { word -> nearCache.getOrPut(word) { Autocorrect.nearCommon(loaded, word) } }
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
    fun lookup(word: String, correct: Boolean, callback: (List<String>, String?) -> Unit) =
        lookup(word, correct, withEmoji = false) { candidates, correction, _ -> callback(candidates, correction) }

    /** As [lookup]; [withEmoji] also matches the word's emoji (suggestions/R8), null for none. */
    fun lookup(word: String, correct: Boolean, withEmoji: Boolean, callback: (List<String>, String?, String?) -> Unit) =
        lookup(word, correct, withEmoji, neighbours = null) { callback(it.completions, it.correction, it.emoji) }

    /**
     * What a lookup found for a word: its [completions] (suggestions/R4), the suggested
     * [corrections] of a typo (suggestions/R12), its autocorrection [correction] and its [emoji].
     */
    class Result(val completions: List<String>, val corrections: SuggestedCorrections.Found, val correction: String?, val emoji: String?)

    /**
     * As [lookup]; with the layout's [neighbours], also the corrections to suggest for a typo
     * (suggestions/R12). Among the matching emoji, the first of [recents] wins (suggestions/R8).
     */
    fun lookup(
        word: String,
        correct: Boolean,
        withEmoji: Boolean,
        neighbours: KeyNeighbours?,
        recents: List<String> = emptyList(),
        callback: (Result) -> Unit
    ) {
        val id = ++latest
        background.execute {
            // Superseded before it ran: skip the scan too.
            if (id != latest) return@execute
            val loaded = dictionary
            val known = learned
            val offensive = offensiveWords
            val completions = completions(loaded, word, known, offensive)
            // Learned words are never corrected (learning/R2).
            val correction = if (correct && loaded != null && id == latest &&
                !known.isLearned(word)
            ) {
                Autocorrect.correction(loaded, word)
            } else {
                null
            }
            val corrections =
                if (neighbours != null && loaded != null && id == latest) {
                    SuggestedCorrections.find(loaded, word, completions, neighbours, known, offensive, onSearch)
                } else {
                    SuggestedCorrections.Found.NONE
                }
            val emoji = if (withEmoji && id == latest) match(word, recents) else null
            val result = Result(completions.map { it.first }, corrections, correction, emoji)
            deliver.execute { if (id == latest) callback(result) }
        }
    }

    /** The emoji for a word just committed (suggestions/R8), off the main thread; dropped if a newer lookup was asked for. */
    fun emojiFor(word: String, recents: List<String>, callback: (String?) -> Unit) {
        val id = ++latest
        background.execute {
            if (id != latest) return@execute
            val emoji = match(word, recents)
            deliver.execute { if (id == latest) callback(emoji) }
        }
    }

    private fun match(word: String, recents: List<String>): String? {
        val language = wanted ?: return null
        return if (word.isEmpty()) null else emoji?.match(word, language, recents)
    }

    companion object {
        const val MAX_CANDIDATES = 3

        /**
         * Up to [MAX_CANDIDATES] words starting with [word], most frequent first, in the typed case
         * pattern (suggestions/R4); [learned] words rank among the dictionary's (learning/R2), and those
         * flagged as offensive only with [offensive] (suggestions/R10).
         */
        fun candidates(
            dictionary: Dictionary?,
            word: String,
            learned: LearnedIndex = LearnedIndex.EMPTY,
            offensive: Boolean = false
        ): List<String> = completions(dictionary, word, learned, offensive).map { it.first }

        /** As [candidates], each with its frequency. */
        private fun completions(dictionary: Dictionary?, word: String, learned: LearnedIndex, offensive: Boolean): List<Pair<String, Int>> {
            if (word.isEmpty()) return emptyList()
            val fromDictionary = dictionary?.let { best(it, word, offensive) }.orEmpty()
            return (fromDictionary + learned.completions(word))
                .sortedByDescending { it.second }
                .map { casePattern(word, it.first) to it.second }
                .distinctBy { it.first }
                .take(MAX_CANDIDATES)
        }

        /** The dictionary's [MAX_CANDIDATES] most frequent words starting with [word], with their frequencies. */
        private fun best(dictionary: Dictionary, word: String, offensive: Boolean): List<Pair<String, Int>> {
            val range = dictionary.prefixRange(word)
            val best = ArrayList<Int>(MAX_CANDIDATES + 1)
            for (i in range) {
                if (!offensive && dictionary.isOffensive(i)) continue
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
