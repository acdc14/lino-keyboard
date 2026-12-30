package io.github.acdc14.lino.settings

import android.app.LocaleManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.provider.Settings as SystemSettings
import android.view.inputmethod.InputMethodManager
import io.github.acdc14.lino.ime.namedString
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.Palette
import io.github.acdc14.lino.theme.PaletteCatalog
import io.github.acdc14.lino.theme.ThemeChoice
import io.github.acdc14.lino.theme.ThemeMode
import io.github.acdc14.lino.theme.ThemeResolver

/** Android edges of the settings, shared by the keyboard and the settings screen. */
object AndroidSettings {
    /** The phone's languages, not the one chosen for Lino in the system's per-app setting, which API 33 brought: null before. */
    fun phoneLocales(context: Context): LocaleList? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java)?.systemLocales?.takeUnless { it.isEmpty }
    } else {
        null
    }

    /** The phone's first language (languages/R1), from [phone] or else the resources. */
    fun deviceLanguage(context: Context, phone: LocaleList? = phoneLocales(context)): String =
        (phone ?: context.resources.configuration.locales)[0].language

    fun repository(
        context: Context,
        layouts: LayoutRepository,
        palettes: PaletteCatalog,
        phone: () -> LocaleList? = { phoneLocales(context) }
    ) = SettingsRepository(
        AppPrefs.of(context),
        layouts.languages.filter { layouts.find(it) != null },
        { deviceLanguage(context, phone()) },
        layouts.fallback.language
    ) { it in paletteIds(palettes) }

    /** Palettes this device can show: Lino (the default) first, the other palette files, and dynamic on API 31+ (settings/R3 AC4). */
    fun paletteIds(palettes: PaletteCatalog, sdkInt: Int = Build.VERSION.SDK_INT): List<String> =
        palettes.all.map { it.id }.sortedBy { it != Palette.LINO_ID } +
            listOfNotNull(ThemeChoice.DYNAMIC_ID.takeIf { sdkInt >= ThemeResolver.DYNAMIC_MIN_SDK })

    fun catalog(context: Context, layouts: LayoutRepository, palettes: PaletteCatalog): SettingsCatalog {
        val languages =
            layouts.languages.mapNotNull { code ->
                layouts.find(code)?.let { LanguageOption(code, context.namedString(it.nameKey) ?: code) }
            }
        val resolver = AndroidTheme.resolver(context, palettes)
        val options =
            paletteIds(palettes).map { id ->
                val name = palettes.find(id)?.let { AndroidTheme.paletteName(context, it) } ?: AndroidTheme.dynamicName(context)
                PaletteOption(
                    id,
                    name,
                    resolver.resolve(ThemeChoice(ThemeMode.LIGHT, id), isNight = false).colors,
                    resolver.resolve(ThemeChoice(ThemeMode.DARK, id), isNight = true).colors
                )
            }
        return SettingsCatalog(languages, options)
    }

    /** Whether Lino is enabled, and whether it is the keyboard in use (settings/R2). */
    fun setupState(context: Context): SetupState {
        val imm = context.getSystemService(InputMethodManager::class.java)
        val enabled = imm?.enabledInputMethodList.orEmpty().any { it.packageName == context.packageName }
        val current = SystemSettings.Secure.getString(context.contentResolver, SystemSettings.Secure.DEFAULT_INPUT_METHOD)
        val inUse = current?.let(ComponentName::unflattenFromString)?.packageName == context.packageName
        return SetupState.of(enabled, inUse)
    }
}
