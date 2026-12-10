package io.github.acdc14.lino.theme

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import kotlin.random.Random

/**
 * The linen weave: a small tile of crossing threads, generated once per theme and drawn as a
 * repeating shader. Drawing uses only the cached [paint]: no allocation per frame.
 */
class Weave(theme: LinoTheme, density: Float) {
    val paint: Paint

    // core-ktx isn't a dependency of release builds; the platform call is equivalent.
    @SuppressLint("UseKtx")
    private fun tile(cell: Int): Bitmap = Bitmap.createBitmap(cell * THREADS, cell * THREADS, Bitmap.Config.ARGB_8888)

    init {
        val cell = (CELL_DP * density).toInt().coerceAtLeast(1)
        val size = cell * THREADS
        val bitmap = tile(cell)
        val canvas = Canvas(bitmap)
        canvas.drawColor(theme.colors[ColorRole.KEYBOARD_BACKGROUND])
        val alpha = if (theme.isDark) ALPHA_DARK else ALPHA_LIGHT
        val thread = Paint().apply { color = if (theme.isDark) Color.WHITE else Color.BLACK }
        // Fixed seed: the same theme always gives the same tile.
        val random = Random(SEED)
        for (i in 0 until THREADS) {
            val p = (i * cell).toFloat()
            thread.alpha = alpha + random.nextInt(-ALPHA_JITTER, ALPHA_JITTER + 1)
            canvas.drawRect(p, 0f, p + cell / 2f, size.toFloat(), thread)
            thread.alpha = alpha + random.nextInt(-ALPHA_JITTER, ALPHA_JITTER + 1)
            canvas.drawRect(0f, p, size.toFloat(), p + cell / 2f, thread)
        }
        paint = Paint().apply { shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }

    fun draw(canvas: Canvas, bounds: RectF) {
        canvas.drawRect(bounds, paint)
    }

    private companion object {
        const val CELL_DP = 2f
        const val THREADS = 16
        const val ALPHA_LIGHT = 7
        const val ALPHA_DARK = 6
        const val ALPHA_JITTER = 3
        const val SEED = 14
    }
}

/** One [Weave] per resolved theme and density. */
class WeaveCache(private val generate: (LinoTheme, Float) -> Weave = ::Weave) {
    private var current: Weave? = null
    private var key: Pair<LinoTheme, Float>? = null

    fun get(theme: LinoTheme, density: Float): Weave {
        val k = theme to density
        current?.takeIf { key == k }?.let { return it }
        return generate(theme, density).also {
            current = it
            key = k
        }
    }
}
