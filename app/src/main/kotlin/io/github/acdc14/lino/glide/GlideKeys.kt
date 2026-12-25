package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Fold
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardFrame

/**
 * The letter keys' centers (glide/R1). Distances are measured in keys, [width] across and [height]
 * down, so every size and shape of the keyboard is recognized alike.
 */
class GlideKeys(
    private val letters: CharArray,
    private val xs: FloatArray,
    private val ys: FloatArray,
    val width: Float,
    val height: Float
) {
    val size: Int get() = letters.size

    private val table = IntArray(TABLE_SIZE) { find(it.toChar()) }

    /** Center of key [i], in keys. */
    fun x(i: Int): Float = xs[i] / width

    fun y(i: Int): Float = ys[i] / height

    /**
     * The key that writes [c]: its own (es: ñ), else its base letter's (á → a); [NONE] for a letter that isn't
     * on the page or a digit, [SKIPPED] for a sign inside a word (don't), which a stroke doesn't draw.
     */
    fun of(c: Char): Int = if (c.code < TABLE_SIZE) table[c.code] else find(c)

    private fun find(c: Char): Int {
        val lower = c.lowercaseChar()
        val own = letters.indexOf(lower)
        if (own >= 0) return own
        if (!lower.isLetterOrDigit()) return SKIPPED
        return letters.indexOf(Fold.char(lower))
    }

    /** The same letters in the same places: a page shown again needs no new word index. */
    override fun equals(other: Any?): Boolean = other is GlideKeys && letters.contentEquals(other.letters) && xs.contentEquals(other.xs) &&
        ys.contentEquals(other.ys) && width == other.width && height == other.height

    override fun hashCode(): Int = 31 * xs.contentHashCode() + ys.contentHashCode()

    companion object {
        const val NONE = -1
        const val SKIPPED = -2

        /** Up to Latin Extended-B, as in [Fold]. */
        private const val TABLE_SIZE = 0x250

        fun isLetter(key: Key): Boolean = key.type == Key.Type.CHARACTER && key.output.singleOrNull()?.isLetter() == true

        /** The letters of a placed letters page. */
        fun of(frame: KeyboardFrame): GlideKeys {
            val keys = frame.keys.filter { isLetter(it.key) }
            return GlideKeys(
                CharArray(keys.size) { keys[it].key.output[0].lowercaseChar() },
                FloatArray(keys.size) { keys[it].plate.centerX() },
                FloatArray(keys.size) { keys[it].plate.centerY() },
                // The edge keys' touch areas reach the margins, and the outer rows' the padding.
                keys.minOfOrNull { it.hit.width() } ?: 1f,
                keys.minOfOrNull { it.hit.height() } ?: 1f
            )
        }
    }
}
