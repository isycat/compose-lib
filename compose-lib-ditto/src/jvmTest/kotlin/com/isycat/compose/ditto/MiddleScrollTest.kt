package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whatever scrolls does so by the middle button, a program's own views as Compose makes them included: none is told to. */
class MiddleScrollTest {
    private class Hand(val scene: ImageComposeScene) {
        private var time = 0L

        fun frames(count: Int = 12) = repeat(count) { scene.render(time).close(); time += 16_000_000L }
        fun move(to: Offset) = scene.sendPointerEvent(PointerEventType.Move, to)
        fun press(at: Offset, button: PointerButton = PointerButton.Tertiary) = scene.sendPointerEvent(PointerEventType.Press, at, button = button)
        fun release(at: Offset, button: PointerButton = PointerButton.Tertiary) = scene.sendPointerEvent(PointerEventType.Release, at, button = button)

        /** Holds the middle button from [from] to [by] away, for some frames. */
        fun drag(from: Offset, by: Offset) {
            move(from)
            frames(1)
            press(from)
            move(from + by)
            frames()
            release(from + by)
            frames(2)
        }
    }

    private fun shown(wide: Int = 600, high: Int = 400, look: @Composable () -> Unit, does: Hand.() -> Unit) {
        val scene = ImageComposeScene(wide, high, Density(1f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.fillMaxSize().background(Ditto.colors.surface)) { look() } }
        }
        try {
            Hand(scene).run { frames(4); does() }
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun Long(scroll: ScrollState, modifier: Modifier = Modifier) = Column(modifier.size(200.dp, 300.dp).verticalScroll(scroll)) { repeat(100) { Text("Row $it") } }

    @Test
    fun aProgramsOwnColumnAndListScroll() {
        val column = ScrollState(0)
        val list = LazyListState()
        shown(look = {
            Row { Long(column); LazyColumn(Modifier.size(200.dp, 300.dp), list) { items(200) { Text("Item $it") } } }
        }) {
            drag(Offset(100f, 100f), Offset(0f, 80f))
            assertTrue(column.value > 20, "${column.value}")
            drag(Offset(300f, 100f), Offset(0f, 80f))
            assertTrue(list.firstVisibleItemIndex * 100 + list.firstVisibleItemScrollOffset > 20)
            val far = column.value
            drag(Offset(100f, 200f), Offset(0f, -40f))
            assertTrue(column.value < far, "up again")
            val rests = column.value
            frames()
            assertEquals(rests, column.value, "letting go ends it")
        }
    }

    @Test
    fun aPopupsOwnColumnScrolls() {
        val scroll = ScrollState(0)
        shown(look = { Popup { Long(scroll) } }) {
            drag(Offset(100f, 100f), Offset(0f, 80f))
            assertTrue(scroll.value > 20, "${scroll.value}")
        }
    }

    @Test
    fun whatScrollsBothWaysGoesBoth() {
        for (downFirst in listOf(true, false)) {
            val down = ScrollState(0)
            val along = ScrollState(0)
            shown(look = {
                val room = Modifier.size(200.dp, 300.dp)
                Box(if (downFirst) room.verticalScroll(down).horizontalScroll(along) else room.horizontalScroll(along).verticalScroll(down)) { Box(Modifier.size(2000.dp)) }
            }) {
                drag(Offset(100f, 100f), Offset(60f, 80f))
                assertTrue(down.value > 20 && along.value > 20, "$downFirst ${down.value} ${along.value}")
            }
        }
    }

    /** A strip of tabs that is too long leaves the press to the panel round it, and has it where nothing round it scrolls. */
    @Test
    fun aStripGoesSidewaysOnlyWhereNothingScrollsDown() {
        for (within in listOf(true, false)) {
            val down = ScrollState(0)
            val along = ScrollState(0)
            shown(look = {
                Column(Modifier.size(200.dp, 300.dp).verticalScroll(down)) {
                    Box(Modifier.horizontalScroll(along)) { Box(Modifier.size(1000.dp, 40.dp)) }
                    if (within) Box(Modifier.size(100.dp, 1000.dp))
                }
            }) {
                drag(Offset(50f, 20f), Offset(80f, 80f))
                assertEquals(within, down.value > 0, "down ${down.value}")
                assertEquals(!within, along.value > 0, "along ${along.value}")
            }
        }
    }

    /** As the wheel does: a panel with little to scroll does not keep its column from being scrolled. */
    @Test
    fun whatIsAtItsEndPassesTheRestOn() {
        val inner = ScrollState(0)
        val outer = ScrollState(0)
        shown(look = {
            Column(Modifier.size(200.dp, 300.dp).verticalScroll(outer)) {
                Column(Modifier.size(200.dp, 100.dp).verticalScroll(inner)) { Box(Modifier.size(100.dp, 110.dp)) }
                Box(Modifier.size(100.dp, 1000.dp))
            }
        }) {
            drag(Offset(50f, 20f), Offset(0f, 100f))
            assertEquals(10, inner.value)
            assertTrue(outer.value > 20, "${outer.value}")
        }
    }

    @Test
    fun aClickKeepsItOnUntilAPressAnywhere() {
        val scroll = ScrollState(0)
        val at = Offset(100f, 100f)
        for (elsewhere in listOf(Offset(500f, 350f), Offset(100f, 200f))) shown(look = { Long(scroll) }) {
            move(at)
            press(at)
            release(at)
            move(at + Offset(0f, 50f))
            frames()
            val on = scroll.value
            assertTrue(on > 10, "on after a click: $on")
            move(elsewhere)
            press(elsewhere, PointerButton.Primary)
            release(elsewhere, PointerButton.Primary)
            frames(2)
            val ended = scroll.value
            frames()
            assertEquals(ended, scroll.value, "ended by a press at $elsewhere")
            drag(at, Offset(0f, 60f))
            assertTrue(scroll.value > ended, "and starts again")
        }
    }

    @Test
    fun aViewOfWhichAllShowsLeavesThePress() {
        var heard = 0
        shown(look = {
            Box(Modifier.size(200.dp, 300.dp).middleScroll(Unit, { true }, vertical = true, horizontal = false) { heard++ }) {
                Column(Modifier.size(200.dp, 100.dp).verticalScroll(ScrollState(0))) { Text("One") }
            }
        }) {
            drag(Offset(50f, 20f), Offset(0f, 80f))
            assertTrue(heard > 0)
        }
    }

    @Test
    fun aColumnOfPanelsScrollsWhole() {
        val keys = (1..9).map { "p$it" }
        val places = PanelPlaces(emptyList(), keys)
        shown(1200, 700, { PanelArea(places, keys.map { key -> PanelSpec(key, "Panel $key") { repeat(4) { SwitchRow("Row $it", true, {}) } } }) }) {
            fun top() = scene.semanticsOwners.flatMap { it.getAllSemanticsNodes(mergingEnabled = false) }.first { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Panel p1" } == true }.positionInRoot.y
            val before = top()
            // On a heading, and then on a row.
            drag(Offset(1000f, 34f), Offset(0f, 60f))
            val once = top()
            assertTrue(once < before - 10, "$before to $once")
            drag(Offset(1000f, 300f), Offset(0f, -60f))
            assertTrue(top() > once + 10, "$once to ${top()}")
        }
    }

    /** Every part the gallery draws: a middle press on whatever tells that it has more to show scrolls something. */
    @Test
    fun nothingInTheGalleryIsLeftOut() {
        var tried = 0
        val still = mutableListOf<String>()
        for ((name, sample) in SAMPLES) shown(sample.width, sample.height, { Box(Modifier.padding(20.dp)) { sample.look() } }) {
            frames(20)
            fun all() = scene.semanticsOwners.flatMap { it.getAllSemanticsNodes(mergingEnabled = false) }
            fun ranges(node: SemanticsNode) = listOfNotNull<ScrollAxisRange>(node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange), node.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)).filter { it.maxValue() > 0f }
            fun places() = all().associate { node -> node.id to ranges(node).map { it.value() } }
            for (node in all().filter { ranges(it).isNotEmpty() }) {
                val seen = node.boundsInRoot
                if (seen.width < 8 || seen.height < 8) continue
                // A middle press on a tab closes it.
                if (all().any { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab && seen.center in it.boundsInRoot }) continue
                tried++
                val before = places()
                drag(seen.center, Offset(70f, 70f))
                if (places() == before) drag(seen.center, Offset(-70f, -70f))
                if (places() == before) still += "$name ${node.config}"
            }
        }
        assertTrue(tried > 5, "$tried")
        assertEquals(emptyList(), still)
    }
}
