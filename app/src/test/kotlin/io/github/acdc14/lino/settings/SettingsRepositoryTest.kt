package io.github.acdc14.lino.settings

import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeMode
import java.io.File
import java.lang.reflect.Modifier
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {
    @get:Rule
    val dir = TemporaryFolder()

    private val prefs by lazy { PrefsStore(File(dir.root, "prefs.json"), Executor(Runnable::run)) }

    private fun repository(device: String = "es", palettes: Set<String> = setOf("lino", "graphite")) =
        SettingsRepository(prefs, listOf("en", "es"), { device }, "en") { it in palettes }

    @Test
    fun defaults() {
        assertEquals(Settings(languages = listOf("es")), repository(device = "es").load())
        assertEquals(Settings(languages = listOf("en")), repository(device = "de").load())
        val defaults = repository().load()
        assertEquals(ThemeMode.SYSTEM, defaults.theme)
        assertEquals("lino", defaults.palette)
        assertEquals(Override.SYSTEM, defaults.sound)
        assertEquals(Override.SYSTEM, defaults.vibration)
        assertEquals(Intensity.MEDIUM, defaults.intensity)
        assertEquals(
            listOf(true, true, true, false),
            listOf(defaults.keyPopup, defaults.autoCaps, defaults.doubleSpace, defaults.numberRow)
        )
        assertEquals(RowPitch.NORMAL, defaults.height)
        assertEquals(LongPressDelay.NORMAL, defaults.longPressDelay)
    }

    @Test
    fun `gesture defaults`() {
        val defaults = repository().load()
        assertEquals(true, defaults.cursorGesture)
        assertEquals(false, defaults.deleteGesture)
    }

    @Test
    fun `autocorrect off by default`() {
        assertEquals(false, repository().load().autocorrect)
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `always suggestions off by default`() {
        assertEquals(false, repository().load().alwaysSuggestions)
        prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true")
        assertEquals(true, repository().load().alwaysSuggestions)
        prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(false, repository().load().alwaysSuggestions)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `offensive words off by default`() {
        assertEquals(false, repository().load().offensiveWords)
        prefs.putString(SettingsRepository.KEY_OFFENSIVE_WORDS, "true")
        assertEquals(true, repository().load().offensiveWords)
        prefs.putString(SettingsRepository.KEY_OFFENSIVE_WORDS, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(false, repository().load().offensiveWords)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `glide typing on by default`() {
        assertEquals(true, repository().load().glideTyping)
        prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "false")
        assertEquals(false, repository().load().glideTyping)
        prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(true, repository().load().glideTyping)
        assertEquals(true, repository().load().autocorrect)
        // Stored by a version without the setting: on.
        val old = File(dir.root, "old.json").apply { writeText("""{"version": 2, "values": {"autocorrect": "true"}}""") }
        val updated = SettingsRepository(PrefsStore(old, Executor(Runnable::run)), listOf("en", "es"), { "es" }, "en") { true }
        assertEquals(true, updated.load().glideTyping)
    }

    @Test
    fun `clipboard history off by default`() {
        assertEquals(false, repository().load().clipboardHistory)
        prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        assertEquals(true, repository().load().clipboardHistory)
        prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(false, repository().load().clipboardHistory)
        assertEquals(true, repository().load().autocorrect)
        // Stored by a version without the setting: still off.
        val old = File(dir.root, "old.json").apply { writeText("""{"version": 2, "values": {"autocorrect": "true"}}""") }
        val updated = SettingsRepository(PrefsStore(old, Executor(Runnable::run)), listOf("en", "es"), { "es" }, "en") { true }
        assertEquals(false, updated.load().clipboardHistory)
    }

    @Test
    fun `invalid value falls back per key`() {
        prefs.putString(SettingsRepository.KEY_THEME, "neon")
        prefs.putString(SettingsRepository.KEY_PALETTE, "dynamic")
        prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "yes")
        prefs.putString(SettingsRepository.KEY_LANGUAGES, "xx")
        prefs.putString(SettingsRepository.KEY_HEIGHT, "high")
        prefs.putString(SettingsRepository.KEY_SOUND, "off")
        prefs.putString(SettingsRepository.KEY_LEARNING, "always")
        val loaded = repository().load()
        assertEquals(LearningMode.OFF, loaded.learning)
        assertEquals(ThemeMode.SYSTEM, loaded.theme)
        // Dynamic isn't offered here (below API 31): Lino.
        assertEquals("lino", loaded.palette)
        assertEquals(false, loaded.numberRow)
        assertEquals(listOf("es"), loaded.languages)
        // Valid keys are kept.
        assertEquals(RowPitch.HIGH, loaded.height)
        assertEquals(Override.OFF, loaded.sound)
    }

    @Test
    fun `height names map to the new scale`() {
        assertEquals(54f, repository().load().height.pitchDp)
        for ((name, pitch) in listOf("low" to 48f, "normal" to 54f, "high" to 60f)) {
            prefs.putString(SettingsRepository.KEY_HEIGHT, name)
            assertEquals(name, pitch, repository().load().height.pitchDp)
            assertEquals(name, prefs.string(SettingsRepository.KEY_HEIGHT))
        }
        prefs.putString(SettingsRepository.KEY_HEIGHT, "huge")
        assertEquals(RowPitch.NORMAL, repository().load().height)
    }

    @Test
    fun `untouched settings are not stored`() {
        val repo = repository()
        repo.save(repo.load().copy(numberRow = true))
        assertNull(prefs.string(SettingsRepository.KEY_LANGUAGES))
        assertNull(prefs.string(SettingsRepository.KEY_THEME))
        assertEquals("true", prefs.string(SettingsRepository.KEY_NUMBER_ROW))
        repo.save(repo.load().copy(languages = listOf("es", "en"), palette = "graphite"))
        assertEquals(Settings(languages = listOf("es", "en"), palette = "graphite", numberRow = true), repo.load())
    }

    @Test
    fun `back to letters on by default`() {
        assertEquals(true, repository().load().backToLetters)
        prefs.putString(SettingsRepository.KEY_BACK_TO_LETTERS, "false")
        assertEquals(false, repository().load().backToLetters)
        prefs.putString(SettingsRepository.KEY_BACK_TO_LETTERS, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(true, repository().load().backToLetters)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `accents first by default`() {
        assertEquals(LongPressFirst.ACCENTS, repository().load().longPressFirst)
        prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers")
        assertEquals(LongPressFirst.NUMBERS, repository().load().longPressFirst)
        prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(LongPressFirst.ACCENTS, repository().load().longPressFirst)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `key hints on by default`() {
        assertEquals(true, repository().load().keyHints)
        prefs.putString(SettingsRepository.KEY_HINTS, "false")
        assertEquals(false, repository().load().keyHints)
        prefs.putString(SettingsRepository.KEY_HINTS, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(true, repository().load().keyHints)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `linen texture on by default`() {
        assertEquals(true, repository().load().linenTexture)
        prefs.putString(SettingsRepository.KEY_LINEN_TEXTURE, "false")
        assertEquals(false, repository().load().linenTexture)
        prefs.putString(SettingsRepository.KEY_LINEN_TEXTURE, "garbage")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        assertEquals(true, repository().load().linenTexture)
        assertEquals(true, repository().load().autocorrect)
    }

    @Test
    fun `side margins default to none`() {
        assertEquals(SideMargin.NONE, repository().load().sideMargin)
        for (margin in listOf(SideMargin.SMALL, SideMargin.MEDIUM, SideMargin.LARGE)) {
            prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, margin.name.lowercase())
            assertEquals(margin, repository().load().sideMargin)
        }
        prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, "garbage")
        prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "true")
        assertEquals(SideMargin.NONE, repository().load().sideMargin)
        assertEquals(true, repository().load().numberRow)
        repository().save(repository().load().copy(sideMargin = SideMargin.MEDIUM))
        assertEquals("medium", prefs.string(SettingsRepository.KEY_SIDE_MARGIN))
    }

    /** Every setting, each with a change from its default. */
    private val changes: List<(Settings) -> Settings> = listOf(
        { it.copy(languages = listOf("en")) },
        { it.copy(theme = ThemeMode.DARK) },
        { it.copy(palette = "graphite") },
        { it.copy(linenTexture = false) },
        { it.copy(sound = Override.ON) },
        { it.copy(vibration = Override.ON) },
        { it.copy(intensity = Intensity.STRONG) },
        { it.copy(keyPopup = false) },
        { it.copy(keyHints = false) },
        { it.copy(autoCaps = false) },
        { it.copy(autocorrect = true) },
        { it.copy(offensiveWords = true) },
        { it.copy(alwaysSuggestions = true) },
        { it.copy(doubleSpace = false) },
        { it.copy(backToLetters = false) },
        { it.copy(numberRow = true) },
        { it.copy(longPressFirst = LongPressFirst.entries.last()) },
        { it.copy(glideTyping = false) },
        { it.copy(cursorGesture = false) },
        { it.copy(deleteGesture = true) },
        { it.copy(height = RowPitch.HIGH) },
        { it.copy(sideMargin = SideMargin.LARGE) },
        { it.copy(longPressDelay = LongPressDelay.LONG) },
        { it.copy(learning = LearningMode.AUTOMATIC) },
        { it.copy(clipboardHistory = true) }
    )

    @Test
    fun `each change writes one key`() {
        val fields = Settings::class.java.declaredFields.count { !Modifier.isStatic(it.modifiers) }
        assertEquals("a setting is missing from the list", fields, changes.size)
        val repository = repository()
        val shown = repository.load()
        // Every other key is different in the store by the time the user touches one.
        val stored = changes.fold(shown) { settings, change -> change(settings) }
        for ((i, change) in changes.withIndex()) {
            repository.save(stored)
            assertEquals("setting $i is stored", stored, repository.load())
            repository.change(change(shown), shown)
            val expected = changes.filterIndexed { j, _ -> j != i }.fold(shown) { settings, other -> other(settings) }
            assertEquals("setting $i alone changes", expected, repository.load())
        }
    }

    @Test
    fun `every setting survives a save and reload`() {
        val defaults = repository().load()
        val changed = changes.fold(defaults) { settings, change -> change(settings) }
        for (field in Settings::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }) {
            field.isAccessible = true
            assertNotEquals("${field.name} is left at its default", field.get(defaults), field.get(changed))
        }
        repository().save(changed)
        val reopened = PrefsStore(File(dir.root, "prefs.json"), Executor(Runnable::run))
        assertEquals(changed, SettingsRepository(reopened, listOf("en", "es"), { "es" }, "en") { true }.load())
    }
}
