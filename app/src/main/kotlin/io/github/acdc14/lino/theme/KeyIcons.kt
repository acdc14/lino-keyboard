package io.github.acdc14.lino.theme

import android.content.Context
import android.graphics.drawable.Drawable
import java.util.EnumMap

/**
 * A view's keyboard icons (theme/R11): inflated once, tinted only when the theme changes, so
 * drawing allocates nothing (typing/R12). Each icon has its own mutable copy: the same drawable
 * can take two tints (the search Enter icon and the panel search button).
 */
class KeyIcons(context: Context) {
    private val drawables: Map<Icon, Drawable> =
        Icon.entries.associateWithTo(EnumMap(Icon::class.java)) { icon ->
            checkNotNull(context.getDrawable(icon.res)) { "missing icon ${icon.name}" }.mutate()
        }

    /** `onAccent` copies of the shortcut icons, for the selected long-press item (editing/R6). */
    private val selected: Map<Icon, Drawable> =
        Icons.SHORTCUTS.associateWithTo(EnumMap(Icon::class.java)) { icon ->
            checkNotNull(context.getDrawable(icon.res)) { "missing icon ${icon.name}" }.mutate()
        }

    private var tinted: LinoTheme? = null

    /** Times the icons were tinted; tests check a theme shown twice isn't tinted again. */
    internal var tints = 0
        private set

    operator fun get(icon: Icon): Drawable = drawables.getValue(icon)

    /** [icon] tinted `onAccent`; shortcut icons only. */
    fun onAccent(icon: Icon): Drawable = selected.getValue(icon)

    fun tint(theme: LinoTheme) {
        if (theme == tinted) return
        tinted = theme
        tints++
        val text = theme.colors[ColorRole.TEXT]
        val onAccent = theme.colors[ColorRole.ON_ACCENT]
        drawables.forEach { (icon, d) -> d.setTint(if (icon in Icons.ON_ACCENT) onAccent else text) }
        selected.values.forEach { it.setTint(onAccent) }
    }
}
