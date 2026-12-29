package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A searched list in a popup of its own: it opens on what is chosen, and its foot stays where it is. */
@OptIn(ExperimentalTestApi::class)
class SelectMenuTest {
    private var chosen by mutableStateOf(30)
    private var every by mutableStateOf(false)
    private var open by mutableStateOf(true)

    private fun ComposeUiTest.shown() {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 700.dp)) {
                    if (open) SelectMenu(
                        List(40) { Option(it, "Language $it") }, chosen, { chosen = it }, { open = false }, AtPoint(IntOffset(20, 20)),
                        onKey = { event -> (event.type == KeyEventType.KeyDown && event.isAltPressed && event.key == Key.E).also { if (it) every = !every } },
                    ) { CheckRow("Every .kt file", every, { every = it }) }
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.search() = onNode(hasSetTextAction())

    @Test
    fun itOpensOnWhatIsChosenAndEnterTakesTheLitOne() = runComposeUiTest {
        shown()
        assertTrue(onNodeWithText("Language 30").isDisplayed())
        search().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()
        assertEquals(31, chosen)
        assertFalse(open)
    }

    @Test
    fun theFootStaysUnderTheListAndLeavesTheKeysToTheSearch() = runComposeUiTest {
        shown()
        val at = onNodeWithText("Every .kt file").getUnclippedBoundsInRoot()
        assertTrue(at.top > onNodeWithText("Language 30").getUnclippedBoundsInRoot().bottom)
        onNodeWithText("Every .kt file").performClick()
        waitForIdle()
        assertTrue(every && open, "marking it closes nothing")
        search().performKeyInput { withKeyDown(Key.AltLeft) { pressKey(Key.E) } }
        assertFalse(every)
        search().performTextInput("12")
        waitForIdle()
        assertTrue(onNodeWithText("Every .kt file").isDisplayed())
        search().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(12, chosen)
    }

    /** A whole sentence shows, however narrow the field is that the list hangs from. */
    @Test
    fun anEmptyListSaysWhyInTheProgramsWords() = runComposeUiTest {
        val why = "The preview model has no bones, so there are none to choose"
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 700.dp)) { SelectMenu<Int>(emptyList(), null, {}, {}, AtPoint(IntOffset(20, 20)), empty = why) }
            }
        }
        waitForIdle()
        val said = mutableListOf<TextLayoutResult>()
        onNodeWithText(why).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(said) }
        assertFalse(said.single().hasVisualOverflow)
        assertFalse(said.single().isLineEllipsized(said.single().lineCount - 1))
    }

    /** A bone is found by those it hangs from too, and after the ones whose own name it is. */
    @Test
    fun theSearchFindsWhatLiesWithin() = runComposeUiTest {
        var taken: String? = null
        val bones = listOf("Finger" to "Arm / Hand", "Hand" to "Arm", "Foot" to "Leg").map { (name, within) -> Option(name, name, detail = within).apply { this.within = within } }
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 700.dp)) { SelectMenu(bones, null, { taken = it }, {}, AtPoint(IntOffset(20, 20))) }
            }
        }
        waitForIdle()
        search().performTextInput("hand")
        waitForIdle()
        val hand = onNodeWithText("Hand").fetchSemanticsNode().boundsInRoot
        val finger = onNodeWithText("Finger").fetchSemanticsNode().boundsInRoot
        assertTrue(hand.top < finger.top)
        onNodeWithText("Foot").assertDoesNotExist()
        search().performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Finger", taken)
    }
}
