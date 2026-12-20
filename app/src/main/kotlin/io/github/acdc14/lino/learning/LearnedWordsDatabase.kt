package io.github.acdc14.lino.learning

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The learned words database (learning/R4); excluded from backups and device transfer like all app data.
 * Version 2 adds the deleted words (learning/R8); Room writes its migration from the committed schemas.
 */
@Database(
    entities = [LearnedWord::class, DeletedWord::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
abstract class LearnedWordsDatabase : RoomDatabase() {
    abstract fun words(): LearnedWordsDao

    companion object {
        const val NAME = "learned_words.db"

        @Volatile
        private var instance: LearnedWordsDatabase? = null

        /** The app's one instance; building it does no IO, the file opens on the first query. */
        fun get(context: Context): LearnedWordsDatabase = instance ?: synchronized(this) {
            instance
                ?: Room.databaseBuilder(context.applicationContext, LearnedWordsDatabase::class.java, NAME).build().also { instance = it }
        }
    }
}
