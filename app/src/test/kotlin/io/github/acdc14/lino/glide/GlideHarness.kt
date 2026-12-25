package io.github.acdc14.lino.glide

import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import java.util.concurrent.Executor

/** "lama" and "llama" share a path; "hola" and "gola" start on neighbouring keys. */
private val ES =
    DictionaryBuilder.build(
        "es",
        listOf("hola" to 170, "mundo" to 160, "casa" to 180, "secreto" to 120, "llama" to 150, "lama" to 90, "el" to 200, "de" to 220)
            .map { (word, frequency) -> Entry(word, frequency, false) },
        Dictionary.BUDGET_BYTES
    )

private val EN = DictionaryBuilder.build("en", listOf(Entry("hello", 170, false), Entry("world", 160, false)), Dictionary.BUDGET_BYTES)

/** A keyboard with a small dictionary, whose words arrive on the next [ImeHarness.idle]. */
fun glideHarness(
    info: EditorInfo = ImeHarness.textField(),
    languages: List<String> = listOf("es"),
    configure: LinoInputMethodService.() -> Unit = {}
) = ImeHarness(info, languages = languages) {
    suggestionLoader = Executor(Runnable::run)
    dictionarySource = { mapOf("es" to ES, "en" to EN)[it] }
    configure()
}

/** Slides [pointer] through the centers of [keys], in small moves; it stays down unless [lift]. */
fun ImeHarness.slide(keys: String, pointer: Int = 0, lift: Boolean = true) {
    val centers = keys.map { center(it.toString()) }
    val (x, y) = centers.first()
    touch(MotionEvent.ACTION_DOWN, pointer, x, y)
    slideThrough(centers, pointer)
    if (lift) centers.last().let { (endX, endY) -> touch(MotionEvent.ACTION_UP, pointer, endX, endY) }
}

/** Moves the finger already down along [points]. */
fun ImeHarness.slideThrough(points: List<Pair<Float, Float>>, pointer: Int = 0) {
    for ((from, to) in points.zipWithNext()) {
        for (i in 1..MOVES) {
            val part = i.toFloat() / MOVES
            touch(
                MotionEvent.ACTION_MOVE,
                pointer,
                from.first + (to.first - from.first) * part,
                from.second + (to.second - from.second) * part
            )
        }
    }
}

/** Glides [word] and waits for it. */
fun ImeHarness.glide(word: String) {
    slide(word)
    idle()
}

private const val MOVES = 6
