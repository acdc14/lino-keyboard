package io.github.acdc14.lino.dictionary

import java.text.Normalizer

/**
 * Case- and accent-insensitive matching (suggestions/R4): each char folds to one char, lowercased
 * and without diacritics (an accented vowel or n with tilde folds to its base letter), so folded and original words have
 * the same length. Chars past Latin Extended-B only lowercase.
 */
object Fold {
    private const val TABLE_SIZE = 0x250

    private val table =
        CharArray(TABLE_SIZE) { code ->
            val lower = code.toChar().lowercaseChar()
            val base = Normalizer.normalize(lower.toString(), Normalizer.Form.NFD)
            if (base.length > 1 && base.drop(1).all { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }) base[0] else lower
        }

    fun char(c: Char): Char = if (c.code < TABLE_SIZE) table[c.code] else c.lowercaseChar()

    fun word(text: CharSequence): String = buildString(text.length) { text.forEach { append(char(it)) } }

    /** Orders words by their folded form, the order of a dictionary asset. */
    val ORDER: Comparator<String> =
        Comparator { a, b ->
            val n = minOf(a.length, b.length)
            for (i in 0 until n) {
                val d = char(a[i]) - char(b[i])
                if (d != 0) return@Comparator d
            }
            a.length - b.length
        }
}
