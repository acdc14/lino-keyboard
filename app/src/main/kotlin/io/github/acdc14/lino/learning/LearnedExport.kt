package io.github.acdc14.lino.learning

import java.io.OutputStream

/** The export file (learning/R5): one word per line, UTF-8, nothing else. */
object LearnedExport {
    const val MIME = "text/plain"
    const val FILE_NAME = "lino-learned-words.txt"

    fun write(words: List<String>, out: OutputStream) {
        out.bufferedWriter(Charsets.UTF_8).use { writer -> words.forEach { writer.write(it + "\n") } }
    }
}
