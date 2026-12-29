package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the programs' own parts did before the shared ones took their place, and the shared ones do too. */
@OptIn(ExperimentalTestApi::class)
class OriginalsTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false) { Box(Modifier.size(900.dp, 600.dp).testTag("all")) { content() } } }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.press(at: Offset) {
        onNodeWithTag("all").performMouseInput { click(at) }
        waitForIdle()
    }

    @Test
    fun aSubmenuOpensWithoutAWait() = shown({ MenuContent(listOf(MenuItem("Copy"), MenuItem("Case", submenu = { listOf(MenuItem("Upper")) })), {}) }) {
        mainClock.autoAdvance = false
        onNodeWithText("Case").performMouseInput {
            moveTo(center - Offset(4f, 0f))
            moveTo(center)
        }
        repeat(4) { mainClock.advanceTimeByFrame() }
        onNodeWithText("Upper").assertExists()
    }

    @Test
    fun aSlowSecondPressOnAChosenRowRenamesAndAQuickOneOpens() {
        var chosen by mutableStateOf(emptySet<String>())
        shown({ Tree(listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta")), chosen, { chosen = it }, onEnter = { said += "open $it" }, onRename = { key, to -> said += "$key is $to" }) }) {
            fun press(name: String) = onNodeWithText(name).performMouseInput { click() }
            press("Alpha")
            mainClock.advanceTimeBy(1000)
            onNode(hasSetTextAction()).assertDoesNotExist()
            press("Alpha")
            press("Alpha")
            mainClock.advanceTimeBy(1000)
            onNode(hasSetTextAction()).assertDoesNotExist()
            assertEquals(listOf("open a"), said)
            press("Alpha")
            mainClock.advanceTimeBy(1000)
            waitForIdle()
            onNode(hasSetTextAction()).assertExists()
        }
    }

    @Test
    fun theOthersMakeRoomForATabThatIsDragged() {
        fun tab(name: String) = DocumentTab(name, name, DittoIcons.ViewInAr) { }
        var tabs by mutableStateOf(listOf("Alpha", "Beta", "Gamma").map(::tab))
        shown({
            Tabs(TabSet(tabs, "Alpha", {}, { key, to ->
                val one = tabs.first { it.key == key }
                tabs = (tabs - one).toMutableList().apply { add(to, one) }
            }))
        }) {
            fun left(name: String) = onNodeWithText(name).getUnclippedBoundsInRoot().left
            val (alpha, gamma) = left("Alpha") to left("Gamma")
            onNodeWithTag("all").performMouseInput {
                moveTo(Offset(30f, 20f))
                press()
                moveTo(Offset(50f, 20f))
                moveTo(Offset(100f, 20f))
            }
            waitForIdle()
            assertEquals(alpha + 70.dp, left("Alpha"), "under the pointer")
            assertEquals(alpha, left("Beta"), "in its place")
            onNodeWithTag("all").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf("Beta", "Alpha", "Gamma"), tabs.map { it.key })
            assertEquals(listOf(alpha, gamma), listOf(left("Beta"), left("Gamma")))
        }
    }

    @Test
    fun aPressBesideAQuestionCancelsItAndOneInItOrBesideAFormDoesNot() {
        var form by mutableStateOf(false)
        shown({ Dialog("Delete it?", "Delete", {}, { said += "cancel" }, about = "It is used.", content = if (form) ({ Text("Name") }) else null) }) {
            onNodeWithText("It is used.").assertIsDisplayed()
            press(Offset(450f, 300f))
            onNodeWithText("It is used.").performMouseInput { click() }
            waitForIdle()
            assertEquals(emptyList(), said)
            press(Offset(40f, 40f))
            assertEquals(listOf("cancel"), said)
            form = true
            waitForIdle()
            press(Offset(40f, 40f))
            assertEquals(listOf("cancel"), said)
        }
    }

    @Test
    fun aDraggedNumberHasAStrongerFillAndALavenderEdge() {
        var value by mutableStateOf(50.0)
        shown({ NumberField(value, { value = it }, "Size", Modifier.width(200.dp).testTag("field"), limits = Limits(0.0, 100.0)) }) {
            fun pixels() = onNodeWithTag("field").captureToImage().toPixelMap()
            val rest = pixels()
            onNodeWithTag("field").performMouseInput {
                moveTo(Offset(100f, 16f))
                press()
                moveTo(Offset(90f, 16f))
                moveTo(Offset(110f, 16f))
            }
            waitForIdle()
            val held = pixels()
            assertTrue(held[60, 5].blue > rest[60, 5].blue + 0.02f, "fill ${rest[60, 5]} ${held[60, 5]}")
            assertTrue(held[150, 0].blue > rest[150, 0].blue + 0.2f, "edge ${rest[150, 0]} ${held[150, 0]}")
        }
    }

    @Test
    fun aMarkedRangeHoldsAtRoundNumbersAndItsEnds() {
        val limits = Limits(3.0, 98.0, stepped = false, marked = true)
        assertEquals(19, limits.marks.size, "every 5 from 5 to 95")
        fun held(value: Double) = limits.held((value - 3) / 95)
        assertEquals(50.0, held(50.6)!!, 1e-9)
        assertEquals(98.0, held(97.6)!!, 1e-9)
        assertNull(held(52.0))
        assertEquals(emptyList(), Limits(0.0, 100.0).marks)
    }

    @Test
    fun aBarDocksAtACornerOrTheMiddleOfAnEdge() {
        val view = IntSize(1000, 600)
        fun lands(x: Int, y: Int) = barLanding(Offset(x.toFloat(), y.toFloat()), IntSize(200, 36), view, 48f)
        assertEquals(
            listOf(BarPlace.At.TopLeft, BarPlace.At.Top, BarPlace.At.TopRight, BarPlace.At.BottomLeft, BarPlace.At.Bottom, BarPlace.At.BottomRight, BarPlace.At.Left, BarPlace.At.Right, BarPlace.At.Free),
            listOf(lands(10, 10), lands(400, 10), lands(790, 10), lands(10, 550), lands(400, 550), lands(790, 550), lands(10, 280), lands(790, 280), lands(400, 280)),
        )
    }
}
