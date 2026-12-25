package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The pad that is timed, its ruler, the field of a program's own picker, and code as it is typed. */
@OptIn(ExperimentalTestApi::class)
class PadAndCodeTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Column { content() } } }
        test()
    }

    @Composable
    private fun Pad(enabled: Boolean = true) = PressPad("Pad", { said += "down $it" }, { said += "up $it" }, enabled = enabled)

    @Test
    fun aPadTellsHowLongItWasHeldAndHowLongAfterTheLast() {
        shown({ Pad() }) {
            onNodeWithText("Pad").performMouseInput {
                moveTo(center)
                press()
                advanceEventTime(290)
                release()
                advanceEventTime(110)
                press()
                advanceEventTime(50)
                // Held wherever the pointer goes.
                moveTo(Offset(-40f, 300f))
                advanceEventTime(50)
                release()
            }
            waitForIdle()
            assertEquals(3, said.filter { "null" !in it }.size, "$said")
            assertEquals(listOf("down null", "up 290", "down 400"), said.take(3))
            assertTrue(said[3].removePrefix("up ").toLong() >= 100, "$said")
        }
    }

    @Test
    fun aKeyHeldOnThePadIsOnePress() {
        shown({ Pad() }) {
            onNodeWithText("Pad").requestFocus()
            onNodeWithText("Pad").performKeyInput {
                keyDown(Key.Spacebar)
                // Past where a key repeats.
                advanceEventTime(900)
                keyUp(Key.Spacebar)
            }
            waitForIdle()
            assertEquals(2, said.size, "$said")
            assertEquals("down null", said[0])
            onNodeWithText("Pad").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(4, said.size, "$said")
        }
    }

    @Test
    fun aPadThatIsOffIsNotPressed() {
        shown({ Pad(enabled = false) }) {
            onNodeWithText("Pad").performMouseInput { moveTo(center); press(); release() }
            waitForIdle()
            assertEquals(emptyList(), said)
        }
    }

    @Test
    fun aPadTurnedOffWhileHeldIsNotReleased() {
        var on by mutableStateOf(true)
        shown({ Pad(on) }) {
            onNodeWithText("Pad").performMouseInput { moveTo(center); press() }
            on = false
            waitForIdle()
            onNodeWithText("Pad").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf("down null"), said)
        }
    }

    @Test
    fun aRulerLightsTheCellAMomentFallsIn() {
        assertEquals(listOf(5, 8), listOf(200, 300).map { cellsBefore(it, 1200) })
        assertEquals(listOf(0, 3, 7), listOf(0, 120, 290).map { cellAt(it, 1200) })
        assertEquals(31, cellAt(9_000_000, 1200))
        assertEquals(32, cellsBefore(5000, 1200))
    }

    @Test
    fun aProgramsOwnPickerIsOpenedByPressAndByKey() {
        shown({ ReferenceField("Oak", { said += "open" }, "Finish", Modifier.width(200.dp)) }) {
            onNodeWithContentDescription("Finish").performClick()
            onNodeWithContentDescription("Finish").requestFocus()
            onNodeWithContentDescription("Finish").performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("open", "open"), said)
        }
    }

    private var code by mutableStateOf("fn a() {\n}")

    @Composable
    private fun Editor(modifier: Modifier = Modifier.width(300.dp).height(120.dp)) = CodeEditor(code, { code = it }, "Code", modifier, syntax = ::rustSyntax)

    @Test
    fun aTabIsFourSpacesAndTheCaretStaysBehindThem() {
        shown({ Editor() }) {
            val box = onNode(hasSetTextAction())
            box.performClick()
            box.performTextInputSelection(TextRange(8))
            box.performKeyInput { pressKey(Key.Enter); pressKey(Key.Tab) }
            box.performTextInput("b();")
            waitForIdle()
            assertEquals("fn a() {\n    b();\n}", code)
            box.performTextInput("\n\tc();")
            waitForIdle()
            assertEquals("fn a() {\n    b();\n    c();\n}", code)
        }
    }

    @Test
    fun escapeLeavesTheCodeAsTyped() {
        shown({ Editor() }) {
            val box = onNode(hasSetTextAction())
            box.performClick()
            box.assertIsFocused()
            box.performTextInputSelection(TextRange(10))
            box.performTextInput("!")
            box.performKeyInput { pressKey(Key.Escape) }
            box.assertIsNotFocused()
            assertEquals("fn a() {\n}!", code)
        }
    }

    @Test
    fun codeSetFromOutsideTakesThePlaceOfWhatIsThere() {
        shown({ Editor() }) {
            onNode(hasSetTextAction()).performClick()
            code = "x"
            waitForIdle()
            onNode(hasSetTextAction()).performTextInput("y")
            assertTrue(code == "xy" || code == "yx", code)
        }
    }

    @Test
    fun codeScrollsInItsRoomAndGrowsWhereItHasNone() {
        code = List(40) { "line $it" }.joinToString("\n")
        shown({ Column(Modifier.height(400.dp).verticalScroll(rememberScrollState())) { Editor(Modifier.width(300.dp)) } }) {
            onNodeWithContentDescription("Code").assertHeightIsAtLeast((40 * 22).dp)
        }
        shown({ Editor() }) {
            val box = onNode(hasSetTextAction())
            box.performClick()
            val top = box.fetchSemanticsNode().positionInRoot.y
            box.performTextInputSelection(TextRange(code.length))
            box.performTextInput("!")
            waitForIdle()
            // The caret at the end is brought into view.
            assertTrue(box.fetchSemanticsNode().positionInRoot.y < top - 500, "$top")
        }
    }

    @Test
    fun rustIsColouredByWhatItsWordsAre() {
        fun of(code: String) = rustSyntax(code).map { code.substring(it.range) to it.syntax }
        val found = of(RUST)
        assertEquals("//! How bright a lamp is, and when it goes out." to Syntax.Comment, found.first())
        for (word in listOf("use", "super", "pub", "fn", "mut", "let", "if", "false")) assertTrue(word to Syntax.Keyword in found, word)
        for (word in listOf("dimmed", "named")) assertTrue(word to Syntax.Declaration in found, word)
        for (word in listOf("lit", "number")) assertTrue(word to Syntax.Field in found, word)
        for (word in listOf("saturating_sub", "format")) assertTrue(word to Syntax.Function in found, word)
        for (word in listOf("lamp", "by")) assertEquals(setOf(Syntax.Parameter), found.filter { it.first == word }.map { it.second }.toSet(), word)
        assertTrue("level" to Syntax.Local in found && "0" to Syntax.Number in found)
        for (word in listOf("Lamp", "u8", "String")) assertTrue(found.none { it.first == word }, word)
        assertEquals(
            listOf("let" to Syntax.Keyword, "y" to Syntax.Local, "g" to Syntax.Function, "\"å\\\"\"" to Syntax.String, "y" to Syntax.Local, "z" to Syntax.Field, "'\\n'" to Syntax.String),
            of("let y = g(\"å\\\"\", y.z, '\\n')"),
        )
    }

    @Test
    fun codeLeftUnfinishedIsColouredToItsEnd() {
        for (code in listOf("\"open", "/* open", "/*/", "'\\", "\"\\", "#[a", "#", "'a", "/* a\nb */ fn f", "1", "")) {
            val spans = rustSyntax(code)
            assertTrue(spans.all { it.range.first >= 0 && it.range.last < code.length && !it.range.isEmpty() }, "$code: $spans")
            assertTrue(spans.zipWithNext().all { (a, b) -> a.range.last < b.range.first }, "$code: $spans")
        }
    }
}
