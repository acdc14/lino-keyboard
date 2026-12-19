package io.github.acdc14.lino.settings

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings as SystemSettings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.acdc14.lino.BuildConfig
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.learning.LearnedExport
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.learning.RoomLearnedWords
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.LinoComposeTheme
import io.github.acdc14.lino.theme.PaletteRepository
import io.github.acdc14.lino.theme.ThemeChoice

/**
 * The settings app (settings/R1), opened from the launcher and from the system keyboard settings.
 * Values are read before the first frame, so no defaults flash; each change is saved at once and
 * the keyboard applies it at its next show (settings/R4).
 */
class SettingsActivity : ComponentActivity() {
    private val layouts by lazy { LayoutRepository(AssetLayoutSource(assets)) }
    private val palettes by lazy { PaletteRepository(AssetPaletteSource(assets)) }
    private val repository by lazy { AndroidSettings.repository(this, layouts, palettes) }
    private var settings by mutableStateOf<Settings?>(null)
    private var setup by mutableStateOf(SetupState.READY)

    /** Learned words (learning/R5); the database opens only when its screen loads. */
    private val learned by lazy { LearnedWordsModel(RoomLearnedWords(LearnedWordsDatabase.get(this).words()), lifecycleScope) }

    /** Export goes only to a file the user picks in the system picker (learning/R5). */
    private val exportTo =
        registerForActivityResult(ActivityResultContracts.CreateDocument(LearnedExport.MIME)) { uri ->
            if (uri != null) learned.export { contentResolver.openOutputStream(uri, TRUNCATE) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        settings = repository.load()
        setup = AndroidSettings.setupState(this)
        val catalog = AndroidSettings.catalog(this, layouts, palettes)
        val resolver = AndroidTheme.resolver(this, palettes)
        setContent {
            val current = settings ?: return@setContent
            val theme = resolver.resolve(ThemeChoice(current.theme, current.palette), AndroidTheme.isNight(this))
            DisposableEffect(theme.isDark) {
                applyBars(theme.isDark)
                onDispose {}
            }
            LinoComposeTheme(theme) {
                SettingsScreen(
                    settings = current,
                    catalog = catalog,
                    setup = setup,
                    dark = theme.isDark,
                    version = BuildConfig.VERSION_NAME,
                    notices = ::notices,
                    licenseText = { license -> text(license.textAsset) },
                    appLicense = { text(APP_NOTICE) + "\n" + text(APP_LICENSE) },
                    onChange = ::update,
                    onEnable = { startActivity(Intent(SystemSettings.ACTION_INPUT_METHOD_SETTINGS)) },
                    onChoose = { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
                    learnedWords = learned,
                    onExport = { exportTo.launch(LearnedExport.FILE_NAME) }
                )
            }
        }
    }

    /** Transparent bars whose icons follow the resolved theme, not the system's mode (settings/R10). */
    private fun applyBars(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    /** The setup card follows the system: re-checked on resume and when the picker closes (settings/R2). */
    override fun onResume() {
        super.onResume()
        setup = AndroidSettings.setupState(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setup = AndroidSettings.setupState(this)
    }

    private fun update(next: Settings) {
        repository.save(next)
        settings = repository.load()
    }

    private fun notices(): Notices = Notices.parse(text(Notices.ASSET))

    private fun text(asset: String): String = assets.open(asset).bufferedReader().use { it.readText() }

    private companion object {
        /** Overwrite mode: an existing file the user picked is replaced, not appended to. */
        const val TRUNCATE = "wt"

        /** Lino's credit, the same as the repo's NOTICE, and the text of its license (release/R10). */
        const val APP_NOTICE = "licenses/NOTICE.txt"
        const val APP_LICENSE = "licenses/Apache-2.0.txt"
    }
}
