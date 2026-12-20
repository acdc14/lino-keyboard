package io.github.acdc14.lino.layout

import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import io.github.acdc14.lino.ime.KeyboardView
import io.github.acdc14.lino.theme.EnterIcon
import io.github.acdc14.lino.theme.IconSize
import io.github.acdc14.lino.theme.Icons
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.KeyType
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.ThemeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KeyGeometryTest {
    @Test
    fun `hit areas meet minimum size`() {
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (pitch in RowPitch.entries) {
                val frame = KeyboardGeometry.place(layout, 360f, 1f, pitch)
                assertTrue(layout.language, frame.keys.minOf { it.hit.width() } >= MIN_WIDTH_DP)
                assertTrue(layout.language, frame.keys.minOf { it.hit.height() } >= KeyGeometry.MIN_HEIGHT)
            }
        }
    }

    @Test
    fun `every height and number row keep minimum size`() {
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val layout = FieldLayouts.withNumberRow(letters, on = true)
            assertEquals(letters.rows.size + 1, layout.rows.size)
            for (pitch in RowPitch.entries) {
                for (layer in Layer.entries) {
                    val frame = KeyboardGeometry.place(layout, 360f, 1f, pitch, layer = layer)
                    val where = "${layout.language} $pitch $layer"
                    assertTrue(where, frame.keys.minOf { it.hit.width() } >= MIN_WIDTH_DP)
                    assertTrue(where, frame.keys.minOf { it.hit.height() } >= KeyGeometry.MIN_HEIGHT)
                    // Nothing clipped, and every page as tall as the letters.
                    assertTrue(where, frame.keys.all { it.plate.left >= 0f && it.plate.right <= 360f && it.plate.bottom <= frame.height })
                    assertEquals(where, KeyboardGeometry.place(layout, 360f, 1f, pitch).height, frame.height, 0.01f)
                }
            }
        }
    }

    @Test
    fun `keyboard height at each setting`() {
        val heights = mapOf(false to listOf(200f, 224f, 248f), true to listOf(244f, 268f, 292f))
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for ((on, expected) in heights) {
                val layout = FieldLayouts.withNumberRow(letters, on)
                for (layer in Layer.entries) {
                    val measured = RowPitch.entries.map { KeyboardGeometry.place(layout, 360f, 1f, it, layer = layer).height }
                    assertEquals("${layout.language} row=$on $layer", expected, measured)
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `labels capped inside keys`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (dark in listOf(false, true)) {
                val view =
                    KeyboardView(context).apply {
                        theme = ThemeFixtures.theme("lino", dark)
                        keyboardLayout = layout
                        measure(View.MeasureSpec.makeMeasureSpec((360 * density).toInt(), View.MeasureSpec.EXACTLY), 0)
                        layout(0, 0, measuredWidth, measuredHeight)
                    }
                val frame = view.frame!!
                val label = RectF()
                frame.keys.forEachIndexed { i, k ->
                    if (k.key.label.isEmpty()) return@forEachIndexed
                    assertTrue(view.labelBounds(i, label))
                    assertTrue("${layout.language} '${k.key.label}' $label outside ${k.plate}", k.plate.contains(label))
                }
                // The cap, not the fit, sizes plain letters: 22 sp × 1.3.
                val q = frame.keys.indexOfFirst { it.key.output == "q" }
                view.labelBounds(q, label)
                assertEquals(KeyType.KEY_LABEL * KeyType.MAX_FONT_SCALE * density, view.labelSize(q), 0.01f)
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `number row is 44 dp at every height`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val layout = FieldLayouts.withNumberRow(letters, on = true)
            for (pitch in RowPitch.entries) {
                val view =
                    KeyboardView(context).apply {
                        theme = ThemeFixtures.theme("lino", false)
                        this.pitch = pitch
                        keyboardLayout = layout
                        measure(View.MeasureSpec.makeMeasureSpec((360 * density).toInt(), View.MeasureSpec.EXACTLY), 0)
                        layout(0, 0, measuredWidth, measuredHeight)
                    }
                val keys = view.frame!!.keys
                val digits = view.numberRowKeys()
                val where = "${layout.language} $pitch"
                assertEquals(where, layout.rows.first().size, digits)
                val below = keys[digits]
                (0 until digits).forEach { i ->
                    // Its own pitch, whatever the letters'.
                    assertEquals(where, (NUMBER_ROW_DP - KeyGeometry.GAP) * density, keys[i].plate.height(), 0.5f)
                    assertEquals(where, NUMBER_ROW_DP * density, below.plate.top - keys[i].plate.top, 0.5f)
                    assertEquals(where, pitch.plateDp * density, below.plate.height(), 0.5f)
                    assertTrue(where, keys[i].hit.height() >= KeyGeometry.MIN_HEIGHT * density - 0.5f)
                    val label = RectF()
                    assertTrue(view.labelBounds(i, label))
                    assertTrue("$where '${keys[i].key.label}' $label outside ${keys[i].plate}", keys[i].plate.contains(label))
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `labels capped inside keys at low pitch`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (layout in listOf(letters, FieldLayouts.withNumberRow(letters, on = true))) {
                for (layer in Layer.entries) {
                    val view =
                        KeyboardView(context).apply {
                            theme = ThemeFixtures.theme("lino", false)
                            pitch = RowPitch.LOW
                            keyboardLayout = layout
                            this.layer = layer
                            measure(View.MeasureSpec.makeMeasureSpec((360 * density).toInt(), View.MeasureSpec.EXACTLY), 0)
                            layout(0, 0, measuredWidth, measuredHeight)
                        }
                    val label = RectF()
                    view.frame!!.keys.forEachIndexed { i, k ->
                        if (k.key.label.isEmpty()) return@forEachIndexed
                        assertTrue(view.labelBounds(i, label))
                        assertTrue("${layout.language} $layer '${k.key.label}' $label outside ${k.plate}", k.plate.contains(label))
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `wide labels shrink to fit their key`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        val wide = Key(Key.Type.CHARACTER, "WWWWWW", "w", "W", 1f, emptyList(), null)
        val layout = Layout("xx", "LANGUAGE_NAME_EN", listOf(List(10) { wide }))
        val view =
            KeyboardView(context).apply {
                theme = ThemeFixtures.theme("lino", false)
                keyboardLayout = layout
                measure(View.MeasureSpec.makeMeasureSpec((360 * density).toInt(), View.MeasureSpec.EXACTLY), 0)
                layout(0, 0, measuredWidth, measuredHeight)
            }
        val label = RectF()
        assertTrue(view.labelBounds(0, label))
        assertTrue("$label outside ${view.frame!!.keys[0].plate}", view.frame!!.keys[0].plate.contains(label))
        assertTrue(view.labelSize(0) < KeyType.KEY_LABEL * KeyType.MAX_FONT_SCALE * density)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `icons fit inside plates`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        val painter = KeyboardPainter(density)
        val icon = Rect()
        var checked = 0
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (layer in Layer.entries) {
                val frame = KeyboardGeometry.place(letters, 360f * density, density, RowPitch.LOW, layer = layer)
                for (k in frame.keys) {
                    for (shift in ShiftState.entries) {
                        for (enter in EnterIcon.entries) {
                            Icons.forKey(k.key.type, shift, enter) ?: continue
                            painter.iconBounds(k.plate, icon)
                            assertTrue("${letters.language} $layer ${k.key.type} $icon outside ${k.plate}", k.plate.contains(RectF(icon)))
                            checked++
                        }
                    }
                }
            }
        }
        assertTrue(checked > 0)
        // The smallest plate any key gets: 26 x 42 dp at low pitch.
        val smallest = RectF(0f, 0f, MIN_PLATE_W * density, MIN_PLATE_H * density)
        painter.iconBounds(smallest, icon)
        assertTrue("$icon outside $smallest", smallest.contains(RectF(icon)))
        assertEquals(IconSize.KEY * density, icon.width().toFloat(), 1f)
    }

    private companion object {
        const val MIN_WIDTH_DP = 32f
        const val NUMBER_ROW_DP = 44f
        const val LANDSCAPE_DP = 800f
        const val MIN_PLATE_W = 26f
        const val MIN_PLATE_H = 42f
    }

    private fun rows(frame: KeyboardFrame) = frame.keys.groupBy { it.plate.top }.toSortedMap().values.toList()

    @Test
    fun `every page keeps the letters' key size`() {
        val gap = KeyGeometry.GAP
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (on in listOf(false, true)) {
                val layout = FieldLayouts.withNumberRow(letters, on)
                for (pitch in RowPitch.entries) {
                    val height = KeyboardGeometry.place(layout, 360f, 1f, pitch).height
                    assertEquals(height, KeyboardGeometry.heightDp(layout, pitch), 0.01f)
                    for (layer in Layer.entries) {
                        val frame = KeyboardGeometry.place(layout, 360f, 1f, pitch, layer = layer)
                        val where = "${layout.language} row=$on $pitch $layer"
                        assertEquals(where, height, frame.height, 0.01f)
                        // The number row has its own height.
                        val sized = rows(frame).drop(if (on && layer == Layer.LETTERS) 1 else 0)
                        sized.flatten().forEach { assertEquals(where, pitch.pitchDp - gap, it.plate.height(), 0.01f) }
                        sized.drop(1).dropLast(1).forEach { row -> assertEquals(where, pitch.pitchDp, row[0].hit.height(), 0.01f) }
                    }
                }
            }
        }
    }

    @Test
    fun `symbols pages line up with the letters' bottom rows`() {
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val layout = FieldLayouts.withNumberRow(letters, on = true)
            for (pitch in RowPitch.entries) {
                val lettersRows = rows(KeyboardGeometry.place(layout, 360f, 1f, pitch))
                for (layer in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
                    val frame = KeyboardGeometry.place(layout, 360f, 1f, pitch, layer = layer)
                    val pageRows = rows(frame)
                    val where = "${layout.language} $pitch $layer"
                    assertEquals(where, lettersRows.size - 1, pageRows.size)
                    pageRows.forEachIndexed { r, row ->
                        assertEquals(where, lettersRows[r + 1][0].plate.top, row[0].plate.top, 0.01f)
                        assertEquals(where, lettersRows[r + 1][0].plate.bottom, row[0].plate.bottom, 0.01f)
                    }
                    // The freed area is as tall as the number row.
                    assertEquals(where, NUMBER_ROW_DP, pageRows[0][0].hit.top - frame.top, 0.01f)
                }
            }
        }
    }

    @Test
    fun `bottom row keeps its place on every page`() {
        // The emoji key is hidden in password fields; email and URL swap the letters' comma.
        val fields: Map<String, Pair<(Layout) -> Layout, Boolean>> =
            mapOf(
                "text" to ({ l: Layout -> l } to true),
                "password" to ({ l: Layout -> l } to false),
                "email" to ({ l: Layout -> FieldLayouts.withBottomKey(l, "@") } to true),
                "url" to ({ l: Layout -> FieldLayouts.withBottomKey(l, "/") } to true)
            )
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for ((name, field) in fields) {
                val (build, emoji) = field
                for (on in listOf(false, true)) {
                    val layout = FieldLayouts.withNumberRow(build(letters), on)
                    for (pitch in RowPitch.entries) {
                        for (width in listOf(360f, LANDSCAPE_DP)) {
                            val (first, second, third) = Layer.entries.map { layer ->
                                rows(KeyboardGeometry.place(layout, width, 1f, pitch, layer = layer, emoji = emoji)).last()
                                    .map { it.hit to it.plate }
                            }
                            val where = "${layout.language} $name row=$on $pitch $width"
                            assertEquals(where, first, second)
                            assertEquals(where, first, third)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `number row off pages unchanged`() {
        val padding = Spacing.XS
        val half = KeyGeometry.GAP / 2
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (pitch in RowPitch.entries) {
                for (layer in Layer.entries) {
                    val frame = KeyboardGeometry.place(letters, 360f, 1f, pitch, layer = layer)
                    val where = "${letters.language} $pitch $layer"
                    val pageRows = rows(frame)
                    assertEquals(where, padding * 2 + pitch.pitchDp * pageRows.size, frame.height, 0.01f)
                    pageRows.forEachIndexed { r, row ->
                        assertEquals(where, padding + r * pitch.pitchDp + half, row[0].plate.top, 0.01f)
                    }
                    assertEquals(where, 0f, pageRows[0][0].hit.top, 0.01f)
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `symbols labels capped inside keys with the number row`() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val layout = FieldLayouts.withNumberRow(letters, on = true)
            for (pitch in RowPitch.entries) {
                for (layer in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
                    val view =
                        KeyboardView(context).apply {
                            theme = ThemeFixtures.theme("lino", false)
                            this.pitch = pitch
                            keyboardLayout = layout
                            this.layer = layer
                            measure(View.MeasureSpec.makeMeasureSpec((360 * density).toInt(), View.MeasureSpec.EXACTLY), 0)
                            layout(0, 0, measuredWidth, measuredHeight)
                        }
                    val label = RectF()
                    view.frame!!.keys.forEachIndexed { i, k ->
                        if (k.key.label.isEmpty()) return@forEachIndexed
                        assertTrue(view.labelBounds(i, label))
                        assertTrue("${layout.language} $pitch $layer '${k.key.label}' $label outside ${k.plate}", k.plate.contains(label))
                    }
                }
            }
        }
    }
}
