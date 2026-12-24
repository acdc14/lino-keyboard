package io.github.acdc14.lino.prefs

import android.util.Log
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executor
import org.json.JSONException
import org.json.JSONObject

/**
 * Small local preferences (languages/R4), one JSON file: `{"version": 2, "values": {"key": "value"}}`.
 * Read once, synchronously, when created; each change is written on [writer] with temp + rename,
 * and the last good file is kept as `<name>.bak`. A file that fails validation is replaced by its
 * `.bak`, else by defaults. Callers validate the values they read.
 */
class PrefsStore(private val file: File, private val writer: Executor, private val log: (String) -> Unit = { Log.w(TAG, it) }) {
    private val backup = File(file.path + BAK)
    private val temp = File(file.path + TMP)
    private val values: MutableMap<String, String> = load()
    private val listeners = ArrayList<Pair<String, (String) -> Unit>>()

    fun string(key: String): String? = values[key]

    fun putString(key: String, value: String) {
        if (values[key] == value) return
        values[key] = value
        val text = encode(values)
        writer.execute { write(text) }
        listeners.toList().forEach { (changed, listener) -> if (changed == key) listener(value) }
    }

    /** Calls [listener] with each new value of [key], on the thread that sets it, until [stopListening]. */
    fun listen(key: String, listener: (String) -> Unit) {
        listeners += key to listener
    }

    fun stopListening(listener: (String) -> Unit) {
        listeners.removeAll { it.second === listener }
    }

    private fun load(): MutableMap<String, String> {
        read(file)?.let { return it }
        val restored = read(backup)
        if (file.exists()) log(if (restored != null) "prefs invalid, restored from backup" else "prefs and backup invalid, using defaults")
        return restored ?: HashMap()
    }

    private fun write(text: String) {
        try {
            temp.writeText(text)
            // Only a valid file becomes the backup: a corrupt one never replaces the last good state.
            if (read(file) != null) Files.move(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            log("prefs not saved: ${e.javaClass.simpleName}")
        }
    }

    companion object {
        const val VERSION = 2

        /** The learning mode (learning/R1): `off`, `manual` or `automatic`. Version 1 had the switch [KEY_LEARN_WORDS]. */
        const val KEY_LEARNING = "learning"
        private const val KEY_LEARN_WORDS = "learn_words"
        private const val TAG = "LinoPrefs"
        private const val BAK = ".bak"
        private const val TMP = ".tmp"
        private const val KEY_VERSION = "version"
        private const val KEY_VALUES = "values"

        /** Migrations from each older version to the next; null rejects the file. */
        private val MIGRATIONS =
            mapOf<Int, (JSONObject) -> JSONObject?>(
                // Only an explicit "true" opts in: nobody is opted in by the update (learning/R1).
                1 to { json ->
                    (json.opt(KEY_VALUES) as? JSONObject)?.let {
                        learningMode(it)
                        json
                    }
                }
            )

        private fun learningMode(values: JSONObject) {
            val on = values.opt(KEY_LEARN_WORDS) == "true"
            values.remove(KEY_LEARN_WORDS)
            values.put(KEY_LEARNING, if (on) "automatic" else "off")
        }

        /** The values in [file], or null when it is missing or fails validation. */
        internal fun read(file: File): MutableMap<String, String>? {
            val text =
                try {
                    if (!file.isFile) return null
                    file.readText()
                } catch (_: IOException) {
                    return null
                }
            return decode(text)
        }

        internal fun decode(text: String): MutableMap<String, String>? = try {
            var json = JSONObject(text)
            var version = json.opt(KEY_VERSION) as? Int ?: return null
            if (version < 1 || version > VERSION) return null
            while (version < VERSION) {
                json = MIGRATIONS[version]?.invoke(json) ?: return null
                version++
            }
            val obj = json.opt(KEY_VALUES) as? JSONObject ?: return null
            val out = HashMap<String, String>()
            for (key in obj.keys()) out[key] = obj.opt(key) as? String ?: return null
            out
        } catch (_: JSONException) {
            null
        }

        private fun encode(values: Map<String, String>): String =
            JSONObject().put(KEY_VERSION, VERSION).put(KEY_VALUES, JSONObject(values as Map<*, *>)).toString()
    }
}
