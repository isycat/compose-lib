package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** The keys of the view after a choice, a number whose field is too narrow for its sum, a letter thought better of, and F2 on an item. */
@OptIn(ExperimentalTestApi::class)
class PrintFaultsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { Box(Modifier.size(900.dp, 700.dp)) { content() } } }
        test()
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isFocused()).let { if (it.fetchSemanticsNodes().isEmpty()) onRoot() else it[it.fetchSemanticsNodes().lastIndex] }.performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun afterAChoice(close: ComposeUiTest.() -> Unit) {
        val heard = ArrayList<Key>()
        val view = FocusRequester()
        shown({
            Column {
                Box(Modifier.size(100.dp).focusRequester(view).onKeyEvent { if (it.type == KeyEventType.KeyDown) heard += it.key; false }.focusable())
                SelectField(listOf(Option(1, "Rose"), Option(2, "Teal")), 1, {}, "Paper", Modifier.width(200.dp))
            }
        }) {
            runOnIdle { view.requestFocus() }
            press(Key.A)
            onNodeWithContentDescription("Paper").performMouseInput { click() }
            waitForIdle()
            close()
            waitForIdle()
            press(Key.R)
            assertEquals(listOf(Key.A, Key.R), heard)
        }
    }

    @Test
    fun escapeFromAListLeavesTheKeysToTheView() = afterAChoice { press(Key.Escape) }

    @Test
    fun enterInAListLeavesTheKeysToTheView() = afterAChoice { press(Key.Enter) }

    @Test
    fun aPressInAListLeavesTheKeysToTheView() = afterAChoice { onNodeWithText("Teal").performMouseInput { click() } }

    @Test
    fun aLetterThatNoOptionBeginsWithIsNotTheFields() {
        val heard = ArrayList<Key>()
        var chosen by mutableStateOf(1)
        shown({ Box(Modifier.onKeyEvent { if (it.type == KeyEventType.KeyDown) heard += it.key; false }) { SelectField(listOf(Option(1, "Rose"), Option(2, "Teal")), chosen, { chosen = it }, "Paper", Modifier.width(200.dp)) } }) {
            press(Key.Tab)
            heard.clear()
            press(Key.T)
            press(Key.X)
            assertEquals(2, chosen)
            assertEquals(listOf(Key.X), heard)
        }
    }

    @Test
    fun aPressOpensASumItsFieldIsTooNarrowFor() {
        for (width in listOf(60, 80, 100, 140, 240)) for (at in listOf(0.2f, 0.5f, 0.8f)) {
            var value by mutableStateOf<Double?>(204.0)
            var sum by mutableStateOf<String?>("200+4")
            shown({ PropertyRow("Size") { NumberField(value, { value = it }, "Width", Modifier.width(width.dp), Measure.Millimetres, sum = sum, onSum = { sum = it }, word = "W") } }) {
                onNodeWithContentDescription("Width", useUnmergedTree = true).performMouseInput { click(Offset(this.width * at, height / 2f)) }
                waitForIdle()
                assertEquals(1, onAllNodes(isFocused()).fetchSemanticsNodes().size, "$width wide, pressed at $at")
                onNode(isFocused()).performTextInput("7")
                press(Key.Enter)
                assertEquals(7.0, value, "$width wide, pressed at $at")
                assertEquals(null, sum)
            }
        }
    }

    @Test
    fun aDragOfASumItsFieldIsTooNarrowForGoesOnToItsEnd() {
        var value by mutableStateOf<Double?>(204.0)
        var sum by mutableStateOf<String?>("200+4")
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(80.dp), Measure.Millimetres, sum = sum, onSum = { sum = it }, word = "W") }) {
            onNodeWithContentDescription("Width", useUnmergedTree = true).performMouseInput {
                moveTo(center)
                press()
            }
            repeat(10) {
                onRoot().performMouseInput { moveBy(Offset(4f, 0f)) }
                waitForIdle()
            }
            onRoot().performMouseInput { release() }
            waitForIdle()
            val last = sum!!.removePrefix("200+").toDouble()
            assertEquals(200 + last, value)
            assertEquals(true, last >= 12, sum)
        }
    }

    @Test
    fun aPairTellsThatADragWasThoughtBetterOf() {
        var backs = 0
        val live = ArrayList<Double>()
        shown({ PairField("Size", "W" to "H", Part(5.0, {}, { live += it }, onBack = { backs++ }), Part(6.0, {})) }) {
            onAllNodesWithText("5")[0].performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(10f, 0f))
                moveBy(Offset(20f, 0f))
            }
            press(Key.Escape)
            onRoot().performMouseInput { release() }
            waitForIdle()
            assertEquals(5.0, live.last())
            assertEquals(1, backs)
        }
    }

    @Test
    fun escapePutsBackWhatALiveFieldSaid() {
        var value by mutableStateOf("Rose")
        shown({ Field(value, { value = it }, "Name", Modifier.width(200.dp), live = true) }) {
            press(Key.Tab)
            onNode(isFocused()).performTextInput("Te")
            onNode(isFocused()).performTextInput("al")
            assertEquals("Teal", value)
            press(Key.Escape)
            assertEquals("Rose", value)
            assertEquals(1, onAllNodes(isFocused()).fetchSemanticsNodes().size, "the first press puts it back")
            press(Key.Escape)
            assertEquals(0, onAllNodes(isFocused()).fetchSemanticsNodes().size, "the second leaves")
        }
    }

    @Test
    fun escapeInALiveFieldNeverWritesAnotherThingsText() {
        var value by mutableStateOf("Rose")
        shown({ Field(value, { value = it }, "Name", Modifier.width(200.dp), live = true) }) {
            press(Key.Tab)
            onNode(isFocused()).performTextInput("Teal")
            waitForIdle()
            runOnIdle { value = "Other" }
            waitForIdle()
            press(Key.Escape)
            assertEquals("Other", value)
        }
    }

    @Test
    fun f2RenamesAnItemWhoseMenuCan() {
        val named = ArrayList<Int>()
        shown({ ItemList((1..3).map { ListItem(it, "Item $it") }, 2, {}, menu = { key -> if (key == 3) emptyList() else listOf(MenuItem("Rename") { named += key }) }) }) {
            onNodeWithText("Item 2").performMouseInput { click() }
            press(Key.F2)
            assertEquals(listOf(2), named)
        }
    }
}
