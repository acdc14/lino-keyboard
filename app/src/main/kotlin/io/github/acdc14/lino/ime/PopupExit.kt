package io.github.acdc14.lino.ime

import android.graphics.RectF
import io.github.acdc14.lino.theme.FadeOut

/** The one popup that is leaving, as it was on lift (theme/R7): a key's, or the long-press one. Starting it creates nothing. */
internal class PopupExit(var longPress: LongPressPopup) {
    private val fade = FadeOut()
    val plate = RectF()
    val hit = RectF()

    /** What the key's popup shows; null when the one leaving is [longPress]. */
    var label: String? = null
        private set

    val running: Boolean get() = fade.running

    fun key(plate: RectF, hit: RectF, label: String, ms: Long) {
        end()
        this.plate.set(plate)
        this.hit.set(hit)
        this.label = label
        fade.start(ms)
    }

    /** [popup] leaves; returns the closed one that takes its place for the next hold. */
    fun longPress(popup: LongPressPopup, ms: Long): LongPressPopup {
        end()
        val free = longPress
        longPress = popup
        fade.start(ms)
        return free
    }

    /** Nothing of the popup is drawn or kept any more. */
    fun end() {
        fade.end()
        label = null
        longPress.close()
    }

    /** How opaque it is in the frame drawn at [now], 0 to 255; at 0 nothing is left of it. */
    fun alpha(now: Long): Int = fade.alpha(now).also { if (it == 0) end() }
}
