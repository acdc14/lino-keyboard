package io.github.acdc14.lino.learning

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Opens a file made with version 1's committed schema, as an update over v0.2.0 does (learning/R4). */
@RunWith(RobolectricTestRunner::class)
class LearnedWordsMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @After
    fun delete() {
        context.deleteDatabase(NAME)
    }

    private fun createVersion1(words: List<LearnedWord>) {
        val schema = JSONObject(File(SCHEMA).readText()).getJSONObject("database")
        val file = context.getDatabasePath(NAME).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            for (w in words) {
                db.execSQL(
                    "INSERT INTO learned_words (word, language, count, last_used) VALUES (?, ?, ?, ?)",
                    arrayOf<Any>(w.word, w.language, w.count, w.lastUsed)
                )
            }
            db.version = 1
        }
    }

    @Test
    fun `version 1 keeps every word`() {
        val words =
            listOf(
                LearnedWord("Lino", "es", 7, 1_765_500_000_000L),
                LearnedWord("ñandú", "es", 1, 1_765_500_000_001L),
                LearnedWord("zorblat", "en", 3, 1_765_500_000_002L)
            )
        createVersion1(words)
        // Room checks the migrated schema when it opens the file.
        val database = Room.databaseBuilder(context, LearnedWordsDatabase::class.java, NAME).allowMainThreadQueries().build()
        val dao = database.words()
        assertEquals(words.toSet(), dao.firstPage(10).toSet())
        assertEquals(words.size, dao.count())
        assertEquals(0, dao.deletedCount())
        assertEquals(2, database.openHelper.readableDatabase.version)
        // The new table works.
        dao.delete(words[0])
        assertNull(dao.learn("es", "lino", 0))
        database.close()
    }

    private companion object {
        const val NAME = "learned_words_migration_test.db"
        const val SCHEMA = "schemas/io.github.acdc14.lino.learning.LearnedWordsDatabase/1.json"
    }
}
