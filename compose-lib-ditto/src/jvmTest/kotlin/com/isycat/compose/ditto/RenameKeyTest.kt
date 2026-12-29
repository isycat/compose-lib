package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A program whose key for renaming is another than F2 has that one in every part, and written in its menus. */
@OptIn(ExperimentalTestApi::class)
class RenameKeyTest {
    private val asked = mutableListOf<String>()

    private fun shown(key: RenameKey?, content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(reduceMotion = true) { Column(Modifier.width(320.dp)) { if (key == null) content() else CompositionLocalProvider(LocalRenameKey provides key, content = content) } } }
        test()
    }

    private val ctrlR = RenameKey("Ctrl+R") { it.key == Key.R && it.isCtrlPressed }

    private fun ComposeUiTest.fields() = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size

    /** What [Key.F2] and what Ctrl+R begin on the row or heading called [name]. */
    private fun ComposeUiTest.begun(name: String, begun: () -> Int): Pair<Int, Int> {
        onNodeWithText(name).performClick()
        waitForIdle()
        onNodeWithText(name).performKeyInput { pressKey(Key.F2) }
        waitForIdle()
        val first = begun()
        if (first == 0) onNodeWithText(name).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        waitForIdle()
        return first to begun()
    }

    @Test
    fun headings() {
        val sub: @Composable () -> Unit = { SubSection("Walk", DittoIcons.Tune, true, {}, onRename = {}) { Text("Inside") } }
        shown(ctrlR, sub) { assertEquals(0 to 1, begun("Walk") { fields() }) }
        shown(null, sub) { assertEquals(1 to 1, begun("Walk") { fields() }) }
    }

    @Test
    fun theMenuSaysTheKey() = shown(ctrlR, { Section("Walk", DittoIcons.Tune, true, {}, onRename = {}) { Text("Inside") } }) {
        onNodeWithText("Walk").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Ctrl+R", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun lists() {
        val list: @Composable () -> Unit = { ItemList(listOf(ListItem("a", "Walk")), "a", {}, menu = { listOf(MenuItem("Rename") { asked += "list" }) }) }
        shown(ctrlR, list) { assertEquals(0 to 1, begun("Walk") { asked.size }) }
    }

    @Test
    fun nestedListsAndTrees() {
        shown(ctrlR, { NestedList(listOf(NestedItem("a", "Walk", 0)), "a", {}, onRename = { asked += it }) }) { assertEquals(0 to 1, begun("Walk") { asked.size }) }
        shown(ctrlR, { Tree(listOf(TreeItem("a", "Walk", 0)), setOf("a"), {}, onRename = { _, _ -> }) }) { assertEquals(0 to 1, begun("Walk") { fields() }) }
    }
}
