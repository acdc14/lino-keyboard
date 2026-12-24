package io.github.acdc14.lino.dictionary

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException

/**
 * A language's word list (suggestions/R2): words in [Fold.ORDER] with a frequency (0–255) and an
 * offensive flag, kept as one char buffer to stay compact in memory.
 */
class Dictionary private constructor(
    val language: String,
    private val chars: CharArray,
    private val starts: IntArray,
    private val frequencies: ByteArray,
    private val offensive: BooleanArray
) {
    val size: Int get() = frequencies.size

    fun word(i: Int): String = String(chars, starts[i], starts[i + 1] - starts[i])

    fun frequency(i: Int): Int = frequencies[i].toInt() and BYTE

    fun isOffensive(i: Int): Boolean = offensive[i]

    fun length(i: Int): Int = starts[i + 1] - starts[i]

    /** Char [k] of word [i], as written. */
    fun char(i: Int, k: Int): Char = chars[starts[i] + k]

    /** Char [k] of word [i], folded ([Fold]). */
    fun foldedChar(i: Int, k: Int): Char = Fold.char(chars[starts[i] + k])

    /** Indices of the words whose folded form equals the folded [word]: `[first, last)`. */
    fun exactRange(word: String): IntRange {
        val key = Fold.word(word)
        val first = lowerBound(key)
        var last = first
        while (last < size && compare(last, key) == 0) last++
        return first until last
    }

    /** Indices of the words whose folded form starts with the folded [prefix]: `[first, last)`. */
    fun prefixRange(prefix: String): IntRange {
        val key = Fold.word(prefix)
        val first = lowerBound(key)
        var last = first
        while (last < size && startsWith(last, key)) last++
        return first until last
    }

    private fun lowerBound(key: String): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (compare(mid, key) < 0) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun compare(i: Int, key: String): Int {
        val start = starts[i]
        val length = starts[i + 1] - start
        for (k in 0 until minOf(length, key.length)) {
            val d = Fold.char(chars[start + k]) - key[k]
            if (d != 0) return d
        }
        return length - key.length
    }

    private fun startsWith(i: Int, key: String): Boolean {
        val start = starts[i]
        if (starts[i + 1] - start < key.length) return false
        return key.indices.all { Fold.char(chars[start + it]) == key[it] }
    }

    /** Why an asset was rejected (suggestions/R3); never carries words. */
    enum class Error { MISSING, BAD_MAGIC, BAD_VERSION, WRONG_LANGUAGE, TRUNCATED }

    sealed interface Result {
        data class Loaded(val dictionary: Dictionary) : Result

        data class Failed(val error: Error) : Result
    }

    companion object {
        /** File layout: magic, version, language, word count, then per word: frequency, flags, UTF-8 length, UTF-8 bytes. */
        val MAGIC = byteArrayOf('L'.code.toByte(), 'N'.code.toByte(), 'D'.code.toByte(), 'C'.code.toByte())
        const val VERSION = 1
        const val FLAG_OFFENSIVE = 1
        const val MAX_WORD_BYTES = 255
        const val DIR = "dictionaries"

        /** Asset size budget per language (suggestions/R2). */
        const val BUDGET_BYTES = 2_000_000
        private const val BYTE = 0xFF

        fun asset(language: String) = "$DIR/$language.dict"

        /** Parses an asset for [language]; any mismatch or a short file is an error, never a crash. */
        fun read(bytes: ByteArray?, language: String): Result {
            if (bytes == null) return Result.Failed(Error.MISSING)
            return try {
                parse(DataInputStream(ByteArrayInputStream(bytes)), language)
            } catch (_: EOFException) {
                Result.Failed(Error.TRUNCATED)
            }
        }

        private fun parse(input: DataInputStream, language: String): Result {
            val magic = ByteArray(MAGIC.size).also(input::readFully)
            if (!magic.contentEquals(MAGIC)) return Result.Failed(Error.BAD_MAGIC)
            if (input.readUnsignedByte() != VERSION) return Result.Failed(Error.BAD_VERSION)
            val tag = ByteArray(input.readUnsignedByte()).also(input::readFully).decodeToString()
            if (tag != language) return Result.Failed(Error.WRONG_LANGUAGE)
            val count = input.readInt()
            if (count < 0 || count > input.available()) return Result.Failed(Error.TRUNCATED)
            val frequencies = ByteArray(count)
            val offensive = BooleanArray(count)
            val starts = IntArray(count + 1)
            val text = StringBuilder(count * AVERAGE_WORD)
            val buffer = ByteArray(MAX_WORD_BYTES)
            for (i in 0 until count) {
                frequencies[i] = input.readUnsignedByte().toByte()
                offensive[i] = input.readUnsignedByte() and FLAG_OFFENSIVE != 0
                val length = input.readUnsignedByte()
                input.readFully(buffer, 0, length)
                starts[i] = text.length
                text.append(buffer.decodeToString(0, length))
            }
            starts[count] = text.length
            val chars = CharArray(text.length).also { text.getChars(0, text.length, it, 0) }
            return Result.Loaded(Dictionary(language, chars, starts, frequencies, offensive))
        }

        private const val AVERAGE_WORD = 10
    }
}
