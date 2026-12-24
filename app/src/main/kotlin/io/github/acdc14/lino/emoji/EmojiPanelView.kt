package io.github.acdc14.lino.emoji

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeProvider
import android.widget.OverScroller
import androidx.core.graphics.withClip
import io.github.acdc14.lino.R
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave
import kotlin.math.abs
import kotlin.math.floor

/**
 * The emoji panel (emoji/R2), in the keys' place and at their height: category tabs, a grid that
 * scrolls through every group and draws only its visible rows, and a bar with ABC, search, delete
 * and, on the recents tab, clear or undo (emoji/R4). Shows the recents while the catalog loads (emoji/R6).
 */
class EmojiPanelView(context: Context) : View(context) {
    var onEmoji: (String) -> Unit = {}
    var onLetters: () -> Unit = {}
    var onSearch: () -> Unit = {}
    var onDelete: () -> Unit = {}
    var onClear: () -> Unit = {}
    var onUndo: () -> Unit = {}

    /** Touch down on any target, for key feedback (typing/R9). */
    var onPress: () -> Unit = {}

    /** Names cells for TalkBack in this language, English when it has none (emoji/R5). */
    var uiLanguage: String = EmojiCatalog.FALLBACK

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)

    /** Inflated once per view, tinted on theme change (theme/R11). */
    internal val icons = KeyIcons(context)
    private val accessibility = TargetAccessibility(this) { targets().map { t -> A11yTarget(t.bounds, describe(t)) { perform(t) } } }
    private val scroller = OverScroller(context)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val maxFling = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()
    private val barHeight = Touch.MIN_TARGET * density
    private val tabHeight = Touch.MIN_TARGET * density
    private val cellHeight = Touch.MIN_TARGET * density
    private val cellMinWidth = CELL_MIN_WIDTH * density
    private val padding = Spacing.XS * density
    private val separatorBand = Spacing.S * density
    private val separatorInset = Spacing.L * density
    private val rect = RectF()
    private var paints: PaintSet? = null

    /** The background texture; null without it (theme/R8). */
    internal var weave: Weave? = null
        private set
    private var velocity: VelocityTracker? = null

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
            value?.let(icons::tint)
            invalidate()
        }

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
            rebuild()
        }

    /** Whether the stored recents have entries, also ones this opening added but doesn't show yet: Clear is offered (emoji/R4). */
    var hasRecents: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            accessibility.contentChanged()
        }

    /** Whether the last clear can be undone: the bar offers undo instead of clear. */
    var canUndo: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            accessibility.contentChanged()
        }

    /** Space under the bar for the navigation bar, in px. */
    var bottomInset: Int = 0
        set(value) {
            if (field == value) return
            field = value
            rebuild()
        }

    /** The room at each side: tabs, grid and bar stay between them (typing/R17, R19). A press under way ends. */
    var insets: SideInsets = SideInsets.NONE
        set(value) {
            if (field == value) return
            field = value
            pressed = null
            dragging = false
            rebuild()
        }

    /** The width between the side insets. */
    private val inner get() = insets.inner(width.toFloat())

    /** A grid row: up to [columns] emoji of one group, or the recents' empty state. */
    private class Row(val group: EmojiGroup, val items: List<String>)

    private var rows: List<Row> = emptyList()
    private var groupStart = IntArray(0)

    /** The row after the recents separator band (emoji/R7), or -1 while the catalog loads. */
    private var separatorRow = -1
    private var columns = 1
    private var scroll = 0f

    /** Rows drawn by the last frame, for tests (emoji/R6). */
    internal var drawnRows = 0
        private set

    /** The tab of the first visible row. */
    val selectedTab: EmojiGroup get() = rows.getOrNull(firstVisibleRow())?.group ?: EmojiGroup.RECENTS

    internal val gridTop get() = tabHeight
    internal val gridBottom get() = height - bottomInset - barHeight
    private val gridHeight get() = (gridBottom - gridTop).coerceAtLeast(0f)
    private val contentHeight get() = rows.size * cellHeight + if (separatorRow >= 0) separatorBand else 0f

    /** [row]'s top in content coordinates: rows after the separator start below its band. */
    private fun rowTop(row: Int) = row * cellHeight + if (separatorRow in 0..row) separatorBand else 0f

    /** The row at content [y]; inside the separator band, the recents row above it. */
    private fun rowAt(y: Float): Int {
        val band = if (separatorRow >= 0) separatorRow * cellHeight else Float.MAX_VALUE
        val row = if (y < band) y / cellHeight else (y - separatorBand) / cellHeight
        return row.toInt().coerceIn(0, (rows.size - 1).coerceAtLeast(0))
    }
    private val maxScroll get() = (contentHeight - gridHeight).coerceAtLeast(0f)

    /** Scrolls to [group]'s first row (emoji/R2). */
    fun showTab(group: EmojiGroup) {
        scroller.forceFinished(true)
        val row = groupStart.getOrNull(group.ordinal)?.takeIf { it >= 0 } ?: return
        scroll = rowTop(row).coerceIn(0f, maxScroll)
        invalidate()
        accessibility.contentChanged()
    }

    /** Back to the top: the recents, or the first group when there are none. */
    fun reset() {
        scroller.forceFinished(true)
        scroll = 0f
        if (recents.isEmpty() && !canUndo && catalog != null) showTab(EmojiGroup.SMILEYS_PEOPLE) else invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = rebuild()

    private fun rebuild() {
        columns = floor((inner - padding * 2) / cellMinWidth).toInt().coerceAtLeast(1)
        val out = ArrayList<Row>()
        val starts = IntArray(EmojiGroup.entries.size) { -1 }
        starts[EmojiGroup.RECENTS.ordinal] = 0
        if (recents.isEmpty()) {
            out += Row(EmojiGroup.RECENTS, emptyList())
        } else {
            recents.chunked(columns).forEach {
                out +=
                    Row(EmojiGroup.RECENTS, it)
            }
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

    internal class Target(val kind: Kind, val bounds: RectF, val emoji: String = "", val group: EmojiGroup? = null)

    internal fun targets(): List<Target> {
        val chrome = chrome()
        val out = ArrayList<Target>(chrome.tabs)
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
        out += chrome.bar
        return out
    }

    private class Chrome(val key: List<Any?>, val tabs: List<Target>, val bar: List<Target>)

    private var chromeCache: Chrome? = null

    /** Tabs and bar buttons, rebuilt only when their layout changes: onDraw allocates nothing for them. */
    private fun chrome(): Chrome {
        val showsClear = selectedTab == EmojiGroup.RECENTS && (recents.isNotEmpty() || hasRecents || canUndo)
        val cached = chromeCache
        if (cached != null &&
            cached.key[0] == width &&
            cached.key[1] == gridBottom &&
            cached.key[2] == showsClear &&
            cached.key[3] === groupStart &&
            cached.key[4] == insets
        ) {
            return cached
        }
        val tabs = ArrayList<Target>()
        val start = insets.left
        val end = width - insets.right
        val tabWidth = inner / EmojiGroup.entries.size
        EmojiGroup.entries.forEachIndexed { i, g ->
            if (groupStart.getOrNull(g.ordinal)?.let { it >= 0 } == true) {
                tabs += Target(Kind.TAB, RectF(start + i * tabWidth, 0f, start + (i + 1) * tabWidth, tabHeight), group = g)
            }
        }
        val bar = ArrayList<Target>()
        val barTop = gridBottom
        val barBottom = barTop + barHeight
        val side = barHeight * SIDE_KEY
        bar += Target(Kind.LETTERS, RectF(start, barTop, start + side, barBottom))
        bar += Target(Kind.SEARCH, RectF(start + side, barTop, start + side + barHeight, barBottom))
        if (showsClear) bar += Target(Kind.CLEAR, RectF(start + side + barHeight, barTop, end - side, barBottom))
        bar += Target(Kind.DELETE, RectF(end - side, barTop, end, barBottom))
        return Chrome(listOf(width, gridBottom, showsClear, groupStart, insets), tabs, bar).also { chromeCache = it }
    }

    private inline fun visibleRows(each: (row: Int, top: Float) -> Unit) {
        if (rows.isEmpty() || gridHeight <= 0f) return
        val first = firstVisibleRow()
        val last = rowAt(scroll + gridHeight - 1f)
        for (r in first..last) each(r, gridTop + rowTop(r) - scroll)
    }

    /** What TalkBack reads for [target] (emoji/R5). */
    internal fun describe(target: Target): String = when (target.kind) {
        Kind.TAB -> resources.getString(TAB_LABELS.getValue(target.group!!))
        Kind.CELL -> catalog?.name(target.emoji, uiLanguage) ?: target.emoji
        Kind.LETTERS -> resources.getString(R.string.KEY_LETTERS)
        Kind.SEARCH -> resources.getString(R.string.EMOJI_SEARCH)
        Kind.CLEAR -> resources.getString(if (canUndo) R.string.EMOJI_UNDO else R.string.EMOJI_CLEAR_RECENTS)
        Kind.DELETE -> resources.getString(R.string.KEY_DELETE)
    }

    internal fun perform(target: Target) {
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
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        painter.background(canvas, rect, weave, p)
        val selected = selectedTab
        val chrome = chrome()
        for (t in chrome.tabs) drawChrome(canvas, t, selected, p)
        for (t in chrome.bar) drawChrome(canvas, t, selected, p)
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
                row.items.forEachIndexed { c, emoji ->
                    val left = insets.left + padding + c * cellWidth
                    rect.set(left, top, left + cellWidth, top + cellHeight)
                    painter.emojiCell(canvas, rect, emoji, pressed?.emoji == emoji && pressed?.kind == Kind.CELL, p)
                }
            }
        }
        drawnRows = drawn
    }

    private fun drawChrome(canvas: Canvas, t: Target, selected: EmojiGroup?, p: PaintSet) {
        when (t.kind) {
            Kind.TAB -> painter.panelTab(canvas, t.bounds, TAB_ICONS.getValue(t.group!!), t.group == selected, p)

            Kind.CELL -> Unit

            Kind.LETTERS -> barKey(canvas, t, p) { painter.label(canvas, rect, LETTERS, p.keyLabelSmall) }

            Kind.SEARCH -> barKey(canvas, t, p) { painter.icon(canvas, rect, icons[BAR_ICONS.getValue(Kind.SEARCH)]) }

            Kind.CLEAR -> painter.label(
                canvas,
                t.bounds,
                resources.getString(if (canUndo) R.string.EMOJI_UNDO else R.string.EMOJI_CLEAR),
                p.stripText
            )

            Kind.DELETE -> barKey(canvas, t, p) { painter.icon(canvas, rect, icons[BAR_ICONS.getValue(Kind.DELETE)]) }
        }
    }

    private inline fun barKey(canvas: Canvas, t: Target, p: PaintSet, content: () -> Unit) {
        rect.set(t.bounds)
        rect.inset(padding, padding)
        painter.keyPlate(canvas, rect, KeyKind.FUNCTION, pressed?.kind == t.kind, p)
        content()
    }

    // Touch: a tap on a target performs it; a vertical drag scrolls the grid, with fling.

    private var pressed: Target? = null
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var dragging = false

    /** The gesture went down in a side margin: it does nothing until the next one (typing/R17). */
    private var inMargin = false

    // Targets are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) inMargin = !insets.contains(event.x, width.toFloat())
        if (inMargin) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                velocity?.recycle()
                velocity = VelocityTracker.obtain().also { it.addMovement(event) }
                downX = event.x
                downY = event.y
                lastY = event.y
                dragging = false
                pressed = targets().firstOrNull { it.bounds.contains(event.x, event.y) }
                if (pressed != null) onPress()
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                val inGrid = downY in gridTop..gridBottom
                if (!dragging && inGrid && abs(event.y - downY) > touchSlop) {
                    dragging = true
                    pressed = null
                }
                if (dragging) {
                    scrollBy(lastY - event.y)
                } else if (abs(event.x - downX) > touchSlop && pressed?.kind == Kind.CELL) {
                    pressed = null
                }
                lastY = event.y
                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                velocity?.addMovement(event)
                val target = pressed
                pressed = null
                if (dragging) {
                    velocity?.let {
                        it.computeCurrentVelocity(MILLIS, maxFling)
                        scroller.fling(0, scroll.toInt(), 0, -it.yVelocity.toInt(), 0, 0, 0, maxScroll.toInt())
                        postInvalidateOnAnimation()
                    }
                } else if (target != null && target.bounds.contains(event.x, event.y)) {
                    perform(target)
                }
                dragging = false
                invalidate()
            }

            MotionEvent.ACTION_CANCEL -> {
                pressed = null
                dragging = false
                invalidate()
            }
        }
        return true
    }

    private fun scrollBy(dy: Float) {
        val next = (scroll + dy).coerceIn(0f, maxScroll)
        if (next == scroll) return
        scroll = next
        accessibility.contentChanged()
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scroll = scroller.currY.toFloat().coerceIn(0f, maxScroll)
            postInvalidateOnAnimation()
        }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    internal companion object {
        const val CELL_MIN_WIDTH = 48f

        /** The bar buttons drawn as icons of the set (theme/R12). */
        val BAR_ICONS = mapOf(Kind.SEARCH to Icon.EMOJI_SEARCH, Kind.DELETE to Icon.DELETE)

        /** Side keys of the bar (ABC, delete) are this many bar heights wide. */
        const val SIDE_KEY = 1.5f
        const val MILLIS = 1000
        const val LETTERS = "ABC"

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
