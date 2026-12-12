package io.github.acdc14.lino.ime

import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.Intensity

/** Where key feedback goes; tests record it instead. */
interface FeedbackOutput {
    /** [intensity] null: the system's key feedback; else a forced vibration of that strength. */
    fun vibrate(intensity: Intensity?)

    /** [forced]: plays even while the system's touch sounds are off. */
    fun click(type: Key.Type, forced: Boolean)
}

/**
 * Key feedback (typing/R9, settings/R4): follows the system's touch feedback and touch sounds
 * unless the settings force it on or off. Everything is decided when the keyboard is shown, never on touch.
 */
class Feedback(var output: FeedbackOutput) {
    var haptics = false
    var sounds = false

    /** Set while vibration is forced on. */
    var intensity: Intensity? = null
    var forcedSound = false

    fun press(key: Key) {
        if (haptics) output.vibrate(intensity)
        if (sounds) output.click(key.type, forcedSound)
    }
}
