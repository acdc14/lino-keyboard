package io.github.acdc14.lino.a11y

import io.github.acdc14.lino.clipboard.ClipboardRig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ClipboardAccessibilityTest {
    @Test
    @Config(qualifiers = "en")
    fun `nodes keep their entry`() {
        val rig = ClipboardRig(language = "en")
        val ime = rig.ime
        rig.copy("uno", "dos", "tres")
        rig.openPanel()
        val nodes = Nodes(ime.frame.clipboard)
        val (tres, dos, uno) = listOf("tres", "dos", "uno").map(nodes::one)
        val deleteTres = nodes.one("Delete tres")
        val deleteDos = nodes.one("Delete dos")
        assertTrue(nodes.click(deleteTres))
        for (gone in listOf(tres, deleteTres)) {
            assertNull(nodes.find(gone))
            assertFalse(nodes.click(gone))
        }
        assertEquals("", ime.text)
        assertEquals(listOf("dos", "uno"), rig.texts)
        // Undo brings the entry back, and its node with it.
        assertTrue(nodes.click(nodes.one("Undo")))
        assertEquals(tres, nodes.one("tres"))
        assertTrue(nodes.click(deleteTres))
        for ((id, text) in listOf(dos to "dos", uno to "uno")) {
            assertEquals(text, nodes.label(id))
            assertTrue(nodes.click(id))
            assertEquals(text, ime.text)
            ime.clear()
            rig.openPanel()
        }
        assertTrue(nodes.click(deleteDos))
        assertEquals(listOf("uno"), rig.texts)
    }
}
