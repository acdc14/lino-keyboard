package io.github.acdc14.lino.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class PrivacyTest {
    @Test
    fun `typed text never logged`() {
        val ime = ImeHarness()
        // Typing logs nothing at all: a per-key log line would leak the text one character at a time.
        ShadowLog.clear()
        ime.type("secreto")
        assertEquals("secreto", ime.text)
        val logs = ShadowLog.getLogs()
        assertTrue(logs.joinToString { "${it.tag}: ${it.msg}" }, logs.isEmpty())
    }
}
