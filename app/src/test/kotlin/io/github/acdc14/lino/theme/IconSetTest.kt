package io.github.acdc14.lino.theme

import android.graphics.drawable.VectorDrawable
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Shortcut
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class IconSetTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `every icon inflates from the set`() {
        val density = context.resources.displayMetrics.density
        for (icon in Icon.entries) {
            val drawable = context.getDrawable(icon.res)
            assertTrue("$icon is ${drawable?.javaClass}", drawable is VectorDrawable)
            assertEquals("$icon width", (IconSize.KEY * density).toInt(), drawable!!.intrinsicWidth)
            assertEquals("$icon height", (IconSize.KEY * density).toInt(), drawable.intrinsicHeight)
            val xml = IconFiles.file(icon).readText()
            assertTrue("$icon viewport", "android:viewportWidth=\"960\"" in xml && "android:viewportHeight=\"960\"" in xml)
        }
    }

    @Test
    fun `icon files, registry and table match`() {
        val files = IconFiles.all().map { it.nameWithoutExtension }.toSet()
        val registry = Icon.entries.map(IconFiles::name).toSet()
        assertEquals("files not in the registry", emptySet<String>(), files - registry)
        assertEquals("registry ids without a file", emptySet<String>(), registry - files)

        val rows =
            File("../docs/design-system.md").readLines()
                .dropWhile { it != "## Icons" }
                .drop(1)
                .takeWhile { !it.startsWith("## ") }
                .filter { it.startsWith("| ") && !it.startsWith("| Id ") }
        val table = rows.associate { row -> row.split('|').map(String::trim).let { it[1] to it[4].trim('`').removeSuffix(".xml") } }
        assertEquals("table ids", Icon.entries.map { it.name }.toSet(), table.keys)
        Icon.entries.forEach { assertEquals("table file of $it", IconFiles.name(it), table[it.name]) }
    }

    @Test
    fun `icons carry no theme colors`() {
        for (file in IconFiles.all()) {
            val xml = file.readText()
            assertFalse("${file.name} theme attribute", "?attr" in xml || "?android:attr" in xml)
            assertFalse("${file.name} tint", "android:tint" in xml)
            val colors = Regex("android:(fillColor|strokeColor)=\"([^\"]+)\"").findAll(xml).map { it.groupValues[2] }.toSet()
            assertEquals("${file.name} colors", setOf(UPSTREAM_FILL), colors)
        }
    }

    @Test
    fun `keys map to the table's icons`() {
        val off = ShiftState.OFF
        val ret = EnterIcon.RETURN
        assertEquals(Icon.SHIFT, Icons.forKey(Key.Type.SHIFT, ShiftState.OFF, ret))
        assertEquals(Icon.SHIFT_ON, Icons.forKey(Key.Type.SHIFT, ShiftState.ON, ret))
        assertEquals(Icon.CAPS_LOCK, Icons.forKey(Key.Type.SHIFT, ShiftState.CAPS_LOCK, ret))
        assertEquals(Icon.DELETE, Icons.forKey(Key.Type.DELETE, off, ret))
        assertEquals(Icon.GLOBE, Icons.shortcut(Shortcut.LANGUAGE))
        assertEquals(Icon.EMOJI, Icons.forKey(Key.Type.EMOJI, off, ret))
        val enter =
            mapOf(
                EnterIcon.RETURN to "ic_keyboard_return",
                EnterIcon.GO to "ic_arrow_forward",
                EnterIcon.SEARCH to "ic_search",
                EnterIcon.SEND to "ic_send",
                EnterIcon.NEXT to "ic_keyboard_tab",
                EnterIcon.PREVIOUS to "ic_keyboard_tab_rtl",
                EnterIcon.DONE to "ic_check"
            )
        assertEquals(EnterIcon.entries.toSet(), enter.keys)
        enter.forEach { (action, file) -> assertEquals("$action", file, IconFiles.name(Icons.forKey(Key.Type.ENTER, off, action)!!)) }
        for (type in listOf(Key.Type.CHARACTER, Key.Type.SPACE, Key.Type.LAYER)) assertNull("$type", Icons.forKey(type, off, ret))
        assertEquals("ic_search", IconFiles.name(EmojiPanelView.BAR_ICONS.getValue(EmojiPanelView.Kind.SEARCH)))
        assertEquals("ic_backspace", IconFiles.name(EmojiPanelView.BAR_ICONS.getValue(EmojiPanelView.Kind.DELETE)))
        assertEquals("ic_arrow_back", IconFiles.name(Icon.BACK))
        assertEquals("ic_check", IconFiles.name(Icon.CHECK))
    }

    @Test
    fun `icon license is in the repo`() {
        val dir = File("../third_party/material-symbols")
        val license = File(dir, "LICENSE").readText()
        assertTrue("Apache License" in license && "Version 2.0, January 2004" in license)
        assertTrue(Regex("\\b[0-9a-f]{40}\\b").containsMatchIn(File(dir, "README.md").readText()))
    }

    private companion object {
        const val UPSTREAM_FILL = "@android:color/white"
    }
}
