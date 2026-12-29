package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** What is typed is not lost where its field is never left, a number that differs is typed over, and a tree keeps the keys. */
@OptIn(ExperimentalTestApi::class)
class KeptTypedTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        said.clear()
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Column(Modifier.width(300.dp)) {
                    Box(Modifier.size(20.dp).testTag("view").focusable())
                    content()
                }
            }
        }
        test()
    }

    private val fields = listOf<Pair<String, @Composable () -> Unit>>(
        "a field" to { Field("1", { said += it }, "Value") },
        "a number" to { NumberField(1.0, { said += "${it.toInt()}" }, "Value") },
        "an area" to { TextArea("1", { said += it }, "Value") },
        "a path" to { PathField("1", { said += it }, {}, "Value") },
    )

    @Test
    fun whatIsTypedIsKeptWithTheKeyboardStillInIt() {
        for ((kind, content) in fields) shown(content) {
            onNodeWithContentDescription("Value").performClick()
            onNodeWithContentDescription("Value").performTextReplacement("27")
            assertEquals(emptyList(), said, kind)
            runOnIdle { keepTyped() }
            assertEquals(listOf("27"), said, kind)
            onNodeWithContentDescription("Value").assertIsFocused()
            runOnIdle { keepTyped() }
            assertEquals(listOf("27"), said, "$kind, kept once")
        }
    }

    @Test
    fun aFieldLeftBeforeItsTextFieldCameLeavesTheKeyboardWhereItWent() {
        val field = FocusRequester()
        val view = FocusRequester()
        for (mixed in listOf(false, true)) shown({
            Box(Modifier.size(20.dp).testTag("next").focusRequester(view).focusable())
            NumberField(if (mixed) null else 1.0, { said += "$it" }, "Value", Modifier.focusRequester(field))
        }) {
            repeat(2) {
                runOnUiThread {
                    field.requestFocus()
                    view.requestFocus()
                }
                waitForIdle()
                onNodeWithTag("next").assertIsFocused()
                // Entered at leisure it still takes the keyboard, and lets it go again.
                runOnUiThread { field.requestFocus() }
                onNodeWithContentDescription("Value").assertIsFocused()
                runOnUiThread { view.requestFocus() }
                onNodeWithTag("next").assertIsFocused()
            }
        }
    }

    @Test
    fun aFieldTakenAwayKeepsWhatWasTyped() {
        for ((kind, content) in fields) {
            var there by mutableStateOf(true)
            shown({ if (there) content() }) {
                onNodeWithContentDescription("Value").performClick()
                onNodeWithContentDescription("Value").performTextReplacement("27")
                there = false
                waitForIdle()
                assertEquals(listOf("27"), said, kind)
                runOnIdle { keepTyped() }
                assertEquals(listOf("27"), said, "$kind, gone")
            }
        }
    }

    @Test
    fun aNumberThatDiffersIsTypedOverAfterAClick() {
        val kinds = listOf<Pair<String, @Composable () -> Unit>>(
            "plain" to { NumberField(null, { said += "${it.toInt()}" }, "Value") },
            "with limits" to { NumberField(null, { said += "${it.toInt()}" }, "Value", limits = Limits(0.0, 100.0)) },
            "with a unit" to { NumberField(null, { said += "${it.toInt()}" }, "Value", unit = Measure.Millimetres) },
            "with a word" to { NumberField(null, { said += "${it.toInt()}" }, "Value", word = "W") },
            "with steppers" to { NumberField(null, { said += "${it.toInt()}" }, "Value", steppers = true) },
            "with an error" to { NumberField(null, { said += "${it.toInt()}" }, "Value", error = "No.") },
            "of a pair" to { PairField("Size", "W" to "H", Part(null, { said += "${it.toInt()}" }), Part(null, {})) },
            "of three" to { AxisField("At", Part(null, { said += "${it.toInt()}" }), Part(null, {}), Part(null, {})) },
        )
        for ((kind, content) in kinds) shown(content) {
            val name = if (kind == "of a pair") "Size W" else if (kind == "of three") "At X" else "Value"
            onNodeWithTag("view").requestFocus()
            // At the field's middle, as a person presses, not on its text.
            onNodeWithContentDescription(name).performClick()
            waitForIdle()
            onNodeWithContentDescription(name).assertIsFocused()
            onNodeWithContentDescription(name).performTextReplacement("27")
            onNodeWithContentDescription(name).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("27"), said, kind)
        }
    }

    private fun keysAfterMenu(what: String, chosen: () -> Any?, down: Any?, content: @Composable () -> Unit) = shown(content) {
        onNodeWithTag("view").requestFocus()
        onNodeWithText("Alpha", useUnmergedTree = true).performMouseInput {
            moveTo(Offset(4f, 4f))
            press(MouseButton.Secondary)
            release(MouseButton.Secondary)
        }
        onNodeWithText("Do it").performKeyInput { pressKey(Key.Escape) }
        onNodeWithText("Do it").assertDoesNotExist()
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertEquals(down, chosen(), what)
    }

    @Test
    fun aListsMenuShutLeavesTheListTheKeys() {
        val menu = listOf(MenuItem("Do it") {})
        var chosen by mutableStateOf(emptySet<String>())
        keysAfterMenu("a tree", { chosen }, setOf("b")) { Tree(listOf(TreeItem("a", "Alpha"), TreeItem("b", "Beta")), chosen, { chosen = it }, menu = { menu }) }
        var picked by mutableStateOf("a")
        keysAfterMenu("a nested list", { picked }, "b") { NestedList(listOf(NestedItem("a", "Alpha"), NestedItem("b", "Beta")), picked, { picked = it }, menu = { menu }) }
    }
}
