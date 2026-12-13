package io.github.acdc14.lino.learning

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * Learned words (learning/R4). Blocking calls: Room refuses them on the main thread, so callers
 * run them on a background thread. Lists sort A–Z ignoring case; ties by exact word, then language.
 */
@Dao
abstract class LearnedWordsDao {
    @Query("SELECT * FROM learned_words WHERE language = :language AND word = :word")
    abstract fun find(language: String, word: String): LearnedWord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun put(word: LearnedWord)

    /** One more use of [word]; returns its new count. */
    @Transaction
    open fun learn(language: String, word: String, at: Long): Int {
        val count = (find(language, word)?.count ?: 0) + 1
        put(LearnedWord(word, language, count, at))
        return count
    }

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

    @Delete
    abstract fun delete(word: LearnedWord)

    @Query("DELETE FROM learned_words")
    abstract fun deleteAll()

    @Query("DELETE FROM learned_words WHERE language = :language AND word = :word")
    abstract fun remove(language: String, word: String)

    /** Words used once, last before [cutoff]: likely typos (learning/R7). */
    @Query("DELETE FROM learned_words WHERE count = 1 AND last_used < :cutoff")
    abstract fun expire(cutoff: Long): Int

    @Query("SELECT DISTINCT word FROM learned_words ORDER BY word COLLATE NOCASE, word")
    abstract fun words(): List<String>
}
