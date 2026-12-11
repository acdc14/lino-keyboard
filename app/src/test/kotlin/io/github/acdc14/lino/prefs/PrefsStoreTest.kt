package io.github.acdc14.lino.prefs

import java.io.File
import java.util.concurrent.Executor
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
        assertEquals("first", PrefsStore.read(bak)!!["k"])
        file.writeText("{not json")
        assertEquals("first", store().string("k"))
        assertTrue(logs.any { "restored" in it })
        bak.writeText("""{"version": 1, "values": {"k": 3}}""")
        assertNull(store().string("k"))
        assertTrue(logs.any { "defaults" in it })
    }

    @Test
    fun `a corrupt file never replaces the backup`() {
        val s = store()
        s.putString("k", "good")
        s.putString("k", "newer")
        file.writeText("garbage")
        val restored = store()
        restored.putString("k", "again")
        assertEquals("good", PrefsStore.read(bak)!!["k"])
        assertEquals("again", store().string("k"))
    }

    @Test
    fun `invalid files are rejected`() {
        for (text in listOf("", "[]", """{"values": {}}""", """{"version": 99, "values": {}}""", """{"version": 1}""")) {
            assertNull(text, PrefsStore.decode(text))
        }
        assertEquals(mapOf("a" to "b"), PrefsStore.decode("""{"version": 1, "values": {"a": "b"}}"""))
    }
}
