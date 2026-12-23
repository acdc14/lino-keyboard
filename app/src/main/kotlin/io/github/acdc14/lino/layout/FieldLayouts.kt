package io.github.acdc14.lino.layout

import android.util.Log
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.field.LayoutKind

/**
 * The layout a field shows (field-layouts/R2–R5): the active language's letters, with `@` or `/`
 * in place of the bottom row's comma for email and URL, or a pad from `assets/pads/`. Letters and symbols get
 * the number row on top when it is on (settings/R4), and digits on long-press when it's off (editing/R8). Each result is built once and kept.
 * A missing or invalid pad is a packaging error: logged, letters shown.
 */
class FieldLayouts(private val pads: LayoutSource, private val log: (String) -> Unit = { Log.w(TAG, it) }) {
    private val padCache = HashMap<String, Layout?>()
    private val cache = HashMap<Variant, Layout>()

    /** Languages whose wrong digits row is already logged (field-layouts/R7). */
    private val reported = HashSet<String>()

    /** Letters layouts are one instance per language (LayoutRepository), so the language names them. */
    private data class Variant(val language: String, val kind: LayoutKind, val signed: Boolean, val digits: Digits)

    /** Where the letters offer the digits; [HIDDEN]: the number row is on but gives its place to emoji search (emoji/R3). */
    private enum class Digits { ROW, HIDDEN, AFTER_ACCENT, FIRST }

    fun select(
        policy: FieldPolicy,
        letters: Layout,
        numberRow: Boolean = false,
        first: LongPressFirst = LongPressFirst.ACCENTS,
        searching: Boolean = false
    ): Layout {
        val digits =
            when {
                numberRow && searching -> Digits.HIDDEN
                numberRow -> Digits.ROW
                first == LongPressFirst.NUMBERS -> Digits.FIRST
                else -> Digits.AFTER_ACCENT
            }
        val variant = Variant(letters.language, policy.kind, policy.signed, digits)
        return cache.getOrPut(variant) { build(variant, letters) }
    }

    private fun build(v: Variant, letters: Layout): Layout = when (v.kind) {
        LayoutKind.TEXT, LayoutKind.PASSWORD -> withDigits(letters, v.digits)
        LayoutKind.EMAIL -> withDigits(withBottomKey(letters, EMAIL_KEY), v.digits)
        LayoutKind.URL -> withDigits(withBottomKey(letters, URL_KEY), v.digits)
        LayoutKind.NUMBER -> pad(NUMBER)?.let { numberPad(it, v.signed, separators = true) } ?: letters
        LayoutKind.NUMERIC_PASSWORD -> pad(NUMBER)?.let { numberPad(it, signed = false, separators = false) } ?: letters
        LayoutKind.DATETIME -> pad(DATETIME) ?: letters
        LayoutKind.PHONE -> pad(PHONE) ?: letters
    }

    private fun withDigits(letters: Layout, digits: Digits): Layout {
        if (wrongDigitsRow(letters) && reported.add(letters.language)) log("digits row invalid: ${letters.language}")
        return when (digits) {
            Digits.ROW -> withNumberRow(letters, on = true)
            Digits.HIDDEN -> letters
            Digits.AFTER_ACCENT -> withHeldDigits(letters, LongPressFirst.ACCENTS)
            Digits.FIRST -> withHeldDigits(letters, LongPressFirst.NUMBERS)
        }
    }

    private fun pad(name: String): Layout? {
        // An invalid pad is cached as null too: read and reported once.
        if (name !in padCache) padCache[name] = load(name)
        return padCache[name]
    }

    private fun load(name: String): Layout? {
        val text = pads.read(name + EXTENSION) ?: return null.also { log("pad missing: $name") }
        return when (val result = LayoutParser.parsePad(name, text)) {
            is LayoutResult.Valid -> result.layout
            is LayoutResult.Invalid -> null.also { log("pad invalid: $name: ${result.error}") }
        }
    }

