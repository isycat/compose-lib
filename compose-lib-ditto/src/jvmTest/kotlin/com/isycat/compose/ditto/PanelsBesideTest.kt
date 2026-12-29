package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A page beside the panels that set something up: what each has of the window as the panels are moved and sized. */
@OptIn(ExperimentalTestApi::class)
class PanelsBesideTest {
    private var picked by mutableStateOf(true)
    private var made = 0

    private fun shown(places: PanelPlaces, wide: Dp = 1000.dp, high: Dp = 700.dp, rows: Int = 3, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        fun panel(key: String) = PanelSpec(key, "Panel $key") { repeat(rows) { Box(Modifier.height(20.dp)) { Text("Row $it") } } }
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(wide, high).testTag("room")) {
                    PanelsBeside(places, if (picked) listOf(panel("a"), panel("b")) else emptyList(), go = { Button("Create", { made++ }, Modifier.testTag("go"), ButtonKind.Main) }) {
                        Box(Modifier.fillMaxSize().testTag("page"))
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.at(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.drag(from: Offset, by: Offset) = onNodeWithTag("room").performMouseInput {
        moveTo(from); press(); moveTo(from + by / 2f); moveTo(from + by); release()
    }.also { waitForIdle() }

    private fun places() = PanelPlaces(emptyList(), listOf("a", "b"))

    @Test
    fun thePageHasWhatTheColumnsLeave() {
        val places = places()
        shown(places) {
            assertEquals(Rect(0f, 0f, 1000f - 288f - 20f, 700f), at("page"))
            val go = at("go")
            // Sized by its free edge.
            drag(Offset(1000f - 10f - 288f - 2f, 60f), Offset(-60f, 0f))
            assertEquals(1000f - 348f - 20f, at("page").right, 1.5f)
            // Both carried to the left side: the page moves over, and has the right side.
            for (key in listOf("a", "b")) places.bounds(key)!!.let { drag(Offset(it.left + 60f, it.top + 16f), Offset(20f - it.left - 60f, 0f)) }
            assertEquals(Edge.Left, places.slots.first().side)
            assertEquals(1000f, at("page").right)
            assertTrue(at("page").left > 200f)
            // The buttons stay where they were, and the page ends above them.
            assertEquals(go, at("go"))
            assertEquals(go.top - 8f, at("page").bottom, 0.5f)
            picked = false
            waitForIdle()
            assertEquals(Rect(0f, 0f, 1000f, 700f), at("page"))
        }
    }

    @Test
    fun theButtonsStayClearOfPanelsInALowWindow() {
        val places = places()
        shown(places, high = 260.dp, rows = 40) {
            val go = at("go")
            assertEquals(1000f - 10f, go.right, 0.5f)
            assertEquals(260f - 10f, go.bottom, 0.5f)
            assertTrue(places.covered.all { it.bottom <= go.top }, "${places.covered} over $go")
            onNodeWithTag("room").performMouseInput { moveTo(go.center); press(); release() }
            waitForIdle()
            assertEquals(1, made)
        }
    }

    @Test
    fun aNarrowWindowHasThePageUnderThePanels() = shown(places(), wide = 500.dp) { assertEquals(500f, at("page").width) }
}
