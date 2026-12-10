package io.github.acdc14.lino.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Weave

/**
 * The whole keyboard in one Canvas view (typing/R1). Geometry, paints and label sizes are
 * computed when the layout, size or theme change; drawing and touch only read them.
 */
class KeyboardView(context: Context) : View(context) {
    /** Called when a key commits. */
    var onKey: (Key) -> Unit = {}

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)
    private val bounds = RectF()
    private val labelPadding = Spacing.XS * density
    private val tracker = TouchTracker { index -> frame?.let { onKey(it.keys[index].key) } }
    private var paints: PaintSet? = null
    private var weave: Weave? = null
    private var labelSizes = FloatArray(0)
    private var bottomInset = 0

    var frame: KeyboardFrame? = null
        private set

    var keyboardLayout: Layout? = null
        set(value) {
            if (field == value) return
            field = value
            tracker.cancelAll()
            requestLayout()
            place()
        }

    var pitch: RowPitch = RowPitch.NORMAL
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            place()
        }

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.let { Weave(it, density) }
            fitLabels()
            invalidate()
        }

    init {
        isSoundEffectsEnabled = false
    }

    fun isKeyPressed(index: Int) = tracker.isPressed(index)

    // The IME window may not dispatch insets before the first measure: read them on attach too,
    // so the bottom row never starts under the navigation bar.
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        rootWindowInsets?.let(::updateBottomInset)
        requestApplyInsets()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        updateBottomInset(insets)
        return insets
    }

    private fun updateBottomInset(insets: WindowInsets) {
        val bottom =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
        if (bottom != bottomInset) {
            bottomInset = bottom
            requestLayout()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val rows = keyboardLayout?.rows?.size ?: 0
        val keyboard = Spacing.XS * density * 2 + pitch.pitchDp * density * rows
        setMeasuredDimension(width, keyboard.toInt() + bottomInset)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = place()

    private fun place() {
        val l = keyboardLayout
        frame = if (l != null && width > 0) KeyboardGeometry.place(l, width.toFloat(), density, pitch) else null
        fitLabels()
        invalidate()
    }

    /** Shrinks a label below the font-scale cap only when it wouldn't fit its plate. */
    private fun fitLabels() {
        val f = frame
        val p = paints
        if (f == null || p == null) return
        labelSizes = FloatArray(f.keys.size) { i ->
            val placed = f.keys[i]
            val paint = labelPaint(placed.key, p)
            if (placed.key.label.isEmpty()) return@FloatArray paint.textSize
            val width = paint.measureText(placed.key.label)
            val height = paint.descent() - paint.ascent()
            val fit = minOf(1f, (placed.plate.width() - labelPadding * 2) / width, (placed.plate.height() - labelPadding * 2) / height)
            paint.textSize * fit
        }
    }

    internal fun labelSize(index: Int) = labelSizes[index]

    /** Where [index]'s label is drawn, for tests; false until laid out and themed. */
    internal fun labelBounds(index: Int, out: RectF): Boolean {
        val f = frame ?: return false
        val p = paints ?: return false
        val placed = f.keys[index]
        val paint = labelPaint(placed.key, p)
        val base = paint.textSize
        paint.textSize = labelSizes[index]
        val w = paint.measureText(placed.key.label)
        val cy = placed.plate.centerY()
        val baseline = cy - (paint.ascent() + paint.descent()) / 2
        out.set(placed.plate.centerX() - w / 2, baseline + paint.ascent(), placed.plate.centerX() + w / 2, baseline + paint.descent())
        paint.textSize = base
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        val f = frame ?: return
        bounds.set(0f, 0f, width.toFloat(), height.toFloat())
        weave?.let { painter.background(canvas, bounds, it) }
        val keys = f.keys
        for (i in keys.indices) {
            val placed = keys[i]
            val key = placed.key
            painter.keyPlate(canvas, placed.plate, kind(key), tracker.isPressed(i), p)
            if (key.type == Key.Type.SHIFT) {
                painter.shift(canvas, placed.plate, ShiftState.OFF, p)
            } else if (key.label.isNotEmpty()) {
                val paint = labelPaint(key, p)
                val base = paint.textSize
                paint.textSize = labelSizes[i]
                painter.label(canvas, placed.plate, key.label, paint)
                paint.textSize = base
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility") // keys get virtual accessibility nodes in 004
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val f = frame ?: return false
        val changed =
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val i = event.actionIndex
                    tracker.down(event.getPointerId(i), f.keyAt(event.getX(i), event.getY(i)))
                }

                MotionEvent.ACTION_MOVE -> {
                    var any = false
                    for (i in 0 until event.pointerCount) {
                        any = tracker.move(event.getPointerId(i), f.keyAt(event.getX(i), event.getY(i))) || any
                    }
                    any
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> tracker.up(event.getPointerId(event.actionIndex))

                MotionEvent.ACTION_CANCEL -> tracker.cancelAll()

                else -> false
            }
        if (changed) invalidate()
        return true
    }

    private fun kind(key: Key) = when (key.type) {
        Key.Type.CHARACTER, Key.Type.SPACE -> KeyKind.CHARACTER
        Key.Type.SHIFT, Key.Type.DELETE -> KeyKind.FUNCTION
        Key.Type.ENTER -> KeyKind.ACTION
    }

    private fun labelPaint(key: Key, p: PaintSet): Paint = if (key.type == Key.Type.ENTER) p.onAccentLabel else p.keyLabel
}
