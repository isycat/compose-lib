package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** What goes back to where it was: the keyboard after a dialog, an open picker after an undo; and what a day and a cut name answer to. */
@OptIn(ExperimentalTestApi::class)
class KeysReturnTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { Box(Modifier.size(900.dp, 700.dp)) { content() } } }
        test()
    }

    private fun ComposeUiTest.press(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun returnsTo(opener: @Composable (open: () -> Unit) -> Unit) {
        var open by mutableStateOf(false)
        shown({
            Column { opener { open = true } }
            if (open) Dialog("Rename", "OK", { open = false }, { open = false }) { Field("a", {}, "Name") }
        }) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            val had = onNode(isFocused()).fetchSemanticsNode().id
            open = true
            waitForIdle()
            onNodeWithContentDescription("Name").assertIsFocused()
            onNodeWithText("OK").performClick()
            waitForIdle()
            assertEquals(false, open)
            assertEquals(had, onNode(isFocused()).fetchSemanticsNode().id)
        }
    }

    @Test
    fun aDialogGivesTheKeyboardBackToAButton() = returnsTo { Button("Open", it) }

    @Test
    fun aDialogGivesTheKeyboardBackToATree() = returnsTo { Tree(listOf(TreeItem("a", "a")), emptySet(), {}) }

    @Test
    fun anOpenPickerFollowsAnUndoAndDoesNotSetTheUndoneColourAgain() {
        var paint by mutableStateOf(Color.Red)
        var light by mutableStateOf(LightColour(2f, 0f, 0f))
        val set = mutableListOf<Any>()
        var there by mutableStateOf("Paint")
        shown({
            Column(Modifier.padding(start = 400.dp).width(200.dp)) {
                if (there == "Paint") ColourField(Paint.Solid(paint), { set += it }, "Paint", onLive = { paint = it })
                if (there == "Light") ColourField(light, { set += it }, "Light", onLive = { light = it })
            }
        }) {
            for (name in listOf("Paint", "Light")) {
                there = name
                waitForIdle()
                onNodeWithContentDescription(name).performClick()
                onNodeWithContentDescription("Strength and light").performMouseInput { click(Offset(width / 2f, height / 2f)) }
                waitForIdle()
                if (name == "Paint") assertNotEquals(Color.Red, paint) else assertNotEquals(LightColour(2f, 0f, 0f), light)
                paint = Color.Red
                light = LightColour(2f, 0f, 0f)
                waitForIdle()
                onNodeWithContentDescription("Hex").assertTextEquals("#FF0000")
                there = ""
                waitForIdle()
                assertEquals(emptyList(), set, "$name: nothing was picked in the end")
            }
        }
    }

    /** A program may round what it is given, or take it only as the picker closes. */
    @Test
    fun aPickIsKeptWhereTheProgramRoundsItOrWaits() {
        var paint by mutableStateOf(Color.Red)
        val set = mutableListOf<Color>()
        var there by mutableStateOf(true)
        for (live in listOf(true, false)) {
            paint = Color.Red
            set.clear()
            there = true
            shown({ if (there) Box(Modifier.padding(start = 400.dp).width(200.dp)) { ColourField(Paint.Solid(paint), { set += it }, "Paint", onLive = { if (live) paint = it.copy(red = it.red - 0.003f) }) } }) {
                onNodeWithContentDescription("Paint").performClick()
                onNodeWithContentDescription("Strength and light").performMouseInput { click(Offset(width / 2f, height / 2f)) }
                waitForIdle()
                there = false
                waitForIdle()
                assertEquals(1, set.size, "live: $live")
            }
        }
    }

    @Test
    fun aDayIsPickedByTheArrows() {
        val picked = mutableListOf<Day?>()
        shown({ DatePicker(Day(2026, 12, 29), Day(2026, 12, 29), { picked += it }, {}) }) {
            waitForIdle()
            onNodeWithContentDescription("2026-12-29").assertIsFocused()
            press(Key.DirectionRight)
            press(Key.DirectionDown)
            onNodeWithContentDescription("2027-01-06").assertIsFocused()
            press(Key.PageUp)
            onNodeWithContentDescription("2026-12-06").assertIsFocused()
            press(Key.Enter)
            assertEquals(listOf<Day?>(Day(2026, 12, 6)), picked)
        }
    }

    @Test
    fun aRangeIsPickedByTheArrows() {
        val picked = mutableListOf<Days>()
        shown({ DateRangePicker(null, Day(2026, 12, 10), { picked += it }, {}) }) {
            waitForIdle()
            press(Key.Enter)
            press(Key.DirectionRight)
            press(Key.DirectionRight)
            press(Key.Enter)
            assertEquals(emptyList(), picked, "the range stands, and is not kept yet")
            press(Key.Enter)
            assertEquals(listOf(Days(Day(2026, 12, 10), Day(2026, 12, 12))), picked)
        }
    }

    @Test
    fun aCutNameIsToldWholeOnceAndOneThatFitsIsNot() {
        val long = "A name far too long for its place"
        shown({
            Column(Modifier.width(120.dp)) {
                Text(long, Modifier.testTag("cut"))
                Text("Short", Modifier.testTag("fits"))
                Tooltip("Another") { Text(long, Modifier.testTag("told")) }
            }
        }) {
            fun after(tag: String, text: String): Int {
                onNodeWithTag(tag).performMouseInput { moveTo(center) }
                waitForIdle()
                mainClock.advanceTimeBy(500)
                waitForIdle()
                return onAllNodesWithText(text).fetchSemanticsNodes().size
            }
            assertEquals(3, after("cut", long))
            assertEquals(1, after("fits", "Short"))
            assertEquals(1, after("told", "Another"))
            assertEquals(2, onAllNodesWithText(long).fetchSemanticsNodes().size)
        }
    }
}
