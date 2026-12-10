package io.github.acdc14.lino.ime

import io.github.acdc14.lino.layout.Key

/** Where key feedback goes; tests record it instead. */
interface FeedbackOutput {
    fun vibrate()

    fun click(type: Key.Type)
}

/**
 * Key feedback that follows the system (typing/R9): haptics with the system's touch feedback,
 * clicks with its touch sounds. The settings are read when the keyboard is shown, never on touch.
 */
class Feedback(var output: FeedbackOutput) {
    var haptics = false
    var sounds = false

    fun press(key: Key) {
        if (haptics) output.vibrate()
        if (sounds) output.click(key.type)
    }
}
