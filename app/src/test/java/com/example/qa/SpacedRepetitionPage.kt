package com.example.qa

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.robolectric.shadows.ShadowLooper

/**
 * Page Object encapsulating Compose UI selectors, actions, and assertions
 * for [com.example.ui.screens.SpacedRepetitionScreen] and the 1d/2d/7d launcher
 * on [com.example.ui.screens.CurriculumScreen].
 */
class SpacedRepetitionPage(private val composeRule: ComposeContentTestRule) {

    fun waitForTag(tag: String, timeoutMillis: Long = 5_000): SpacedRepetitionPage = apply {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    fun waitForText(text: String, substring: Boolean = false, timeoutMillis: Long = 5_000): SpacedRepetitionPage = apply {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithText(text, substring = substring)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    fun tapSrsTab(): SpacedRepetitionPage = apply {
        waitForTag("tab_srs")
        composeRule.onNodeWithTag("tab_srs").performClick()
        composeRule.waitForIdle()
    }

    fun tapStartReview(): SpacedRepetitionPage = apply {
        waitForTag("start_srs_review_button")
        composeRule.onNodeWithTag("start_srs_review_button").performClick()
        composeRule.waitForIdle()
    }

    fun tapOption(optionText: String): SpacedRepetitionPage = apply {
        waitForTag("option_card_$optionText")
        composeRule.onAllNodesWithTag("option_card_$optionText")[0].performClick()
    }

    fun tapFirstWrongOption(correctTranslation: String): SpacedRepetitionPage = apply {
        val matcher = hasTestTagPrefix("option_card_")
        val semanticsNodes = composeRule.onAllNodes(matcher).fetchSemanticsNodes()
        val wrongIndex = semanticsNodes.indexOfFirst {
            it.config[SemanticsProperties.TestTag] != "option_card_$correctTranslation"
        }
        require(wrongIndex >= 0) { "No wrong option card found excluding '$correctTranslation'" }
        composeRule.onAllNodes(matcher)[wrongIndex].performClick()
    }

    fun tapPeekCard(): SpacedRepetitionPage = apply {
        waitForTag("srs_peek_card_button")
        composeRule.onNodeWithTag("srs_peek_card_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapWordCardContinue(): SpacedRepetitionPage = apply {
        waitForTag("word_card_continue_button")
        composeRule.onNodeWithTag("word_card_continue_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapNextButton(): SpacedRepetitionPage = apply {
        waitForTag("srs_next_button")
        composeRule.onNodeWithTag("srs_next_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun tapSpeakerButton(): SpacedRepetitionPage = apply {
        waitForTag("srs_pronounce_button")
        composeRule.onNodeWithTag("srs_pronounce_button").performClick()
        composeRule.waitForIdle()
    }

    fun tapBackFromSrs(): SpacedRepetitionPage = apply {
        waitForTag("back_from_srs")
        composeRule.onNodeWithTag("back_from_srs").performClick()
        composeRule.waitForIdle()
    }

    fun tapDoneBackButton(): SpacedRepetitionPage = apply {
        waitForTag("srs_done_back_button")
        composeRule.onNodeWithTag("srs_done_back_button").performClick()
        composeRule.waitForIdle()
    }

    fun advanceDelay(millis: Long): SpacedRepetitionPage = apply {
        composeRule.mainClock.advanceTimeBy(millis)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun advanceFrame(): SpacedRepetitionPage = apply {
        composeRule.mainClock.advanceTimeByFrame()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    fun assertStartReviewEnabled(): SpacedRepetitionPage = apply {
        waitForTag("start_srs_review_button")
        composeRule.onNodeWithTag("start_srs_review_button").assertIsEnabled()
    }

    fun assertStartReviewDisabled(): SpacedRepetitionPage = apply {
        waitForTag("start_srs_review_button")
        composeRule.onNodeWithTag("start_srs_review_button").assertIsNotEnabled()
    }

    fun assertPromptText(expected: String): SpacedRepetitionPage = apply {
        waitForTag("srs_word_prompt")
        composeRule.onNodeWithTag("srs_word_prompt")
            .assertIsDisplayed()
            .assertTextEquals(expected)
    }

    fun assertStageBadge(expectedSubstring: String): SpacedRepetitionPage = apply {
        waitForTag("srs_stage_badge")
        composeRule.onNodeWithTag("srs_stage_badge")
            .assertIsDisplayed()
            .assertTextContains(expectedSubstring, substring = true)
    }

    fun assertPointsBadge(expectedPoints: Int): SpacedRepetitionPage = apply {
        waitForTag("srs_points_badge")
        composeRule.onNodeWithTag("srs_points_badge")
            .assertIsDisplayed()
            .assertTextContains("$expectedPoints / 5")
    }

    fun assertOptionCount(expectedCount: Int): SpacedRepetitionPage = apply {
        composeRule.onAllNodes(hasTestTagPrefix("option_card_")).assertCountEquals(expectedCount)
    }

    fun assertWordCardDisplayed(expectedWord: String? = null): SpacedRepetitionPage = apply {
        waitForTag("word_card_view")
        composeRule.onNodeWithTag("word_card_view").assertIsDisplayed()
        if (expectedWord != null) {
            composeRule.onNodeWithText(expectedWord).assertIsDisplayed()
        }
    }

    fun assertLegacyControlsAbsent(): SpacedRepetitionPage = apply {
        composeRule.onAllNodesWithTag("show_answer_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("grade_again").assertCountEquals(0)
        composeRule.onAllNodesWithTag("grade_hard").assertCountEquals(0)
        composeRule.onAllNodesWithTag("grade_good").assertCountEquals(0)
        composeRule.onAllNodesWithTag("grade_easy").assertCountEquals(0)
    }

    fun assertNextButtonDisplayed(): SpacedRepetitionPage = apply {
        waitForTag("srs_next_button")
        composeRule.onNodeWithTag("srs_next_button").assertIsDisplayed().assertIsEnabled()
    }

    fun assertEmptyQueueDisplayed(): SpacedRepetitionPage = apply {
        waitForTag("srs_empty_state")
        composeRule.onNodeWithTag("srs_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("Очередь чиста!").assertIsDisplayed()
        composeRule.onNodeWithTag("srs_done_back_button").assertIsDisplayed()
    }

    fun assertTextDisplayed(text: String, substring: Boolean = false): SpacedRepetitionPage = apply {
        waitForText(text, substring = substring)
        composeRule.onNodeWithText(text, substring = substring).assertIsDisplayed()
    }

    private fun hasTestTagPrefix(prefix: String) =
        SemanticsMatcher("TestTag starts with $prefix") { node ->
            val tag = node.config.getOrElse(SemanticsProperties.TestTag) { "" }
            tag.startsWith(prefix)
        }
}
