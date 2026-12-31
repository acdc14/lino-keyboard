package io.github.acdc14.lino.e2e

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Rect
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify recordings of popups and panels as they leave (086: theme/R7 AC12); see [Captures]. Invented texts only. */
@RunWith(AndroidJUnit4::class)
class MotionCaptureE2ETest {
    private val c = Captures()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @After
    fun reset() = instrumentation.runOnMainSync {
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
    }

    @Test
    fun linoLight() = record("lino", "light")

    @Test
    fun linoDark() = record("lino", "dark")

    @Test
    fun inkLight() = record("ink", "light")

    @Test
    fun inkDark() = record("ink", "dark")

    private fun text(id: Int) = appLocalized(c.context).getString(id)

    private fun pause() = SystemClock.sleep(PAUSE_MS)

    /** The keys of [word], looked up before typing it: looking takes longer than a person. */
    private fun type(word: String, between: Long) {
        val keys: List<Rect> = word.map { c.keyboard.key(it.toString()) }
        for (key in keys) {
            c.device.click(key.centerX(), key.centerY())
            SystemClock.sleep(between)
        }
    }

    private fun record(palette: String, theme: String) {
        val prefs =
            mapOf(
                OneHandedMode.KEY_ON to OneHandedMode.OFF,
                SettingsRepository.KEY_PALETTE to palette,
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_SIDE_MARGIN to "none",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                SettingsRepository.KEY_CLIPBOARD_HISTORY to "true"
            )
        c.open(theme, "es", prefs)
        instrumentation.runOnMainSync {
            c.context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", COPY))
        }
        val recording = instrumentation.uiAutomation
            .executeShellCommand("screenrecord --bit-rate 16000000 --time-limit $RECORD_S /data/local/tmp/motion-$palette-$theme.mp4")
        try {
            pause()
            type("q", PAUSE_MS)
            type("hola", SLOW_MS)
            pause()
            type("hola", FAST_MS)
            pause()
            c.keyboard.hold("e")
            pause()
            c.keyboard.tap(text(R.string.KEY_EMOJI))
            c.keyboard.waitKey(text(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
            pause()
            c.keyboard.tap(text(R.string.KEY_LETTERS))
            c.keyboard.waitKey("q", shown = true)
            pause()
            repeat(2) { round ->
                c.keyboard.choose(",", text(R.string.SHORTCUT_CLIPBOARD))
                c.keyboard.waitKey(ClipboardPanelView.oneLine(COPY), shown = true)
                pause()
                if (round == 0) c.keyboard.tap(text(R.string.KEY_LETTERS)) else c.keyboard.tap(ClipboardPanelView.oneLine(COPY))
                c.keyboard.waitKey("q", shown = true)
                pause()
            }
            SystemClock.sleep(RECORD_S * 1000L - TAKES_MS)
        } finally {
            // The recording ends at its time limit; the descriptor closes when it does.
            recording.close()
        }
    }

    private companion object {
        const val COPY = "Nos vemos el martes"
        const val RECORD_S = 30

        /** What the steps take, more or less: the rest is left for the recording to end. */
        const val TAKES_MS = 18_000L
        const val PAUSE_MS = 700L
        const val SLOW_MS = 300L
        const val FAST_MS = 20L
    }
}