    companion object {
        private const val TAG = "LinoLayout"
        private const val EXTENSION = ".json"
        const val DIR = "pads"
        const val NUMBER = "number"
        const val DATETIME = "datetime"
        const val PHONE = "phone"
        private const val COMMA = ","
        private const val EMAIL_KEY = "@"
        private const val URL_KEY = "/"
        private const val MINUS = "-"
        private const val POINT = "."

        /** The symbols page's first row, or null without one or with a key that isn't a character (field-layouts/R7). */
        private fun digitsRow(letters: Layout): List<Key>? =
            letters.layers[Layer.SYMBOLS]?.firstOrNull()?.takeIf { row -> row.all { it.type == Key.Type.CHARACTER } }

        private fun wrongDigitsRow(letters: Layout) = !letters.layers[Layer.SYMBOLS].isNullOrEmpty() && digitsRow(letters) == null

        /** The letters with the bottom row's comma replaced by [output], its shortcuts kept (field-layouts/R4); unchanged without one. */
        internal fun withBottomKey(letters: Layout, output: String): Layout {
            val bottom = letters.rows.last()
            val comma = bottom.indexOfFirst { it.type == Key.Type.CHARACTER && it.output == COMMA }
            if (comma < 0) return letters
            val key = bottom[comma].copy(
                label = output,
                output = output,
                shiftedOutput = output,
                longPress = emptyList(),
                a11yKey = null
            )
            return letters.copy(rows = letters.rows.dropLast(1) + listOf(bottom.toMutableList().also { it[comma] = key }))
        }

        /**
         * The symbols page's digits row above the letters when [on] (settings/R4); unchanged without one. Both symbols
         * pages show it too, page 1 with page 2's first row in place of its own digits (typing/R15); without a page 2,
         * page 1 stays as it is.
         */
        internal fun withNumberRow(letters: Layout, on: Boolean): Layout {
            val digits = digitsRow(letters)
            if (!on || digits == null) return letters
            val symbols2 = letters.layers[Layer.SYMBOLS_2]
            val layers =
                if (symbols2.isNullOrEmpty()) {
                    letters.layers
                } else {
                    letters.layers +
                        mapOf(
                            Layer.SYMBOLS to listOf(digits, symbols2.first()) + letters.layers.getValue(Layer.SYMBOLS).drop(1),
                            Layer.SYMBOLS_2 to listOf(digits) + symbols2
                        )
                }
            return letters.copy(rows = listOf(digits) + letters.rows, layers = layers, numberRow = true)
        }

        /**
         * The symbols page's digits on long-press in the first row of letters (editing/R8): after the first accent, or
         * before it, as [first] says. A key past the last digit gets none; unchanged without a symbols page.
         */
        internal fun withHeldDigits(letters: Layout, first: LongPressFirst): Layout {
            val digits = digitsRow(letters) ?: return letters
            val at = if (first == LongPressFirst.NUMBERS) 0 else 1
            val top =
                letters.rows.first().mapIndexed { i, key ->
                    val digit = digits.getOrNull(i)?.output
                    if (digit == null || key.type != Key.Type.CHARACTER) return@mapIndexed key
                    key.copy(longPress = key.longPress.take(at) + digit + key.longPress.drop(at))
                }
            return letters.copy(rows = listOf(top) + letters.rows.drop(1))
        }

        /**
         * The number pad with `-` only when [signed] and `,` `.` only with [separators] (field-layouts/R2); their slots stay empty.
         * Separators show whatever the decimal flag says: many amount fields parse the text themselves, and the platform's
         * number filter drops what its field rejects.
         */
        internal fun numberPad(pad: Layout, signed: Boolean, separators: Boolean): Layout {
            fun allowed(key: Key) = key.type != Key.Type.CHARACTER || when (key.output) {
                MINUS -> signed
                POINT, COMMA -> separators
                else -> true
            }
            val spacer = Key(Key.Type.SPACER, "", "", "", 1f, emptyList(), null)
            return pad.copy(rows = pad.rows.map { row -> row.map { if (allowed(it)) it else spacer.copy(width = it.width) } })
        }
    }
}
