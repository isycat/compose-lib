package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Feedback sent with something missing: nothing goes, and why is said beside the button that was pressed. */
@OptIn(ExperimentalTestApi::class)
class FeedbackAskedTest {
    @Test
    fun theMissingTypeIsAskedForBesideTheButton() = runComposeUiTest {
        val feedback = Feedback().apply { words = "Example" }
        var sent = 0
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(1000.dp, 500.dp)) { BugReport(feedback, "Example", null, { sent++ }, {}) }
            }
        }
        waitForIdle()
        val words = DittoWords()
        val kind = onNodeWithText(words.feedbackKinds.first()).getBoundsInRoot()
        onNodeWithText(words.chooseKind).assertDoesNotExist()

        onNodeWithText(words.saveFeedback).performClick()
        waitForIdle()
        assertEquals(0, sent)
        val said = onNodeWithText(words.chooseKind).getBoundsInRoot()
        val button = onNodeWithText(words.saveFeedback).getBoundsInRoot()
        assertTrue(said.top < button.bottom && said.bottom > button.top, "said at $said, the button at $button")
        assertEquals(kind, onNodeWithText(words.feedbackKinds.first()).getBoundsInRoot(), "the types stay where they were")

        onNodeWithText(words.feedbackKinds.first()).performClick()
        waitForIdle()
        onNodeWithText(words.chooseKind).assertDoesNotExist()
        onNodeWithText(words.saveFeedback).performClick()
        waitForIdle()
        assertEquals(1, sent)
    }

    @Test
    fun missingWordsAreAskedForToo() = runComposeUiTest {
        val feedback = Feedback()
        var sent = 0
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(1000.dp, 500.dp)) { BugReport(feedback, "Example", { sent++ }, {}, {}) }
            }
        }
        waitForIdle()
        val words = DittoWords()
        onNodeWithText(words.submitFeedback).performClick()
        waitForIdle()
        assertTrue(feedback.lacksKind && feedback.lacksWords)
        onNodeWithText(words.chooseKind).assertExists()
        feedback.kind = 0
        waitForIdle()
        onNodeWithText(words.writeFirst).assertExists()
        feedback.words = "Example"
        waitForIdle()
        onNodeWithText(words.writeFirst).assertDoesNotExist()
        onNodeWithText(words.submitFeedback).performClick()
        waitForIdle()
        assertEquals(1, sent)
    }

    @Test
    fun aNarrowListSaysThatNoTypeIsChosen() = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(360.dp, 600.dp)) { BugReport(Feedback(), "Example", null, {}, {}) }
            }
        }
        waitForIdle()
        onNodeWithText(DittoWords().mixed).assertDoesNotExist()
        onNodeWithText(DittoWords().chooseKind).assertExists()
    }
}
