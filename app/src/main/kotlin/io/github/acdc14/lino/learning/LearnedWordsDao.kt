package io.github.acdc14.lino.learning

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * Learned and deleted words (learning/R4, R8). Blocking calls: Room refuses them on the main thread, so callers
 * run them on a background thread. Lists sort A–Z ignoring case; ties by exact word, then language.
 */
@Dao
abstract class LearnedWordsDao {
    @Query("SELECT * FROM learned_words WHERE language = :language AND word = :word")
    abstract fun find(language: String, word: String): LearnedWord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun put(word: LearnedWord)

    /** One more use of [word]; returns its new count, or null if the user deleted it: then nothing is stored (learning/R8). */
    @Transaction
    open fun learn(language: String, word: String, at: Long): Int? {
        if (isDeleted(language, DeletedWord.key(word))) return null
        val count = (find(language, word)?.count ?: 0) + 1
        put(LearnedWord(word, language, count, at))
        return count
    }

    /** Adds [word] by hand with at least [uses] uses; it is no longer a deleted word (learning/R6, R8). */
    @Transaction
    open fun add(language: String, word: String, uses: Int, at: Long): AddedWord {
        val before = find(language, word)
        val stored = LearnedWord(word, language, maxOf(before?.count ?: 0, uses), at)
        put(stored)
        val wasDeleted = forget(language, DeletedWord.key(word)) > 0
        return AddedWord(stored, before, wasDeleted)
    }

    /** Takes back [add]: the previous row returns or the word goes, and it is a deleted word again if it was one. */
    @Transaction
    open fun undoAdd(added: AddedWord) {
        val word = added.word
        if (added.before != null) put(added.before) else remove(word.language, word.word)
        if (added.wasDeleted) record(DeletedWord(word.language, DeletedWord.key(word.word)))
    }

    /** The user deletes [word]: it goes and is recorded, both or neither (learning/R8). */
    @Transaction
    open fun delete(word: LearnedWord) {
        remove(word.language, word.word)
        record(DeletedWord(word.language, DeletedWord.key(word.word)))
    }

    /** Undoes [delete]: the word comes back as it was and can be learned again. */
    @Transaction
    open fun restore(word: LearnedWord) {
        put(word)
        forget(word.language, DeletedWord.key(word.word))
    }

    /** Erases the learned words and the record of the deleted ones (learning/R8). */
    @Transaction
    open fun deleteAll() {
        clearLearned()
        clearDeleted()
    }

    @Query("SELECT EXISTS(SELECT 1 FROM deleted_words WHERE language = :language AND word = :key)")
    abstract fun isDeleted(language: String, key: String): Boolean

    @Query("SELECT COUNT(*) FROM deleted_words")
    abstract fun deletedCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract fun record(word: DeletedWord)

    @Query("DELETE FROM deleted_words WHERE language = :language AND word = :key")
    protected abstract fun forget(language: String, key: String): Int

    @Query("DELETE FROM deleted_words")
    protected abstract fun clearDeleted()

    @Query("DELETE FROM learned_words")
    protected abstract fun clearLearned()

    @Query("SELECT * FROM learned_words WHERE language = :language")
    abstract fun inLanguage(language: String): List<LearnedWord>

    @Query("SELECT COUNT(*) FROM learned_words")
    abstract fun count(): Int

    @Query("SELECT * FROM learned_words ORDER BY word COLLATE NOCASE, word, language LIMIT :limit")
    abstract fun firstPage(limit: Int): List<LearnedWord>

    /** The page after the row ([word], [language]): keyset paging, so deletes between pages never skip or repeat a row (learning/R5). */
    @Query(
        """
        SELECT * FROM learned_words
        WHERE word > :word COLLATE NOCASE
            OR (word = :word COLLATE NOCASE AND (word > :word OR (word = :word AND language > :language)))
        ORDER BY word COLLATE NOCASE, word, language
        LIMIT :limit
        """
    )
    abstract fun pageAfter(word: String, language: String, limit: Int): List<LearnedWord>

    @Query("DELETE FROM learned_words WHERE language = :language AND word = :word")
    abstract fun remove(language: String, word: String)

    /** Words used once, last before [cutoff]: likely typos (learning/R7). */
    @Query("DELETE FROM learned_words WHERE count = 1 AND last_used < :cutoff")
    abstract fun expire(cutoff: Long): Int

    @Query("SELECT DISTINCT word FROM learned_words ORDER BY word COLLATE NOCASE, word")
    abstract fun words(): List<String>
}
