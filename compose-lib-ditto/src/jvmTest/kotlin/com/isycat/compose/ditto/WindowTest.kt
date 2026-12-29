package com.isycat.compose.ditto

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where panels and bars go when they are dragged, and what a held tool and a question do. */
@OptIn(ExperimentalTestApi::class)
class WindowTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp).testTag("room")) { content() } } }
        test()
    }

    private fun ComposeUiTest.drag(from: Offset, by: Offset, to: Offset) = onNodeWithTag("room").performMouseInput {
        moveTo(from)
        press()
        moveTo(by)
        moveTo(to)
        release()
    }.also { waitForIdle() }

    private val panels = listOf("a", "b", "c").map { key -> PanelSpec(key, "Panel $key") { Text("In $key") } }

    private fun places(saved: String? = null) = PanelPlaces(listOf("a", "b"), listOf("c"), saved)

    @Test
    fun aHeadingDraggedToTheOtherSideDocksThere() {
        val places = places()
        shown({ PanelArea(places, panels) }) {
            drag(Offset(100f, 34f), Offset(300f, 300f), Offset(930f, 600f))
            assertEquals(listOf("c", "a"), places.slots.filter { it.side == Edge.Right }.flatMap { it.keys })
            assertTrue(onNodeWithText("Panel a").getBoundsInRoot().left > 600.dp)
        }
    }

    @Test
    fun aHeadingsNameIsTypedAnewByF2OrItsMenu() {
        val places = places()
        val names = mutableListOf<String>()
        val cube = PanelSpec("a", "Cube", onRename = { names += it }) { Text("In a") }
        shown({ PanelArea(places, listOf(cube)) }) {
            fun folded() = places.slots.single { "a" in it.keys }.folded
            onNodeWithText("Cube").performMouseInput { doubleClick() }
            waitForIdle()
            assertFalse(folded(), "Two quick presses fold and open it")
            onAllNodes(hasSetTextAction()).assertCountEquals(0)

            mainClock.advanceTimeBy(5000)
            onNodeWithText("Cube").performMouseInput {
                click()
                advanceEventTime(1000)
                click()
            }
            waitForIdle()
            assertFalse(folded())
            onAllNodes(hasSetTextAction()).assertCountEquals(0)

            onNodeWithContentDescription("Cube").requestFocus()
            onNodeWithContentDescription("Cube").performKeyInput { pressKey(Key.F2) }
            waitForIdle()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            onAllNodes(hasSetTextAction()).assertCountEquals(0)

            onNodeWithText("Cube").performMouseInput { rightClick() }
            waitForIdle()
            onNodeWithText(DittoWords().rename).performClick()
            waitForIdle()
            onNode(hasSetTextAction()).performMouseInput { click() }
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Spacebar) }
            waitForIdle()
            assertFalse(folded(), "What is typed in the heading does not press it")
            onNode(hasSetTextAction()).performTextReplacement("Crate")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("Crate"), names)
            onAllNodes(hasSetTextAction()).assertCountEquals(0)
        }
    }

    @Test
    fun aSlowSecondPressTypesANameWhereThereIsNothingToFold() {
        val cube = PanelSpec("a", "Cube", onRename = {}) {}
        shown({ PanelArea(places(), listOf(cube)) }) {
            waitForIdle()
            onNodeWithText("Cube").performMouseInput {
                click()
                advanceEventTime(1000)
                click()
            }
            waitForIdle()
            onAllNodes(hasSetTextAction()).assertCountEquals(1)
        }
    }

    @Test
    fun aPressFoldsAsItIsLetGoAndNotOnceItHasGone8() {
        var folded by mutableStateOf(false)
        shown({ Panel("Cube", Modifier.width(288.dp), folded = folded, onFold = { folded = it }) { Text("In it") } }) {
            fun pressed(far: Float) = onNodeWithTag("room").performMouseInput {
                moveTo(Offset(100f, 18f))
                press()
                moveTo(Offset(100f + far, 18f))
            }
            pressed(6f)
            assertFalse(folded)
            onNodeWithTag("room").performMouseInput { release() }
            assertTrue(folded)
            pressed(8f)
            onNodeWithTag("room").performMouseInput { release() }
            assertTrue(folded)
        }
    }

    /** The heading is the one button that folds: a stop for the keys, which its arrow is not. */
    @Test
    fun theKeysFoldAPanelByItsHeading() {
        val places = places()
        var acted = 0
        val panel = PanelSpec("a", "Cube", onRename = {}, actions = { IconButton(DittoIcons.Close, "Act", { acted++ }) }) { Text("In a") }
        shown({ PanelArea(places, listOf(panel)) }) {
            fun folded() = places.slots.single { "a" in it.keys }.folded
            val heading = onNodeWithContentDescription("Cube")
            onAllNodes(hasClickAction()).assertCountEquals(2)
            heading.requestFocus()
            for (key in listOf(Key.Enter, Key.Spacebar)) {
                heading.performKeyInput { pressKey(key) }
                waitForIdle()
                heading.assert(hasStateDescription(DittoWords().open))
                assertTrue(folded(), "$key")
                heading.performKeyInput { pressKey(key) }
                waitForIdle()
                assertFalse(folded(), "$key")
            }
            // On a button of it, and in its name's field, they are that one's own.
            onNodeWithContentDescription("Act").requestFocus()
            onNodeWithContentDescription("Act").performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(1 to false, acted to folded())
            heading.requestFocus()
            heading.performKeyInput { pressKey(Key.F2) }
            waitForIdle()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Spacebar); pressKey(Key.Enter) }
            waitForIdle()
            assertFalse(folded())
        }
    }

    @Test
    fun onePressAnywhereOnAHeadingFoldsAtOnce() {
        val places = places()
        var acted = 0
        val panel = PanelSpec("a", "Cube", actions = { IconButton(DittoIcons.Close, "Act", { acted++ }) }) { Text("In a") }
        shown({ PanelArea(places, listOf(panel)) }) {
            fun folded() = places.slots.single { "a" in it.keys }.folded
            val heading = onNodeWithText("Cube").getBoundsInRoot()
            val middle = heading.top.value + (heading.bottom - heading.top).value / 2
            val end = onNodeWithContentDescription("Cube").getBoundsInRoot().right.value
            mainClock.autoAdvance = false
            // Its first and last pixels, the name, the empty middle, the arrow and what is beside that.
            for (at in listOf(Offset(18f, middle), Offset(200f, 11f), Offset(200f, 45f), Offset(heading.left.value + 5, middle), Offset(end - 20, middle), Offset(end - 2, middle))) {
                val before = folded()
                onNodeWithTag("room").performMouseInput { click(at) }
                // No wait for a second press.
                assertEquals(!before, folded(), "$at")
                mainClock.advanceTimeBy(1000)
                if (folded()) {
                    onNodeWithTag("room").performMouseInput { click(at) }
                    mainClock.advanceTimeBy(1000)
                }
                assertFalse(folded())
            }
            mainClock.autoAdvance = true
            onNodeWithContentDescription("Act").performMouseInput { click() }
            assertEquals(1 to false, acted to folded(), "A button in it is its own")
            onNodeWithText("Cube").performMouseInput { rightClick() }
            waitForIdle()
            assertFalse(folded(), "A right press opens the menu")
        }
    }

    @Test
    fun aTabInFrontFoldsAndAnotherOpens() {
        val places = places()
        shown({ PanelArea(places, panels) }) {
            drag(Offset(100f, 34f), Offset(300f, 300f), Offset(750f, 34f))
            fun slot() = places.slots.single { "a" in it.keys }
            onNodeWithText("Panel a").performMouseInput { click() }
            assertTrue(slot().folded)
            onNodeWithText("Panel c").performMouseInput { click() }
            assertEquals("c" to false, slot().front to slot().folded)
        }
    }

    @Test
    fun aOneOffPanelNamesItsWayOut() {
        val said = mutableListOf<String>()
        shown({ OneOffPanel("Audit", { said += "mend" }, { said += "leave" }, cancel = "Close", main = "Mend") {} }) {
            onNodeWithText("Close").performClick()
            onNodeWithText("Mend").performClick()
            assertEquals(listOf("leave", "mend"), said)
        }
    }

    @Test
    fun aHeadingLetGoInTheMiddleFloatsThere() {
        val places = places()
        shown({ PanelArea(places, panels) }) {
            drag(Offset(100f, 34f), Offset(300f, 300f), Offset(500f, 400f))
            val at = checkNotNull(places.slots.single { "a" in it.keys }.at)
            assertEquals(410f, at.x.value, 2f)
            assertEquals(376f, at.y.value, 2f)
        }
    }

    @Test
    fun aHeadingLetGoOnAnotherJoinsItAsATab() {
        val places = places()
        shown({ PanelArea(places, panels) }) {
            drag(Offset(100f, 34f), Offset(300f, 300f), Offset(750f, 34f))
            assertEquals(listOf("c", "a"), places.slots.single { "a" in it.keys }.keys)
            onNodeWithText("In a").assertIsDisplayed()
            onNodeWithText("Panel c").performClick()
            onNodeWithText("In c").assertIsDisplayed()
        }
    }

    @Test
    fun panelsMayStartFoldedAndGoBackToThat() {
        val places = PanelPlaces(listOf("a"), listOf("c"), folded = setOf("c"), wide = mapOf(Edge.Right to 316.dp))
        assertEquals(316.dp, places.width(Edge.Right))
        places.show("c")
        assertEquals(false, places.slots.single { "c" in it.keys }.folded)
        places.putBack()
        assertEquals(true, places.slots.single { "c" in it.keys }.folded)
    }

    @Test
    fun aColumnIsSizedByItsFreeEdgeWhereverThatIsTaken() {
        // Inside the edge and beside it, beside the heading, and with every panel folded.
        for ((x, y, folded) in listOf(Triple(-3f, 60f, false), Triple(3f, 60f, false), Triple(3f, 30f, false), Triple(3f, 30f, true))) {
            val places = PanelPlaces(listOf("a", "b"), listOf("c"), if (folded) setOf("a", "b", "c") else emptySet(), emptyMap())
            shown({ PanelArea(places, panels) }) {
                val left = 10f + 288f + x
                drag(Offset(left, y), Offset(left + 20f, y), Offset(left + 40f, y))
                assertEquals(328f, places.width(Edge.Left).value, 1f, "left at $x, $y, folded $folded")
                val right = 1000f - 10f - 288f - x
                drag(Offset(right, y), Offset(right - 20f, y), Offset(right - 40f, y))
                assertEquals(328f, places.width(Edge.Right).value, 1f, "right at $x, $y, folded $folded")
                assertEquals(folded, places.slots.all { it.folded })
            }
        }
    }

    @Test
    fun aSideIsTakenByWhatIsDockedThereAlone() {
        val places = places()
        assertTrue(places.docked(Edge.Left, listOf("a")))
        assertEquals(false, places.docked(Edge.Right, listOf("a")))
        places.land(listOf("a"), Landing.Free(androidx.compose.ui.unit.DpOffset(40.dp, 50.dp)))
        assertEquals(false, places.docked(Edge.Left, listOf("a")))
        places.hidden = true
        assertEquals(false, places.docked(Edge.Left, listOf("b")))
    }

    @Test
    fun shortPanelsLeaveTheirRoomToTheOnesAbove() {
        val tall = PanelSpec("a", "Panel a") { Box(Modifier.size(10.dp, 500.dp).testTag("tall")) }
        val short = listOf("b", "c").map { key -> PanelSpec(key, "Panel $key") { Text("In $key") } }
        shown({ PanelArea(PanelPlaces(listOf("a", "b", "c"), emptyList()), listOf(tall) + short) }) {
            assertTrue(onNodeWithText("Panel b").getBoundsInRoot().top > 500.dp)
            onNodeWithText("In c").assertIsDisplayed()
        }
    }

    private fun high(key: String, height: () -> Dp) = PanelSpec(key, "Panel $key") { Box(Modifier.size(10.dp, height()).testTag("in $key")) }

    /** From the top of its heading to the top of the panel under it. */
    private fun ComposeUiTest.between(above: String, below: String) = onNodeWithText("Panel $below").getBoundsInRoot().top - onNodeWithText("Panel $above").getBoundsInRoot().top

    @Test
    fun panelsTooTallTogetherShareTheirColumnEvenly() {
        val panels = listOf(high("a") { 1200.dp }, high("b") { 60.dp }, high("c") { 900.dp }, high("d") { 0.dp })
        shown({ PanelArea(PanelPlaces(listOf("a", "b", "c", "d"), emptyList(), folded = setOf("d")), panels) }) {
            val short = between("b", "c")
            assertTrue(short in 100.dp..124.dp, "$short")
            assertEquals(between("a", "b").value, between("c", "d").value, 2f)
            // The folded one ends the column, 10 above the window's edge.
            assertEquals(700f - 10 - 36, onNodeWithText("Panel d").getBoundsInRoot().top.value - 8, 4f)
        }
    }

    @Test
    fun aPanelThatShrinksGivesItsRoomBack() {
        var height by mutableStateOf(900.dp)
        shown({ PanelArea(remember { PanelPlaces(listOf("a", "b"), emptyList()) }, listOf(high("a") { height }, high("b") { 900.dp })) }) {
            val even = between("a", "b")
            height = 50.dp
            waitForIdle()
            assertTrue(between("a", "b") < 110.dp)
            height = 900.dp
            waitForIdle()
            assertEquals(even.value, between("a", "b").value, 1f)
        }
    }

    @Test
    fun aPanelDraggedToAHeightKeepsItAndTheOthersShareTheRest() {
        val places = PanelPlaces(listOf("a", "b", "c"), emptyList())
        shown({ PanelArea(places, listOf("a", "b", "c").map { high(it) { 900.dp } }) }) {
            places.change("a") { it.copy(height = 300.dp) }
            waitForIdle()
            assertEquals(310f, between("a", "b").value, 1f)
            assertEquals(190f, between("b", "c").value, 1f)
            places.change("a") { it.copy(height = 2000.dp) }
            waitForIdle()
            assertEquals(142f, between("b", "c").value, 1f)
        }
    }

    @Test
    fun aColumnWithNoRoomForThreeRowsOfEachScrollsAsAWhole() {
        val keys = listOf("a", "b", "c", "d", "e", "f")
        shown({ PanelArea(PanelPlaces(keys, emptyList()), keys.map { high(it) { 170.dp } }) }) {
            assertEquals(142f, between("a", "b").value, 1f)
            assertTrue(onNodeWithText("Panel f").getBoundsInRoot().top > 700.dp)
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(100f, 34f))
                scroll(100f)
            }
            waitForIdle()
            assertEquals(142f, between("a", "b").value, 1f)
            assertEquals(700f - 10 - 132, onNodeWithText("Panel f").getBoundsInRoot().top.value - 8, 4f)
        }
    }

    @Test
    fun panelsThatShowAtOnceNeedingTheEyesRoomHaveIt() {
        val places = PanelPlaces(emptyList(), listOf("a", "b")).apply { eyeRoom = 56.dp }
        val panels = listOf(high("a") { 60.dp }, high("b") { 2000.dp })
        val margins = { _: Edge -> PaddingValues(16.dp, 16.dp, 16.dp, 72.dp) }
        shown({ PanelArea(places, panels, margins) }) {
            assertEquals(true, places.eyeBeside)
            assertEquals(700f - 16, places.bounds("b")!!.bottom, 1f)
        }
    }

    @Test
    fun aOneOffPanelThatJustFitsAboveTheEyeLeavesItInTheCorner() {
        val places = PanelPlaces(emptyList(), listOf("a")).apply { eyeRoom = 56.dp }
        var changes = 0
        shown({
            val beside = places.eyeBeside
            SideEffect { if (beside) changes++ }
            PanelArea(places, emptyList(), margins = PaddingValues(16.dp, 16.dp, 16.dp, 72.dp), oneOff = { Box(Modifier.size(100.dp, 612.dp)) })
        }) {
            assertEquals(false, places.eyeBeside)
            assertTrue(changes <= 1, "$changes")
        }
    }

    @Test
    fun theEyeMovesBesideAColumnThatNeedsItsRoom() {
        var height by mutableStateOf(100.dp)
        val places = PanelPlaces(emptyList(), listOf("a")).apply { eyeRoom = 56.dp }
        shown({ PanelArea(places, listOf(high("a") { height }), margins = PaddingValues(16.dp, 16.dp, 16.dp, 72.dp)) }) {
            assertEquals(false, places.eyeBeside)
            // Too tall for the column that ends above the eye, though not for the one that does not.
            height = 590.dp
            waitForIdle()
            assertEquals(true, places.eyeBeside)
            height = 2000.dp
            waitForIdle()
            assertEquals(true, places.eyeBeside)
            height = 500.dp
            waitForIdle()
            assertEquals(false, places.eyeBeside)
            height = 2000.dp
            waitForIdle()
            places.hidden = true
            waitForIdle()
            assertEquals(false, places.eyeBeside)
        }
    }

    @Test
    fun aBlankPlaceKeepsThePressFromTheView() {
        var under = 0
        val blank = PanelSpec("a", "Panel a", scrolls = false) { Box(Modifier.size(10.dp, 200.dp)) }
        shown({
            Box(Modifier.fillMaxSize().clickable { under++ })
            PanelArea(places(), listOf(blank))
        }) {
            onNodeWithTag("room").performMouseInput { click(Offset(150f, 150f)) }
            assertEquals(0, under)
            onNodeWithTag("room").performMouseInput { click(Offset(600f, 150f)) }
            assertEquals(1, under)
        }
    }

    @Test
    fun aToolsMenuOpensOnARightPressAndStays() {
        var set = 0
        val tool = Tool("Mask", DittoIcons.Close, { listOf(MenuItem("Invert") { set++ }) }) {}
        shown({ ToolButton(tool, Modifier.testTag("tool")) }) {
            onNodeWithTag("tool").performMouseInput { rightClick() }
            onNodeWithText("Invert").performClick()
            assertEquals(1, set)
            onNodeWithText("Invert").assertDoesNotExist()
        }
    }

    @Test
    fun aSettingInAMenuIsSetWithoutClosingIt() {
        var radius by mutableStateOf(24.0)
        var curve by mutableStateOf("Smooth")
        var ran = 0
        val menu = {
            listOf(
                MenuItem("Remove") { ran++ },
                MenuSetting("Radius") { NumberField(radius, { radius = it }, "Radius", Modifier.testTag("radius")) },
                MenuSetting("Falloff") { SelectField(listOf("Smooth", "Sharp").map { Option(it, it) }, curve, { curve = it }, "Falloff") },
            )
        }
        shown({ ToolButton(Tool("Move", DittoIcons.Close, menu) {}, Modifier.testTag("tool")) }) {
            onNodeWithTag("tool").performMouseInput { rightClick() }
            onNodeWithContentDescription("Falloff").performClick()
            onNodeWithText("Sharp").performClick()
            assertEquals("Sharp", curve)
            onNodeWithText("Remove").assertIsDisplayed()
            onNodeWithTag("radius").performClick()
            // The keys are the field's while it is typed in, not the menu's: R would light Remove, and Enter run it.
            onNode(isFocused()).performTextReplacement("40")
            onNode(isFocused()).performKeyInput {
                pressKey(Key.R)
                pressKey(Key.Enter)
            }
            assertEquals(40.0, radius)
            assertEquals(0, ran)
            onNodeWithText("Remove").assertIsDisplayed()
            onNodeWithText("Remove").performClick()
            assertEquals(1, ran)
            onNodeWithText("Radius").assertDoesNotExist()
        }
    }

    @Test
    fun aProgramsOwnPartOfASubmenuIsUsedWithoutClosingIt() {
        var snow by mutableStateOf(0.2)
        var on by mutableStateOf(false)
        val part = MenuPart {
            Column {
                CheckRow("Snowfall", on, { on = it })
                if (on) NumberField(snow, { snow = it }, "Snow", Modifier.testTag("snow"))
            }
        }
        shown({ ToolButton(Tool("View", DittoIcons.Close, { listOf(MenuItem("Season", submenu = { listOf(part) }), MenuItem("Stats")) }) {}, Modifier.testTag("tool")) }) {
            onNodeWithTag("tool").performMouseInput { rightClick() }
            onNodeWithText("Season").performClick()
            onNodeWithText("Snowfall").performClick()
            assertTrue(on)
            onNodeWithTag("snow").performClick()
            onNode(isFocused() and hasSetTextAction()).performTextReplacement("0.5")
            onNode(isFocused() and hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals(0.5, snow)
            onNodeWithText("Snowfall").assertIsDisplayed()
        }
    }

    @Test
    fun aNarrowViewBarPutsItsLastGroupsIntoOneMenu() {
        var wide by mutableStateOf(400.dp)
        val said = mutableListOf<String>()
        fun group(vararg names: String) = ViewBarGroup({ names.map { MenuItem(it) { said += it } } }) { names.forEach { IconButton(DittoIcons.Edit, it, { said += it }) } }
        shown({ Box(Modifier.width(wide)) { ViewBar(listOf(group("Move", "Turn"), group("Snap"), group("Brush"))) { IconButton(DittoIcons.Search, "Help", {}) } } }) {
            onNodeWithContentDescription("Brush").performClick()
            onNodeWithContentDescription("More").assertDoesNotExist()
            wide = 176.dp
            waitForIdle()
            onNodeWithContentDescription("Brush").assertDoesNotExist()
            onNodeWithContentDescription("Move").assertIsDisplayed()
            onNodeWithContentDescription("Help").assertIsDisplayed()
            onNodeWithContentDescription("More").performClick()
            onNodeWithText("Brush").performClick()
            assertEquals(listOf("Brush", "Brush"), said)
        }
    }

    @Test
    fun aSnapFieldTurnsItsMagnetAndPicksItsStep() {
        var on by mutableStateOf(false)
        var step by mutableStateOf("1 m")
        shown({ SnapField(DittoIcons.Link, DittoIcons.Edit, step, on, { on = it }, "Step", "Snap") { listOf("1 m", "2 m").map { MenuItem(it, checked = it == step) { step = it } } } }) {
            onNodeWithContentDescription("Snap").performClick()
            onNodeWithContentDescription("Step: 1 m").performClick()
            onNodeWithText("2 m").performClick()
            assertEquals(true to "2 m", on to step)
            onNodeWithText("1 m").assertDoesNotExist()
        }
    }

    @Test
    fun whatIsSavedComesBackAndUnknownPanelsAreLeftOut() {
        val places = places()
        places.land(listOf("a"), Landing.Onto("c"))
        places.land(listOf("b"), Landing.Free(androidx.compose.ui.unit.DpOffset(40.dp, 50.dp)))
        assertEquals(places.slots, places(places.saved).slots)
        val fewer = PanelPlaces(listOf("a"), listOf("d"), places.saved)
        assertEquals(listOf("a", "d"), fewer.slots.flatMap { it.keys }.sorted())
        assertEquals(places().slots, places("nonsense\nwidth|Left\n|||").slots)
    }

    private fun tool(name: String, family: List<Tool> = emptyList(), onPick: () -> Unit = {}) = Tool(name, DittoIcons.Edit, family = family, onPick = onPick)

    @Test
    fun aBarDraggedByItsGripDocksAtTheNearestEdge() {
        val place = BarPlace()
        shown({ ActionBar(listOf(listOf(tool("One"), tool("Two"))), place) }) {
            val one = onNodeWithContentDescription("One").getBoundsInRoot()
            val grip = Offset(one.left.value - 16, (one.top.value + one.bottom.value) / 2)
            drag(grip, Offset(300f, 400f), Offset(20f, 350f))
            assertEquals(BarPlace.At.Left, place.at)
            val two = onNodeWithContentDescription("Two").getBoundsInRoot()
            assertTrue(two.top > onNodeWithContentDescription("One").getBoundsInRoot().bottom - 1.dp, "it stands upright")
            assertEquals(BarPlace.At.Left, BarPlace(place.saved).at)
        }
    }

    @Test
    fun aLongBarDraggedStraightUpLandsAtTheTopsMiddle() {
        val place = BarPlace()
        shown({ ActionBar(listOf((1..12).map { tool("Tool $it") }), place) }) {
            val first = onNodeWithContentDescription("Tool 1").getBoundsInRoot()
            val grip = Offset(first.left.value - 16, (first.top.value + first.bottom.value) / 2)
            drag(grip, Offset(grip.x, 300f), Offset(grip.x, 30f))
            assertEquals(BarPlace.At.Top, place.at)
        }
    }

    @Test
    fun aStripIsAnUprightBarWithoutAGrip() {
        val groups = listOf(listOf(tool("One")), listOf(tool("Two"), tool("Three")))
        shown({
            Row {
                ToolStrip(groups, Modifier.testTag("strip"))
                Box(Modifier.size(80.dp, 300.dp)) { ActionBar(listOf(listOf(tool("Beside"))), remember { BarPlace("Left") }) }
            }
        }) {
            val one = onNodeWithContentDescription("One").getBoundsInRoot()
            val beside = onNodeWithContentDescription("Beside").getBoundsInRoot()
            assertEquals(beside.right - beside.left, one.right - one.left, "its buttons are an action bar's")
            assertEquals(36.dp, one.bottom - one.top)
            assertEquals(46.dp, onNodeWithTag("strip").getBoundsInRoot().let { it.right - it.left })
            assertEquals(one.left, onNodeWithContentDescription("Three").getBoundsInRoot().left, "in one column")
            assertEquals(6.dp, one.top - onNodeWithTag("strip").getBoundsInRoot().top, "with no grip above the first")
        }
    }

    @Test
    fun aStripTooHighPutsItsLastToolsUnderMoreOneByOne() {
        val groups = listOf(listOf(tool("One")), listOf(tool("Two"), tool("Three"), tool("Four")))
        val high = 6 * 2 + 36 * 4 + 9 + 2 * 4
        var height by mutableStateOf(high)
        shown({ Box(Modifier.size(200.dp, height.dp)) { ToolStrip(groups, Modifier.testTag("strip")) } }) {
            assertEquals(high.dp, onNodeWithTag("strip").getBoundsInRoot().let { it.bottom - it.top }, "it has just the room it needs")
            onNodeWithContentDescription("Four").assertIsDisplayed()
            height = high - 1
            waitForIdle()
            onNodeWithContentDescription("Two").assertIsDisplayed()
            onNodeWithContentDescription("Four").assertDoesNotExist()
            assertTrue(onNodeWithTag("strip").getBoundsInRoot().let { it.bottom - it.top } < high.dp)
            onNodeWithContentDescription("More").performClick()
            onNodeWithText("Four").assertIsDisplayed()
        }
    }

    @Test
    fun aBarTooLongPutsItsLastGroupsUnderMore() {
        shown({ Box(Modifier.size(200.dp, 300.dp)) { ActionBar(listOf(listOf(tool("One"), tool("Two")), listOf(tool("Three"), tool("Four"))), BarPlace()) } }) {
            onNodeWithContentDescription("Three").assertDoesNotExist()
            onNodeWithContentDescription("More").performClick()
            onNodeWithText("Three").assertIsDisplayed()
        }
    }

    @Test
    fun aPersonArrangesTheToolsOfAStockByDragging() {
        val bar = mutableStateListOf("One", "Two", "Three")
        val all = listOf("One", "Two", "Three", "Four", "Five")
        val picked = mutableListOf<String>()
        shown({
            val stock = ToolStock("More tools", all.filter { it !in bar }.map { tool(it) { picked += it } }, "Drop here", "All are on the bar", menu = { listOf(MenuItem("Reset")) }) { tool, before ->
                bar -= tool.name
                if (before != null) bar.add(before, tool.name)
            }
            ActionBar(listOf(bar.map { tool(it) { picked += it } }, listOf(tool("Other"))), BarPlace("Top|0|0"), stock)
        }) {
            fun middle(name: String) = onNodeWithContentDescription(name).getBoundsInRoot().let { Offset((it.left.value + it.right.value) / 2, (it.top.value + it.bottom.value) / 2) }
            drag(middle("One"), middle("Two"), middle("Two") + Offset(6f, 0f))
            assertEquals(listOf("Two", "One", "Three"), bar.toList())
            drag(middle("Two"), middle("One"), middle("More tools"))
            assertEquals(listOf("One", "Three"), bar.toList(), "let go on More, it leaves the bar")
            assertEquals(emptyList(), picked, "a tool that was carried was not pressed")
            onNodeWithContentDescription("One").performClick()
            onNodeWithContentDescription("More tools").performClick()
            onNodeWithText("Reset").assertIsDisplayed()
            val four = onNodeWithText("Four").getBoundsInRoot()
            drag(Offset(four.left.value + 8, (four.top.value + four.bottom.value) / 2), middle("Three"), middle("Three") - Offset(6f, 0f))
            assertEquals(listOf("One", "Four", "Three"), bar.toList(), "dragged out of More, it stands where it is let go")
            onNodeWithText("Reset").assertDoesNotExist()
            assertEquals(listOf("One"), picked)
        }
    }

    @Test
    fun aHeldToolOpensItsFamilyAndSlidingPicksFromIt() {
        val picked = mutableListOf<String>()
        val family = listOf(tool("Fillet") { picked += "Fillet" }, tool("Chamfer") { picked += "Chamfer" }, tool("Draft") { picked += "Draft" })
        shown({ Box(Modifier.size(600.dp), Alignment.TopStart) { ToolButton(tool("Fillet", family) { picked += "button" }, side = Side.Below) } }) {
            val button = onNodeWithContentDescription("Fillet")
            button.performClick()
            assertEquals(listOf("button"), picked)
            button.performMouseInput {
                moveTo(Offset(12f, 12f))
                press()
            }
            mainClock.advanceTimeBy(400)
            waitForIdle()
            val row = onNodeWithText("Chamfer").getBoundsInRoot()
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(30f, (row.top.value + row.bottom.value) / 2))
                release()
            }
            waitForIdle()
            assertEquals(listOf("button", "Chamfer"), picked)
            onNodeWithText("Chamfer").assertDoesNotExist()
        }
    }

    @Test
    fun aRightPressOpensTheFamilyAndPicksNothing() {
        var picked = 0
        shown({ Box { ToolButton(tool("Fillet", listOf(tool("Fillet"), tool("Chamfer"))) { picked++ }, side = Side.Below) } }) {
            onNodeWithContentDescription("Fillet").performMouseInput { rightClick() }
            waitForIdle()
            onNodeWithText("Chamfer").assertIsDisplayed()
            assertEquals(0, picked)
        }
    }

    @Test
    fun aQuestionIsAnsweredByEnterAndEscape() {
        val said = mutableListOf<String>()
        var open by mutableStateOf(0)
        shown({ Column { androidx.compose.runtime.key(open) { Prompt("Create link?", listOf(Answer("No") { said += "No" }, Answer("Yes") { said += "Yes" })) } } }) {
            onNodeWithTag("room").performKeyInput { pressKey(Key.Enter) }
            open++
            waitForIdle()
            onNodeWithTag("room").performKeyInput { pressKey(Key.Escape) }
            assertEquals(listOf("Yes", "No"), said)
        }
    }

    @Test
    fun aOneOffPanelAppliesByEnterAndCancelsByEscape() {
        val said = mutableListOf<String>()
        shown({ OneOffPanel("Bevel", { said += "apply" }, { said += "cancel" }) { Field("x", {}, "Name") } }) {
            onNodeWithText("x").performClick()
            onNodeWithText("x").performKeyInput { pressKey(Key.Enter) }
            onNodeWithText("Cancel").performClick()
            assertEquals("cancel", said.last())
        }
    }
}
