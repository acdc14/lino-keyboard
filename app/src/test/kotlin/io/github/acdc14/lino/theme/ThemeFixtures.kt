package io.github.acdc14.lino.theme

import java.io.File
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Palette files from a folder; tests point it at the shipped assets or a temp copy. */
class DirPaletteSource(private val dir: File) : PaletteSource {
    override fun list() = dir.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".json") }.sorted()

    override fun read(name: String) = File(dir, name).takeIf { it.exists() }?.readText()
}

object ThemeFixtures {
    val ASSETS = File("src/main/assets/palettes")

    fun shippedRepository(log: (String) -> Unit = {}) = PaletteRepository(DirPaletteSource(ASSETS), log)

    /** A shipped palette resolved in light or dark. */
    fun theme(id: String, dark: Boolean) = ThemeResolver(shippedRepository(), { null }, sdkInt = 36)
        .resolve(ThemeChoice(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, id), dark)

    fun palette(
        id: String,
        nameKey: String = "PALETTE_${id.uppercase()}",
        light: Map<String, String> = lino("light"),
        dark: Map<String, String> = lino("dark")
    ): String {
        fun obj(m: Map<String, String>) = m.entries.joinToString(",", "{", "}") { "\"${it.key}\":\"${it.value}\"" }
        return """{"id":"$id","name":"$nameKey","light":${obj(light)},"dark":${obj(dark)}}"""
    }

    /** Lino's values from the shipped file, as raw strings. */
    fun lino(mode: String): Map<String, String> {
        val text = File(ASSETS, "lino.json").readText()
        val block = Regex("\"$mode\"\\s*:\\s*\\{([^}]*)}").find(text)!!.groupValues[1]
        return Regex("\"(\\w+)\"\\s*:\\s*\"(#[0-9A-Fa-f]{6})\"").findAll(block).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private val SHADES = listOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)

    /**
     * Fake system palettes in the shape Android produces: each shade has a fixed CIELAB lightness
     * (tone), so contrast depends on the shade, not the hue.
     */
    fun systemPalettes(hue: Double, accentChroma: Double) = SystemTonalPalettes(
        accent1 = tonal(hue, accentChroma),
        neutral1 = tonal(hue, NEUTRAL1_CHROMA),
        neutral2 = tonal(hue, NEUTRAL2_CHROMA)
    )

    private const val NEUTRAL1_CHROMA = 4.0
    private const val NEUTRAL2_CHROMA = 8.0

    private fun tone(shade: Int) = when (shade) {
        0 -> 100.0
        10 -> 99.0
        50 -> 95.0
        else -> 100.0 - shade / 10.0
    }

    private fun tonal(hue: Double, chroma: Double) = SHADES.associateWith { lab(tone(it), hue, chroma) }

    /** CIELAB (D65) → sRGB, reducing chroma until the color is in gamut. */
    private fun lab(l: Double, hueDeg: Double, chroma: Double): Int {
        var c = chroma
        while (true) {
            val h = Math.toRadians(hueDeg)
            val rgb = labToRgb(l, c * cos(h), c * sin(h))
            if (rgb != null || c <= 0) return rgb ?: labToRgb(l, 0.0, 0.0)!!
            c -= 1
        }
    }

    private fun labToRgb(l: Double, a: Double, b: Double): Int? {
        val fy = (l + 16) / 116
        val fx = fy + a / 500
        val fz = fy - b / 200
        fun inv(t: Double) = if (t.pow(3) > 0.008856) t.pow(3) else (t - 16.0 / 116) / 7.787
        val x = 0.95047 * inv(fx)
        val y = 1.0 * inv(fy)
        val z = 1.08883 * inv(fz)
        val lin =
            doubleArrayOf(
                3.2406 * x - 1.5372 * y - 0.4986 * z,
                -0.9689 * x + 1.8758 * y + 0.0415 * z,
                0.0557 * x - 0.2040 * y + 1.0570 * z
            )
        if (lin.any { it < -0.001 || it > 1.001 }) return null
        val ch =
            lin.map {
                val v = it.coerceIn(0.0, 1.0)
                val s = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
                (s * 255).roundToInt()
            }
        return (0xFF shl 24) or (ch[0] shl 16) or (ch[1] shl 8) or ch[2]
    }
}
