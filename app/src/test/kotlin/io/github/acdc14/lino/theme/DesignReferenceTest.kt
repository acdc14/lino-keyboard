package io.github.acdc14.lino.theme

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The visual reference in docs/design shows the shipped palettes (theme/R14). */
@RunWith(RobolectricTestRunner::class)
class DesignReferenceTest {
    private val design = File("../docs/design")
    private val palettes = File("src/main/assets/palettes")

    @Test
    fun `guide matches the palettes`() {
        val guide = File(design, "guide.html").readText()
        val start = guide.indexOf(DATA) + DATA.length
        val shown = JSONObject(guide.substring(start, guide.indexOf(END, start)))
        val shipped = checkNotNull(palettes.listFiles { f -> f.extension == "json" }).map { JSONObject(it.readText()) }
        assertEquals(shipped.map { it.getString("id") }.toSet(), shown.keys().asSequence().toSet())
        for (palette in shipped) {
            val id = palette.getString("id")
            for (mode in listOf("light", "dark")) {
                val colors = palette.getJSONObject(mode)
                val drawn = shown.getJSONObject(id).getJSONObject(mode)
                for (role in colors.keys()) {
                    assertEquals("$id $mode $role", colors.getString(role).uppercase(), drawn.getString(role).uppercase())
                }
            }
        }
        for (part in listOf("foundations", "components", "screens")) {
            assertTrue("$part.png missing", File(design, "$part.png").length() > 0)
        }
        val system = File("../docs/design-system.md").readText()
        for (part in listOf("foundations", "components", "screens")) {
            assertTrue("design-system.md doesn't link $part.png", "design/$part.png" in system)
        }
        assertFalse("design-system.md cites a capture outside the repo", ".evidence/" in system)
    }

    private companion object {
        const val DATA = "const PALETTES = "
        const val END = ";\n"
    }
}
