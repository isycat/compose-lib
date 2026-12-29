package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Controls in rows that are dragged into another order: a press on one is its own. And a narrow field with symbols lies still. */
@OptIn(ExperimentalTestApi::class)
class FieldInARowTest {
    private val none: (String) -> List<InlineSymbol> = { emptyList() }

    /** Whether a drag from the middle of [control], in the first of three rows, takes that row past the others. */
    private fun carried(control: @Composable () -> Unit): Boolean {
        var moved = false
        runComposeUiTest {
            setContent {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    ReorderList(listOf(1, 2, 3), { _, _ -> moved = true }, Modifier.width(300.dp)) { key ->
                        Row(Modifier.height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Row $key", Modifier.width(100.dp))
                            Box(if (key == 1) Modifier.testTag("control") else Modifier) { control() }
                        }
                    }
                }
            }
            onNodeWithTag("control").performMouseInput {
                moveTo(center)
                press(MouseButton.Primary)
                repeat(14) { moveBy(Offset(1f, 10f)) }
                release(MouseButton.Primary)
            }
            waitForIdle()
        }
        return moved
    }

    @Test
    fun aRowIsCarriedByItsWords() = assertTrue(carried { Text("Damage") })

    @Test
    fun aDragFromAControlLeavesItsRow() {
        val options = listOf(Option(1, "Rose"), Option(2, "Teal"))
        val controls = mapOf<String, @Composable () -> Unit>(
            "empty field" to { Field("", {}, "A", Modifier.width(90.dp), "30x") },
            "empty field with symbols" to { Field("", {}, "A", Modifier.width(90.dp), "30x", symbols = none) },
            "field" to { Field("some words", {}, "A", Modifier.width(120.dp)) },
            "disabled field" to { Field("some words", {}, "A", Modifier.width(120.dp), enabled = false) },
            "area" to { TextArea("", {}, "A", Modifier.width(120.dp), "What the attack does", least = 1) },
            "number" to { NumberField(4.0, {}, "A", Modifier.width(120.dp)) },
            "dropdown" to { SelectField(options, 1, {}, "A", Modifier.width(120.dp)) },
            "switch" to { Switch(true, {}, "A") },
            "slider" to { Slider(4.0, {}, Limits(0.0, 10.0), "A", "4", Modifier.width(120.dp)) },
            "choice" to { SegmentedChoice(listOf(Choice(1, "Attack"), Choice(2, "Ability")), 1, {}) },
        )
        assertEquals(emptyList(), controls.filter { carried(it.value) }.keys.toList())
    }

    private fun ComposeUiTest.pixels() = onNodeWithTag("field").captureToImage().toPixelMap()

    /** All of a field's frame takes a press, the edges above, below and beside the text too, with the caret at the nearest letter. */
    @Test
    fun aPressOnTheFramesEdgeEntersTheField() {
        for (symbols in listOf(null, none)) for ((at, caret) in listOf(Offset(40f, 2f) to null, Offset(40f, 0f) to null, Offset(2f, 14f) to 0, Offset(118f, 14f) to 5)) for (below in listOf(false, true)) runComposeUiTest {
            setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.testTag("field")) { Field("words", {}, "Name", Modifier.width(120.dp), symbols = symbols) } } }
            onNodeWithTag("field").performMouseInput { click(if (below) Offset(at.x, height - 1 - at.y) else at) }
            val config = onNode(hasSetTextAction()).fetchSemanticsNode().config
            assertEquals(true, config.getOrNull(SemanticsProperties.Focused), "$at $below")
            val chosen = config.getOrNull(SemanticsProperties.TextSelectionRange)!!
            assertTrue(chosen.collapsed, "$at $below $chosen")
            if (caret != null) assertEquals(caret, chosen.end, "$at $below") else assertTrue(chosen.end in 1..5, "$at $below $chosen")
        }
    }

    /** What is longer than the field still scrolls, and has the caret behind its last letter in sight. */
    @Test
    fun aLongTextWithSymbolsStillFollowsTheCaret() = runComposeUiTest {
        var value by mutableStateOf("")
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.testTag("field")) { Field(value, { value = it }, "Damage", Modifier.width(76.dp), symbols = none, live = true) } } }
        onNodeWithTag("field").performMouseInput { click() }
        onNode(hasSetTextAction()).performTextInput("MMMMMMMMMMMMMMMMMMMMMMMM ")
        mainClock.autoAdvance = false
        onNode(hasSetTextAction()).performTextInput("i")
        repeat(4) { mainClock.advanceTimeByFrame() }
        val at = pixels()
        val lit = (4..<at.width - 4).filter { x -> (6..<at.height - 6).any { y -> at[x, y].red > 0.4f } }
        assertTrue(lit.first() < 12 && lit.last() in at.width - 14..<at.width - 6, "$lit of ${at.width}")
    }

    /** A narrow field shows its placeholder, and what is typed that fits, just as one without symbols, before the keyboard comes and after. */
    @Test
    fun aNarrowFieldWithSymbolsLiesStill() {
        for (scale in listOf(1f, 1.25f, 1.5f, 2f)) {
            val seen = listOf(null, none).map { symbols ->
                val pictures = ArrayList<List<Int>>()
                runComposeUiTest {
                    mainClock.autoAdvance = false
                    var value by mutableStateOf("")
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(scale)) {
                            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                                Column(Modifier.size(200.dp, 60.dp)) { Box(Modifier.testTag("field")) { Field(value, { value = it }, "Damage", Modifier.width(76.dp), "30x", symbols = symbols, live = true) } }
                            }
                        }
                    }
                    fun look() {
                        repeat(8) { mainClock.advanceTimeByFrame() }
                        val at = pixels()
// The columns that text or caret lie in, inside the ring; how high the text lies may differ by a pixel.
                        val edge = (4 * scale).toInt()
                        pictures += (edge..<at.width - edge).filter { x -> (edge..<at.height - edge).any { y -> at[x, y].red > 0.4f } }
                    }
                    look()
                    onNodeWithTag("field").performMouseInput { click() }
                    look()
                    onNodeWithTag("field").performMouseInput {
                        moveTo(center)
                        press(MouseButton.Primary)
                        repeat(8) { moveBy(Offset(-10f, 0f)) }
                        release(MouseButton.Primary)
                    }
                    look()
                    onNode(hasSetTextAction()).performTextInput("120")
                    look()
                    assertEquals("120", onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.InputText)?.text)
                }
                pictures
            }
            for ((step, plain) in seen[0].withIndex()) {
                val here = "at $scale, step $step"
                assertTrue(plain.isNotEmpty(), here)
                assertEquals(plain.first().toFloat(), seen[1][step].firstOrNull()?.toFloat() ?: -1f, 1f, here)
                assertEquals(plain.last().toFloat(), seen[1][step].last().toFloat(), 1f, here)
                assertEquals(plain.size.toFloat(), seen[1][step].size.toFloat(), 2f, here)
            }
        }
    }
}
