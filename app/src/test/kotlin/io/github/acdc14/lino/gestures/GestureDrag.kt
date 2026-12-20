package io.github.acdc14.lino.gestures

import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.theme.GestureStep

/** One gesture step in px at the harness's density. */
val ImeHarness.step: Float get() = GestureStep.DP * view.resources.displayMetrics.density

/** Finger travel in px for [n] steps and a half: past the touch slop, where steps start counting. */
fun ImeHarness.steps(n: Int): Float = ViewConfiguration.get(view.context).scaledTouchSlop + step * (n + 0.5f)

/** The same for [n] words of the delete gesture. */
fun ImeHarness.words(n: Int): Float = past(GestureStep.WORD * (n + 0.5f))

/** Finger travel in px for [dp] past the touch slop. */
fun ImeHarness.past(dp: Float): Float = ViewConfiguration.get(view.context).scaledTouchSlop + dp * view.resources.displayMetrics.density

/** Presses the first key of [type], moves through the horizontal offsets [path] (px from its center) and lifts unless [lift] is false. */
fun ImeHarness.drag(type: Key.Type, vararg path: Float, lift: Boolean = true) {
    val key = view.frame!!.keys[index(type)].plate
    val x = key.centerX()
    val y = key.centerY()
    touch(MotionEvent.ACTION_DOWN, 0, x, y)
    for (dx in path) touch(MotionEvent.ACTION_MOVE, 0, x + dx, y)
    if (lift) touch(MotionEvent.ACTION_UP, 0, x + (path.lastOrNull() ?: 0f), y)
}

/**
 * Sets the field to [text] with the cursor at [cursor], or a selection up to [end], and tells the keyboard, as the
 * editor would: after the reports of the edits before it.
 */
fun ImeHarness.field(text: String, cursor: Int = text.length, end: Int = cursor) {
    deliver()
    input.set(text, cursor, end)
    selectionChanged(cursor, end)
}
