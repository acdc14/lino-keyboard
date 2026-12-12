package io.github.acdc14.lino.layout

import android.content.res.AssetManager
import android.util.Log
import java.io.IOException
import java.util.Locale

/** Where layout files come from: `assets/layouts/` in the app, a folder in tests. */
interface LayoutSource {
    /** File names (`<language>.json`), sorted. */
    fun list(): List<String>

    /** Null if the file can't be read. */
    fun read(name: String): String?
}

/** Files in the assets folder [dir]: `layouts` (languages) or `pads` (field pads). */
class AssetLayoutSource(private val assets: AssetManager, private val dir: String = DIR) : LayoutSource {
    override fun list(): List<String> = try {
        assets.list(dir).orEmpty().filter { it.endsWith(EXTENSION) }.sorted()
    } catch (e: IOException) {
        Log.w(TAG, "layout folder unreadable", e)
        emptyList()
    }

    override fun read(name: String): String? = try {
        assets.open("$dir/$name").bufferedReader().use { it.readText() }
    } catch (e: IOException) {
        Log.w(TAG, "layout file unreadable: $name", e)
        null
    }

    private companion object {
        const val DIR = "layouts"
    }
}

/**
 * Parses each layout file at most once and keeps the result. An invalid file is skipped and
 * reported to [log] (en is used instead); a missing or invalid en file is a packaging error.
 */
class LayoutRepository(private val source: LayoutSource, private val log: (String) -> Unit = { Log.w(TAG, it) }) {
    val languages: List<String> by lazy { source.list().map { it.removeSuffix(EXTENSION) } }

    private val cache = HashMap<String, Layout?>()

    val fallback: Layout by lazy { checkNotNull(find(FALLBACK)) { "en layout missing or invalid" } }

    fun find(language: String): Layout? {
        if (language !in languages) return null
        // An invalid file is cached as null too: parsed and reported once.
        if (language !in cache) cache[language] = load(language)
        return cache[language]
    }

    /** The layout for [locale]'s language, or en. */
    fun forLocale(locale: Locale): Layout = find(locale.language) ?: fallback

    private fun load(language: String): Layout? {
        val name = language + EXTENSION
        val text = source.read(name) ?: return null.also { log("layout skipped: $name: unreadable") }
        return when (val result = LayoutParser.parse(language, text)) {
            is LayoutResult.Valid -> result.layout
            is LayoutResult.Invalid -> null.also { log("layout skipped: $name: ${result.error}") }
        }
    }

    private companion object {
        const val FALLBACK = "en"
    }
}

private const val TAG = "LinoLayout"
private const val EXTENSION = ".json"
