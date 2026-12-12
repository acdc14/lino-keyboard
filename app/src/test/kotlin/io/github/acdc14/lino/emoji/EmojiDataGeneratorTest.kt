package io.github.acdc14.lino.emoji

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiDataGeneratorTest {
    @Test
    fun `generates asset from unicode data`() {
        val test =
            """
            # group: Smileys & Emotion
            1F600                                  ; fully-qualified     # 😀 E1.0 grinning face
            263A FE0F                              ; fully-qualified     # ☺️ E0.6 smiling face
            263A                                   ; unqualified         # ☺ E0.6 smiling face
            # group: Activities
            26BD                                   ; fully-qualified     # ⚽ E0.6 soccer ball
            # group: Travel & Places
            1F697                                  ; fully-qualified     # 🚗 E0.6 automobile
            # group: People & Body
            1F44B                                  ; fully-qualified     # 👋 E0.6 waving hand
            1F44B 1F3FB                            ; fully-qualified     # 👋🏻 E1.0 waving hand: light skin tone
            # group: Component
            1F9B0                                  ; component           # 🦰 E11.0 red hair
            """.trimIndent()
        val es =
            """
            <annotation cp="😀">cara | cara sonriendo | sonrisa</annotation>
            <annotation cp="😀" type="tts">cara sonriendo</annotation>
            <annotation cp="☺">cara | sonrisa</annotation>
            <annotation cp="☺" type="tts">cara feliz</annotation>
            <annotation cp="⚽">balón &amp; fútbol</annotation>
            <annotation cp="⚽" type="tts">balón de fútbol</annotation>
            """.trimIndent()
        val derived = """<annotation cp="🚗" type="tts">coche</annotation>"""

        val out = EmojiDataGenerator.generate(test, mapOf("es" to listOf(es, derived)))

        // Panel order: activities before travel; people with smileys; no unqualified, skin tones or components.
        assertEquals(
            listOf("smileys_people\t😀", "smileys_people\t☺️", "smileys_people\t👋", "activities\t⚽", "travel_places\t🚗"),
            out.list.lines().filter { it.isNotEmpty() }
        )
        // The name isn't repeated as a keyword; entities decoded; no annotation, no line (👋).
        assertEquals(
            listOf("😀\tcara sonriendo\tcara|sonrisa", "☺️\tcara feliz\tcara|sonrisa", "⚽\tbalón de fútbol\tbalón & fútbol", "🚗\tcoche\t"),
            out.names.getValue("es").lines().filter { it.isNotEmpty() }
        )
        val names = EmojiAsset.parseNames(out.names.getValue("es"))
        assertEquals(Annotation("cara sonriendo", listOf("cara", "sonrisa")), names["😀"])
        assertEquals(EmojiGroup.ACTIVITIES, EmojiAsset.parseList(out.list).single { it.text == "⚽" }.group)
    }

    @Test
    fun `bundled asset matches pinned sources`() {
        val sums = File(SOURCES, "SHA256SUMS").readLines().filter { it.isNotBlank() }.associate {
            it.substringAfter("  ") to
                it.substringBefore("  ")
        }
        for ((file, sum) in sums) assertEquals(file, sum, sha256(File(SOURCES, file)))

        val out =
            EmojiDataGenerator.generate(
                File(SOURCES, "emoji-test.txt").readText(),
                LANGUAGES.associateWith { lang ->
                    listOf("annotations", "annotationsDerived").map { File(SOURCES, "$it-$lang.xml").readText() }
                },
                HEADER
            )
        val files = mapOf(EmojiAsset.LIST to out.list) + out.names.mapKeys { EmojiAsset.names(it.key) }
        if (System.getenv("LINO_WRITE_EMOJI") == "1") {
            ASSETS.mkdirs()
            files.forEach { (name, text) -> File(ASSETS, name).writeText(text) }
        }
        files.forEach { (name, text) ->
            assertEquals("$name is stale: regenerate (app/emoji-sources/README.md)", text, File(ASSETS, name).readText())
        }
    }

    private fun sha256(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        val SOURCES = File("emoji-sources")
        val ASSETS = File("src/main/assets/${EmojiAsset.DIR}")
        val LANGUAGES = listOf("en", "es")
        const val HEADER = "Generated from Unicode 18.0 emoji-test.txt and CLDR 49 annotations (app/emoji-sources/); Unicode License v3."
    }
}
