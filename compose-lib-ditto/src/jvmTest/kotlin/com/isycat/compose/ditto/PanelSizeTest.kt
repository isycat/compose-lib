package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What dragging a panel's edges does to what is drawn, and what is kept of it. */
@OptIn(ExperimentalTestApi::class)
class PanelSizeTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp).testTag("room")) { content() } } }
        test()
    }

    private fun ComposeUiTest.drag(from: Offset, by: Offset) = onNodeWithTag("room").performMouseInput {
        moveTo(from)
        press()
        moveTo(from + by / 2f)
        moveTo(from + by)
        release()
        moveTo(Offset(500f, 690f))
    }.also { waitForIdle() }

    /** How far down the ground of the panel at [x] goes from [top], read from the picture: the room itself is empty. */
    private fun ComposeUiTest.foot(x: Int, top: Int): Int {
        val pixels = onNodeWithTag("room").captureToImage().toPixelMap()
        return (top until 700).last { pixels[x, it].alpha > 0.7f } + 1
    }

    private fun panel(key: String, rows: Int, scrolls: Boolean = true) = PanelSpec(key, "Panel $key", scrolls = scrolls) {
        if (scrolls) Column { repeat(rows) { Box(Modifier.height(20.dp)) { Text("Row $it") } } }
        else LazyColumn { items(rows) { Box(Modifier.height(20.dp)) { Text("Row $it") } } }
    }

    private fun PanelPlaces.floats(key: String, x: Int, y: Int) = change(key) { it.copy(at = DpOffset(x.dp, y.dp)) }

    @Test
    fun aPressUnderTheRowsOfATreeInAPanelDraggedHigherChoosesNothing() {
        for (where in listOf("left", "floating")) {
            var chosen by mutableStateOf(setOf("a"))
            val places = PanelPlaces(listOf("tree"), emptyList())
            if (where == "floating") places.floats("tree", 400, 16)
            val x = if (where == "left") 100 else 480
            val items = listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta"))
            val panel = PanelSpec("tree", "Things", scrolls = false) { Tree(TreeRows(items.map { it.key }) { key -> items.first { it.key == key } }, chosen, { chosen = it }, rememberLazyListState()) }
            shown({ PanelArea(places, listOf(panel)) }) {
                val before = foot(x, 60)
                drag(Offset(x.toFloat(), before - 1f), Offset(0f, 150f))
                assertEquals(before + 150, foot(x, 60), "$where: as high as it was dragged")
                assertEquals(setOf("a"), chosen)
                onNodeWithTag("room").performMouseInput { click(Offset(x.toFloat(), before + 100f)) }
                waitForIdle()
                assertEquals(emptySet(), chosen, "$where: the room under the rows is the tree's")
            }
        }
    }

    @Test
    fun aPanelIsDrawnAsHighAsItsBottomIsDragged() {
        // Short and overfull; scrolling by itself or by the panel; docked left and right, and floating.
        for (rows in listOf(2, 60)) for (scrolls in listOf(true, false)) for (where in listOf("left", "right", "floating")) {
            val said = "$rows rows, $where, scrolls $scrolls"
            val places = if (where == "right") PanelPlaces(emptyList(), listOf("a")) else PanelPlaces(listOf("a"), emptyList())
            if (where == "floating") places.floats("a", 400, 16)
            val x = when (where) { "left" -> 100; "right" -> 800; else -> 480 }
            shown({ PanelArea(places, listOf(panel("a", rows, scrolls))) }) {
                val before = foot(x, 60)
                // Taken from under the edge where there is room, else from within.
                val by = if (rows == 2) 150f else -300f
                val grip = if (rows == 2) 3f else -2f
                drag(Offset(x.toFloat(), before + grip), Offset(0f, by))
                assertEquals(before + by, foot(x, 60).toFloat(), 1.5f, said)
                // The edge is where the panel ends now, so it can be taken there again.
                drag(Offset(x.toFloat(), before + by - 2), Offset(0f, 40f))
                assertEquals(before + by + 40, foot(x, 60).toFloat(), 1.5f, "$said, again")
                onNodeWithTag("room").performMouseInput {
                    moveTo(Offset(x.toFloat(), before + by + 38))
                    press(); moveBy(Offset(1f, 1f)); release()
                    advanceEventTime(80)
                    press(); release()
                    moveTo(Offset(500f, 690f))
                }
                waitForIdle()
                assertNull(places.slots.single().height, said)
                assertEquals(before.toFloat(), foot(x, 60).toFloat(), 1.5f, "$said, back")
            }
        }
    }

    @Test
    fun aFloatingPanelIsSizedByItsSide() {
        val places = PanelPlaces(listOf("a"), emptyList())
        places.floats("a", 400, 100)
        shown({ PanelArea(places, listOf(panel("a", 2))) }) {
            drag(Offset(400f + 288f + 3f, 150f), Offset(60f, 0f))
            val pixels = onNodeWithTag("room").captureToImage().toPixelMap()
            assertEquals(748f, (400 until 1000).last { pixels[it, 150].alpha > 0.7f } + 1f, 1.5f)
        }
    }

    private fun ComposeUiTest.right(from: Int, y: Int) = onNodeWithTag("room").captureToImage().toPixelMap().let { pixels -> (from until 1000).first { pixels[it, y].alpha < 0.7f } }

    @Test
    fun aFloatingPanelAndTheColumnItCameFromAreSizedEachAlone() {
        for (side in listOf(Edge.Left, Edge.Right)) {
            val left = side == Edge.Left
            val sign = if (left) 1 else -1
            // The free edge of a column as wide as told.
            fun edge(wide: Int) = if (left) 10f + wide + 3f else 1000f - 10f - wide - 3f
            val memory = Memory()
            fun new() = if (left) PanelPlaces(listOf("a", "b"), emptyList()) else PanelPlaces(emptyList(), listOf("a", "b"))
            var places by mutableStateOf(new())
            val content = @Composable { CompositionLocalProvider(LocalPanelsKept provides memory) { PanelArea(places, listOf(panel("a", 2), panel("b", 2))) } }
            shown(content) {
                drag(Offset(edge(288), 60f), Offset(12f * sign, 0f))
                assertEquals(300.dp, places.width(side), "$side, column sized first")
                // As wide as it was in its column, until it is sized itself.
                places.land(listOf("b"), Landing.Free(DpOffset(350.dp, 400.dp)))
                waitForIdle()
                assertEquals(650f, right(360, 450).toFloat(), 1.5f, "$side, floated")
                drag(Offset(650f + 3f, 450f), Offset(-60f, 0f))
                assertEquals(590f, right(360, 450).toFloat(), 1.5f, "$side, floating one sized")
                assertEquals(300.dp, places.width(side), "$side, its column")
                drag(Offset(edge(300), 60f), Offset(20f * sign, 0f))
                assertEquals(320.dp, places.width(side))
                assertEquals(590f, right(360, 450).toFloat(), 1.5f, "$side, column sized")
            }
            // Both are kept, and docked again it is as wide as the column.
            places = new()
            shown(content) {
                waitForIdle()
                assertEquals(320.dp, places.width(side))
                assertEquals(590f, right(360, 450).toFloat(), 1.5f, "$side, kept")
                places.land(listOf("b"), Landing.Beside(side, null))
                waitForIdle()
                assertEquals(320f, places.bounds("b")!!.width, 1.5f)
            }
            // Kept before a floating panel had a width of its own.
            places = new()
            memory.text = memory.text!!.lines().filter { !it.startsWith("floating|") }.joinToString("\n").replace("$side|||false||b|b", "$side|350.0|400.0|false||b|b")
            shown(content) {
                waitForIdle()
                assertEquals(670f, right(360, 450).toFloat(), 1.5f, "$side, from before")
                onNodeWithTag("room").performMouseInput {
                    moveTo(Offset(673f, 450f)); press(); release()
                    advanceEventTime(80)
                    press(); release()
                    moveTo(Offset(500f, 690f))
                }
                waitForIdle()
                assertEquals(638f, right(360, 450).toFloat(), 1.5f, "$side, set back")
                assertEquals(320.dp, places.width(side))
            }
        }
    }

    @Test
    fun aDraggedPanelLeavesTheNextOneItsHeading() {
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        shown({ PanelArea(places, listOf(panel("a", 2), panel("b", 2))) }) {
            val foot = (60 until 200).let { rows ->
                val pixels = onNodeWithTag("room").captureToImage().toPixelMap()
                rows.first { pixels[100, it].alpha < 0.7f }
            }
            // The strip under the first ends short of the second's heading, which still folds it.
            onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, foot + 10f)); press(); release() }
            waitForIdle()
            assertEquals(listOf(false, true), places.slots.map { it.folded })
        }
    }

    private class Memory(var text: String? = null) : PanelsKept {
        override fun read() = text
        override fun write(places: String) { text = places }
    }

    @Test
    fun sizesPlacesAndFoldsAreKeptWithNothingForTheProgramToDo() {
        val memory = Memory()
        fun run(places: PanelPlaces, keys: List<String>, test: ComposeUiTest.() -> Unit) =
            shown({ CompositionLocalProvider(LocalPanelsKept provides memory) { PanelArea(places, keys.map { panel(it, 2) }) } }, test)
        run(PanelPlaces(listOf("a", "b"), listOf("c")), listOf("a", "b", "c")) {
            assertNull(memory.text)
            drag(Offset(10f + 288f + 3f, 60f), Offset(50f, 0f))
            drag(Offset(850f, foot(850, 60) + 2f), Offset(0f, 100f))
            onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, 34f)); press(); release() }
        }
        val again = PanelPlaces(listOf("a", "b"), listOf("c"))
        run(again, listOf("a", "b", "c")) {
            assertEquals(338.dp, again.width(Edge.Left))
            assertTrue(foot(850, 60) > 180)
            assertEquals(setOf("a"), again.slots.filter { it.folded }.map { it.keys.single() }.toSet())
        }
        // Another type of area under the same roof leaves these alone, and a program that opens a panel first has it open.
        val other = PanelPlaces(listOf("x"), emptyList())
        run(other, listOf("x")) { onNodeWithTag("room").performMouseInput { moveTo(Offset(100f, 34f)); press(); release() } }
        val opened = PanelPlaces(listOf("a", "b"), listOf("c"))
        opened.show("a")
        run(opened, listOf("a", "b", "c")) {
            assertTrue(opened.slots.none { it.folded })
            assertNotEquals(null, opened.slots.single { "c" in it.keys }.height)
        }
    }

    private val firstLayout = "width|Left|264.0\nLeft|||false||a|a"

    @Test
    fun aProgramsOwnFirstLayoutGivesWayToWhatWasKept() {
        val memory = Memory()
        fun run(saved: String?, test: ComposeUiTest.(PanelPlaces) -> Unit) = PanelPlaces(listOf("a"), emptyList(), saved).let { places ->
            shown({ CompositionLocalProvider(LocalPanelsKept provides memory) { PanelArea(places, listOf(panel("a", 2))) } }) { test(places) }
        }
        run(firstLayout) {
            assertEquals(264.dp, it.width(Edge.Left))
            drag(Offset(10f + 264f + 3f, 60f), Offset(50f, 0f))
        }
        run(firstLayout) { assertEquals(314.dp, it.width(Edge.Left)) }
        // Another text than then is what the program kept itself.
        run("width|Left|400.0\nLeft|||false||a|a") { assertEquals(400.dp, it.width(Edge.Left)) }
    }

    @Test
    fun panelsAProgramSetsBackAreBackAndStaySo() {
        for (saved in listOf(null, firstLayout)) {
            val memory = Memory()
            fun new() = PanelPlaces(listOf("a"), emptyList(), saved)
            val wide = new().width(Edge.Left)
            var places by mutableStateOf(new())
            val content = @Composable { CompositionLocalProvider(LocalPanelsKept provides memory) { PanelArea(places, listOf(panel("a", 2))) } }
            shown(content) {
                drag(Offset(10f + wide.value + 3f, 60f), Offset(50f, 0f))
                assertEquals(wide + 50.dp, places.width(Edge.Left))
                places = new()
                waitForIdle()
                assertEquals(wide, places.width(Edge.Left))
            }
            places = new()
            shown(content) { waitForIdle(); assertEquals(wide, places.width(Edge.Left)) }
        }
    }

    @Test
    fun whatIsKeptComesWithADocumentShownLater() {
        val memory = Memory("began||a\nwidth|Left|400.0")
        val places = PanelPlaces(listOf("a"), emptyList())
        var there by mutableStateOf(false)
        shown({ CompositionLocalProvider(LocalPanelsKept provides memory) { if (there) PanelArea(places, listOf(panel("a", 2))) } }) {
            there = true
            waitForIdle()
            assertEquals(400.dp, places.width(Edge.Left))
            drag(Offset(10f + 400f, 60f), Offset(-100f, 0f))
            // Gone at once: kept all the same.
            there = false
            waitForIdle()
            assertTrue("width|Left|300.0" in memory.text.orEmpty(), memory.text)
        }
    }
}
