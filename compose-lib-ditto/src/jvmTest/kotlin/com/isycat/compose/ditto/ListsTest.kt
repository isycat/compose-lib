package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap

/** Choosing, folding, dragging and editing in trees, lists and tables. */
@OptIn(ExperimentalTestApi::class)
class ListsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(400.dp, 500.dp).testTag("room")) { content() } } }
        test()
    }

    private fun ComposeUiTest.drag(from: Offset, to: Offset, end: () -> Unit = {}) {
        onNodeWithTag("room").performMouseInput {
            moveTo(from)
            press()
            moveTo((from + to) / 2f)
            moveTo(to)
        }
        end()
        onNodeWithTag("room").performMouseInput { release() }
        waitForIdle()
    }

    private val tree = listOf(TreeItem("a", "Alpha", open = true), TreeItem("b", "Beta", 1), TreeItem("c", "Gamma", 1, open = false), TreeItem("d", "Delta"))
    private var chosen by mutableStateOf(setOf<String>())
    private val said = mutableListOf<String>()

    @Composable
    private fun Shown() = Tree(tree, chosen, { chosen = it }, onOpen = { key, open -> said += "$key $open" }, onEnter = { said += "enter $it" }, onRename = { key, name -> said += "$key=$name" }, onMove = { keys, drop -> said += "$keys ${drop.where} ${drop.at}" })

    @Test
    fun aTreeIsWalkedByItsKeys() {
        shown({ Shown() }) {
            onNodeWithText("Beta").performClick()
            assertEquals(setOf("b"), chosen)
            val room = onNodeWithText("Beta")
            room.performKeyInput {
                pressKey(Key.DirectionDown)
                pressKey(Key.DirectionRight)
            }
            assertEquals(setOf("c"), chosen)
            assertEquals(listOf("c true"), said)
            room.performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals(setOf("a"), chosen)
            room.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } }
            assertEquals(setOf("a", "b"), chosen)
            room.performKeyInput { pressKey(Key.D) }
            assertEquals(setOf("d"), chosen)
            room.performKeyInput { pressKey(Key.Enter) }
            assertEquals("enter d", said.last())
        }
    }

    @Test
    fun aNameBegunByTwoPressesKeepsTheKeyboard() {
        shown({ Tree(tree, chosen, { chosen = it }, onEnter = { naming = it }, onRename = { key, name -> said += "$key=$name" }, onNaming = { naming = it }, naming = naming, onMove = { _, _ -> }) }) {
            onNodeWithText("Beta").performMouseInput { doubleClick() }
            waitForIdle()
            assertEquals("b", naming)
            onNode(hasSetTextAction()).assertIsFocused()
            onNode(hasSetTextAction()).performTextReplacement("Iota")
            // A press on another row keeps it, and is that row's.
            onNodeWithText("Delta").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("b=Iota"), said)
            assertEquals(null, naming)
            assertEquals(setOf("d"), chosen)
        }
    }

    /** Each place is told once, a refused one as none, and none again as it is let go, after the move. */
    @Test
    fun aTreeSaysWhereWhatIsDraggedWouldGo() {
        val over: (List<String>, Drop<String>?) -> Unit = { keys, drop -> said += "$keys ${drop?.let { "${it.where} ${it.at}" }}" }
        shown({ Tree(tree, chosen, { chosen = it }, ordered = false, refuses = { _, drop -> "no".takeIf { drop.at == "a" } }, onMove = { _, drop -> said += "moved ${drop.at}" }, onOver = over) }) {
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(100f, 115f))
                press()
                for (y in listOf(100f, 66f, 60f, 35f, 33f, 10f, 35f)) moveTo(Offset(100f, y))
            }
            waitForIdle()
            val seen = said.toList()
            assertEquals(listOf("[d] Into b", "[d] null", "[d] Into b"), seen.takeLast(3))
            assertEquals(seen.size, seen.zipWithNext().count { (one, next) -> one != next } + 1, "each once: $seen")
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf("moved b", "[d] null"), said.drop(seen.size))
        }
    }

    /** A row with nothing beside it takes things in over its whole height, one with places round it by its middle third alone. */
    @Test
    fun aRowThatRefusesItsSidesWithoutAWordIsAllMiddle() {
        var why by mutableStateOf("")
        // Alpha's lower side is the place before Beta, its first.
        val refuses = { _: List<String>, to: Drop<String> -> if (to.at in setOf("a", "b") && to.where != Drop.Where.Into) why else null }
        val over: (List<String>, Drop<String>?) -> Unit = { _, drop -> said += "${drop?.where} ${drop?.at}" }
        shown({ Tree(tree, chosen, { chosen = it }, refuses = refuses, onMove = { _, drop -> said += "moved ${drop.where} ${drop.at}" }, onOver = over) }) {
            fun at(y: Float): String? {
                onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, y)) }
                waitForIdle()
                return said.lastOrNull()
            }
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(100f, 115f))
                press()
            }
            assertEquals(listOf("After c", "Into c", "Before c"), listOf(95f, 82f, 70f).map(::at))
            assertEquals(List(3) { "Into b" }, listOf(62f, 49f, 36f).map(::at))
            assertEquals(List(3) { "Into a" }, listOf(29f, 16f, 3f).map(::at))
            // Refused with a reason, its sides stay, to say it.
            why = "Beta stands alone"
            waitForIdle()
            assertEquals(listOf("null null", "Into b", "null null"), listOf(62f, 49f, 36f).map(::at))
            why = ""
            waitForIdle()
            at(35f)
            onNodeWithTag("room").performMouseInput { release() }
            waitForIdle()
            assertEquals("moved Into b", said.last { it.startsWith("moved") })
        }
    }

    @Test
    fun aListSaysWhereWhatIsDraggedWouldGoUntilItIsTakenBack() {
        val items = listOf("Dusk", "Reef", "Moss").map { ListItem(it, it) }
        shown({ ItemList(items, null, {}, onMove = { _, _ -> said += "moved" }, onOver = { key, drop -> said += "$key ${drop?.let { "${it.where} ${it.at}" }}" }) }) {
            val end = onNodeWithText("Moss").fetchSemanticsNode().boundsInRoot
            onNodeWithText("Dusk").performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(0f, 12f))
                moveBy(Offset(0f, end.bottom - 12f - 12f))
            }
            waitForIdle()
            assertEquals("Dusk After Moss", said.last())
            onNodeWithText("Reef").performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals("Dusk null", said.last())
            assertTrue("moved" !in said)
        }
    }

    @Test
    fun theKeysGoOnFromWhatWasChosenElsewhere() {
        shown({ Shown() }) {
            onNodeWithText("Alpha").performClick()
            chosen = setOf("c")
            waitForIdle()
            onNodeWithText("Alpha").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } }
            assertEquals(setOf("c", "d"), chosen)
            chosen = setOf("b")
            waitForIdle()
            onNodeWithText("Alpha").performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(setOf("c"), chosen)
        }
    }

    // Rows are 32 high and 1 apart.
    @Test
    fun withoutAnOrderTheWholeRowTakesIn() {
        shown({ Tree(tree, chosen, { chosen = it }, ordered = false, onMove = { keys, drop -> said += "$keys ${drop.where} ${drop.at}" }) }) {
            drag(Offset(100f, 115f), Offset(100f, 35f))
            assertEquals("[d] Into b", said.last())
            drag(Offset(100f, 115f), Offset(100f, 63f))
            assertEquals(listOf("[d] Into b", "[d] Into b"), said)
        }
    }

    @Test
    fun severalPiecesAreChosenAndUnfoldedByTheirArrows() {
        val items = listOf(ListItem("a", "Alpha", open = false), ListItem("b", "Beta"), ListItem("c", "Gamma"))
        shown({ ItemList(items, chosen, { chosen = it }, onOpen = { key, open -> said += "$key $open" }) }) {
            onNodeWithText("Alpha").performMouseInput { click() }
            onNodeWithText("Gamma").performKeyInput { keyDown(Key.CtrlLeft) }
            onNodeWithText("Gamma").performMouseInput { click() }
            onNodeWithText("Gamma").performKeyInput { keyUp(Key.CtrlLeft) }
            assertEquals(setOf("a", "c"), chosen)
            onNodeWithContentDescription("Unfold Alpha").performMouseInput { click() }
            assertEquals(listOf("a true"), said)
            assertEquals(setOf("a", "c"), chosen)
        }
    }

    @Test
    fun aRowIsDraggedFromOneListIntoAnotherAndAnElementToo() {
        shown({
            Column {
                NestedList(listOf(NestedItem("m", "Module")), null, {}, onMove = { key, drop -> said += "own $key $drop" })
                NestedList(listOf(NestedItem("a", "Alpha"), NestedItem("b", "Beta")), null, {}, takes = Takes({ it is List<*> || it == "tile" }) { thing, drop -> said += "$thing ${drop.where} ${drop.at}" })
                Carriable("tile", face = { Text("Face") }) { Text("Tile") }
            }
        }) {
            // The rows are 32 high and 2 apart: Module at 0, Alpha at 32, Beta at 66, and the tile at 98.
            drag(Offset(100f, 16f), Offset(100f, 34f))
            assertEquals(listOf("[m] Before a"), said)
            drag(Offset(10f, 107f), Offset(100f, 82f))
            assertEquals("tile Into b", said.last())
            drag(Offset(10f, 107f), Offset(100f, 400f))
            assertEquals(2, said.size)
        }
    }

    /** A row that marks a place of its own while something is over it hears when to stop: as that goes elsewhere, and as it is let go. */
    @Test
    fun aTreeHearsWhatWasOverItLeave() {
        shown({
            Column {
                Tree(listOf(TreeItem("a", "Alpha")), emptySet(), {}, Modifier.size(300.dp, 60.dp), takes = Takes({ it == "tile" }, onLeave = { said += "left" }) { thing, drop, at -> said += "$thing ${drop.at} ${at.x}" })
                Carriable("tile", face = { Text("Face") }) { Text("Tile") }
            }
        }) {
            drag(Offset(10f, 69f), Offset(100f, 400f))
            assertEquals(emptyList(), said, "it was never over it")
            onAllNodes(isRoot())[0].performMouseInput {
                moveTo(Offset(10f, 69f))
                press()
                moveTo(Offset(60f, 40f))
                moveTo(Offset(100f, 16f))
                moveTo(Offset(100f, 400f))
            }
            waitForIdle()
            assertEquals(listOf("left"), said)
            onAllNodes(isRoot())[0].performMouseInput {
                moveTo(Offset(100f, 16f))
                release()
            }
            waitForIdle()
            assertEquals(listOf("left", "tile a 100.0", "left"), said)
        }
    }

    @Test
    fun aRowMadeAnewDoesWhatItNowDoesAndOnlyRowsHaveTheTreesMenu() {
        var turn by mutableStateOf(1)
        shown({
            val now = turn
            ContextMenu({ listOf(MenuItem("Around")) }) {
                Box(Modifier.size(300.dp, 200.dp)) {
                    Tree(listOf(TreeItem("a", "Alpha", locked = false, onLock = { said += "lock $now" })), chosen, { chosen = it }, Modifier.size(300.dp, 200.dp), menu = { listOf(MenuItem("Of $it $now")) })
                }
            }
        }) {
            turn = 2
            waitForIdle()
            onNodeWithContentDescription("Lock Alpha").performMouseInput { click() }
            assertEquals(listOf("lock 2"), said)
            onNodeWithText("Alpha").performMouseInput { click(button = MouseButton.Secondary) }
            onNodeWithText("Of a 2").assertExists()
            assertEquals(setOf("a"), chosen)
            onNodeWithText("Of a 2").performClick()
            onNodeWithTag("room").performMouseInput { click(Offset(100f, 150f), MouseButton.Secondary) }
            onNodeWithText("Around").assertExists()
        }
    }

    @Test
    fun aRowsMenuPutAwayLeavesTheTreeItsKeys() {
        shown({ Tree(listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta")), chosen, { chosen = it }, Modifier.size(300.dp, 200.dp), menu = { listOf(MenuItem("Of $it")) }) }) {
            onNodeWithText("Alpha").performMouseInput { click(button = MouseButton.Secondary) }
            onNodeWithText("Of a").assertExists()
            onAllNodes(isRoot())[1].performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            onNodeWithText("Of a").assertDoesNotExist()
            onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(setOf("b"), chosen)
        }
    }

    @Test
    fun aNestedListIsWalkedByItsKeys() {
        var picked by mutableStateOf<String?>(null)
        val items = listOf(NestedItem("a", "Alpha", open = true), NestedItem("b", "Beta", 1), NestedItem("c", "Gamma", open = false))
        shown({ NestedList(items, picked, { picked = it }, onOpen = { key, open -> said += "$key $open" }, onEnter = { said += "enter $it" }) }) {
            onNodeWithText("Beta").performClick()
            val list = onNodeWithText("Beta")
            list.performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.DirectionRight); pressKey(Key.Enter) }
            assertEquals("c", picked)
            assertEquals(listOf("c true", "enter c"), said)
            picked = "b"
            waitForIdle()
            list.performKeyInput { pressKey(Key.DirectionLeft) }
            assertEquals("a", picked)
        }
    }

    /** Names the second of two in the list [shown] draws, in every way the typing can end. */
    private fun named(shown: @Composable () -> Unit) = shown(shown) {
        val field = onNode(hasSetTextAction())
        fun typed(ends: () -> Unit): String? {
            naming = "b"
            waitForIdle()
            field.assertIsFocused()
            field.performTextReplacement("Bore hole")
            ends()
            waitForIdle()
            field.assertDoesNotExist()
            return said.removeLast()
        }
        assertEquals("b=Bore hole", typed { field.performKeyInput { pressKey(Key.Enter) } })
        assertEquals("b=null", typed { field.performKeyInput { pressKey(Key.Escape) } })
        assertEquals("b=Bore hole", typed { onNodeWithText("Alpha").performMouseInput { click() } })
        assertEquals("b=null", typed { field.performTextReplacement("Beta"); field.performKeyInput { pressKey(Key.Enter) } })
        // The keys go to the field alone, and a drag in it chooses text.
        assertEquals("b=Bore hole", typed {
            field.performKeyInput { pressKey(Key.Spacebar); pressKey(Key.DirectionUp); pressKey(Key.DirectionLeft) }
            field.performMouseInput { moveTo(center); press(); moveBy(Offset(-10f, -40f)); moveBy(Offset(0f, -20f)); release() }
            field.assertIsFocused()
            field.performKeyInput { pressKey(Key.Enter) }
        })
    }

    @Test
    fun aNestedListsRowIsNamedWhereItStands() {
        var picked by mutableStateOf<String?>("a")
        named {
            NestedList(listOf(NestedItem("a", "Alpha"), NestedItem("b", "Beta", 1)), picked, { picked = it }, onRename = { naming = it }, onMove = { key, _ -> said += "moved $key" }, naming = naming, onName = { key, name ->
                said += "$key=$name"
                naming = null
            })
        }
        assertEquals("a", picked)
        assertEquals(emptyList(), said)
    }

    @Test
    fun aNestedListHasItsKeysBackAfterAName() {
        var picked by mutableStateOf<String?>("b")
        shown({ NestedList(listOf(NestedItem("a", "Alpha"), NestedItem("b", "Beta")), picked, { picked = it }, onRename = { naming = it }, naming = naming, onName = { _, _ -> naming = null }) }) {
            onNodeWithText("Beta").performClick()
            onNodeWithText("Beta").performKeyInput { pressKey(Key.F2) }
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            onNodeWithText("Beta").performKeyInput { pressKey(Key.DirectionUp) }
            assertEquals("a", picked)
        }
    }

    @Test
    fun aPieceIsNamedWhereItStands() {
        for (about in listOf("", "Another line")) {
            var picked by mutableStateOf<String?>("a")
            named {
                ItemList(listOf(ListItem("a", "Alpha"), ListItem("b", "Beta", "12 mm", about = about)), picked, { picked = it }, onMove = { key, _ -> said += "moved $key" }, naming = naming, onName = { key, name ->
                    said += "$key=$name"
                    naming = null
                })
            }
            assertEquals(emptyList(), said)
        }
    }

    @Test
    fun aPieceHasTheKeyboardBackAfterItsName() {
        var picked by mutableStateOf<String?>(null)
        shown({ ItemList(listOf(ListItem("a", "Alpha"), ListItem("b", "Beta")), picked, { picked = it }, naming = naming, onName = { _, _ -> naming = null }) }) {
            naming = "b"
            waitForIdle()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(null, picked)
            onNodeWithText("Beta").assertIsFocused()
        }
    }

    @Test
    fun aProgramKeepsItsLettersAndHearsAMiddlePress() {
        shown({ Tree(tree, chosen, { chosen = it }, onMiddle = { said += "middle $it" }, letters = false) }) {
            onNodeWithText("Beta").performClick()
            onNodeWithText("Beta").performKeyInput { pressKey(Key.D) }
            assertEquals(setOf("b"), chosen)
            onNodeWithText("Beta").performKeyInput { pressKey(Key.DirectionDown) }
            assertEquals(setOf("c"), chosen)
            onNodeWithText("Delta").performMouseInput { click(button = MouseButton.Tertiary) }
            waitForIdle()
            assertEquals(listOf("middle d"), said)
            assertEquals(setOf("c"), chosen)
        }
    }

    @Test
    fun whatCannotBePickedStaysUnpicked() {
        var picked by mutableStateOf<String?>(null)
        shown({ ItemList(listOf(ListItem("a", "Grass"), ListItem("b", "Ferns", "No model", pickable = false)), picked, { picked = it }, onRemove = { said += "remove $it" }) }) {
            onNodeWithText("Ferns").performClick()
            assertEquals(null, picked)
            onNodeWithContentDescription("Remove Ferns").performClick()
            assertEquals(listOf("remove b"), said)
            onNodeWithText("Grass").performClick()
            assertEquals("a", picked)
        }
    }

    @Test
    fun f2RenamesWhereItStands() {
        shown({ Shown() }) {
            onNodeWithText("Beta").performClick()
            onNodeWithText("Beta").performKeyInput { pressKey(Key.F2) }
            onNode(hasSetTextAction()).performTextReplacement("Bore")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("b=Bore"), said)
            onNode(hasSetTextAction()).assertDoesNotExist()
        }
    }

    @Test
    fun aRowsCrossShowsUnderThePointerAndTakesOnlyThatRowOut() {
        val rows = listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta", onRemove = { said += "remove b" }))
        shown({ Tree(rows, chosen, { chosen = it }) }) {
            onNodeWithContentDescription("Remove Beta").assertDoesNotExist()
            onNodeWithText("Alpha").performMouseInput { moveTo(center) }
            onNodeWithContentDescription("Remove Alpha").assertDoesNotExist()
            onNodeWithText("Beta").performMouseInput { moveTo(center) }
            onNodeWithContentDescription("Remove Beta").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("remove b"), said)
            assertEquals(emptySet(), chosen)
        }
    }

    @Test
    fun aRowsLockLocksWithoutChoosingAndOnePressOnTheRowStillChooses() {
        var locked by mutableStateOf(false)
        shown({ Tree(listOf(TreeItem("a", "Alpha", onRemove = null, locked = locked, onLock = { locked = it })), chosen, { chosen = it }) }) {
            onNodeWithContentDescription("Lock Alpha").performMouseInput { click() }
            waitForIdle()
            assertTrue(locked)
            assertEquals(emptySet(), chosen)
            onNodeWithText("Alpha").performMouseInput { click() }
            waitForIdle()
            assertEquals(setOf("a"), chosen)
            onNodeWithContentDescription("Unlock Alpha").performMouseInput { click() }
            waitForIdle()
            assertFalse(locked)
        }
    }

    @Test
    fun everyRowShowsItsEyeWithoutThePointer() {
        val rows = listOf(TreeItem("a", "Alpha", onRemove = null, hidden = false), TreeItem("b", "Beta", onRemove = null, locked = false, onLock = {}, hidden = false))
        shown({ Tree(rows, chosen, { chosen = it }) }) {
            onNodeWithContentDescription("Hide Alpha").assertExists()
            onNodeWithContentDescription("Hide Beta").assertExists()
        }
    }

    @Test
    fun aRowsEyeAndLockStandAtOneHeight() {
        shown({ Tree(listOf(TreeItem("a", "Alpha", onRemove = null, locked = false, onLock = {}, hidden = false)), chosen, { chosen = it }) }) {
            val lock = onNodeWithContentDescription("Lock Alpha").fetchSemanticsNode().boundsInRoot
            val eye = onNodeWithContentDescription("Hide Alpha").fetchSemanticsNode().boundsInRoot
            assertEquals(lock.center.y, eye.center.y)
        }
    }

    /** On a wide touch screen: the buttons that come under a pointer are on the chosen row, and a long press is a right press. */
    @Test
    fun aFingerReachesWhatAMouseDoes() {
        val asked = mutableListOf<String>()
        val rows = listOf(TreeItem("a", "Alpha", onRemove = {}, hidden = false), TreeItem("b", "Beta", onRemove = {}, hidden = false))
        shown({ ContextMenu({ asked += "around"; emptyList() }) { Tree(rows, chosen, { chosen = it }, menu = { asked += it; listOf(MenuItem("Rename $it")) }) } }) {
            onNodeWithText("Beta").performTouchInput { click() }
            waitForIdle()
            assertEquals(setOf("b"), chosen)
            onNodeWithContentDescription("Hide Beta").assertExists()
            onNodeWithContentDescription("Remove Beta").assertExists()
            onNodeWithContentDescription("Remove Alpha").assertDoesNotExist()
            onNodeWithText("Alpha").performTouchInput { longClick() }
            waitForIdle()
            onNodeWithText("Rename a").assertExists()
            assertEquals(listOf("a"), asked.distinct(), "only the row's own menu")
            assertEquals(setOf("a"), chosen, "the menu speaks of its row")
        }
    }

    @Test
    fun aFingerThatRestsOnAButtonOpensItsMenuAndDoesNotPressIt() {
        val heard = mutableListOf<String>()
        shown({ ContextMenu({ listOf(MenuItem("Copy")) }) { Button("Send", { heard += "sent" }) } }) {
            onNodeWithText("Send").performTouchInput {
                down(center)
                moveBy(Offset(60f, 0f))
                advanceEventTime(800)
                up()
            }
            waitForIdle()
            onNodeWithText("Copy").assertDoesNotExist()
            heard.clear()
            onNodeWithText("Send").performTouchInput { longClick() }
            waitForIdle()
            onNodeWithText("Copy").assertExists()
            assertEquals(emptyList(), heard)
        }
    }

    /** A tree of files as a program shows one: a press opens, and the program says whose name is typed. */
    private var naming by mutableStateOf<String?>(null)

    @Test
    fun aPressIsHeardOnceAndOnlyWithoutCtrlOrShift() {
        shown({ Tree(tree, chosen, { chosen = it }, onPress = { said += "press $it" }) }) {
            onNodeWithText("Beta").performMouseInput { moveTo(center); press() }
            waitForIdle()
            // Nothing here can be dragged, so it is chosen as it goes down.
            assertEquals(setOf("b"), chosen)
            onNodeWithText("Beta").performMouseInput { release() }
            onNodeWithText("Beta").performKeyInput { pressKey(Key.DirectionDown) }
            onNodeWithText("Beta").performKeyInput { keyDown(Key.CtrlLeft) }
            onNodeWithText("Delta").performMouseInput { click() }
            onNodeWithText("Beta").performKeyInput { keyUp(Key.CtrlLeft) }
            onNodeWithText("Beta").performMouseInput { click(button = MouseButton.Tertiary) }
            waitForIdle()
            assertEquals(setOf("c", "d"), chosen)
            assertEquals(listOf("press b"), said)
        }
    }

    @Test
    fun theProgramSaysWhoseNameIsTyped() {
        val making = listOf(TreeItem("new", "", 1, asks = "Name it"))
        shown({ Tree(tree.take(1) + making + tree.drop(1), chosen, { chosen = it }, onRename = { key, name -> said += "$key=$name" }, onNaming = { naming = it }, naming = naming, files = true) }) {
            onNodeWithText("Beta").performClick()
            onNodeWithText("Beta").performKeyInput { pressKey(Key.F2) }
            onNode(hasSetTextAction()).assertDoesNotExist()
            naming = "new"
            waitForIdle()
            onNodeWithText("Name it").assertIsDisplayed()
            onNode(hasSetTextAction()).performTextReplacement("Iota")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("new=Iota"), said)
            assertEquals(null, naming)
            naming = "new"
            waitForIdle()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals(null, naming)
            assertEquals(1, said.size)
        }
    }

    @Test
    fun aRowCutOffAtTheEdgeComesInByWhatIsMissing() {
        val list = LazyListState()
        shown({ Box(Modifier.height(320.dp)) { Tree((0..99).map { TreeItem("$it", "Row $it") }, chosen, { chosen = it }, lazy = list) } }) {
            // Ten rows and gaps are 330 high: the tenth lacks its last 9.
            onNodeWithText("Row 9").performClick()
            waitForIdle()
            assertEquals(0 to 9, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
            // By the keys the next is 32 and a gap further down, and clear of a fade of 40.
            onNodeWithText("Row 9").performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
            assertEquals(9 + 33 + 40, list.firstVisibleItemIndex * 33 + list.firstVisibleItemScrollOffset)
        }
    }

    @Test
    fun aTreesRowsStandAsFarApartAsTheProgramSays() {
        var gap by mutableStateOf(1.dp)
        shown({ Tree(listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta")), emptySet(), {}, gap = gap) }) {
            fun apart() = onNodeWithText("Beta").fetchSemanticsNode().positionInRoot.y - onNodeWithText("Alpha").fetchSemanticsNode().positionInRoot.y
            assertEquals(33f, apart())
            gap = 0.dp
            waitForIdle()
            assertEquals(32f, apart())
        }
    }

    // Rows are 32 high and 1 apart: a at 0, b at 33, c at 66, d at 99.
    @Test
    fun aRowIsDraggedBesideAnotherOrIntoIt() {
        shown({ Shown() }) {
            drag(Offset(100f, 115f), Offset(100f, 36f))
            assertEquals("[d] Before b", said.last())
            drag(Offset(100f, 115f), Offset(100f, 82f))
            assertEquals("[d] Into c", said.last())
        }
    }

    @Test
    fun aRowNeverGoesIntoItselfAndEscapePutsItBack() {
        shown({ Shown() }) {
            drag(Offset(100f, 16f), Offset(100f, 49f))
            assertEquals(emptyList(), said)
            drag(Offset(100f, 115f), Offset(100f, 36f)) { onNodeWithText("Alpha").performKeyInput { pressKey(Key.Escape) } }
            assertEquals(emptyList(), said)
        }
    }

    @Test
    fun chosenRowsAreDraggedTogether() {
        chosen = setOf("b", "c")
        shown({ Shown() }) {
            drag(Offset(100f, 49f), Offset(100f, 127f))
            assertEquals("[b, c] After d", said.last())
        }
    }

    @Test
    fun itemsAreSwitchedAndPickedApart() {
        var on by mutableStateOf(true)
        shown({ ItemList(listOf(ListItem("m", "Mirror", on = on)), null, { said += "picked $it" }, onSwitch = { _, to -> on = to }, onRemove = { said += "removed $it" }) }) {
            onNodeWithContentDescription("Mirror").performClick()
            assertEquals(false, on)
            onNodeWithText("Mirror").performClick()
            onNodeWithContentDescription("Remove Mirror").performClick()
            assertEquals(listOf("picked m", "removed m"), said)
        }
    }

    private class Card(var name: String, var cost: Int)

    @Test
    fun aHeadingSortsTurnsRoundAndLetsGo() {
        val state = TableState()
        val columns = listOf(TableColumn<Card>("name", "name", { it.name }), TableColumn("cost", "cost", { it.cost.toString() }, numeric = true))
        val rows = listOf(Card("Tide", 10), Card("Ember", 9))
        shown({ Table(rows, columns, { it.name }, state = state) }) {
            fun order() = state.sorted(rows, columns).map { it.cost }
            onNodeWithText("cost").performClick()
            assertEquals(listOf(9, 10), order())
            mainClock.advanceTimeBy(500)
            onNodeWithText("cost").performClick()
            assertEquals(listOf(10, 9), order())
            mainClock.advanceTimeBy(500)
            onNodeWithText("cost").performClick()
            assertEquals(null, state.sortedBy)
        }
    }

    @Test
    fun aCellIsEditedAndEnterGoesDown() {
        val columns = listOf(TableColumn<Card>("name", "name", { it.name }, onEdit = { _, text -> said += text }), TableColumn("cost", "cost", { it.cost.toString() }, onEdit = { _, text -> said += text }))
        val rows = listOf(Card("Tide", 10), Card("Ember", 9))
        var chosen by mutableStateOf(setOf<String>())
        shown({ Table(rows, columns, { it.name }, chosen = chosen, onChoose = { chosen = it }) }) {
            onNodeWithText("Tide").performClick()
            onNodeWithText("Tide").performKeyInput { pressKey(Key.Enter) }
            onNode(hasSetTextAction()).performTextReplacement("Tidal")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            onNode(hasSetTextAction()).performTextReplacement("11")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("Tidal", "11"), said)
            assertEquals(setOf("Ember"), chosen)
        }
    }

    private val parts = listOf("C12", "C2", "C4", "C8")
    private val partColumns = listOf(TableColumn<String>("part", "Part", { it }), TableColumn("value", "Value", { "value of $it" }))

    @Test
    fun aPressPicksACellAndADragOrShiftAllUpToAnother() {
        var chosen by mutableStateOf(setOf<String>())
        shown({ Table(parts, partColumns, { it }, Modifier.size(400.dp, 200.dp), chosen = chosen, onChoose = { chosen = it }, numbers = true) }) {
            onNodeWithText("C2").performClick()
            assertEquals(setOf("C2"), chosen)
            mainClock.advanceTimeBy(500)
            onNodeWithText("C2").performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(170f, 0f))
                moveBy(Offset(0f, 32f))
                release()
            }
            assertEquals(setOf("C2", "C4"), chosen)
            // The number picks the row whole.
            onNodeWithText("4").performClick()
            assertEquals(setOf("C8"), chosen)
        }
    }

    @Test
    fun picksAreBlocksOfCellsAndTheProgramsRowsAreWhole() {
        val picks = CellPicks<String>()
        val all = listOf("a", "b", "c")
        picks.pick(setOf("1", "2"), setOf("a", "b"))
        picks.pick(setOf("3"), setOf("c"), adds = true)
        picks.take("1", "a")
        assertEquals(listOf(setOf("b"), setOf("a", "b"), setOf("c")), listOf("1", "2", "3").map { picks.of(it, all) })
        picks.take("3", "c")
        assertEquals(setOf("1", "2"), picks.rows(all))
        picks.given(setOf("1", "2"), all)
        assertEquals(setOf("b"), picks.of("1", all))
        picks.given(setOf("2"), all)
        assertEquals(setOf("a", "b", "c"), picks.of("2", all))
        assertEquals(emptySet(), picks.of("1", all))
    }

    @Test
    fun aTabularListPicksWholeRowsAndADragBesideThemThoseItTouches() {
        val state = TabularState()
        var picked by mutableStateOf(setOf<String>())
        shown({ TabularList(parts, partColumns, { it }, picked, { picked = it }, Modifier.size(400.dp, 260.dp).testTag("list"), state, pickable = { it != "C4" }) }) {
            onNodeWithText("Part").performClick()
            onNodeWithText("value of C8").performClick()
            assertEquals(setOf("C8"), picked)
            onNodeWithText("C2").performKeyInput { pressKey(Key.DirectionUp) }
            // C4 can't be picked: C2 comes before C8, and after neither stands C12.
            assertEquals(setOf("C2"), picked)
            onNodeWithText("C4").performClick()
            assertEquals(setOf("C2"), picked)
            onNodeWithTag("list").performMouseInput {
                moveTo(Offset(200f, 240f))
                press()
                moveTo(Offset(180f, 230f))
                moveTo(Offset(160f, 80f))
                release()
            }
            assertEquals(setOf("C8", "C12"), picked)
            onNodeWithTag("list").performMouseInput { click(Offset(200f, 240f)) }
            assertEquals(emptySet(), picked)
            mainClock.advanceTimeBy(500)
            onNodeWithText("Part").performClick()
            assertEquals(listOf("C12", "C8", "C4", "C2"), state.sorted(parts, partColumns))
        }
    }

    @Test
    fun aGroupFoldsAwayUnderItsName() {
        val state = TabularState()
        shown({ GroupedTabularList(listOf(TabularGroup("Capacitors", parts), TabularGroup("Resistors", listOf("R1"))), partColumns, { it }, emptySet(), {}, Modifier.size(400.dp, 300.dp), state) }) {
            onNodeWithText("Capacitors").performClick()
            onNodeWithText("C2").assertDoesNotExist()
            onNodeWithText("R1").assertIsDisplayed()
            assertEquals(setOf("Capacitors"), state.folded)
        }
    }

    @Test
    fun aListStaysInOneColumnWhereItIsAsked() {
        var one by mutableStateOf(false)
        shown({ Box(Modifier.requiredWidth(720.dp)) { ItemList(listOf(ListItem("a", "Alpha"), ListItem("b", "Beta")), null, {}, oneColumn = one) } }) {
            fun left(name: String) = onNodeWithText(name).fetchSemanticsNode().boundsInRoot.left
            assertTrue(left("Alpha") < left("Beta"))
            one = true
            waitForIdle()
            assertEquals(left("Alpha"), left("Beta"))
        }
    }

    @Test
    fun aSectionsArrowIsTheLastInItsHeadingAndItsIconStandsClear() {
        shown({
            Box(Modifier.width(300.dp)) {
                Section("Brush", DittoIcons.Edit, open = false, onFold = {}, lead = { Box(Modifier.testTag("lead").size(4.dp)) }, actions = { Box(Modifier.testTag("own").size(20.dp)) }) {}
            }
        }) {
            // 16 and 14 after it; and at the right the arrow's 14 and 6 before it.
            assertEquals(30f, onNodeWithTag("lead", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left)
            assertEquals(280f, onNodeWithTag("own", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right)
        }
    }

    @Test
    fun columnsMakeRoomByHowSpareTheyAreAndKeepTheirPlaces() {
        val columns = listOf(TableColumn<Card>("a", "a", { "" }, 200.dp), TableColumn("b", "b", { "" }, 100.dp, spare = 1), TableColumn("c", "c", { "" }, 100.dp, spare = 2))
        val state = TableState()
        assertEquals(listOf("a", "b"), state.laid(columns, 310.dp).map { it.first.key })
        state.move("c", "a", listOf("a", "b", "c"))
        assertEquals(listOf("c", "a", "b"), TableState(state.saved).laid(columns, 800.dp).map { it.first.key })
        assertEquals(800f, state.laid(columns, 800.dp).sumOf { it.second.value.toDouble() }.toFloat(), 0.1f)
    }

    @Test
    fun theLaneOfAScrollbarGoesWhereItIsPressed() {
        val list = LazyListState()
        shown({ Box(Modifier.height(290.dp)) { Row { Tree((0..99).map { TreeItem(it, "Row $it") }, emptySet(), {}, Modifier.weight(1f), lazy = list); Scrollbar(scrolled(list)) } } }) {
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(394f, 285f))
                press()
                release()
            }
            waitForIdle()
            onNodeWithText("Row 99").assertIsDisplayed()
            assertTrue(list.firstVisibleItemIndex > 80)
        }
    }

    @Test
    fun whatIsLongHasABarAndWhatEndsSoonFades() {
        assertFalse(barred(had = false, content = 300f, viewport = 100f, rows = 10))
        assertTrue(barred(had = false, content = 301f, viewport = 100f, rows = 10))
        assertTrue(barred(had = false, content = 250f, viewport = 100f, rows = 201))
        // Back only under 2 heights.
        assertTrue(barred(had = true, content = 200f, viewport = 100f, rows = 200))
        assertFalse(barred(had = true, content = 199f, viewport = 100f, rows = 200))
        // Nothing known yet: as it was.
        assertFalse(barred(had = false, content = 900f, viewport = 0f, rows = 900))
    }

    /** [rows] rows, 40 high, in 200: 5 show at once. A press low in the lane goes there where a bar is, and reaches the row where none is. */
    private fun ComposeUiTest.laneTakesThePress(said: MutableList<String>, list: LazyListState): Boolean {
        val before = said.size
        val from = list.firstVisibleItemIndex
        onNodeWithTag("room").performMouseInput { moveTo(Offset(394f, 150f)); press(); release() }
        waitForIdle()
        assertTrue(said.size > before != list.firstVisibleItemIndex > from, "the press went to the row or to the bar")
        return said.size == before
    }

    @Composable
    private fun Rows(count: Int, list: LazyListState, kind: ScrollKind? = null) = ScrollHints(list, Modifier.fillMaxWidth().height(200.dp), kind) {
        LazyColumn(Modifier.fillMaxWidth(), list) {
            items(count) { Box(Modifier.fillMaxWidth().height(40.dp).pressable(RectangleShape) { said += "$it" }) }
        }
    }

    @Test
    fun aListOpensWithTheFadeOrTheBarByItsLength() {
        for ((count, bar) in listOf(12 to false, 40 to true)) {
            val list = LazyListState()
            shown({ Rows(count, list) }) { assertEquals(bar, laneTakesThePress(said, list), "$count rows") }
        }
    }

    @Test
    fun byTouchALongListKeepsTheFade() = shown({
        DittoTheme(Scheme.Dark, touch = true, reduceMotion = true) { Rows(40, touched) }
    }) { assertFalse(laneTakesThePress(said, touched)) }

    private val touched = LazyListState()

    @Test
    fun anAppFixesTheFadeOrTheBar() {
        for ((count, kind) in listOf(12 to ScrollKind.Bar, 40 to ScrollKind.Fade)) {
            val list = LazyListState()
            shown({ Rows(count, list, kind) }) { assertEquals(kind == ScrollKind.Bar, laneTakesThePress(said, list), "$count rows") }
        }
    }

    @Test
    fun aGrowingListTakesTheBarOnlyOnceNoOneScrolls() {
        val list = LazyListState()
        var count by mutableIntStateOf(12)
        val hold = CompletableDeferred<Unit>()
        fun ComposeUiTest.rested() {
            waitForIdle()
            mainClock.advanceTimeBy(300)
            waitForIdle()
        }
        shown({
            Rows(count, list)
            LaunchedEffect(count) { if (count == 40) list.scroll { hold.await() } }
        }) {
            count = 40
            rested()
            assertFalse(laneTakesThePress(said, list), "scrolling still")
            hold.complete(Unit)
            rested()
            assertTrue(laneTakesThePress(said, list), "at rest")
            // Shorter again, but not under 2 heights: the bar stays.
            runOnIdle { list.requestScrollToItem(0); count = 12 }
            rested()
            assertTrue(laneTakesThePress(said, list), "12 rows, the bar kept")
            runOnIdle { list.requestScrollToItem(0); count = 9 }
            rested()
            assertFalse(laneTakesThePress(said, list), "9 rows")
        }
    }

    @Test
    fun hintsStandAtOnceAsAnAreaOpensAndFadeOnceItScrolls() {
        val scroll = ScrollState(0)
        val scene = ImageComposeScene(200, 200) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = false) {
                ScrollColumn(Modifier.fillMaxSize().background(Color.Black), scroll) { repeat(3) { Box(Modifier.fillMaxWidth().height(100.dp).background(Color.Red)) } }
            }
        }
        var clock = 0L

        /** Half a second of frames: each one's red just inside the top and the bottom edge. */
        fun drawn() = List(30) {
            val pixels = Bitmap.makeFromImage(scene.render(clock))
            clock += 16_000_000
            ((pixels.getColor(20, 2) shr 16) and 0xFF) to ((pixels.getColor(20, 197) shr 16) and 0xFF)
        }
        try {
            val opening = drawn()
            assertTrue(opening.all { it.second < 100 }, "more below: it fades out there from the first frame, $opening")
            runBlocking { scroll.scrollTo(50) }
            val scrolled = drawn()
            assertTrue(scrolled.last().first < 100, "more above now: $scrolled")
            assertTrue(scrolled.map { it.first }.distinct().size > 3, "it fades in there: $scrolled")
        } finally {
            scene.close()
        }
    }

    @Test
    fun aGridOfElementsStaysOpenIsSearchedAndIsDraggedOut() {
        val groups = listOf(PickGroup("Controls", listOf("Button", "Slider").map { name -> Pick(name, name, "About $name") {} }), PickGroup("Layout", listOf(Pick("Row", "Row") {})))
        shown({
            Column {
                PickerGrid(groups, { said += it }, "Search elements", Modifier.height(260.dp), carried = { "a $it" })
                Box(Modifier.size(200.dp, 60.dp).testTag("canvas").takesCarried({ _, _ -> true }, { thing, _ -> said += "$thing" }))
            }
        }) {
            onNodeWithText("Row").performClick()
            onNodeWithText("Button").performClick()
            assertEquals(listOf("Row", "Button"), said)
            val canvas = onNodeWithTag("canvas").getBoundsInRoot()
            val slider = onNodeWithText("Slider").getBoundsInRoot()
            onRoot().performMouseInput {
                moveTo(Offset((slider.left.value + 20) * density, (slider.top.value + 10) * density)); press()
                moveBy(Offset(0f, 20f))
                moveTo(Offset((canvas.left.value + 30) * density, (canvas.top.value + 30) * density)); release()
            }
            waitForIdle()
            assertEquals("a Slider", said.last())
            onNode(hasSetTextAction()).performTextInput("sli")
            waitForIdle()
            onNodeWithText("Layout").assertDoesNotExist()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals("Slider", said.last())
        }
    }

    private val elements = listOf(
        PickGroup("Controls", listOf(Pick("Text", "Text", "Words on the screen") {}, Pick("Slider", "Slider", "Sets a number") {}, Pick("Button", "Button", "Does something once pressed") {}, Pick("Switch", "Switch") {})),
        PickGroup("The game's", listOf(Pick("Thumb", "Thumb") {}, Pick("HealthBar", "HealthBar", "How well one is") {})),
    )

    @Test
    fun theKeysGoAboutAGridOfElementsAcrossItsGroups() {
        shown({ PickerGrid(elements, { said += it }, "Search elements", Modifier.width(300.dp), focused = true, columns = 3, height = 300.dp) }) {
            val search = onNode(hasSetTextAction())
            fun picks(keys: List<Key>) = search.performKeyInput { for (key in keys) pressKey(key) }.let { waitForIdle() }
            // Nothing is lit until the arrows are used, and nothing is picked by mistake.
            picks(listOf(Key.Enter))
            assertEquals(emptyList(), said)
            picks(listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionRight, Key.Enter))
            assertEquals("Button", said.last())
            // From the third column into a row of one, on into the next group, and no further than its last row.
            picks(listOf(Key.DirectionDown, Key.Enter))
            assertEquals("Switch", said.last())
            picks(listOf(Key.DirectionDown, Key.Enter))
            assertEquals("Thumb", said.last())
            picks(listOf(Key.DirectionRight, Key.DirectionDown, Key.Enter))
            assertEquals("HealthBar", said.last())
            picks(listOf(Key.DirectionUp, Key.DirectionUp, Key.Enter))
            assertEquals("Text", said.last())
        }
    }

    @Test
    fun elementsAreFoundByNameThenByCapitalsThenByWhatIsSaidOfThem() {
        shown({ PickerGrid(elements, { said += it }, "Search elements", Modifier.height(400.dp)) }) {
            val search = onNode(hasSetTextAction())
            fun first(words: String): String {
                search.performTextReplacement(words)
                waitForIdle()
                search.performKeyInput { pressKey(Key.Enter) }
                return said.last()
            }
            // Thumb holds an h and a b too, and stands before it.
            assertEquals("HealthBar", first("hb"))
            assertEquals("Slider", first("number"))
            onNodeWithText("Text").assertDoesNotExist()
            // By its name before what another has said about it.
            assertEquals("Switch", first("w"))
            assertEquals("Button", first("something pressed"))
        }
    }

    @Test
    fun whatIsCarriedFromAGridHasTheProgramsFaceWhichChanges() {
        var where by mutableStateOf("Nowhere")
        shown({
            Column {
                PickerGrid(elements, {}, "Search elements", Modifier.height(260.dp), carried = { it }, face = { CarriedLabel("$it: $where") })
                Box(Modifier.size(200.dp, 60.dp).takesCarried({ _, _ -> true.also { where = "Before Counter" } }, { _, _ -> }))
            }
        }) {
            val text = onNodeWithText("Text").getBoundsInRoot()
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(text.left.toPx() + 5, text.top.toPx() + 5)); press()
                moveBy(Offset(0f, 20f))
            }
            waitForIdle()
            onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, 290f)) }
            waitForIdle()
            assertEquals("Before Counter", where)
            onNodeWithTag("room").performMouseInput { release() }
        }
    }

    /** A drag that an engine hears, over the outline beside its picture. */
    @Test
    fun aProgramCarriesByItselfIntoATreeAndIsToldWhereThePointerIs() {
        lateinit var carry: Carry
        val outline = Takes<String>({ it == "element" }, { _, drop, at -> if (drop.at == "d") "Not at ${at.x.toInt()}" else null }) { thing, drop, at -> said += "$thing ${drop.where} ${drop.at} ${at.x.toInt()}" }
        shown({
            carry = rememberCarry()
            Tree(tree, emptySet(), {}, takes = outline)
            CarryFace(carry) { CarriedLabel("Carried $it") }
        }) {
            // Rows are 32 high and 1 apart: Alpha at 0, Beta at 33, Gamma at 66, Delta at 99.
            runOnIdle { assertTrue(carry.over("element", Offset(250f, 49f))) }
            waitForIdle()
            assertEquals("element", carry.thing)
            assertEquals(null, carry.refused)
            runOnIdle { assertTrue(carry.drop()) }
            assertEquals(listOf("element Into b 250"), said)
            assertEquals(null, carry.thing)

            runOnIdle { assertTrue(carry.over("element", Offset(260f, 115f))) }
            assertEquals("Not at 260", carry.refused)
            runOnIdle { assertFalse(carry.drop(), "a place that refuses takes nothing") }
            runOnIdle { assertFalse(carry.over("else", Offset(250f, 49f))) }
            runOnIdle { carry.over("element", Offset(250f, 49f)); carry.leave() }
            runOnIdle { assertFalse(carry.drop(), "taken back") }
            assertEquals(1, said.size)
        }
    }

    @Test
    fun aPiecesOwnButtonStandsBeforeItsEyeAndThatBeforeItsCross() {
        shown({ ItemList(listOf(ListItem("a", "Alpha", hidden = false, trail = { Text("own") })), null, {}, onRemove = {}) }) {
            val lefts = listOf(onNodeWithText("own"), onNodeWithContentDescription("Hide Alpha"), onNodeWithContentDescription("Remove Alpha")).map { it.getBoundsInRoot().left }
            assertEquals(lefts.sorted(), lefts)
        }
    }

    @Test
    fun severalRowsDraggedStayChosen() {
        chosen = setOf("b", "c")
        shown({ Shown() }) {
            // Rows are 32 high and 1 apart: Beta at 33, Delta at 99.
            drag(Offset(100f, 49f), Offset(100f, 127f))
            assertEquals(listOf("[b, c] After d"), said)
            assertEquals(setOf("b", "c"), chosen)
            onNodeWithText("Beta").performMouseInput { click() }
            assertEquals(setOf("b"), chosen)
        }
    }
}
