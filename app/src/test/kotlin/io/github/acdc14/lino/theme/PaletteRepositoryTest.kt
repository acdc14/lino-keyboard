package io.github.acdc14.lino.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaletteRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** The shipped palettes plus [extra] files. */
    private fun folder(vararg extra: Pair<String, String>): File {
        val dir = tmp.newFolder("palettes")
        ThemeFixtures.ASSETS.listFiles()!!.forEach { it.copyTo(File(dir, it.name)) }
        extra.forEach { (name, text) -> File(dir, name).writeText(text) }
        return dir
    }

    private fun resolver(repo: PaletteRepository) = ThemeResolver(repo, { null }, sdkInt = 36)

    @Test
    fun `new palette file is discovered`() {
        val teal = ThemeFixtures.lino("light") + ("accent" to "#00676B")
        val repo = PaletteRepository(DirPaletteSource(folder("zz_fixture.json" to ThemeFixtures.palette("fixture", light = teal))))
        assertNotNull(repo.find("fixture"))
        val theme = resolver(repo).resolve(ThemeChoice(ThemeMode.LIGHT, "fixture"), isNight = false)
        assertEquals("fixture", theme.paletteId)
        assertEquals(0xFF00676B.toInt(), theme.colors[ColorRole.ACCENT])
    }

    @Test
    fun `invalid palette is skipped`() {
        val skipped = mutableListOf<String>()
        val repo =
            PaletteRepository(
                DirPaletteSource(
                    folder(
                        "a_missing.json" to ThemeFixtures.palette("missing", light = ThemeFixtures.lino("light") - "accent"),
                        "b_badhex.json" to ThemeFixtures.palette("badhex", dark = ThemeFixtures.lino("dark") + ("text" to "#GGG000")),
                        "c_broken.json" to "{ not json",
                        "z_duplicate.json" to ThemeFixtures.palette(Palette.LINO_ID)
                    )
                )
            ) { skipped += it }
        val ids = repo.all.map { it.id }
        assertTrue(ids.toString(), "missing" !in ids && "badhex" !in ids)
        assertEquals(1, ids.count { it == Palette.LINO_ID })
        assertEquals(ThemeFixtures.shippedRepository().all.map { it.id }, ids)
        assertEquals(skipped.joinToString("\n"), 4, skipped.size)
    }

    @Test
    fun `validator reports the reason`() {
        val missing = PaletteDocument("x", "PALETTE_X", ThemeFixtures.lino("light") - "card", ThemeFixtures.lino("dark"))
        assertEquals(PaletteError.MissingRole("light", "card"), (PaletteValidator.validate("x", missing) as PaletteResult.Invalid).error)
        val bad = PaletteDocument("x", "PALETTE_X", ThemeFixtures.lino("light"), ThemeFixtures.lino("dark") + ("key" to "123456"))
        assertEquals(PaletteError.BadHex("dark", "key", "123456"), (PaletteValidator.validate("x", bad) as PaletteResult.Invalid).error)
        assertEquals(
            PaletteError.MissingName,
            (PaletteValidator.validate("x", missing.copy(nameKey = null)) as PaletteResult.Invalid).error
        )
    }
}
