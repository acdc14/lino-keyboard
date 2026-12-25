package io.github.acdc14.lino.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for glide typing (061: glide/R5 AC2); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class GlideCaptureE2ETest {
    private val c = Captures()

    @After
    fun reset() = AppPrefs.of(c.context).run {
        putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)
        putString(SettingsRepository.KEY_PALETTE, "lino")
    }

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun capture(theme: String) {
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_THEME, theme)
        val settings = SettingsDriver(c.device, c.context)
        settings.open(settings.launcherIntent())
        // The row after it, so that this one is whole.
        settings.show(settings.string(R.string.SETTINGS_CURSOR_GESTURE))
        Captures.save(c.context, "settings-$theme", settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))
        for (palette in listOf("lino", "ink")) glide("$palette-$theme", theme, palette, OneHandedMode.OFF)
        glide("one-handed-$theme", theme, "lino", OneHandedMode.ON)
    }

    /** The trail of a word under the finger, then the word and its alternatives. */
    private fun glide(name: String, theme: String, palette: String, oneHanded: String) {
        c.open(theme, "es", mapOf(SettingsRepository.KEY_PALETTE to palette, OneHandedMode.KEY_ON to oneHanded))
        // The dictionary is there once it suggests something.
        c.keyboard.type("cancio")
        val suggestion = c.context.getString(R.string.SUGGESTION_LABEL, "canción")
        c.keyboard.waitKey(suggestion, shown = true, timeout = KeyboardDriver.FIRST_LOAD_MS)
        c.keyboard.tap(suggestion)
        c.keyboard.waitText("field_text", "canción ")
        c.keyboard.glide("mundo") {
            // The finger rests on the last letter: the emulator draws some frames behind it.
            SystemClock.sleep(SETTLE_MS)
            c.shot("trail-$name")
        }
        c.keyboard.waitText("field_text", "canción mundo")
        c.shot("word-$name")
    }

    private companion object {
        const val SETTLE_MS = 1_000L
    }
}
