package io.github.acdc14.lino.glide

/** A finger's path over the keys (glide/R1): touch points in px with their time. It is typed text: memory only, never logged. */
class Stroke {
    private var xs = FloatArray(START)
    private var ys = FloatArray(START)
    private var times = LongArray(START)

    var size = 0
        private set

    fun add(x: Float, y: Float, timeMs: Long) {
        if (size == xs.size) {
            xs = xs.copyOf(size * 2)
            ys = ys.copyOf(size * 2)
            times = times.copyOf(size * 2)
        }
        xs[size] = x
        ys[size] = y
        times[size++] = timeMs
    }

    fun x(i: Int): Float = xs[i]

    fun y(i: Int): Float = ys[i]

    fun time(i: Int): Long = times[i]

    /** Its points are erased, not only left out. */
    fun clear() {
        xs.fill(0f, 0, size)
        ys.fill(0f, 0, size)
        times.fill(0L, 0, size)
        size = 0
    }

    /** What this stroke holds now, safe to read while the finger's next one is written here. */
    fun copy(): Stroke = Stroke().also { copy ->
        copy.xs = xs.copyOf()
        copy.ys = ys.copyOf()
        copy.times = times.copyOf()
        copy.size = size
    }

    private companion object {
        const val START = 128
    }
}
