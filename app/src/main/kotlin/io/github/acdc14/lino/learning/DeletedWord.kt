package io.github.acdc14.lino.learning

import androidx.room.Entity

/**
 * A learned word the user deleted in [language], so typing never teaches it again (learning/R8).
 * Only [word] in lowercase ([key]): no count and no date.
 */
@Entity(tableName = "deleted_words", primaryKeys = ["language", "word"])
data class DeletedWord(val language: String, val word: String) {
    companion object {
        /** Every case form of a word is the same deleted word; accents count. */
        fun key(word: String): String = word.lowercase()
    }
}
