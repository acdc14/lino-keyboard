package io.github.acdc14.lino.brand

import io.github.acdc14.lino.theme.Contrast
import io.github.acdc14.lino.theme.ThemeFixtures
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** brand/R2 and brand/R4 (021): logo sources and Play Store assets. */
class BrandAssetsTest {
    private val light = ThemeFixtures.lino("light")
    private val dark = ThemeFixtures.lino("dark")

    private fun argb(hex: String) = (0xFF000000 or hex.removePrefix("#").toLong(16)).toInt()

    @Test
    fun `svg sources exist with expected viewboxes`() {
        for (name in BrandFiles.LAYERS) {
            assertEquals(name, "0 0 108 108", BrandFiles.svg(name).getAttribute("viewBox"))
        }
        for (name in BrandFiles.LOGOS) {
            val box = BrandFiles.svg(name).getAttribute("viewBox").split(" ").map { it.toDouble() }
            assertEquals(name, 4, box.size)
            assertEquals("$name is square", box[2], box[3], 0.0)
        }
    }

    @Test
    fun `logo colors come from the lino palette`() {
        val lightValues = light.values.map { it.uppercase() }.toSet()
        val darkValues = dark.values.map { it.uppercase() }.toSet()
        for (name in listOf("launcher-background", "launcher-foreground", "logo-light")) {
            val outside = BrandFiles.svgColors(name) - lightValues
            assertTrue("$name uses non-palette colors $outside", outside.isEmpty())
        }
        val outside = BrandFiles.svgColors("logo-dark") - darkValues
        assertTrue("logo-dark uses non-palette colors $outside", outside.isEmpty())
        for (name in listOf("launcher-monochrome", "logo-mono")) {
            val colors = BrandFiles.svgColors(name)
            assertEquals("$name has one color: $colors", 1, colors.size)
            assertTrue("$name color is not a Lino value", colors.single() in lightValues)
        }
    }

    @Test
    fun `logo contrast at least 3 to 1`() {
        val launcherBg = BrandFiles.svgShapes("launcher-background").first().color
        val pairs = listOf(
            "launcher-foreground" to launcherBg,
            "logo-light" to light.getValue("appBackground"),
            "logo-dark" to dark.getValue("appBackground")
        )
        for ((name, background) in pairs) {
            val shape = BrandFiles.svgShapes(name).first().color
            val ratio = Contrast.ratio(argb(shape), argb(background))
            assertTrue("$name $shape on $background: $ratio", ratio >= Contrast.INDICATOR_MIN)
        }
    }

    @Test
    fun `store assets have play sizes and formats`() {
        val icon = ImageIO.read(File(BrandFiles.STORE, "icon-512.png"))
        assertEquals(512, icon.width)
        assertEquals(512, icon.height)
        assertTrue("icon needs alpha (32-bit)", icon.colorModel.hasAlpha())
        val feature = ImageIO.read(File(BrandFiles.STORE, "feature-graphic.png"))
        assertEquals(1024, feature.width)
        assertEquals(500, feature.height)
        assertFalse("feature graphic must have no alpha", feature.colorModel.hasAlpha())
    }
}
