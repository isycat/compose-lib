package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A question that comes by itself while something else has the keyboard. */
@OptIn(ExperimentalTestApi::class)
class PromptKeysTest {
    private val said = mutableListOf<String>()
    private var asks by mutableStateOf(false)
    private var typed by mutableStateOf("")

    private fun work(takesKeys: Boolean, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Column(Modifier.size(600.dp, 400.dp)) {
                    Field(typed, { typed = it }, "Name", Modifier.testTag("name"))
                    if (asks) Prompt("Net SDA has no pins left", listOf(Answer("Keep") { said += "keep" }, Answer("Remove", deletes = true) { said += "remove" }), about = "2 tracks", takesKeys = takesKeys)
                }
            }
        }
        onNodeWithTag("name").performClick()
        asks = true
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.key(key: Key) {
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun itLeavesTheKeyboardWhereItIs() = work(takesKeys = false) {
        onNode(hasSetTextAction()).assertIsFocused()
        key(Key.Enter)
        key(Key.Escape)
        assertEquals(emptyList(), said)
    }

    @Test
    fun tabBringsItToTheLastAnswerAndEnterGivesThat() = work(takesKeys = false) {
        key(Key.Tab)
        onNodeWithText("Remove").assertIsFocused()
        key(Key.Enter)
        assertEquals(listOf("remove"), said)
    }

    @Test
    fun escapeGivesTheFirstOnceItHasTheKeyboard() = work(takesKeys = false) {
        key(Key.Tab)
        key(Key.Escape)
        assertEquals(listOf("keep"), said)
    }

    @Test
    fun theOtherAnswersAreReachedFromThere() = work(takesKeys = false) {
        key(Key.Tab)
        onNode(isRoot()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        onNodeWithText("Keep").assertIsFocused()
        key(Key.Enter)
        assertEquals(listOf("keep"), said)
    }

    @Test
    fun aPressIntoItBringsTheKeyboardAndAnswersNothing() = work(takesKeys = false) {
        onNodeWithText("2 tracks").performMouseInput { click() }
        waitForIdle()
        assertEquals(emptyList(), said)
        key(Key.Enter)
        assertEquals(listOf("remove"), said)
    }

    @Test
    fun aPressOnAnAnswerGivesThatOne() = work(takesKeys = false) {
        onNodeWithText("Keep").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("keep"), said)
    }

    @Test
    fun oneThatFollowsAPressTakesTheKeyboardAsBefore() = work(takesKeys = true) {
        onNode(hasSetTextAction()).assertIsNotFocused()
        key(Key.Enter)
        assertEquals(listOf("remove"), said)
    }
}
