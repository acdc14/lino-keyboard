package io.github.acdc14.lino.ime

import android.graphics.Rect
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import io.github.acdc14.lino.R

/**
 * TalkBack basics (typing/R10): each key is a virtual node with a localized label; a click on a
 * node types its key; with touch exploration on, a key types when the finger lifts on it.
 * Keys with alternatives or shortcuts take a long click that opens them as nodes of their own (editing/R2, R6);
 * space takes one that opens the system keyboard picker, and an action for the next language (languages/R5, R6).
 */
class KeyboardAccessibility(private val view: KeyboardView) : AccessibilityNodeProvider() {
    private val manager = view.context.getSystemService(AccessibilityManager::class.java)
    private val location = IntArray(2)
    private val rect = Rect()
    private var focused = NONE

    /** The key under the finger that explores the keyboard. */
    var hovered = NONE
        private set

    private val keyCount get() = view.frame?.keys?.size ?: 0

    override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
        if (virtualViewId == View.NO_ID) {
            val info = newNode(View.NO_ID)
            view.onInitializeAccessibilityNodeInfo(info)
            for (i in 0 until keyCount) info.addChild(view, i)
            for (i in view.longPress.items.indices) info.addChild(view, ALTERNATIVE_ID + i)
            return info
        }
        if (virtualViewId >= ALTERNATIVE_ID) return alternativeNode(virtualViewId)
        val placed = view.frame?.keys?.getOrNull(virtualViewId) ?: return null
        return newNode(virtualViewId).apply {
            setParent(view)
            setSource(view, virtualViewId)
            packageName = view.context.packageName
            className = KEY_CLASS
            contentDescription = view.describe(placed.key)
            isEnabled = true
            isVisibleToUser = true
            isAccessibilityFocused = focused == virtualViewId
            addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            if (view.hasPopup(virtualViewId)) {
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
            } else if (view.hasHoldAction(virtualViewId)) {
                val label = view.resources.getString(R.string.KEY_LANGUAGE_PICKER)
                addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, label))
            }
            view.nextLanguageAction(virtualViewId)?.let {
                addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.action_next_language, it))
            }
            addAction(
                if (focused == virtualViewId) {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                } else {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
                }
            )
            view.getLocationOnScreen(location)
            placed.hit.roundOut(rect)
            rect.offset(location[0], location[1])
            setBoundsInScreen(rect)
        }
    }

    override fun performAction(virtualViewId: Int, action: Int, arguments: android.os.Bundle?): Boolean {
        if (virtualViewId == View.NO_ID) return view.performAccessibilityAction(action, arguments)
        val alternative = virtualViewId - ALTERNATIVE_ID
        if (alternative >= 0) {
            if (alternative !in view.longPress.items.indices) return false
            return when (action) {
                AccessibilityNodeInfo.ACTION_CLICK -> {
                    view.commitAlternative(alternative)
                    true
                }

                else -> focusAction(virtualViewId, action)
            }
        }
        if (virtualViewId !in 0 until keyCount) return false
        return when (action) {
            AccessibilityNodeInfo.ACTION_CLICK -> {
                view.closeLongPress()
                view.typeKey(virtualViewId)
                send(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
                true
            }

            AccessibilityNodeInfo.ACTION_LONG_CLICK -> {
                val opened = view.openAlternatives(virtualViewId)
                if (!opened && !view.hold(virtualViewId)) return false
                send(virtualViewId, AccessibilityEvent.TYPE_VIEW_LONG_CLICKED)
                if (opened) contentChanged()
                true
            }

            R.id.action_next_language -> {
                if (view.nextLanguageAction(virtualViewId) == null) return false
                view.onNextLanguage()
                true
            }

            else -> focusAction(virtualViewId, action)
        }
    }

    private fun focusAction(virtualViewId: Int, action: Int): Boolean {
        when (action) {
            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                if (focused == virtualViewId) return false
                focused = virtualViewId
                send(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                return true
            }

            AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                if (focused != virtualViewId) return false
                focused = NONE
                send(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                return true
            }

            else -> return false
        }
    }

    /** Nodes were added or removed (alternatives opened or closed, page switched). */
    fun contentChanged() {
        if (manager?.isEnabled != true) return
        val parent = view.parent ?: return
        val event = newEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        event.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        event.setSource(view)
        parent.requestSendAccessibilityEvent(view, event)
    }

    private fun alternativeNode(virtualViewId: Int): AccessibilityNodeInfo? {
        val i = virtualViewId - ALTERNATIVE_ID
        val item = view.describeAlternative(i) ?: return null
        return newNode(virtualViewId).apply {
            setParent(view)
            setSource(view, virtualViewId)
            packageName = view.context.packageName
            className = KEY_CLASS
            contentDescription = item
            isEnabled = true
            isVisibleToUser = true
            isSelected = i == view.longPress.selected
            isAccessibilityFocused = focused == virtualViewId
            addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            addAction(
                if (focused == virtualViewId) {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                } else {
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
                }
            )
            view.getLocationOnScreen(location)
            view.longPress.cell(i).roundOut(rect)
            rect.offset(location[0], location[1])
            setBoundsInScreen(rect)
        }
    }

    /** Touch exploration: hovering moves between keys; lifting on a key types it. */
    fun onHover(event: MotionEvent): Boolean {
        if (manager?.isTouchExplorationEnabled != true) return false
        // Above the keys there is only an open popup: the strip or the emoji search gets the finger (suggestions/R5).
        if (event.y < view.keyboardTop && !view.popupAt(event.x, event.y)) {
            hover(NONE)
            return false
        }
        val key = view.frame?.keyAt(event.x, event.y) ?: NONE
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> hover(key)

            MotionEvent.ACTION_HOVER_EXIT -> {
                if (key != NONE && key == hovered) view.typeKey(key)
                hover(NONE)
            }

            else -> return false
        }
        return true
    }

    /** The keys change under the finger exploring them: its lift types nothing (typing/R4). */
    fun dropHover() = hover(NONE)

    private fun hover(key: Int) {
        if (key == hovered) return
        if (hovered != NONE) send(hovered, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
        hovered = key
        if (key != NONE) send(key, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
    }

    private fun send(virtualViewId: Int, type: Int) {
        if (manager?.isEnabled != true) return
        val parent = view.parent ?: return
        val event = newEvent(type)
        event.setSource(view, virtualViewId)
        event.packageName = view.context.packageName
        event.className = KEY_CLASS
        if (virtualViewId >= ALTERNATIVE_ID) {
            event.contentDescription = view.describeAlternative(virtualViewId - ALTERNATIVE_ID)
        } else {
            view.frame?.keys?.getOrNull(virtualViewId)?.let { event.contentDescription = view.describe(it.key) }
        }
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
        const val KEY_CLASS = "android.inputmethodservice.Keyboard\$Key"
    }
}

/** Virtual ids of the open alternatives start here, past any layout's keys. */
internal const val ALTERNATIVE_ID = 10_000
