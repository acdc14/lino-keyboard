package io.github.acdc14.lino.theme

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import io.github.acdc14.lino.R

/** Android edges of the theme: system palettes, night flag, animator scale, palette names. */
object AndroidTheme {
    fun resolver(context: Context, palettes: PaletteCatalog) = ThemeResolver(palettes, dynamicSource(context), Build.VERSION.SDK_INT)

    fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun motion(context: Context): Motion =
        Motion(Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))

    /** Reads the system accent and neutral palettes on every call (API 31+). */
    fun dynamicSource(context: Context) = DynamicColorSource {
        if (Build.VERSION.SDK_INT < ThemeResolver.DYNAMIC_MIN_SDK) {
            null
        } else {
            SystemTonalPalettes(
                accent1 = read(context, ACCENT1),
                neutral1 = read(context, NEUTRAL1),
                neutral2 = read(context, NEUTRAL2)
            )
        }
    }

    /** Palette names are string resources looked up by the key in the palette file, so new palettes need no code. */
    @SuppressLint("DiscouragedApi")
    fun paletteName(context: Context, palette: Palette): String {
        val id = context.resources.getIdentifier(palette.nameKey, "string", context.packageName)
        return if (id != 0) context.getString(id) else palette.id
    }

    fun dynamicName(context: Context): String = context.getString(R.string.PALETTE_DYNAMIC)

    @RequiresApi(Build.VERSION_CODES.S)
    private fun read(context: Context, ids: Map<Int, Int>): Map<Int, Int> =
        DynamicToneMapping.SHADES.associateWith { context.getColor(ids.getValue(it)) }

    @RequiresApi(Build.VERSION_CODES.S)
    private val ACCENT1 =
        mapOf(
            0 to android.R.color.system_accent1_0,
            10 to android.R.color.system_accent1_10,
            50 to android.R.color.system_accent1_50,
            100 to android.R.color.system_accent1_100,
            200 to android.R.color.system_accent1_200,
            300 to android.R.color.system_accent1_300,
            400 to android.R.color.system_accent1_400,
            500 to android.R.color.system_accent1_500,
            600 to android.R.color.system_accent1_600,
            700 to android.R.color.system_accent1_700,
            800 to android.R.color.system_accent1_800,
            900 to android.R.color.system_accent1_900,
            1000 to android.R.color.system_accent1_1000
        )

    @RequiresApi(Build.VERSION_CODES.S)
    private val NEUTRAL1 =
        mapOf(
            0 to android.R.color.system_neutral1_0,
            10 to android.R.color.system_neutral1_10,
            50 to android.R.color.system_neutral1_50,
            100 to android.R.color.system_neutral1_100,
            200 to android.R.color.system_neutral1_200,
            300 to android.R.color.system_neutral1_300,
            400 to android.R.color.system_neutral1_400,
            500 to android.R.color.system_neutral1_500,
            600 to android.R.color.system_neutral1_600,
            700 to android.R.color.system_neutral1_700,
            800 to android.R.color.system_neutral1_800,
            900 to android.R.color.system_neutral1_900,
            1000 to android.R.color.system_neutral1_1000
        )

    @RequiresApi(Build.VERSION_CODES.S)
    private val NEUTRAL2 =
        mapOf(
            0 to android.R.color.system_neutral2_0,
            10 to android.R.color.system_neutral2_10,
            50 to android.R.color.system_neutral2_50,
            100 to android.R.color.system_neutral2_100,
            200 to android.R.color.system_neutral2_200,
            300 to android.R.color.system_neutral2_300,
            400 to android.R.color.system_neutral2_400,
            500 to android.R.color.system_neutral2_500,
            600 to android.R.color.system_neutral2_600,
            700 to android.R.color.system_neutral2_700,
            800 to android.R.color.system_neutral2_800,
            900 to android.R.color.system_neutral2_900,
            1000 to android.R.color.system_neutral2_1000
        )
}
