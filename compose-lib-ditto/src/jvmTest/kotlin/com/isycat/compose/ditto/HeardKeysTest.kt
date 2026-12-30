@file:OptIn(ExperimentalTestApi::class)

package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Parts that ask which keys are held, in a window that says nothing of them, as Compose's own on macOS and in a browser. */
class HeardKeysTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            val real = LocalWindowInfo.current
            val silent = remember { object : WindowInfo by real { override val keyboardModifiers get() = PointerKeyboardModifiers() } }
            CompositionLocalProvider(LocalWindowInfo provides silent) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Column(Modifier.width(300.dp)) { content() } }
            }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.with(key: Key, does: ComposeUiTest.() -> Unit) {
        onNode(isRoot()).performKeyInput { keyDown(key) }
        does()
        onNode(isRoot()).performKeyInput { keyUp(key) }
        waitForIdle()
    }

    @Test
    fun aHeadingPressedWithAltFoldsAll() {
        val folds = Folds()
        shown({ CompositionLocalProvider(LocalFolds provides folds) { for (name in listOf("Size", "Place", "Look")) Section(name) {} } }) {
            with(Key.AltLeft) { onNodeWithText("Place", useUnmergedTree = true).performMouseInput { click() } }
            assertEquals(setOf("Size", "Place", "Look"), folds.folded)
            onNodeWithText("Place", useUnmergedTree = true).performMouseInput { click() }
            waitForIdle()
            assertEquals(setOf("Size", "Look"), folds.folded, "only its own without Alt")
        }
    }

    @Test
    fun aSidePressedWithShiftStretches() {
        val said = mutableListOf<String>()
        val places = DittoWords().anchors
        shown({ AnchorPicker(Anchor.Centre, { said += "at $it" }, "Anchor", onStretch = { said += "stretch $it" }) }) {
            with(Key.ShiftLeft) { onNodeWithContentDescription(places[Anchor.Left.ordinal]).performMouseInput { click() } }
            onNodeWithContentDescription(places[Anchor.Left.ordinal]).performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("stretch Left", "at Left"), said)
        }
    }

    @Test
    fun itemsPressedWithShiftAreARun() {
        var chosen by mutableStateOf(emptySet<Int>())
        shown({ ItemList((1..4).map { ListItem(it, "Item $it") }, chosen = chosen, onChoose = { chosen = it }) }) {
            onNodeWithText("Item 1", useUnmergedTree = true).performMouseInput { click() }
            waitForIdle()
            with(Key.ShiftLeft) { onNodeWithText("Item 3", useUnmergedTree = true).performMouseInput { click() } }
            assertEquals(setOf(1, 2, 3), chosen)
            with(Key.CtrlLeft) { onNodeWithText("Item 2", useUnmergedTree = true).performMouseInput { click() } }
            assertEquals(setOf(1, 3), chosen)
        }
    }
}
