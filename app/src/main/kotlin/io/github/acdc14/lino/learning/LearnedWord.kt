package io.github.acdc14.lino.learning

import androidx.room.ColumnInfo
import androidx.room.Entity

/** A word the user taught the keyboard in [language], typed [count] times, last at [lastUsed] (UTC epoch ms) (learning/R4). */
@Entity(tableName = "learned_words", primaryKeys = ["language", "word"])
data class LearnedWord(val word: String, val language: String, val count: Int, @ColumnInfo(name = "last_used") val lastUsed: Long)
