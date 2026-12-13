package io.github.acdc14.lino.learning

/**
 * What the keyboard needs from the learned words (learning/R2, R6, R7): the counts in a language,
 * one more use of a word, adding one by hand and undoing it, and the daily expiry.
 */
interface LearnedStore {
    /** Word → count in [language]. */
    fun counts(language: String): Map<String, Int>

    /** Records one use of [word] in [language] at [at] (UTC epoch ms); returns its new count. */
    fun learn(language: String, word: String, at: Long): Int

    fun find(language: String, word: String): LearnedWord?

    /** Stores [word] as given, replacing the row of the same word and language. */
    fun put(word: LearnedWord)

    fun remove(language: String, word: String)

    /** Deletes words used once and last used before [cutoff] (UTC epoch ms); returns how many. */
    fun expire(cutoff: Long): Int
}

/** The learned words screen's data (learning/R5); every call blocks, so callers run it off the main thread. */
interface LearnedWordsRepository : LearnedStore {
    fun total(): Int

    /** Up to [limit] words A–Z after [after], or from the first one. */
    fun page(after: LearnedWord?, limit: Int): List<LearnedWord>

    fun delete(word: LearnedWord)

    /** Puts a deleted word back as it was (Undo). */
    fun restore(word: LearnedWord)

    fun deleteAll()

    /** Every learned word A–Z, once each: what Export writes. */
    fun words(): List<String>
}

/** The repository over Room. */
class RoomLearnedWords(private val dao: LearnedWordsDao) : LearnedWordsRepository {
    override fun counts(language: String): Map<String, Int> = dao.inLanguage(language).associate { it.word to it.count }

    override fun learn(language: String, word: String, at: Long): Int = dao.learn(language, word, at)

    override fun find(language: String, word: String): LearnedWord? = dao.find(language, word)

    override fun put(word: LearnedWord) = dao.put(word)

    override fun remove(language: String, word: String) = dao.remove(language, word)

    override fun expire(cutoff: Long): Int = dao.expire(cutoff)

    override fun total(): Int = dao.count()

    override fun page(after: LearnedWord?, limit: Int): List<LearnedWord> =
        if (after == null) dao.firstPage(limit) else dao.pageAfter(after.word, after.language, limit)

    override fun delete(word: LearnedWord) = dao.delete(word)

    override fun restore(word: LearnedWord) = dao.put(word)

    override fun deleteAll() = dao.deleteAll()

    override fun words(): List<String> = dao.words()
}
