package io.github.acdc14.lino.settings

import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import io.github.acdc14.lino.theme.LinoComposeTheme
import io.github.acdc14.lino.theme.ThemeFixtures

/** The settings screen over fake catalogs, with its state held here as the activity would hold it. */
class ScreenFixture(
    var settings: Settings = Settings(languages = listOf("es")),
    catalog: SettingsCatalog = catalog(),
    setup: SetupState = SetupState.READY
) {
    var setup by mutableStateOf(setup)
    var catalog by mutableStateOf(catalog)
    private var state by mutableStateOf(settings)
    var enables = 0
    var chooses = 0

    /** Every Save of the style screen, in order (settings/R11). */
    val styleSaves = mutableListOf<Style>()

    /** The style screen's changes, as the activity's ViewModel would keep them. */
    val style = StyleEditor(settings.style) { saved ->
        styleSaves += saved
        this.settings = this.settings.with(saved)
        state = this.settings
        saved
    }

    /** Lino is active by default: the style screen shows its test field (settings/R13). */
    var drawn: Style? = null
    var stylePage = false

    /** Shows other settings and catalog in the same content (a test sets content once). */
    fun replace(settings: Settings, catalog: SettingsCatalog = this.catalog) {
        this.settings = settings
        state = settings
        this.catalog = catalog
    }

    /** Replaces the activity's content: it has set its own, so the rule's setContent can't be used. */
    fun show(rule: AndroidComposeTestRule<ActivityScenarioRule<SettingsActivity>, SettingsActivity>) {
        rule.runOnUiThread { content(rule.activity) }
        rule.waitForIdle()
    }

    private fun content(activity: SettingsActivity) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ComposeView
        root.setContent {
            LinoComposeTheme(ThemeFixtures.theme("lino", dark = false)) {
                SettingsScreen(
                    settings = state,
                    catalog = catalog,
                    setup = setup,
                    dark = false,
                    version = "1.0",
                    notices = { Notices(emptyMap(), emptyList()) },
                    licenseText = { "" },
                    appLicense = { "" },
                    onChange = {
                        state = it
                        settings = it
                    },
                    onEnable = { enables++ },
                    onChoose = { chooses++ },
                    style = style,
                    drawKeyboard = { _, s -> drawn = s },
                    onStylePage = { stylePage = it }
                )
            }
        }
    }

    companion object {
        fun languages(count: Int): List<LanguageOption> = listOf(LanguageOption("es", "Español"), LanguageOption("en", "English")) +
            (3..count).map { LanguageOption("l$it", "Language $it") }

        fun palettes(count: Int): List<PaletteOption> = (1..count).map { i ->
            val base = ThemeFixtures.theme("lino", dark = false).colors
            PaletteOption(
                if (i ==
                    1
                ) {
                    "lino"
                } else {
                    "p$i"
                },
                if (i == 1) "Lino" else "Palette $i",
                base,
                ThemeFixtures.theme("lino", dark = true).colors
            )
        }

        fun catalog(languages: Int = 2, palettes: Int = 5) = SettingsCatalog(languages(languages), palettes(palettes))
    }
}
