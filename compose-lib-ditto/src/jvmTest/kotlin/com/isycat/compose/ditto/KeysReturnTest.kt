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
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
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

    @Test
    fun tabGoesRoundInADialogBothWays() {
        shown({ Dialog("Rename", "OK", {}, {}) { Field("a", {}, "Name"); Field("b", {}, "Other") } }) {
            fun after(key: ComposeUiTest.() -> Unit): Int {
                key()
                waitForIdle()
                return onNode(isFocused()).fetchSemanticsNode().id
            }
            waitForIdle()
            val on = (1..10).map { after { onNode(isFocused()).performKeyInput { pressKey(Key.Tab) } } }
            assertEquals(5, on.toSet().size, "two fields, two buttons and the cross")
            assertEquals(on.take(5), on.drop(5))
            val back = (1..10).map { after { onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } } } }
            assertEquals(on.take(5).toSet(), back.toSet())
            assertEquals(back.take(5), back.drop(5))
        }
    }

    @Test
    fun enterRunsTheMainButtonAfterAPageIsClicked() {
        var page by mutableStateOf(1)
        var ran = 0
        shown({
            val now = page
            DialogLayer(Modifier.size(900.dp, 700.dp), {
                ListDialogFrame("Export", {}, Modifier.size(700.dp, 400.dp), DialogKindsWidth, onEnter = { ran++ }, answers = {}, list = {
                    DialogKinds(listOf(DialogKind(1, "One", DittoIcons.Search), DialogKind(2, "Two", DittoIcons.Search), DialogKind(3, "Three", DittoIcons.Search)), now, { page = it })
                }) { Field("a", {}, "Name") }
            }) {}
        }) {
            onNodeWithText("Two").performClick()
            press(Key.Enter)
            assertEquals(2 to 1, page to ran)
            press(Key.DirectionDown)
            press(Key.NumPadEnter)
            assertEquals(3 to 2, page to ran, "the row clicked first does not take the choice back")
            press(Key.DirectionUp)
            press(Key.Spacebar)
            assertEquals(2 to 2, page to ran)
            press(Key.Tab)
            onNodeWithContentDescription("Name").assertIsFocused()
            onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
            onNodeWithText("Two").assertIsFocused()
        }
    }

    @Test
    fun theArrowsGoFromItemToItemAndFold() {
        val said = mutableListOf<String>()
        shown({
            ItemList(listOf(ListItem(1, "One", on = true), ListItem(2, "Two", on = true, open = false)), null, { said += "pick $it" }, onOpen = { of, to -> said += "open $of $to" })
        }) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            press(Key.DirectionDown)
            press(Key.DirectionRight)
            press(Key.Enter)
            assertEquals(listOf("open 2 true", "pick 2"), said)
        }
    }

    @Test
    fun aRightPressPicksTheItemItsMenuIsOf() {
        var picked by mutableStateOf<Int?>(1)
        shown({
            val now = picked
            ItemList(listOf(ListItem(1, "One"), ListItem(2, "Two")), now, { picked = it }, menu = { listOf(MenuItem("Of $it") {}) })
        }) {
            onNodeWithText("Two").performMouseInput { rightClick() }
            onNodeWithText("Of 2").assertExists()
            assertEquals(2, picked)
        }
    }

    @Test
    fun tabLeavesATextAndMovesCodeIn() {
        val set = mutableListOf<String>()
        shown({
            Column {
                TextArea("a", { set += it }, "Text")
                TextArea("b", { set += it }, "Code", code = true)
            }
        }) {
            onNodeWithContentDescription("Text").performClick()
            press(Key.Tab)
            onNodeWithContentDescription("Code").assertIsFocused()
            press(Key.Tab)
            onNodeWithContentDescription("Code").assertIsFocused()
            assertEquals(emptyList(), set)
        }
    }

    @Test
    fun aReasonGivesWayToAnotherFieldTypedIn() {
        shown({
            Column {
                Field("a", {}, "Bad", error = "A name in use")
                Field("b", {}, "Next")
            }
        }) {
            onNodeWithText("A name in use").assertExists()
            onNodeWithContentDescription("Next").performClick()
            waitForIdle()
            onNodeWithText("A name in use").assertDoesNotExist()
            onNodeWithContentDescription("Bad").performClick()
            waitForIdle()
            onNodeWithText("A name in use").assertExists()
        }
    }

    @Test
    fun anEmptyListOfOptionsSaysSo() {
        shown({ SelectField(emptyList<Option<Int>>(), null, {}, "Empty") }) {
            onNodeWithContentDescription("Empty").performClick()
            onNodeWithText("No options").assertExists()
        }
    }

    @Test
    fun theLongestGiveWayFirst() {
        assertEquals(40, longest(listOf(60, 40, 50), 120))
        assertEquals(45, longest(listOf(60, 30, 50), 120))
        assertEquals(60, longest(listOf(60, 30, 20), 120))
    }
}
