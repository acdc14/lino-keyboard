package io.github.acdc14.lino.a11y

import android.view.accessibility.AccessibilityNodeInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class KeyboardAccessibilityTest {
    private fun labels(ime: ImeHarness): Map<Key.Type, String> {
        val provider = ime.view.accessibilityNodeProvider
        val keys = ime.view.frame!!.keys
        val byType = HashMap<Key.Type, String>()
        keys.indices.forEach { i ->
            val label = provider.createAccessibilityNodeInfo(i)!!.contentDescription?.toString().orEmpty()
            assertTrue("key $i (${keys[i].key.type}) has no label", label.isNotBlank())
            if (keys[i].key.type != Key.Type.CHARACTER) byType[keys[i].key.type] = label
        }
        return byType
    }

    @Test
    fun `every key has a label`() {
        RuntimeEnvironment.setQualifiers("en")
        assertEquals(
            mapOf(Key.Type.SHIFT to "Shift", Key.Type.DELETE to "Delete", Key.Type.SPACE to "Space", Key.Type.ENTER to "Enter"),
            labels(ImeHarness())
        )
        RuntimeEnvironment.setQualifiers("es")
        val es = ImeHarness()
        assertEquals("es", es.view.keyboardLayout!!.language)
        assertEquals(
            mapOf(Key.Type.SHIFT to "Mayúsculas", Key.Type.DELETE to "Borrar", Key.Type.SPACE to "Espacio", Key.Type.ENTER to "Intro"),
            labels(es)
        )
        assertEquals(es.view.frame!!.keys.size, es.view.accessibilityNodeProvider.createAccessibilityNodeInfo(-1)!!.childCount)
    }

    @Test
    fun `accessibility click types key`() {
        val ime = ImeHarness()
        val provider = ime.view.accessibilityNodeProvider
        assertTrue(provider.performAction(ime.index("a"), AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("a", ime.text)
    }

    @Test
    fun `shift state is announced`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        ime.tap(Key.Type.SHIFT)
        assertEquals("Bloqueo de mayúsculas activado", ime.announcements.last())
        ime.tap(Key.Type.SHIFT)
        assertEquals("Mayúsculas desactivadas", ime.announcements.last())
    }
}
