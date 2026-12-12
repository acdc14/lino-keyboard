package io.github.acdc14.lino.a11y

import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import io.github.acdc14.lino.ime.ALTERNATIVE_ID
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            mapOf(
                Key.Type.SHIFT to "Shift",
                Key.Type.DELETE to "Delete",
                Key.Type.SPACE to "Space",
                Key.Type.ENTER to "Enter",
                Key.Type.LAYER to "Symbols",
                Key.Type.EMOJI to "Emoji"
            ),
            labels(ImeHarness())
        )
        RuntimeEnvironment.setQualifiers("es")
        val es = ImeHarness()
        assertEquals("es", es.view.keyboardLayout!!.language)
        assertEquals(
            mapOf(
                Key.Type.SHIFT to "Mayúsculas",
                Key.Type.DELETE to "Borrar",
                Key.Type.SPACE to "Espacio",
                Key.Type.ENTER to "Intro",
                Key.Type.LAYER to "Símbolos",
                Key.Type.EMOJI to "Emoji"
            ),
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

    @Test
    fun `language switch is announced`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.swipeSpace(ime.view.width / 4f)
        assertEquals("English", ime.announcements.last())
    }

    @Test
    fun `symbol pages have labels`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.tapLabel("?123")
        assertEquals(
            mapOf(Key.Type.DELETE to "Borrar", Key.Type.SPACE to "Espacio", Key.Type.ENTER to "Intro", Key.Type.LAYER to "Letras"),
            labels(ime)
        )
        val provider = ime.view.accessibilityNodeProvider
        assertEquals("Más símbolos", provider.createAccessibilityNodeInfo(ime.indexOfLabel("=\\<"))!!.contentDescription)
    }

    @Test
    fun `alternatives reachable by long click`() {
        val ime = ImeHarness()
        val provider = ime.view.accessibilityNodeProvider
        val e = ime.index("e")
        val node = provider.createAccessibilityNodeInfo(e)!!
        assertTrue(node.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK))
        assertFalse(
            provider.createAccessibilityNodeInfo(
                ime.index("q")
            )!!.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
        )
        assertTrue(provider.performAction(e, AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
        val root = provider.createAccessibilityNodeInfo(View.NO_ID)!!
        val keys = ime.view.frame!!.keys.size
        assertEquals(keys + 4, root.childCount)
        val labels = (0 until 4).map { provider.createAccessibilityNodeInfo(ALTERNATIVE_ID + it)!!.contentDescription.toString() }
        assertEquals(listOf("é", "è", "ë", "ê"), labels)
        val acute = ALTERNATIVE_ID + labels.indexOf("é")
        assertTrue(provider.performAction(acute, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("é", ime.text)
        assertFalse(ime.view.longPress.isOpen)
        assertEquals(keys, provider.createAccessibilityNodeInfo(View.NO_ID)!!.childCount)
    }
}
