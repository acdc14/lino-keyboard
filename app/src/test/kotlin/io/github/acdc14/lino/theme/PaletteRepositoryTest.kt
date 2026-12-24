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

    @Test
    fun `shipped palettes`() {
        val skipped = mutableListOf<String>()
        val repo = ThemeFixtures.shippedRepository { skipped += it }
        val shown =
            repo.all.flatMap { palette ->
                listOf("light" to palette.light, "dark" to palette.dark).map { (mode, colors) ->
                    "${palette.id} $mode" to ColorRole.entries.joinToString(" ") { "%06X".format(colors[it] and RGB) }
                }
            }.toMap()
        assertEquals(emptyList<String>(), skipped)
        assertEquals(SHIPPED, shown)
        // Each name in en and es.
        for (folder in listOf("values", "values-es")) {
            val strings = File("src/main/res/$folder/strings.xml").readText()
            for (palette in repo.all) assertTrue("${palette.nameKey} in $folder", "name=\"${palette.nameKey}\"" in strings)
        }
    }

    private companion object {
        const val RGB = 0xFFFFFF

        /** Lino and the four before 055 as on its parent commit; Plum, Moss, Cobalt and Ink as in its table (theme/R2). */
        val SHIPPED =
            mapOf(
                "lino light" to
                    "D8DBD7 F1F2EE C5CAC6 CBD0CB B3BAB5 22302A 56625C 3F63A8 34558F FFFFFF FBFBF9 ECEDE9 F7F8F5 CCCFCB B3B8B4",
                "lino dark" to
                    "1B2124 2B3236 232A2D 3A4347 333B3F E4E8E3 9FAAA5 8EA9E3 A6BCEB 10203F 363E42 14191B 1F2629 252A2D 373C3E",
                "slate light" to
                    "D5DADF F3F5F7 BFC7CF C9D0D7 AAB4BE 1E2A33 52606B 1D757B 18656A FFFFFF FAFBFC E9EDF0 F6F8FA C9CED3 B0B6BC",
                "slate dark" to
                    "161C21 262E35 1E252B 36404A 2F3841 E1E7EC 98A6B2 6FC7CC 8AD4D8 00363A 313A42 11161A 1C2329 20262B 32383D",
                "clay light" to
                    "E2D8CF F7F1EB D0C2B6 D6CABF BEAEA0 33251C 6B5A4E A4492A 8C3D22 FFFFFF FCF9F6 F1EAE3 FAF6F2 D7CCC3 C0B4AB",
                "clay dark" to
                    "221A16 342923 2B221D 45372F 3D3029 EFE4DC B5A396 F0A07F F5B699 4A1804 40332C 1A1411 2A211C 2C241F 3E3630",
                "lavender light" to
                    "DCD8E3 F5F3F8 C8C2D3 CFC9DA B5AEC4 2A2433 605870 6A4FA3 5A428C FFFFFF FBFAFD EEEBF2 F8F6FA D0CCD8 B9B4C1",
                "lavender dark" to
                    "1D1A23 2E2A36 26222D 3E3948 37323F E8E3EF ABA3B8 C5B0F0 D3C2F5 2E1A5C 39343F 17151C 241F2A 27242D 39363F",
                "graphite light" to
                    "CFCFCF FFFFFF B8B8B8 C2C2C2 A3A3A3 111111 4A4A4A 8A5A00 734B00 FFFFFF FFFFFF E6E6E6 F7F7F7 C3C3C3 ACACAC",
                "graphite dark" to
                    "0E0E0E 222222 181818 333333 2C2C2C F2F2F2 ABABAB FFB74D FFC77A 3D2600 2E2E2E 000000 1A1A1A 1B1B1B 2F2F2F",
                "plum light" to
                    "E2D6E2 F7F2F7 CDC1CD D4C8D4 BAAEBA 2D242D 635964 852095 6F157C FFFFFF FEF9FE F5E8F5 FAF5FA D6CAD6 BEB2BF",
                "plum dark" to
                    "231724 342735 2C1F2C 443745 3D303D F0DFF1 B1A1B2 E5A1EF F2B4FB 38163D 3F313F 1D111E 291D2A 2D212E 403340",
                "moss light" to
                    "D5DDD0 F2F5F0 C0C9BC C7D0C3 ADB5A9 232A20 585F54 2C6427 21521C FFFFFF F8FCF7 E7F0E3 F5F8F3 C9D2C5 B1BAAD",
                "moss dark" to
                    "191E16 292E26 21261E 383E36 31372F E1E8DE A3AAA0 90D189 A5E09E 092F06 333830 131811 1E231C 222820 343A31",
                "cobalt light" to
                    "D2DBEB F1F4FB BDC6D6 C4CDDD AAB3C2 212733 555D6B 114BCE 093CAE FFFFFF F9FBFF E4EDFD F3F7FE C6CFDF AEB7C7",
                "cobalt dark" to
                    "131C2C 232D3E 1B2435 323C4E 2B3546 D9E6FD 9CA8BD 83ADFE 9CBEFE 10244D 2D3748 0E1626 192232 1D2637 2E384A",
                "ink light" to
                    "F2F2F2 FFFFFF DEDEDE DADADA C6C6C6 000000 4A4A4A 1A1A1A 3A3A3A FFFFFF FFFFFF FFFFFF F4F4F4 E6E6E6 CCCCCC",
                "ink dark" to
                    "000000 1A1A1A 0F0F0F 303030 262626 FFFFFF B4B4B4 F2F2F2 CFCFCF 000000 262626 000000 121212 0C0C0C 262626"
            )
    }
}
