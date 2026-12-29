package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Enter in a value's field keeps the value and gives the keyboard back to what is around it. */
@OptIn(ExperimentalTestApi::class)
class EnterLeavesTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        said.clear()
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Column(Modifier.width(300.dp)) { content() } } }
        test()
    }

    private fun ComposeUiTest.field(name: String = "Value") = onNodeWithContentDescription(name)

    private fun ComposeUiTest.press(key: Key, name: String = "Value") {
        field(name).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun everyValuesFieldIsLeft() {
        val fields = listOf<Pair<String, @Composable () -> Unit>>(
            "Value" to { Field("a", { said += it }, "Value") },
            "Value" to { Field("a", { said += it }, "Value", live = true) },
            "Value" to { NumberField(1.0, { said += "$it" }, "Value") },
            "At Y" to { AxisField("At", Part(1.0, {}), Part(2.0, { said += "$it" }), Part(3.0, {})) },
            "Size H" to { PairField("Size", "W" to "H", Part(1.0, {}), Part(2.0, { said += "$it" })) },
            "Value" to { PathField("/a", { said += it }, {}, "Value") },
        )
        for ((name, content) in fields) for (typed in listOf(true, false)) shown(content) {
            field(name).performClick()
            waitForIdle()
            field(name).assertIsFocused()
            if (typed) field(name).performTextReplacement("7")
            press(Key.Enter, name)
            field(name).assertIsNotFocused()
            assertEquals(if (typed) 1 else 0, said.size, "$name: $said")
        }
    }

    @Test
    fun aRefusedValueStays() {
        for (live in listOf(false, true)) shown({ Field("a", { said += it }, "Value", live = live, check = { if ('/' in it) Refusal("No slash.") else null }) }) {
            field().performClick()
            field().performTextReplacement("a/b")
            press(Key.Enter)
            field().assertIsFocused()
            onNodeWithText("No slash.").assertExists()
        }
        shown({ NumberField(1.0, { said += "$it" }, "Value") }) {
            field().performClick()
            field().performTextReplacement("2 +")
            press(Key.Enter)
            field().assertIsFocused()
            assertEquals(emptyList(), said)
        }
    }

    @Test
    fun aDragRightAfterChangesTheNumber() {
        var value by mutableStateOf(10.0)
        shown({ NumberField(value, { value = it }, "Value", Modifier.width(150.dp)) }) {
            field().performClick()
            field().performTextReplacement("20")
            press(Key.Enter)
            assertEquals(20.0, value)
            field().performMouseInput {
                moveTo(center)
                press()
                repeat(10) { moveBy(Offset(4f, 0f)) }
                release()
            }
            waitForIdle()
            assertTrue(value > 20.0, "dragged to $value")
        }
    }

    /** Edited, a kept sum is kept as a sum, and Enter with nothing typed leaves it as it is; a plain number takes its place. */
    @Test
    fun aKeptSumGivesWayOnlyToANumberTyped() {
        var value by mutableStateOf(3.0)
        var sum by mutableStateOf<String?>("1 + 2")
        shown({ NumberField(value, { value = it }, "Value", sum = sum, onSum = { sum = it }) }) {
            field().performClick()
            field().performTextReplacement("1 + 3")
            press(Key.Enter)
            field().assertIsNotFocused()
            assertEquals("1 + 3" to 4.0, sum to value)
            field().performClick()
            press(Key.Enter)
            field().assertIsNotFocused()
            assertEquals("1 + 3" to 4.0, sum to value)
            field().performClick()
            field().performTextReplacement("5")
            press(Key.Enter)
            assertEquals(null to 5.0, sum to value)
        }
    }

    @Test
    fun aOneOffPanelHasTheKeysNext() {
        for (leaving in listOf(Key.Enter, Key.Escape)) shown({ OneOffPanel("Fillet", { said += "main" }, { said += "cancel" }) { NumberField(1.0, { said += "$it" }, "Value") } }) {
            field().performClick()
            field().performTextReplacement("2")
            press(leaving)
            if (leaving == Key.Escape) press(leaving)
            field().assertIsNotFocused()
            press(leaving)
            assertEquals(if (leaving == Key.Enter) listOf("2.0", "main") else listOf("cancel"), said)
        }
    }

    @Test
    fun withNothingTypedEnterIsTheDialogsAtOnce() {
        shown({ Dialog("Rename", "Rename", { said += "main" }, {}) { NumberField(1.0, { said += "$it" }, "Value") } }) {
            field().performClick()
            press(Key.Enter)
            assertEquals(listOf("main"), said)
        }
    }

    /** What the program does with Enter itself, it also says where the keyboard goes. */
    @Test
    fun aProgramThatTakesEnterKeepsTheField() {
        shown({ Field("a", {}, "Value", onEnter = { said += "used"; true }) }) {
            field().performClick()
            press(Key.Enter)
            field().assertIsFocused()
            assertEquals(listOf("used"), said)
        }
    }

    @Test
    fun aNumberOnTheModelKeepsTheKeyboard() {
        shown({ OnModelField(1.0, { said += "$it" }, "Value", onApply = { said += "apply" }) }) {
            field().performClick()
            field().performTextReplacement("2")
            press(Key.Enter)
            field().assertIsFocused()
            assertEquals(listOf("2.0", "apply"), said)
        }
    }
}
