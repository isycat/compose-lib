package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Up and Down in an [ItemList] move what is picked, as in a tree and a table, however the keyboard came into it. */
@OptIn(ExperimentalTestApi::class)
class ItemKeysTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, reduceMotion = true) { Box(Modifier.size(300.dp, 500.dp)) { content() } } }
        test()
    }

    private fun ComposeUiTest.press(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private val plain = listOf("One", "Two", "Three", "Four").mapIndexed { at, name -> ListItem(at + 1, name) }

    /** The kinds of list a program makes: in columns, unfolding, put in order by hand. */
    private val lists: Map<String, @Composable (Int?, (Int?) -> Unit) -> Unit> = mapOf(
        "plain" to { picked, pick -> ItemList(plain, picked, pick) },
        "removed" to { picked, pick -> ItemList(plain, picked, pick, onRemove = {}, menu = { listOf(MenuItem("Row") {}) }) },
        "moved" to { picked, pick -> ItemList(plain, picked, pick, onMove = { _, _ -> }) },
        "unfolding" to { picked, pick -> ItemList(plain.map { ListItem(it.key, it.name, settings = { Text("Of ${it.name}") }) }, picked, pick) },
        "adding" to { picked, pick -> ItemList(plain, picked, pick, adding = { Text("New") }) },
    )

    @Test
    fun afterAClick() {
        for ((name, list) in lists) {
            var picked by mutableStateOf<Int?>(null)
            shown({ list(picked) { picked = it } }) {
                onNodeWithText("Two").performClick()
                waitForIdle()
                assertEquals(2, picked, name)
                press(Key.DirectionDown)
                assertEquals(3, picked, name)
                press(Key.DirectionDown)
                press(Key.DirectionDown)
                assertEquals(4, picked, "$name: it stays at the end")
                press(Key.DirectionUp)
                assertEquals(3, picked, name)
            }
        }
    }

    @Test
    fun afterTab() {
        for ((name, list) in lists) {
            var picked by mutableStateOf<Int?>(1)
            shown({ list(picked) { picked = it } }) {
                onRoot().performKeyInput { pressKey(Key.Tab) }
                press(Key.DirectionDown)
                assertEquals(2, picked, name)
            }
        }
    }

    @Test
    fun tabComesToTheOnePicked() {
        for ((name, list) in lists) {
            var picked by mutableStateOf<Int?>(3)
            shown({ list(picked) { picked = it } }) {
                onRoot().performKeyInput { pressKey(Key.Tab) }
                press(Key.DirectionDown)
                assertEquals(4, picked, name)
            }
        }
    }

    @Test
    fun severalChosenBecomeTheNextOne() {
        var chosen by mutableStateOf(setOf(1, 2))
        shown({ ItemList(plain, chosen, { chosen = it }) }) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            press(Key.DirectionDown)
            assertEquals(setOf(2), chosen)
            press(Key.DirectionDown)
            assertEquals(setOf(3), chosen)
        }
    }

    @Test
    fun withNothingPickedTheyOnlyLook() {
        var picked by mutableStateOf<Int?>(null)
        shown({ ItemList(plain, picked, { picked = it }) }) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            press(Key.DirectionDown)
            assertEquals(null, picked)
            press(Key.Enter)
            assertEquals(2, picked)
        }
    }
}
