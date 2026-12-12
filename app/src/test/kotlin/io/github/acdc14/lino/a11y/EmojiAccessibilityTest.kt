package io.github.acdc14.lino.a11y

import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class EmojiAccessibilityTest {
    @Test
    @Config(qualifiers = "es")
    fun `emoji labeled in ui language`() {
        val ime = ImeHarness(languages = listOf("en"))
        ime.openEmoji()
        val panel = ime.frame.panel
        val cat = checkNotNull(panel.cellOf("🐱"))
        val targets = panel.targets()
        val provider = panel.accessibilityNodeProvider
        fun label(i: Int) = provider.createAccessibilityNodeInfo(i)!!.contentDescription.toString()
        assertEquals("cara de gato", label(targets.indexOfFirst { it.kind == cat.kind && it.emoji == "🐱" }))
        assertEquals(
            "Animales y naturaleza",
            label(
                targets.indexOfFirst {
                    it.kind == EmojiPanelView.Kind.TAB &&
                        it.group == EmojiGroup.ANIMALS_NATURE
                }
            )
        )
        assertEquals("Buscar emoji", label(targets.indexOfFirst { it.kind == EmojiPanelView.Kind.SEARCH }))
    }
}
