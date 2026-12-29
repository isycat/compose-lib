package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tab over a view, the menu of a panel that shows one named thing, and the one of a setting's name. */
@OptIn(ExperimentalTestApi::class)
class PanelKeysTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp)) { content() } } }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.press(key: Key, shift: Boolean = false) {
        onRoot().performKeyInput { if (shift) withKeyDown(Key.ShiftLeft) { pressKey(key) } else pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.menuOf(text: String) {
        onNodeWithText(text).performMouseInput { rightClick() }
        waitForIdle()
    }

    private fun ComposeUiTest.pick(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private val view = FocusRequester()
    private val places = PanelPlaces(listOf("size"), listOf("paint"))
    private val panels = ViewPanels()

    @Composable
    private fun Program(view: Modifier) = AroundView(Modifier.fillMaxSize(), panels) {
        Box(Modifier.fillMaxSize().focusRequester(this.view).then(view))
        PanelArea(
            places,
            listOf(
                PanelSpec("size", "Size") { PropertyRow("Width") { NumberField(2.0, {}, "Width", Modifier.testTag("width")) } },
                PanelSpec("paint", "Paint") { PropertyRow("Name") { Field("Red", {}, "Name", Modifier.testTag("name")) } },
            ),
        )
        Box { Button("Tool", {}, Modifier.testTag("tool")) }
    }

    private fun tabHidesAndShows(view: Modifier) = shown({ Program(view) }) {
        runOnIdle { this@PanelKeysTest.view.requestFocus() }
        press(Key.Tab)
        assertTrue(places.hidden)
        onNodeWithText("Size").assertDoesNotExist()
        press(Key.Tab)
        assertFalse(places.hidden)
        onNodeWithText("Size").assertExists()
        press(Key.Tab, shift = true)
        assertFalse(places.hidden, "Shift Tab is no key of the panels")
    }

    @Test
    fun tabHidesThePanelsWhileTheViewHasTheKeyboard() = tabHidesAndShows(Modifier.focusable())

    @Test
    fun tabHidesThemForAViewThatSaysNothingOfWhereItIs() = tabHidesAndShows(Modifier.focusTarget())

    @Test
    fun tabStaysWhatItIsInAFieldAPanelAndOnAButton() = shown({ Program(Modifier.focusable()) }) {
        assertTrue(panels.enter(Edge.Right))
        waitForIdle()
        assertEquals(Edge.Right, panels.within)
        press(Key.Tab)
        assertFalse(places.hidden, "in a panel")
        assertTrue(panels.enter(Edge.Left))
        waitForIdle()
        assertEquals(Edge.Left, panels.within)
        assertFalse(panels.hideOrShow())
        onNodeWithTag("tool").performClick()
        waitForIdle()
        assertNull(panels.within)
        press(Key.Tab)
        assertFalse(places.hidden, "on a button over the view")
    }

    private fun ComposeUiTest.hold(key: Key, millis: Long = 1200) {
        onRoot().performKeyInput { keyDown(key); advanceEventTime(millis) }
        waitForIdle()
    }

    private fun ComposeUiTest.letGo(key: Key) {
        onRoot().performKeyInput { keyUp(key) }
        waitForIdle()
    }

    @Test
    fun heldDownItTurnsThePanelsOverOnce() = shown({ Program(Modifier.focusable()) }) {
        runOnIdle { view.requestFocus() }
        for (hidden in listOf(true, false, true)) for (millis in listOf(1200L, 1260L)) {
            if (millis == 1260L) press(Key.Tab)
            hold(Key.Tab, millis)
            assertEquals(hidden, places.hidden)
            letGo(Key.Tab)
        }
    }

    /** The field outside the views hands the keyboard on to the view while Tab is held. */
    @Test
    fun heldFromAFieldItLeavesThePanelsAlone() = shown({
        Column {
            Field("Red", {}, "Beside")
            Program(Modifier.focusable())
        }
    }) {
        onNodeWithContentDescription("Beside").performClick()
        waitForIdle()
        hold(Key.Tab)
        assertFalse(places.hidden)
        letGo(Key.Tab)
        press(Key.Tab)
        assertTrue(places.hidden, "a press of its own")
    }

    @Test
    fun aNamedThingsPanelKeepsItsOwnEntries() = shown({
        PanelArea(PanelPlaces(emptyList(), listOf("lamp")), listOf(PanelSpec("lamp", "Lamp", menu = { listOf(MenuItem("Duplicate")) }, named = true) { Text("In it") }))
    }) {
        menuOf("Lamp")
        for (entry in listOf("Duplicate", "Fold", "Dock left", "Float")) onNodeWithText(entry).assertExists()
        pick("Dock left")
        menuOf("Lamp")
        onNodeWithText("Dock right").assertExists()
    }

    @Test
    fun aSettingsNameCopiesPastesAndGoesBack() {
        var width by mutableStateOf(2.5)
        var depth by mutableStateOf<Double?>(null)
        var on by mutableStateOf(false)
        var back = 0
        shown({
            PropertyRows(Modifier.size(300.dp, 400.dp)) {
                PropertyRow("Width", changed = "1 mm", onBack = { back++ }) { NumberField(width, { width = it }, "W", unit = Measure.Millimetres) }
                PropertyRow("Depth") { NumberField(depth, { depth = it }, "D", unit = Measure.Centimetres) }
                SwitchRow("Shadow", on, { on = it })
                PropertyRow("Volume") { ReadValue("12", unit = "cm³") }
            }
        }) {
            menuOf("Width")
            pick("Copy")
            menuOf("Depth")
            pick("Paste")
            assertEquals(0.25, depth!!, 1e-9, "in its own unit")
            menuOf("Width")
            pick("Back to the default")
            assertEquals(1, back)
            menuOf("Shadow")
            pick("Paste")
            assertFalse(on, "a length doesn't fit a switch")
        }
    }

    @Test
    fun aSettingThatWasNotChangedHasNoWayBack() = shown({ PropertyRow("Depth") { NumberField(null, {}, "D") } }) {
        menuOf("Depth")
        onNodeWithText("Copy").assertExists()
        onNodeWithText("Paste").assertExists()
        onNodeWithText("Back to the default").assertDoesNotExist()
    }

    @Test
    fun aProgramsEntriesComeAfterThem() = shown({ PropertyRow("Width", menu = { listOf(MenuItem("Key it"), MenuItem("Copy")) }) { NumberField(2.0, {}, "W") } }) {
        menuOf("Width")
        onNodeWithText("Key it").assertExists()
        onNodeWithText("Copy").assertExists()
        onNodeWithText("Paste").assertExists()
    }

    @Test
    fun threeNumbersOfOneValueArePastedTogether() {
        var from by mutableStateOf(Triple(1.0, 2.0, 3.0))
        var to by mutableStateOf(Triple(0.0, 0.0, 0.0))
        shown({
            PropertyRows(Modifier.size(300.dp, 300.dp)) {
                AxisField("From", Part(from.first, {}), Part(from.second, {}), Part(from.third, {}))
                AxisField("To", Part(to.first, { to = to.copy(first = it) }), Part(to.second, to.let { was -> { to = was.copy(second = it) } }), Part(to.third, to.let { was -> { to = was.copy(third = it) } }))
            }
        }) {
            menuOf("From")
            pick("Copy")
            menuOf("To")
            pick("Paste")
            waitForIdle()
            assertEquals(from, to)
        }
    }
}
