package io.github.acdc14.lino.layout

import android.util.Log
import java.util.IdentityHashMap
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Which currency each region uses (editing/R5), from `assets/currency.json` (docs/layouts.md):
 * [symbols] in their display order, the [fallback] for regions not listed, and the TalkBack string key of each symbol.
 */
data class CurrencyTable(
    val symbols: List<String>,
    val fallback: String,
    val regions: Map<String, String>,
    val names: Map<String, String>
) {
    /** The main currency of [region] (an ISO 3166 country code); [fallback] when unknown, empty or malformed. */
    fun main(region: String?): String {
        val code = region?.uppercase(Locale.ROOT)?.takeIf { REGION.matches(it) } ?: return fallback
        return regions[code] ?: fallback
    }

    /** The other currencies in display order, [main] left out. */
    fun others(main: String): List<String> = symbols.filter { it != main }

    companion object {
        private val REGION = Regex("[A-Z]{2}")

        /** Used when the bundled table is missing or invalid: the dollar everywhere. */
        val DEFAULT =
            CurrencyTable(
                symbols = listOf("$", "€", "£", "¥"),
                fallback = "$",
                regions = emptyMap(),
                names = mapOf("$" to "CURRENCY_DOLLAR", "€" to "CURRENCY_EURO", "£" to "CURRENCY_POUND", "¥" to "CURRENCY_YEN")
            )

        /** Parses and validates the table; null when anything is off (allowlist: known version, listed symbols only). */
        fun parse(text: String): CurrencyTable? = try {
            parse(JSONObject(text))
        } catch (_: JSONException) {
            null
        }

        private fun parse(json: JSONObject): CurrencyTable? {
            if (json.opt(VERSION) != 1) return null
            val list = json.opt(CURRENCIES) as? JSONArray ?: return null
            val names = LinkedHashMap<String, String>()
            for (i in 0 until list.length()) {
                val item = list.opt(i) as? JSONObject ?: return null
                val symbol = (item.opt(SYMBOL) as? String)?.takeIf { it.isNotEmpty() } ?: return null
                val name = (item.opt(NAME) as? String)?.takeIf { it.isNotBlank() } ?: return null
                if (names.put(symbol, name) != null) return null
            }
            // The page 2 row has one key per currency that isn't the main one (editing/R5).
            if (names.size != SLOTS + 1) return null
            val fallback = (json.opt(DEFAULT_KEY) as? String)?.takeIf { it in names } ?: return null
            val regionsJson = json.opt(REGIONS) as? JSONObject ?: return null
            val regions = HashMap<String, String>()
            for (code in regionsJson.keys()) {
                val symbol = (regionsJson.opt(code) as? String)?.takeIf { it in names } ?: return null
                if (!REGION.matches(code)) return null
                regions[code] = symbol
            }
            return CurrencyTable(names.keys.toList(), fallback, regions, names)
        }

        private const val VERSION = "version"
        private const val DEFAULT_KEY = "default"
        private const val CURRENCIES = "currencies"
        private const val SYMBOL = "symbol"
        private const val NAME = "name"
        private const val REGIONS = "regions"

        /** Currency keys beyond the main one (Key.slot 1–3). */
        const val SLOTS = 3
    }
}

/**
 * Turns a layout's currency keys into characters for the device region (editing/R5): slot 0 shows the
 * main currency with the others on long-press, slots 1–3 the others in order. Each result is kept per
 * layout instance and main currency, so a show with the same region reuses the same layout.
 */
class Currencies(private val read: () -> String?, private val log: (String) -> Unit = { Log.w(TAG, it) }) {
    val table: CurrencyTable by lazy {
        val text = read() ?: return@lazy CurrencyTable.DEFAULT.also { log("currency table unreadable: dollar used") }
        CurrencyTable.parse(text) ?: CurrencyTable.DEFAULT.also { log("currency table invalid: dollar used") }
    }

    private val cache = IdentityHashMap<Layout, Pair<String, Layout>>()

    fun resolve(layout: Layout, region: String?): Layout {
        val main = table.main(region)
        cache[layout]?.let { (cachedMain, resolved) -> if (cachedMain == main) return resolved }
        val resolved = if (has(layout)) apply(layout, main) else layout
        cache[layout] = main to resolved
        return resolved
    }

    private fun has(layout: Layout) = layout.layers.values.any { page -> page.any { row -> row.any { it.type == Key.Type.CURRENCY } } }

    private fun apply(layout: Layout, main: String): Layout {
        val others = table.others(main)
        fun key(key: Key): Key {
            if (key.type != Key.Type.CURRENCY) return key
            val symbol = if (key.slot == 0) main else others.getOrNull(key.slot - 1) ?: main
            return key.copy(
                type = Key.Type.CHARACTER,
                label = symbol,
                output = symbol,
                shiftedOutput = symbol,
                longPress = if (key.slot == 0) others else key.longPress,
                a11yKey = table.names[symbol]
            )
        }
        return layout.copy(layers = layout.layers.mapValues { (_, rows) -> rows.map { row -> row.map(::key) } })
    }

    private companion object {
        const val TAG = "LinoLayout"
    }
}
