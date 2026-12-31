package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The buttons in panels' headings, and panels with nothing in them. */
@OptIn(ExperimentalTestApi::class)
class PanelHeadingTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp)) { content() } } }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.at(tag: String): DpRect = onNodeWithTag(tag).getBoundsInRoot()

    @Composable
    private fun Plus(tag: String, size: IconSize) = IconButton(DittoIcons.Add, "Add", {}, Modifier.testTag(tag), size)

    @Test
    fun buttonsHaveOneSizeAndOneColumnWhateverTheyAskFor() = shown({
        Column {
            for (size in IconSize.entries) Panel("Panel", Modifier.width(288.dp), onFold = {}, actions = { Plus("$size", size) }) {}
            DittoPage { Panel("Panel", Modifier.width(288.dp), onFold = {}, actions = { Plus("page", IconSize.Normal) }) {} }
        }
    }) {
        val all = (IconSize.entries.map { "$it" } + "page").map { at(it) }
        for (one in all) assertEquals(listOf(32.dp, 32.dp, all[0].left), listOf(one.width, one.height, one.left))
    }

    @Test
    fun theHeadingAloneAndTheTabsHaveTheSameButtons() = shown({
        Column {
            PanelHeading("Panel", actions = { Plus("heading", IconSize.Small) })
            PanelTabs(listOf(PanelTab("a", "Panel")), "a", {}, end = { Plus("tabs", IconSize.Small) })
        }
    }) { for (tag in listOf("heading", "tabs")) assertEquals(32.dp, at(tag).width, tag) }

    @Test
    fun whatIsNotInTheHeadingKeepsItsSize() = shown({
        Panel("Panel", Modifier.width(288.dp), actions = { FloatingContent { Plus("popup", IconSize.Small) } }) {
            Section("Sizes", actions = { Plus("section", IconSize.Small) }) {}
        }
    }) { for (tag in listOf("popup", "section")) assertEquals(20.dp, onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot().width, tag) }

    @Test
    fun aPanelWithNothingInItIsItsHeading() {
        var items by mutableStateOf(emptyList<ListItem<Int>>())
        shown({ Panel("Panel", Modifier.width(288.dp).testTag("panel")) { ItemList(items, picked = null, onPick = {}) } }) {
            assertEquals(36.dp, at("panel").height)
            items = listOf(ListItem(1, "Bevel"))
            waitForIdle()
            assertEquals(36.dp + 36.dp + 12.dp, at("panel").height)
        }
    }

    /** The last button of a heading without an arrow stands where the arrow would, the eye too. */
    @Test
    fun aHeadingWithoutAnArrowKeepsNoPlaceForIt() = shown({
        Column {
            Panel("Empty", Modifier.width(288.dp), onFold = {}, actions = { Plus("empty", IconSize.Small) }) {}
            Panel("Said", Modifier.width(288.dp), folded = true, onFold = {}, actions = { Plus("said", IconSize.Small) }, empty = true) {}
            Panel("Eye", Modifier.width(288.dp), onFold = {}, actions = { Plus("plus", IconSize.Small); PanelEye(Modifier.testTag("eye")) { emptyList() } }) {}
            Panel("Never folds", Modifier.width(288.dp), actions = { Plus("fixed", IconSize.Small) }) { Text("In it") }
            Panel("Full", Modifier.width(288.dp), onFold = {}, actions = { Plus("full", IconSize.Small) }) { Text("In it") }
        }
    }) {
        for (tag in listOf("empty", "said", "eye", "fixed")) assertEquals(284.dp, at(tag).right, tag)
        assertEquals(2.dp, at("eye").left - at("plus").right)
        // Before an arrow that is there: its box and the gap.
        assertEquals(284.dp - 34.dp, at("full").right)
    }

    /** Folded or not, and it opens with what comes first; its plus stands where the arrow comes with that. */
    @Test
    fun anEmptyPanelHasNoArrowAndOpensWithItsFirstItem() {
        val places = PanelPlaces(listOf("a", "b"), emptyList(), setOf("a", "b"))
        var items by mutableStateOf(emptyList<ListItem<Int>>())
        shown({
            PanelArea(places, listOf(
                PanelSpec("a", "First", actions = { Plus("empty", IconSize.Small) }, empty = items.isEmpty()) { ItemList(items, picked = null, onPick = {}) },
                PanelSpec("b", "Next", actions = { Plus("full", IconSize.Normal) }) { Text("In that") },
            ))
        }) {
            onAllNodes(hasStateDescription(DittoWords().open)).assertCountEquals(1)
            onAllNodes(hasStateDescription(DittoWords().fold)).assertCountEquals(0)
            // Folded, one that holds something has only its name and arrow.
            onNodeWithTag("full").assertDoesNotExist()
            places.fold("b", false)
            waitForIdle()
            assertEquals(at("full").left + 34.dp, at("empty").left)
            onNodeWithText("First").performClick()
            items = listOf(ListItem(1, "Bevel"))
            waitForIdle()
            onNodeWithText("Bevel").assertIsDisplayed()
            onAllNodes(hasStateDescription(DittoWords().fold)).assertCountEquals(2)
            assertEquals(at("full").left, at("empty").left)
        }
    }

    @Test
    fun aSmallSecondViewHasTheSameButtons() = shown({ SecondView("Front", {}, Modifier.size(320.dp, 200.dp).testTag("view"), onSwap = {}) {} }) {
        val (swap, close) = listOf(DittoWords().swapViews, DittoWords().close).map { onNodeWithContentDescription(it).getBoundsInRoot() }
        assertEquals(listOf(32.dp, 32.dp), listOf(swap.width, close.width))
        assertEquals(2.dp to 4.dp, close.left - swap.right to at("view").right - close.right)
    }

    @Test
    fun aHeightGivenByHandWaitsWhileThereIsNothingInIt() {
        val places = PanelPlaces(listOf("a", "b"), emptyList())
        places.change("a") { it.copy(height = 200.dp) }
        var full by mutableStateOf(false)
        fun ComposeUiTest.next() = onNodeWithText("Next").getBoundsInRoot().top - onNodeWithText("First").getBoundsInRoot().top
        shown({ PanelArea(places, listOf(PanelSpec("a", "First") { if (full) Text("In it") }, PanelSpec("b", "Next") { Text("In that") })) }) {
            assertEquals(46.dp, next())
            full = true
            waitForIdle()
            assertEquals(210.dp, next())
        }
    }

    /** With at least a pixel between them, at every size and on every screen. */
    @Test
    fun theCornerNeverTouchesTheIcon() {
        fun drawn(icon: ImageVector, size: IconSize, touch: Boolean, density: Float, corner: Boolean): List<Color> {
            val scene = ImageComposeScene(100, 100, Density(density)) {
                DittoTheme(Scheme.Dark, touch) { Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) { IconButton(icon, "Add", {}, size = size, opensMenu = corner, tint = Color.Red) } }
            }
            try {
                val pixels = scene.render().toComposeImageBitmap().toPixelMap()
                return List(100 * 100) { pixels[it % 100, it / 100] }
            } finally {
                scene.close()
            }
        }
        for (icon in listOf(DittoIcons.Add, DittoIcons.CropSquare, DittoIcons.AlignVerticalBottom)) for (size in IconSize.entries) for (touch in listOf(false, true)) for (density in listOf(1f, 1.5f, 2f)) {
            val alone = drawn(icon, size, touch, density, corner = false)
            val marked = drawn(icon, size, touch, density, corner = true)
            val mark = alone.indices.filter { alone[it] != marked[it] }
            assertTrue(mark.size > 6, "The corner is drawn")
            val near = mark.flatMap { at -> listOf(at, at - 1, at - 100, at - 101) }
            assertTrue(near.none { alone[it].red > 0.02f }, "${icon.name}, $size at $density, touch $touch")
        }
    }

    /** 8 long and 1 from the edges, in the tone of a hairline, whether the button is on or not. */
    @Test
    fun theCornerIsDimAndInTheButtonsCorner() {
        for (on in listOf(false, true)) {
            var tone = Color.Unspecified
            val scene = ImageComposeScene(36, 36, Density(1f)) {
                DittoTheme(Scheme.Dark, touch = false) {
                    tone = Ditto.colors.outlineVariant
                    Box(Modifier.background(Color.Black)) { IconButton(DittoIcons.Add, "Add", {}, size = IconSize.Tool, on = on, opensMenu = true) }
                }
            }
            try {
                val pixels = scene.render().toComposeImageBitmap().toPixelMap()
                // Below its slope, which is blended, all of it is there, its own corner too.
                for (x in 27..34) for (y in 27..34) if (x + y > 62) assertEquals(tone, pixels[x, y], "$x, $y, on $on")
                for (at in 26..35) assertTrue(tone != pixels[35, at] && tone != pixels[at, 35] && tone != pixels[26, at], "At $at, on $on")
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun anEmptyStatesActionStands12UnderItsText() {
        for (about in listOf("", "Drop a picture here.")) shown({ EmptyState("No layers yet", about = about, action = "Add") }) {
            val text = onNodeWithText(about.ifEmpty { "No layers yet" }).getBoundsInRoot()
            if (about.isNotEmpty()) assertEquals(8.dp, text.top - onNodeWithText("No layers yet").getBoundsInRoot().bottom)
            val word = onNodeWithText("Add", useUnmergedTree = true).getBoundsInRoot()
            assertEquals(12.dp + (32.dp - word.height) / 2, word.top - text.bottom)
        }
    }
}
