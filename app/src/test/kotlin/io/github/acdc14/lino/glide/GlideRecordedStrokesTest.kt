package io.github.acdc14.lino.glide

import io.github.acdc14.lino.learning.LearnedIndex
import java.io.File
import java.util.stream.Collectors
import java.util.stream.IntStream
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Measures the recognizer with FUTO's recorded swipes (MIT, huggingface.co/datasets/futo-org/swipe.futo.org), which
 * are neither in the repo nor in the app. Only for development: skipped unless `LINO_SWIPES` names a folder with
 * their `.jsonl` files, whole or cut.
 */
@RunWith(RobolectricTestRunner::class)
class GlideRecordedStrokesTest {
    private class Sample(val file: String, val language: String, val word: String, val stroke: Stroke)

    @Test
    fun `recorded strokes`() {
        val folder = System.getenv("LINO_SWIPES")?.let(::File)
        assumeTrue("LINO_SWIPES isn't set", folder != null)
        val samples = folder!!.listFiles { f -> f.extension == "jsonl" }.orEmpty().sorted().flatMap(::read)
        val report = StringBuilder()
        for ((set, strokes) in samples.groupBy { "${it.file} ${it.language}" }) {
            val dictionary = GlideFixtures.dictionaries.getValue(strokes.first().language)
            val keys = keys(strokes.first().language)
            val drawn = strokes.filter { s -> dictionary.exactRange(s.word).any { dictionary.word(it).equals(s.word, ignoreCase = true) } }
            val recognizers = ThreadLocal.withInitial { PathRecognizer(dictionary, keys) }
            val places =
                IntStream.range(0, drawn.size).parallel().mapToObj { i ->
                    val found = recognizers.get()!!.recognize(drawn[i].stroke, LearnedIndex.EMPTY, offensive = true)
                    if (found.isEmpty()) NOTHING else found.indexOfFirst { it.equals(drawn[i].word, ignoreCase = true) }
                }.collect(Collectors.toList())

            fun percent(count: Int) = "%.1f %%".format(count * 100f / drawn.size)
            report.appendLine(
                "$set: ${drawn.size} strokes (${strokes.size - drawn.size} of words that aren't in the dictionary), first " +
                    "${percent(
                        places.count {
                            it == 0
                        }
                    )}, among three ${percent(places.count { it >= 0 })}, nothing ${percent(places.count { it == NOTHING })}"
            )
        }
        println(report)
        File("build/reports/glide.txt").apply { parentFile!!.mkdirs() }.writeText(report.toString())
    }

    /** The one-finger strokes over a Spanish or QWERTY layout whose recorded distance to the word's path isn't absurd. */
    private fun read(file: File): List<Sample> = file.useLines { lines ->
        lines.mapNotNull { line ->
            val row = try {
                JSONObject(line)
            } catch (_: JSONException) {
                return@mapNotNull null // the last line of a cut file
            }
            val language = row.optString("language", "en")
            val layout = row.optString("layout", "qwerty")
            val points = row.optJSONArray("data")
            val word = row.getString("word").trim { !it.isLetter() }
            val valid = layout == LAYOUTS[language] && points != null && word.length > 1 && word.all { it.isLetter() || it in "'-" }
            if (!valid || row.optDouble("distance", 0.0) >= MAX_DISTANCE) return@mapNotNull null
            val stroke = Stroke()
            for (i in 0 until points.length()) {
                val p = points.getJSONObject(i)
                stroke.add(p.getDouble("x").toFloat() * COLUMNS, p.getDouble("y").toFloat() * ROWS, p.getLong("t"))
            }
            Sample(file.name, language, word, stroke)
        }.toList()
    }

    /** The recordings' layouts, one unit per key: three rows of the whole width. */
    private fun keys(language: String): GlideKeys {
        val rows = listOf("qwertyuiop" to 0f, if (language == "es") "asdfghjklñ" to 0f else "asdfghjkl" to 0.5f, "zxcvbnm" to 1.5f)
        val letters = rows.flatMapIndexed { r, (row, left) -> row.mapIndexed { i, c -> Triple(c, left + i + 0.5f, r + 0.5f) } }
        return GlideKeys(
            CharArray(letters.size) { letters[it].first },
            FloatArray(letters.size) { letters[it].second },
            FloatArray(letters.size) { letters[it].third },
            1f,
            1f
        )
    }

    private companion object {
        val LAYOUTS = mapOf("en" to "qwerty", "es" to "spanish")
        const val COLUMNS = 10f
        const val ROWS = 3f
        const val MAX_DISTANCE = 100.0
        const val NOTHING = -2
    }
}
