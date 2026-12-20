package io.github.acdc14.lino.learning

import android.database.SQLException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.LearnedWordsModel
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LearnedWordsDaoTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val open = mutableListOf<LearnedWordsDatabase>()

    private fun database(): LearnedWordsDatabase =
        Room.databaseBuilder(context, LearnedWordsDatabase::class.java, NAME).allowMainThreadQueries().build().also { open += it }

    @After
    fun close() {
        open.forEach { it.close() }
        context.deleteDatabase(NAME)
    }

    @Test
    fun `persists across restart`() {
        val first = database()
        assertEquals(1, first.words().learn("es", "zorblat", AT))
        assertEquals(2, first.words().learn("es", "zorblat", AT + 1))
        first.words().learn("en", "Lino", AT)
        first.words().learn("es", "Blorf", AT)
        first.words().delete(LearnedWord("Blorf", "es", 1, AT))
        first.close()

        val again = database().words()
        assertEquals(mapOf("zorblat" to 2), RoomLearnedWords(again).counts("es"))
        assertEquals(LearnedWord("zorblat", "es", 2, AT + 1), again.find("es", "zorblat"))
        assertEquals(LearnedWord("Lino", "en", 1, AT), again.find("en", "Lino"))
        // Still deleted: typing doesn't store it (learning/R8).
        assertEquals(1, again.deletedCount())
        assertNull(again.learn("es", "blorf", AT))
        assertNull(again.find("es", "blorf"))
    }

    @Test
    fun `expiry does not block`() {
        val dao = database().words()
        val repository = RoomLearnedWords(dao)
        repository.learn("es", "zorblat", 0)
        assertEquals(1, repository.expire(LearningPolicy.DAY_MS))
        repository.undoAdd(repository.add("es", "blorf", LearningPolicy.MIN_COUNT, AT))
        assertEquals(0, repository.total())
        assertEquals(0, repository.deletedCount())
        assertEquals(1, repository.learn("es", "zorblat", AT))
        assertEquals(1, repository.learn("es", "blorf", AT))
    }

    @Test
    fun `delete and block are one transaction`() {
        val database = database()
        val dao = database.words()
        val repository = RoomLearnedWords(dao)
        val word = LearnedWord("zorblat", "es", 4, AT)
        dao.put(word)
        // The second write of each change fails.
        database.failing("INSERT ON deleted_words") {
            assertThrows(SQLException::class.java) { repository.delete(word) }
            assertEquals(word, dao.find("es", "zorblat"))
            assertEquals(0, repository.deletedCount())
        }
        repository.delete(word)
        database.failing("DELETE ON deleted_words") {
            assertThrows(SQLException::class.java) { repository.restore(word) }
            assertThrows(SQLException::class.java) { repository.add("es", "zorblat", LearningPolicy.MIN_COUNT, AT) }
            assertThrows(SQLException::class.java) { repository.deleteAll() }
            assertNull(dao.find("es", "zorblat"))
            assertEquals(1, repository.deletedCount())
        }
        val added = repository.add("es", "zorblat", LearningPolicy.MIN_COUNT, AT)
        database.failing("INSERT ON deleted_words") {
            assertThrows(SQLException::class.java) { repository.undoAdd(added) }
            assertEquals(added.word, dao.find("es", "zorblat"))
            assertEquals(0, repository.deletedCount())
        }
        // Learning fails: nothing changes and the keyboard keeps typing.
        val ime =
            SuggestFixtures.harness {
                learnedStore = { repository }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        database.failing("INSERT ON learned_words") {
            ime.type("zorblat")
            ime.idle()
            ime.tap(Key.Type.SPACE)
            ime.type("hola")
            ime.idle()
            assertEquals("zorblat hola", ime.text)
            assertEquals(added.word, dao.find("es", "zorblat"))
            assertEquals(0, repository.deletedCount())
        }
    }

    /** Runs [block] while every [write] aborts, as a full disk would. */
    private fun LearnedWordsDatabase.failing(write: String, block: () -> Unit) {
        val sql = openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER broken BEFORE $write BEGIN SELECT RAISE(ABORT, 'broken'); END")
        block()
        sql.execSQL("DROP TRIGGER broken")
    }

    @Test
    fun `expires single use words`() {
        val day = LearningPolicy.DAY_MS
        val dao = database().words()
        val repository = RoomLearnedWords(dao)
        dao.put(LearnedWord("zorb", "es", 1, 0))
        dao.put(LearnedWord("blorf", "es", 1, 2 * day))
        dao.put(LearnedWord("glimp", "es", 2, 0))
        dao.put(LearnedWord("added", "en", 3, 0))
        // Day 31: "zorb" was last used 31 days ago, "blorf" 29.
        val now = 31 * day
        assertEquals(1, repository.expire(now - LearningPolicy.EXPIRY_DAYS * day))
        assertEquals(listOf("added", "blorf", "glimp"), repository.words())
        // Idempotent.
        assertEquals(0, repository.expire(now - LearningPolicy.EXPIRY_DAYS * day))
    }

    @Test
    fun `pages without repeat or skip`() {
        val dao = database().words()
        val repository = RoomLearnedWords(dao)
        val words = (0 until COUNT).map { "w%03d".format(it) }
        // Case variants and one word in two languages: ties still order the same way every time.
        words.forEach { dao.learn("es", if (it.endsWith("7")) it.uppercase() else it, AT) }
        dao.learn("en", "w005", AT)
        assertEquals(COUNT + 1, repository.total())

        val pages = mutableListOf<List<LearnedWord>>()
        var after: LearnedWord? = null
        do {
            val page = repository.page(after, PAGE)
            if (page.isNotEmpty()) pages += page
            after = page.lastOrNull()
        } while (page.size == PAGE)
        assertEquals(listOf(PAGE, PAGE, COUNT + 1 - 2 * PAGE), pages.map { it.size })
        val seen = pages.flatten()
        assertEquals(seen.distinct(), seen)
        assertEquals((COUNT + 1), seen.size)
        // A–Z ignoring case.
        assertEquals(seen.map { it.word.lowercase() }.sorted(), seen.map { it.word.lowercase() })

        // A delete between pages neither skips nor repeats a row.
        val first = repository.page(null, PAGE)
        repository.delete(first[3])
        val second = repository.page(first.last(), PAGE)
        assertEquals(seen[PAGE], second.first())
        // Export's list: each word once, A–Z ignoring case.
        dao.learn("es", "Lino", AT)
        assertEquals(listOf("Lino", "w000", "w001"), repository.words().take(3))
        assertEquals(1, repository.words().count { it == "w005" })
    }

    private companion object {
        const val NAME = "learned_words_test.db"
        const val AT = 1_765_500_000_000L
        const val COUNT = 120
        const val PAGE = LearnedWordsModel.PAGE_SIZE
    }
}
