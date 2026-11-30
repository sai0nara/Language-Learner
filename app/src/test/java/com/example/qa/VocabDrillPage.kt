package com.example.qa

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.robolectric.shadows.ShadowLooper

/**
 * Page Object encapsulating Compose UI selectors, actions, and assertions
 * for [com.example.ui.screens.VocabDrillScreen].
 */
class VocabDrillPage(private val composeRule: ComposeContentTestRule) {

    fun tapTrainTab(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("tab_vocab_train").performClick()
        composeRule.waitForIdle()
    }

    fun tapDictionaryTab(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("tab_vocab_dictionary").performClick()
        composeRule.waitForIdle()
    }

    fun tapWordCardContinue(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("word_card_continue_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapPeekCardButton(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_peek_card_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapNextButton(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_next_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapOpenDictionaryFromCompletion(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("open_dictionary_button").performClick()
        composeRule.waitForIdle()
    }

    fun tapOption(optionText: String, index: Int = 0): VocabDrillPage = apply {
        composeRule.onAllNodesWithTag("option_card_$optionText")[index].performClick()
    }

    fun tapPronounceButton(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_pronounce_button").performClick()
    }

    fun tapRestartButton(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("restart_drill_button").performClick()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapBackButton(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("back_from_vocab_drill").performClick()
    }

    fun enterDictionarySearch(query: String): VocabDrillPage = apply {
        composeRule.onNodeWithTag("dict_search_input").performTextInput(query)
        composeRule.waitForIdle()
    }

    fun advanceDelay(millis: Long): VocabDrillPage = apply {
        composeRule.mainClock.advanceTimeBy(millis)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun advanceFrame(): VocabDrillPage = apply {
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun currentTargetWord(): String {
        val node = composeRule.onNodeWithTag("target_word_prompt").fetchSemanticsNode()
        return node.config[SemanticsProperties.Text].joinToString("") { it.text }
    }

    fun assertWordCardDisplayed(expectedWord: String? = null): VocabDrillPage = apply {
        composeRule.onNodeWithTag("word_card_view").assertIsDisplayed()
        if (expectedWord != null) {
            composeRule.onNodeWithText(expectedWord).assertIsDisplayed()
        }
    }

    fun assertWordCardAbsent(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("word_card_view").assertDoesNotExist()
    }

    fun assertWordPointsBadge(points: Int): VocabDrillPage = apply {
        composeRule.onNodeWithTag("word_points_badge")
            .assertIsDisplayed()
            .assertTextContains("$points / 5")
    }

    fun assertTargetWordDisplayed(expected: String): VocabDrillPage = apply {
        composeRule.onNodeWithTag("target_word_prompt")
            .assertIsDisplayed()
            .assertTextEquals(expected)
    }

    fun assertTargetWordAbsent(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("target_word_prompt").assertDoesNotExist()
    }

    fun assertProgressDisplayed(expectedText: String): VocabDrillPage = apply {
        composeRule.onNodeWithText(expectedText, substring = true).assertIsDisplayed()
    }

    fun assertOptionCount(expectedCount: Int): VocabDrillPage = apply {
        composeRule.onAllNodes(hasTestTagPrefix("option_card_")).assertCountEquals(expectedCount)
    }

    fun assertDictionaryRowDisplayed(vocabId: String, expectedPoints: Int): VocabDrillPage = apply {
        composeRule.onNodeWithTag("dict_points_$vocabId")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("$expectedPoints / 5")
    }

    fun assertNextButtonDisplayed(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_next_button").assertIsDisplayed().assertIsEnabled()
    }

    fun assertTextDisplayed(text: String, substring: Boolean = false): VocabDrillPage = apply {
        composeRule.onNodeWithText(text, substring = substring).assertIsDisplayed()
    }

    fun assertTextAbsent(text: String): VocabDrillPage = apply {
        composeRule.onNodeWithText(text).assertDoesNotExist()
    }

    fun assertEmptyStateDisplayed(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("target_word_prompt").assertDoesNotExist()
    }

    fun assertBatchCompleteDisplayed(): VocabDrillPage = apply {
        composeRule.onNodeWithTag("vocab_batch_complete_view").assertIsDisplayed()
        composeRule.onNodeWithTag("open_dictionary_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("restart_drill_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("target_word_prompt").assertDoesNotExist()
    }

    private fun hasTestTagPrefix(prefix: String) =
        SemanticsMatcher("TestTag starts with $prefix") { node ->
            val tag = node.config.getOrElse(SemanticsProperties.TestTag) { "" }
            tag.startsWith(prefix)
        }
}
