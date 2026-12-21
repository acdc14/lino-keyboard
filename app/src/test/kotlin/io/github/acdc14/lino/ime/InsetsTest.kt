package io.github.acdc14.lino.ime

import android.graphics.Insets
import android.graphics.RectF
import android.view.WindowInsets
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class InsetsTest {
    @Test
    fun `keys sit above the navigation bar`() {
        val ime = ImeHarness()
        val keyboard = ime.view.measuredHeight
        val nav = 48
        ime.view.dispatchApplyWindowInsets(
            WindowInsets.Builder().setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, nav)).build()
        )
        ImeHarness.layOut(ime.view)
        assertEquals(keyboard + nav, ime.view.measuredHeight)
        // Every key stays inside the area above the inset.
        ime.view.frame!!.keys.forEach { assertEquals(true, it.plate.bottom <= keyboard) }
    }

    @Test
    fun `a transient zero inset never shrinks the keyboard`() {
        val ime = ImeHarness()
        val keyboard = ime.view.measuredHeight
        val nav = 48
        // The window metrics know the bar while the first dispatch still says 0 (018).
        ime.view.windowNavBottom = { nav }
        ime.view.dispatchApplyWindowInsets(
            WindowInsets.Builder().setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 0)).build()
        )
        ImeHarness.layOut(ime.view)
        assertEquals(keyboard + nav, ime.view.measuredHeight)
    }

    @Test
    fun `height never changes while typing`() {
        val ime = SuggestFixtures.harness()
        ime.setting(LinoInputMethodService.KEY_ENABLED, "es,en")

        fun sizes() = listOf(ime.frame.height, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
        val opened = sizes()
        assertTrue(opened[1] > opened[2])

        fun step(name: String, action: () -> Unit) {
            action()
            ime.idle()
            assertEquals(name, opened, sizes())
        }
        step("no candidates") { ime.type("zzq") }
        step("space") { ime.tap(Key.Type.SPACE) }
        step("candidates") { ime.type("cancio") }
        step("deleted") { repeat(6) { ime.tap(Key.Type.DELETE) } }
        step("language") { ime.service.languages.cycle(1) }
        for (label in listOf("?123", "=\\<", "ABC")) step(label) { ime.tapLabel(label) }
        step("panel") { ime.openEmoji() }
        step("panel closed") { ime.frame.mode = ImeFrame.Mode.LETTERS }
    }

    @Test
    fun `layer switch keeps height and insets`() {
        val ime = SuggestFixtures.harness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        ImeHarness.layOut(ime.frame)
        ime.type("cancio")
        ime.idle()
        val height = ime.view.measuredHeight
        val content = ime.frame.height - ime.frame.contentTop
        val keys = ime.frame.height - ime.frame.keysTop
        for (label in listOf("?123", "=\\<", "ABC")) {
            ime.tapLabel(label)
            ImeHarness.layOut(ime.frame)
            assertEquals(label, height, ime.view.measuredHeight)
            assertEquals(label, content, ime.frame.height - ime.frame.contentTop)
            assertEquals(label, keys, ime.frame.height - ime.frame.keysTop)
        }
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    private fun assertReturnKeepsPlace() {
        for (numberRow in listOf("true", "false")) {
            val ime = SuggestFixtures.harness()
            ime.setting(SettingsRepository.KEY_NUMBER_ROW, numberRow)
            ime.tapLabel("?123")
            ime.tap("?")
            ImeHarness.layOut(ime.frame)
            val space = RectF(ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate)
            val sizes = listOf(ime.view.measuredHeight, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
            ime.tap(Key.Type.SPACE)
            ImeHarness.layOut(ime.frame)
            assertEquals(Layer.LETTERS, ime.view.layer)
            assertEquals(space, ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate)
            assertEquals(
                sizes,
                listOf(ime.view.measuredHeight, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
            )
        }
    }

    @Test
    fun `automatic return keeps height and insets`() = assertReturnKeepsPlace()

    @Test
    @Config(qualifiers = "land")
    fun `automatic return keeps height and insets in landscape`() = assertReturnKeepsPlace()

    @Test
    fun `side margins keep height and insets`() {
        fun place(margin: String): Pair<ImeHarness, List<Int>> {
            val ime = SuggestFixtures.harness()
            ime.setting(SettingsRepository.KEY_SIDE_MARGIN, margin)
            ImeHarness.layOut(ime.frame)
            return ime to listOf(ime.view.measuredHeight, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
        }
        val (none, noneSizes) = place("none")
        val (ime, sizes) = place("large")
        assertEquals(noneSizes, sizes)
        val width = ime.frame.width
        val margin = ime.view.frame!!.margin
        assertTrue(margin > 0f)
        // The touchable region spans the whole width (onComputeInsets): the margins are inside it.
        assertEquals(none.frame.width, width)
        val space = RectF(ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].hit)
        val bottom = ime.view.frame!!.keys.filter { it.hit.bottom == ime.view.frame!!.height }.map { RectF(it.hit) }
        for (label in listOf("?123", "=\\<")) {
            ime.tapLabel(label)
            ImeHarness.layOut(ime.frame)
            assertEquals(
                label,
                sizes,
                listOf(
                    ime.view.measuredHeight,
                    ime.frame.height - ime.frame.contentTop,
                    ime.frame.height - ime.frame.keysTop
                )
            )
            assertEquals(label, space, ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].hit)
            assertEquals(label, bottom.first(), ime.view.frame!!.keys.first { it.hit.bottom == ime.view.frame!!.height }.hit)
            assertEquals(label, bottom.last(), ime.view.frame!!.keys.last { it.hit.bottom == ime.view.frame!!.height }.hit)
        }
        ime.tapLabel("ABC")
        for (mode in listOf(ImeFrame.Mode.PANEL, ImeFrame.Mode.SEARCH)) {
            ime.frame.mode = mode
            none.frame.mode = mode
            ImeHarness.layOut(ime.frame)
            ImeHarness.layOut(none.frame)
            val expected = listOf(none.frame.height, none.frame.height - none.frame.contentTop, none.frame.height - none.frame.keysTop)
            assertEquals(
                "$mode",
                expected,
                listOf(
                    ime.frame.height,
                    ime.frame.height - ime.frame.contentTop,
                    ime.frame.height - ime.frame.keysTop
                )
            )
        }
    }
}
