package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.emoji.Annotation
import io.github.acdc14.lino.emoji.Emoji
import io.github.acdc14.lino.emoji.EmojiCatalog
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiMatcher
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** suggestions/R8: the emoji the strip offers for a typed word. */
@RunWith(RobolectricTestRunner::class)
class EmojiSuggestionsTest {
    /** A small catalog: 😺 lists "gato" as a keyword before 🐈, whose name is "gato". */
    private val catalog =
        EmojiCatalog(
            listOf("😺", "🐱", "🐈", "🍕").map { Emoji(it, EmojiGroup.ANIMALS_NATURE) },
            mapOf(
                "es" to
                    mapOf(
                        "😺" to Annotation("gato sonriendo", listOf("gato", "sonrisa", "felino")),
                        "🐱" to Annotation("cara de gato", listOf("mascota", "felino")),
                        "🐈" to Annotation("gato", listOf("minino")),
                        "🍕" to Annotation("pizza", listOf("porción"))
                    ),
                "en" to
                    mapOf(
                        "😺" to Annotation("grinning cat", listOf("smile")),
                        "🐱" to Annotation("cat face", listOf("cat", "kitty")),
                        "🐈" to Annotation("feline", listOf("pet")),
                        "🍕" to Annotation("pizza", listOf("slice"))
                    )
            )
        )

    private val matcher = EmojiMatcher(catalog)

    @Test
    fun `matches keywords in keyboard language and english`() {
        for (word in listOf("mascota", "MASCOTA", "máscota")) assertEquals(word, "🐱", matcher.match(word, "es"))
        assertEquals("🐱", matcher.match("kitty", "es"))
        assertEquals("🐱", matcher.match("cat", "en"))
        assertEquals("🐱", matcher.match("cara de gato", "es"))
    }

    @Test
    fun `whole names and keywords only`() {
        for (word in listOf("masc", "piz", "a", "p", "zorblat", "")) assertNull(word, matcher.match(word, "es"))
    }

    @Test
    fun `offers the best match only`() {
        // "gato" is 😺's keyword (earlier in panel order) and 🐈's whole name: the name wins.
        assertEquals("🐈", matcher.match("gato", "es"))
        // Among keyword matches, panel order decides.
        assertEquals("😺", matcher.match("sonrisa", "es"))
        assertEquals("😺", matcher.match("felino", "es"))
    }

    @Test
    fun `the most recent match wins`() {
        fun gato(vararg recents: String) = matcher.match("gato", "es", recents.toList())
        assertEquals("😺", gato("😺"))
        assertEquals("🐈", gato("🐈", "😺"))
        assertEquals("😺", gato("😺", "🐈"))
        // Recents that don't match the word change nothing.
        assertEquals("🐈", gato("🍕", "🐱"))
        assertEquals("😺", gato("🍕", "😺"))
        assertNull(matcher.match("zorblat", "es", listOf("😺")))
    }

    @Test
    fun `recents win across languages`() {
        // "pizza" names 🍕 in Spanish and is an English keyword of 🐱 here.
        val mixed =
            EmojiMatcher(
                EmojiCatalog(
                    listOf("🍕", "🐱").map { Emoji(it, EmojiGroup.ANIMALS_NATURE) },
                    mapOf(
                        "es" to mapOf("🍕" to Annotation("pizza", emptyList()), "🐱" to Annotation("gato", emptyList())),
                        "en" to mapOf("🍕" to Annotation("slice", emptyList()), "🐱" to Annotation("cat", listOf("pizza")))
                    )
                )
            )
        assertEquals("🍕", mixed.match("pizza", "es"))
        assertEquals("🐱", mixed.match("pizza", "es", listOf("🐱", "🍕")))
    }

    @Test
    fun `ranking follows the recents as they change`() {
        val ime = SuggestFixtures.harness()
        ime.openEmoji()
        ime.tapEmoji("🐱")
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        ime.type("gato")
        ime.idle()
        assertEquals("🐱", ime.frame.strip.emoji)
        // After the space too.
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("🐱", ime.frame.strip.emoji)
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        ime.type("gato")
        ime.idle()
        assertEquals("🐈", ime.frame.strip.emoji)
    }

    @Test
    fun `just typed word keeps its emoji until the next key`() {
        val ime = SuggestFixtures.harness()
        ime.type("pizza")
        ime.idle()
        assertEquals("🍕", ime.frame.strip.emoji)
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("pizza ", ime.text)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        assertEquals("🍕", ime.frame.strip.emoji)
        // Our own cursor update after the space keeps it.
        ime.selectionChanged()
        assertEquals("🍕", ime.frame.strip.emoji)
        // The next key ends it: the new word has no emoji.
        ime.type("zz")
        ime.idle()
        assertNull(ime.frame.strip.emoji)
        // A cursor move ends it too.
        ime.tap(Key.Type.SPACE)
        ime.type("pizza")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("🍕", ime.frame.strip.emoji)
        ime.selectionChanged(0)
        assertNull(ime.frame.strip.emoji)
    }

    @Test
    fun `matches the word as committed`() {
        val ime = SuggestFixtures.harness { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        ime.type("gatp")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals("gato ", ime.text)
        assertEquals("🐈", ime.frame.strip.emoji)
    }

    @Test
    fun `unrenderable emoji not offered`() {
        // "kitty" matches 🐱 only.
        val ime = SuggestFixtures.harness { emojiRenderable = { it != "🐱" } }
        ime.type("kitty")
        ime.idle()
        assertEquals(listOf("kitty", "", ""), ime.frame.strip.slots)
        assertNull(ime.frame.strip.emoji)
    }

    @Test
    fun `matching never blocks typing`() {
        val pending = ArrayList<Runnable>()
        val ime = SuggestFixtures.harness { emojiLoader = Executor { pending += it } }
        ime.type("gato")
        // Typed and shown at once; the catalog is still loading, so no emoji yet.
        assertEquals("gato", ime.input.composing)
        ime.idle()
        assertEquals("gato", ime.frame.strip.slots[0])
        assertNull(ime.frame.strip.emoji)
        assertEquals(1, pending.size)
        // The catalog arrives: the word on screen gets its emoji.
        pending.removeAt(0).run()
        ime.idle()
        assertEquals("🐈", ime.frame.strip.emoji)

        // A match for an older word is dropped.
        val queued = ArrayList<Runnable>()
        val engine = SuggestionEngine({ null }, { queued += it }, Runnable::run).apply { emoji = matcher }
        engine.setLanguage("es")
        queued.removeAt(0).run()
        val delivered = ArrayList<String?>()
        engine.lookup("ga", correct = false, withEmoji = true) { _, _, e -> delivered += "ga:$e" }
        engine.lookup("gato", correct = false, withEmoji = true) { _, _, e -> delivered += "gato:$e" }
        queued.forEach(Runnable::run)
        assertEquals(listOf("gato:🐈"), delivered)
    }

    @Test
    fun `late report keeps the emoji`() {
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 0
            initialSelEnd = 0
        }
        val ime = SuggestFixtures.harness(info)
        ime.type("pizza")
        ime.tap(Key.Type.SPACE)
        ime.idle()
        // The reports of "pizz" and "pizza".
        ime.deliver(5)
        assertEquals("🍕", ime.frame.strip.emoji)
        ime.frame.strip.onEmoji("🍕")
        assertEquals("🍕 ", ime.text)
    }
}
