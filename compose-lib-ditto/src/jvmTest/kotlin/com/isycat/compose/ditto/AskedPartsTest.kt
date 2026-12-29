package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Rows that say what is wrong and go to things, names refused, popups at their opener, and choices with no room for their names. */
@OptIn(ExperimentalTestApi::class)
class AskedPartsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(500.dp, 500.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    @Test
    fun aNameThatIsTakenGoesOnBeingTyped() {
        var naming by mutableStateOf<String?>("a")
        val said = mutableListOf<String?>()
        shown({
            ItemList(
                listOf(ListItem("a", "width"), ListItem("b", "height")), null, {}, naming = naming, onName = { _, name -> said += name; naming = null },
                check = { _, name -> Refusal("$name is taken").takeIf { name == "height" } },
            )
        }) {
            val field = onNode(hasSetTextAction())
            field.performTextReplacement("height")
            field.performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals("a", naming, "a name refused ends nothing")
            assertEquals(emptyList<String?>(), said)
            field.performTextReplacement("depth")
            field.performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf<String?>("depth"), said)
        }
    }

    @Test
    fun aNameThatIsALinkIsFollowedAndPicksNothing() {
        val said = mutableListOf<String>()
        shown({
            ItemList(
                listOf(ListItem("a", "Sketch 2", before = "Frozen from", wrong = "Not holding: the edge is gone", onFollow = { said += "followed" }, onPoint = { said += "pointed $it" })),
                null, { said += "picked" },
            )
        }) {
            onNodeWithText("Frozen from").assertIsDisplayed()
            onNodeWithText("Not holding: the edge is gone").assertIsDisplayed()
            onNodeWithText("Sketch 2").performMouseInput { moveTo(center) }
            waitForIdle()
            assertEquals(listOf("pointed true"), said)
            onNodeWithText("Sketch 2").performMouseInput { click() }
            waitForIdle()
            assertTrue("followed" in said && "picked" !in said, "$said")
            onNodeWithTag("room").performMouseInput { moveTo(Offset(300f, 400f)) }
            waitForIdle()
            assertEquals("pointed false", said.last())
        }
    }

    @Test
    fun anItemBeingFilledInIsTheListsLastPiece() {
        var adding by mutableStateOf(false)
        shown({
            ItemList(List(2) { ListItem(it, "Item $it") }, null, {}, Modifier.testTag("list"), adding = if (adding) ({ Text("being added") }) else null)
        }) {
            val before = onNodeWithTag("list").getBoundsInRoot()
            adding = true
            waitForIdle()
            assertTrue(onNodeWithText("being added").getBoundsInRoot().top > onNodeWithText("Item 1").getBoundsInRoot().bottom)
            val after = onNodeWithTag("list").getBoundsInRoot()
            assertTrue(after.bottom > before.bottom)
            adding = false
            waitForIdle()
            assertEquals(before, onNodeWithTag("list").getBoundsInRoot())
        }
    }

    @Test
    fun aPopoverStandsAtItsOpenerAndEscapeOrAPressBesideItClosesIt() {
        var open by mutableStateOf(true)
        shown({
            Box(Modifier.offset(40.dp, 60.dp).size(80.dp, 30.dp)) { if (open) Popover({ open = false }, Modifier.width(200.dp).testTag("popover")) { Text("2 problems") } }
        }) {
            val at = onNodeWithTag("popover").getBoundsInRoot()
            assertEquals(40f, at.left.value, 1f)
            assertEquals(94f, at.top.value, 1f)
            onNodeWithTag("popover").performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertFalse(open)
            open = true
            waitForIdle()
            onNodeWithTag("room").performMouseInput { click(Offset(400f, 400f)) }
            waitForIdle()
            assertFalse(open)
        }
    }

    @Test
    fun aFieldInAPopoverHearsEscapeFirst() {
        var open by mutableStateOf(true)
        shown({ if (open) Popover({ open = false }) { Field("steel", {}, "Name") } }) {
            onNode(hasSetTextAction()).performClick()
            onNode(hasSetTextAction()).performTextReplacement("brass")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertTrue(open, "Escape took back what was typed, and no more")
        }
    }

    @Test
    fun choicesOpenedByAKeyStandOverTheirBarAndLeaveItTheKeyboard() {
        val said = mutableListOf<String>()
        shown({
            Box(Modifier.offset(150.dp, 300.dp).size(200.dp, 40.dp)) {
                MenuChoices(listOf(MenuItem("Centre", keys = "C") { said += "centre" }, MenuItem("Two points", keys = "2") { said += "two" }), 0, { said += "closed" }, Modifier.testTag("ways"))
            }
        }) {
            val at = onNodeWithTag("ways").getBoundsInRoot()
            assertEquals(290f, at.bottom.value, 1f)
            assertEquals(250f, (at.left + at.right).value / 2, 1f)
            onNodeWithText("Two points").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("two"), said)
        }
    }

    @Test
    fun choicesBecomeAListWhereTheirNamesDoNotFitAndComeBackWhereTheyDo() {
        var wide by mutableStateOf<Dp>(420.dp)
        var chosen by mutableStateOf(1)
        val names = listOf("Tangent to both", "Through a point", "Normal to a curve")
        shown({
            Column(Modifier.width(wide)) {
                SegmentedChoice(names.mapIndexed { at, name -> Choice(at, name) }, chosen, { chosen = it }, Modifier.testTag("choice"), fill = true)
                ButtonGroup(listOf(Choice(0, "Landscape on its side"), Choice(1, "Upright")), 0, {}, Modifier.testTag("group"))
            }
        }) {
            names.forEach { onNodeWithText(it).assertIsDisplayed() }
            wide = 150.dp
            waitForIdle()
            assertEquals(0, onAllNodesWithText(names[0]).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodesWithText("Upright").fetchSemanticsNodes().size)
            onNodeWithText(names[1]).performMouseInput { click() }
            waitForIdle()
            onNodeWithText(names[2]).performMouseInput { click() }
            waitForIdle()
            assertEquals(2, chosen)
            wide = 420.dp
            waitForIdle()
            names.forEach { onNodeWithText(it).assertIsDisplayed() }
            onNodeWithText("Upright").assertIsDisplayed()
        }
    }

    @Test
    fun aNoticeInANarrowPanelHasItsFixesUnderItsWords() {
        var wide by mutableStateOf(280.dp)
        val fixes = listOf(NoticeAction("Use 8.4 mm", ButtonKind.Main) {}, NoticeAction("Remove the edge", ButtonKind.Plain) {})
        shown({ NoticeBar("The fillet is larger than the edge allows", Modifier.width(wide), Tone.Failed, "The edge is 8.4 mm long", actions = fixes, inPanel = true) }) {
            val why = onNodeWithText("The edge is 8.4 mm long").getBoundsInRoot()
            val fix = onNodeWithText("Use 8.4 mm").getBoundsInRoot()
            assertTrue(fix.top >= why.bottom)
            assertTrue(onNodeWithText("Remove the edge").getBoundsInRoot().right <= 280.dp)
            wide = 490.dp
            waitForIdle()
            assertTrue(onNodeWithText("Use 8.4 mm").getBoundsInRoot().left > onNodeWithText("The edge is 8.4 mm long").getBoundsInRoot().right)
        }
    }

    @Test
    fun whatStandsBesideAPieceReachesTheNextOnes() {
        shown({
            ItemList((0..2).map { ListItem(it, "Commit $it", about = "Example", beside = { Box(Modifier.width(28.dp).testTag("beside $it")) }) }, null, {}, Modifier.testTag("list"))
        }) {
            val list = onNodeWithTag("list").getUnclippedBoundsInRoot()
            val sides = (0..2).map { onNodeWithTag("beside $it").getUnclippedBoundsInRoot() }
            assertEquals(sides[1].top.value, sides[0].bottom.value, 0.6f, "no gap in a line")
            assertEquals(sides[2].top.value, sides[1].bottom.value, 0.6f)
            assertEquals(list.bottom.value, sides[2].bottom.value, 0.6f, "the last ends with its piece")
            assertEquals(28f, onNodeWithText("Commit 1").getUnclippedBoundsInRoot().left.value, 0.6f, "the piece starts after it")
        }
    }

    @Test
    fun aValueSaysWhatItWasAndWhatItIs() {
        shown({
            Column {
                ValueChange("Radius", "4 mm", "6 mm")
                ValueChange("Angle", null, "30°")
            }
        }) {
            for (said in listOf("Radius", "4 mm", "6 mm", "30°")) onNodeWithText(said).assertIsDisplayed()
        }
    }
}
