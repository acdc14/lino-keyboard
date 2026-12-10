package io.github.acdc14.lino.theme

import android.content.res.AssetManager
import android.util.Log
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** Where palette files come from: `assets/palettes/` in the app, a folder in tests. */
interface PaletteSource {
    /** File names, sorted. */
    fun list(): List<String>

    /** Null if the file can't be read. */
    fun read(name: String): String?
}

class AssetPaletteSource(private val assets: AssetManager) : PaletteSource {
    override fun list(): List<String> = try {
        assets.list(DIR).orEmpty().filter { it.endsWith(EXTENSION) }.sorted()
    } catch (e: IOException) {
        Log.w(TAG, "palette folder unreadable", e)
        emptyList()
    }

    override fun read(name: String): String? = try {
        assets.open("$DIR/$name").bufferedReader().use { it.readText() }
    } catch (e: IOException) {
        Log.w(TAG, "palette file unreadable: $name", e)
        null
    }

    private companion object {
        const val DIR = "palettes"
        const val EXTENSION = ".json"
    }
}

/**
 * Loads every palette file once. Invalid files are skipped and reported to [log]; a missing
 * or invalid Lino file is a packaging error and fails fast.
 */
class PaletteRepository(private val source: PaletteSource, private val log: (String) -> Unit = { Log.w(TAG, it) }) : PaletteCatalog {
    override val all: List<Palette> by lazy { load() }

    private fun load(): List<Palette> {
        val docs = source.list().map { name -> name to source.read(name)?.let(::parse) }
        val results = PaletteValidator.validateAll(docs)
        results.filterIsInstance<PaletteResult.Invalid>().forEach { log("palette skipped: ${it.source}: ${it.error}") }
        val palettes = results.filterIsInstance<PaletteResult.Valid>().map { it.palette }
        check(palettes.any { it.id == Palette.LINO_ID }) { "lino palette missing or invalid" }
        return palettes
    }

    private fun parse(text: String): PaletteDocument? = try {
        val json = JSONObject(text)
        PaletteDocument(
            id = json.opt(ID) as? String,
            nameKey = json.opt(NAME) as? String,
            light = (json.opt(LIGHT) as? JSONObject)?.toStringMap(),
            dark = (json.opt(DARK) as? JSONObject)?.toStringMap()
        )
    } catch (_: JSONException) {
        null
    }

    private fun JSONObject.toStringMap(): Map<String, String> =
        keys().asSequence().mapNotNull { key -> (opt(key) as? String)?.let { key to it } }.toMap()

    private companion object {
        const val ID = "id"
        const val NAME = "name"
        const val LIGHT = "light"
        const val DARK = "dark"
    }
}

private const val TAG = "LinoTheme"
