package com.isycat.compose.ditto

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Wiring and arranging nodes with a mouse. A at 0,0, B at 300,0 and C, wired to nothing, at 120,200. */
@OptIn(ExperimentalTestApi::class)
class GraphTest {
    private val said = mutableListOf<String>()
    private val number = SocketKind("Number", Color.Yellow, SocketShape.Diamond)
    private val picture = SocketKind("Picture", Color.Blue)

    /** A kind says how large its sockets are, as a jack is larger than a dot, and one that fits is 2 larger. */
    @Test
    fun aSocketIsAsLargeAsItsKindSays() {
        val drawn = mutableSetOf<Float>()
        val jack = object : SocketKind("Sound", Color.Green) {
            override val radius get() = 7.dp
            override fun DrawScope.socket(at: Offset, radius: Float, wired: Boolean, ground: Color, color: Color) {
                drawn += radius / density
            }
        }
        var state by mutableStateOf(SocketState.Rest)
        runComposeUiTest {
            setContent { DittoTheme { NodeCard(GraphNode("a", "A", Offset.Zero, NodeWork.Makes, listOf(NodeRow.Output("out", "Out", jack))), state = { state }) } }
            waitForIdle()
            assertEquals(setOf(7f), drawn)
            state = SocketState.Fits
            waitForIdle()
            assertEquals(setOf(7f, 9f), drawn)
        }
    }
    private val nodes = listOf(
        GraphNode("A", "A", Offset.Zero, NodeWork.Makes, listOf(NodeRow.Output("out", "Out", number)), width = 160.dp),
        GraphNode("B", "B", Offset(300f, 0f), NodeWork.Changes, listOf(NodeRow.Input("in", "In", number), NodeRow.Input("pic", "Picture", picture)), width = 160.dp),
        GraphNode("C", "C", Offset(120f, 200f), NodeWork.Maths, listOf(NodeRow.Input("in", "In", number), NodeRow.Output("out", "Out", number)), width = 160.dp),
    )
    private val wired = listOf(Wire(Socket("A", "out"), Socket("B", "in")))
    private val look = GraphLook(Offset(50f, 50f))
    /** Whether what the canvas stands in takes each movement for its own. */
    private var taken = false

    private val actions = object : GraphActions {
        override fun onChoose(nodes: Set<Any>) { said += "choose ${nodes.joinToString("")}" }
        override fun onMove(nodes: Set<Any>, by: Offset) { said += "move ${nodes.joinToString("")} ${by.x.toInt()},${by.y.toInt()}" }
        override fun onWire(wire: Wire, instead: Wire?) { said += "wire ${wire.from.node}${wire.to.node}.${wire.to.row}" + if (instead == null) "" else " instead" }
        override fun onCut(wires: List<Wire>) { said += "cut ${wires.size}" }
        override fun onInsert(node: Any, wire: Wire, by: Offset) { said += "insert $node" }
        override fun onTakeOut(node: Any, by: Offset) { said += "out $node" }
        override fun onSearch(at: Offset, from: Socket) { said += "search ${from.node} ${at.x.toInt()},${at.y.toInt()}" }
        override fun onOpen(node: Any) { said += "open $node" }
        override fun onAdd(at: Offset, on: Wire?, bend: Boolean) { said += "add ${at.x.toInt()},${at.y.toInt()}" + (if (on != null) " on" else "") + if (bend) " bend" else "" }
        override fun refuses(from: Socket, to: Socket) = if (to.row == "pic") "A number is no picture" else null
        override fun fits(node: Any, wire: Wire) = node == "C"
    }

