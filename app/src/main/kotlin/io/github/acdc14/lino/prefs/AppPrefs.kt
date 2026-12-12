package io.github.acdc14.lino.prefs

import android.content.Context
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The app's one prefs store per file: the keyboard and the settings run in the same process and
 * share it, so a change in settings is seen at the next keyboard show and no copy overwrites
 * another's keys (settings/R4).
 */
object AppPrefs {
    const val FILE = "prefs.json"

    /** Where writes run: one thread for the whole process, so writes stay in order. Tests write in place. */
    @Volatile
    var writer: Executor = Executors.newSingleThreadExecutor()

    private val stores = HashMap<String, PrefsStore>()

    fun of(context: Context): PrefsStore {
        val file = File(context.filesDir, FILE)
        return synchronized(stores) { stores.getOrPut(file.path) { PrefsStore(file, { writer.execute(it) }) } }
    }
}
