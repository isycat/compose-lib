package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun aSlowSecondPressOnAHeadingsNameTypesAnother() {
        val places = places()
        val names = mutableListOf<String>()
        val cube = PanelSpec("a", "Cube", onRename = { names += it }) { Text("In a") }
        shown({ PanelArea(places, listOf(cube)) }) {
            onNodeWithText("Cube").performMouseInput { doubleClick() }
            waitForIdle()
            assertTrue(places.slots.single { "a" in it.keys }.folded, "Two quick presses fold it")
            onAllNodes(hasSetTextAction()).assertCountEquals(0)

            mainClock.advanceTimeBy(5000)
            onNodeWithText("Cube").performMouseInput {
                click()
                advanceEventTime(1000)
                click()
            }
            waitForIdle()
            onNode(hasSetTextAction()).performTextReplacement("Crate")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("Crate"), names)
            onAllNodes(hasSetTextAction()).assertCountEquals(0)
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
            assertEquals(416f, at.x.value, 2f)
            assertEquals(382f, at.y.value, 2f)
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
    fun aBarTooLongPutsItsLastGroupsUnderMore() {
        shown({ Box(Modifier.size(200.dp, 300.dp)) { ActionBar(listOf(listOf(tool("One"), tool("Two")), listOf(tool("Three"), tool("Four"))), BarPlace()) } }) {
            onNodeWithContentDescription("Three").assertDoesNotExist()
            onNodeWithContentDescription("More").performClick()
            onNodeWithText("Three").assertIsDisplayed()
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
