package io.github.acdc14.lino.layout

import android.util.Log
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.field.LayoutKind

/**
 * The layout a field shows (field-layouts/R2–R5): the active language's letters, with `@` or `/`
 * in place of the bottom row's comma for email and URL, or a pad from `assets/pads/`. Letters get
 * the number row on top when it is on (settings/R4). Each result is built once and kept.
 * A missing or invalid pad is a packaging error: logged, letters shown.
 */
class FieldLayouts(private val pads: LayoutSource, private val log: (String) -> Unit = { Log.w(TAG, it) }) {
    private val padCache = HashMap<String, Layout?>()
    private val cache = HashMap<Variant, Layout>()

    /** Letters layouts are one instance per language (LayoutRepository), so the language names them. */
    private data class Variant(val language: String, val kind: LayoutKind, val signed: Boolean, val numberRow: Boolean)

    fun select(policy: FieldPolicy, letters: Layout, numberRow: Boolean = false): Layout {
        val plain = policy.kind == LayoutKind.TEXT || policy.kind == LayoutKind.PASSWORD
        if (plain && !numberRow) return letters
        val variant = Variant(letters.language, policy.kind, policy.signed, numberRow)
        return cache.getOrPut(variant) { build(variant, letters) }
    }

    private fun build(v: Variant, letters: Layout): Layout = when (v.kind) {
        LayoutKind.TEXT, LayoutKind.PASSWORD -> withNumberRow(letters, v.numberRow)
        LayoutKind.EMAIL -> withNumberRow(withBottomKey(letters, EMAIL_KEY), v.numberRow)
        LayoutKind.URL -> withNumberRow(withBottomKey(letters, URL_KEY), v.numberRow)
        LayoutKind.NUMBER -> pad(NUMBER)?.let { numberPad(it, v.signed, separators = true) } ?: letters
        LayoutKind.NUMERIC_PASSWORD -> pad(NUMBER)?.let { numberPad(it, signed = false, separators = false) } ?: letters
        LayoutKind.DATETIME -> pad(DATETIME) ?: letters
        LayoutKind.PHONE -> pad(PHONE) ?: letters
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

        /** The letters with the bottom row's comma replaced by [output] (field-layouts/R4); unchanged without one. */
        internal fun withBottomKey(letters: Layout, output: String): Layout {
            val bottom = letters.rows.last()
            val comma = bottom.indexOfFirst { it.type == Key.Type.CHARACTER && it.output == COMMA }
            if (comma < 0) return letters
            val key = bottom[comma].copy(
                label = output,
                output = output,
                shiftedOutput = output,
                longPress = emptyList(),
                a11yKey = null,
                shortcuts = emptyList()
            )
            return letters.copy(rows = letters.rows.dropLast(1) + listOf(bottom.toMutableList().also { it[comma] = key }))
        }

        /** The symbols page's digits row above the letters when [on] (settings/R4); unchanged without one. */
        internal fun withNumberRow(letters: Layout, on: Boolean): Layout {
            val digits = letters.layers[Layer.SYMBOLS]?.firstOrNull()
            if (!on || digits == null || digits.any { it.type != Key.Type.CHARACTER }) return letters
            return letters.copy(rows = listOf(digits) + letters.rows, numberRow = true)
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
