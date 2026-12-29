package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a [SecondView] does with its [SecondViewPlace]: dragged, sized, in a small window, and at the next start. */
@OptIn(ExperimentalTestApi::class)
class SecondViewTest {
    private class Memory(var text: String? = null) : PanelsKept {
        override fun read() = text
        override fun write(places: String) { text = places }
    }

    private val kept = Memory()
    private var window by mutableStateOf(DpSize(1000.dp, 700.dp))
    private var place by mutableStateOf(SecondViewPlace("small"))

    private fun shown(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                CompositionLocalProvider(LocalPanelsKept provides kept) {
                    Box(Modifier.size(1000.dp, 700.dp).testTag("room")) {
                        Box(Modifier.size(window)) {
                            key(place) { SecondView(place, "3D", Modifier.testTag("view"), rests = PaddingValues(16.dp, 40.dp, 16.dp, 78.dp)) { Box(Modifier.fillMaxSize()) } }
                        }
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.at(): Rect = onNodeWithTag("view").fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.drag(from: Offset, first: Offset, last: Offset? = null) = onNodeWithTag("room").performMouseInput {
        moveTo(from)
        press()
        for (point in listOfNotNull(first, last)) { moveTo((currentPosition + point) / 2f); moveTo(point) }
        release()
        moveTo(Offset(2f, 2f))
    }.also { waitForIdle() }

    @Test
    fun itRestsAtTheBottomRightClearOfWhatIsThere() = shown { assertEquals(Rect(624f, 342f, 984f, 622f), at()) }

    @Test
    fun theHeadingDragsItAndTheWindowHoldsIt() = shown {
        drag(Offset(700f, 360f), Offset(500f, 260f))
        assertEquals(Rect(424f, 242f, 784f, 522f), at())
        // Far past the corner and back again: it is under the pointer where it was, not short by what it could not go.
        drag(Offset(500f, 260f), Offset(-400f, -400f), Offset(400f, 300f))
        assertEquals(Rect(324f, 282f, 684f, 562f), at())
        drag(Offset(400f, 300f), Offset(3000f, 3000f))
        assertEquals(Rect(630f, 410f, 990f, 690f), at())
        drag(Offset(700f, 420f), Offset(-3000f, -3000f))
        assertEquals(Rect(10f, 40f, 370f, 320f), at())
    }

    @Test
    fun everyEdgeAndCornerSizesItAndTheOthersStay() {
        for (grip in Grip.entries) {
            place = SecondViewPlace("$grip")
            shown {
                drag(Offset(700f, 360f), Offset(500f, 260f))
                val from = Rect(424f, 242f, 784f, 522f)
                val outside = 2f
                val start = Offset(if (grip.x < 0) from.left - outside else if (grip.x > 0) from.right + outside else from.center.x, if (grip.y < 0) from.top - outside else if (grip.y > 0) from.bottom + outside else from.center.y)
                fun moved(by: Offset) = Rect(
                    if (grip.x < 0) from.left + by.x else from.left, if (grip.y < 0) from.top + by.y else from.top,
                    if (grip.x > 0) from.right + by.x else from.right, if (grip.y > 0) from.bottom + by.y else from.bottom,
                )
                val wider = Offset(grip.x * 60f, grip.y * 50f)
                drag(start, start + wider)
                assertEquals(moved(wider), at(), "$grip")
                // Smaller than it may be, it stops, and the other edges have not moved.
                drag(start + wider, start - Offset(grip.x * 700f, grip.y * 700f))
                assertEquals(if (grip.x == 0) 360f else 200f, at().width, "$grip")
                assertEquals(if (grip.y == 0) 280f else 160f, at().height, "$grip")
                if (grip.x < 0) assertEquals(from.right, at().right) else assertEquals(from.left, at().left)
                if (grip.y < 0) assertEquals(from.bottom, at().bottom) else assertEquals(from.top, at().top)
            }
        }
    }

    @Test
    fun aSmallWindowHoldsAllOfIt() = shown {
        for (size in listOf(DpSize(500.dp, 400.dp), DpSize(300.dp, 200.dp), DpSize(150.dp, 120.dp), DpSize(20.dp, 20.dp))) {
            window = size
            waitForIdle()
            val now = at()
            assertTrue(now.left >= 0f && now.top >= 0f && now.right <= size.width.value && now.bottom <= size.height.value, "$now in $size")
        }
        // Nothing of that is kept: in the window it had, it is as it was.
        window = DpSize(1000.dp, 700.dp)
        waitForIdle()
        assertEquals(Rect(624f, 342f, 984f, 622f), at())
    }

    @Test
    fun theNextStartHasItAsItWas() {
        kept.text = "Left|||false||a|a"
        shown {
            drag(Offset(700f, 360f), Offset(500f, 260f))
            drag(Offset(786f, 524f), Offset(826f, 554f))
            mainClock.advanceTimeBy(400)
            waitForIdle()
            place = SecondViewPlace("small")
            waitForIdle()
            assertEquals(Rect(424f, 242f, 824f, 552f), at())
            // The other view has a size of its own.
            onNodeWithContentDescription("Swap with the main view").performClick()
            waitForIdle()
            assertEquals(360f, at().width)
            onNodeWithContentDescription("Close").performClick()
            mainClock.advanceTimeBy(400)
            waitForIdle()
            place = SecondViewPlace("small")
            waitForIdle()
            onAllNodesWithTag("view").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            assertTrue(place.swapped)
        }
        // The panels' lines and another view's stay, and the panels leave this one's.
        assertTrue("Left|||false||a|a" in kept.text!!)
        assertTrue(PanelPlaces(listOf("a"), emptyList()).savedOver(kept.text).lines().any { it.startsWith("view|small|") })
        assertTrue(SecondViewPlace("other").savedOver(kept.text).lines().count { it.startsWith("view|") } == 2)
    }

    @Test
    fun whatTheProgramOpenedStaysOpen() {
        kept.text = SecondViewPlace("small", shown = false).saved
        place = SecondViewPlace("small", shown = false).also { it.shown = true }
        shown { assertTrue(at().width > 0f) }
    }
}
