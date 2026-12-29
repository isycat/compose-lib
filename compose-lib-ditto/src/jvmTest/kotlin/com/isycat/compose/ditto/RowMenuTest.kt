package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A list in a menu, as of boards, whose rows each have a menu of what can be done with that one. */
@OptIn(ExperimentalTestApi::class)
class RowMenuTest {
    private val said = mutableListOf<String>()
    private var open by mutableStateOf(true)

    private fun list(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(700.dp, 500.dp).padding(40.dp)) {
                    if (open) Menu({ open = false }) {
                        listOf("Main", "Front", "Power").map { board ->
                            MenuItem(board, menu = if (board == "Power") null else ({ listOf(MenuItem("Rename $board") { said += "rename $board" }, MenuItem("Remove $board", deletes = true) { said += "remove $board" }) })) { said += "open $board" }
                        }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.there(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().size
    private fun ComposeUiTest.keys(keys: List<Key>) = keys.forEach { key ->
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun aRightPressOpensTheRowsOwnMenuOverTheListAtThePointer() = list {
        onNodeWithText("Front").performMouseInput { rightClick(Offset(20f, 8f)) }
        waitForIdle()
        assertEquals(1, there("Rename Front"))
        assertEquals(1, there("Main"), "the list stays")
        assertEquals(emptyList(), said, "the row itself does not run")
        val row = onNodeWithText("Front").fetchSemanticsNode().positionOnScreen
        val over = onNodeWithText("Rename Front").fetchSemanticsNode().positionOnScreen
        assertTrue(over.x - row.x in 20f..45f && over.y - row.y in 8f..30f, "$over beside $row")
        onNodeWithText("Rename Front").performClick()
        waitForIdle()
        assertEquals(listOf("rename Front"), said)
        assertEquals(0, there("Main"), "one picked closes both")
        assertTrue(!open)
    }

    @Test
    fun escapeClosesTheRowsMenuAloneAndTheListGoesOn() = list {
        onNodeWithText("Main").performMouseInput { rightClick() }
        waitForIdle()
        keys(listOf(Key.Escape))
        assertEquals(0, there("Rename Main"))
        assertEquals(1, there("Main"))
        onNodeWithText("Front").performClick()
        waitForIdle()
        assertEquals(listOf("open Front"), said)
    }

    @Test
    fun theMenuKeyOpensItForTheRowTheKeysAreOn() = list {
        keys(listOf(Key.DirectionDown, Key.DirectionDown, Key(KeyEvent.VK_CONTEXT_MENU)))
        assertEquals(1, there("Rename Front"))
        keys(listOf(Key.DirectionDown, Key.Enter))
        assertEquals(listOf("rename Front"), said)
    }

    @Test
    fun shiftF10DoesTheSameAndCanBePressedAgain() = list {
        keys(listOf(Key.DirectionDown))
        repeat(2) {
            onAllNodes(isRoot()).onLast().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
            waitForIdle()
            assertEquals(1, there("Rename Main"))
            keys(listOf(Key.Escape))
            assertEquals(0, there("Rename Main"))
        }
        assertTrue(open)
    }

    @Test
    fun aFingerThatRestedOpensItAndPressesNothing() = list {
        onNodeWithText("Front").performTouchInput { longClick(durationMillis = 700) }
        waitForIdle()
        assertEquals(1, there("Rename Front"))
        assertEquals(emptyList(), said)
        assertTrue(open)
    }

    @Test
    fun aRowWithoutOneHasNoneAndARightPressDoesNothing() = list {
        onNodeWithText("Power").performMouseInput { rightClick() }
        waitForIdle()
        keys(listOf(Key.DirectionUp, Key(KeyEvent.VK_CONTEXT_MENU)))
        assertTrue(open)
        assertEquals(emptyList(), said)
        assertEquals(1, there("Power"))
    }
}
