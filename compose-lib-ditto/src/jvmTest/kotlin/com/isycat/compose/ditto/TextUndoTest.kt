package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Undo in a text goes over what was typed, and never back to what another thing had, whose value stood there before. */
@OptIn(ExperimentalTestApi::class)
class TextUndoTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { Box(Modifier.size(600.dp, 400.dp)) { content() } } }
        onNodeWithContentDescription("Value").performClick()
        waitForIdle()
        test()
    }

    private val ComposeUiTest.field get() = onNodeWithContentDescription("Value")

    private fun ComposeUiTest.undo(redo: Boolean = false) {
        onNode(isFocused()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(if (redo) Key.Y else Key.Z) } }
        waitForIdle()
    }

    private fun ComposeUiTest.enter() {
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    /** [part] of two is shown in [content]; the other is chosen while the field stays. */
    private fun staysWithItsPart(leaves: Boolean, content: @Composable (value: String, set: (String) -> Unit) -> Unit) {
        val values = mutableListOf("10k", "22k")
        var part by mutableStateOf(0)
        var changes by mutableStateOf(0)
        shown({ changes.let { val at = part; content(values[at]) { values[at] = it; changes++ } } }) {
            field.performTextInput("7")
            waitForIdle()
            enter()
            val first = values[0]
            part = 1
            waitForIdle()
            if (leaves) field.performClick()
            waitForIdle()
            undo()
            undo()
            field.assertTextEquals("22k")
            enter()
            assertEquals(listOf(first, "22k"), values.map { it.trim() })
        }
    }

    @Test
    fun aFieldsUndoStaysWithItsPart() = staysWithItsPart(true) { value, set -> Field(value, set, "Value") }

    @Test
    fun itStaysWithItsPartWhereBothSayTheSame() {
        val values = mutableListOf("1.5K", "1.5K")
        var part by mutableStateOf(0)
        var changes by mutableStateOf(0)
        shown({ changes.let { val at = part; Column { Field(values[at], { values[at] = it; changes++ }, "Value"); Button("R2", { part = 1 }) } } }) {
            for (text in listOf("9K", "1.5K")) {
                field.performClick()
                onNode(isFocused()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
                field.performTextInput(text)
                enter()
                assertEquals(text, values[0])
            }
            onNodeWithText("R2").performClick()
            field.performClick()
            waitForIdle()
            undo()
            field.assertTextEquals("1.5K")
            enter()
            assertEquals(listOf("1.5K", "1.5K"), values)
        }
    }

    @Test
    fun aLiveFieldsUndoStaysWithItsPart() = staysWithItsPart(true) { value, set -> Field(value, set, "Value", live = true) }

    @Test
    fun aLiveFieldWhoseLettersAreChangedKeepsItsUndo() {
        var value by mutableStateOf("ab")
        shown({ Field(value, { value = it.uppercase() }, "Value", live = true) }) {
            for (letter in "cde") {
                field.performTextInput("$letter")
                waitForIdle()
            }
            assertEquals("ABCDE", value)
            undo()
            undo()
            field.assertTextEquals("ab")
        }
    }

    @Test
    fun anAreasUndoStaysWithItsPart() {
        val values = mutableListOf("one", "two")
        var part by mutableStateOf(0)
        shown({ val at = part; TextArea(values[at], { values[at] = it }, "Value") }) {
            part = 1
            waitForIdle()
            undo()
            onNode(isFocused()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
            waitForIdle()
            assertEquals(listOf("one", "two"), values)
        }
    }

    @Test
    fun aNumbersUndoStaysWithItsPart() {
        val values = mutableListOf(10.0, 22.0)
        var part by mutableStateOf(0)
        var changes by mutableStateOf(0)
        shown({ changes.let { val at = part; NumberField(values[at], { values[at] = it; changes++ }, "Value") } }) {
            part = 1
            waitForIdle()
            undo()
            enter()
            assertEquals(listOf(10.0, 22.0), values)
        }
    }

    @Test
    fun whatIsTypedIsUndoneAlsoOnceKept() {
        var value by mutableStateOf("one")
        shown({ TextArea(value, { value = it }, "Value") }) {
            field.performTextInput(" two")
            waitForIdle()
            undo()
            field.assertTextEquals("one")
            undo(redo = true)
            field.assertTextEquals("one two")
            onNode(isFocused()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
            waitForIdle()
            assertEquals("one two", value)
            undo()
            field.assertTextEquals("one")
        }
    }

    @Test
    fun enteredAnewItsUndoIsOfWhatIsTypedThen() {
        var value by mutableStateOf("one")
        shown({ Field(value, { value = it }, "Value") }) {
            onNode(isFocused()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
            field.performTextInput("two")
            enter()
            assertEquals("two", value)
            field.performClick()
            waitForIdle()
            undo()
            field.assertTextEquals("two")
            field.performTextInput(" more")
            undo()
            field.assertTextEquals("two")
        }
    }
}
