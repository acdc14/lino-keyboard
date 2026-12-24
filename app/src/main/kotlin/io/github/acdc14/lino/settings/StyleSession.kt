package io.github.acdc14.lino.settings

/**
 * The style not saved yet, while the style screen is in front (settings/R12). Memory only: never
 * written to the store, the saved instance state or a log. The screen and the keyboard run in the
 * same process, on its main thread.
 */
object StyleSession {
    /** The temporary style, or null while the style screen isn't in front. */
    var shown: Style? = null
        private set

    private val listeners = LinkedHashSet<() -> Unit>()

    /** The screen came to the front with [style], changed it, or left ([style] null). */
    fun publish(style: Style?) {
        if (style == shown) return
        shown = style
        listeners.toList().forEach { it() }
    }

    fun listen(listener: () -> Unit) {
        listeners += listener
    }

    fun stopListening(listener: () -> Unit) {
        listeners -= listener
    }

    /** How many listen now; a keyboard listens only while it shows the test field. */
    internal val listening: Int get() = listeners.size

    /** What the style screen's test field says of itself; only a hint, the caller's uid decides (settings/R12). */
    const val FIELD_MARKER = "io.github.acdc14.lino.styleTestField"
}
