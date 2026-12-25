package io.github.acdc14.lino.suggest

import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import java.util.concurrent.Executor

/** Small Spanish and English dictionaries, loaded and looked up synchronously; results arrive on the next [ImeHarness.idle]. */
object SuggestFixtures {
    private val es =
        DictionaryBuilder.build(
            "es",
            listOf(
                Entry("canción", 155, false),
                Entry("canciones", 151, false),
                Entry("canciller", 110, false),
                Entry("casa", 180, false),
                Entry("gato", 150, false),
                Entry("hola", 170, false),
                Entry("holanda", 60, false),
                Entry("zurubio", 90, true)
            ),
            Dictionary.BUDGET_BYTES
        )

    private val en =
        DictionaryBuilder.build(
            "en",
            listOf(
                Entry("the", 222, false),
                Entry("ten", 145, false),
                Entry("tea", 121, false),
                Entry("then", 169, false),
                Entry("beautiful", 129, false),
                Entry("linux", 120, false)
            ),
            Dictionary.BUDGET_BYTES
        )

    private val dictionaries = mapOf("es" to es, "en" to en)

    /** [language]'s fixture dictionary, loaded. */
    fun dictionary(language: String): Dictionary =
        (Dictionary.read(dictionaries[language], language) as Dictionary.Result.Loaded).dictionary

    /** Taps strip slot [i] through the frame, so the touch must reach the strip under the keyboard's popup band. */
    fun ImeHarness.tapStripSlot(i: Int) {
        val slot = frame.strip.slot(i)
        tapIn(frame, frame.strip.left + slot.centerX(), frame.strip.top + slot.centerY())
    }

    /** Long-presses strip slot [i]: held past the long-press delay. */
    fun ImeHarness.holdStripSlot(i: Int) {
        val slot = frame.strip.slot(i)
        holdIn(frame, frame.strip.left + slot.centerX(), frame.strip.top + slot.centerY(), LongPressDelay.LONG.ms + HOLD_MARGIN_MS)
    }

    private const val HOLD_MARGIN_MS = 50L

    /** A harness typing in [language]; [configure] runs before the first show. */
    fun harness(info: EditorInfo = ImeHarness.textField(), language: String = "es", configure: LinoInputMethodService.() -> Unit = {}) =
        ImeHarness(info, languages = listOf(language)) {
            suggestionLoader = Executor(Runnable::run)
            dictionarySource = { dictionaries[it] }
            configure()
        }
}
