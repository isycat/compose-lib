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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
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
            onNodeWithTag("mark", useUnmergedTree = true).performMouseInput { click() }
            assertEquals(listOf("open 2"), said)
            assertEquals(emptySet(), chosen)
            mainClock.advanceTimeBy(1000)
            onNodeWithTag("mark", useUnmergedTree = true).performMouseInput { doubleClick() }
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

    private val moved = mutableListOf<Drop<Int>>()

    private fun ComposeUiTest.held(from: String, to: Offset) = onNodeWithTag("room").performMouseInput {
        val at = this@held.onNodeWithText(from).fetchSemanticsNode().boundsInRoot.center
        moveTo(at)
        press()
        (1..6).forEach { moveTo(at + (to - at) * (it / 6f)) }
    }

    @Test
    fun aRowHeldStillAsksForNoFrameAndNearTheEndTheListScrolls() {
        val rows = TreeRows((0 until 200).toList(), name = { "Row $it" }) { at -> TreeItem(at, "Row $at") }
        shown({ Tree(rows, chosen, { chosen = it }, list, Modifier.size(300.dp, 330.dp), onMove = { _, to -> moved += to }) }) {
            held("Row 2", Offset(100f, 160f))
            // Never idle while a frame is asked for: this ends only where none is.
            waitForIdle()
            assertEquals(0, list.firstVisibleItemIndex)
            onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, 325f)) }
            waitForIdle()
            assertTrue(!list.canScrollForward, "scrolled to its end: ${list.firstVisibleItemIndex}")
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals(1, moved.size)
        }
    }

    @Test
    fun whyARowCannotGoThereIsReadOutAndOneThatTakesNothingHasNoMiddle() {
        val rows = TreeRows(listOf(0, 1, 2, 3), name = { "Row $it" }) { at -> TreeItem(at, "Row $at", detail = "part") }
        val refuses = { _: List<Int>, to: Drop<Int> -> if (to.at == 2) "Row 2 is locked" else if (to.where == Drop.Where.Into) "" else null }
        shown({ Tree(rows, chosen, { chosen = it }, list, Modifier.size(300.dp, 330.dp), onMove = { _, to -> moved += to }, refuses = refuses) }) {
            fun at(row: Int) = onNodeWithText("Row $row").fetchSemanticsNode().boundsInRoot
            held("Row 0", at(2).center)
            waitForIdle()
            onNodeWithText("Row 2 is locked").assertExists()
            onNodeWithTag("room").performMouseInput { moveTo(at(3).center + Offset(0f, 2f)) }
            waitForIdle()
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf(3 to Drop.Where.After), moved.map { it.at to it.where })
        }
    }

    @Test
    fun aRowIsReadAsOneThingAndPressedAsOneApartFromItsButtons() {
        val row = TreeItem(1, "Plate", detail = "Part", hidden = false, modifier = Modifier.testTag("row"))
        shown({ Tree(listOf(row), chosen, { chosen = it }, onHide = { _, hide -> said += "hide $hide" }) }) {
            onNodeWithTag("row").assertTextContains("Plate").assertTextContains("Part").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(setOf(1), chosen)
            assertEquals(emptyList(), said)
            onNodeWithContentDescription("Hide Plate").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(listOf("hide true"), said)
        }
    }

    @Test
    fun aButtonPressedAsThePointerComesIsPressed() {
        val row = TreeItem(1, "Plate", hidden = true)
        shown({ Tree(listOf(row), chosen, { chosen = it }, onHide = { _, hide -> said += "hide $hide" }) }) {
            onNodeWithTag("room").performMouseInput { moveTo(Offset(550f, 300f)) }
            waitForIdle()
            val eye = onNodeWithContentDescription("Show Plate").fetchSemanticsNode().boundsInRoot.center
            onNodeWithTag("room").performMouseInput {
                moveTo(eye)
                press()
            }
            waitForIdle()
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf("hide false"), said)
        }
    }

    /** Where the text of a row begins. */
    private fun ComposeUiTest.start(name: String) = onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left

    @Test
    fun roomForArrowsIsKeptOnlyWhileARowUnfolds() {
        var open by mutableStateOf<Boolean?>(null)
        shown({ Tree(listOf(TreeItem("a", "Alpha", icon = DittoIcons.Folder, open = open), TreeItem("b", "Beta", icon = DittoIcons.Folder)), emptySet(), {}) }) {
            val bare = start("Beta")
            assertEquals(30f, bare, "the icon stands at the row's own edge")
            assertEquals(bare, start("Alpha"))
            for (to in listOf(false, true)) {
                open = to
                waitForIdle()
                assertEquals(bare + 20, start("Beta"), "a row that does not unfold stays in line, open = $to")
                assertEquals(bare + 20, start("Alpha"))
            }
            open = null
            waitForIdle()
            assertEquals(bare, start("Beta"))
        }
    }

    @Test
    fun aLongTreeIsToldWhetherARowOutOfSightUnfolds() {
        var unfolds by mutableStateOf(false)
        shown({ Tree(TreeRows((0 until 5_000).toList(), unfolds = unfolds) { TreeItem(it, "Row $it").also { row -> asked += row.key } }, emptySet(), {}, list, Modifier.size(300.dp, 330.dp)) }) {
            val bare = start("Row 1")
            unfolds = true
            waitForIdle()
            assertEquals(bare + 20, start("Row 1"))
            assertTrue(asked.max() < 40, "asked as far as ${asked.max()}")
        }
    }
}
