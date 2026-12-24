package io.github.acdc14.lino.layout

import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.KeyboardView
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.EnterIcon
import io.github.acdc14.lino.theme.IconSize
import io.github.acdc14.lino.theme.Icons
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.KeyType
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.SideMargin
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

    @Test
    fun `side margins keep the minimum key size`() {
        val keyDp = mapOf(SideMargin.NONE to 36f, SideMargin.SMALL to 35.2f, SideMargin.MEDIUM to 34.4f, SideMargin.LARGE to 33.6f)
        for ((name, layout) in MarginFixtures.layouts()) {
            for (layer in MarginFixtures.layers(layout)) {
                for (margin in SideMargin.entries) {
                    val m = margin.px(SCREEN_DP, 1f)
                    val frame = KeyboardGeometry.place(layout, SCREEN_DP, 1f, RowPitch.NORMAL, layer = layer, insets = SideInsets.even(m))
                    val where = "$name $layer $margin"
                    for (k in frame.keys) {
                        val at = "$where '${k.key.label}' ${k.hit}"
                        assertTrue(at, k.hit.left >= m - EPS && k.hit.right <= SCREEN_DP - m + EPS)
                        assertTrue(at, k.plate.left > k.hit.left && k.plate.right < k.hit.right)
                        assertTrue(at, k.hit.width() >= MIN_WIDTH_DP - EPS && k.hit.height() >= KeyGeometry.MIN_HEIGHT - EPS)
                    }
                    // The outer hit areas end exactly at the margins, unless the row starts or ends with an empty slot.
                    var next = 0
                    for (row in layout.rows(layer)) {
                        val placed = frame.keys.copyOfRange(next, next + row.count { it.type != Key.Type.SPACER })
                        next += placed.size
                        if (row.first().type != Key.Type.SPACER) assertEquals(where, m, placed.first().hit.left, EPS)
                        if (row.last().type != Key.Type.SPACER) assertEquals(where, SCREEN_DP - m, placed.last().hit.right, EPS)
                    }
                    if (layer == Layer.LETTERS && name.contains("text")) {
                        val q = frame.keys.first { it.key.output == "q" }
                        assertEquals(where, keyDp.getValue(margin), q.hit.width(), EPS)
                        assertEquals(where, keyDp.getValue(margin) - KeyGeometry.GAP, q.plate.width(), EPS)
                    }
                }
            }
        }
    }

    @Test
    fun `margin shrinks on narrow screens`() {
        for (density in listOf(1f, 3f)) {
            val large = listOf(320f to 0f, 340f to 10f, 352f to 12f, 411f to 12f)
            for ((width, margin) in large) assertEquals("$width", margin * density, SideMargin.LARGE.px(width * density, density), EPS)
            assertEquals(4f * density, SideMargin.SMALL.px(340f * density, density), EPS)
            assertEquals(5f * density, SideMargin.MEDIUM.px(330f * density, density), EPS)
            assertEquals(0f, SideMargin.LARGE.px(300f * density, density), EPS)
            assertEquals(0f, SideMargin.NONE.px(411f * density, density), EPS)
        }
    }

    @Test
    fun `no margin changes nothing`() {
        val width = SCREEN_DP * 3
        for ((name, layout) in MarginFixtures.layouts()) {
            for (layer in MarginFixtures.layers(layout)) {
                for (pitch in RowPitch.entries) {
                    for (emoji in listOf(true, false)) {
                        val insets = SideInsets.of(width, 3f, SideMargin.NONE, dock = null)
                        val frame = KeyboardGeometry.place(layout, width, 3f, pitch, 9f, layer, emoji, insets)
                        val before = previousColumns(layout, width, layer, emoji)
                        val where = "$name $layer $pitch $emoji"
                        assertEquals(where, before.size, frame.keys.size)
                        frame.keys.forEachIndexed { i, k ->
                            assertEquals(where, before[i].toList(), listOf(k.hit.left, k.hit.right, k.plate.left, k.plate.right))
                        }
                        assertEquals(where, -1, frame.keyAt(-1f, frame.height - 1f))
                        assertEquals(where, -1, frame.keyAt(frame.width, frame.height - 1f))
                        assertTrue(where, frame.keyAt(0f, frame.height - 1f) >= 0)
                        assertTrue(where, frame.keyAt(frame.width - 1f, frame.height - 1f) >= 0)
                    }
                }
            }
        }
    }

    /** The parent commit's horizontal placement, as it was: hit left and right, plate left and right of each key. */
    private fun previousColumns(layout: Layout, widthPx: Float, layer: Layer, emoji: Boolean, density: Float = 3f): List<FloatArray> {
        val halfGap = KeyGeometry.GAP * density / 2
        val rows = layout.rows(layer).let { if (emoji) it else it.map(::spaceTakesEmoji) }
        val unit = widthPx / rows.maxOf { row -> row.sumOf { it.width.toDouble() } }.toFloat()
        val out = ArrayList<FloatArray>()
        for (row in rows) {
            var left = (widthPx - unit * row.sumOf { it.width.toDouble() }.toFloat()) / 2
            row.forEachIndexed { k, key ->
                val right = left + unit * key.width
                if (key.type != Key.Type.SPACER) {
                    out +=
                        floatArrayOf(if (k == 0) 0f else left, if (k == row.lastIndex) widthPx else right, left + halfGap, right - halfGap)
                }
                left = right
            }
        }
        return out
    }

    private fun spaceTakesEmoji(row: List<Key>): List<Key> {
        val freed = row.filter { it.type == Key.Type.EMOJI }.sumOf { it.width.toDouble() }.toFloat()
        if (freed == 0f) return row
        val space = row.indexOfFirst { it.type == Key.Type.SPACE }
        return row.mapIndexedNotNull { i, key ->
            when {
                key.type == Key.Type.EMOJI -> null
                i == space -> key.copy(width = key.width + freed)
                else -> key
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `labels fit with side margins`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        assertEquals(12f * ime.view.resources.displayMetrics.density, ime.view.frame!!.insets.left, EPS)
        assertLabelsFit(ime)
    }

    /** Every label, icon and hint inside its plate, on every page, at the low height, with and without the number row. */
    private fun assertLabelsFit(ime: ImeHarness) {
        val painter = KeyboardPainter(ime.view.resources.displayMetrics.density)
        val label = RectF()
        val hint = RectF()
        val inkLabel = RectF()
        val icon = Rect()
        ime.service.prefs.putString(SettingsRepository.KEY_HEIGHT, "low")
        for (numberRow in listOf(false, true)) {
            for (language in listOf("es", "en")) {
                ime.service.prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
                ime.setting(SettingsRepository.KEY_NUMBER_ROW, numberRow.toString())
                for (layer in Layer.entries) {
                    ime.view.layer = layer
                    for (shift in listOf(ShiftState.OFF, ShiftState.ON)) {
                        ime.view.shift = shift
                        ime.view.frame!!.keys.forEachIndexed { i, k ->
                            val where = "$language row=$numberRow $layer $shift '${k.key.label}'"
                            if (Icons.forKey(k.key.type, shift, EnterIcon.RETURN) != null) {
                                painter.iconBounds(k.plate, icon)
                                assertTrue("$where $icon", k.plate.contains(RectF(icon)))
                            } else if (k.key.label.isNotEmpty() || k.key.type == Key.Type.SPACE) {
                                assertTrue(ime.view.labelBounds(i, label))
                                assertTrue("$where $label ${k.plate}", k.plate.contains(label))
                            }
                            if (ime.view.shownHint(i) != null) {
                                ime.view.hintInk(i, hint, inkLabel)
                                assertTrue("$where $hint", k.plate.contains(hint))
                            }
                        }
                    }
                }
                ime.view.layer = Layer.LETTERS
            }
        }
    }

    private companion object {
        const val MIN_WIDTH_DP = 32f
        const val SCREEN_DP = 360f
        const val SHORT_ROW = 6
        const val EPS = 0.01f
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
                        val sized = rows(frame).drop(if (on) 1 else 0)
                        sized.flatten().forEach { assertEquals(where, pitch.pitchDp - gap, it.plate.height(), 0.01f) }
                        sized.drop(1).dropLast(1).forEach { row -> assertEquals(where, pitch.pitchDp, row[0].hit.height(), 0.01f) }
                    }
                }
            }
        }
    }

    @Test
    fun `symbols pages line up with the letters' rows`() {
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val layout = FieldLayouts.withNumberRow(letters, on = true)
            for (pitch in RowPitch.entries) {
                val lettersFrame = KeyboardGeometry.place(layout, 360f, 1f, pitch)
                val lettersRows = rows(lettersFrame)
                val digits = lettersRows[0].map { Triple(it.key, it.hit, it.plate) }
                for (layer in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
                    val frame = KeyboardGeometry.place(layout, 360f, 1f, pitch, layer = layer)
                    val pageRows = rows(frame)
                    val where = "${layout.language} $pitch $layer"
                    assertEquals(where, lettersRows.size, pageRows.size)
                    assertEquals(where, lettersFrame.height, frame.height, 0.01f)
                    assertEquals(where, digits, pageRows[0].map { Triple(it.key, it.hit, it.plate) })
                    pageRows.forEachIndexed { r, row ->
                        assertEquals(where, lettersRows[r][0].plate.top, row[0].plate.top, 0.01f)
                        assertEquals(where, lettersRows[r][0].plate.bottom, row[0].plate.bottom, 0.01f)
                    }
                }
            }
        }
    }

    @Test
    fun `moved row follows its layout data`() {
        val es = LayoutFixtures.ES
        val page2 = es.layers.getValue(Layer.SYMBOLS_2)
        val currency = Key(Key.Type.CURRENCY, "", "", "", 1f, emptyList(), null, slot = 1)
        val short = page2.first().take(SHORT_ROW) + currency
        val fixture = es.copy(layers = es.layers + (Layer.SYMBOLS_2 to listOf(short) + page2.drop(1)))
        val layout = CurrencyFixtures.shipped().resolve(FieldLayouts.withNumberRow(fixture, on = true), "ES")
        val moved = layout.layers.getValue(Layer.SYMBOLS)[1]
        assertEquals(layout.layers.getValue(Layer.SYMBOLS_2)[1], moved)
        assertEquals(SHORT_ROW + 1, moved.size)
        assertTrue(moved.none { it.type == Key.Type.CURRENCY })
        for (pitch in RowPitch.entries) {
            for (margin in SideMargin.entries) {
                val m = margin.px(SCREEN_DP, 1f)
                val (page1, page2Rows) =
                    listOf(Layer.SYMBOLS, Layer.SYMBOLS_2).map { layer ->
                        rows(KeyboardGeometry.place(layout, SCREEN_DP, 1f, pitch, layer = layer, insets = SideInsets.even(m)))
                    }
                val where = "$pitch $margin"
                assertEquals(where, page2Rows[1].map { it.hit to it.plate }, page1[1].map { it.hit to it.plate })
                for (k in page1.flatten()) {
                    assertTrue("$where '${k.key.label}' ${k.hit}", k.hit.width() >= MIN_WIDTH_DP - EPS)
                    assertTrue("$where '${k.key.label}' ${k.hit}", k.hit.height() >= KeyGeometry.MIN_HEIGHT - EPS)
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

    @Test
    fun `one-handed keeps keys in the docked area`() {
        // Window, docked area and side strip, in dp (typing/R19).
        for ((window, docked, strip) in listOf(Triple(360f, 304f, 56f), Triple(380f, 304f, 76f), Triple(411f, 328.8f, 82.2f))) {
            for (side in DockSide.entries) {
                val insets = SideInsets.of(window, 1f, SideMargin.NONE, side)
                assertEquals(strip, if (side == DockSide.LEFT) insets.right else insets.left, EPS)
                assertEquals(0f, if (side == DockSide.LEFT) insets.left else insets.right, EPS)
                assertEquals(docked, insets.inner(window), EPS)
                for ((name, layout) in MarginFixtures.layouts()) {
                    for (layer in MarginFixtures.layers(layout)) {
                        val frame = KeyboardGeometry.place(layout, window, 1f, RowPitch.LOW, layer = layer, insets = insets)
                        val where = "$window $side $name $layer"
                        for (k in frame.keys) {
                            assertTrue("$where ${k.hit}", k.hit.left >= insets.left - EPS && k.hit.right <= window - insets.right + EPS)
                            assertTrue("$where ${k.hit}", k.hit.width() >= docked / 10 - EPS)
                            assertTrue("$where ${k.hit}", k.hit.height() >= KeyGeometry.MIN_HEIGHT - EPS)
                        }
                        val row = rows(frame).last()
                        assertEquals(where, insets.left, row.first().hit.left, EPS)
                        assertEquals(where, window - insets.right, row.last().hit.right, EPS)
                    }
                }
            }
        }
    }

    @Test
    fun `one-handed off changes nothing`() {
        for (window in listOf(340f, 360f, 411f, LANDSCAPE_DP)) {
            for (margin in SideMargin.entries) {
                val m = margin.px(window, 1f)
                assertEquals(SideInsets(m, m), SideInsets.of(window, 1f, margin, dock = null))
            }
        }
        // Too narrow for the mode: as off.
        for (side in DockSide.entries) assertEquals(SideInsets.NONE, SideInsets.of(359f, 1f, SideMargin.NONE, side))
        val ime = ImeHarness()
        val density = ime.view.resources.displayMetrics.density
        for (layer in Layer.entries) {
            ime.view.layer = layer
            val before = previousColumns(ime.view.keyboardLayout!!, ime.view.width.toFloat(), layer, emoji = true, density)
            val now = ime.view.frame!!.keys.map { listOf(it.hit.left, it.hit.right, it.plate.left, it.plate.right) }
            assertEquals("$layer", before.map { it.toList() }, now)
        }
    }

    @Test
    fun `one-handed with side margins`() {
        val window = SCREEN_DP
        val right = SideInsets.of(window, 1f, SideMargin.LARGE, DockSide.RIGHT)
        // Capped at 8 dp: the strip keeps 48 dp and the keys their width.
        assertEquals(8f, right.right, EPS)
        assertEquals(48f, right.left, EPS)
        assertEquals(304f, right.inner(window), EPS)
        assertEquals(SideInsets(right.right, right.left), SideInsets.of(window, 1f, SideMargin.LARGE, DockSide.LEFT))
        val wide = SideInsets.of(411f, 1f, SideMargin.LARGE, DockSide.RIGHT)
        assertEquals(12f, wide.right, EPS)
        assertEquals(328.8f, wide.inner(411f), EPS)
        val ime = ImeHarness()
        val density = ime.view.resources.displayMetrics.density
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val full = ime.view.frame!!.insets
        ime.oneHanded(DockSide.RIGHT)
        assertEquals(8f * density, ime.view.frame!!.insets.right, 0.5f)
        ime.oneHanded(null)
        assertEquals(full, ime.view.frame!!.insets)
        assertEquals(12f * density, full.left, EPS)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    fun `labels fit in one-handed mode`() {
        val ime = ImeHarness()
        ime.oneHanded(DockSide.RIGHT)
        assertTrue(ime.view.frame!!.insets.left > ime.view.frame!!.insets.right)
        assertLabelsFit(ime)
    }
}
