package io.github.acdc14.lino.emoji

import io.github.acdc14.lino.layout.LayoutSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiCatalogTest {
    private val source =
        object : LayoutSource {
            override fun list() = emptyList<String>()

            override fun read(name: String): String? = when (name) {
                EmojiAsset.LIST -> "# header\nsmileys_people\t😀\nanimals_nature\t🐱\nflags\t🏴‍☠️\nbad line\n"
                EmojiAsset.names("es") -> "🐱\tcara de gato\tgato|mascota\n"
                EmojiAsset.names("en") -> "😀\tgrinning face\tsmile\n🐱\tcat face\tcat\n"
                else -> null
            }
        }

    @Test
    fun `unrenderable emoji hidden`() {
        val catalog = EmojiCatalog.load(source, listOf("es")) { it != "🏴‍☠️" }
        assertEquals(listOf("😀", "🐱"), catalog.emoji.map { it.text })
        assertFalse("🏴‍☠️" in catalog)
        assertTrue(EmojiGroup.FLAGS !in catalog.groups)
        // Names: the language's, else English.
        assertEquals("cara de gato", catalog.name("🐱", "es"))
        assertEquals("grinning face", catalog.name("😀", "es"))
    }
}
