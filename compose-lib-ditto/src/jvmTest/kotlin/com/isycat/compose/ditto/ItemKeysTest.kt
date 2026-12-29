package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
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

    /** What Tab comes to, [times] times on, by its text or its name. */
    private fun ComposeUiTest.stops(times: Int, back: Boolean = false): List<String> = (1..times).map {
        onRoot().performKeyInput { if (back) withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } else pressKey(Key.Tab) }
        waitForIdle()
        onNode(isFocused()).fetchSemanticsNode().config.let { of -> of.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() ?: of.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text ?: "?" }
    }

    private val fields = plain.map { item -> ListItem(item.key, item.name, field = { Field("5", {}, "Value of ${item.name}", Modifier.weight(1f)) }) }

    @Test
    fun tabGoesFromFieldToField() = shown({ ItemList(fields, null, {}) }) {
        assertEquals(listOf("One", "Value of One", "Value of Two", "Value of Three", "Value of Four"), stops(5))
        assertEquals(listOf("Value of Three", "Value of Two", "Value of One", "One"), stops(4, back = true))
    }

    @Test
    fun tabStopsAtTheOnePickedAlone() = shown({ ItemList(fields, 3, {}) }) {
        assertEquals(listOf("Three", "Value of Three", "Value of Four"), stops(3))
        assertEquals(listOf("Value of Three", "Three", "Value of Two", "Value of One"), stops(4, back = true))
    }

    @Test
    fun aPlainListIsOneStop() {
        for (picked in listOf(null, 3)) shown({
            Column {
                Button("Before", {})
                ItemList(plain, picked, {})
                Button("After", {})
            }
        }) {
            val stop = if (picked == null) "One" else "Three"
            assertEquals(listOf("Before", stop, "After"), stops(3))
            assertEquals(listOf(stop, "Before"), stops(2, back = true))
        }
    }

    @Test
    fun afterTabAPressAndTheArrowsStillReachEveryPiece() {
        var picked by mutableStateOf<Int?>(null)
        shown({ ItemList(fields, picked, { picked = it }) }) {
            stops(2)
            // On its name: its middle is the field.
            onNodeWithText("Three").performMouseInput { click(Offset(20f, centerY)) }
            waitForIdle()
            press(Key.DirectionDown)
            assertEquals(4, picked)
            stops(1, back = true)
            press(Key.Tab)
            press(Key.DirectionUp)
            assertEquals(3, picked)
        }
    }
}
