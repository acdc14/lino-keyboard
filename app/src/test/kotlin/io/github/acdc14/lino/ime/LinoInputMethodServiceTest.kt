package io.github.acdc14.lino.ime

import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LinoInputMethodServiceTest {
    @Test
    fun `creates input view`() {
        val service = Robolectric.buildService(LinoInputMethodService::class.java).create().get()
        assertNotNull(service.onCreateInputView())
    }

    @Test
    fun `layouts parsed once`() {
        val source = DirLayoutSource(LayoutFixtures.ASSETS)
        val ime = ImeHarness(languages = listOf("es", "en")) { layoutSource = { source } }
        val shown = mutableSetOf(ime.view.keyboardLayout?.language)
        repeat(SHOWS - 1) {
            ime.swipeSpace(ime.view.width / 4f)
            // The same value: only the show.
            ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "false")
            shown += ime.view.keyboardLayout?.language
        }
        assertEquals(setOf("es", "en"), shown)
        assertEquals(listOf("en.json", "es.json"), source.names.sorted())
    }

    private companion object {
        const val SHOWS = 5
    }
}
