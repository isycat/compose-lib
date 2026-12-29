package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a program is told of its panels, and does to them, from outside. */
@OptIn(ExperimentalTestApi::class)
class PanelStandsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        // Beside something, so that a place in the window is not one in the area.
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 720.dp).padding(start = 40.dp, top = 20.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    private fun panel(key: String, rows: Int = 3) = PanelSpec(key, "Panel $key") { Column { repeat(rows) { Box(Modifier.height(20.dp)) { Text("Row $it") } } } }

    /** A panel held still in the middle of the view lets the window rest, and lands where it was let go. */
    /** Coming to a heading from below, it stays the place to land as long as the pointer is on it, and lets the window rest. */
    @Test
    fun aHeadingReachedFromBelowStaysReached() {
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        shown({ PanelArea(places, listOf(panel("a"), panel("b"))) }) {
            fun heading(key: String) = assertNotNull(places.bounds(key)).topLeft + Offset(40f, 18f)
            val (from, to) = heading("b") to heading("a")
            mainClock.autoAdvance = false
            onAllNodes(isRoot())[0].performMouseInput {
                moveTo(from)
                press()
            }
            // A frame for each step, as a hand moves: near the heading, room for the panel opens above it.
            (1..20).forEach {
                onAllNodes(isRoot())[0].performMouseInput { moveTo(from + (to - from) * (it / 20f)) }
                repeat(3) { mainClock.advanceTimeByFrame() }
            }
            repeat(31) { mainClock.advanceTimeByFrame() }
            assertEquals(to, heading("a"), "the heading stands under the pointer")
            onAllNodes(isRoot())[0].performMouseInput { release() }
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(listOf("a", "b"), places.slots.single().keys)
        }
    }

    @Test
    fun aPanelHeldStillDrawsNothingAnew() {
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        val placed = IntArray(1)
        val watched = PanelSpec("b", "Panel b") { Box(Modifier.height(20.dp).fillMaxWidth()) }
        shown({ PanelArea(places, listOf(panel("a"), watched), Modifier.layout { it, room -> it.measure(room).let { area -> layout(area.width, area.height) { placed[0]++; area.place(0, 0) } } }) }) {
            val from = assertNotNull(places.bounds("a")).topLeft + Offset(40f, 18f)
            mainClock.autoAdvance = false
            onAllNodes(isRoot())[0].performMouseInput {
                moveTo(from)
                press()
                (1..5).forEach { moveTo(from + Offset(80f * it, 40f * it)) }
            }
            repeat(30) { mainClock.advanceTimeByFrame() }
            val before = placed[0]
            repeat(30) { mainClock.advanceTimeByFrame() }
            assertEquals(before, placed[0], "it is laid out while nothing moves")
            onAllNodes(isRoot())[0].performMouseInput { release() }
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(from + Offset(400f, 200f), assertNotNull(places.bounds("a")).topLeft + Offset(40f, 18f))
        }
    }

    @Test
    fun aPanelIsFoldedAndOpenedFromOutsideAndSaysWhereItStands() {
        val places = PanelPlaces(listOf("a", "b"), listOf("c"))
        shown({ PanelArea(places, listOf(panel("a"), panel("b"), panel("c"))) }) {
            val open = assertNotNull(places.bounds("a"))
            assertEquals(Offset(50f, 30f), open.topLeft)
            assertEquals(288f, open.width)
            assertFalse(places.folded("a"))
            places.fold("a", true)
            waitForIdle()
            assertTrue(places.folded("a"))
            assertEquals(36f, assertNotNull(places.bounds("a")).height)
            assertEquals(30f + 36 + 10, assertNotNull(places.bounds("b")).top, "the next one follows")
            assertEquals(3, places.covered.size)
            places.fold("a", false)
            waitForIdle()
            assertEquals(open, places.bounds("a"))
            places.hidden = true
            waitForIdle()
            assertNull(places.bounds("a"))
            assertEquals(emptyList(), places.covered)
            places.fold("a", true)
            assertTrue(places.hidden, "folding shows nothing")
        }
    }

    @Test
    fun areasThereAtOnceHaveOneLayoutAndEachItsOwnBounds() {
        val places = PanelPlaces(listOf("a", "b"), listOf("c"))
        val other = places.another()
        val panels = listOf(panel("a"), panel("b"), panel("c", 40))
        var second by mutableStateOf(true)
        var writes = 0
        var text: String? = null
        val kept = object : PanelsKept {
            override fun read() = text
            override fun write(places: String) {
                writes++
                text = places
            }
        }
        shown({
            CompositionLocalProvider(LocalPanelsKept provides kept) {
                Row {
                    Box(Modifier.width(700.dp).fillMaxHeight()) { PanelArea(places, panels) }
                    if (second) Box(Modifier.width(260.dp).height(300.dp)) { PanelArea(other, panels) }
                }
            }
        }) {
            assertEquals(50f, assertNotNull(places.bounds("a")).left)
            assertEquals(750f, assertNotNull(other.bounds("a")).left)
            other.eyeRoom = 40.dp
            waitForIdle()
            assertTrue(other.eyeBeside)
            assertFalse(places.eyeBeside, "the eye is each one's own")
            other.fold("a", true)
            waitForIdle()
            assertTrue(places.folded("a"))
            assertEquals(36f, assertNotNull(places.bounds("a")).height)
            mainClock.advanceTimeBy(1000)
            assertTrue(PanelPlaces(listOf("a", "b"), listOf("c"), text).folded("a"), "it is kept")
            second = false
            waitForIdle()
            assertNull(other.bounds("a"))
            assertEquals(3, places.covered.size, "one that closes leaves the other's")
            assertNotNull(places.bounds("b"))
        }
    }

    @Test
    fun oneBroughtForwardByFoldStandsWhereTheOthersOfItsPlaceDo() {
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        places.land(listOf("b"), Landing.Onto("a"))
        places.fold("a", true)
        shown({ PanelArea(places, listOf(panel("a"), panel("b"))) }) {
            assertTrue(places.folded("b"))
            assertEquals(places.bounds("a"), places.bounds("b"))
            places.fold("b", false)
            waitForIdle()
            assertEquals("b", places.slots.single().front)
        }
    }

    @Test
    fun whatTheProgramFoldedBeforeTheFirstPictureHoldsOverWhatWasKept() {
        val before = PanelPlaces(listOf("a", "b"), emptyList()).also { it.fold("b", true) }.saved
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        places.fold("a", true)
        places.fold("b", false)
        val kept = object : PanelsKept {
            override fun read() = before
            override fun write(places: String) = Unit
        }
        shown({ CompositionLocalProvider(LocalPanelsKept provides kept) { PanelArea(places, listOf(panel("a"), panel("b"))) } }) {
            assertTrue(places.folded("a"))
            assertFalse(places.folded("b"))
        }
    }

    @Test
    fun eachSideHasMarginsOfItsOwnAndWhatIsCutOffAtTheFootIsNotCounted() {
        val left = (1..8).map { "l$it" }
        val right = (1..8).map { "r$it" }
        val places = PanelPlaces(left, right)
        shown({ PanelArea(places, (left + right).map { panel(it, 20) }, { side -> if (side == Edge.Left) PaddingValues(16.dp, 16.dp, 16.dp, 56.dp) else PaddingValues(24.dp) }) }) {
            assertEquals(Offset(56f, 36f), assertNotNull(places.bounds("l1")).topLeft)
            assertEquals(1000f - 24, assertNotNull(places.bounds("r1")).right)
            assertEquals(20f + 24, assertNotNull(places.bounds("r1")).top)
            fun foot(side: List<String>) = side.mapNotNull(places::bounds).maxOf(Rect::bottom)
            assertEquals(720f - 56, foot(left))
            assertEquals(720f - 24, foot(right))
        }
    }

    /** Let go over a panel, a row carried is not let go on the model behind it. */
    @Test
    fun aViewTakesNothingThroughAPanel() {
        val said = mutableListOf<String>()
        val places = PanelPlaces(listOf("a"), listOf("c"))
        val tree = PanelSpec("a", "Tree") { Tree(listOf(TreeItem("x", "Plate"), TreeItem("y", "Rib")), emptySet(), {}, Modifier.testTag("tree"), onMove = { _, _ -> }) }
        val well = PanelSpec("c", "Well") { Box(Modifier.fillMaxWidth().height(40.dp).takesCarried({ _, _ -> true }, { _, _ -> said += "well" }).testTag("well")) }
        shown({
            Box(Modifier.fillMaxSize().takesCarried({ _, _ -> true }, { thing, _ -> said += "model $thing" }).testTag("view"))
            PanelArea(places, listOf(tree, well))
        }) {
            fun carry(to: Offset) {
                onNodeWithTag("view").performMouseInput {
                    moveTo(Offset(100f, 70f))
                    press()
                    moveTo(Offset(200f, 90f))
                    moveTo(to)
                    release()
                }
                waitForIdle()
            }
            carry(Offset(500f, 300f))
            assertEquals(listOf("model [x]"), said)
            carry(Offset(800f, 30f))
            assertEquals(listOf("model [x]"), said, "the heading of the other panel lies over it")
            carry(Offset(800f, 75f))
            assertEquals(listOf("model [x]", "well"), said)
        }
    }
}
