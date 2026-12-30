package io.github.acdc14.lino.a11y

import android.graphics.Rect
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** The virtual nodes a screen reader finds in [view], as it finds them: by the ids its root gives, in order. */
internal class Nodes(private val view: View) {
    private val provider get() = view.accessibilityNodeProvider

    /** The ids of the nodes there now. The system reads them from the root with a call hidden from apps. */
    val ids: List<Int>
        get() {
            val root = provider.createAccessibilityNodeInfo(View.NO_ID)!!
            return List(root.childCount) { i ->
                val child =
                    ReflectionHelpers.callInstanceMethod<Long>(root, "getChildId", ClassParameter.from(Int::class.javaPrimitiveType, i))
                (child shr Int.SIZE_BITS).toInt()
            }
        }

    val labels: List<String> get() = ids.map(::label)

    fun find(id: Int): AccessibilityNodeInfo? = provider.createAccessibilityNodeInfo(id)

    fun label(id: Int): String = find(id)!!.contentDescription.toString()

    /** The nodes that read [label]. */
    fun all(label: String): List<Int> = ids.filter { label(it) == label }

    fun one(label: String): Int = all(label).single()

    /** Node [id]'s bounds in the view. */
    fun bounds(id: Int): Rect {
        val origin = IntArray(2).also(view::getLocationOnScreen)
        return Rect().also(find(id)!!::getBoundsInScreen).apply { offset(-origin[0], -origin[1]) }
    }

    fun click(id: Int): Boolean = act(id, AccessibilityNodeInfo.ACTION_CLICK)

    fun act(id: Int, action: Int): Boolean = provider.performAction(id, action, null)
}
