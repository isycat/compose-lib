package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What is off says why, under the pointer; what is on doesn't. And the small marks beside a name. */
@OptIn(ExperimentalTestApi::class)
class ReasonsTest {
    private val why = "Pick an edge first"

    /** Each part by its name, and what its button says or is called. */
    private val parts: Map<String, Pair<String, @Composable (Boolean) -> Unit>> = mapOf(
        "OneOffPanel" to ("Apply" to { on -> OneOffPanel("Fillet", {}, {}, enabled = on, why = why) {} }),
        "Dialog" to ("Sort" to { on -> Dialog("Sort it?", "Sort", {}, {}, enabled = on, why = why) }),
        "AnswerRow" to ("Go" to { on -> AnswerRow("Go", {}, enabled = on, why = why) }),
        "StartForm" to ("Make" to { on -> StartForm("New", "Make", {}, {}, ready = on, why = why) {} }),
        "SplitButton" to ("Export" to { on -> SplitButton("Export", {}, enabled = on, why = why) { emptyList() } }),
        "IconButton" to ("Mirror" to { on -> IconButton(DittoIcons.Edit, "Mirror", {}, enabled = on, why = why) }),
        "CountButton" to ("2 play" to { on -> CountButton(DittoIcons.Edit, 2, "2 play", enabled = on, why = why) { emptyList() } }),
        "AxisActions" to ("Flip X" to { on -> AxisActions("Flip", DittoIcons.Edit, {}, enabled = on, why = why) }),
        "Switch" to ("Snap" to { on -> Switch(false, {}, "Snap", enabled = on, why = why) }),
        "Checkbox" to ("Mark" to { on -> Checkbox(false, {}, "Mark", enabled = on, why = why) }),
        "CheckRow" to ("Layer" to { on -> CheckRow("Layer", false, {}, enabled = on, why = why) }),
        "SwitchRow" to ("Loop" to { on -> SwitchRow("Loop", false, {}, enabled = on, why = why) }),
        "Chip" to ("Serif" to { on -> Chip("Serif", false, {}, enabled = on, why = why) }),
        "Chip with a color" to ("Red" to { on -> Chip("Red", false, {}, Color.Red, enabled = on, why = why) }),
        // A field has no reason of its own: a tooltip round it says it.
        "NumberField" to ("Width" to { on -> Tooltip(if (on) "" else why) { NumberField(2.0, {}, "Width", Modifier.width(100.dp).testTag("Width"), enabled = on) } }),
    )

    /** A colour that is kept though something is wrong with it, as one that can't be printed. */
    @Test
    fun aColourSaysWhatIsWrongWithIt() = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(500.dp, 400.dp)) { ColourField(Paint.Solid(Color.Green), {}, "Fill", Modifier.width(140.dp), warning = "Can't be printed") } } }
        onNode(hasContentDescription("Can't be printed"), useUnmergedTree = true).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(2000)
        onNodeWithText("Can't be printed").assertExists()
    }

    /** What stands for a number that several things don't share has no unit. */
    @Test
    fun mixedHasNoUnit() = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { NumberField(null, {}, "Width", Modifier.width(140.dp), unit = Measure.Millimetres) } }
        onNodeWithText("Mixed").assertExists()
    }

    @Test
    fun aMenuWritesKeysOneWay() {
        for ((given, reads) in listOf("Ctrl V" to "Ctrl+V", "Ctrl+Shift+S" to "Ctrl+Shift+S", "Ctrl Shift S" to "Ctrl+Shift+S", "Ctrl+K Ctrl+S" to "Ctrl+K Ctrl+S", "⇧⌘S" to "⇧⌘S", "G P" to "G P", "Page Up" to "Page Up", "Ctrl++" to "Ctrl++", "Del" to "Del", "" to "")) {
            assertEquals(reads, keysWritten(given))
        }
    }

    @Test
    fun whatIsOffSaysWhy() {
        for ((part, what) in parts) for (on in listOf(false, true)) runComposeUiTest {
            val (name, draw) = what
            setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(500.dp, 400.dp)) { draw(on) } } }
            waitForIdle()
            val target = if (part == "NumberField") onNodeWithTag("Width") else onAllNodes(hasClickAction() and (hasText(name) or hasContentDescription(name)), useUnmergedTree = false).onFirst()
            target.performMouseInput { moveTo(center); moveBy(Offset(1f, 0f)) }
            mainClock.advanceTimeBy(1500)
            waitForIdle()
            val told = onAllNodesWithText(why, substring = true).fetchSemanticsNodes().size
            assertEquals(if (on) 0 else 1, told, "$part, on: $on")
        }
    }

    @Test
    fun theCountStandsStraightAfterTheName() = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.width(300.dp)) { Section("Articulations", count = 3, summary = "none") {} } } }
        val name = onNodeWithText("Articulations", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val count = onNodeWithText("3", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(count.left - name.right in 0f..16f, "$name $count")
    }

    @Test
    fun aSwatchOfThePanelsOwnColorHasAnEdge() {
        for (scheme in listOf(Scheme.Light, Scheme.Dark)) for (color in listOf(Color.White, Color.Black)) runComposeUiTest {
            setContent {
                DittoTheme(scheme, touch = false, reduceMotion = true) {
                    Box(Modifier.width(200.dp).testTag("tree")) { Tree(listOf(TreeItem("a", "Copper", color = color)), emptySet(), {}) }
                }
            }
            val picture = onNodeWithTag("tree").captureToImage().toPixelMap()
            // Through the middle of the row, from the left: the edge, then the color.
            val row = (0 until 60).map { picture[it, 16] }
            val inside = row.indexOfFirst { it == color }
            assertTrue(inside > 0, "$scheme $color: $row")
            val edge = row[inside - 1]
            assertTrue(abs(edge.red - color.red) > 0.15f, "$scheme $color: $edge")
        }
    }
}
