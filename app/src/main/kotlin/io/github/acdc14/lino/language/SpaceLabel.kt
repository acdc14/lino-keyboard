package io.github.acdc14.lino.language

/** The language name drawn on the space bar (languages/R2). */
object SpaceLabel {
    private const val ELLIPSIS = "…"

    /**
     * [name] if it fits [maxWidth], else [shortName] if it fits, else [shortName] (or [name])
     * cut with an ellipsis; empty when not even the ellipsis fits. [measure] gives a text's width.
     */
    fun fit(name: String, shortName: String?, maxWidth: Float, measure: (String) -> Float): String {
        if (measure(name) <= maxWidth) return name
        if (shortName != null && measure(shortName) <= maxWidth) return shortName
        val base = shortName ?: name
        for (end in base.length - 1 downTo 0) {
            val cut = base.substring(0, end).trimEnd() + ELLIPSIS
            if (measure(cut) <= maxWidth) return cut
        }
        return ""
    }
}
