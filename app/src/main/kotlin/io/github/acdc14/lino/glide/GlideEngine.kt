package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import java.util.concurrent.Executor

/**
 * Recognizes strokes on [background] and hands the words over through [deliver] (the main thread):
 * touch and drawing never wait for it (glide/R2). Called on the main thread. Strokes and words are never logged.
 */
class GlideEngine(
    /** The words to look among, asked when the stroke ends; null while there is no dictionary. */
    private val words: () -> GlideWords?,
    /** One thread: the recognizer's work arrays are shared by every stroke. */
    private val background: Executor,
    private val deliver: Executor,
    private val create: (Dictionary, GlideKeys) -> GlideRecognizer = ::PathRecognizer
) {
    private class Ready(val dictionary: Dictionary, val keys: GlideKeys, val recognizer: GlideRecognizer)

    @Volatile
    private var latest = 0L

    /** The keys last prepared: a placing already replaced isn't worth the work. */
    @Volatile
    private var wanted: GlideKeys? = null

    /** Background thread only. */
    private var ready: Ready? = null

    /** Gets [keys] and the current dictionary ready, so that the first stroke doesn't pay for it. */
    fun prepare(keys: GlideKeys) {
        wanted = keys
        background.execute { if (wanted === keys) words()?.let { recognizer(it.dictionary, keys) } }
    }

    /** Looks for the words [stroke] draws over [keys]; [callback] gets them, unless a newer stroke or [cancel] came first. */
    fun recognize(stroke: Stroke, keys: GlideKeys, callback: (List<String>) -> Unit) {
        val id = ++latest
        val drawn = stroke.copy()
        val now = words()
        background.execute {
            if (id != latest) {
                // Not looked for, but erased all the same.
                drawn.clear()
                return@execute
            }
            val found = now?.let { recognizer(it.dictionary, keys).recognize(drawn, it.learned, it.offensive) }.orEmpty()
            drawn.clear()
            deliver.execute { if (id == latest) callback(found) }
        }
    }

    /** Drops the result still on its way: a key was pressed or the field changed (glide/R2). */
    fun cancel() {
        latest++
    }

    /** Lets go of the dictionary, when its language stops being the active one. */
    fun release() {
        cancel()
        wanted = null
        background.execute { ready = null }
    }

    private fun recognizer(dictionary: Dictionary, keys: GlideKeys): GlideRecognizer {
        ready?.let { if (it.dictionary === dictionary && it.keys == keys) return it.recognizer }
        return create(dictionary, keys).also { ready = Ready(dictionary, keys, it) }
    }
}