    private fun shown(wires: List<Wire> = wired, chosen: Set<Any> = emptySet(), nodes: List<GraphNode> = this.nodes, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(700.dp, 500.dp).testTag("room").focusable().takesMoves { taken }) {
                    NodeGraph(nodes, wires, chosen, actions, look = look, menu = { _, node, wire -> listOf(MenuItem("On ${node ?: if (wire != null) "wire" else "ground"}")) }, socketMenu = { listOf(MenuItem("Socket ${it.node}")) })
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.mouse(does: MouseInjectionScope.() -> Unit) {
        onNodeWithTag("room").performMouseInput(does)
        waitForIdle()
    }

    private fun MouseInjectionScope.drag(from: Offset, to: Offset, button: MouseButton = MouseButton.Primary) {
        moveTo(from)
        press(button)
        moveTo((from + to) / 2f)
        moveTo(to)
        release(button)
    }

    // The first row's socket is 50 under its node's corner; the canvas starts 50,50 into the view.
    private val outA = Offset(210f, 100f)
    private val inB = Offset(350f, 100f)
    private val picB = Offset(350f, 128f)
    private val inC = Offset(170f, 300f)

    @Test
    fun aNodeIsAsHighFromAfar() = runComposeUiTest {
        var far by mutableStateOf(false)
        val node = GraphNode("A", "A", Offset.Zero, NodeWork.Makes, listOf(NodeRow.Output("out", "Out", number)), trouble = "Nothing reads it") { Box(Modifier.testTag("picture").size(100.dp)) }
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { NodeCard(node, Modifier.testTag("node"), far = far) } }
        val near = onNodeWithTag("node").getUnclippedBoundsInRoot()
        onNodeWithTag("picture").assertIsDisplayed()
        far = true
        waitForIdle()
        assertEquals(near, onNodeWithTag("node").getUnclippedBoundsInRoot())
        onNodeWithTag("picture").assertIsNotDisplayed()
    }

