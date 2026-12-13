package io.github.acdc14.lino.brand

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** brand/R3 (021): adaptive launcher icon built from the brand sources. */
class LauncherIconTest {
    private val res = File("src/main/res")
    private val android = "http://schemas.android.com/apk/res/android"

    private fun layers(icon: String): Map<String, String> {
        val root = BrandFiles.parse(File(res, "mipmap-anydpi/$icon.xml"))
        assertEquals("adaptive-icon", root.tagName)
        return listOf("background", "foreground", "monochrome").associateWith { layer ->
            val nodes = root.getElementsByTagName(layer)
            assertEquals("$icon $layer", 1, nodes.length)
            (nodes.item(0) as org.w3c.dom.Element).getAttributeNS(android, "drawable")
        }
    }

    private fun vectorShapes(drawable: String): List<BrandFiles.Shape> {
        val root = BrandFiles.parse(File(res, "drawable/$drawable.xml"))
        assertEquals("108", root.getAttributeNS(android, "viewportWidth"))
        assertEquals("108", root.getAttributeNS(android, "viewportHeight"))
        return BrandFiles.paths(root).map {
            BrandFiles.Shape(
                it.getAttributeNS(android, "fillColor").uppercase(),
                it.getAttributeNS(android, "pathData"),
                it.getAttributeNS(android, "fillType") == "evenOdd"
            )
        }
    }

    @Test
    fun `adaptive icons have all three layers`() {
        for (icon in listOf("ic_launcher", "ic_launcher_round")) {
            val layers = layers(icon)
            assertEquals("@drawable/ic_launcher_background", layers["background"])
            assertEquals("@drawable/ic_launcher_foreground", layers["foreground"])
            assertEquals("@drawable/ic_launcher_monochrome", layers["monochrome"])
            assertNotEquals("monochrome must be its own layer", layers["foreground"], layers["monochrome"])
        }
    }

    @Test
    fun `launcher layers match svg sources`() {
        for (layer in BrandFiles.LAYERS) {
            val drawable = "ic_" + layer.replace('-', '_')
            val source = BrandFiles.svgShapes(layer)
            assertTrue("$layer has no paths", source.isNotEmpty())
            assertEquals(layer, source, vectorShapes(drawable))
        }
    }
}
