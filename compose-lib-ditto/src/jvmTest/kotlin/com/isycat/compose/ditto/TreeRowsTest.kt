package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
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
import kotlin.test.assertTrue

/** A tree of thousands of rows, of which only those that are seen are asked for, and what a row says and takes besides. */
@OptIn(ExperimentalTestApi::class)
class TreeRowsTest {
    private var chosen by mutableStateOf(setOf<Int>())
    private val said = mutableListOf<String>()
    private val asked = mutableListOf<Int>()
    private val list = LazyListState()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(600.dp, 330.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    /** Every tenth row holds the nine after it. */
    private fun item(at: Int, name: String = "Row $at") = TreeItem(at, name, if (at % 10 == 0) 0 else 1, open = if (at % 10 == 0) true else null).also { asked += at }

    @Test
    fun onlyTheRowsSeenAreAskedForAndOnlyTheOneThatChangesIsAskedAgain() {
        val names = List(20) { mutableStateOf("Row $it") }
        val rows = TreeRows((0 until 20_000).toList(), { if (it % 10 == 0) 0 else 1 }, { "Row $it" }) { at -> item(at, names.getOrNull(at)?.value ?: "Row $at") }
        shown({ Tree(rows, chosen, { chosen = it }, list, Modifier.size(300.dp, 330.dp), onOpen = { key, open -> said += "$key $open" }) }) {
            assertTrue(asked.max() < 40, "asked as far as ${asked.max()}")
            asked.clear()
            names[3].value = "Bore"
            waitForIdle()
            onNodeWithText("Bore").assertExists()
            assertEquals(listOf(3), asked)
            onNodeWithText("Bore").performClick()
            val keyed = onNodeWithText("Bore")
            keyed.performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(setOf(0), chosen, "left goes to the row it lies in")
            onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(listOf("0 false"), said)
            asked.clear()
            onRoot().performKeyInput { pressKey(Key.MoveEnd) }
            waitForIdle()
            assertEquals(setOf(19_999), chosen)
            onNodeWithText("Row 19999").assertExists()
            assertEquals(emptyList(), asked.filter { it in 200..19_800 }, "none between was asked for")
        }
    }

    @Test
    fun lettersFindANameThatIsNotSeen() {
        val rows = TreeRows((0 until 5_000).toList(), name = { if (it == 4_000) "Shaft" else "Row $it" }) { at -> item(at, if (at == 4_000) "Shaft" else "Row $at") }
        shown({ Tree(rows, chosen, { chosen = it }, list, Modifier.size(300.dp, 330.dp)) }) {
            onNodeWithText("Row 1").performClick()
            asked.clear()
            onNodeWithText("Row 1").performKeyInput { pressKey(Key.S) }
            waitForIdle()
            assertEquals(setOf(4_000), chosen)
            onNodeWithText("Shaft").assertExists()
            assertTrue(asked.size < 200, "asked ${asked.size} times")
        }
    }

    @Test
    fun aMarkIsPressedAndItsRowIsNot() {
        var turn by mutableStateOf(1)
        shown({
            val now = turn
            val mark = TreeMark(DittoIcons.Lock, "Imported from Bracket", Modifier.testTag("mark")) { said += "open $now" }
            Tree(listOf(TreeItem(1, "Plate", signs = listOf(TreeMark(DittoIcons.Lock, "Locked"), mark))), chosen, { chosen = it }, onEnter = { said += "enter" })
        }) {
            turn = 2
            waitForIdle()
            onNodeWithContentDescription("Locked").assertExists()
            onNodeWithTag("mark").performMouseInput { click() }
            assertEquals(listOf("open 2"), said)
            assertEquals(emptySet(), chosen)
            mainClock.advanceTimeBy(1000)
            onNodeWithTag("mark").performMouseInput { doubleClick() }
            assertEquals(listOf("open 2", "open 2", "open 2"), said, "two presses on a mark are not two on its row")
            mainClock.advanceTimeBy(1000)
            onNodeWithText("Plate").performMouseInput { doubleClick() }
            assertEquals("enter", said.last())
        }
    }

    @Test
    fun aRowIsLetGoOverTheModelWhichSaysWhyWhereItCannotBe() {
        val rows = TreeRows((0 until 1_000).toList()) { item(it) }
        chosen = setOf(2, 3)
        shown({
            Row {
                Tree(rows, chosen, { chosen = it }, list, Modifier.size(300.dp, 330.dp), onMove = { keys, drop -> said += "moved $keys $drop" })
                Box(
                    Modifier.size(300.dp, 330.dp).takesCarried({ thing, _ -> thing is List<*> }, { thing, at -> said += "$thing at ${at.x.toInt()}" }, { said += "left" }) { _, at -> if (at.y > 200) "Nothing is there".also { said += "refused" } else null },
                )
            }
        }) {
            // A list looks at each frame whether it has to scroll while a row of it is carried, so it is never at rest then.
            mainClock.autoAdvance = false
            fun settle() = repeat(12) { mainClock.advanceTimeByFrame() }
            fun carry(to: Offset) {
                val room = onNodeWithTag("room")
                room.performMouseInput {
                    moveTo(Offset(100f, 2 * 33f + 10))
                    press()
                    moveTo(Offset(200f, 100f))
                    moveTo(to)
                }
                settle()
            }
            carry(Offset(400f, 320f))
            assertEquals(0, list.firstVisibleItemIndex, "the list stands still while a row is elsewhere")
            assertEquals("refused", said.last())
            said.clear()
            onNodeWithTag("room").performMouseInput { release() }
            settle()
            assertEquals(listOf("left"), said)
            carry(Offset(400f, 100f))
            assertEquals(listOf("left"), said, "what is refused is not dropped")
            said.clear()
            onNodeWithTag("room").performMouseInput { release() }
            settle()
            assertEquals(listOf("[2, 3] at 100", "left"), said)
        }
    }

    @Test
    fun aKindThatCannotBeChosenSaysWhy() {
        shown({ DialogKinds(listOf(DialogKind(1, "STEP", DittoIcons.ViewInAr, ".step"), DialogKind(2, "DXF", DittoIcons.ViewInAr, ".dxf", enabled = false, tip = "Open a sketch first", modifier = Modifier.testTag("dxf"))), 1, { said += "$it" }) }) {
            onNodeWithTag("dxf").performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(2000)
            waitForIdle()
            onNodeWithText("Open a sketch first").assertExists()
            onNodeWithTag("dxf").performMouseInput { click() }
            assertEquals(emptyList(), said)
        }
    }
}
