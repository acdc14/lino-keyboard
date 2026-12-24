package io.github.acdc14.lino.clipboard

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.util.ReflectionHelpers

/** clipboard/R1: what joins the history, through the real service. */
@RunWith(RobolectricTestRunner::class)
class ClipboardCaptureTest {
    private fun field(type: Int, options: Int = 0) = EditorInfo().apply {
        inputType = type
        imeOptions = options
    }

    private val text = InputType.TYPE_CLASS_TEXT

    /** Every field nothing is kept from. */
    private val guarded =
        listOf(
            field(text or InputType.TYPE_TEXT_VARIATION_PASSWORD),
            field(text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD),
            field(text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD),
            field(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD),
            field(text, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        )

    /** The focus moves to [info] with the keyboard hidden. */
    private fun ClipboardRig.focus(info: EditorInfo) {
        ime.service.onFinishInputView(false)
        ime.service.onFinishInput()
        ime.service.onStartInput(info, false)
    }

    @Test
    fun `keeps copied text newest first`() {
        val on = ClipboardRig()
        on.copy("uno", "dos")
        assertEquals(listOf("dos", "uno"), on.texts)
        // The system may announce the same copy twice.
        val reads = on.clips.reads
        on.clips.announce()
        assertEquals(reads, on.clips.reads)
        // Email and web address fields turn learning off, not this.
        on.ime.newField(field(text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        on.copy("tres")
        assertEquals(listOf("tres", "dos", "uno"), on.texts)
    }

    @Test
    fun `nothing is read while off`() {
        val off = ClipboardRig(on = false)
        off.copy("uno")
        assertFalse(off.clips.listening)
        assertEquals(0, off.clips.reads)
        assertEquals(emptyList<String>(), off.texts)
    }

    @Test
    fun `sensitive clips are never read`() {
        // The mark counts on every version, not only from the one that has a constant for it.
        val current = Build.VERSION.SDK_INT
        try {
            for (sdk in listOf(Build.VERSION_CODES.Q, current)) {
                ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk)
                assertSensitiveSkipped("API $sdk")
            }
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", current)
        }
    }

    private fun assertSensitiveSkipped(where: String) {
        val rig = ClipboardRig()
        rig.ime.advance(1)
        rig.clips.copy("secreto", sensitive = true)
        assertEquals(where, 0, rig.clips.reads)
        assertEquals(where, emptyList<String>(), rig.texts)
        // A mark that isn't a plain yes or no can't be told: skipped too.
        val odd = ClipData.newPlainText("", "secreto")
        odd.description.extras = PersistableBundle().apply { putString(ClipboardCapture.SENSITIVE, "yes") }
        rig.ime.advance(1)
        rig.clips.copy(odd)
        assertEquals(where, 0, rig.clips.reads)
        rig.ime.advance(1)
        rig.clips.copy("normal", sensitive = false)
        assertEquals(where, listOf("normal"), rig.texts)
        rig.history.erase()
    }

    @Test
    fun `nothing kept from password or private fields`() {
        for (info in guarded) {
            for (open in listOf(true, false)) {
                val rig = ClipboardRig()
                val where = "${info.inputType} ${info.imeOptions} open=$open"
                if (open) rig.ime.newField(info) else rig.focus(info)
                rig.copy("secreto")
                assertEquals(where, 0, rig.clips.reads)
                assertEquals(where, emptyList<String>(), rig.texts)
                rig.ime.advance(1)
                if (open) rig.ime.newField(ImeHarness.textField()) else rig.focus(ImeHarness.textField())
                rig.copy("normal")
                assertEquals(where, listOf("normal"), rig.texts)
                rig.history.erase()
            }
        }
    }

    @Test
    fun `late notice from a password field`() {
        for (info in guarded) {
            val rig = ClipboardRig()
            rig.ime.newField(info)
            rig.ime.advance(2_000)
            rig.clips.copy("secreto", silent = true)
            rig.ime.advance(50)
            rig.ime.newField(ImeHarness.textField())
            rig.ime.advance(50)
            rig.clips.announce()
            assertEquals(0, rig.clips.reads)
            assertEquals(emptyList<String>(), rig.texts)
        }
        // The focus itself reported late: a copy just before a password field was heard of is skipped.
        val rig = ClipboardRig()
        rig.ime.advance(2_000)
        rig.clips.copy("secreto", silent = true)
        rig.ime.advance(100)
        rig.ime.newField(guarded.first())
        rig.clips.announce()
        assertEquals(emptyList<String>(), rig.texts)
    }

    @Test
    fun `nothing kept while locked`() {
        var locked = true
        val rig = ClipboardRig { keyguardLocked = { locked } }
        rig.copy("secreto")
        assertEquals(0, rig.clips.reads)
        locked = false
        rig.copy("normal")
        assertEquals(listOf("normal"), rig.texts)
    }

    @Test
    fun `a clip from the future is not kept`() {
        val rig = ClipboardRig()
        rig.ime.advance(5_000)
        rig.clips.copy("uno", silent = true)
        // The date set back before the notice: the time of the copy can't be told.
        rig.dateShift = -1_000
        rig.clips.announce()
        assertEquals(emptyList<String>(), rig.texts)
    }

    @Test
    fun `only plain text within the limit`() {
        val rig = ClipboardRig()
        val resolver = rig.ime.service.contentResolver
        val uri = Uri.parse("content://io.github.acdc14.lino.test/secret")
        val skipped =
            listOf(
                ClipData.newUri(resolver, "", uri),
                ClipData.newIntent("", Intent(Intent.ACTION_VIEW, uri)),
                // Text by its type, content by its item.
                ClipData("", arrayOf("text/plain"), ClipData.Item(uri)),
                ClipData.newPlainText("", ""),
                ClipData.newPlainText("", " \n\t "),
                ClipData.newPlainText("", "a".repeat(10_001))
            )
        val log = shadowOf(resolver)
        val opened = log.registerInputStreamSupplierCounter(uri)
        for (clip in skipped) {
            rig.ime.advance(1)
            rig.clips.copy(clip)
            assertEquals("${clip.description}", emptyList<String>(), rig.texts)
        }
        assertEquals("no content opened", 0, opened())
        val longest = "a".repeat(10_000)
        rig.ime.advance(1)
        rig.clips.copy(longest)
        assertEquals(listOf(longest), rig.texts)
        // The first item only.
        rig.ime.advance(1)
        rig.clips.copy(ClipData.newPlainText("", "uno").apply { addItem(ClipData.Item("dos")) })
        assertEquals("uno", rig.texts.first())
    }

    private fun ShadowContentResolver.registerInputStreamSupplierCounter(uri: Uri): () -> Int {
        var count = 0
        registerInputStreamSupplier(uri) {
            count++
            "secreto".byteInputStream()
        }
        return { count }
    }

    @Test
    fun `earlier clip is not imported`() {
        // On the clipboard before the service started; some systems announce it again.
        val started = ClipboardRig(before = { copy("antes") })
        started.ime.advance(1)
        started.clips.announce()
        assertEquals(0, started.clips.reads)
        assertEquals(emptyList<String>(), started.texts)

        val turnedOn = ClipboardRig(on = false)
        turnedOn.copy("antes")
        turnedOn.ime.advance(1)
        turnedOn.ime.setting(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        turnedOn.clips.announce()
        assertEquals(0, turnedOn.clips.reads)
        turnedOn.copy("uno")
        assertEquals(listOf("uno"), turnedOn.texts)
    }

    @Test
    fun `turning off erases at once`() {
        val rig = ClipboardRig()
        rig.copy("uno", "dos")
        rig.openPanel()
        rig.tap(ClipboardPanelView.Kind.REMOVE, "uno")
        // Only the setting changes: the keyboard isn't shown again.
        rig.ime.service.prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
        assertEquals(emptyList<String>(), rig.texts)
        assertFalse(rig.history.canUndo)
        assertFalse(rig.clips.listening)
        assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
        assertTrue(rig.ime.frame.clipboard.items.isEmpty())
        rig.copy("tres")
        rig.ime.setting(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        assertEquals(emptyList<String>(), rig.texts)
    }

    @Test
    fun `changing the date does not lengthen the hour`() {
        val rig = ClipboardRig()
        rig.copy("uno")
        rig.dateShift = -24 * ClipboardHistory.LIFETIME_MS
        rig.ime.advance(ClipboardHistory.LIFETIME_MS - 1_000)
        assertEquals(listOf("uno"), rig.texts)
        rig.ime.advance(1_000)
        assertEquals(emptyList<String>(), rig.texts)
    }

    @Test
    fun `a stopped service listens no more`() {
        val rig = ClipboardRig()
        rig.copy("uno")
        rig.ime.service.onDestroy()
        assertFalse(rig.clips.listening)
        // The process lives on, and so does what it holds.
        assertEquals(listOf("uno"), rig.texts)
    }
}
