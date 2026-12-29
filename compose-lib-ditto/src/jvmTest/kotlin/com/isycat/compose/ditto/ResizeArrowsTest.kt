@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerIconService
import androidx.compose.ui.platform.LocalPointerIconService
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import java.awt.Cursor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Everything that sizes something shows arrows over it and through the whole drag, past its limits too, and never the hand (EDITOR-ALIGN-39). */
@OptIn(ExperimentalTestApi::class)
class ResizeArrowsTest {
    private class Shown : PointerIconService {
        var now: PointerIcon? = null
        override fun getIcon() = now ?: PointerIcon.Default
        override fun setIcon(value: PointerIcon?) { now = value }
        override fun getStylusHoverIcon(): PointerIcon? = null
        override fun setStylusHoverIcon(value: PointerIcon?) = Unit
    }

    private val shown = Shown()

    private fun room(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalPointerIconService provides shown) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp).testTag("room")) { content() } }
            }
        }
        test()
    }

    /** Takes hold at [from] and goes [by] and back in steps, with the arrows of [way] all along. */
    private fun ComposeUiTest.arrows(what: String, way: Resizes, from: Offset, by: List<Offset>) {
        fun check(where: String) {
            waitForIdle()
            assertNotEquals(PointerIcon.Hand, shown.now, "$what, $where")
            assertEquals(way.pointer, shown.now, "$what, $where")
        }
        val room = onNodeWithTag("room")
        room.performMouseInput { moveTo(Offset(500f, 690f)) }
        room.performMouseInput { moveTo(from) }
        check("over it")
        room.performMouseInput { press() }
        check("pressed")
        for (to in by) for (step in 1..4) {
            room.performMouseInput { moveTo(from + to * (step / 4f)) }
            check("dragged by ${to * (step / 4f)}")
        }
        room.performMouseInput { moveTo(from) }
        check("dragged back")
        room.performMouseInput { release() }
        room.performMouseInput { moveTo(Offset(500f, 690f)) }
        waitForIdle()
    }

    private fun panel(key: String) = PanelSpec(key, "Panel $key") { Column { repeat(3) { Box(Modifier.height(20.dp)) { Text("Row $it") } } } }

    @Test
    fun panelEdgesAtTheHeadingAndBelowIt() {
        for (folded in listOf(false, true)) {
            val places = PanelPlaces(listOf("a"), listOf("b", "c"))
            places.change("b") { it.copy(at = DpOffset(450.dp, 100.dp)) }
            if (folded) for (key in listOf("a", "b", "c")) places.change(key) { it.copy(folded = true) }
            room({ PanelArea(places, listOf(panel("a"), panel("b"), panel("c"))) }) {
                for (off in listOf(-3f, 0f, 3f, 5f)) for (down in listOf(2f, 18f, 60f)) {
                    // Inside the line the heading is pressed from edge to edge, and a folded panel is no more than that.
                    if (down < 36f && off < 0f || down > 36f && folded) continue
                    arrows("left, $off, $down down, folded $folded", Resizes.Across, Offset(304f + off, 16f + down), listOf(Offset(995f - (304f + off), 0f), Offset(5f - (304f + off), 0f)))
                    arrows("floating, $off, $down down, folded $folded", Resizes.Across, Offset(738f + off, 100f + down), listOf(Offset(995f - (738f + off), 0f), Offset(5f - (738f + off), 0f)))
                    arrows("right, $off, $down down, folded $folded", Resizes.Across, Offset(695f - off, 16f + down), listOf(Offset(995f - (695f - off), 0f), Offset(5f - (695f - off), 0f)))
                }
            }
        }
    }

    @Test
    fun panelBottoms() {
        val places = PanelPlaces(listOf("a"), emptyList())
        places.change("a") { it.copy(height = 200.dp) }
        room({ PanelArea(places, listOf(panel("a"))) }) {
            for (off in listOf(-3f, 0f, 3f)) arrows("bottom, $off", Resizes.UpDown, Offset(100f, 216f + off), listOf(Offset(0f, 440f), Offset(0f, -210f)))
        }
    }

    @Test
    fun splitViewsAndDocks() {
        for (vertical in listOf(true, false)) for (off in listOf(-3f, 0f, 3f)) {
            val place = SplitPlace(300f)
            room({ Split(place, vertical = vertical, folds = false, first = { Box(Modifier.fillMaxSize().pressed()) }, second = { Box(Modifier.fillMaxSize().pressed()) }) }) {
                if (vertical) arrows("split, $off", Resizes.Across, Offset(300f + off, 200f), listOf(Offset(690f, 0f), Offset(-290f, 0f)))
                else arrows("split, $off", Resizes.UpDown, Offset(200f, 300f + off), listOf(Offset(0f, 380f), Offset(0f, -290f)))
            }
        }
    }

    /** As a pressable heading or row under an edge. */
    @Composable
    private fun Modifier.pressed() = pressable(RectangleShape) {}

    @Test
    fun theCornerOfASmallView() {
        room({
            var size by remember { mutableStateOf(DpSize(300.dp, 200.dp)) }
            SecondView("Small", {}, Modifier.offset(100.dp, 100.dp).size(size), onSize = {
                size = DpSize((size.width + it.x).coerceIn(200.dp, 400.dp), (size.height + it.y).coerceIn(150.dp, 300.dp))
            }) {}
        }) { arrows("corner", Resizes.Falling, Offset(394f, 294f), listOf(Offset(300f, 300f), Offset(-250f, -150f))) }
    }

    @Test
    fun columnsOfATableAndOfNames() {
        val state = TableState()
        val columns = listOf(TableColumn<String>("a", "First", { it }), TableColumn("b", "Second", { it }))
        room({ Box(Modifier.width(600.dp)) { Table(listOf("one", "two"), columns, { it }, state = state) } }) {
            state.widths += "a" to 200.dp
            state.widths += "b" to 200.dp
            waitForIdle()
            arrows("column", Resizes.Across, Offset(EDGE_OF_FIRST, 10f), listOf(Offset(100f, 0f), Offset(-190f, 0f)))
        }
    }

    @Test
    fun aGuideOfTheRulers() = room({
        Rulers(Offset(100f, 100f), 2f, Measure.Millimetres, guides = listOf(Guide("g", true, 50.0)), onGuides = object : GuideActions {
            override fun onAdd(upright: Boolean, at: Double) = Unit
            override fun onMove(guide: Guide, to: Double) = Unit
            override fun onRemove(guide: Guide) = Unit
        })
    }) { arrows("guide", Resizes.Across, Offset(200f, 300f), listOf(Offset(600f, 0f), Offset(-190f, 0f))) }

    @Test
    fun noWayIsTheHand() {
        for (way in Resizes.entries) assertNotEquals(PointerIcon.Hand, way.pointer)
        assertEquals(PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR)), Resizes.Falling.pointer)
    }

    private companion object {
        const val EDGE_OF_FIRST = 197f
    }
}
