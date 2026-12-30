package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** When a tooltip opens, and what puts it away. */
@OptIn(ExperimentalTestApi::class)
class TooltipTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Row {
                    Box(Modifier.testTag("button")) { content() }
                    Box(Modifier.size(200.dp).testTag("beside"))
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.tips(text: String = "Undo"): Int {
        waitForIdle()
        return onAllNodesWithText(text).fetchSemanticsNodes().size
    }

    private fun ComposeUiTest.pass(ms: Long) {
        waitForIdle()
        mainClock.advanceTimeBy(ms)
    }

    private fun ComposeUiTest.over(tag: String) = onNodeWithTag(tag).performMouseInput { moveTo(center) }

    @Test
    fun thePointerRestingOpensItAndLeavingClosesIt() {
        shown({ IconButton(DittoIcons.Undo, "Undo", {}) }) {
            mainClock.autoAdvance = false
            over("button")
            mainClock.advanceTimeBy(16)
            assertEquals(0, onAllNodesWithText("Undo").fetchSemanticsNodes().size, "at once")
            mainClock.autoAdvance = true
            pass(400)
            assertEquals(1, tips(), "after resting")
            over("beside")
            assertEquals(0, tips(), "after leaving")
        }
    }

    @Test
    fun aPressPutsItAwayUntilThePointerHasLeft() {
        shown({ IconButton(DittoIcons.Undo, "Undo", {}) }) {
            over("button")
            pass(400)
            assertEquals(1, tips())
            onNodeWithTag("button").performMouseInput { press(); release() }
            pass(400)
            assertEquals(0, tips(), "after a press")
            onNodeWithTag("button").performMouseInput { moveBy(Offset(2f, 0f)) }
            pass(400)
            assertEquals(0, tips(), "moved on it after a press")
            over("beside")
            over("button")
            pass(400)
            assertEquals(1, tips(), "come back")
        }
    }

    @Test
    fun theKeysOnItOpenItAndAKeyPutsItAway() {
        var mode by mutableStateOf(InputMode.Touch)
        val keys = object : InputModeManager {
            override val inputMode get() = mode
            override fun requestInputMode(inputMode: InputMode) = true
        }
        shown({ CompositionLocalProvider(LocalInputModeManager provides keys) { Box(Modifier.testTag("inner")) { IconButton(DittoIcons.Undo, "Undo", {}, Modifier.testTag("undo")) } } }) {
            onNode(isFocusable()).requestFocus()
            pass(400)
            assertEquals(0, tips(), "by the pointer")
            mode = InputMode.Keyboard
            pass(400)
            assertEquals(1, tips(), "by the keys")
            onNode(isFocusable()).performKeyInput { pressKey(Key.A) }
            pass(400)
            assertEquals(0, tips(), "after a key")
        }
    }

    @Test
    fun itClosesAsItsPlaceGoesAndAsItIsToSayNothing() {
        var placed by mutableStateOf(true)
        var name by mutableStateOf("Undo")
        shown({ Box(Modifier.layout { it, room -> it.measure(room).let { p -> layout(p.width, p.height) { if (placed) p.place(0, 0) } } }) { Tooltip(name) { Box(Modifier.size(30.dp)) } } }) {
            over("button")
            pass(400)
            assertEquals(1, tips())
            placed = false
            pass(400)
            assertEquals(0, tips(), "not placed")
            placed = true
            pass(100)
            over("beside")
            over("button")
            pass(400)
            assertEquals(1, tips(), "placed again")
            name = ""
            pass(400)
            assertEquals(0, tips(), "nothing to say")
            name = "Redo"
            pass(400)
            assertEquals(1, tips("Redo"), "a new name")
        }
    }

    @Test
    fun ofOneInsideAnotherOnlyTheInnermostOpens() {
        var name by mutableStateOf("Undo")
        var there by mutableStateOf(true)
        shown({
            Tooltip("Canvas") {
                Row {
                    if (there) Tooltip(name) { Box(Modifier.size(30.dp).testTag("inner")) }
                    Box(Modifier.size(30.dp).testTag("outer"))
                }
            }
        }) {
            fun both(why: String, canvas: Int, undo: Int) {
                pass(400)
                assertEquals(canvas to undo, tips("Canvas") to tips(), why)
            }
            over("inner")
            both("on the inner", 0, 1)
            over("outer")
            both("beside it, on the outer", 1, 0)
            over("inner")
            both("back on the inner", 0, 1)
            onNodeWithTag("inner").performMouseInput { press(); release() }
            both("after a press", 0, 0)
            over("beside")
            over("inner")
            both("come back", 0, 1)
            name = ""
            both("the inner says nothing", 1, 0)
            name = "Undo"
            both("the inner speaks again", 0, 1)
            there = false
            over("outer")
            both("the inner gone", 1, 0)
            there = true
            over("inner")
            both("the inner new", 0, 1)
        }
    }
}
