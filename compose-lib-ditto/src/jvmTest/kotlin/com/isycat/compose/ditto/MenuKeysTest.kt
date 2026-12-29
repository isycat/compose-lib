package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A menu opened by the pointer and left leaves the keyboard to the view, so that Enter is then the tool's and opens no menu again. */
@OptIn(ExperimentalTestApi::class)
class MenuKeysTest {
    private val rows = { listOf(MenuItem("Row") {}) }

    private fun leavesEnter(opens: ComposeUiTest.() -> Unit, door: @Composable () -> Unit) = runComposeUiTest {
        var heard = 0
        setContent {
            DittoTheme(Scheme.Dark, reduceMotion = true) {
                val view = remember { FocusRequester() }
                Box(Modifier.size(600.dp, 400.dp)) {
                    Box(Modifier.fillMaxSize().onKeyEvent { if (it.type == KeyEventType.KeyDown && it.key == Key.Enter) heard++; false }.focusRequester(view).focusable())
                    Column {
                        door()
                        ToolButton(Tool("Wire", DittoIcons.Search) {}, Modifier.testTag("tool"))
                    }
                }
                LaunchedEffect(Unit) { view.requestFocus() }
            }
        }
        waitForIdle()
        opens()
        waitForIdle()
        onNodeWithText("Row").assertExists()
        onNodeWithText("Row").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Row").assertDoesNotExist()
        onNodeWithTag("tool").performClick()
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("Row").assertDoesNotExist()
        assertEquals(1, heard)
    }

    @Test
    fun aMenuButton() = leavesEnter({ onNodeWithText("Check").performClick() }) { MenuButton("Check", DittoIcons.Search, entries = rows) }

    @Test
    fun aCount() = leavesEnter({ onNodeWithContentDescription("Players").performClick() }) { CountButton(DittoIcons.Search, 2, "Players", entries = rows) }

    @Test
    fun theEyeOfAView() = leavesEnter({ onNodeWithContentDescription("View").performClick() }) { ViewEye(entries = rows) }

    @Test
    fun whatIsTypedIsKept() = runComposeUiTest {
        val set = mutableListOf<String>()
        setContent {
            DittoTheme(Scheme.Dark, reduceMotion = true) {
                Column(Modifier.size(600.dp, 400.dp)) {
                    Field("a", { set += it }, "Value")
                    MenuButton("Check", DittoIcons.Search, entries = rows)
                }
            }
        }
        onNodeWithContentDescription("Value").performClick()
        onNodeWithContentDescription("Value").performTextInput("b")
        waitForIdle()
        onNodeWithText("Check").performClick()
        waitForIdle()
        assertEquals(listOf("ab"), set)
    }
}
