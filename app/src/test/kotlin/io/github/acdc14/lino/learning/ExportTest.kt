package io.github.acdc14.lino.learning

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportTest {
    @Test
    fun `export writes words only`() {
        val store = FakeLearnedWords("zorblat" to 3, "Lino" to 2, "ñandú" to 1)
        val out = ByteArrayOutputStream()
        // In the store's order (SQLite NOCASE folds ASCII only, so "ñ" sorts after "z").
        LearnedExport.write(store.words(), out)
        assertEquals("Lino\nzorblat\nñandú\n", out.toString(Charsets.UTF_8))
    }
}
