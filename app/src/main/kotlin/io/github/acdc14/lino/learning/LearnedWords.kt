package io.github.acdc14.lino.learning

/** A word added by hand (learning/R6) and what its undo brings back: the row it replaced and whether it was a deleted word (learning/R8). */
class AddedWord(val word: LearnedWord, val before: LearnedWord?, val wasDeleted: Boolean)

/**
 * What the keyboard needs from the learned words (learning/R2, R6, R7): the counts in a language,
 * one more use of a word, adding one by hand and undoing it, and the daily expiry.
 */
interface LearnedStore {
    /** Word → count in [language]. */
    fun counts(language: String): Map<String, Int>

    /** Records one use of [word] in [language] at [at] (UTC epoch ms); returns its new count, or null if the user deleted the word (learning/R8). */
    fun learn(language: String, word: String, at: Long): Int?

    /** Stores [word] by hand with at least [uses] uses; a deleted word stops being one. */
    fun add(language: String, word: String, uses: Int, at: Long): AddedWord

    fun undoAdd(added: AddedWord)

    /** Deletes words used once and last used before [cutoff] (UTC epoch ms); returns how many. */
    fun expire(cutoff: Long): Int
}

/** The learned words screen's data (learning/R5); every call blocks, so callers run it off the main thread. */
interface LearnedWordsRepository : LearnedStore {
    fun total(): Int

    /** How many deleted words are recorded (learning/R8). */
    fun deletedCount(): Int

    /** Up to [limit] words A–Z after [after], or from the first one. */
    fun page(after: LearnedWord?, limit: Int): List<LearnedWord>

    /** Deletes [word] and records it, so typing never learns it again (learning/R8). */
    fun delete(word: LearnedWord)

    /** Puts a deleted word back as it was (Undo); it can be learned again. */
    fun restore(word: LearnedWord)

    /** Erases the learned words and the record of the deleted ones. */
    fun deleteAll()

    /** Every learned word A–Z, once each: what Export writes. */
    fun words(): List<String>
}

/** The repository over Room. */
class RoomLearnedWords(private val dao: LearnedWordsDao) : LearnedWordsRepository {
    override fun counts(language: String): Map<String, Int> = dao.inLanguage(language).associate { it.word to it.count }

    override fun learn(language: String, word: String, at: Long): Int? = dao.learn(language, word, at)

    override fun add(language: String, word: String, uses: Int, at: Long): AddedWord = dao.add(language, word, uses, at)

    override fun undoAdd(added: AddedWord) = dao.undoAdd(added)

    override fun expire(cutoff: Long): Int = dao.expire(cutoff)

    override fun total(): Int = dao.count()

    override fun deletedCount(): Int = dao.deletedCount()

    override fun page(after: LearnedWord?, limit: Int): List<LearnedWord> =
        if (after == null) dao.firstPage(limit) else dao.pageAfter(after.word, after.language, limit)

    override fun delete(word: LearnedWord) = dao.delete(word)

    override fun restore(word: LearnedWord) = dao.restore(word)

    override fun deleteAll() = dao.deleteAll()

    override fun words(): List<String> = dao.words()
}
