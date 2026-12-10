package io.github.acdc14.lino.theme

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Maps the token model to Material 3: color scheme, type scale (serif headings) and shapes. */
object ComposeTheme {
    fun colorScheme(theme: LinoTheme): ColorScheme {
        val c = theme.colors
        fun color(role: ColorRole) = Color(c[role])
        val base = if (theme.isDark) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = color(ColorRole.ACCENT),
            onPrimary = color(ColorRole.ON_ACCENT),
            primaryContainer = color(ColorRole.KEY_PRESSED),
            onPrimaryContainer = color(ColorRole.TEXT),
            secondary = color(ColorRole.ACCENT),
            onSecondary = color(ColorRole.ON_ACCENT),
            secondaryContainer = color(ColorRole.KEY_PRESSED),
            onSecondaryContainer = color(ColorRole.TEXT),
            tertiary = color(ColorRole.ACCENT),
            onTertiary = color(ColorRole.ON_ACCENT),
            tertiaryContainer = color(ColorRole.KEY_PRESSED),
            onTertiaryContainer = color(ColorRole.TEXT),
            surfaceTint = color(ColorRole.ACCENT),
            background = color(ColorRole.APP_BACKGROUND),
            onBackground = color(ColorRole.TEXT),
            surface = color(ColorRole.CARD),
            onSurface = color(ColorRole.TEXT),
            surfaceVariant = color(ColorRole.FUNCTION_KEY),
            onSurfaceVariant = color(ColorRole.SECONDARY_TEXT),
            surfaceContainerLowest = color(ColorRole.APP_BACKGROUND),
            surfaceContainerLow = color(ColorRole.CARD),
            surfaceContainer = color(ColorRole.CARD),
            surfaceContainerHigh = color(ColorRole.POPUP_SURFACE),
            surfaceContainerHighest = color(ColorRole.POPUP_SURFACE),
            outline = color(ColorRole.SECONDARY_TEXT),
            outlineVariant = color(ColorRole.FUNCTION_KEY)
        )
    }

    val typography: Typography =
        Typography().let { t ->
            t.copy(
                displayLarge = t.displayLarge.copy(fontFamily = FontFamily.Serif),
                displayMedium = t.displayMedium.copy(fontFamily = FontFamily.Serif),
                displaySmall = t.displaySmall.copy(fontFamily = FontFamily.Serif),
                headlineLarge = t.headlineLarge.copy(fontFamily = FontFamily.Serif),
                headlineMedium = t.headlineMedium.copy(fontFamily = FontFamily.Serif),
                headlineSmall = t.headlineSmall.copy(fontFamily = FontFamily.Serif),
                titleLarge = t.titleLarge.copy(fontFamily = FontFamily.Serif)
            )
        }

    val shapes =
        Shapes(
            extraSmall = RoundedCornerShape(Radius.KEY.dp),
            small = RoundedCornerShape(Radius.KEY.dp),
            medium = RoundedCornerShape(Radius.POPUP.dp),
            large = RoundedCornerShape(Radius.CARD.dp),
            extraLarge = RoundedCornerShape(Radius.CARD.dp)
        )

    fun easing(e: Easing) = CubicBezierEasing(e.x1, e.y1, e.x2, e.y2)
}

/** Settings theme. Dynamic uses Compose's dynamic schemes (decisions.md); everything else maps the tokens. */
@Composable
fun LinoComposeTheme(theme: LinoTheme, content: @Composable () -> Unit) {
    val scheme =
        if (theme.paletteId == ThemeChoice.DYNAMIC_ID && Build.VERSION.SDK_INT >= ThemeResolver.DYNAMIC_MIN_SDK) {
            val context = LocalContext.current
            if (theme.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            ComposeTheme.colorScheme(theme)
        }
    MaterialTheme(colorScheme = scheme, typography = ComposeTheme.typography, shapes = ComposeTheme.shapes, content = content)
}
