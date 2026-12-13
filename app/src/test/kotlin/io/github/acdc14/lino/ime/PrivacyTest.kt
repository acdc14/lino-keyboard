package io.github.acdc14.lino.ime

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.learning.RoomLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class PrivacyTest {
    @Test
    fun `typed text never logged`() {
        val ime = ImeHarness()
        // Typing logs nothing at all: a per-key log line would leak the text one character at a time.
        ShadowLog.clear()
        ime.type("secreto")
        assertEquals("secreto", ime.text)
        val logs = ShadowLog.getLogs()
        assertTrue(logs.joinToString { "${it.tag}: ${it.msg}" }, logs.isEmpty())
    }

    @Test
    fun `learned words never logged`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, LearnedWordsDatabase::class.java).allowMainThreadQueries().build()
        val ime =
            SuggestFixtures.harness(language = "es") {
                learnedStore = { RoomLearnedWords(database.words()) }
                prefs.putString(SettingsRepository.KEY_LEARN_WORDS, "true")
            }
        ShadowLog.clear()
        repeat(2) {
            ime.type("zorblat")
            ime.idle()
            ime.tap(Key.Type.SPACE)
        }
        ime.type("zor")
        ime.idle()
        assertEquals("zorblat", ime.frame.strip.slots[1])
        assertEquals(2, database.words().find("es", "zorblat")?.count)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "zorblat" in logs.lowercase())
        database.close()
    }
}
