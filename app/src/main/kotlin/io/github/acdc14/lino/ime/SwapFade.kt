package io.github.acdc14.lino.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Picture
import android.os.SystemClock
import android.view.View
import io.github.acdc14.lino.theme.FadeOut

/**
 * What a panel swap leaves, fading out over what comes (theme/R7). It is drawn once, into a picture kept only until the
 * fade ends: a copied text may be in it (clipboard/R3). Looks only: it takes no touch and TalkBack doesn't know it.
 */
internal class SwapFade(context: Context) : View(context) {
    private val fade = FadeOut()
    private var picture: Picture? = null

    val running: Boolean get() = picture != null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Starts to fade out, for [ms], what [draw] draws now in [width] by [height]. */
    fun leave(width: Int, height: Int, ms: Long, draw: (Canvas) -> Unit) {
        val left = Picture()
        draw(left.beginRecording(width, height))
        left.endRecording()
        picture = left
        fade.start(ms)
        invalidate()
    }

    /** Nothing of what left is drawn or kept any more. */
    fun end() {
        if (picture == null) return
        picture = null
        fade.end()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val leaving = picture ?: return
        val alpha = fade.alpha(SystemClock.uptimeMillis())
        if (alpha == 0) {
            picture = null
            return
        }
        val restore = if (alpha < FadeOut.OPAQUE) canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), alpha) else canvas.save()
        canvas.drawPicture(leaving)
        canvas.restoreToCount(restore)
        postInvalidateOnAnimation()
    }
}
