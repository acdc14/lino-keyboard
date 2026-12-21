package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** editing/R7: the symbols pages go back to the letters by themselves. */
@RunWith(RobolectricTestRunner::class)
class BackToLettersTest {
    private val pages = listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)

    private fun ImeHarness.open(page: Layer) {
        if (view.layer == Layer.LETTERS) tapLabel("?123")
        if (page != view.layer) tapLabel(if (page == Layer.SYMBOLS_2) "=\\<" else "?123")
        assertEquals(page, view.layer)
    }

    private fun ImeHarness.space() = tap(Key.Type.SPACE)

    /** Chooses [item] from the popup of the key typing [key]. */
    private fun ImeHarness.choose(key: String, item: String) {
        val items = view.frame!!.keys.last { it.key.output == key }.key.longPress
        chooseHeld(key, items.indexOf(item))
    }

    /** Every way to type a character on the page shown: its key, or a popup (the key it opens from, the item). */
    private fun ImeHarness.characters(): List<Pair<String, String?>> {
        val keys = view.frame!!.keys.map { it.key }.filter { it.type == Key.Type.CHARACTER }
        return keys.flatMap { key -> listOf(key.output to null) + key.longPress.map { key.output to it } }
    }

    /** Types each character of both pages but digits and those that return at once, and gives the page before and after a space. */
    private fun ImeHarness.eachOther(check: (String) -> Unit) {
        for (page in pages) {
            open(page)
            val all = characters().filter { (key, item) -> (item ?: key) !in AT_ONCE && !key.single().isDigit() }
            assertTrue("$page", all.size > 20)
            for ((key, item) in all) {
                input.set("")
                open(page)
                if (item == null) tap(key) else choose(key, item)
                assertEquals(item ?: key, text)
                assertEquals("${item ?: key} keeps the page", page, view.layer)
                space()
                assertEquals("${item ?: key} ", text)
                check(item ?: key)
            }
        }
    }

    private fun ImeHarness.eachAtOnce(check: (String, Layer) -> Unit) {
        val cases = listOf(
            Triple(Layer.SYMBOLS, "?", "¿"),
            Triple(Layer.SYMBOLS, "!", "¡"),
            Triple(Layer.SYMBOLS, "'", null),
            Triple(Layer.SYMBOLS, ".", "'"),
            Triple(Layer.SYMBOLS_2, ".", "'")
        )
        for ((page, key, item) in cases) {
            input.set("")
            open(page)
            if (item == null) tap(key) else choose(key, item)
            assertEquals(item ?: key, text)
            check("$page $key $item", page)
        }
    }

    @Test
    fun `opening marks and apostrophe return at once`() {
        val ime = ImeHarness()
        ime.eachAtOnce { case, _ -> assertEquals(case, Layer.LETTERS, ime.view.layer) }
    }

    @Test
    fun `other symbols return on space`() {
        val ime = ImeHarness { region = { "ES" } }
        ime.eachOther { assertEquals(it, Layer.LETTERS, ime.view.layer) }
    }

    @Test
    fun `digits stay on symbols`() {
        // Goes to the page that has each character; whether the symbols are still shown at the end.
        fun onSymbols(text: String): Boolean {
            val ime = ImeHarness { region = { "ES" } }
            ime.open(Layer.SYMBOLS)
            for (c in text) {
                if (ime.view.layer == Layer.LETTERS) return false
                if (c == ' ') {
                    ime.space()
                } else {
                    if (ime.index(c.toString()) < 0) ime.open(if (ime.view.layer == Layer.SYMBOLS) Layer.SYMBOLS_2 else Layer.SYMBOLS)
                    ime.tap(c.toString())
                }
            }
            assertEquals(text, ime.text)
            return ime.view.layer != Layer.LETTERS
        }
        for (text in listOf("5 ", "3.5 ", "5 + 3 = ", "5+3 ", "5 × ", "5÷ ")) assertTrue(text, onSymbols(text))
        for (text in listOf("5 € ", "10% ", "- ", "3, ", "5 + - ")) assertTrue(text, !onSymbols(text))

        // The operator follows a currency, not a number.
        val ime = ImeHarness { region = { "ES" } }
        ime.open(Layer.SYMBOLS)
        ime.tap("5")
        ime.space()
        ime.tap("€")
        ime.space()
        assertEquals("5 € ", ime.text)
        ime.open(Layer.SYMBOLS)
        ime.tap("-")
        ime.space()
        assertEquals("5 € - ", ime.text)
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    @Test
    fun `only the last symbol counts`() {
        val ime = ImeHarness { region = { "US" } }
        ime.open(Layer.SYMBOLS)
        ime.space()
        assertEquals("nothing typed", Layer.SYMBOLS, ime.view.layer)
        ime.tap("?")
        ime.tap(Key.Type.DELETE)
        ime.space()
        assertEquals("deleted", Layer.SYMBOLS, ime.view.layer)
        ime.tap("?")
        ime.tap(Key.Type.ENTER)
        assertEquals("Enter", Layer.SYMBOLS, ime.view.layer)
        // The symbol was typed before the letters were shown.
        ime.tapLabel("ABC")
        ime.tapLabel("?123")
        ime.space()
        assertEquals("before the letters", Layer.SYMBOLS, ime.view.layer)
        // The page changes, the symbol still counts.
        ime.open(Layer.SYMBOLS_2)
        ime.tap("€")
        ime.open(Layer.SYMBOLS)
        ime.space()
        assertEquals("other page", Layer.LETTERS, ime.view.layer)
    }

    @Test
    fun `number row digits do not count`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        ime.tap("5")
        ime.open(Layer.SYMBOLS)
        ime.tap("+")
        ime.space()
        assertEquals("5+ ", ime.text)
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    @Test
    fun `apostrophe continues the word`() {
        val ime = SuggestFixtures.harness(language = "en")
        ime.type("don")
        ime.open(Layer.SYMBOLS)
        ime.tap("'")
        ime.tap("t")
        ime.idle()
        assertEquals("don't", ime.text)
        assertEquals("don't", ime.service.word.word)
        assertTrue("${ime.frame.strip.slots}", "don't" in ime.frame.strip.slots)
    }

    @Test
    fun `off keeps the page`() {
        val ime = ImeHarness { region = { "ES" } }
        ime.setting(SettingsRepository.KEY_BACK_TO_LETTERS, "false")
        ime.eachAtOnce { case, page -> assertEquals(case, page, ime.view.layer) }
        ime.eachOther { assertTrue(it, ime.view.layer != Layer.LETTERS) }
    }

    @Test
    fun `number row digits on symbols count`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        for ((page, sum) in listOf(Layer.SYMBOLS_2 to "5×3=", Layer.SYMBOLS to "5+3")) {
            ime.input.set("")
            ime.open(page)
            for (c in sum) {
                ime.tap(c.toString())
                assertEquals("$page $c", page, ime.view.layer)
                ime.space()
                assertEquals("$page $c space", page, ime.view.layer)
            }
            ime.tapLabel("ABC")
        }
        ime.input.set("")
        ime.tap("5")
        ime.open(Layer.SYMBOLS)
        ime.tap("+")
        ime.space()
        assertEquals(Layer.LETTERS, ime.view.layer)
        ime.open(Layer.SYMBOLS)
        ime.tap("~")
        ime.space()
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    @Test
    fun `pads and emoji search keep their page`() {
        val phone = ImeHarness(info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_PHONE })
        phone.tapLabel("( )-")
        phone.tap("/")
        assertEquals("/", phone.text)
        assertEquals(Layer.SYMBOLS, phone.view.layer)

        val search = ImeHarness()
        search.openEmoji()
        search.tapPanel(EmojiPanelView.Kind.SEARCH)
        search.open(Layer.SYMBOLS)
        search.tap("'")
        search.tap("?")
        search.space()
        assertEquals("'? ", search.frame.search.query)
        assertEquals(Layer.SYMBOLS, search.view.layer)
        assertEquals("", search.text)
    }

    private companion object {
        val AT_ONCE = setOf("¿", "¡", "'")
    }
}
