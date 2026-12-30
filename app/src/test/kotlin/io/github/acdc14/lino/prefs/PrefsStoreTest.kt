package io.github.acdc14.lino.prefs

import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.settings.SettingsRepository
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PrefsStoreTest {
    @get:Rule
    val dir = TemporaryFolder()

    private val logs = mutableListOf<String>()
    private val file by lazy { File(dir.root, "prefs.json") }
    private val bak by lazy { File(dir.root, "prefs.json.bak") }
    private val temp by lazy { File(dir.root, "prefs.json.tmp") }

    private fun store() = PrefsStore(file, Executor(Runnable::run)) { logs += it }

    @Test
    fun `values persist with a version`() {
        store().putString("k", "v")
        assertEquals("v", store().string("k"))
        assertEquals(PrefsStore.VERSION, JSONObject(file.readText()).getInt("version"))
        assertTrue(File(dir.root, "prefs.json.tmp").exists().not())
    }

    @Test
    fun `corrupt store recovers from bak`() {
        val s = store()
        s.putString("k", "first")
        s.putString("k", "second")
        file.writeText("{not json")
        assertEquals("second", store().string("k"))
        assertTrue(logs.any { "restored" in it })
        file.writeText("{not json")
        bak.writeText("""{"version": 1, "values": {"k": 3}}""")
        assertNull(store().string("k"))
        assertTrue(logs.any { "defaults" in it })
    }

    @Test
    fun `the backup never brings back what was turned off`() {
        val s = store()
        s.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        s.putString(PrefsStore.KEY_LEARNING, "automatic")
        s.putString(EmojiRecents.KEY, "😀 🐱")
        s.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
        s.putString(PrefsStore.KEY_LEARNING, "off")
        EmojiRecents({ s.string(EmojiRecents.KEY) }, { s.putString(EmojiRecents.KEY, it) }).clear()
        for (kept in listOf(file, bak)) assertFalse(kept.name, "😀" in kept.readText())
        file.writeText("garbage")
        val restored = store()
        assertEquals("false", restored.string(SettingsRepository.KEY_CLIPBOARD_HISTORY))
        assertEquals("off", restored.string(PrefsStore.KEY_LEARNING))
        assertEquals("", restored.string(EmojiRecents.KEY))
    }

    @Test
    fun `an old backup is brought up to date`() {
        file.writeText("""{"version": 2, "values": {"k": "new"}}""")
        bak.writeText("""{"version": 2, "values": {"k": "old"}}""")
        assertEquals("new", store().string("k"))
        for (kept in listOf(file, bak)) assertEquals(kept.name, mapOf("k" to "new"), PrefsStore.read(kept))
        // A write cut in half left its temporary file.
        temp.writeText("old")
        store()
        assertFalse(temp.exists())
        // The main file is damaged: the backup is all there is.
        file.writeText("garbage")
        val before = bak.readText()
        assertEquals("new", store().string("k"))
        assertEquals(before, bak.readText())
    }

    @Test
    fun `a failed write keeps a valid file`() {
        val steps = mutableListOf<String>()
        var failAt = -1

        fun step(name: String) {
            steps += name
            if (steps.size - 1 == failAt) throw IOException("disk full")
        }
        val disk = object : PrefsStore.Disk {
            override fun write(file: File, text: String) {
                // A failed write leaves a part of the text.
                file.writeText(text.take(text.length / 2))
                step("write")
                super.write(file, text)
            }

            override fun sync(file: File) {
                step("sync")
                super.sync(file)
            }

            override fun replace(file: File, with: File) {
                step("replace ${file.name}")
                super.replace(file, with)
            }
        }
        val order = listOf("write", "sync", "replace prefs.json", "write", "sync", "replace prefs.json.bak")
        for (i in -1..order.lastIndex) {
            listOf(file, bak).forEach { it.delete() }
            logs.clear()
            failAt = -1
            val s = PrefsStore(file, Executor(Runnable::run), disk) { logs += it }
            s.putString("k", "first")
            steps.clear()
            failAt = i
            s.putString("k", "secret")
            assertEquals(if (i < 0) order else order.take(i + 1), steps)
            assertTrue("$i", listOf(file, bak).any { PrefsStore.read(it) != null })
            assertEquals("$i", if (i < 0) 0 else 1, logs.size)
            assertFalse(logs.any { "secret" in it || "first" in it })
            assertFalse("$i", temp.exists())
            failAt = -1
            s.putString("other", "x")
            for (kept in listOf(file, bak)) assertEquals("$i", mapOf("k" to "secret", "other" to "x"), PrefsStore.read(kept))
            assertFalse("$i", temp.exists())
        }
    }

    @Test
    fun `invalid files are rejected`() {
        for (text in listOf("", "[]", """{"values": {}}""", """{"version": 99, "values": {}}""", """{"version": 1}""")) {
            assertNull(text, PrefsStore.decode(text))
        }
        assertEquals(mapOf("a" to "b"), PrefsStore.decode("""{"version": 2, "values": {"a": "b"}}"""))
    }

    @Test
    fun `migrates learn words to learning mode`() {
        // Only an explicit "true" becomes Automatic (learning/R1).
        val cases = mapOf(
            """"learn_words": "true",""" to "automatic",
            """"learn_words": "false",""" to "off",
            "" to "off",
            """"learn_words": "garbage",""" to "off"
        )
        for ((entry, mode) in cases) {
            file.writeText("""{"version": 1, "values": {$entry "theme": "dark"}}""")
            val migrated = store()
            assertEquals(entry, mode, migrated.string(PrefsStore.KEY_LEARNING))
            assertNull(entry, migrated.string("learn_words"))
            assertEquals(entry, "dark", migrated.string("theme"))
            // The next write saves version 2.
            migrated.putString("k", "v")
            val saved = JSONObject(file.readText())
            assertEquals(2, saved.getInt("version"))
            assertEquals(mapOf("theme" to "dark", "learning" to mode, "k" to "v"), PrefsStore.read(file))
        }
    }
}
