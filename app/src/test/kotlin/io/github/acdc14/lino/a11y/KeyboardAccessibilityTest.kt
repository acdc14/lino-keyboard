package io.github.acdc14.lino.a11y

import android.graphics.Canvas
import android.graphics.Rect
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ALTERNATIVE_ID
import io.github.acdc14.lino.ime.AndroidAudioOutputs
import io.github.acdc14.lino.ime.AudioOutputs
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.DockSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.AudioDeviceInfoBuilder

@RunWith(RobolectricTestRunner::class)
class KeyboardAccessibilityTest {
    private fun labels(ime: ImeHarness): Map<Key.Type, String> {
        val provider = ime.view.accessibilityNodeProvider
        val keys = ime.view.frame!!.keys
        val byType = HashMap<Key.Type, String>()
        keys.indices.forEach { i ->
            val label = provider.createAccessibilityNodeInfo(i)!!.contentDescription?.toString().orEmpty()
            assertTrue("key $i (${keys[i].key.type}) has no label", label.isNotBlank())
            if (keys[i].key.type != Key.Type.CHARACTER) byType[keys[i].key.type] = label
        }
        return byType
    }

    @Test
    fun `every key has a label`() {
        RuntimeEnvironment.setQualifiers("en")
        assertEquals(
            mapOf(
                Key.Type.SHIFT to "Shift",
                Key.Type.DELETE to "Delete",
                Key.Type.SPACE to "Space",
                Key.Type.ENTER to "Enter",
                Key.Type.LAYER to "Symbols",
                Key.Type.EMOJI to "Emoji"
            ),
            labels(ImeHarness())
        )
        RuntimeEnvironment.setQualifiers("es")
        val es = ImeHarness()
        assertEquals("es", es.view.keyboardLayout!!.language)
        assertEquals(
            mapOf(
                Key.Type.SHIFT to "Mayúsculas",
                Key.Type.DELETE to "Borrar",
                Key.Type.SPACE to "Espacio",
                Key.Type.ENTER to "Intro",
                Key.Type.LAYER to "Símbolos",
                Key.Type.EMOJI to "Emoji"
            ),
            labels(es)
        )
        assertEquals(es.view.frame!!.keys.size, es.view.accessibilityNodeProvider.createAccessibilityNodeInfo(-1)!!.childCount)
    }

    @Test
    fun `accessibility click types key`() {
        val ime = ImeHarness()
        val provider = ime.view.accessibilityNodeProvider
        assertTrue(provider.performAction(ime.index("a"), AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("a", ime.text)
    }

    @Test
    fun `a fade has no nodes`() {
        /** The nodes of every view that shows and the events sent, after each popup and panel leaves. */
        fun read(scale: Float): List<List<String>> {
            ImeHarness.animations(scale)
            val rig = ClipboardRig()
            val ime = rig.ime
            rig.copy("uno")
            shadowOf(ime.service.getSystemService(AccessibilityManager::class.java)).setEnabled(true)
            val events = mutableListOf<AccessibilityEvent>()
            val parent =
                object : FrameLayout(ime.service) {
                    override fun requestSendAccessibilityEvent(child: View, event: AccessibilityEvent): Boolean {
                        events += AccessibilityEvent.obtain(event)
                        return true
                    }
                }
            parent.addView(ime.frame)
            val steps =
                listOf<() -> Unit>(
                    { ime.tap("q") },
                    { ime.chooseHeld("e") },
                    { ime.openEmoji() },
                    { ime.tapPanel(EmojiPanelView.Kind.LETTERS) },
                    { rig.openPanel() },
                    { rig.tap(ClipboardPanelView.Kind.LETTERS) }
                )
            return steps.map { step ->
                events.clear()
                step()
                ime.frame.draw(Canvas())
                assertEquals(scale > 0f, ime.view.popupLeaving || ime.frame.swapping)
                // Not isShown: the frame is in no window.
                val shown = (0 until ime.frame.childCount).map(ime.frame::getChildAt).filter { it.visibility == View.VISIBLE }
                val views = shown.filter { it.accessibilityNodeProvider != null }
                views.flatMap { Nodes(it).labels } + events.map { "${it.eventType} ${it.contentChangeTypes} ${it.text}" }
            }
        }
        val still = read(0f)
        assertTrue(still.all { it.isNotEmpty() })
        assertEquals(still, read(1f))
    }

    @Test
    fun `shift state is announced`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        ime.tap(Key.Type.SHIFT)
        assertEquals("Bloqueo de mayúsculas activado", ime.announcements.last())
        ime.tap(Key.Type.SHIFT)
        assertEquals("Mayúsculas desactivadas", ime.announcements.last())
    }

    @Test
    fun `language switch is announced`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.swipeSpace(ime.view.width / 4f)
        assertEquals("English", ime.announcements.last())
    }

