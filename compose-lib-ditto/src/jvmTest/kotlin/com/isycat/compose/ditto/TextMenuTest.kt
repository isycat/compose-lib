@file:Suppress("DEPRECATION")

package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The menu a right press opens on a text that is typed in. */
@OptIn(ExperimentalTestApi::class)
class TextMenuTest {
    private var held: String? = null
    private val clipboard = object : ClipboardManager {
        override fun getText() = held?.let(::AnnotatedString)
        override fun setText(annotatedString: AnnotatedString) { held = annotatedString.text }
        override fun hasText() = held != null
    }

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                CompositionLocalProvider(LocalClipboardManager provides clipboard) { Column(Modifier.padding(20.dp).width(300.dp)) { content() } }
            }
        }
        test()
    }

    private fun ComposeUiTest.text() = onNode(hasSetTextAction())
    private fun ComposeUiTest.typed() = text().fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private fun ComposeUiTest.selected() = text().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
    private fun ComposeUiTest.shows(entry: String) = onAllNodesWithText(entry).fetchSemanticsNodes().size
    private fun ComposeUiTest.choose(entry: String) {
        onNodeWithText(entry).performClick()
        waitForIdle()
    }

    @Test
    fun aRightPressEntersTheFieldAndOpensOneMenu() {
        var name by mutableStateOf("Alpha beta")
        shown({ Field(name, { name = it }, "Name") }) {
            held = "gamma "
            text().performMouseInput { rightClick(Offset(1f, centerY)) }
            text().assertIsFocused()
            for (entry in listOf("Cut", "Copy", "Paste", "Select all")) assertEquals(1, shows(entry), entry)
            assertEquals(TextRange(0), selected())
            choose("Paste")
            assertEquals("gamma Alpha beta", typed())
            assertEquals("Alpha beta", name)
            assertEquals(0, shows("Paste"))
            text().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals("gamma Alpha beta", name)
        }
    }

    @Test
    fun whatIsSelectedStaysSoUnderThePressAndIsCut() = shown({ Field("Alpha beta", {}, "Name") }) {
        text().performClick()
        text().performTextInputSelection(TextRange(0, 5))
        text().performMouseInput { rightClick(Offset(8f, centerY)) }
        assertEquals(TextRange(0, 5), selected())
        choose("Cut")
        assertEquals("Alpha", held)
        assertEquals(" beta", typed())
        text().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertEquals("Alpha beta", typed())
        text().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Y) } }
        assertEquals(" beta", typed())
        text().performMouseInput { rightClick(Offset(8f, centerY)) }
        choose("Select all")
        assertEquals(TextRange(0, 5), selected())
        // Elsewhere the caret goes to the press.
        text().performTextInputSelection(TextRange(0, 1))
        text().performMouseInput { rightClick(Offset(200f, centerY)) }
        assertEquals(TextRange(5), selected())
    }

    @Test
    fun whatWasTypedIsNotKeptByTheMenu() {
        var kept = 0
        shown({ Field("a", { kept++ }, "Name") }) {
            text().performClick()
            text().performTextInput("bc")
            text().performMouseInput { rightClick() }
            waitForIdle()
            assertEquals(0, kept)
            // Nothing is selected, and nothing was copied.
            choose("Copy")
            choose("Paste")
            assertEquals(null, held)
            assertEquals(3, typed().length)
        }
    }

    @Test
    fun aNumberAtRestIsEnteredWithAllOfItSelected() {
        var number by mutableStateOf(12.5)
        shown({ NumberField(number, { number = it }, "Width", Modifier.testTag("number")) }) {
            onNodeWithTag("number").performMouseInput { rightClick(Offset(2f, 3f)) }
            waitForIdle()
            assertEquals(1, shows("Copy"))
            choose("Copy")
            assertEquals("12.5", held)
            held = "40"
            text().performMouseInput { rightClick() }
            choose("Paste")
            text().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(40.0, number)
        }
    }

    @Test
    fun theFrameRoundTheTextIsTheFieldToo() = shown({ Field("Alpha", {}, "Name", Modifier.testTag("field")) }) {
        onNodeWithTag("field").performMouseInput { rightClick(Offset(width - 3f, 3f)) }
        assertEquals(1, shows("Paste"))
        assertEquals(TextRange(5), selected())
    }

    @Test
    fun hiddenTextIsNotCopied() = shown({ Field("secret", {}, "Name", secret = true) }) {
        text().performClick()
        text().performTextInputSelection(TextRange(0, 6))
        text().performMouseInput { rightClick(Offset(4f, centerY)) }
        choose("Copy")
        choose("Cut")
        assertEquals(null, held)
        assertEquals(6, typed().length)
    }

    @Test
    fun aNameTypedInPlaceGoesOnBeingTyped() {
        var ended = false
        shown({ InlineEditor("Box", {}, { ended = true }) }) {
            waitForIdle()
            text().performMouseInput { rightClick() }
            choose("Copy")
            assertEquals("Box", held)
            assertTrue(!ended)
        }
    }

    @Test
    fun aFieldAndItsRowAddTheirOwn() {
        var back = false
        shown({
            PropertyRow("File", changed = "none", onBack = { back = true }) { PathField("/a/b.png", {}, {}, "File", Modifier.weight(1f), menu = { listOf(MenuItem("Show in files")) }) }
            PathField("/a/c.png", {}, {}, "Off", Modifier.testTag("off"), enabled = false, menu = { listOf(MenuItem("Show it")) })
        }) {
            onNodeWithContentDescription("File").performMouseInput { rightClick() }
            for (entry in listOf("Cut", "Show in files", "Back to the default")) assertEquals(1, shows(entry), entry)
            choose("Back to the default")
            assertTrue(back)
            onNodeWithTag("off").performMouseInput { rightClick() }
            assertEquals(listOf(0, 1), listOf(shows("Cut"), shows("Show it")))
        }
    }

    @Test
    fun severalLinesAndTheQuickSearchHaveIt() {
        shown({ TextArea("one\ntwo", {}, "Note") }) {
            text().performMouseInput { rightClick(Offset(2f, 30f)) }
            assertEquals(TextRange(4), selected())
            choose("Select all")
            assertEquals(TextRange(0, 7), selected())
        }
        shown({ QuickSearch(emptyList(), {}) }) {
            held = "box"
            text().performMouseInput { rightClick() }
            choose("Paste")
            assertEquals("box", typed())
        }
    }

    @Test
    fun aFingerThatRestsOpensIt() = shown({ Field("Alpha beta", {}, "Name") }) {
        text().performTouchInput { longClick(Offset(8f, centerY), 700) }
        waitForIdle()
        assertEquals(1, shows("Paste"))
        choose("Copy")
        assertEquals("Alpha", held)
    }

    @Test
    fun aTapOpensNothing() = shown({ Field("Alpha", {}, "Name") }) {
        text().performTouchInput { click() }
        assertEquals(0, shows("Paste"))
    }
}
