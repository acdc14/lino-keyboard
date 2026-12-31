package io.github.acdc14.lino.emoji

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.withClip
import io.github.acdc14.lino.R
import io.github.acdc14.lino.panel.PanelTarget
import io.github.acdc14.lino.panel.PanelView
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Strip
import io.github.acdc14.lino.theme.Touch
import kotlin.math.floor

/**
 * The emoji panel (emoji/R2), in the keys' place and, with [tabsInStrip], the strip's too: category tabs, a grid that
 * scrolls through every group and draws only its visible rows, and a bar with ABC, search, delete
 * and, on the recents tab, clear or undo (emoji/R4). Shows the recents while the catalog loads (emoji/R6).
 */
class EmojiPanelView(context: Context) : PanelView(context) {
    var onEmoji: (String) -> Unit = {}
    var onSearch: () -> Unit = {}

    /** Names cells for TalkBack in this language, English when it has none (emoji/R5). */
    var uiLanguage: String = EmojiCatalog.FALLBACK

    /** The field shows the suggestion strip: the tabs take its row, as tall as it is (emoji/R10). A press under way ends. */
    var tabsInStrip: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            dropPress()
            rebuild()
        }

    private val tabHeight get() = (if (tabsInStrip) Strip.HEIGHT else Touch.MIN_TARGET) * density
    private val cellHeight = Touch.MIN_TARGET * density
    private val cellMinWidth = CELL_MIN_WIDTH * density
    private val separatorBand = Spacing.S * density
    private val separatorInset = Spacing.L * density

    /** Null while loading: only the recents show. */
    var catalog: EmojiCatalog? = null
        set(value) {
            field = value
            rebuild()
        }

    var recents: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            listChanged()
            rebuild()
        }

    /** Whether the stored recents have entries, also ones this opening added but doesn't show yet: Clear is offered (emoji/R4). */
    var hasRecents: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            listChanged()
            invalidate()
            accessibility.contentChanged()
        }

    /** A grid row: up to [columns] emoji of one group, or the recents' empty state. */
    private class Row(val group: EmojiGroup, val items: List<String>)

    private var rows: List<Row> = emptyList()
    private var groupStart = IntArray(0)

    /** The row after the recents separator band (emoji/R7), or -1 while the catalog loads. */
    private var separatorRow = -1
    private var columns = 1

    /** Rows drawn by the last frame, for tests (emoji/R6). */
    internal var drawnRows = 0
        private set

    /** The tab of the first visible row. */
    val selectedTab: EmojiGroup get() = rows.getOrNull(firstVisibleRow())?.group ?: EmojiGroup.RECENTS

    override val gridTop get() = tabHeight
    override val contentHeight get() = rows.size * cellHeight + if (separatorRow >= 0) separatorBand else 0f

    /** [row]'s top in content coordinates: rows after the separator start below its band. */
    private fun rowTop(row: Int) = row * cellHeight + if (separatorRow in 0..row) separatorBand else 0f

    /** The row at content [y]; inside the separator band, the recents row above it. */
    private fun rowAt(y: Float): Int {
        val band = if (separatorRow >= 0) separatorRow * cellHeight else Float.MAX_VALUE
        val row = if (y < band) y / cellHeight else (y - separatorBand) / cellHeight
        return row.toInt().coerceIn(0, (rows.size - 1).coerceAtLeast(0))
    }

    /** Scrolls to [group]'s first row (emoji/R2). */
    fun showTab(group: EmojiGroup) {
        stopScroll()
        val row = groupStart.getOrNull(group.ordinal)?.takeIf { it >= 0 } ?: return
        scroll = rowTop(row).coerceIn(0f, maxScroll)
        invalidate()
        accessibility.contentChanged()
    }

    /** Back to the top: the recents, or the first group when there are none. */
    fun reset() {
        stopScroll()
        scroll = 0f
        if (recents.isEmpty() && !canUndo && catalog != null) showTab(EmojiGroup.SMILEYS_PEOPLE) else invalidate()
    }

    override fun rebuild() {
        columns = floor((inner - padding * 2) / cellMinWidth).toInt().coerceAtLeast(1)
        val out = ArrayList<Row>()
        val starts = IntArray(EmojiGroup.entries.size) { -1 }
        starts[EmojiGroup.RECENTS.ordinal] = 0
        if (recents.isEmpty()) {
            out += Row(EmojiGroup.RECENTS, emptyList())
        } else {
            recents.take(columns * RECENTS_ROWS).chunked(columns).forEach { out += Row(EmojiGroup.RECENTS, it) }
        }
        separatorRow = if (catalog != null) out.size else -1
        catalog?.groups?.forEach { (group, emoji) ->
            starts[group.ordinal] = out.size
            emoji.chunked(columns).forEach { chunk -> out += Row(group, chunk.map { it.text }) }
        }
        rows = out
        groupStart = starts
        scroll = scroll.coerceIn(0f, maxScroll)
        invalidate()
        accessibility.contentChanged()
    }

    private fun firstVisibleRow() = rowAt(scroll)

    private val cellWidth get() = (inner - padding * 2) / columns

    // Targets: everything that takes a tap, in reading order. TalkBack nodes use the same list.

    internal enum class Kind { TAB, CELL, LETTERS, SEARCH, CLEAR, DELETE }

    internal class Target(val kind: Kind, bounds: RectF, val emoji: String = "", val group: EmojiGroup? = null) :
        PanelTarget(bounds, scrolls = kind == Kind.CELL, clears = kind == Kind.CLEAR) {
        override val key: Any get() = if (kind == Kind.TAB || kind == Kind.CELL) Triple(kind, group, emoji) else kind
    }

    override val offersClear get() = selectedTab == EmojiGroup.RECENTS && (recents.isNotEmpty() || hasRecents || canUndo)

    override fun targets(): List<Target> {
        val out = ArrayList<Target>(tabs().targets)
        visibleRows { r, top ->
            rows[r].items.forEachIndexed { c, emoji ->
                val left = insets.left + padding + c * cellWidth
                val cell = RectF(left, top, left + cellWidth, top + cellHeight)
                // A row just below the grid's edge has no visible part: it takes no tap.
                if (cell.intersect(0f, gridTop, width.toFloat(), gridBottom)) {
                    out +=
                        Target(Kind.CELL, cell, emoji = emoji, group = rows[r].group)
                }
            }
        }
        for (target in bar()) out += target as Target
        return out
    }

    /** The category tabs, their paints and all they depend on. */
    private class Tabs(
        val targets: List<Target>,
        val paint: Paint?,
        val selectedPaint: Paint?,
        val width: Int,
        val starts: IntArray,
        val insets: SideInsets,
        val inStrip: Boolean,
        val paints: PaintSet?
    )

    /** The paint of a tab's icon, for tests. */
    internal fun tabPaint(selected: Boolean): Paint? = tabs().let { if (selected) it.selectedPaint else it.paint }

    private var tabsCache: Tabs? = null

    /** The tabs, new ones only when something they depend on changed: drawing allocates nothing (typing/R12). */
    private fun tabs(): Tabs {
        val now = tabsCache
        if (now != null &&
            now.width == width &&
            now.starts === groupStart &&
            now.insets == insets &&
            now.inStrip == tabsInStrip &&
            now.paints === paints
        ) {
            return now
        }
        val targets = ArrayList<Target>()
        val start = insets.left
        val tabWidth = inner / EmojiGroup.entries.size
        EmojiGroup.entries.forEachIndexed { i, g ->
            if (groupStart.getOrNull(g.ordinal)?.let { it >= 0 } == true) {
                targets += Target(Kind.TAB, RectF(start + i * tabWidth, 0f, start + (i + 1) * tabWidth, tabHeight), group = g)
            }
        }
        return Tabs(targets, fitted(paints?.tabUnselected), fitted(paints?.keyLabel), width, groupStart, insets, tabsInStrip, paints)
            .also { tabsCache = it }
    }

    override fun layOutBar(showsClear: Boolean): List<Target> {
        val letters = lettersBounds()
        val search = RectF(letters.right, letters.top, letters.right + barHeight, letters.bottom)
        val clear = if (showsClear) Target(Kind.CLEAR, clearBounds(search.right)) else null
        return listOfNotNull(Target(Kind.LETTERS, letters), Target(Kind.SEARCH, search), clear, Target(Kind.DELETE, deleteBounds()))
    }

    /** Only the lower tabs need it: inside the panel the icons keep their size (emoji/R10). */
    private fun fitted(paint: Paint?): Paint? {
        if (paint == null || !tabsInStrip) return paint
        return painter.tabPaint(paint, TAB_ICONS.values, tabHeight)
    }

    private inline fun visibleRows(each: (row: Int, top: Float) -> Unit) {
        if (rows.isEmpty() || gridHeight <= 0f) return
        val first = firstVisibleRow()
        val last = rowAt(scroll + gridHeight - 1f)
        for (r in first..last) each(r, gridTop + rowTop(r) - scroll)
    }

    /** What TalkBack reads for [target] (emoji/R5). */
    override fun describe(target: PanelTarget): String = describe(target as Target)

    private fun describe(target: Target): String = when (target.kind) {
        Kind.TAB -> resources.getString(TAB_LABELS.getValue(target.group!!))
        Kind.CELL -> catalog?.name(target.emoji, uiLanguage) ?: target.emoji
        Kind.LETTERS -> resources.getString(R.string.KEY_LETTERS)
        Kind.SEARCH -> resources.getString(R.string.EMOJI_SEARCH)
        Kind.CLEAR -> resources.getString(if (canUndo) R.string.EMOJI_UNDO else R.string.EMOJI_CLEAR_RECENTS)
        Kind.DELETE -> resources.getString(R.string.KEY_DELETE)
    }

    override fun perform(target: PanelTarget) = perform(target as Target)

    private fun perform(target: Target) {
        when (target.kind) {
            Kind.TAB -> showTab(target.group!!)
            Kind.CELL -> onEmoji(target.emoji)
            Kind.LETTERS -> onLetters()
            Kind.SEARCH -> onSearch()
            Kind.CLEAR -> if (canUndo) onUndo() else onClear()
            Kind.DELETE -> onDelete()
        }
    }

    /** The cell showing [emoji] on screen, scrolling to its group first; null when absent. For tests and TalkBack. */
    internal fun cellOf(emoji: String, group: EmojiGroup? = null): Target? {
        targets().firstOrNull { it.kind == Kind.CELL && it.emoji == emoji }?.let { return it }
        val r = rows.indexOfFirst { emoji in it.items && (group == null || it.group == group) }
        if (r < 0) return null
        scroll = rowTop(r).coerceIn(0f, maxScroll)
        return targets().firstOrNull { it.kind == Kind.CELL && it.emoji == emoji }
    }

    private val separator = RectF()

    /** The recents separator line (emoji/R7), 1 dp centered in its band, into [out]; false when it isn't on screen. */
    internal fun separatorBounds(out: RectF): Boolean {
        if (separatorRow <= 0) return false
        val bandTop = gridTop + separatorRow * cellHeight - scroll
        if (bandTop >= gridBottom || bandTop + separatorBand <= gridTop) return false
        val y = bandTop + (separatorBand - density) / 2
        // From the screen edges with side margins, from the docked area in one-handed mode.
        out.set(maxOf(separatorInset, insets.left + padding), y, width - maxOf(separatorInset, insets.right + padding), y + density)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        drawBackground(canvas, p)
        val down = pressed as Target?
        val selected = selectedTab
        val tabs = tabs()
        // Lists by index: an iterator is an object per frame.
        for (i in tabs.targets.indices) {
            val t = tabs.targets[i]
            val paint = checkNotNull(if (t.group == selected) tabs.selectedPaint else tabs.paint)
            painter.panelTab(canvas, t.bounds, TAB_ICONS.getValue(t.group!!), t.group == selected, p, paint)
        }
        val bar = bar()
        for (i in bar.indices) drawBar(canvas, bar[i] as Target, down?.kind, p)
        var drawn = 0
        canvas.withClip(0f, gridTop, width.toFloat(), gridBottom) {
            if (separatorBounds(separator)) canvas.drawRect(separator, p.stripDivider)
            visibleRows { r, top ->
                drawn++
                val row = rows[r]
                if (row.items.isEmpty()) {
                    rect.set(insets.left, top, this@EmojiPanelView.width - insets.right, top + cellHeight)
                    painter.label(canvas, rect, resources.getString(R.string.EMOJI_RECENTS_EMPTY), p.secondarySmall)
                }
                for (c in row.items.indices) {
                    val emoji = row.items[c]
                    val left = insets.left + padding + c * cellWidth
                    rect.set(left, top, left + cellWidth, top + cellHeight)
                    painter.emojiCell(canvas, rect, emoji, down?.emoji == emoji && down.kind == Kind.CELL, p)
                }
            }
        }
        drawnRows = drawn
    }

    private fun drawBar(canvas: Canvas, t: Target, down: Kind?, p: PaintSet) {
        when (t.kind) {
            Kind.TAB, Kind.CELL -> Unit
            Kind.LETTERS -> drawLetters(canvas, t, down == t.kind, p)
            Kind.SEARCH, Kind.DELETE -> drawBarIcon(canvas, t, BAR_ICONS.getValue(t.kind), down == t.kind, p)
            Kind.CLEAR -> drawClear(canvas, t, down == t.kind, p)
        }
    }

    internal companion object {
        const val CELL_MIN_WIDTH = 48f

        /** The recents take at most these rows, the rest are only kept (emoji/R4). */
        const val RECENTS_ROWS = 3

        /** The bar buttons drawn as icons of the set (theme/R12). */
        val BAR_ICONS = mapOf(Kind.SEARCH to Icon.EMOJI_SEARCH, Kind.DELETE to Icon.DELETE)

        val TAB_ICONS =
            mapOf(
                EmojiGroup.RECENTS to "🕘",
                EmojiGroup.SMILEYS_PEOPLE to "😀",
                EmojiGroup.ANIMALS_NATURE to "🐻",
                EmojiGroup.FOOD_DRINK to "🍔",
                EmojiGroup.ACTIVITIES to "⚽",
                EmojiGroup.TRAVEL_PLACES to "🚗",
                EmojiGroup.OBJECTS to "💡",
                EmojiGroup.SYMBOLS to "🔣",
                EmojiGroup.FLAGS to "🏁"
            )

        val TAB_LABELS =
            mapOf(
                EmojiGroup.RECENTS to R.string.EMOJI_TAB_RECENTS,
                EmojiGroup.SMILEYS_PEOPLE to R.string.EMOJI_TAB_SMILEYS_PEOPLE,
                EmojiGroup.ANIMALS_NATURE to R.string.EMOJI_TAB_ANIMALS_NATURE,
                EmojiGroup.FOOD_DRINK to R.string.EMOJI_TAB_FOOD_DRINK,
                EmojiGroup.ACTIVITIES to R.string.EMOJI_TAB_ACTIVITIES,
                EmojiGroup.TRAVEL_PLACES to R.string.EMOJI_TAB_TRAVEL_PLACES,
                EmojiGroup.OBJECTS to R.string.EMOJI_TAB_OBJECTS,
                EmojiGroup.SYMBOLS to R.string.EMOJI_TAB_SYMBOLS,
                EmojiGroup.FLAGS to R.string.EMOJI_TAB_FLAGS
            )
    }
}
