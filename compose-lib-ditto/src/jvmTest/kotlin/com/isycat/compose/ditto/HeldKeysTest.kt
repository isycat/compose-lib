package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The key of a tool that has more under it: let go it does its job, held it opens what the held button opens. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class HeldKeysTest {
    private val did = mutableListOf<String>()
    private var drags by mutableStateOf(false)
    private var enabled by mutableStateOf(true)

    private fun shown(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                val view = remember { FocusRequester() }
                val place = remember { BarPlace() }
                val unwraps = listOf(Tool("Angle", DittoIcons.Search) { did += "angle" }, Tool("Grid", DittoIcons.Add) { did += "grid" })
                fun act(event: KeyEvent): Boolean = (event.type == KeyEventType.KeyDown).also { if (it) did += keyName(event.key).orEmpty() }
                Box(Modifier.size(800.dp, 600.dp).testTag("view").onPreviewKeyEvent { event -> place.hears(event, { !drags }, ::act) || act(event) }.focusRequester(view).focusable()) {
                    ActionBar(
                        listOf(
                            listOf(
                                Tool("Move", DittoIcons.Search, { listOf(MenuItem("Gather") { did += "gather" }, MenuItem("Pull") { did += "pull" }) }, listOf("G"), enabled = enabled) { did += "picked" },
                                Tool("Scale", DittoIcons.Search, listOf("S")) {},
                                Tool("Snap", DittoIcons.Search, { listOf(MenuItem("Faces")) }, listOf("Shift", "Tab")) {},
                                Tool("Unwrap", DittoIcons.Search, listOf("U"), family = unwraps) {},
                            ),
                        ),
                        place, Modifier.fillMaxSize(),
                    )
                }
                LaunchedEffect(Unit) { view.requestFocus() }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        test()
    }

    private fun ComposeUiTest.key(key: Key, type: KeyEventType, shift: Boolean = false) {
        onAllNodes(isFocused()).let { it[it.fetchSemanticsNodes().lastIndex] }.performKeyPress(KeyEvent(key, type, isShiftPressed = shift))
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.wait(millis: Long) {
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    private fun ComposeUiTest.shows(text: String) = onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun letGoItDoesItsJobOnce() = shown {
        key(Key.G, KeyEventType.KeyDown)
        wait(100)
        assertEquals(emptyList(), did, "it may still be held")
        key(Key.G, KeyEventType.KeyUp)
        assertEquals(listOf("G"), did)
        wait(500)
        assertFalse(shows("Gather"))
    }

    @Test
    fun heldItOpensTheMenuAndDoesNothingElse() = shown {
        key(Key.G, KeyEventType.KeyDown)
        wait(320)
        assertTrue(shows("Gather"))
        // As the computer repeats a key that is down: the menu has a row with that letter.
        repeat(3) { key(Key.G, KeyEventType.KeyDown) }
        key(Key.G, KeyEventType.KeyUp)
        wait(100)
        assertTrue(shows("Gather"), "it stays when the key is let go")
        key(Key.DirectionDown, KeyEventType.KeyDown)
        key(Key.Enter, KeyEventType.KeyDown)
        key(Key.Enter, KeyEventType.KeyUp)
        wait(100)
        assertEquals(1, did.size, "$did")
        assertFalse(shows("Gather"))
        key(Key.G, KeyEventType.KeyDown)
        key(Key.G, KeyEventType.KeyUp)
        assertEquals("G", did.last(), "and the key works again")
    }

    @Test
    fun aFamilyAndAKeyWithShiftToo() = shown {
        key(Key.U, KeyEventType.KeyDown)
        wait(320)
        assertTrue(shows("Grid"))
        key(Key.U, KeyEventType.KeyUp)
        key(Key.DirectionDown, KeyEventType.KeyDown)
        key(Key.Enter, KeyEventType.KeyDown)
        key(Key.Enter, KeyEventType.KeyUp)
        assertEquals(1, did.size, "the arrows and Enter are the menu's")
        did.clear()
        key(Key.U, KeyEventType.KeyDown)
        wait(320)
        key(Key.U, KeyEventType.KeyUp)
        key(Key.Escape, KeyEventType.KeyDown)
        key(Key.Escape, KeyEventType.KeyUp)
        wait(100)
        assertFalse(shows("Grid"))
        key(Key.Tab, KeyEventType.KeyDown, shift = true)
        wait(320)
        assertTrue(shows("Faces"))
        assertEquals(emptyList(), did)
    }

    @Test
    fun otherKeysAreTheViews() = shown {
        key(Key.S, KeyEventType.KeyDown)
        key(Key.S, KeyEventType.KeyDown)
        assertEquals(listOf("S", "S"), did, "a tool with nothing under it repeats as ever")
        did.clear()
        key(Key.G, KeyEventType.KeyDown, shift = true)
        assertEquals(listOf("G"), did, "Shift G is another key")
        did.clear()
        enabled = false
        wait(50)
        key(Key.G, KeyEventType.KeyDown)
        assertEquals(listOf("G"), did)
    }

    @Test
    fun keysTypedFastKeepTheirOrder() = shown {
        key(Key.G, KeyEventType.KeyDown)
        key(Key.X, KeyEventType.KeyDown)
        key(Key.G, KeyEventType.KeyUp)
        key(Key.X, KeyEventType.KeyUp)
        assertEquals(listOf("G", "X"), did)
    }

    @Test
    fun noMenuOpensUnderADrag() = shown {
        key(Key.G, KeyEventType.KeyDown)
        drags = true
        wait(320)
        assertFalse(shows("Gather"))
        assertEquals(listOf("G"), did)
    }

    @Test
    fun keysAsAProgramWritesThem() {
        assertTrue(listOf("Shift", "Tab").isChord(listOf("Shift", "Tab")))
        assertTrue(listOf("⇧", "Tab").isChord(listOf("Shift", "Tab")))
        assertTrue(listOf("Ctrl+E").isChord(listOf("Ctrl", "E")))
        assertFalse(listOf("G").isChord(listOf("Shift", "G")))
        assertFalse(emptyList<String>().isChord(listOf("G")))
        assertFalse(listOf("G P").isChord(listOf("G")))
    }
}
