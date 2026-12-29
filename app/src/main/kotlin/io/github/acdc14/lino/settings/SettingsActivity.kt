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
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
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
import kotlinx.coroutines.launch

/**
 * The settings app (settings/R1), opened from the launcher and from the system keyboard settings.
 * Values are read before the first frame, so no defaults flash; each change is saved at once and
 * the keyboard applies it at its next show (settings/R4), except the style screen's, which wait for
 * Save and meanwhile reach only its test field (settings/R11, R12).
 */
class SettingsActivity : ComponentActivity() {
    private val layouts by lazy { LayoutRepository(AssetLayoutSource(assets)) }
    private val palettes by lazy { PaletteRepository(AssetPaletteSource(assets)) }
    private val repository by lazy { AndroidSettings.repository(this, layouts, palettes) }
    private var settings by mutableStateOf<Settings?>(null)
    private var setup by mutableStateOf(SetupState.READY)
    private val styleModel by viewModels<StyleModel>()

    /** The style screen's changes, for tests. */
    internal val styleEditor: StyleEditor get() = checkNotNull(styleModel.editor)

    /** The style screen or its palette page is shown, and the activity is in front: only then is the temporary style published (settings/R12). */
    private var styleOpen by mutableStateOf(false)
    private var resumed by mutableStateOf(false)

    /** Whether the resolved theme is dark; null until the first frame resolves it, and the bars follow the system's mode. */
    private var barsDark: Boolean? = null

    /** Android replays the first style given on each configuration change, so it reads the theme then (settings/R10). */
    private val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { barsDark ?: AndroidTheme.isNight(this) }

    /** Learned words (learning/R5); the database opens only when its screen loads. */
    private val learned by lazy { LearnedWordsModel(RoomLearnedWords(LearnedWordsDatabase.get(this).words()), lifecycleScope) }

    /** Export goes only to a file the user picks in the system picker (learning/R5). */
    private val exportTo =
        registerForActivityResult(ActivityResultContracts.CreateDocument(LearnedExport.MIME)) { uri ->
            if (uri != null) learned.export { contentResolver.openOutputStream(uri, TRUNCATE) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyBars()
        super.onCreate(savedInstanceState)
        settings = repository.load()
        setup = AndroidSettings.setupState(this)
        val catalog = AndroidSettings.catalog(this, layouts, palettes)
        val resolver = AndroidTheme.resolver(this, palettes)
        val drawing = StyleDrawing(this, layouts, palettes)
        val editor = styleModel.editor ?: StyleEditor(checkNotNull(settings).style) { it }.also { styleModel.editor = it }
        editor.store = { style -> repository.saveStyle(style).also { settings = repository.load() } }
        lifecycleScope.launch {
            snapshotFlow { if (resumed && styleOpen) editor.draft else null }.collect(StyleSession::publish)
        }
        setContent {
            val current = settings ?: return@setContent
            // The style screen and its palette page follow the temporary style (settings/R11).
            val look = if (styleOpen) current.with(editor.draft) else current
            val theme = resolver.resolve(ThemeChoice(look.theme, look.palette), AndroidTheme.isNight(this))
            DisposableEffect(theme.isDark) {
                barsDark = theme.isDark
                applyBars()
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
                    onChange = { next -> update(current, next) },
                    onEnable = { startActivity(Intent(SystemSettings.ACTION_INPUT_METHOD_SETTINGS)) },
                    onChoose = { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
                    learnedWords = learned,
                    onExport = { exportTo.launch(LearnedExport.FILE_NAME) },
                    style = editor,
                    drawKeyboard = { frame, style -> drawing.draw(frame, style, current.languages.first()) },
                    onStylePage = { styleOpen = it }
                )
            }
        }
    }

    /** Transparent bars whose icons follow the resolved theme, not the system's mode (settings/R10). */
    private fun applyBars() = enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)

    /**
     * The setup card follows the system: re-checked on resume and when the picker closes (settings/R2). The settings
     * follow the store, which another settings screen may have changed (settings/R3, R12).
     */
    override fun onResume() {
        super.onResume()
        settings = repository.load().also { styleModel.editor?.refresh(it.style) }
        setup = AndroidSettings.setupState(this)
        resumed = true
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setup = AndroidSettings.setupState(this)
    }

    private fun update(shown: Settings, next: Settings) {
        repository.change(shown, next)
        settings = repository.load()
    }

    /** Keeps the style screen's changes across rotation and theme changes; a new process starts without them (settings/R12). */
    class StyleModel : ViewModel() {
        var editor: StyleEditor? = null

        override fun onCleared() {
            StyleSession.publish(null)
        }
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
