package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** With a menu open, a press on another button that opens one goes straight there. Every other press beside it only closes it. */
@OptIn(ExperimentalTestApi::class)
class MenuToMenuTest {
    private val said = mutableListOf<String>()

    @Composable
    private fun Doors() {
        at(20, 20) { MenuButton("First", DittoIcons.Search) { listOf(MenuItem("Row one")) } }
        at(20, 220) { MenuButton("Second", DittoIcons.Search) { listOf(MenuItem("Row two")) } }
        at(400, 20) { Button("Plain", { said += "plain" }) }
        at(400, 220) {
            var on by remember { mutableStateOf(1) }
            SelectField(listOf(Option(1, "Rose"), Option(2, "Teal")), on, { on = it }, "Colour", Modifier.width(160.dp))
        }
        at(400, 420) { MenuButton("Off", DittoIcons.Search, enabled = false) { listOf(MenuItem("Row off")) } }
    }

    @Composable
    private fun at(x: Int, y: Int, content: @Composable () -> Unit) = Box(Modifier.offset(x.dp, y.dp)) { content() }

    private fun shown(content: @Composable () -> Unit = { Doors() }, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(800.dp, 600.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.middle(text: String): Offset = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center

    /** As the system sends it: to the window, whatever lies there. */
    private fun ComposeUiTest.press(at: Offset) {
        onNodeWithTag("room").performMouseInput { click(at) }
        waitForIdle()
    }

    private fun ComposeUiTest.open(): List<String> = listOf("Row one", "Row two", "Teal", "Row off", "Under").filter { onAllNodesOf(it) > 0 }

    private fun ComposeUiTest.onAllNodesOf(text: String): Int = onAllNodes(androidx.compose.ui.test.hasText(text), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun oneClickGoesFromOneMenuToTheNext() = shown {
        val (first, second, field) = listOf("First", "Second", "Rose").map { middle(it) }
        press(first)
        assertEquals(listOf("Row one"), open())
        press(second)
        assertEquals(listOf("Row two"), open())
        press(field)
        assertEquals(listOf("Teal"), open())
        press(first)
        assertEquals(listOf("Row one"), open())
        press(first)
        assertEquals(emptyList(), open(), "its own button closes it")
        press(first)
        assertEquals(listOf("Row one"), open())
    }

    @Test
    fun anotherButtonOnlyClosesIt() = shown {
        val (first, plain, off) = listOf("First", "Plain", "Off").map { middle(it) }
        press(first)
        press(plain)
        assertEquals(emptyList(), open())
        assertEquals(emptyList(), said)
        press(plain)
        assertEquals(listOf("plain"), said)
        press(first)
        press(off)
        assertEquals(emptyList(), open())
    }

    @Test
    fun onlyWhatOpensAMenuLightsUp() = shown {
        val (first, second, plain) = listOf("First", "Second", "Plain").map { middle(it) }
        press(first)
        fun tone(at: Offset, pointer: Offset): Any {
            onNodeWithTag("room").performMouseInput { moveTo(pointer) }
            waitForIdle()
            return onNodeWithTag("room").captureToImage().toPixelMap()[at.x.toInt(), at.y.toInt() - 11]
        }
        val away = Offset(700f, 580f)
        assertNotEquals(tone(second, away), tone(second, second))
        assertEquals(tone(second, away), tone(second, plain), "and goes out again")
        assertEquals(tone(plain, away), tone(plain, plain))
    }

    @Test
    fun theKeysAreInTheMenuThatIsOpen() = shown {
        val (first, second) = listOf("First", "Second").map { middle(it) }
        press(first)
        press(second)
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(emptyList(), open())
    }

    @Test
    fun aButtonUnderSomethingThatFloatsIsNotReached() = shown({
        at(20, 20) { MenuButton("First", DittoIcons.Search) { listOf(MenuItem("Row one")) } }
        at(300, 300) { MenuButton("Hidden", DittoIcons.Search) { listOf(MenuItem("Under")) } }
        at(280, 280) { Popover(Modifier.size(200.dp, 100.dp)) {} }
    }) {
        val (first, hidden) = listOf("First", "Hidden").map { middle(it) }
        press(first)
        press(hidden)
        assertEquals(emptyList(), open())
    }

    @Test
    fun fromAMenuAtThePointerToo() = shown({
        ContextMenu({ listOf(MenuItem("Row one")) }) { Column(Modifier.size(700.dp, 500.dp)) { MenuButton("Second", DittoIcons.Search) { listOf(MenuItem("Row two")) } } }
    }) {
        val second = middle("Second")
        onNodeWithTag("room").performMouseInput { rightClick(Offset(400f, 300f)) }
        waitForIdle()
        assertEquals(listOf("Row one"), open())
        press(second)
        assertEquals(listOf("Row two"), open())
    }

    /** The bar measures its buttons with and without names, by copies that are never shown: a press must not go to those. */
    @Test
    fun oneClickGoesThroughTheMenusOfABar() {
        val menus = listOf("Add" to "Row one", "Select" to "Row two", "Mesh" to "Under").map { (name, row) -> FloatingMenu(name, DittoIcons.Search) { listOf(MenuItem(row)) } }
        for (room in listOf(600, 150)) shown({ at(20, 20) { Box(Modifier.width(room.dp).testTag("menus")) { FloatingMenus(menus) } } }) {
            val places = onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInWindow.center }
            assertEquals(3, places.size)
            for ((at, row) in places.zip(listOf("Row one", "Row two", "Under")) + (places[0] to "Row one")) {
                press(at)
                assertEquals(listOf(row), open(), "in $room")
            }
        }
    }
}
