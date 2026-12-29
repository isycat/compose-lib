package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A press on a row of a list in a panel that scrolls leaves the row where it is, though the whole list takes the keyboard. */
@OptIn(ExperimentalTestApi::class)
class LongListPressTest {
    private val scroll = ScrollState(0)
    private var chosen by mutableStateOf(emptySet<Int>())

    private fun shown(above: Dp, content: @Composable ColumnScope.() -> Unit, test: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Column {
                    Button("First", {}, Modifier.testTag("first"))
                    Box(Modifier.size(300.dp, 400.dp)) {
                        ScrollColumn(state = scroll) {
                            Spacer(Modifier.height(above))
                            content()
                            Spacer(Modifier.height(50.dp))
                        }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private suspend fun ComposeUiTest.staysOn(row: Int, from: Int = 0) {
        scroll.scrollTo(from)
        waitForIdle()
        val before = scroll.value
        val at = onNodeWithText("Row $row").getBoundsInRoot().top
        onNodeWithText("Row $row").performClick()
        waitForIdle()
        assertEquals(setOf(row), chosen)
        assertEquals(before, scroll.value)
        assertEquals(at, onNodeWithText("Row $row").getBoundsInRoot().top)
    }

    /** Not its bounds alone, which end where they are cut. */
    private fun ComposeUiTest.assertInView(row: Int) = onNodeWithText("Row $row").run {
        assertIsDisplayed()
        assertEquals(fetchSemanticsNode().size.height.toFloat(), fetchSemanticsNode().boundsInRoot.height, "Row $row is cut")
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Composable
    private fun Rows(count: Int) = Tree(List(count) { TreeItem(it, "Row $it") }, chosen, { chosen = it })

    @Composable
    private fun Nested(count: Int) = NestedList(List(count) { NestedItem(it, "Row $it") }, chosen.firstOrNull(), { chosen = setOf(it) })

    @Composable
    private fun Tabular(count: Int) = TabularList(List(count) { it }, listOf(TableColumn<Int>("name", "Name", text = { "Row $it" })), { it }, chosen, { chosen = it }, Modifier.heightIn(max = 380.dp))

    @Test
    fun aLongTreeAtTheTop() = shown(0.dp, { Rows(200) }) { staysOn(3) }

    @Test
    fun aLongTreeUnderAHeading() = shown(60.dp, { Rows(200) }) { staysOn(3) }

    @Test
    fun aLongTreeInItsMiddle() = shown(60.dp, { Rows(200) }) { staysOn(20, from = 400) }

    @Test
    fun aLongTreeAtItsEnd() = shown(60.dp, { Rows(200) }) { staysOn(198, from = 100_000) }

    @Test
    fun aTreePartlyInView() = shown(250.dp, { Rows(10) }) { staysOn(1) }

    @Test
    fun aTreePartlyInViewAfterTheKeyboard() = shown(250.dp, { Rows(10) }) {
        onNodeWithTag("first").performClick()
        press(Key.ShiftLeft)
        staysOn(1)
    }

    @Test
    fun aLongNestedList() = shown(0.dp, { Nested(100) }) { staysOn(3) }

    @Test
    fun aNestedListPartlyInView() = shown(250.dp, { Nested(10) }) { staysOn(1) }

    @Test
    fun aTabularListPartlyInView() = shown(250.dp, { Tabular(30) }) { staysOn(1) }

    @Test
    fun tabBringsALongTreeFromItsStart() = shown(300.dp, { Rows(200) }) {
        onNodeWithTag("first").performClick()
        press(Key.Tab)
        assertInView(0)
    }

    @Test
    fun arrowsKeepTheRowInView() = shown(0.dp, { Rows(200) }) {
        staysOn(3)
        repeat(20) { press(Key.DirectionDown) }
        assertEquals(setOf(23), chosen)
        assertInView(23)
        repeat(20) { press(Key.DirectionUp) }
        assertInView(3)
    }

    @Test
    fun arrowsKeepTheNestedRowInView() = shown(0.dp, { Nested(100) }) {
        staysOn(3)
        repeat(20) { press(Key.DirectionDown) }
        assertEquals(setOf(23), chosen)
        assertInView(23)
        repeat(20) { press(Key.DirectionUp) }
        assertInView(3)
    }
}
