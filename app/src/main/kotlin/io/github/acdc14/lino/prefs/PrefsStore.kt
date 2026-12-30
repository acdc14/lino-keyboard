package io.github.acdc14.lino.prefs

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executor
import org.json.JSONException
import org.json.JSONObject

/**
 * Small local preferences (languages/R4), one JSON file: `{"version": 2, "values": {"key": "value"}}`.
 * Read once, synchronously, when created; each change is written on [writer], whole, to the file and
 * then to `<name>.bak`, so a value that was cleared or turned off stays in neither. A file that fails
 * validation is replaced by its `.bak`, else by defaults. Callers validate the values they read.
 */
class PrefsStore internal constructor(
    private val file: File,
    private val writer: Executor,
    private val disk: Disk,
    private val log: (String) -> Unit
) {
    constructor(file: File, writer: Executor, log: (String) -> Unit = { Log.w(TAG, it) }) : this(file, writer, Disk, log)

    /** The steps of a write that survives a power cut: written, synced, and only then in the file's place. */
    internal interface Disk {
        fun write(file: File, text: String) = file.writeText(text)

        fun sync(file: File) = FileOutputStream(file, true).use { it.fd.sync() }

        fun replace(file: File, with: File) {
            Files.move(with.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }

        companion object : Disk
    }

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
        // Left by a write that never ended: it may hold values cleared since.
        writer.execute { temp.delete() }
        read(file)?.let { valid ->
            // A backup from before the last change, as earlier versions kept, or from a write cut in half.
            val text = encode(valid)
            writer.execute { attempt { if (read(backup)?.let(::encode) != text) save(backup, text) } }
            return valid
        }
        val restored = read(backup)
        if (file.exists()) log(if (restored != null) "prefs invalid, restored from backup" else "prefs and backup invalid, using defaults")
        return restored ?: HashMap()
    }

    /** The backup only after the file: whatever fails, one of the two is whole. */
    private fun write(text: String) = attempt {
        save(file, text)
        save(backup, text)
    }

    private fun save(target: File, text: String) {
        disk.write(temp, text)
        disk.sync(temp)
        disk.replace(target, temp)
    }

    private inline fun attempt(write: () -> Unit) {
        try {
            write()
        } catch (e: IOException) {
            log("prefs not saved: ${e.javaClass.simpleName}")
            temp.delete()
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
            JSONObject().put(KEY_VERSION, VERSION).put(KEY_VALUES, JSONObject(values.toSortedMap() as Map<*, *>)).toString()
    }
}
