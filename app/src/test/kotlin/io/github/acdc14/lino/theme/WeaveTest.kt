package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeaveTest {
    @Test
    fun `weave generated once per theme`() {
        var generated = 0
        val cache =
            WeaveCache { t, d ->
                generated++
                Weave(t, d)
            }
        val lino = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        val a = cache.get(lino, 2f)
        val b = cache.get(lino, 2f)
        assertSame(a, b)
        assertSame(a.paint, b.paint)
        assertEquals(1, generated)
        cache.get(ThemeFixtures.theme(Palette.LINO_ID, dark = true), 2f)
        assertEquals(2, generated)
    }
}
