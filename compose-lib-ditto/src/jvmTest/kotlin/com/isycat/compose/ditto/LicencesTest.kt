package com.isycat.compose.ditto

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LicencesTest {
    private var closed = 0

    private fun ComposeUiTest.press(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun shown(licences: List<Licence>, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { DialogLayer(Modifier.size(1100.dp, 760.dp), { Licences(licences, { closed++ }) }) {} } }
        waitForIdle()
        test()
    }

    private val two = listOf(Licence("First", "The first text"), Licence("Second", "The second text"))

    @Test
    fun theTextIsTheChosenOnes() = shown(two) {
        onNodeWithText("Third-party licences").assertIsDisplayed()
        onNodeWithText("The first text").assertIsDisplayed()
        onNodeWithText("Second").performClick()
        onNodeWithText("The second text").assertIsDisplayed()
        onNodeWithText("The first text").assertDoesNotExist()
    }

    @Test
    fun theArrowsGoThroughTheNamesAtOnceAndTheKeysCloseIt() = shown(two) {
        press(Key.DirectionDown)
        onNodeWithText("The second text").assertIsDisplayed()
        press(Key.Enter)
        assertEquals(1, closed)
        press(Key.Escape)
        assertEquals(2, closed)
    }

    /** Longer than what one text can be laid out to, and scrolled by the keys once Tab is on it. */
    @Test
    fun aLongTextIsReadToItsEnd() = readToItsEnd(30_000)

    @Test
    fun aShortOneTooThatNeedsScrolling() = readToItsEnd(90)

    private fun readToItsEnd(lines: Int) = shown(listOf(Licence("Long", (1..lines).joinToString("\n") { if (it == lines) "The end" else "Line $it" }))) {
        press(Key.Tab)
        onNodeWithContentDescription("Long").assertIsFocused()
        press(Key.MoveEnd)
        val end = onNodeWithText("The end", substring = true).getUnclippedBoundsInRoot().bottom
        val foot = onNodeWithContentDescription("Long").getUnclippedBoundsInRoot().bottom
        assertTrue(end <= foot, "$end over $foot")
        press(Key.MoveHome)
        onNodeWithText("Line 1\n", substring = true).assertIsDisplayed()
    }

    @Test
    fun noneIsNoFault() = shown(emptyList()) { onNodeWithText("Third-party licences").assertIsDisplayed() }
}
