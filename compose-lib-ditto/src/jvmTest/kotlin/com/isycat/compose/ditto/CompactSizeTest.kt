package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The one compact size, 32, in the places that have it. */
@OptIn(ExperimentalTestApi::class)
class CompactSizeTest {
    private fun shown(touch: Boolean = false, content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp)) { content() } } }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.height(tag: String): Dp = onNodeWithTag(tag).getBoundsInRoot().height

    @Test
    fun rowsAndControlsOfAPanel() = shown(content = {
        Column {
            Field("Oak", {}, "Name", Modifier.testTag("field"))
            IconButton(DittoIcons.Search, "Find", {}, Modifier.testTag("button"))
            Breadcrumbs(listOf(Crumb("parts") {}, Crumb("bolt") {}), Modifier.testTag("path"), docked = true)
        }
    }) {
        for (tag in listOf("field", "button", "path")) assertEquals(32.dp, height(tag), tag)
    }

    @Test
    fun theTitleBarsSearch() = shown(content = { TitleBar("ditto", onSearch = {}) }) {
        assertEquals(32.dp, onNode(hasText("Search") and hasClickAction()).getBoundsInRoot().height)
    }

    @Test
    fun aTabularListsRowsAndItsColumnNames() = shown(content = {
        TabularList(listOf("Oak", "Elm"), listOf(TableColumn("wood", "Wood", { it })), { it }, emptySet(), {}, Modifier.size(300.dp, 200.dp).testTag("list"))
    }) {
        val rows = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
        val (first, second) = List(2) { onAllNodes(rows)[it].getUnclippedBoundsInRoot() }
        assertEquals(32.dp, first.height)
        assertEquals(34.dp, second.top - first.top)
        assertEquals(32.dp, first.top - onNodeWithTag("list").getUnclippedBoundsInRoot().top)
    }

    @Test
    fun aTablesColumnNames() = shown(content = {
        Table(listOf("Oak", "Elm"), listOf(TableColumn("wood", "Wood", { it })), { it }, Modifier.size(300.dp, 200.dp).testTag("table"))
    }) {
        val first = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))[0].getUnclippedBoundsInRoot()
        assertEquals(32.dp to 32.dp, first.top - onNodeWithTag("table").getUnclippedBoundsInRoot().top to first.height)
    }

    @Test
    fun settingsInADialogButNotItsOwnFields() = shown(content = {
        Dialog("Export", "Export", {}, {}) {
            DialogRow("Name") { Field("bolt", {}, "Name", Modifier.testTag("own")) }
            PropertyRow("Type") { Field("STL", {}, "Type", Modifier.testTag("setting")) }
        }
    }) {
        assertEquals(40.dp to 32.dp, height("own") to height("setting"))
    }

    @Test
    fun settingsInAMenuStandApart() = shown(content = {
        Menu({}) { listOf("Radius", "Strength").map { name -> MenuSetting(name) { Field("1", {}, name, Modifier.testTag(name)) } } }
    }) {
        val (first, second) = listOf("Radius", "Strength").map { onNodeWithTag(it).getUnclippedBoundsInRoot() }
        assertEquals(32.dp to 4.dp, first.height to second.top - first.bottom)
    }

    @Test
    fun theButtonAfterManyTabsHasItsRoom() {
        for (touch in listOf(false, true)) shown(touch, { Box(Modifier.width(500.dp).testTag("bar")) { Tabs(TabSet((1..12).map { DocumentTab("$it", "Drawing number $it", DittoIcons.ViewInAr) }, "1", {}, onAdd = {})) } }) {
            val add = onNodeWithContentDescription("New tab").getUnclippedBoundsInRoot()
            assertEquals(if (touch) 48.dp else 32.dp, add.right - add.left)
            assertTrue(add.right <= 500.dp, "$add")
        }
    }
}
