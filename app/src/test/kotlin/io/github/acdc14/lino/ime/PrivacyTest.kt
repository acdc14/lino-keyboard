package io.github.acdc14.lino.ime

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.gestures.drag
import io.github.acdc14.lino.gestures.field
import io.github.acdc14.lino.gestures.words
import io.github.acdc14.lino.glide.glide
import io.github.acdc14.lino.glide.glideHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.learning.LearningMode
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
    fun `delete gesture never logs the text`() {
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true") }
        ime.field("mira ejemplo.com/secreto")
        ShadowLog.clear()
        ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(3))
        assertEquals("mira ", ime.text)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "ejemplo" in logs || "secreto" in logs)
    }

    @Test
    fun `copied text never stored or logged`() {
        val rig = ClipboardRig { prefs.putString(SettingsRepository.KEY_LEARNING, "automatic") }
        ShadowLog.clear()
        rig.copy("zorblat", "secreto")
        rig.openPanel()
        rig.tap(ClipboardPanelView.Kind.ITEM, "secreto")
        assertEquals("secreto", rig.ime.text)
        rig.openPanel()
        rig.ime.frame.clipboard.targets().forEach { rig.ime.frame.clipboard.describe(it) }
        rig.tap(ClipboardPanelView.Kind.REMOVE, "secreto")
        rig.tap(ClipboardPanelView.Kind.LETTERS)
        // A write after the copies, so the store's file is there to look into.
        rig.ime.service.prefs.putString(SettingsRepository.KEY_SOUND, "on")
        rig.ime.idle()
        val files = rig.ime.service.dataDir.walkTopDown().filter { it.isFile }.toList()
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val content = file.readBytes()
            for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16LE)) {
                val text = String(content, charset)
                assertFalse(file.path, "secreto" in text || "zorblat" in text)
            }
        }
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "secreto" in logs || "zorblat" in logs)
    }

    @Test
    fun `learned words never logged`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, LearnedWordsDatabase::class.java).allowMainThreadQueries().build()
        val ime =
            SuggestFixtures.harness(language = "es") {
                learnedStore = { RoomLearnedWords(database.words()) }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        ShadowLog.clear()
        repeat(3) {
            ime.type("zorblat")
            ime.idle()
            ime.tap(Key.Type.SPACE)
        }
        ime.type("zor")
        ime.idle()
        assertEquals("zorblat", ime.frame.strip.slots[1])
        assertEquals(3, database.words().find("es", "zorblat")?.count)
        // Adding by hand, undoing it, and the expiry log no words either (learning/R6, R7).
        repeat(3) { ime.tap(Key.Type.DELETE) }
        ime.type("blorf")
        ime.idle()
        ime.frame.strip.onAdd()
        assertEquals(3, database.words().find("es", "blorf")?.count)
        ime.frame.strip.onRemove()
        assertEquals(null, database.words().find("es", "blorf"))
        ime.service.suggestions.expire()
        ime.idle()
        // Nor does deleting one, typing it again and adding it back (learning/R8).
        ime.tap(Key.Type.SPACE)
        database.words().delete(database.words().find("es", "zorblat")!!)
        ime.service.suggestions.setLearning(LearningMode.AUTOMATIC)
        ime.type("zorblat")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.type("zorblat")
        ime.idle()
        assertEquals(null, database.words().find("es", "zorblat"))
        ime.frame.strip.onAdd()
        ime.idle()
        assertEquals(3, database.words().find("es", "zorblat")?.count)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "zorblat" in logs.lowercase())
        assertFalse(logs, "blorf" in logs.lowercase())
        database.close()
    }

    @Test
    fun `test field leaves no trace`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, LearnedWordsDatabase::class.java).allowMainThreadQueries().build()
        val ime =
            SuggestFixtures.harness(info = TemporaryStyleTest.testField(), language = "es") {
                learnedStore = { RoomLearnedWords(database.words()) }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
                callerUid = { android.os.Process.myUid() }
            }
        val recents = ime.service.recents.items
        ShadowLog.clear()
        repeat(3) {
            ime.type("zorblat")
            ime.idle()
            ime.tap(Key.Type.SPACE)
        }
        ime.openEmoji()
        ime.tapEmoji("🐱")
        assertEquals("zorblat zorblat zorblat 🐱", ime.text)
        // Learning on Automatic, yet the field asks for no personalized learning (settings/R12).
        assertEquals(null, database.words().find("es", "zorblat"))
        assertEquals(recents, ime.service.recents.items)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "zorblat" in logs.lowercase())
        database.close()
    }

    @Test
    fun `glided words never logged`() {
        val ime = glideHarness { prefs.putString(SettingsRepository.KEY_LEARNING, "automatic") }
        ShadowLog.clear()
        ime.glide("secreto")
        ime.glide("hola")
        ime.tap(Key.Type.SPACE)
        assertEquals("secreto hola ", ime.text)
        // A write after the glides, so the store's file is there to look into.
        ime.service.prefs.putString(SettingsRepository.KEY_SOUND, "on")
        ime.idle()
        val files = ime.service.dataDir.walkTopDown().filter { it.isFile }.toList()
        assertTrue(files.isNotEmpty())
        for (file in files) assertFalse(file.path, "secreto" in file.readText(Charsets.ISO_8859_1))
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "secreto" in logs || "hola" in logs)
    }

    @Test
    fun `corrections never log typed text`() {
        val ime = SuggestFixtures.harness()
        ShadowLog.clear()
        ime.type("hoka")
        ime.idle()
        assertTrue("hola" in ime.frame.strip.slots)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "hoka" in logs.lowercase() || "hola" in logs.lowercase())
    }

    @Test
    fun `emoji matching never logs typed text`() {
        val ime = SuggestFixtures.harness()
        ShadowLog.clear()
        ime.type("gato")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("🐈", ime.frame.strip.emoji)
        val logs = ShadowLog.getLogs()
        assertFalse(
            logs.joinToString { "${it.tag}: ${it.msg}" },
            logs.any {
                "gato" in it.msg.orEmpty() ||
                    "gato" in it.throwable?.message.orEmpty()
            }
        )
    }

    @Test
    fun `late reports never log typed text`() {
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 0
            initialSelEnd = 0
        }
        val ime = SuggestFixtures.harness(info)
        ShadowLog.clear()
        ime.type("zorblat")
        ime.tap(Key.Type.SPACE)
        ime.type("blorf")
        ime.deliver(4)
        ime.tapField(2)
        ime.deliver()
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, "zorb" in logs || "blor" in logs)
    }

    @Test
    fun `a tapped word is never logged`() {
        val ime = SuggestFixtures.harness()
        ShadowLog.clear()
        ime.appSets("mira cancio secreto")
        ime.deliver()
        for (position in listOf(14, 7)) {
            ime.tapField(position)
            ime.deliver()
            ime.idle()
        }
        ime.frame.strip.onPick("canción")
        assertEquals("mira canción secreto", ime.text)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }
        assertFalse(logs, listOf("canci", "secreto").any { it in logs })
    }

    @Test
    fun `words in flagged fields are never logged`() {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        val ime =
            SuggestFixtures.harness(info) {
                prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true")
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        ShadowLog.clear()
        ime.type("canciller")
        ime.idle()
        ime.frame.strip.onPick("canciller")
        ime.type("hoka")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.type("zorblat")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        assertEquals("canciller hola zorblat ", ime.text)
        val logs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}: ${it.msg} ${it.throwable}" }.lowercase()
        assertFalse(logs, listOf("cancil", "hoka", "hola", "zorb").any { it in logs })
    }
}
