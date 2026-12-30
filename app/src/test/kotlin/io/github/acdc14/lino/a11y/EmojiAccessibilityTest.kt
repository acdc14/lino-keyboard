package io.github.acdc14.lino.a11y

import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.panel.PanelView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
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

    @Test
    fun `clear recents without holding`() {
        val ime = ImeHarness(languages = listOf("en"))
        val manager = ime.service.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setTouchExplorationEnabled(true)
        ime.service.recents.clear()
        ime.service.recents.settle()
        listOf("🐱", "😀").forEach(ime.service.recents::add)
        ime.openEmoji()
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        clearsWithoutHolding(ime, ime.frame.panel, "Clear recent emoji") { ime.service.recents.items }
    }
}

/** emoji/R9 with TalkBack: the click action and lifting while exploring clear and undo, and the hint is never read. */
internal fun clearsWithoutHolding(ime: ImeHarness, view: PanelView, clear: String, list: () -> List<String>) {
    val before = list()
    check(before.isNotEmpty())
    fun node() = view.targets().indexOfFirst { it.clears }
    fun label() = view.accessibilityNodeProvider.createAccessibilityNodeInfo(node())!!.contentDescription.toString()
    fun click() = assertTrue(view.accessibilityNodeProvider.performAction(node(), AccessibilityNodeInfo.ACTION_CLICK, null))
    fun explore() {
        val button = view.targets()[node()].bounds
        for (action in listOf(MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_EXIT)) {
            val event = MotionEvent.obtain(0L, 0L, action, button.centerX(), button.centerY(), 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            view.dispatchGenericMotionEvent(event)
            event.recycle()
        }
    }
    for (activate in listOf(::click, ::explore)) {
        assertEquals(clear, label())
        activate()
        assertEquals(emptyList<String>(), list())
        assertEquals("Undo", label())
        activate()
        assertEquals(before, list())
    }
    val button = view.targets()[node()].bounds
    ime.tapIn(view, button.centerX(), button.centerY())
    assertTrue(view.clearHint)
    assertEquals(clear, label())
    click()
    assertEquals(emptyList<String>(), list())
}
