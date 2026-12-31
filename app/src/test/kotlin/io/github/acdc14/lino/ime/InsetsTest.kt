package io.github.acdc14.lino.ime

import android.graphics.Canvas
import android.graphics.Insets
import android.graphics.RectF
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.MotionTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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
        val margin = ime.view.frame!!.insets.left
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

    @Test
    fun `a swap never moves the keyboard`() {
        for (height in listOf("low", "normal", "high")) {
            for (suggestions in listOf(true, false)) {
                for (look in listOf("plain", "margin", "one-handed")) {
                    val rigs = listOf(0f, 1f).map { swapRig(it, height, suggestions, look) }
                    val opens = listOf<(ClipboardRig) -> Unit>({ it.ime.tap(Key.Type.EMOJI) }, { it.openPanel() })
                    for ((panel, open) in opens.withIndex()) {
                        for ((step, swap) in listOf(open, { rig -> rig.ime.frame.mode = ImeFrame.Mode.LETTERS }).withIndex()) {
                            val (still, moving) = rigs.map { rig ->
                                swap(rig)
                                assertEquals(rig == rigs.last(), rig.ime.frame.swapping)
                                List(FRAMES) {
                                    ImeHarness.layOut(rig.ime.frame)
                                    rig.ime.frame.draw(Canvas())
                                    rig.ime.advance(MotionTokens.SHORT_MS / (FRAMES - 1))
                                    rig.ime.frame.run { listOf(height, contentTop, keysTop) }
                                }
                            }
                            assertEquals("$height, strip $suggestions, $look, panel $panel, step $step", still, moving)
                        }
                    }
                    rigs.forEach { it.ime.service.onDestroy() }
                }
            }
        }
    }

    private fun swapRig(scale: Float, height: String, suggestions: Boolean, look: String): ClipboardRig {
        ImeHarness.animations(scale)
        val flag = if (suggestions) 0 else InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        val rig =
            ClipboardRig(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or flag }) {
                prefs.putString(SettingsRepository.KEY_HEIGHT, height)
                prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, if (look == "margin") "large" else "none")
                prefs.putString(OneHandedMode.KEY_ON, if (look == "one-handed") OneHandedMode.ON else OneHandedMode.OFF)
            }
        assertEquals("the strip", suggestions, rig.ime.frame.suggestions)
        rig.copy("uno")
        return rig
    }

    /** The visible height: from the touchable top to the bottom (the insets follow it). */
    private fun ImeHarness.visible() = frame.height - frame.contentTop

    /** Where [output]'s plate is, measured from the frame's bottom, or null when it isn't shown. */
    private fun ImeHarness.place(output: String): RectF? = view.frame!!.keys.firstOrNull {
        it.key.output == output
    }?.plate?.let { RectF(it).apply { offset(0f, (view.top - frame.height).toFloat()) } }

    private fun assertSearchKeepsHeight() {
        for (height in listOf("low", "normal", "high")) {
            val ime = SuggestFixtures.harness()
            ime.service.prefs.putString(SettingsRepository.KEY_HEIGHT, height)
            ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
            val sizes = ime.visible()
            val q = ime.place("q")
            val space = ime.place(" ")
            fun step(name: String, action: () -> Unit) {
                action()
                ImeHarness.layOut(ime.frame)
                assertEquals("$height $name", sizes, ime.visible())
                ime.place("q")?.let { assertEquals("$height $name q", q, it) }
                if (ime.frame.mode != ImeFrame.Mode.PANEL) assertEquals("$height $name space", space, ime.place(" "))
            }
            step("panel") { ime.openEmoji() }
            step("search") { ime.tapPanel(EmojiPanelView.Kind.SEARCH) }
            step("?123") { ime.tapLabel("?123") }
            step("=\\<") { ime.tapLabel("=\\<") }
            step("ABC key") { ime.tapLabel("ABC") }
            step("leave search") { ime.frame.search.onLetters() }
            assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
        }
    }

    @Test
    fun `search keeps the height with the number row`() = assertSearchKeepsHeight()

    @Test
    @Config(qualifiers = "land")
    fun `search keeps the height with the number row in landscape`() = assertSearchKeepsHeight()

    private fun assertSearchHeights(landscape: Boolean) {
        val expected = mapOf("low" to 284, "normal" to 308, "high" to 332)
        val plain = ImeHarness.textField()
        val noSuggestions = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        for ((height, dp) in expected) {
            for ((name, info) in listOf("plain" to plain, "no suggestions" to noSuggestions)) {
                for (row in listOf("false", "true")) {
                    if (name == "plain" && row == "true") continue
                    val ime = SuggestFixtures.harness(info)
                    ime.service.prefs.putString(SettingsRepository.KEY_HEIGHT, height)
                    ime.setting(SettingsRepository.KEY_NUMBER_ROW, row, info)
                    val density = ime.view.resources.displayMetrics.density
                    val letters = ime.visible()
                    ime.openEmoji()
                    ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                    ImeHarness.layOut(ime.frame)
                    val where = "$height $name row=$row"
                    val want = if (landscape) expected.getValue("low") else dp
                    assertEquals(where, want.toFloat(), ime.visible() / density, 1f)
                    if (name == "plain") assertEquals(where, 44f, (ime.visible() - letters) / density, 1f)
                    if (name == "no suggestions") assertEquals(where, View.GONE, ime.frame.strip.visibility)
                }
            }
        }
    }

    @Test
    fun `search height at each setting`() = assertSearchHeights(landscape = false)

    @Test
    @Config(qualifiers = "land")
    fun `search height at each setting in landscape`() = assertSearchHeights(landscape = true)

    @Test
    fun `one-handed keeps height and insets`() {
        fun sizes(ime: ImeHarness) = listOf(ime.frame.height, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
        for (side in DockSide.entries) {
            val off = SuggestFixtures.harness()
            val on = SuggestFixtures.harness()
            on.oneHanded(side)
            assertEquals(sizes(off), sizes(on))
            assertEquals(off.frame.width, on.frame.width)
            for (label in listOf("?123", "=\\<")) {
                for (ime in listOf(off, on)) {
                    ime.tapLabel(label)
                    ImeHarness.layOut(ime.frame)
                }
                assertEquals(label, sizes(off), sizes(on))
            }
            for (mode in listOf(ImeFrame.Mode.PANEL, ImeFrame.Mode.SEARCH, ImeFrame.Mode.LETTERS)) {
                for (ime in listOf(off, on)) {
                    ime.frame.mode = mode
                    ImeHarness.layOut(ime.frame)
                }
                assertEquals("$mode", sizes(off), sizes(on))
                // The touchable region goes from contentTop to the bottom, the whole width: the side strip is in it.
                val strip = on.frame.sideStrip
                assertTrue("$mode", strip.width > 0 && strip.top >= on.frame.contentTop && strip.bottom <= on.frame.height)
                assertTrue("$mode", strip.left >= 0 && strip.right <= on.frame.width)
            }
        }
    }

    @Test
    fun `clipboard panel keeps height and insets`() {
        fun sizes(ime: ImeHarness) = listOf(ime.frame.height, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
        fun check(where: String, prepare: ImeHarness.() -> Unit) {
            val rig = ClipboardRig()
            rig.ime.prepare()
            rig.copy("uno", "dos")
            val before = sizes(rig.ime)
            rig.openPanel()
            assertEquals(where, before, sizes(rig.ime))
            val panel = rig.ime.frame.clipboard
            assertEquals(where, View.VISIBLE, panel.visibility)
            assertEquals(where, rig.ime.frame.keysTop, panel.top)
            assertEquals(where, rig.ime.frame.height, panel.bottom)
            val insets = rig.ime.view.frame!!.insets
            assertEquals(where, insets, panel.insets)
            for (t in panel.targets()) {
                assertTrue(where, t.bounds.left >= insets.left && t.bounds.right <= panel.width - insets.right)
                assertTrue(where, t.bounds.top >= 0f && t.bounds.bottom <= panel.height - panel.bottomInset)
            }
            rig.tap(ClipboardPanelView.Kind.LETTERS)
            assertEquals(where, before, sizes(rig.ime))
            assertEquals(where, View.VISIBLE, rig.ime.view.visibility)
            assertEquals(where, View.GONE, panel.visibility)
        }
        check("plain") {}
        for (margin in listOf("small", "large")) check(margin) { setting(SettingsRepository.KEY_SIDE_MARGIN, margin) }
        for (side in DockSide.entries) check("$side") { oneHanded(side) }
        check("number row") { setting(SettingsRepository.KEY_NUMBER_ROW, "true") }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `emoji tabs take the strip's place`() {
        // The room between the tabs and the bar, by height setting.
        val grids = mapOf("low" to 152f, "normal" to 176f, "high" to 200f)
        for (landscape in listOf(false, true)) {
            RuntimeEnvironment.setQualifiers(if (landscape) "+land" else "+port")
            for ((height, grid) in grids) {
                for (numberRow in listOf(false, true)) {
                    val where = "$height, number row $numberRow, landscape $landscape"
                    val ime = SuggestFixtures.harness { prefs.putString(SettingsRepository.KEY_HEIGHT, height) }
                    ime.setting(SettingsRepository.KEY_NUMBER_ROW, numberRow.toString())
                    fun sizes() = listOf(ime.frame.height, ime.visible(), ime.frame.height - ime.frame.keysTop)
                    val letters = sizes()
                    val top = ime.frame.contentTop
                    ime.openEmoji()
                    assertEquals(where, letters, sizes())
                    val panel = ime.frame.panel
                    val density = panel.resources.displayMetrics.density
                    assertEquals(where, top, panel.top)
                    for (tab in panel.targets().filter { it.kind == EmojiPanelView.Kind.TAB }) {
                        assertEquals(where, 0f, tab.bounds.top, 0f)
                        assertEquals(where, 40 * density, tab.bounds.height(), 0f)
                    }
                    assertEquals(where, 40 * density, panel.gridTop, 0f)
                    val expected = (if (landscape) grids.getValue("low") else grid) + if (numberRow) 44 else 0
                    assertEquals(where, expected, panel.gridHeight / density, 1f)
                    ime.tapPanel(EmojiPanelView.Kind.LETTERS)
                    ime.idle()
                    assertEquals(where, letters, sizes())
                    assertEquals(where, top, ime.frame.strip.top)
                }
            }
        }
    }

    private companion object {
        /** Drawn along each swap, the first and the last ones included. */
        const val FRAMES = 6
    }
}
