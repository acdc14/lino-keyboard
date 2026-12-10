package io.github.acdc14.lino.ime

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
}