    @Test
    fun `symbol pages have labels`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        ime.tapLabel("?123")
        assertEquals(
            mapOf(
                Key.Type.DELETE to "Borrar",
                Key.Type.SPACE to "Espacio",
                Key.Type.ENTER to "Intro",
                Key.Type.LAYER to "Letras",
                Key.Type.EMOJI to "Emoji"
            ),
            labels(ime)
        )
        val provider = ime.view.accessibilityNodeProvider
        assertEquals("Más símbolos", provider.createAccessibilityNodeInfo(ime.indexOfLabel("=\\<"))!!.contentDescription)
    }

    @Test
    fun `alternatives reachable by long click`() {
        val ime = ImeHarness()
        val provider = ime.view.accessibilityNodeProvider
        val e = ime.index("e")
        val node = provider.createAccessibilityNodeInfo(e)!!
        assertTrue(node.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK))
        assertFalse(
            provider.createAccessibilityNodeInfo(
                ime.index("s")
            )!!.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
        )
        assertTrue(provider.performAction(e, AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
        val root = provider.createAccessibilityNodeInfo(View.NO_ID)!!
        val keys = ime.view.frame!!.keys.size
        assertEquals(keys + 5, root.childCount)
        val labels = (0 until 5).map { provider.createAccessibilityNodeInfo(ALTERNATIVE_ID + it)!!.contentDescription.toString() }
        assertEquals(listOf("é", "3", "è", "ë", "ê"), labels)
        val acute = ALTERNATIVE_ID + labels.indexOf("é")
        assertTrue(provider.performAction(acute, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("é", ime.text)
        assertFalse(ime.view.longPress.isOpen)
        assertEquals(keys, provider.createAccessibilityNodeInfo(View.NO_ID)!!.childCount)
    }

    @Test
    fun `comma shortcuts reachable by long click`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness()
        val provider = ime.view.accessibilityNodeProvider
        val comma = ime.index(",")
        assertTrue(
            provider.createAccessibilityNodeInfo(comma)!!.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
        )
        val before = ime.view.keyboardLayout!!.language
        assertTrue(provider.performAction(comma, AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
        val labels = (0 until 2).map { provider.createAccessibilityNodeInfo(ALTERNATIVE_ID + it)!!.contentDescription.toString() }
        assertEquals(listOf("Cambiar idioma", "Ajustes de Lino Keyboard"), labels)
        assertTrue(provider.performAction(ALTERNATIVE_ID, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertTrue(ime.view.keyboardLayout!!.language != before)
        assertEquals("", ime.text)
    }

    @Test
    fun `space offers the next language action`() {
        RuntimeEnvironment.setQualifiers("en")
        fun space(ime: ImeHarness) = node(ime, ime.index(Key.Type.SPACE)).actionList

        fun pick(ime: ImeHarness) = space(ime).single { it.id == AccessibilityNodeInfo.ACTION_LONG_CLICK }.label.toString()
        val email = field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        for (info in listOf(ImeHarness.textField(), email, password())) {
            for (layer in listOf(Layer.LETTERS, Layer.SYMBOLS)) {
                val ime =
                    ImeHarness(info) {
                        touchExploration = { true }
                        prefs.putString(LinoInputMethodService.KEY_LANGUAGE, "es")
                    }
                ime.view.layer = layer
                assertEquals("es", ime.view.keyboardLayout!!.language)
                assertEquals("Next language: English", space(ime).single { it.id == R.id.action_next_language }.label.toString())
                assertEquals("Choose keyboard", pick(ime))
                val provider = ime.view.accessibilityNodeProvider
                assertTrue(provider.performAction(ime.index(Key.Type.SPACE), R.id.action_next_language, null))
                assertEquals("en", ime.view.keyboardLayout!!.language)
                assertEquals("", ime.text)
                assertFalse("only on space", provider.performAction(ime.index("."), R.id.action_next_language, null))
            }
        }
        val single = ImeHarness(languages = listOf("es")) { touchExploration = { true } }
        assertTrue(space(single).none { it.id == R.id.action_next_language })
        assertFalse(
            single.view.accessibilityNodeProvider.performAction(single.index(Key.Type.SPACE), R.id.action_next_language, null)
        )
        assertEquals("Choose keyboard", pick(single))
    }

    @Test
    fun `currency key is labeled`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = ImeHarness { region = { "ES" } }
        ime.tapLabel("?123")
        assertEquals("Euro", node(ime, ime.index("€")).contentDescription)
        ime.tapLabel("=\\<")
        assertEquals("Dólar", node(ime, ime.index("$")).contentDescription)
        assertEquals("Libra", node(ime, ime.index("£")).contentDescription)
    }

    private val passwordTypes =
        listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        )

    private fun field(type: Int) = EditorInfo().apply { inputType = type }

    private fun password() = field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)

    private fun node(ime: ImeHarness, i: Int) = ime.view.accessibilityNodeProvider.createAccessibilityNodeInfo(i)!!

    /** Every accessibility event the keyboard asks to send, as text. */
    private fun recordEvents(ime: ImeHarness): MutableList<String> {
        val events = mutableListOf<String>()
        shadowOf(ime.view.context.getSystemService(AccessibilityManager::class.java)).setEnabled(true)
        // A view group forwards events only when it has a parent itself.
        FrameLayout(ime.view.context).addView(ime.frame)
        ime.frame.accessibilityDelegate =
            object : View.AccessibilityDelegate() {
                override fun onRequestSendAccessibilityEvent(host: ViewGroup, child: View, event: AccessibilityEvent): Boolean {
                    events += "${event.contentDescription} ${event.text}"
                    return false
                }
            }
        return events
    }

    @Test
    fun `password field obscures character keys`() {
        for ((qualifier, word, names) in listOf(
            Triple("en", "Dot", listOf("Shift", "Delete", "Space")),
            Triple("es", "Punto", listOf("Mayúsculas", "Borrar", "Espacio"))
        )) {
            RuntimeEnvironment.setQualifiers(qualifier)
            for (type in passwordTypes) {
                val ime = ImeHarness(field(type))
                val keys = ime.view.frame!!.keys
                val labels = HashMap<Key.Type, String>()
                keys.indices.forEach { i ->
                    val info = node(ime, i)
                    val key = keys[i].key
                    if (key.type == Key.Type.CHARACTER) {
                        assertEquals("$qualifier $type '${key.output}'", word, info.contentDescription)
                        assertFalse("$qualifier $type '${key.output}'", info.text?.contains(key.output) == true)
                    } else {
                        labels[key.type] = info.contentDescription.toString()
                    }
                }
                val expected = listOf(Key.Type.SHIFT, Key.Type.DELETE, Key.Type.SPACE).zip(names).filter { it.first in labels }
                expected.forEach { (type2, name) -> assertEquals("$qualifier $type", name, labels[type2]) }
                assertTrue("$qualifier $type Enter named", labels[Key.Type.ENTER]?.isNotBlank() == true)
            }
        }
    }

    @Test
    fun `obscured key still types`() {
        val ime = ImeHarness(password())
        val events = recordEvents(ime)
        val provider = ime.view.accessibilityNodeProvider
        val a = ime.index("a")
        assertTrue(provider.performAction(a, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
        assertTrue(provider.performAction(a, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("a", ime.text)
        assertTrue(events.isNotEmpty())
        assertTrue(events.joinToString(), events.none { Regex("\\ba\\b").containsMatchIn(it) })
        assertTrue(ime.announcements.none { Regex("\\ba\\b").containsMatchIn(it) })
    }

    @Test
    fun `labels restored after leaving password field`() {
        RuntimeEnvironment.setQualifiers("en")
        val ime = ImeHarness(password())
        assertEquals("Dot", node(ime, ime.index("a")).contentDescription)
        ime.setting(SettingsRepository.KEY_POPUP, "true", ImeHarness.textField())
        assertEquals("a", node(ime, ime.index("a")).contentDescription)
    }

    @Test
    fun `password keys spoken with headset`() {
        RuntimeEnvironment.setQualifiers("en")
        val withHeadset = ImeHarness(password()) { headset = { true } }
        assertEquals("a", node(withHeadset, withHeadset.index("a")).contentDescription)
        val speaker = ImeHarness(password()) { headset = { false } }
        assertEquals("Dot", node(speaker, speaker.index("a")).contentDescription)
        // The deprecated "speak passwords" setting, forced on since API 26, doesn't unmask keys.
        Settings.Secure.putInt(RuntimeEnvironment.getApplication().contentResolver, "speak_password", 1)
        val setting = ImeHarness(password())
        assertEquals("Dot", node(setting, setting.index("a")).contentDescription)
    }

    @Test
    fun `headphones hint announced once`() {
        RuntimeEnvironment.setQualifiers("en")
        val hint = "Connect headphones to hear password keys spoken aloud."
        val ime = ImeHarness(password())
        assertEquals(listOf(hint), ime.announcements)
        ime.tap("a")
        ime.tap("b")
        assertEquals(listOf(hint), ime.announcements)
        val withHeadset = ImeHarness(password()) { headset = { true } }
        assertTrue(withHeadset.announcements.none { it == hint })
    }

    @Test
    fun `correction is announced`() {
        for ((qualifiers, expected) in listOf("en" to "Corrected to the", "es" to "Corregido a the")) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            val ime = SuggestFixtures.harness(language = "en") { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
            ime.type("teh")
            ime.idle()
            ime.tap(Key.Type.SPACE)
            assertEquals(expected, ime.announcements.last())
        }
    }

    @Test
    fun `suggestions are labeled`() {
        for ((qualifiers, prefix) in listOf("es" to "Sugerencia: ", "en" to "Suggestion: ")) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            val ime = SuggestFixtures.harness()
            ime.type("cancio")
            ime.idle()
            val provider = ime.frame.strip.accessibilityNodeProvider
            val labels = (0 until 3).map { provider.createAccessibilityNodeInfo(it)!!.contentDescription.toString() }
            assertEquals(listOf("cancio", "canción", "canciones").map { prefix + it }, labels)
            assertTrue(provider.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertEquals("canción ", ime.text)
            // A suggested correction reads like any suggestion, and nothing is announced (suggestions/R12).
            val typo = SuggestFixtures.harness()
            typo.type("cancoin")
            typo.idle()
            assertEquals(
                prefix + "canción",
                typo.frame.strip.accessibilityNodeProvider.createAccessibilityNodeInfo(1)!!.contentDescription.toString()
            )
            assertTrue(typo.announcements.isEmpty())
        }
    }

    @Test
    fun `manual add is labeled and announced`() {
        val texts =
            mapOf(
                "en" to
                    listOf(
                        "Add zorblat to learned words",
                        "zorblat added to learned words",
                        "Remove zorblat from learned words",
                        "zorblat removed from learned words"
                    ),
                "es" to listOf(
                    "Añadir zorblat a las palabras aprendidas",
                    "zorblat añadida a las palabras aprendidas",
                    "Quitar zorblat de las palabras aprendidas",
                    "zorblat quitada de las palabras aprendidas"
                )
            )
        for ((qualifiers, expected) in texts) {
            val (add, added, remove, removed) = expected
            RuntimeEnvironment.setQualifiers(qualifiers)
            val store = FakeLearnedWords()
            val ime =
                SuggestFixtures.harness {
                    learnedStore = { store }
                    prefs.putString(SettingsRepository.KEY_LEARNING, "manual")
                }
            ime.type("zorblat")
            ime.idle()
            val provider = ime.frame.strip.accessibilityNodeProvider
            assertEquals(add, provider.createAccessibilityNodeInfo(1)!!.contentDescription.toString())
            // TalkBack's long-press on the typed word adds it too, and says so.
            val typed = provider.createAccessibilityNodeInfo(0)!!
            val longClick = typed.actionList.first { it.id == AccessibilityNodeInfo.ACTION_LONG_CLICK }
            assertEquals(add, longClick.label.toString())
            assertTrue(provider.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
            ime.idle()
            assertEquals(added, ime.announcements.last())
            assertEquals(remove, provider.createAccessibilityNodeInfo(1)!!.contentDescription.toString())
            assertTrue(provider.performAction(0, AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
            ime.idle()
            assertEquals(removed, ime.announcements.last())
            assertTrue(store.rows.isEmpty())
        }
    }

    @Test
    fun `emoji suggestion is labeled`() {
        RuntimeEnvironment.setQualifiers("es")
        val ime = SuggestFixtures.harness()
        ime.type("kitty")
        ime.idle()
        val provider = ime.frame.strip.accessibilityNodeProvider
        val id = (0..3).single { provider.createAccessibilityNodeInfo(it)?.contentDescription?.startsWith("Emoji") == true }
        assertEquals("Emoji: cara de gato", provider.createAccessibilityNodeInfo(id)!!.contentDescription.toString())
        assertTrue(provider.performAction(id, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals("🐱 ", ime.text)
    }

    @Test
    fun `blank strip exposes no nodes`() {
        RuntimeEnvironment.setQualifiers("en")
        val ime = SuggestFixtures.harness()
        val strip = ime.frame.strip
        assertEquals(View.VISIBLE, strip.visibility)
        val provider = strip.accessibilityNodeProvider
        assertEquals(0, provider.createAccessibilityNodeInfo(View.NO_ID)!!.childCount)
        for (i in 0..3) assertNull(provider.createAccessibilityNodeInfo(i))
        // A tap on it does nothing, and it is the keyboard's: touches reach the app only above contentTop.
        assertEquals(strip.top, ime.frame.contentTop)
        val down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, strip.width / 2f, strip.top + strip.height / 2f, 0)
        assertTrue(ime.frame.dispatchTouchEvent(down))
        down.recycle()
        ime.tapIn(ime.frame, strip.width / 2f, strip.top + strip.height / 2f)
        assertEquals("", ime.text)
        ime.type("cancio")
        ime.idle()
        assertEquals("Suggestion: canción", provider.createAccessibilityNodeInfo(1)!!.contentDescription.toString())
        assertTrue(ime.announcements.toString(), ime.announcements.isEmpty())
    }

    @Test
    fun `number row nodes on symbols`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        ime.tapLabel("?123")
        for (page in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
            if (page == Layer.SYMBOLS_2) ime.tapLabel("=\\<")
            assertEquals(page, ime.view.layer)
            val provider = ime.view.accessibilityNodeProvider
            val location = IntArray(2)
            ime.view.getLocationOnScreen(location)
            for (digit in (0..9).map(Int::toString)) {
                val i = ime.index(digit)
                val bounds = Rect()
                val expected = Rect()
                provider.createAccessibilityNodeInfo(i)!!.getBoundsInScreen(bounds)
                ime.view.frame!!.keys[i].hit.roundOut(expected)
                expected.offset(location[0], location[1])
                assertEquals("$page $digit", expected, bounds)
                assertTrue("$page $digit in the number row", i < ime.view.numberRowKeys())
            }
        }
        // A layout without a second symbols page leaves the row empty, with no node over it.
        ime.view.keyboardLayout = FieldLayouts.withNumberRow(LayoutFixtures.ONE_SYMBOLS_PAGE, on = true)
        ime.view.layer = Layer.SYMBOLS
        ImeHarness.layOut(ime.frame)
        val frame = ime.view.frame!!
        val provider = ime.view.accessibilityNodeProvider
        val bounds = Rect()
        val expected = Rect()
        val location = IntArray(2)
        ime.view.getLocationOnScreen(location)
        val freedBottom = frame.keys.minOf { it.hit.top }
        assertTrue(freedBottom > frame.top)
        frame.keys.indices.forEach { i ->
            provider.createAccessibilityNodeInfo(i)!!.getBoundsInScreen(bounds)
            frame.keys[i].hit.roundOut(expected)
            expected.offset(location[0], location[1])
            assertEquals("key $i", expected, bounds)
            assertTrue("key $i $bounds in the freed row", bounds.top >= location[1] + freedBottom.toInt())
        }
    }

    @Test
    fun `automatic return is announced`() {
        RuntimeEnvironment.setQualifiers("en")
        for (exploring in listOf(true, false)) {
            val ime = ImeHarness { touchExploration = { exploring } }
            ime.tapLabel("?123")
            ime.chooseHeld("?")
            assertEquals("¿", ime.text)
            assertEquals(if (exploring) listOf("Letters") else emptyList(), ime.announcements)
        }
    }

    private fun items(ime: ImeHarness) = ime.view.longPress.items.indices.map {
        node(ime, ALTERNATIVE_ID + it).contentDescription.toString()
    }

    private fun longClick(ime: ImeHarness, output: String) =
        ime.view.accessibilityNodeProvider.performAction(ime.index(output), AccessibilityNodeInfo.ACTION_LONG_CLICK, null)

    private fun clickItem(ime: ImeHarness, i: Int) =
        ime.view.accessibilityNodeProvider.performAction(ALTERNATIVE_ID + i, AccessibilityNodeInfo.ACTION_CLICK, null)

    @Test
    fun `password field obscures alternatives`() {
        RuntimeEnvironment.setQualifiers("en")
        for (type in passwordTypes.filter { it and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT }) {
            for ((first, second) in listOf("accents" to "3", "numbers" to "é")) {
                val ime = ImeHarness(field(type)) { prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, first) }
                val events = recordEvents(ime)
                for (output in listOf("q", "e")) {
                    assertTrue(longClick(ime, output))
                    for (i in ime.view.longPress.items.indices) {
                        ime.view.accessibilityNodeProvider.performAction(
                            ALTERNATIVE_ID + i,
                            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,
                            null
                        )
                    }
                    assertEquals(List(if (output == "q") 1 else 5) { "Dot" }, items(ime))
                }
                assertTrue(events.isNotEmpty())
                assertTrue(events.joinToString(), events.none { Regex("[éèëê0-9]").containsMatchIn(it) })
                assertTrue(clickItem(ime, 1))
                assertEquals(second, ime.text)
            }
        }
        val headset =
            ImeHarness(password()) {
                headset = { true }
                prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "accents")
            }
        for (ime in listOf(headset, ImeHarness())) {
            longClick(ime, "e")
            assertEquals(listOf("é", "3"), items(ime).take(2))
        }
        // The comma's shortcuts keep their names.
        val ime = ImeHarness(password())
        longClick(ime, ",")
        assertEquals(listOf("Switch language", "Lino Keyboard settings", "One-handed mode"), items(ime))
    }

    @Test
    fun `digits reachable by long click`() {
        val ime = ImeHarness()
        assertEquals("q", node(ime, ime.index("q")).contentDescription)
        assertTrue(longClick(ime, "q"))
        assertEquals(listOf("1"), items(ime))
        assertTrue(clickItem(ime, 0))
        assertEquals("1", ime.text)
        longClick(ime, "e")
        assertEquals(listOf("é", "3", "è", "ë", "ê"), items(ime))
        ime.setting(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers")
        longClick(ime, "e")
        assertEquals(listOf("3", "é", "è", "ë", "ê"), items(ime))
    }

    @Test
    fun `hints are not read`() {
        for (type in listOf(InputType.TYPE_CLASS_TEXT, InputType.TYPE_CLASS_PHONE)) {
            val ime = ImeHarness(field(type))
            for (layer in Layer.entries) {
                ime.view.layer = layer
                val keys = ime.view.frame!!.keys
                for (i in keys.indices) {
                    if (ime.view.shownHint(i) == null) continue
                    assertEquals(ime.view.describe(keys[i].key), node(ime, i).contentDescription)
                    assertFalse(node(ime, i).contentDescription.contains(ime.view.shownHint(i)!!))
                }
            }
        }
    }

    @Test
    fun `no nodes in the side margins`() {
        val ime = SuggestFixtures.harness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val width = ime.frame.width
        val m = ime.view.frame!!.insets.left
        assertTrue(m > 0f)
        val rect = Rect()

        fun check(where: String, view: View, count: Int? = null) {
            val nodes = Nodes(view)
            val children = nodes.ids
            count?.let { assertEquals(where, it, children.size) }
            assertTrue(where, children.isNotEmpty())
            val location = IntArray(2).also(view::getLocationOnScreen)
            for (i in children) {
                nodes.find(i)!!.getBoundsInScreen(rect)
                rect.offset(-location[0], -location[1])
                assertTrue("$where $i $rect", rect.left >= m - 1f && rect.right <= width - m + 1f)
            }
        }
        for (layer in Layer.entries) {
            ime.view.layer = layer
            check("keys $layer", ime.view, ime.view.frame!!.keys.size)
            // Exploring a margin finds no key.
            for (key in ime.view.frame!!.keys) {
                assertEquals(-1, ime.view.frame!!.keyAt(m / 2, key.hit.centerY()))
                assertEquals(-1, ime.view.frame!!.keyAt(width - m / 2, key.hit.centerY()))
            }
        }
        ime.view.layer = Layer.LETTERS
        ime.type("pizza")
        ime.idle()
        check("strip", ime.frame.strip)
        ime.openEmoji()
        check("panel", ime.frame.panel)
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("cara")
        check("search", ime.frame.search)
    }

    @Test
    fun `one-handed nodes and announcements`() {
        RuntimeEnvironment.setQualifiers("en")
        for (side in DockSide.entries) {
            val ime = SuggestFixtures.harness()
            ime.oneHanded(side)
            val insets = ime.view.frame!!.insets
            val rect = Rect()

            fun check(where: String, view: View) {
                val nodes = Nodes(view)
                val children = nodes.ids
                assertTrue(where, children.isNotEmpty())
                val location = IntArray(2).also(view::getLocationOnScreen)
                for (i in children) {
                    nodes.find(i)!!.getBoundsInScreen(rect)
                    rect.offset(-location[0], -location[1])
                    assertTrue("$where $i $rect", rect.left >= insets.left - 1f && rect.right <= view.width - insets.right + 1f)
                }
            }
            check("keys", ime.view)
            ime.type("pizza")
            ime.idle()
            check("strip", ime.frame.strip)
            ime.openEmoji()
            check("panel", ime.frame.panel)

            val buttons = ime.frame.sideStrip.accessibilityNodeProvider
            fun label(i: Int) = buttons.createAccessibilityNodeInfo(i)!!.contentDescription
            assertEquals(2, buttons.createAccessibilityNodeInfo(-1)!!.childCount)
            assertEquals("Move keyboard to the ${side.other.name.lowercase()}", label(0))
            assertEquals("Full-size keyboard", label(1))
            assertTrue(buttons.performAction(0, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertEquals("Keyboard on the ${side.other.name.lowercase()}", ime.announcements.last())
            assertEquals("Move keyboard to the ${side.name.lowercase()}", label(0))
            assertTrue(buttons.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertEquals("Full-size keyboard", ime.announcements.last())
            ime.idle()
            assertEquals(View.GONE, ime.frame.sideStrip.visibility)
        }
    }

    @Test
    fun `clipboard panel nodes`() {
        for ((qualifiers, expected) in mapOf(
            "en" to
                listOf(
                    "Clipboard",
                    "Delete dos",
                    "Clear clipboard history",
                    "Undo",
                    "Text deleted",
                    "Restored",
                    "Clipboard history cleared"
                ),
            "es" to
                listOf(
                    "Portapapeles",
                    "Borrar dos",
                    "Borrar el historial del portapapeles",
                    "Deshacer",
                    "Texto borrado",
                    "Recuperado",
                    "Historial del portapapeles borrado"
                )
        )) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            val (name, deleteDos, clear, undo, deleted) = expected
            val rig = ClipboardRig()
            val ime = rig.ime
            rig.copy("uno\nmás", "dos")
            rig.openPanel()
            assertEquals(name, ime.announcements.last())
            val nodes = Nodes(ime.frame.clipboard)
            fun labels() = nodes.labels
            fun click(label: String) = assertTrue(label, nodes.click(nodes.one(label)))
            assertEquals(listOf("dos", deleteDos, "uno más"), labels().take(3))
            click(deleteDos)
            assertEquals(deleted, ime.announcements.last())
            assertFalse(deleteDos in labels())
            click(undo)
            assertEquals(expected[5], ime.announcements.last())
            assertEquals("dos", labels().first())
            click(clear)
            assertEquals(expected[6], ime.announcements.last())
            click(undo)
            // No copied text is announced by itself.
            assertTrue(ime.announcements.none { "dos" in it || "uno" in it })
            click("uno más")
            assertEquals("uno\nmás", ime.text)
        }
    }

    @Test
    fun `clear clipboard without holding`() {
        val rig = ClipboardRig(language = "en")
        val manager = rig.ime.service.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setTouchExplorationEnabled(true)
        rig.copy("uno", "dos")
        rig.openPanel()
        clearsWithoutHolding(rig.ime, rig.ime.frame.clipboard, "Clear clipboard history") { rig.texts }
    }

    @Test
    fun `a field change drops the explored key`() {
        val ime = ImeHarness(languages = listOf("es"))
        val manager = ime.service.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setTouchExplorationEnabled(true)
        fun hover(action: Int, x: Float, y: Float) {
            val event = MotionEvent.obtain(0L, 0L, action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            ime.view.dispatchGenericMotionEvent(event)
            event.recycle()
        }
        // The same page: the explored character still types on lift.
        val (ax, ay) = ime.center("a")
        hover(MotionEvent.ACTION_HOVER_ENTER, ax, ay)
        ime.service.onStartInputView(ImeHarness.textField(), false)
        hover(MotionEvent.ACTION_HOVER_EXIT, ax, ay)
        assertEquals("a", ime.text)

        ime.clear()
        ime.tapLabel("?123")
        val (x, y) = ime.center("?")
        hover(MotionEvent.ACTION_HOVER_ENTER, x, y)
        ime.service.onStartInputView(ImeHarness.textField(), false)
        hover(MotionEvent.ACTION_HOVER_EXIT, x, y)
        assertEquals("", ime.text)
    }

    /** The device's outputs: whether a private one is [connected], and who listens. */
    private class FakeOutputs(var connected: Boolean) : AudioOutputs {
        var listener: (() -> Unit)? = null

        override fun start(onChange: () -> Unit) {
            listener = onChange
        }

        override fun stop() {
            listener = null
        }

        fun connect(value: Boolean) {
            connected = value
            listener?.invoke()
        }
    }

    private fun with(outputs: FakeOutputs, info: EditorInfo = password()) = ImeHarness(info) {
        headset = { outputs.connected }
        newOutputs = { outputs }
    }

    private val hint = "Connect headphones to hear password keys spoken aloud."

    @Test
    fun `password labels follow the headphones`() {
        RuntimeEnvironment.setQualifiers("en")
        val outputs = FakeOutputs(connected = true)
        val ime = with(outputs)
        val events = recordEvents(ime)
        val named = ime.view.frame!!.keys.indices.map { node(ime, it).contentDescription.toString() }
        assertTrue("a" in named)
        repeat(2) {
            outputs.connect(false)
            ime.view.frame!!.keys.forEachIndexed { i, placed ->
                assertEquals(if (placed.key.type == Key.Type.CHARACTER) "Dot" else named[i], node(ime, i).contentDescription.toString())
            }
            events.clear()
            ime.view.accessibilityNodeProvider.performAction(ime.index("a"), AccessibilityNodeInfo.ACTION_CLICK, null)
            assertTrue(events.joinToString(), events.isNotEmpty() && events.all { it.startsWith("Dot") })
            outputs.connect(true)
            assertEquals(named, ime.view.frame!!.keys.indices.map { node(ime, it).contentDescription.toString() })
        }
    }

    @Test
    fun `an open popup is obscured too`() {
        RuntimeEnvironment.setQualifiers("en")
        val outputs = FakeOutputs(connected = true)
        val ime = with(outputs)
        shadowOf(ime.view.context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        val events = recordEvents(ime)
        longClick(ime, "e")
        val named = items(ime)
        assertTrue("$named", "é" in named)
        val hover = { output: String ->
            val (x, y) = ime.center(output)
            val event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_HOVER_MOVE, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            ime.view.dispatchGenericMotionEvent(event)
            event.recycle()
        }
        hover("g")
        assertTrue(events.joinToString(), events.last().startsWith("g"))
        events.clear()
        outputs.connect(false)
        assertEquals(named.map { "Dot" }, items(ime))
        hover("h")
        val spoken = events.filterNot { it.startsWith("null") }
        assertTrue(spoken.joinToString(), spoken.isNotEmpty() && spoken.all { it.startsWith("Dot") })
    }

    @Test
    fun `headphones hint is said once`() {
        RuntimeEnvironment.setQualifiers("en")
        for (connected in listOf(false, true)) {
            val outputs = FakeOutputs(connected)
            val ime = with(outputs)
            assertEquals(if (connected) 0 else 1, ime.announcements.count { it == hint })
            repeat(2) {
                outputs.connect(true)
                outputs.connect(false)
            }
            assertEquals("entered connected $connected", 1, ime.announcements.count { it == hint })
        }
    }

    @Test
    fun `outputs matter only in password fields`() {
        RuntimeEnvironment.setQualifiers("en")
        val outputs = FakeOutputs(connected = true)
        val ime = with(outputs, ImeHarness.textField())
        assertNull("listening in a text field", outputs.listener)
        outputs.connect(false)
        assertEquals("a", node(ime, ime.index("a")).contentDescription)
        // Each way out of a password field stops listening.
        val ways =
            listOf<() -> Unit>(
                { ime.newField(ImeHarness.textField()) },
                { ime.service.onFinishInputView(false) },
                { ime.service.onDestroy() }
            )
        for (leave in ways) {
            outputs.connected = true
            ime.newField(password())
            assertTrue("listening in the password field", outputs.listener != null)
            val late = outputs.listener
            leave()
            assertNull(outputs.listener)
            ime.announcements.clear()
            outputs.connected = false
            late?.invoke()
            assertEquals(emptyList<String>(), ime.announcements)
        }
    }

    @Test
    fun `the system tells about outputs until stopped`() {
        val audio = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)
        val outputs = AndroidAudioOutputs(audio)
        var changes = 0
        outputs.start { changes++ }
        shadowOf(Looper.getMainLooper()).idle()
        val before = changes
        val headphones = AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES).build()
        shadowOf(audio).addOutputDevice(headphones, true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before + 1, changes)
        shadowOf(audio).removeOutputDevice(headphones, true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before + 2, changes)
        outputs.stop()
        shadowOf(audio).addOutputDevice(headphones, true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(before + 2, changes)
    }

    @Test
    fun `suggestions are found by touch`() {
        RuntimeEnvironment.setQualifiers("en")
        fun ImeHarness.explore(vararg points: Pair<Float, Float>, lift: Boolean = true) {
            val actions = listOf(MotionEvent.ACTION_HOVER_ENTER) + List(points.size - 1) { MotionEvent.ACTION_HOVER_MOVE }
            val steps = points.zip(actions) + if (lift) listOf(points.last() to MotionEvent.ACTION_HOVER_EXIT) else emptyList()
            for ((at, action) in steps) {
                val event = MotionEvent.obtain(0L, 0L, action, at.first, at.second, 0)
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                frame.dispatchGenericMotionEvent(event)
                event.recycle()
            }
        }

        fun exploring(ime: ImeHarness) {
            shadowOf(ime.view.context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        }
        val ime = SuggestFixtures.harness()
        exploring(ime)
        val events = recordEvents(ime)
        ime.type("cancio")
        ime.idle()
        val slots = (0 until 3).map { i -> ime.frame.strip.slot(i).let { it.centerX() to ime.frame.strip.top + it.centerY() } }
        val q = ime.centerInFrame("q")
        for ((slot, word) in slots.zip(listOf("cancio", "canción", "canciones"))) {
            events.clear()
            // From the keys to the strip and back: each one's node is read.
            ime.explore(q, slot, q, lift = false)
            val read = events.filterNot { it.startsWith("null") }.map { it.substringBefore(' ') }
            assertTrue(events.joinToString(), events.any { "Suggestion: $word" in it })
            // Entered, left and entered again.
            assertEquals("$read", 3, read.count { it == "q" })
            ime.explore(q, 0f to ime.frame.height + 1f)
        }
        assertEquals("cancio", ime.text)
        ime.explore(q, slots[1])
        assertEquals("canción ", ime.text)
        assertTrue(ime.frame.strip.accessibilityNodeProvider.performAction(0, AccessibilityNodeInfo.ACTION_CLICK, null).not())

        val searching = ImeHarness(languages = listOf("en")).apply {
            openEmoji()
            tapPanel(EmojiPanelView.Kind.SEARCH)
            type("cat")
        }
        exploring(searching)
        val heard = recordEvents(searching)
        val search = searching.frame.search
        val (emoji, cell) = search.resultCells().first()
        val result = cell.centerX() to search.top + cell.centerY()
        searching.explore(searching.centerInFrame("q"), search.width / 2f to search.top + 1f, result)
        assertTrue(heard.joinToString(), heard.any { it.startsWith("cat") })
        assertEquals(emoji, searching.text)
    }
}
