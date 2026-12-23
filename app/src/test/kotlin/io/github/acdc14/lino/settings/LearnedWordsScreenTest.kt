package io.github.acdc14.lino.settings

import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.theme.LinoComposeTheme
import io.github.acdc14.lino.theme.ThemeFixtures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class LearnedWordsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    /** The page over [store], with every call run at once on the calling thread. */
    private fun show(store: FakeLearnedWords): LearnedWordsModel {
        val model = LearnedWordsModel(store, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)
        rule.runOnUiThread {
            val root = rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ComposeView
            root.setContent {
                LinoComposeTheme(ThemeFixtures.theme("lino", dark = false)) {
                    LearnedWordsPage(model, { if (it == "es") "Español" else it }, onExport = {}, back = {})
                }
            }
        }
        rule.waitForIdle()
        return model
    }

    @Test
    fun `delete with undo`() {
        val store = FakeLearnedWords("Lino" to 2, "zorblat" to 3)
        show(store)
        rule.onNodeWithText("Learned words").assertIsDisplayed()
        rule.onNodeWithTag(LEARNED_COUNT_TAG).assertTextEquals("2 words")
        rule.onNodeWithContentDescription("Delete zorblat").performClick()
        rule.onNodeWithTag(LEARNED_COUNT_TAG).assertTextEquals("1 word")
        assertEquals(listOf("Lino"), store.words())
        rule.onNodeWithText("Undo").performClick()
        rule.onNodeWithText("zorblat").assertIsDisplayed()
        assertEquals(listOf("Lino", "zorblat"), store.words())
        assertEquals(3, store.count("zorblat"))

        // Dismissed without Undo: stays deleted.
        rule.onNodeWithContentDescription("Delete Lino").performClick()
        rule.mainClock.advanceTimeBy(SNACKBAR_GONE_MS)
        rule.waitForIdle()
        rule.onNodeWithText("Undo").assertDoesNotExist()
        rule.onNodeWithText("Lino").assertDoesNotExist()
        assertEquals(listOf("zorblat"), store.words())
    }

    @Test
    fun `delete all`() {
        val store = FakeLearnedWords("Lino" to 2, "zorblat" to 3)
        show(store)
        rule.onNodeWithText("Delete all").performClick()
        rule.onNode(isDialog()).assertIsDisplayed()
        // Cancel keeps everything.
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(2, store.rows.size)
        rule.onNodeWithText("Delete all").performClick()
        rule.onNodeWithText("Delete").performClick()
        assertTrue(store.rows.isEmpty())
        rule.onNodeWithText("No learned words yet. Choose Manual or Automatic in Learn new words to start.").assertIsDisplayed()
        rule.onNodeWithText("Export").assertDoesNotExist()
    }

    @Test
    fun `undo lifts the block`() {
        val store = FakeLearnedWords("zorblat" to 3)
        val before = store.rows.single()
        show(store)
        rule.onNodeWithContentDescription("Delete zorblat").performClick()
        assertNull(store.learn("es", "zorblat", 1))
        rule.onNodeWithText("Deleted “zorblat”. Typing it won’t teach it again.").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        rule.onNodeWithTag(LEARNED_DELETED_COUNT_TAG).assertDoesNotExist()
        assertEquals(before, store.rows.single())
        assertEquals(4, store.learn("es", "zorblat", 1))
    }

    @Test
    fun `delete all forgets deleted words`() {
        val store = FakeLearnedWords("Lino" to 2, "zorblat" to 3)
        show(store)
        rule.onNodeWithText("Delete all").performClick()
        rule.onNodeWithText("They are erased at once and can't be recovered.").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithContentDescription("Delete zorblat").performClick()
        rule.onNodeWithTag(LEARNED_DELETED_COUNT_TAG).assertTextEquals("1 deleted word won’t be learned again")
        rule.onNodeWithText("Delete all").performClick()
        rule.onNodeWithText("The list of words you had deleted is erased too", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Delete").performClick()
        assertEquals(0, store.total())
        assertEquals(0, store.deletedCount())
        rule.onNodeWithTag(LEARNED_DELETED_COUNT_TAG).assertDoesNotExist()
        assertEquals(1, store.learn("es", "zorblat", 1))
    }

    @Test
    fun `delete all says what it deletes`() {
        val erased = "They are erased at once and can't be recovered."
        val all = "Delete all learned words?"
        val cases =
            listOf(
                Triple(true, false, all to erased),
                Triple(
                    true,
                    true,
                    all to "$erased The list of words you had deleted is erased too, so Lino can learn those again if you type them."
                ),
                Triple(
                    false,
                    true,
                    "Delete the list of deleted words?" to
                        "Lino will no longer remember which words you deleted and can learn them again if you type them. " +
                        "This can't be undone."
                )
            )
        for ((learned, deleted, texts) in cases) {
            val store = if (learned) FakeLearnedWords("Lino" to 2) else FakeLearnedWords()
            if (deleted) store.deleted += "es" to "zorblat"
            show(store)
            rule.onNodeWithText("Delete all").performClick()
            rule.onNodeWithText(texts.first).assertIsDisplayed()
            rule.onNodeWithText(texts.second).assertIsDisplayed()
            rule.onNodeWithText("Delete").performClick()
            rule.onNode(isDialog()).assertDoesNotExist()
            assertEquals(0, store.total())
            assertEquals(0, store.deletedCount())
        }
    }

    @Test
    fun `deleted words can be forgotten with an empty list`() {
        val empty = "No learned words yet. Choose Manual or Automatic in Learn new words to start."
        val store = FakeLearnedWords("zorblat" to 3)
        show(store)
        rule.onNodeWithContentDescription("Delete zorblat").performClick()
        // The message covers the bar until it goes.
        rule.mainClock.advanceTimeBy(SNACKBAR_GONE_MS)
        rule.waitForIdle()
        rule.onNodeWithText(empty).assertIsDisplayed()
        rule.onNodeWithTag(LEARNED_DELETED_COUNT_TAG).assertTextEquals("1 deleted word won’t be learned again")
        rule.onNodeWithTag(LEARNED_COUNT_TAG).assertDoesNotExist()
        rule.onNodeWithText("Export").assertDoesNotExist()
        rule.onNodeWithText("Delete all").performClick()
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText(empty).assertIsDisplayed()
        rule.onNodeWithTag(LEARNED_DELETED_COUNT_TAG).assertDoesNotExist()
        rule.onNodeWithText("Delete all").assertDoesNotExist()
        assertEquals(0, store.deletedCount())
    }

    @Test
    fun `empty and error states`() {
        show(FakeLearnedWords())
        rule.onNodeWithText("No learned words yet. Choose Manual or Automatic in Learn new words to start.").assertIsDisplayed()

        val broken = FakeLearnedWords("Lino" to 2).apply { failing = true }
        show(broken)
        rule.onNodeWithText("Couldn't read the learned words.").assertIsDisplayed()
        broken.failing = false
        rule.onNodeWithText("Retry").performClick()
        rule.onNodeWithText("Lino").assertIsDisplayed()
    }

    @Test
    fun `scrolling loads every page`() {
        val words = (0 until 120).map { "w%03d".format(it) to 2 }.toTypedArray()
        val model = show(FakeLearnedWords(*words))
        assertEquals(LearnedWordsModel.PAGE_SIZE, model.words.size)
        rule.onNodeWithTag(LEARNED_TAG).performScrollToIndex(model.words.size)
        rule.waitForIdle()
        rule.onNodeWithTag(LEARNED_TAG).performScrollToIndex(model.words.size)
        rule.waitForIdle()
        assertEquals(words.map { it.first }, model.words.map { it.word })
        assertTrue(model.complete)
    }

    private companion object {
        /** Past a long snackbar's timeout. */
        const val SNACKBAR_GONE_MS = 15_000L
    }
}
