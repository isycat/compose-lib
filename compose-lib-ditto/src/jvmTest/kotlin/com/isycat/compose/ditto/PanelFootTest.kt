package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The room under the last row of a list that scrolls itself in a panel: the last row's light stays off the panel's round corners, and rows that scroll are cut only at its edge. */
@OptIn(ExperimentalTestApi::class)
class PanelFootTest {
    /** What the list is given at its sides. */
    private val foot = 6f

    private fun shown(height: Int = 700, content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(600.dp, height.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    @Composable
    private fun Rows(name: String, count: Int, list: LazyListState) =
        Tree(TreeRows(List(count) { it }, unfolds = false) { TreeItem(it, "$name $it", modifier = Modifier.testTag("$name $it")) }, setOf(count - 1), {}, list, Modifier.padding(horizontal = 6.dp))

    private fun panel(name: String, count: Int, list: LazyListState) = PanelSpec(name, name, scrolls = false) { ScrollHints(list) { Rows(name, count, list) } }

    private fun ComposeUiTest.bottom(tag: String) = onNodeWithTag(tag).getBoundsInRoot().bottom.value

    /** Where the panel's ground, which is all that is drawn at [x], ends after [from]. */
    private fun ComposeUiTest.ends(from: Float, x: Int = 100): Float {
        val pixels = onNodeWithTag("room").captureToImage().toPixelMap()
        return (from.toInt() until pixels.height).first { pixels[x, it].alpha < 0.7f }.toFloat()
    }

    @Test
    fun aShortListHasRoomUnderItsLastRow() = shown(content = { PanelArea(PanelPlaces(listOf("a"), emptyList()), listOf(panel("a", 3, LazyListState()))) }) {
        assertEquals(foot, ends(bottom("a 2")) - bottom("a 2"), 1.5f)
    }

    @Test
    fun aLongListIsCutAtThePanelsEdgeAndHasTheRoomAtItsEnd() {
        val list = LazyListState()
        shown(300, { PanelArea(PanelPlaces(listOf("a"), emptyList()), listOf(panel("a", 40, list))) }) {
            val end = ends(200f)
            // The row that is cut goes on to the very edge.
            val last = list.layoutInfo.visibleItemsInfo.last()
            assertTrue(last.offset + last.size >= list.layoutInfo.viewportSize.height, "rows are drawn down to the edge")
            runOnIdle { runBlocking { list.scrollToItem(39) } }
            waitForIdle()
            assertEquals(end, ends(200f), "the panel stays as it is")
            assertEquals(foot, end - bottom("a 39"), 1.5f)
        }
    }

    @Test
    fun theHintsShowAtBothEndsAndTheBarCountsTheRoom() {
        val list = LazyListState()
        lateinit var bar: Scrolled
        shown(300, {
            bar = scrolled(list)
            PanelArea(PanelPlaces(listOf("a"), emptyList()), listOf(panel("a", 14, list)))
        }) {
            // How bright the arrow in the middle of the panel is drawn, near its top and its foot.
            val end = ends(200f).toInt()
            fun arrow(rows: IntRange) = onNodeWithTag("room").captureToImage().toPixelMap().let { seen -> rows.maxOf { y -> (130..180).maxOf { x -> seen[x, y].red } } } > 0.4f
            fun above() = arrow(48..72)
            fun below() = arrow(end - 26..end - 4)
            assertEquals(false to true, above() to below(), "at its start")
            runOnIdle { runBlocking { list.scrollToItem(4) } }
            waitForIdle()
            assertEquals(true to true, above() to below(), "in its middle")
            runOnIdle { runBlocking { list.scrollToItem(13) } }
            waitForIdle()
            assertTrue(above(), "at its end")
            assertEquals(false, list.canScrollForward)
            assertEquals(bar.content - bar.viewport, bar.offset, 2f)
        }
    }

    @Test
    fun panelsUnderOneAnotherEachHaveIt() = shown(content = { PanelArea(PanelPlaces(listOf("a", "b"), emptyList()), listOf(panel("a", 3, LazyListState()), panel("b", 2, LazyListState()))) }) {
        for (last in listOf("a 2", "b 1")) assertEquals(foot, ends(bottom(last)) - bottom(last), 1.5f, last)
    }

    @Test
    fun aPanelThatIsDockedFlushAndOneWithoutRowsHaveNone() {
        val list = LazyListState()
        shown(content = { Panel("a", Modifier.width(288.dp).testTag("panel"), docked = Edge.Left, scrolls = false) { Rows("a", 3, list) } }) { assertEquals(bottom("a 2"), bottom("panel"), 0.5f) }
        shown(content = { Panel("a", Modifier.width(288.dp).testTag("panel"), scrolls = false) { Rows("a", 0, LazyListState()) } }) { assertEquals(36f, bottom("panel"), 1f) }
    }

    @Test
    fun aListInWhatScrollsInThePanelHasNoneOfItsOwn() = shown(content = {
        Panel("a", Modifier.width(288.dp).testTag("panel"), scrolls = false) { ScrollColumn { Box(Modifier.size(288.dp, 200.dp).testTag("box")) { Rows("a", 40, LazyListState(39)) } } }
    }) { assertEquals(bottom("box"), bottom("a 39"), 0.5f) }

    @Test
    fun theRoomIsThatAtTheSidesInListsOfAnyKind() {
        val lists = mapOf<String, @Composable (Modifier) -> Unit>(
            "tree" to { Tree(TreeRows(listOf(1, 2)) { TreeItem(it, "Row $it") }, emptySet(), {}, LazyListState(), it) },
            "tabular" to { TabularList(listOf(1, 2), listOf(TableColumn<Int>("name", "Name", text = { "Row $it" })), { it }, emptySet(), {}, it) },
            "table" to { Table(listOf(1, 2), listOf(TableColumn<Int>("name", "Name", text = { "Row $it" })), { it }, it) },
        )
        for ((name, list) in lists) {
            fun high(side: Int): Float {
                var high = 0f
                shown(content = { Panel("a", Modifier.width(288.dp).testTag("panel"), scrolls = false) { list(Modifier.padding(horizontal = side.dp)) } }) { high = bottom("panel") }
                return high
            }
            val flush = high(0)
            for (side in listOf(6, 8)) assertEquals(flush + side, high(side), 0.5f, "$name, $side at its sides")
        }
    }
}
