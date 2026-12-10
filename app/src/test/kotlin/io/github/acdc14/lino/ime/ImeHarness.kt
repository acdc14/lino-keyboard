package io.github.acdc14.lino.ime

import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import org.robolectric.Robolectric

/** The service with its keyboard laid out at 360 dp and a fake text field. */
class ImeHarness(info: EditorInfo? = textField()) {
    val service: LinoInputMethodService = Robolectric.buildService(LinoInputMethodService::class.java).create().get()
    val view = service.onCreateInputView() as KeyboardView
    private val typed = StringBuilder()
    val text: String get() = typed.toString()

    init {
        service.connection = {
            object : InputConnectionWrapper(null, false) {
                override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                    typed.append(text)
                    return true
                }
            }
        }
        service.onStartInputView(info, false)
        layOut(view)
    }

    fun tap(output: String) = output.forEach { c ->
        val (x, y) = center(c.toString())
        touch(MotionEvent.ACTION_DOWN, 0, x, y)
        touch(MotionEvent.ACTION_UP, 0, x, y)
    }

    fun type(text: String) = text.forEach { tap(it.toString()) }

    fun center(output: String): Pair<Float, Float> {
        val key = view.frame!!.keys.first { it.key.output == output }
        return key.plate.centerX() to key.plate.centerY()
    }

    fun index(output: String) = view.frame!!.keys.indexOfFirst { it.key.output == output }

    /** One pointer event; [x], [y] are the acting pointer's, the others stay where they went down. */
    fun touch(action: Int, pointer: Int, x: Float, y: Float) {
        down[pointer] = x to y
        val ids = down.keys.sorted()
        val props = ids.map { id -> MotionEvent.PointerProperties().apply { this.id = id } }.toTypedArray()
        val coords = ids.map { id ->
            MotionEvent.PointerCoords().apply {
                this.x = down.getValue(id).first
                this.y = down.getValue(id).second
            }
        }.toTypedArray()
        val masked =
            when {
                ids.size > 1 && action == MotionEvent.ACTION_DOWN -> MotionEvent.ACTION_POINTER_DOWN
                ids.size > 1 && action == MotionEvent.ACTION_UP -> MotionEvent.ACTION_POINTER_UP
                else -> action
            }
        val full = masked or (ids.indexOf(pointer) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, full, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) down.remove(pointer)
    }

    private val down = HashMap<Int, Pair<Float, Float>>()

    companion object {
        const val WIDTH_DP = 360

        fun textField() = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }

        fun layOut(view: View) {
            val width = (WIDTH_DP * view.resources.displayMetrics.density).toInt()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
    }
}
