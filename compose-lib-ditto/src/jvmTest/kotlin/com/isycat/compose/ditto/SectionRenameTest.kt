package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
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

/** A section's heading that can be renamed: by F2 or its menu, never by a press, which folds it. */
@OptIn(ExperimentalTestApi::class)
class SectionRenameTest {
    private var name by mutableStateOf("Walk")
    private var open by mutableStateOf(true)
    private val said = mutableListOf<String>()

    private fun shown(menu: (() -> List<MenuEntry>)? = null, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(reduceMotion = true) {
                Column(Modifier.width(320.dp)) {
                    Section(
                        name, DittoIcons.Tune, open, { open = it }, count = 7, menu = menu, check = { if (it == "Run") Refusal("Taken") else null },
                        onRename = {
                            said += it
                            name = it
                        },
                    ) { Text("Inside") }
                    Box(Modifier.testTag("outside").width(100.dp)) { Text("Outside") }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.fields() = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size

    @Test
    fun f2TypesItsNameAnewWhereItStands() = shown {
        onNodeWithText("Walk").performClick()
        assertEquals(false, open, "a press folds")
        assertEquals(0, fields())
        val before = onNodeWithText("Walk", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val under = onNodeWithTag("outside").getUnclippedBoundsInRoot().top
        onNodeWithText("Walk").performKeyInput { pressKey(Key.F2) }
        waitForIdle()
        val field = onNode(hasSetTextAction())
        field.assertIsFocused()
        assertEquals(before.left.value, field.getUnclippedBoundsInRoot().left.value, 1f, "the text stays where it stood")
        assertEquals(under, onNodeWithTag("outside").getUnclippedBoundsInRoot().top, "nothing moves")
        field.performTextReplacement("Walk on")
        // Space and Enter are the field's: neither folds.
        field.performKeyInput { pressKey(Key.Spacebar); pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Walk on", said.single())
        assertEquals(false, open)
        onNode(hasStateDescription(DittoWords().unfold("Walk on"))).assertIsFocused()
        onNodeWithText("Walk on").performKeyInput { pressKey(Key.F2) }
        waitForIdle()
        onNode(hasSetTextAction()).performTextReplacement("Gone")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(1, said.size, "Escape keeps the old name")
        onNodeWithText("Walk on").assertTextContains("Walk on")
    }

    @Test
    fun itsMenuBeginsThatTooBeforeTheProgramsOwn() {
        shown({ listOf(MenuItem("Duplicate") { said += "copy" }) }) {
            onNodeWithText("Walk").performMouseInput { rightClick() }
            waitForIdle()
            assertEquals(true, onNodeWithText("Rename").getUnclippedBoundsInRoot().top < onNodeWithText("Duplicate").getUnclippedBoundsInRoot().top)
            onNodeWithText("Rename").performClick()
            waitForIdle()
            val field = onNode(hasSetTextAction())
            field.assertIsFocused()
            field.performTextReplacement("Jump")
            // A press elsewhere keeps it, and a press on the heading folds again.
            onNodeWithTag("outside").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("Jump"), said)
            assertEquals(true, open)
            onNodeWithText("Jump").performClick()
            assertEquals(false, open)
        }
    }

    /** A sub-section whose program keeps its fold: pressed, by the keys, renamed and with a menu, as a section is. */
    @Test
    fun aSubSectionDoesTheSame() = runComposeUiTest {
        setContent {
            DittoTheme(reduceMotion = true) {
                Column(Modifier.width(320.dp)) {
                    SubSection(name, DittoIcons.Tune, open, { open = it }, summary = "Five", onRename = { name = it }, menu = { listOf(MenuItem("Duplicate") {}) }) { Text("Inside") }
                    Box(Modifier.testTag("outside").width(100.dp)) { Text("Outside") }
                }
            }
        }
        onNodeWithText("Five", useUnmergedTree = true).assertExists("its summary stays while it is open")
        onNodeWithText("Walk").performClick()
        assertEquals(false, open)
        onNodeWithText("Five", useUnmergedTree = true).assertExists()
        for (key in listOf(Key.Enter, Key.Spacebar)) {
            val before = open
            onNodeWithText("Walk").performKeyInput { pressKey(key) }
            waitForIdle()
            assertEquals(!before, open, "$key")
        }
        val stood = onNodeWithText("Walk", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val under = onNodeWithTag("outside").getUnclippedBoundsInRoot().top
        onNodeWithText("Walk").performKeyInput { pressKey(Key.F2) }
        waitForIdle()
        val field = onNode(hasSetTextAction())
        assertEquals(stood.left.value, field.getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals(under, onNodeWithTag("outside").getUnclippedBoundsInRoot().top, "nothing moves")
        field.performMouseInput { click() }
        assertEquals(false, open, "a press in the name folds nothing")
        field.performTextReplacement("Run")
        field.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Run" to false, name to open)
        onNodeWithText("Run").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Duplicate").assertExists()
        onNodeWithText("Rename").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals("Run", name)
    }

    @Test
    fun aRightPressIsLeftToThePanelWhereNothingIsRenamed() = runComposeUiTest {
        setContent {
            DittoTheme(reduceMotion = true) {
                ContextMenu({ listOf(MenuItem("The panel's") {}) }) { Section("Walk", true, {}) {} }
            }
        }
        onNodeWithText("Walk").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("The panel's").assertExists()
    }
}
