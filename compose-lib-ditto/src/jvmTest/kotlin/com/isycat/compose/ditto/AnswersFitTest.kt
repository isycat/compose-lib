package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The answers at a panel's foot have their words where all fit, and are icons where not: none is ever cut, and none is an icon alone. */
@OptIn(ExperimentalTestApi::class)
class AnswersFitTest {
    private var wide by mutableStateOf(344.dp)
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(touch = false, reduceMotion = true) { Box(Modifier.width(wide).testTag("room")) { content() } } }
        test()
    }

    @Composable
    private fun Three() = OneOffPanel(
        "Auto trace", { said += "again" }, { said += "undo" }, "Undo", main = "Trace again", others = listOf(Action("Keep anyway", DittoIcons.Check) { said += "keep" }),
        cancelIcon = DittoIcons.Undo, mainIcon = DittoIcons.Refresh,
    ) { Text("Two nets are open") }

    private fun ComposeUiTest.pressable(what: SemanticsMatcher) = onAllNodes(what and hasClickAction()).fetchSemanticsNodes().size

    private val names = listOf("Undo", "Keep anyway", "Trace again")

    @Test
    fun threeAnswersAreAllWordsOrAllIcons() = shown({ Three() }) {
        for (width in listOf(344, 288, 220, 400)) {
            wide = width.dp
            waitForIdle()
            val words = names.sumOf { pressable(hasText(it)) }
            val icons = names.sumOf { pressable(hasContentDescription(it)) }
            assertEquals(if (width >= 344) 3 to 0 else 0 to 3, words to icons, "in $width")
            val places = names.map { onNode((hasText(it) or hasContentDescription(it)) and hasClickAction()).getUnclippedBoundsInRoot() }
            assertTrue(places.zipWithNext().all { (a, b) -> a.right < b.left }, "in their order: $places")
            assertEquals(width - 12f, places.last().right.value, 0.5f, "the main one nearest the edge")
            assertTrue(places.first().left >= 12.dp, "$places")
            assertEquals(12f, (places[2].left - places[1].right).value, 0.5f)
        }
    }

    @Test
    fun iconsAnswerAsTheirWordsDo() = shown({ Three() }) {
        wide = 288.dp
        waitForIdle()
        for (name in names) onNode(hasContentDescription(name) and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(listOf("undo", "keep", "again"), said)
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Escape) }
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("undo", said[3])
    }

    /** Buttons a program puts at the left go along; a box to tick there keeps the answers' words, as in a dialog. */
    @Test
    fun whatStandsAsideGoesAlong() {
        fun row(aside: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = shown({ AnswerRow("Trace again", {}, onCancel = {}, cancel = "Undo", aside = { aside() }) }, test)
        row({ Button("Keep anyway", {}, icon = DittoIcons.Check) }) {
            assertEquals(1, pressable(hasText("Keep anyway")))
            wide = 264.dp
            waitForIdle()
            assertEquals(0, names.sumOf { pressable(hasText(it)) })
            assertEquals(3, names.sumOf { pressable(hasContentDescription(it)) })
            assertEquals(0.dp, onNode(hasContentDescription("Keep anyway") and hasClickAction()).getUnclippedBoundsInRoot().left)
        }
        row({ CheckRow("Never ask about this again", true, {}) }) {
            wide = 264.dp
            waitForIdle()
            assertEquals(2, pressable(hasText("Undo")) + pressable(hasText("Trace again")))
            assertTrue(onNode(hasText("Trace again") and hasClickAction()).getUnclippedBoundsInRoot().right <= 264.dp)
        }
    }

    @Test
    fun whatIsOffSaysWhyAsAnIconToo() = shown({ AnswerRow("Trace again", {}, onCancel = {}, enabled = false, why = "Choose a layer", others = listOf(Action("Keep anyway", DittoIcons.Check) {})) }) {
        wide = 200.dp
        waitForIdle()
        assertEquals(1, onAllNodes(hasContentDescription("Trace again")).fetchSemanticsNodes().size)
        onNodeWithTag("room").assertExists()
    }

    /** Two of one weight, with no main one: their words alone, or their icons alone, and never one cut. */
    @Test
    fun plainAnswersAreWordsAloneOrIconsAlone() {
        val two = listOf("Allow this one" to DittoIcons.Check, "Mark as not connected" to DittoIcons.LinkOff)
        shown({ ActionRow(two.map { (name, icon) -> Action(name, icon) { said += name } }, icons = false) }) {
            for (width in listOf(296, 264, 344)) {
                wide = width.dp
                waitForIdle()
                assertEquals(if (width >= 296) 2 to 0 else 0 to 2, two.sumOf { pressable(hasText(it.first)) } to two.sumOf { pressable(hasContentDescription(it.first)) }, "in $width")
                val places = two.map { (name) -> onNode((hasText(name) or hasContentDescription(name)) and hasClickAction()).getUnclippedBoundsInRoot() }
                assertEquals(0.dp, places[0].left)
                assertEquals(12f, (places[1].left - places[0].right).value, 0.5f)
                assertTrue(places[1].right <= width.dp, "$places")
                onNode((hasText(two[1].first) or hasContentDescription(two[1].first)) and hasClickAction()).performClick()
            }
            assertEquals(List(3) { two[1].first }, said)
        }
    }
}
