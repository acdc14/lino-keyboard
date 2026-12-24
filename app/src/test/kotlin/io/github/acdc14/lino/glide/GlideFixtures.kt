package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.SideMargin
import java.io.File
import java.text.Normalizer
import java.util.Random
import kotlin.math.ceil
import kotlin.math.hypot

/** Strokes made from the shipped layouts, never recorded from anyone (060). */
object GlideFixtures {
    private const val DENSITY = 3f
    private const val PHONE_DP = 360f
    private const val LANDSCAPE_DP = 800f

    /** How far each letter is missed, in keys (glide/R1 AC2). */
    private const val SPREAD = 0.25
    private const val POINT_EVERY = 0.15f
    private const val ROUNDING = 2
    private const val POINT_MS = 8L

    val dictionaries: Map<String, Dictionary> by lazy {
        listOf("es", "en").associateWith { language ->
            val bytes = File("src/main/assets/${Dictionary.asset(language)}").readBytes()
            (Dictionary.read(bytes, language) as Dictionary.Result.Loaded).dictionary
        }
    }

    fun layout(language: String): Layout = LayoutFixtures.layout(language)

    fun frame(
        layout: Layout,
        widthDp: Float = PHONE_DP,
        pitch: RowPitch = RowPitch.NORMAL,
        insets: SideInsets = SideInsets.NONE
    ): KeyboardFrame = KeyboardGeometry.place(layout, widthDp * DENSITY, DENSITY, pitch, insets = insets)

    /** Every way the letters can be placed besides the default one. */
    fun geometries(language: String): Map<String, KeyboardFrame> {
        val layout = layout(language)
        val width = PHONE_DP * DENSITY
        return mapOf(
            "low rows" to frame(layout, pitch = RowPitch.LOW),
            "high rows" to frame(layout, pitch = RowPitch.HIGH),
            "number row" to frame(FieldLayouts.withNumberRow(layout, on = true)),
            "landscape" to frame(layout, widthDp = LANDSCAPE_DP, pitch = RowPitch.LOW),
            "side margins" to frame(layout, insets = SideInsets.of(width, DENSITY, SideMargin.entries.last(), null)),
            "one-handed" to frame(layout, insets = SideInsets.of(width, DENSITY, SideMargin.entries.first(), DockSide.RIGHT))
        )
    }

    /** The [n] most frequent words of two letters or more that aren't flagged. */
    fun frequent(dictionary: Dictionary, n: Int): List<String> = (0 until dictionary.size)
        .filter { i ->
            !dictionary.isOffensive(i) && dictionary.word(i).count(Char::isLetter) >= 2 && dictionary.word(i).none(Char::isDigit)
        }
        .sortedByDescending(dictionary::frequency)
        .take(n)
        .map(dictionary::word)

    /** Draws words over [frame]'s keys. */
    class Pen(private val frame: KeyboardFrame) {
        private val centers = HashMap<Char, Spot>()

        /** The path of [word] from key center to key center; with [random], each one missed a little and the corners cut. */
        fun draw(word: String, random: Random? = null): Stroke {
            val aimed = word.filter(Char::isLetter).map { c ->
                centers.getOrPut(c) { center(c) }.let {
                    if (random ==
                        null
                    ) {
                        it
                    } else {
                        it.missed(random)
                    }
                }
            }
            val xs = ArrayList<Float>()
            val ys = ArrayList<Float>()
            xs += aimed.first().x
            ys += aimed.first().y
            for ((a, b) in aimed.zipWithNext()) {
                val pieces = ceil(hypot((b.x - a.x) / a.width, (b.y - a.y) / a.height) / POINT_EVERY).toInt()
                for (p in 1..pieces) {
                    xs += a.x + (b.x - a.x) * p / pieces
                    ys += a.y + (b.y - a.y) * p / pieces
                }
            }
            val rounding = if (random == null) 0 else ROUNDING
            return Stroke().also { stroke -> for (i in xs.indices) stroke.add(mean(xs, i, rounding), mean(ys, i, rounding), i * POINT_MS) }
        }

        /** Found on the layout by its own rule, not with [GlideKeys]. */
        private fun center(letter: Char): Spot {
            val lower = letter.lowercase()
            val base = Normalizer.normalize(lower, Normalizer.Form.NFD).take(1)
            val key =
                checkNotNull(
                    frame.keys.find {
                        it.key.output == lower
                    } ?: frame.keys.find { it.key.output == base }
                ) { "no key for $letter" }
            // The edge keys' touch areas reach the margins.
            val width = frame.keys.first { it.key.output == "s" }.hit.width()
            return Spot(key.plate.centerX(), key.plate.centerY(), width, key.hit.height())
        }
    }

    fun stroke(frame: KeyboardFrame, word: String): Stroke = Pen(frame).draw(word)

    private class Spot(val x: Float, val y: Float, val width: Float, val height: Float) {
        fun missed(random: Random) = Spot(
            x + (random.nextGaussian() * SPREAD * width).toFloat(),
            y + (random.nextGaussian() * SPREAD * height).toFloat(),
            width,
            height
        )
    }

    /** The mean of value [i] and its neighbours up to [reach] away: corners are cut, ends stay. */
    private fun mean(values: List<Float>, i: Int, reach: Int): Float {
        val near = minOf(reach, i, values.lastIndex - i)
        var sum = 0f
        for (k in i - near..i + near) sum += values[k]
        return sum / (2 * near + 1)
    }
}
