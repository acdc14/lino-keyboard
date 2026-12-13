package io.github.acdc14.lino.learning

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** The learned words database (learning/R4); excluded from backups and device transfer like all app data. */
@Database(entities = [LearnedWord::class], version = 1, exportSchema = true)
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
