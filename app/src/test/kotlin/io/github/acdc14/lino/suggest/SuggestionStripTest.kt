package io.github.acdc14.lino.suggest

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures.holdStripSlot
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.IconSize
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class SuggestionStripTest {
    private fun ImeHarness.typeAndWait(text: String) {
        type(text)
        idle()
    }

    /** Taps slot [i] through the frame, so the touch must reach the strip under the keyboard's popup band. */
    private fun ImeHarness.tapSlot(i: Int) {
        val strip = frame.strip
        val slot = strip.slot(i)
        tapIn(frame, strip.left + slot.centerX(), strip.top + slot.centerY())
    }

    @Test
    fun `tap commits candidate`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        assertEquals("cancio", ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        ime.tapSlot(1)
        assertEquals("canción ", ime.text)
        assertNull(ime.input.composing)
        ime.idle()
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // The typed word commits as typed.
        ime.typeAndWait("casx")
        ime.tapSlot(0)
        assertEquals("canción casx ", ime.text)
    }

    @Test
    fun `typed word not duplicated`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("hola")
        assertEquals(listOf("hola", "holanda", ""), ime.frame.strip.slots)
        ime.typeAndWait("n")
        assertEquals(listOf("holan", "holanda", "hola"), ime.frame.strip.slots)
    }

    @Test
    fun `hidden when policy disables suggestions`() {
        val text = SuggestFixtures.harness()
        text.typeAndWait("cancio")
        val stripHeight = text.frame.strip.height
        assertEquals(View.VISIBLE, text.frame.strip.visibility)
        assertEquals(text.frame.keysTop - stripHeight, text.frame.contentTop)
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        )) {
            val ime = SuggestFixtures.harness(EditorInfo().apply { inputType = type })
            assertEquals(View.GONE, ime.frame.strip.visibility)
            assertEquals(ime.frame.keysTop, ime.frame.contentTop)
            ime.typeAndWait("cancio")
            assertEquals("cancio", ime.text)
            assertNull("no composing text in a private field", ime.input.composing)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        // The visible keyboard is shorter by the strip's height.
        val plain = SuggestFixtures.harness(
            EditorInfo().apply {
                inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
        )
        assertEquals(stripHeight, (text.frame.height - text.frame.contentTop) - (plain.frame.height - plain.frame.contentTop))
    }

    private fun manual(store: FakeLearnedWords, language: String = "es") = SuggestFixtures.harness(language = language) {
        learnedStore = { store }
        prefs.putString(SettingsRepository.KEY_LEARNING, LearningMode.MANUAL.name.lowercase())
    }

    private fun ImeHarness.clear(word: String) = repeat(word.length) { tap(Key.Type.DELETE) }

    @Test
    fun `pending correction keeps the center`() {
        val ime = SuggestFixtures.harness(language = "en") { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        ime.typeAndWait("thf")
        val strip = ime.frame.strip
        assertEquals("the", strip.slots[1])
        assertEquals(1, strip.highlighted)
        assertEquals(1, strip.slots.count { it == "the" })
        // The same word only suggested: no mark.
        val off = SuggestFixtures.harness(language = "en") { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "false") }
        off.typeAndWait("thf")
        assertEquals("the", off.frame.strip.slots[1])
        assertEquals(-1, off.frame.strip.highlighted)
        // Pending correction, then completions, then corrections.
        val found = SuggestedCorrections.Found(listOf("the", "thy"), reserved = true)
        assertEquals(listOf("thx", "the", "thxa"), Words.slots("thx", listOf("thxa", "thxb"), "the", found))
        assertEquals(listOf("thx", "the", "thy"), Words.slots("thx", emptyList(), "the", found))
    }

    @Test
    fun `tap commits a correction`() {
        val store = FakeLearnedWords()
        val ime =
            SuggestFixtures.harness {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        for (c in "hoka") {
            ime.tap(Key.Type.SHIFT)
            ime.type(c.toString())
        }
        ime.idle()
        assertEquals("HOLA", ime.frame.strip.slots[2])
        ime.clear("HOKA")
        ime.tap(Key.Type.SHIFT)
        ime.typeAndWait("hoka")
        // Automatic learning offers to add it too: the icon keeps the center.
        assertEquals(listOf("Hoka", "", "Hola"), ime.frame.strip.slots)
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        assertEquals("Hoka", ime.text)
        ime.tapSlot(2)
        assertEquals("Hola ", ime.text)
        ime.typeAndWait("x")
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun `tap completes a corrected start`() {
        val store = FakeLearnedWords()
        val ime =
            SuggestFixtures.harness {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        ime.typeAndWait("xanci")
        assertEquals("canción", ime.frame.strip.slots[2])
        ime.tapSlot(2)
        assertEquals("canción ", ime.text)
        ime.typeAndWait("x")
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun `add icon leaves room for a correction`() {
        val store = FakeLearnedWords("zorblat" to 5)
        val ime = manual(store)
        ime.typeAndWait("zorblst")
        assertEquals(listOf("zorblst", "", "zorblat"), ime.frame.strip.slots)
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        ime.tapSlot(2)
        assertEquals("zorblat ", ime.text)
        assertEquals(0, store.count("zorblst"))
        ime.typeAndWait("zorblst")
        ime.tapSlot(1)
        ime.idle()
        assertTrue(store.count("zorblst") > 0)
        assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
        assertEquals(listOf("zorblst", "", ""), ime.frame.strip.slots)
    }

    @Test
    fun `add icon stores word`() {
        val store = FakeLearnedWords()
        val ime = manual(store)
        ime.typeAndWait("zorblat")
        assertEquals(listOf("zorblat", "", ""), ime.frame.strip.slots)
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        ime.tapStripSlot(1)
        ime.idle()
        // Stored at once with the uses it needs, and still the current word: the check shows.
        assertEquals(3, store.count("zorblat"))
        assertEquals("zorblat", ime.input.composing)
        assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
        ime.clear("zorblat")
        ime.typeAndWait("zorb")
        assertEquals(listOf("zorb", "zorblat", ""), ime.frame.strip.slots)
        assertNull(ime.frame.strip.centerIcon)
    }

    @Test
    fun `long press typed word adds it`() {
        val store = FakeLearnedWords(language = "en")
        val ime = manual(store, "en")
        ime.typeAndWait("linu")
        // A candidate fills the center: no icon, but the typed word can be added.
        assertEquals(listOf("linu", "linux", ""), ime.frame.strip.slots)
        assertNull(ime.frame.strip.centerIcon)
        assertEquals(AddState.ADDABLE, ime.frame.strip.addState)
        ime.holdStripSlot(0)
        ime.idle()
        // Not committed: the long-press replaced the tap. One edit from "linux": 5 uses.
        assertEquals("linu", ime.input.composing)
        assertEquals(5, store.count("linu"))
        assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
        ime.tap(Key.Type.DELETE)
        ime.idle()
        assertTrue("linu" in ime.frame.strip.slots)
    }

    @Test
    fun `a fragment can't be added`() {
        for (before in listOf("#", "5")) {
            val store = FakeLearnedWords()
            val ime = manual(store)
            ime.input.set(before)
            ime.selectionChanged()
            ime.typeAndWait("zorblat")
            assertNull(before, ime.frame.strip.centerIcon)
            assertEquals(before, AddState.NONE, ime.frame.strip.addState)
            ime.holdStripSlot(0)
            ime.idle()
            assertTrue(before, store.rows.isEmpty())
        }
        // The first half of a hyphenated word.
        val store = FakeLearnedWords()
        val ime = manual(store)
        ime.input.set("zorblat-krimt", "zorblat".length)
        ime.selectionChanged()
        ime.idle()
        assertEquals("zorblat", ime.frame.strip.slots.first())
        assertNull(ime.frame.strip.centerIcon)
        ime.holdStripSlot(0)
        ime.idle()
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun `undo manual add`() {
        // Stored twice before: undo restores that count.
        val store = FakeLearnedWords("zorblat" to 2)
        val ime = manual(store)
        ime.typeAndWait("zorblat")
        ime.tapStripSlot(1)
        ime.idle()
        assertEquals(3, store.count("zorblat"))
        ime.tapStripSlot(1)
        ime.idle()
        assertEquals(2, store.count("zorblat"))
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        // Long-press adds and undoes too; a new word goes away entirely.
        ime.clear("zorblat")
        ime.typeAndWait("blorf")
        ime.holdStripSlot(0)
        ime.idle()
        assertEquals(3, store.count("blorf"))
        ime.holdStripSlot(0)
        ime.idle()
        assertEquals(0, store.count("blorf"))
        // Added, then the word ends: no icon and no check.
        ime.holdStripSlot(0)
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        assertEquals(AddState.NONE, ime.frame.strip.addState)
        assertEquals(3, store.count("blorf"))
    }

    @Test
    fun `adding a deleted word lifts the block`() {
        for (mode in listOf(LearningMode.MANUAL, LearningMode.AUTOMATIC)) {
            val store = FakeLearnedWords().apply { deleted += "es" to "zorblat" }
            val ime = SuggestFixtures.harness {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_LEARNING, mode.name.lowercase())
            }
            ime.typeAndWait("zorblat")
            assertEquals("$mode", Icon.ADD_WORD, ime.frame.strip.centerIcon)
            ime.tapStripSlot(1)
            ime.idle()
            assertEquals(3, store.count("zorblat"))
            assertEquals(0, store.deletedCount())
            // The check undoes it: gone, and deleted again.
            assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
            ime.tapStripSlot(1)
            ime.idle()
            assertEquals(0, store.count("zorblat"))
            assertEquals(setOf("es" to "zorblat"), store.deleted)
            // Added again: suggested, and typing it counts in Automatic.
            ime.tapStripSlot(1)
            ime.idle()
            ime.tap(Key.Type.SPACE)
            ime.typeAndWait("zorb")
            assertEquals("zorblat", ime.frame.strip.slots[1])
            ime.clear("zorb")
            ime.typeAndWait("zorblat")
            ime.tap(Key.Type.SPACE)
            ime.typeAndWait("x")
            assertEquals("$mode", mode == LearningMode.AUTOMATIC, store.count("zorblat") > 3)
            assertEquals(0, store.deletedCount())
        }
    }

    @Test
    fun `tap replaces the word with the emoji`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("pizza")
        ime.tapSlot(SuggestionStripView.EMOJI)
        assertEquals("🍕 ", ime.text)
        assertNull(ime.input.composing)
        assertNull(ime.frame.strip.emoji)
        // After a space: the word and its space.
        ime.typeAndWait("pizza")
        ime.tap(Key.Type.SPACE)
        ime.idle()
        ime.tapSlot(SuggestionStripView.EMOJI)
        assertEquals("🍕 🍕 ", ime.text)
        // Only the last word, either way.
        for (space in listOf(false, true)) {
            val other = SuggestFixtures.harness()
            other.typeAndWait("una")
            other.tap(Key.Type.SPACE)
            other.typeAndWait("pizza")
            if (space) other.tap(Key.Type.SPACE)
            other.idle()
            other.tapSlot(SuggestionStripView.EMOJI)
            assertEquals("space=$space", "una 🍕 ", other.text)
        }
    }

    @Test
    fun `emoji replaces a corrected word`() {
        val ime = SuggestFixtures.harness { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        ime.typeAndWait("gatp")
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("gato ", ime.text)
        ime.tapSlot(SuggestionStripView.EMOJI)
        assertEquals("🐈 ", ime.text)
        // Delete is a plain delete: the correction can no longer be undone.
        ime.tap(Key.Type.DELETE)
        assertEquals("🐈", ime.text)
    }

    @Test
    fun `emoji never deletes other text`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("pizza")
        ime.tap(Key.Type.SPACE)
        ime.idle()
        // The app rewrites its text and the keyboard hears nothing about it.
        ime.input.set("otro texto")
        ime.tapSlot(SuggestionStripView.EMOJI)
        assertEquals("otro texto🍕 ", ime.text)
    }

    @Test
    fun `no emoji slot where policy hides emoji`() {
        // Password fields show no strip at all.
        val password = SuggestFixtures.harness(
            EditorInfo().apply {
                inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
        )
        assertEquals(View.GONE, password.frame.strip.visibility)
        // A strip without the emoji slot: three equal word slots, and an emoji is never shown.
        val plain = SuggestFixtures.harness()
        val strip = plain.frame.strip
        strip.emojiSlot = false
        strip.show("pizza", emptyList(), emoji = "🍕")
        assertNull(strip.emoji)
        val third = strip.width / 3f
        for (i in 0 until 3) assertEquals(third, strip.slot(i).width(), 0.5f)
        assertEquals(strip.width.toFloat(), strip.slot(2).right, 0.5f)
    }

    @Test
    fun `emoji slot keeps word slots in place`() {
        val ime = SuggestFixtures.harness()
        val strip = ime.frame.strip
        val density = strip.resources.displayMetrics.density
        val long = "extraordinariamente"
        strip.show(long, listOf(long + "s", long + "x"))
        val without = (0 until 3).map { strip.slot(it) }
        strip.show(long, listOf(long + "s", long + "x"), emoji = "🏳️‍🌈")
        assertEquals("🏳️‍🌈", strip.emoji)
        assertEquals(without, (0 until 3).map { strip.slot(it) })
        val emoji = strip.slot(SuggestionStripView.EMOJI)
        assertEquals(48f * density, emoji.width(), 0.5f)
        assertEquals(40f * density, emoji.height(), 0.5f)
        assertEquals(strip.width.toFloat(), emoji.right, 0.5f)
        // 360 dp: 104 dp per word slot, side by side, the last ending where the emoji slot starts.
        for (i in 0 until 3) {
            assertEquals(104f * density, without[i].width(), 0.5f)
            assertEquals(40f * density, without[i].height(), 0.5f)
        }
        assertEquals(emoji.left, without[2].right, 0.5f)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `content fits the 40 dp strip`() {
        for (fontScale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(fontScale)
            val strip = SuggestFixtures.harness().frame.strip
            val density = strip.resources.displayMetrics.density
            assertEquals(40f * density, strip.height.toFloat(), 1f)
            val paints = PaintSet(ThemeFixtures.theme("lino", dark = false), density, fontScale)

            // Drawn centered on the paint's own baseline (KeyboardPainter.label): the ink must stay inside the slot.
            fun inside(text: String, paint: Paint, slot: RectF) {
                val ink = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
                assertFalse("no ink for $text", ink.isEmpty)
                val baseline = slot.centerY() - (paint.ascent() + paint.descent()) / 2
                assertTrue("$text at $fontScale", baseline + ink.top >= slot.top && baseline + ink.bottom <= slot.bottom)
            }
            for (word in listOf("Ángeles", "çgjpqy", "ÑÜÉ")) {
                for (paint in listOf(paints.stripText, paints.stripTextHighlighted)) inside(word, paint, strip.slot(0))
            }
            inside("😀", paints.emojiGlyph, strip.slot(SuggestionStripView.EMOJI))
            // The add icon and the check are drawn at their full size.
            val icon = Rect().also { KeyboardPainter(density).iconBounds(strip.slot(1), it) }
            assertEquals(IconSize.KEY * density, icon.height().toFloat(), 1f)
            assertTrue(strip.slot(1).contains(RectF(icon)))
        }
    }

    @Test
    fun `slots keep inside the side margins`() {
        val words = mapOf(SideMargin.NONE to 104f, SideMargin.SMALL to 101.33f, SideMargin.MEDIUM to 98.67f, SideMargin.LARGE to 96f)
        for ((margin, slotDp) in words) {
            val ime = SuggestFixtures.harness()
            ime.setting(SettingsRepository.KEY_SIDE_MARGIN, margin.name.lowercase())
            val strip = ime.frame.strip
            val density = strip.resources.displayMetrics.density
            val m = margin.dp * density
            val width = strip.width.toFloat()
            assertEquals("$margin", m, strip.insets.left, 0.5f)
            for (emoji in listOf(true, false)) {
                strip.emojiSlot = emoji
                strip.show("pizza", listOf("pizzas", "pizzeria"), emoji = "🍕".takeIf { emoji })
                val where = "$margin emoji=$emoji"
                val slots = (0 until 3).map { strip.slot(it) }
                assertEquals(where, m, slots.first().left, 0.5f)
                if (emoji) {
                    val e = strip.slot(SuggestionStripView.EMOJI)
                    assertEquals(where, 48f * density, e.width(), 0.5f)
                    assertEquals(where, width - m, e.right, 0.5f)
                    assertEquals(where, e.left, slots.last().right, 0.5f)
                    for (slot in slots) assertEquals(where, slotDp * density, slot.width(), 0.5f)
                } else {
                    assertEquals(where, width - m, slots.last().right, 0.5f)
                    for (slot in slots) assertEquals(where, (width - 2 * m) / 3, slot.width(), 0.5f)
                }
                val picked = mutableListOf<String>()
                strip.onPick = { picked += it }
                strip.onEmoji = { picked += it }
                val y = strip.height / 2f
                if (m > 0f) {
                    ime.tapIn(strip, m / 2, y)
                    ime.tapIn(strip, width - m / 2, y)
                }
                assertEquals(where, emptyList<String>(), picked)
                ime.tapIn(strip, slots.first().centerX(), y)
                assertEquals(where, 1, picked.size)
            }
        }
    }

    @Test
    fun `a pick never doubles the space`() {
        for ((before, after) in listOf("teh cat" to "the cat", "teh, cat" to "the, cat", "teh" to "the ")) {
            val ime = SuggestFixtures.harness(language = "en")
            ime.input.set(before)
            ime.selectionChanged(3)
            ime.idle()
            ime.tapSlot(ime.frame.strip.slots.indexOf("the"))
            assertEquals(after, ime.text)
            assertEquals("the cursor of \"$before\"", if (before == "teh, cat") 3 else 4, ime.input.selStart)
        }
    }

    private fun ImeHarness.slotInFrame(i: Int): Pair<Float, Float> =
        frame.strip.slot(i).let { frame.strip.left + it.centerX() to frame.strip.top + it.centerY() }

    /** The center of the first key of [type], in the frame. */
    private fun ImeHarness.typeInFrame(type: Key.Type) =
        view.frame!!.keys[index(type)].plate.let { it.centerX() to it.centerY() + view.top }

    private fun ImeHarness.finger(action: Int, pointer: Int, at: Pair<Float, Float>) = touchFrame(action, pointer, at.first, at.second)

    @Test
    fun `a finger in the margin doesn't block the strip`() {
        val ime = SuggestFixtures.harness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val right = ime.frame.width - 1f
        val keys = ime.frame.keysTop + ime.view.frame!!.keys.first().plate.height()
        val strip = ime.frame.strip.top + 1f
        for (margin in listOf(1f to keys, right to keys, 1f to strip, right to strip)) {
            ime.clear()
            ime.typeAndWait("cancio")
            ime.finger(MotionEvent.ACTION_DOWN, 0, margin)
            val slot = ime.slotInFrame(1)
            ime.finger(MotionEvent.ACTION_DOWN, 1, slot)
            ime.finger(MotionEvent.ACTION_UP, 1, slot)
            assertEquals("$margin", "canción ", ime.text)
            ime.finger(MotionEvent.ACTION_UP, 0, margin)
            ime.idle()
            assertEquals("$margin", "canción ", ime.text)
        }
    }

    @Test
    fun `a held key gives way to the strip`() {
        val ime = SuggestFixtures.harness()
        val slot = ime.slotInFrame(1)
        ime.typeAndWait("canci")
        assertEquals("canción", ime.frame.strip.slots[1])
        // Whichever finger lifts first, and whether or not the new suggestions are there by then.
        for ((keyFirst, wait) in listOf(true to true, true to false, false to true, false to false)) {
            ime.clear()
            ime.typeAndWait("canci")
            val o = ime.centerInFrame("o")
            ime.finger(MotionEvent.ACTION_DOWN, 0, o)
            ime.finger(MotionEvent.ACTION_DOWN, 1, slot)
            assertEquals("the key first", "cancio", ime.text)
            if (wait) ime.idle()
            if (keyFirst) ime.finger(MotionEvent.ACTION_UP, 0, o)
            ime.finger(MotionEvent.ACTION_UP, 1, slot)
            if (!keyFirst) ime.finger(MotionEvent.ACTION_UP, 0, o)
            ime.idle()
            assertEquals("canción ", ime.text)
        }
        for (type in listOf(Key.Type.SHIFT, Key.Type.LAYER)) {
            val other = SuggestFixtures.harness()
            other.typeAndWait("canci")
            val at = other.typeInFrame(type)
            other.finger(MotionEvent.ACTION_DOWN, 0, at)
            other.finger(MotionEvent.ACTION_DOWN, 1, slot)
            other.finger(MotionEvent.ACTION_UP, 1, slot)
            other.finger(MotionEvent.ACTION_UP, 0, at)
            assertEquals("$type", "canción ", other.text)
        }
        // A held space ends the word: there is nothing left for the suggestion to replace.
        ime.clear()
        ime.typeAndWait("canci")
        val space = ime.typeInFrame(Key.Type.SPACE)
        ime.finger(MotionEvent.ACTION_DOWN, 0, space)
        ime.finger(MotionEvent.ACTION_DOWN, 1, slot)
        ime.finger(MotionEvent.ACTION_UP, 1, slot)
        ime.finger(MotionEvent.ACTION_UP, 0, space)
        assertEquals("canci ", ime.text)
    }

    @Test
    fun `new suggestions don't drop the tap`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("canci")
        val slot = ime.slotInFrame(2)
        val shown = ime.frame.strip.slots[2]
        ime.type("o")
        ime.finger(MotionEvent.ACTION_DOWN, 0, slot)
        ime.idle()
        ime.finger(MotionEvent.ACTION_UP, 0, slot)
        assertEquals("$shown ", ime.text)

        // Another word came under the finger: nothing is taken.
        ime.clear()
        ime.typeAndWait("canci")
        ime.finger(MotionEvent.ACTION_DOWN, 0, slot)
        ime.appSets("hol")
        ime.deliver()
        ime.idle()
        ime.finger(MotionEvent.ACTION_UP, 0, slot)
        assertEquals("hol", ime.text)
    }

    @Test
    fun `a held key gives way inside a word`() {
        val ime = SuggestFixtures.harness()
        ime.input.set("cancón", "canc".length)
        ime.selectionChanged()
        ime.idle()
        val slot = ime.slotInFrame(1)
        val shown = ime.frame.strip.slots[1]
        assertEquals("canción", shown)
        val i = ime.centerInFrame("i")
        ime.finger(MotionEvent.ACTION_DOWN, 0, i)
        ime.finger(MotionEvent.ACTION_DOWN, 1, slot)
        ime.finger(MotionEvent.ACTION_UP, 1, slot)
        ime.finger(MotionEvent.ACTION_UP, 0, i)
        assertEquals("canción ", ime.text)
    }

    @Test
    fun `a third finger doesn't take the strip's`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("canci")
        val slot = ime.slotInFrame(1)
        val shift = ime.typeInFrame(Key.Type.SHIFT)
        ime.finger(MotionEvent.ACTION_DOWN, 0, slot)
        ime.finger(MotionEvent.ACTION_DOWN, 1, shift)
        ime.finger(MotionEvent.ACTION_DOWN, 2, ime.slotInFrame(0))
        ime.finger(MotionEvent.ACTION_UP, 2, ime.slotInFrame(0))
        assertEquals("canci", ime.text)
        ime.finger(MotionEvent.ACTION_UP, 0, slot)
        assertEquals("canción ", ime.text)
        ime.finger(MotionEvent.ACTION_UP, 1, shift)
    }

    @Test
    fun `a cancelled gesture takes nothing`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("canci")
        ime.finger(MotionEvent.ACTION_DOWN, 0, ime.typeInFrame(Key.Type.SHIFT))
        ime.finger(MotionEvent.ACTION_DOWN, 1, ime.slotInFrame(1))
        ime.finger(MotionEvent.ACTION_CANCEL, 1, ime.slotInFrame(1))
        assertEquals("canci", ime.text)
    }

    @Test
    fun `an open popup closes and the strip takes the tap`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("canci")
        val a = ime.centerInFrame("a")
        ime.finger(MotionEvent.ACTION_DOWN, 0, a)
        ime.advance(LongPressDelay.LONG.ms)
        assertTrue(ime.view.longPress.isOpen)
        val slot = ime.slotInFrame(2)
        ime.finger(MotionEvent.ACTION_DOWN, 1, slot)
        assertFalse(ime.view.longPress.isOpen)
        ime.finger(MotionEvent.ACTION_UP, 1, slot)
        ime.finger(MotionEvent.ACTION_UP, 0, a)
        assertEquals("canciones ", ime.text)
    }

    @Test
    fun `opening the panel ends a press on the strip`() {
        val store = FakeLearnedWords(language = "en")

        // A suggestion, and a typed word that a long press would add.
        fun suggestion() = SuggestFixtures.harness().apply { typeAndWait("canci") }
        fun addable() = manual(store, "en").apply { typeAndWait("linu") }

        // Lifted past the long press, and at once, before the panel is laid out.
        for ((where, ime, slot, held) in listOf(
            Press("suggestion", suggestion(), 1, true),
            Press("suggestion, at once", suggestion(), 1, false),
            Press("addable word", addable(), 0, true),
            Press("addable word, at once", addable(), 0, false)
        )) {
            val text = ime.text
            if (slot == 0) assertEquals(AddState.ADDABLE, ime.frame.strip.addState)
            // The service would ignore most of these, with no word at the cursor: the strip itself asks for nothing.
            val asked = mutableListOf<String>()
            ime.frame.strip.onPick = { asked += it }
            ime.frame.strip.onAdd = { asked += "add" }
            ime.frame.strip.onLongPressTyped = { asked += "long press" }
            val at = ime.slotInFrame(slot)
            ime.finger(MotionEvent.ACTION_DOWN, 0, at)
            val emoji = ime.typeInFrame(Key.Type.EMOJI)
            ime.finger(MotionEvent.ACTION_DOWN, 1, emoji)
            ime.finger(MotionEvent.ACTION_UP, 1, emoji)
            assertEquals(where, ImeFrame.Mode.PANEL, ime.frame.mode)
            val tab = ime.frame.panel.selectedTab
            if (held) {
                ime.idle()
                ime.advance(LongPressDelay.LONG.ms * 2)
            }
            ime.finger(MotionEvent.ACTION_UP, 0, at)
            ime.idle()
            assertEquals(where, emptyList<String>(), asked)
            assertEquals(where, text, ime.text)
            assertTrue(where, store.rows.isEmpty())
            assertEquals(where, ImeFrame.Mode.PANEL, ime.frame.mode)
            assertEquals(where, tab, ime.frame.panel.selectedTab)
        }
    }

    /** A finger down on [slot] of [ime]'s strip, [held] past the long press. */
    private data class Press(val where: String, val ime: ImeHarness, val slot: Int, val held: Boolean)
}
