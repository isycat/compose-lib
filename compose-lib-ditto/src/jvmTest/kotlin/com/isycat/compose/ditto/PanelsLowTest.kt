package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The stack at the foot of each side, and what stands beside the panels. The area is 960 by 700, at 40, 20 in the window. */
@OptIn(ExperimentalTestApi::class)
class PanelsLowTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 720.dp).padding(start = 40.dp, top = 20.dp)) { content() } } }
        waitForIdle()
        test()
    }

    private fun panel(key: String, height: () -> Dp = { 60.dp }) = PanelSpec(key, "Panel $key") { Box(Modifier.height(height()).fillMaxWidth()) }

    private fun PanelPlaces.at(key: String): Rect = assertNotNull(bounds(key))

    /** Takes [key] by its heading to [to] in the window. */
    private fun ComposeUiTest.carry(places: PanelPlaces, key: String, to: Offset, letGo: Boolean = true) {
        val from = places.at(key).topLeft + Offset(40f, 18f)
        onAllNodes(isRoot())[0].performMouseInput {
            moveTo(from)
            press()
            (1..10).forEach { moveTo(from + (to - from) * (it / 10f)) }
            if (letGo) release()
        }
        waitForIdle()
    }

    private val foot = 710f

    @Test
    fun letGoInTheLowerHalfItStandsOnTheFootAndIsKeptThere() {
        val places = PanelPlaces(listOf("a", "b", "c"), emptyList())
        shown({ PanelArea(places, listOf(panel("a"), panel("b"), panel("c"))) }) {
            val high = places.at("c").height
            carry(places, "a", Offset(90f, 600f))
            assertEquals(foot, places.at("a").bottom)
            assertEquals(30f, places.at("b").top, "the others close up at the top")
            assertEquals(high, places.at("a").height)
            // Below its middle, after it; above it, before it.
            carry(places, "b", Offset(90f, places.at("a").bottom - 5))
            assertEquals(foot, places.at("b").bottom)
            assertEquals(places.at("b").top - 10, places.at("a").bottom)
            carry(places, "c", Offset(90f, places.at("a").top - 60))
            assertEquals(listOf("c", "a", "b"), places.slots.sortedBy { it.low }.flatMap { it.keys })
            assertTrue(places.slots.all { it.low })
            assertEquals(places.slots, PanelPlaces(listOf("a", "b", "c"), emptyList(), places.saved).slots)
            carry(places, "a", Offset(90f, 100f))
            assertEquals(30f, places.at("a").top)
            assertFalse(places.slots.single { "a" in it.keys }.low)
        }
    }

    @Test
    fun theOutlineIsWhereItComesToStandAndTheRestStaysAsItIs() {
        val places = PanelPlaces(listOf("a", "b"), listOf("c"))
        shown({ PanelArea(places, listOf(panel("a"), panel("b"), panel("c"))) }) {
            carry(places, "c", Offset(90f, 600f), letGo = false)
            assertEquals(30f, places.at("a").top)
            onAllNodes(isRoot())[0].performMouseInput { release() }
            waitForIdle()
            assertEquals(foot, places.at("c").bottom)
            assertEquals(50f, places.at("c").left)
        }
    }

    @Test
    fun overAPanelOfTheUpperStackThatReachesDownItGoesBeforeThatOne() {
        val places = PanelPlaces(listOf("a", "b", "c"), emptyList())
        shown({ PanelArea(places, listOf(panel("a"), panel("b"), panel("c") { 480.dp })) }) {
            // The pointer is in the lower half, but above the middle of c as that stands without a.
            carry(places, "a", Offset(90f, 385f))
            assertEquals(listOf("b", "a", "c"), places.slots.flatMap { it.keys })
            assertTrue(places.slots.none { it.low })
        }
    }

    @Test
    fun bothStacksShareTheHeight() {
        var tall by mutableStateOf(2000.dp)
        val places = PanelPlaces(listOf("a", "b"), emptyList(), emptySet(), emptyMap(), setOf("b"))
        shown({ PanelArea(places, listOf(panel("a") { tall }, panel("b") { tall })) }) {
            assertEquals(30f, places.at("a").top)
            assertEquals(places.at("a").bottom + 10, places.at("b").top)
            assertEquals(foot, places.at("b").bottom)
            tall = 60.dp
            waitForIdle()
            assertEquals(foot, places.at("b").bottom)
            assertTrue(places.at("b").top > places.at("a").bottom + 300)
        }
    }

    @Test
    fun oneAtTheFootIsSizedByItsTop() {
        val places = PanelPlaces(listOf("a"), emptyList(), emptySet(), emptyMap(), setOf("a"))
        shown({ PanelArea(places, listOf(panel("a"))) }) {
            val was = places.at("a")
            onAllNodes(isRoot())[0].performMouseInput {
                moveTo(Offset(was.center.x, was.top - 3))
                press()
                (1..10).forEach { moveTo(Offset(was.center.x, was.top - 3 - 10 * it)) }
                release()
            }
            waitForIdle()
            assertEquals(foot, places.at("a").bottom)
            assertEquals(was.height + 100, places.at("a").height, 1f)
        }
    }

    @Test
    fun whatStandsBesideThePanelsMovesOnlyWhereTheyComeToIt() {
        var tall by mutableStateOf(60.dp)
        val places = PanelPlaces(emptyList(), listOf("a", "b"), emptySet(), emptyMap(), setOf("b")).apply { eyeRoom = 46.dp }
        var both by mutableStateOf(false)
        shown({
            PanelArea(places, listOfNotNull(panel("a") { tall }, panel("b").takeIf { both }), margins = PaddingValues(10.dp, 10.dp, 10.dp, 56.dp))
            BesidePanels(places, Edge.Right, low = false) { Box(Modifier.size(84.dp).testTag("cube")) }
            BesidePanels(places, Edge.Right, low = true) { Box(Modifier.size(36.dp).testTag("eye")) }
        }) {
            fun right(tag: String) = onNodeWithTag(tag).getBoundsInRoot().right.value
            assertEquals(1000f - 10 - 288 - 10, right("cube"))
            assertEquals(990f, right("eye"), "there is room under the panel")
            both = true
            waitForIdle()
            assertEquals(foot, places.at("b").bottom)
            assertEquals(692f, right("eye"))
            assertEquals(692f, right("cube"))
            // Only one at the foot is left: the cube goes to the edge, the eye stays beside it.
            places.land(listOf("a"), Landing.Beside(Edge.Left, null))
            waitForIdle()
            assertEquals(990f, right("cube"))
            assertEquals(692f, right("eye"))
            both = false
            places.land(listOf("a"), Landing.Beside(Edge.Right, null))
            waitForIdle()
            assertEquals(990f, right("eye"))
            tall = 2000.dp
            waitForIdle()
            assertEquals(692f, right("eye"), "the panels need its room")
            places.hidden = true
            waitForIdle()
            assertEquals(990f, right("eye"))
            assertEquals(990f, right("cube"))
        }
    }

    @Test
    fun panelsThatNeedTheEyesRoomReachDownIntoItFromTheStart() {
        val places = PanelPlaces(emptyList(), listOf("a", "b")).apply { eyeRoom = 56.dp }
        shown({ PanelArea(places, listOf(panel("a") { 1058.dp }, panel("b") { 339.dp }), margins = PaddingValues(16.dp, 16.dp, 16.dp, 72.dp)) }) {
            assertTrue(places.eyeBeside)
            assertEquals(704f, places.at("b").bottom)
        }
    }
}
