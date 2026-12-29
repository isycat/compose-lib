package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The keyboard and the tools of a view: a tool the mouse took leaves Enter to the view, and the keys still reach it. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class ToolKeysTest {
    private var picked = 0
    private val heard = ArrayList<Key>()
    private var at = Offset.Zero
    private var door = Offset.Zero
    private var eye = Offset.Zero
    private var opened = 0
    private var tabs = Rect.Zero
    private var front by mutableStateOf("One")
    private var time = 0L
    private val scene = ImageComposeScene(400, 200, Density(1f)) {
        DittoTheme(Scheme.Dark, reduceMotion = true) {
            val view = remember { FocusRequester() }
            Box(Modifier.fillMaxSize().onKeyEvent { event -> if (event.type == KeyEventType.KeyDown) heard += event.key; false }) {
                Box(Modifier.fillMaxSize().focusRequester(view).focusable())
                Row {
                    ToolButton(Tool("Wire", DittoIcons.Search) { picked++ }, Modifier.onGloballyPositioned { at = it.boundsInWindow().center })
                    MenuButton("Check", DittoIcons.Search, Modifier.onGloballyPositioned { door = it.boundsInWindow().center }) { opened++; listOf(MenuItem("Rules") {}) }
                    ViewEye(Modifier.onGloballyPositioned { eye = it.boundsInWindow().center }) { opened++; listOf(MenuItem("Grid") {}) }
                }
                Tabs(TabSet(listOf("One", "Two").map { DocumentTab(it, it, DittoIcons.Search) }, front, { front = it as String }), Modifier.align(Alignment.BottomStart).height(40.dp).onGloballyPositioned { tabs = it.boundsInWindow() })
            }
            LaunchedEffect(Unit) { view.requestFocus() }
        }
    }

    private fun settle() = repeat(4) { scene.render(time); time += 100_000_000 }

    private fun key(key: Key) {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) scene.sendKeyEvent(KeyEvent(key, type))
        settle()
    }

    @Test
    fun aToolTakenByTheMouseLeavesEnterToTheView() {
        settle()
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, button = PointerButton.Primary, buttons = PointerButtons(isPrimaryPressed = true))
        settle()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary, buttons = PointerButtons())
        settle()
        assertEquals(1, picked)
        key(Key.Enter)
        assertEquals(1, picked, "Enter does not take the tool again")
        assertEquals(listOf(Key.Enter), heard)
        scene.close()
    }

    private fun click(place: Offset) {
        scene.sendPointerEvent(PointerEventType.Move, place)
        scene.sendPointerEvent(PointerEventType.Press, place, button = PointerButton.Primary, buttons = PointerButtons(isPrimaryPressed = true))
        settle()
        scene.sendPointerEvent(PointerEventType.Release, place, button = PointerButton.Primary, buttons = PointerButtons())
        settle()
    }

    private fun aMenuClosedByEscapeLeavesEnterToTheView(from: Offset) {
        click(from)
        assertTrue(opened > 0, "the menu opened")
        key(Key.Escape)
        opened = 0
        heard.clear()
        click(at)
        assertEquals(1, picked)
        key(Key.Enter)
        assertEquals(0, opened, "Enter does not open the menu again")
        assertEquals(1, picked)
        assertEquals(listOf(Key.Enter), heard)
        scene.close()
    }

    @Test
    fun aMenuButtonsMenuClosedByEscapeLeavesEnterToTheView() {
        settle()
        aMenuClosedByEscapeLeavesEnterToTheView(door)
    }

    @Test
    fun theEyesMenuClosedByEscapeLeavesEnterToTheView() {
        settle()
        aMenuClosedByEscapeLeavesEnterToTheView(eye)
    }

    @Test
    fun aTabTakenByTheMouseLeavesTheKeysToTheView() {
        settle()
        for ((x, name) in listOf(20f to "One", 140f to "Two")) {
            click(Offset(tabs.left + x, tabs.center.y))
            assertEquals(name, front)
            heard.clear()
            key(Key.R)
            assertEquals(listOf(Key.R), heard)
            key(Key.Enter)
            assertEquals(listOf(Key.R, Key.Enter), heard, "Enter is no press of the tab")
        }
        scene.close()
    }

    @Test
    fun theKeysStillReachATool() {
        settle()
        key(Key.Tab)
        key(Key.Enter)
        assertEquals(1, picked)
        scene.close()
    }
}