    @Test
    fun aNodeSaysHowMuchRoomItsNamesHave() = runComposeUiTest {
        var names by mutableStateOf(72.dp)
        val rows = listOf(NodeRow.Input("depth", "Depth of what lets light through", number) { Box(Modifier.testTag("field").size(20.dp)) })
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { NodeCard(GraphNode("A", "A", Offset.Zero, NodeWork.Makes, rows, width = 240.dp, names = names)) } }
        assertEquals((12 + 72 + 4).dp, onNodeWithTag("field").getUnclippedBoundsInRoot().left)
        names = 130.dp
        waitForIdle()
        assertEquals((12 + 130 + 4).dp, onNodeWithTag("field").getUnclippedBoundsInRoot().left)
        // Still cut there, so its tooltip has it whole.
        onNodeWithText(rows[0].name).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(2000)
        waitForIdle()
        onAllNodesWithText(rows[0].name).assertCountEquals(2)
    }

    @Test
    fun aWireIsPulledFromEitherEnd() = shown(emptyList()) {
        mouse { drag(outA, inB) }
        mouse { drag(inC, outA) }
        assertEquals(listOf("wire AB.in", "wire AC.in"), said)
    }

    @Test
    fun whatDoesNotFitIsRefusedWithItsReason() = shown(emptyList()) {
        mouse { moveTo(outA); press(); moveTo(Offset(300f, 110f)); moveTo(picB) }
        onNodeWithText("A number is no picture").assertExists()
        mouse { release() }
        onNodeWithText("A number is no picture").assertDoesNotExist()
        assertTrue(said.isEmpty(), "$said")
    }

    @Test
    fun emptyGroundSearchesForANewWireAndCutsAnOldOne() = shown {
        mouse { drag(outA, Offset(250f, 200f)) }
        assertEquals("search A 200,150", said.single())
        mouse { drag(inB, Offset(300f, 200f)) }
        assertEquals("cut 1", said.last())
        mouse { drag(inB, inC) }
        assertEquals("wire AC.in instead", said.last())
    }

    @Test
    fun nodesMoveAndGoInBetween() = shown {
        mouse { drag(Offset(80f, 60f), Offset(80f, 260f)) }
        assertEquals(listOf("choose A", "move A 0,200"), said)
        mouse { drag(Offset(200f, 260f), Offset(230f, 90f)) }
        assertEquals("insert C", said.last())
    }

    /** Neither moved, nor taken for a press that chooses A alone or nothing. */
    @Test
    fun whatIsAroundTakesADragOrAPress() = shown(chosen = setOf("A", "B")) {
        for (from in listOf(Offset(80f, 60f), Offset(20f, 20f), outA)) for (gone in listOf(2f, 40f)) {
            mouse { moveTo(from); press(); moveTo(from + Offset(gone, 0f)) }
            taken = true
            mouse { moveTo(from + Offset(60f, 0f)); release() }
            taken = false
            assertEquals(emptyList(), said, "$from after $gone")
        }
    }

    @Test
    fun altTakesOutShiftCutsAndTheGroundChooses() = shown {
        mouse { drag(Offset(20f, 20f), Offset(400f, 90f)) }
        assertEquals("choose AB", said.last())
        key(Key.ShiftLeft) { mouse { drag(Offset(280f, 60f), Offset(280f, 160f)) } }
        assertEquals("cut 1", said.last())
        key(Key.AltLeft) { mouse { drag(Offset(200f, 260f), Offset(500f, 300f)) } }
        assertEquals("out C", said.last())
    }

    private fun ComposeUiTest.key(key: Key, does: () -> Unit) {
        val room = onNodeWithTag("room").requestFocus()
        room.performKeyInput { keyDown(key) }
        does()
        room.performKeyInput { keyUp(key) }
    }

    @Test
    fun theWheelZoomsAtThePointerAndTheRightButtonPansOrAsks() = shown {
        val under = look.onCanvas(Offset(300f, 300f))
        mouse { moveTo(Offset(300f, 300f)); scroll(-3f) }
        assertTrue(look.zoom > 1.2f)
        assertTrue((look.onCanvas(Offset(300f, 300f)) - under).getDistance() < 0.01f)
        val before = look.pan
        mouse { drag(Offset(300f, 400f), Offset(340f, 430f), MouseButton.Secondary) }
        assertEquals(Offset(40f, 30f), look.pan - before)
        look.zoomAt(Offset.Zero, 1 / look.zoom)
        look.pan = Offset(50f, 50f)
        waitForIdle()
        mouse { moveTo(Offset(280f, 101f)); press(MouseButton.Secondary); release(MouseButton.Secondary) }
        onNodeWithText("On wire").assertExists()
    }

    @Test
    fun aSecondPressOpensANodeOrAddsOne() = shown {
        mouse { doubleClick(Offset(80f, 60f)) }
        assertEquals(listOf("choose A", "open A"), said)
        mouse { doubleClick(Offset(20f, 20f)) }
        mouse { doubleClick(Offset(280f, 101f)) }
        key(Key.ShiftLeft) { mouse { doubleClick(Offset(280f, 101f)) } }
        assertEquals(listOf("add -30,-30", "add 230,51 on", "add 230,51 on bend"), said.drop(2))
    }

    @Test
    fun aSocketHasAMenuOfItsOwn() = shown {
        mouse { moveTo(inB); press(MouseButton.Secondary); release(MouseButton.Secondary) }
        onNodeWithText("Socket B").assertExists()
    }

    @Test
    fun aFingerChoosesMovesOpensAndRestsForTheMenu() = shown {
        fun finger(does: TouchInjectionScope.() -> Unit) {
            onNodeWithTag("room").performTouchInput(does)
            waitForIdle()
        }
        finger { click(Offset(80f, 60f)) }
        assertEquals("choose A", said.last())
        finger { swipe(Offset(80f, 60f), Offset(80f, 160f)) }
        assertEquals("move A 0,100", said.last())
        finger { doubleClick(Offset(200f, 260f)) }
        assertEquals(listOf("choose C", "open C"), said.takeLast(2))
        finger { longClick(Offset(80f, 60f)) }
        onNodeWithText("On A").assertExists()
        assertEquals("choose A", said.last(), "the menu is of what is chosen")
    }

    @Test
    fun everythingFits() = shown {
        look.fit(nodes)
        assertTrue(abs(look.zoom - 1f) < 0.01f, "${look.zoom}")
        look.zoomAt(Offset.Zero, 0.2f)
        waitForIdle()
        onNodeWithText("In").assertDoesNotExist()
        onNodeWithText("A").assertExists()
    }

    /** C lies over a node of the same place: held still, both are listed, and the hidden one is chosen. */
    @Test
    fun heldStillNodesOverEachOtherAreListed() {
        val hidden = GraphNode("D", "D", Offset(130f, 210f), NodeWork.Maths, listOf(NodeRow.Input("in", "In", number)), width = 160.dp)
        shown(nodes = listOf(hidden) + nodes) {
            fun hold(at: Offset) {
                mouse { moveTo(at); press(); advanceEventTime(400) }
                mainClock.advanceTimeBy(400)
                waitForIdle()
            }
            hold(Offset(80f, 60f))
            mouse { release() }
            // A alone lies there: its name stands on it and nowhere else.
            onAllNodesWithText("D").assertCountEquals(1)
            hold(Offset(250f, 275f))
            onAllNodesWithText("D").assertCountEquals(2)
            mouse { release() }
            onAllNodesWithText("D")[1].performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("choose A", "choose C", "choose D"), said)
        }
    }
}
