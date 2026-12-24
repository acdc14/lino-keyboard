package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.layout.MarginFixtures
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.Spacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PopupTest {
    @Test
    fun `popup shows while pressed`() {
        val ime = ImeHarness()
        val q = ime.index("q")
        val (x, y) = ime.center("q")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isPopupShown(q))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertFalse(ime.view.isPopupShown(q))
    }

    @Test
    fun `no popup on space or function keys`() {
        val ime = ImeHarness()
        for (type in listOf(Key.Type.SPACE, Key.Type.SHIFT, Key.Type.DELETE, Key.Type.ENTER)) {
            val i = ime.index(type)
            val plate = ime.view.frame!!.keys[i].plate
            ime.touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
            assertFalse(type.name, ime.view.isPopupShown(i))
            ime.touch(MotionEvent.ACTION_CANCEL, 0, plate.centerX(), plate.centerY())
        }
    }

    @Test
    fun `top row popup fits above the keys and takes no touches`() {
        val ime = ImeHarness()
        val plate = ime.view.frame!!.keys[ime.index("q")].plate
        // The popup strip is inside the view, above the keys…
        assertTrue(plate.top - ime.view.keyboardTop >= 0f)
        assertTrue(ime.view.keyboardTop > 0)
        // …and a touch there is not a key.
        assertTrue(ime.view.frame!!.keyAt(plate.centerX(), ime.view.keyboardTop - 1f) < 0)
        // Every top-row popup, the edge keys included, is fully inside the view.
        val painter = KeyboardPainter(ime.view.resources.displayMetrics.density)
        val popup = RectF()
        val width = ime.view.width.toFloat()
        for (key in ime.view.frame!!.keys.filter { it.key.type == Key.Type.CHARACTER }) {
            painter.pressPopupBounds(key.plate, key.hit, width, popup)
            assertTrue("${key.key.output}: $popup", popup.left > 0f && popup.right < width && popup.top >= 0f)
        }
    }

    @Test
    fun `no popup in password fields even with setting on`() {
        val variations =
            listOf(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            )
        for (type in variations) {
            val info = EditorInfo().apply { inputType = type }
            val ime = ImeHarness(info)
            ime.setting(SettingsRepository.KEY_POPUP, "true", info)
            val key = if (type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER) "1" else "a"
            val i = ime.index(key)
            val (x, y) = ime.center(key)
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
            assertFalse("$type", ime.view.isPopupShown(i))
            ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        }
    }

    @Test
    fun `popup returns after leaving password field`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(password)
        ime.setting(SettingsRepository.KEY_POPUP, "true", password)
        ime.setting(SettingsRepository.KEY_POPUP, "true", ImeHarness.textField())
        val (x, y) = ime.center("a")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isPopupShown(ime.index("a")))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
    }

    private val painter = KeyboardPainter(1f)

    private fun bounds(plate: RectF, hit: RectF, width: Float = SCREEN) = RectF().also { painter.pressPopupBounds(plate, hit, width, it) }

    @Test
    fun `popup width is clamped at the mid gap`() {
        val plate = RectF(100f, 50f, 130f, 90f)
        val wide = bounds(plate, RectF(80f, 47f, 150f, 93f))
        assertEquals(37.5f, wide.width(), EPS)
        assertEquals(plate.centerX(), wide.centerX(), EPS)
        for (gap in listOf(6f, 2f)) {
            val hit = RectF(plate.left - gap / 2, 47f, plate.right + gap / 2, 93f)
            val popup = bounds(plate, hit)
            assertEquals("gap $gap", hit.left, popup.left, EPS)
            assertEquals("gap $gap", hit.right, popup.right, EPS)
            assertEquals("gap $gap", wide.top, popup.top, EPS)
            assertEquals("gap $gap", wide.bottom, popup.bottom, EPS)
        }
    }

    @Test
    fun `edge key popup is clamped, not shifted`() {
        val inset = Spacing.XS
        val left = bounds(RectF(3f, 50f, 33f, 90f), RectF(0f, 47f, 36f, 93f))
        assertTrue("$left", left.left >= inset && left.right <= 36f)
        assertEquals(36f, left.right, EPS)
        val right = bounds(RectF(SCREEN - 33f, 50f, SCREEN - 3f, 90f), RectF(SCREEN - 36f, 47f, SCREEN, 93f))
        assertTrue("$right", right.right <= SCREEN - inset && right.left >= SCREEN - 36f)
    }

    @Test
    fun `no popup covers a neighbouring key`() {
        val frames = mutableListOf<Pair<String, KeyboardFrame>>()
        for (letters in LayoutFixtures.bundled()) {
            for (numberRow in listOf(false, true)) {
                val layout = FieldLayouts.withNumberRow(letters, numberRow)
                for (layer in Layer.entries) {
                    val frame = KeyboardGeometry.place(layout, SCREEN, 1f, RowPitch.NORMAL, layer = layer)
                    frames += "${letters.language} row=$numberRow $layer" to frame
                }
            }
        }
        val number = InputType.TYPE_CLASS_NUMBER
        val pads =
            listOf(
                number,
                number or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                number or InputType.TYPE_NUMBER_FLAG_SIGNED,
                number or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                InputType.TYPE_CLASS_PHONE
            )
        val padPainter = KeyboardPainter(ImeHarness().view.resources.displayMetrics.density)
        for (type in pads) {
            val ime = ImeHarness(EditorInfo().apply { inputType = type })
            frames += "pad $type" to ime.view.frame!!
            if (type == InputType.TYPE_CLASS_PHONE) {
                ime.tap(Key.Type.LAYER)
                frames += "phone symbols" to ime.view.frame!!
            }
        }
        val popup = RectF()
        for ((where, frame) in frames) {
            val p = if (where.startsWith("p")) padPainter else painter
            for (key in frame.keys.filter { it.key.type == Key.Type.CHARACTER }) {
                p.pressPopupBounds(key.plate, key.hit, frame.width, popup)
                for (other in frame.keys) {
                    if (other === key || other.plate.top != key.plate.top) continue
                    val covers = popup.left < other.plate.right && popup.right > other.plate.left
                    assertFalse("$where: ${key.key.output} covers ${other.key.output}", covers)
                }
            }
        }
    }

    @Test
    fun `popups with side margins`() {
        val margin = SideMargin.LARGE.px(SCREEN, 1f)
        val popup = RectF()
        var checked = 0
        for ((name, layout) in MarginFixtures.layouts()) {
            for (layer in MarginFixtures.layers(layout)) {
                val frame = KeyboardGeometry.place(layout, SCREEN, 1f, RowPitch.NORMAL, layer = layer, insets = SideInsets.even(margin))
                for (key in frame.keys.filter { it.key.type == Key.Type.CHARACTER }) {
                    painter.pressPopupBounds(key.plate, key.hit, frame.width, popup)
                    val where = "$name $layer '${key.key.output}' $popup"
                    assertTrue(where, popup.left >= margin && popup.right <= SCREEN - margin)
                    for (other in frame.keys) {
                        if (other === key || other.plate.top != key.plate.top) continue
                        assertFalse("$where covers ${other.key.output}", popup.left < other.plate.right && popup.right > other.plate.left)
                    }
                    checked++
                }
            }
        }
        assertTrue(checked > 0)
    }

    private companion object {
        const val SCREEN = 360f
        const val EPS = 0.01f
    }

    @Test
    fun `popups stay in the docked area`() {
        val popup = RectF()
        for (side in DockSide.entries) {
            val ime = ImeHarness()
            ime.oneHanded(side)
            val density = ime.view.resources.displayMetrics.density
            val p = KeyboardPainter(density)
            val frame = ime.view.frame!!
            val left = frame.insets.left
            val right = frame.width - frame.insets.right
            for (output in listOf("q", "p", ".", ",")) {
                val i = frame.keys.indexOfLast { it.key.output == output }
                val where = "$side '$output'"
                assertTrue(where, ime.view.openAlternatives(i))
                val open = ime.view.longPress
                assertTrue("$where ${open.bounds}", open.bounds.left >= left - EPS && open.bounds.right <= right + EPS)
                // Each item is reached by sliding to it.
                for (item in open.items.indices) {
                    val cell = open.cell(item)
                    assertEquals(where, item, open.itemAt(cell.centerX(), cell.centerY()))
                }
                ime.view.closeLongPress()
            }
            for (key in frame.keys.filter { it.key.type == Key.Type.CHARACTER }) {
                p.pressPopupBounds(key.plate, key.hit, frame.width, popup)
                val where = "$side ${key.key.output} $popup"
                assertTrue(where, popup.left >= left - EPS && popup.right <= right + EPS)
                for (other in frame.keys) {
                    if (other === key || other.plate.top != key.plate.top) continue
                    assertFalse("$where covers ${other.key.output}", popup.left < other.plate.right && popup.right > other.plate.left)
                }
            }
        }
    }
}
