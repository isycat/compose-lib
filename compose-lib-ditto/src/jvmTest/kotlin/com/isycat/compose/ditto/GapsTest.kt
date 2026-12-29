package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What dittoCAD missed in the parts, and what they did wrong there. */
@OptIn(ExperimentalTestApi::class)
class GapsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(600.dp, 500.dp).testTag("room")) { Column { content() } } } }
        test()
    }

    private fun ComposeUiTest.box() = onNode(hasSetTextAction() or hasContentDescription("Width"))

    private fun ComposeUiTest.dragged(steps: Int) {
        box().performMouseInput {
            moveTo(center)
            press()
            repeat(abs(steps)) { moveBy(Offset(if (steps < 0) -4f else 4f, 0f)) }
            release()
        }
        waitForIdle()
    }

    /** What a sum is kept as once it was dragged by [steps], and whether what the field gave is what that comes to. */
    private fun sumDragged(from: String, steps: Int, limits: Limits? = null): String {
        fun worked(sum: String) = (Sums().work(sum, null) as Worked.Value).value
        var value by mutableStateOf(worked(from))
        var sum by mutableStateOf<String?>(from)
        val live = mutableListOf<Double>()
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(200.dp), onLive = { live += it }, limits = limits, sum = sum, onSum = { sum = it }) }) {
            dragged(steps)
            assertEquals(worked(sum!!), value, 1e-9)
            if (live.isNotEmpty()) assertEquals(value, live.last(), 1e-9)
        }
        return sum!!
    }

    @Test
    fun aSumDraggedComesToWhatTheFieldGives() {
        val times = sumDragged("20 * 3", 10)
        assertTrue(times.startsWith("20 * ") && times.removePrefix("20 * ").toDouble() > 3, times)
        val less = sumDragged("20 - 3", 10)
        assertTrue(less.removePrefix("20 - ").toDouble() > 3, less)
        assertTrue(sumDragged("20 + 3", 10).removePrefix("20 + ").toDouble() > 3)
    }

    @Test
    fun aSumDraggedStopsAtTheLastNumberItsLimitsAllow() {
        assertEquals("20 * 5", sumDragged("20 * 3", 40, Limits(0.0, 110.0, fills = false)))
        assertEquals("20 * 0", sumDragged("20 * 3", -40, Limits(0.0, 110.0, fills = false)))
    }

    @Test
    fun aSumStepsByItsLastNumber() {
        var value by mutableStateOf(60.0)
        var sum by mutableStateOf<String?>("20 * 3")
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(200.dp), sum = sum, onSum = { sum = it }) }) {
            box().performClick()
            box().performKeyInput { pressKey(Key.DirectionUp) }
            waitForIdle()
            assertEquals("20 * 4" to 80.0, sum to value)
        }
    }

    @Test
    fun aPressOnMixedTypesANumberForAll() {
        var value by mutableStateOf<Double?>(null)
        shown({ NumberField(value, { value = it }, "Width", Modifier.width(200.dp)) }) {
            onNodeWithContentDescription("Width").performMouseInput {
                moveTo(center)
                press()
                release()
            }
            waitForIdle()
            onNode(hasSetTextAction()).performTextReplacement("12")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(12.0, value)
        }
    }

    @Test
    fun pastASoftRangeTheLineIsYellow() {
        fun yellow(value: Double): Boolean {
            var found = false
            shown({ NumberField(value, {}, "Width", Modifier.width(200.dp), limits = Limits(0.0, 100.0, soft = true)) }) {
                val pixels = box().captureToImage().toPixelMap()
                val at = pixels[pixels.width / 2, pixels.height - 3]
                val warning = DarkColors.warning
                found = abs(at.red - warning.red) < 0.05f && abs(at.blue - warning.blue) < 0.05f
            }
            return found
        }
        assertTrue(yellow(140.0))
        assertFalse(yellow(80.0))
    }

    @Test
    fun mixedIsToldToScreenReaders() = shown({
        Switch(null, {}, "Snap")
        Checkbox(null, {}, "Lids")
        CheckRow("Rims", null, {})
        SwitchRow("Turn with path", null, {})
        Switch(true, {}, "On")
    }) {
        fun state(name: String) = onNodeWithContentDescription(name).fetchSemanticsNode().config[SemanticsProperties.ToggleableState]
        assertEquals(ToggleableState.Indeterminate, state("Snap"))
        assertEquals(ToggleableState.Indeterminate, state("Lids"))
        assertEquals(ToggleableState.Indeterminate, onNodeWithText("Rims").fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        assertEquals(ToggleableState.Indeterminate, onNodeWithText("Turn with path").fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        assertEquals(ToggleableState.On, state("On"))
    }

    @Test
    fun aPressOnAMixedSwitchTurnsAllOn() {
        val said = mutableListOf<Boolean>()
        shown({ Switch(null, { said += it }, "Snap") }) {
            onNodeWithContentDescription("Snap").performClick()
            assertEquals(listOf(true), said)
        }
    }

    @Test
    fun escapeGivesTheAnswerThatIsItsOwn() {
        val said = mutableListOf<String>()
        shown({ Prompt("Create link?", listOf(Answer("Never") { said += "Never" }, Answer("No", escapes = true) { said += "No" }, Answer("Yes") { said += "Yes" })) }) {
            onNodeWithTag("room").performKeyInput { pressKey(Key.Escape) }
            assertEquals(listOf("No"), said)
        }
    }

    @Test
    fun aLinkInAPromptGoesToItsThingAndAnswersNothing() {
        val said = mutableListOf<String>()
        val about = buildAnnotatedString { withLink(LinkAnnotation.Clickable("fillet") { said += "fillet" }) { append("Fillet 2, Chamfer 1") } }
        shown({ Prompt("2 elements build on Bore", listOf(Answer("Cancel") { said += "Cancel" }, Answer("Delete all 3", deletes = true) { said += "Delete" }), about) }) {
            onNodeWithText("Fillet 2, Chamfer 1").performMouseInput {
                moveTo(center)
                press()
                release()
            }
            waitForIdle()
            assertEquals(listOf("fillet"), said)
        }
    }

    @Test
    fun aLinkInAboutGoesToItsPageAndLeavesItOpen() {
        val said = mutableListOf<String>()
        shown({ About("Notes", "Keeps notes", "1.2", rememberVectorPainter(DittoIcons.Home), { said += "close" }, links = listOf("Third-party licences" to { said += "licences" })) }) {
            onNodeWithText("Third-party licences").performMouseInput {
                moveTo(center)
                press()
                release()
            }
            waitForIdle()
            assertEquals(listOf("licences"), said)
        }
    }

    @Test
    fun aOneOffPanelLeavesTheKeyboardWhereItWasIfAsked() {
        val view = FocusRequester()
        var has by mutableStateOf(false)
        var open by mutableStateOf(0)
        shown({
            Box(Modifier.size(10.dp).focusRequester(view).onFocusChanged { has = it.isFocused }.focusTarget())
            if (open > 0) OneOffPanel("Extrude", {}, {}, takesKeys = open == 2) {}
        }) {
            runOnIdle { view.requestFocus() }
            open = 1
            waitForIdle()
            assertTrue(has)
            open = 0
            waitForIdle()
            open = 2
            waitForIdle()
            assertFalse(has)
        }
    }

    @Test
    fun aRowOfATreeHasItsPencilAndItsNote() {
        val said = mutableListOf<String>()
        val items = listOf(TreeItem("a", "Shaft", onEdit = { said += "edit" }, note = "Linked to Bore"), TreeItem("b", "Edge B", note = "Its own size", wrong = "Too large"))
        shown({ Tree(items, emptySet(), { said += "chosen" }) }) {
            onNodeWithText("Linked to Bore").assertExists()
            onNodeWithText("Its own size").assertDoesNotExist()
            onNodeWithText("Too large").assertExists()
            onNodeWithContentDescription("Edit Shaft").performMouseInput {
                moveTo(center)
                press()
                release()
            }
            waitForIdle()
            assertEquals(listOf("edit"), said)
        }
    }

    @Test
    fun anActionSaysWhyItCannotBeDone() = shown({
        ActionRow(listOf(Action("Mirror", DittoIcons.Edit, enabled = false, tip = "Pick a plane first", modifier = Modifier.testTag("mirror")) {}))
    }) {
        onNodeWithText("Mirror").assertIsNotEnabled()
        onNodeWithTag("mirror").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(2000)
        waitForIdle()
        onNodeWithText("Pick a plane first").assertExists()
    }

    @Test
    fun aColourDraggedStartsAndEndsOnce() {
        val said = mutableListOf<String>()
        var color by mutableStateOf(Color.Red)
        shown({ ColourPicker(color, { color = it; said += "live" }, swatches = listOf(Color.Blue), onStart = { said += "start" }, onEnd = { said += "end" }) }) {
            onNodeWithContentDescription("Hue").performMouseInput {
                moveTo(center)
                press()
                repeat(3) { moveBy(Offset(9f, 0f)) }
                release()
            }
            waitForIdle()
            assertEquals("start", said.first())
            assertEquals("end", said.last())
            assertEquals(1, said.count { it == "start" })
            assertEquals(1, said.count { it == "end" })
            assertTrue(said.size >= 5, "$said")
            said.clear()
            onNodeWithContentDescription("Hue").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
            onNodeWithContentDescription("Hue").performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
            assertEquals(listOf("start", "live", "end"), said)
        }
    }

    @Test
    fun headsUpHasItsNoteUnderIt() = shown({ HeadsUp("+12 mm", icon = DittoIcons.Lock, note = "large steps") }) {
        val change = onNodeWithText("+12 mm").fetchSemanticsNode().boundsInRoot
        val note = onNodeWithText("large steps").fetchSemanticsNode().boundsInRoot
        assertTrue(note.top >= change.bottom)
        assertEquals(change.center.x, note.center.x, 1.5f)
    }
}
