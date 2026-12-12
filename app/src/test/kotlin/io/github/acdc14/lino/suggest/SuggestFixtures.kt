package io.github.acdc14.lino.suggest

import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.ime.ImeHarness
import java.util.concurrent.Executor

/** A small Spanish dictionary, loaded and looked up synchronously; results arrive on the next [ImeHarness.idle]. */
object SuggestFixtures {
    private val es =
        DictionaryBuilder.build(
            "es",
            listOf(
                Entry("canción", 155, false),
                Entry("canciones", 151, false),
                Entry("canciller", 110, false),
                Entry("casa", 180, false),
                Entry("hola", 170, false),
                Entry("holanda", 60, false)
            ),
            Dictionary.BUDGET_BYTES
        )

    fun harness(info: EditorInfo = ImeHarness.textField()) = ImeHarness(info, languages = listOf("es")) {
        suggestionLoader = Executor(Runnable::run)
        dictionarySource = { if (it == "es") es else null }
    }
}
