package io.github.acdc14.lino.emoji

import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider

/**
 * Something tappable that a Canvas view draws: its bounds in the view, its TalkBack label and its
 * action; [longClick], if any, is offered as TalkBack's long-press action, read as [longClickLabel].
 */
internal class A11yTarget(
    val bounds: RectF,
    val label: String,
    val longClickLabel: String? = null,
    val longClick: (() -> Unit)? = null,
    val click: () -> Unit
)

/**
 * TalkBack for the emoji panel and search bar (emoji/R5): each target is a virtual node, labeled and
 * clickable; with touch exploration on, a target activates when the finger lifts on it.
 * [targets] is read again on every request: the list follows scrolling.
 */
internal class TargetAccessibility(private val view: View, private val targets: () -> List<A11yTarget>) : AccessibilityNodeProvider() {
    private val manager = view.context.getSystemService(AccessibilityManager::class.java)
    private val location = IntArray(2)
    private val rect = Rect()
    private var focused = NONE
    private var hovered = NONE

    override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
        val all = targets()
        if (virtualViewId == View.NO_ID) {
            val info = newNode(View.NO_ID)
            view.onInitializeAccessibilityNodeInfo(info)
            for (i in all.indices) info.addChild(view, i)
            return info
        }
        val t = all.getOrNull(virtualViewId) ?: return null
        return newNode(virtualViewId).apply {
            setParent(view)
            setSource(view, virtualViewId)
            packageName = view.context.packageName
            className = BUTTON_CLASS
            contentDescription = t.label
            isEnabled = true
            isVisibleToUser = true
            isClickable = true
            isAccessibilityFocused = focused == virtualViewId
            addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            if (t.longClick != null) {
                isLongClickable = true
                addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, t.longClickLabel))
            }
            addAction(
                if (focused == virtualViewId) {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                } else {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
                }
            )
            view.getLocationOnScreen(location)
            t.bounds.roundOut(rect)
            rect.offset(location[0], location[1])
            setBoundsInScreen(rect)
        }
    }

    override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
        if (virtualViewId == View.NO_ID) return view.performAccessibilityAction(action, arguments)
        val t = targets().getOrNull(virtualViewId) ?: return false
        return when (action) {
            AccessibilityNodeInfo.ACTION_CLICK -> {
                t.click()
                send(virtualViewId, t.label, AccessibilityEvent.TYPE_VIEW_CLICKED)
                true
            }

            AccessibilityNodeInfo.ACTION_LONG_CLICK -> {
                val longClick = t.longClick ?: return false
                longClick()
                send(virtualViewId, t.label, AccessibilityEvent.TYPE_VIEW_LONG_CLICKED)
                true
            }

            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                if (focused == virtualViewId) return false
                focused = virtualViewId
                send(virtualViewId, t.label, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                true
            }

            AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                if (focused != virtualViewId) return false
                focused = NONE
                send(virtualViewId, t.label, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                true
            }

            else -> false
        }
    }

    /** Targets changed (scroll, results, tab). */
    fun contentChanged() {
        if (manager?.isEnabled != true) return
        val parent = view.parent ?: return
        val event = newEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        event.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        event.setSource(view)
        parent.requestSendAccessibilityEvent(view, event)
    }

    /** Touch exploration: hovering moves between targets; lifting on one activates it. */
    fun onHover(event: MotionEvent): Boolean {
        if (manager?.isTouchExplorationEnabled != true) return false
        val all = targets()
        val index = all.indexOfFirst { it.bounds.contains(event.x, event.y) }
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> hover(index, all)

            MotionEvent.ACTION_HOVER_EXIT -> {
                if (index != NONE && index == hovered) all[index].click()
                hover(NONE, all)
            }

            else -> return false
        }
        return true
    }

    private fun hover(index: Int, all: List<A11yTarget>) {
        if (index == hovered) return
        all.getOrNull(hovered)?.let { send(hovered, it.label, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT) }
        hovered = index
        all.getOrNull(index)?.let { send(index, it.label, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER) }
    }

    private fun send(virtualViewId: Int, label: String, type: Int) {
        if (manager?.isEnabled != true) return
        val parent = view.parent ?: return
        val event = newEvent(type)
        event.setSource(view, virtualViewId)
        event.packageName = view.context.packageName
        event.className = BUTTON_CLASS
        event.contentDescription = label
        parent.requestSendAccessibilityEvent(view, event)
    }

    private fun newNode(virtualViewId: Int): AccessibilityNodeInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AccessibilityNodeInfo(view, virtualViewId)
    } else {
        @Suppress("DEPRECATION")
        AccessibilityNodeInfo.obtain(view, virtualViewId)
    }

    private fun newEvent(type: Int): AccessibilityEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        AccessibilityEvent(type)
    } else {
        @Suppress("DEPRECATION")
        AccessibilityEvent.obtain(type)
    }

    private companion object {
        const val NONE = -1
        const val BUTTON_CLASS = "android.widget.Button"
    }
}
