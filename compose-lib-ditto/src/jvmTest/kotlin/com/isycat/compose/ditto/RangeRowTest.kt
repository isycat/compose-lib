package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A number with a least and a most: where its parts stand, what presses it, and how far it is dragged. */
@OptIn(ExperimentalTestApi::class)
class RangeRowTest {
    private var value by mutableStateOf(8.0)
    private var sum by mutableStateOf<String?>(null)
    private var min by mutableStateOf<Double?>(2.0)
    private var max by mutableStateOf<Double?>(20.0)
    private var open by mutableStateOf(false)
    private var naming by mutableStateOf(false)
    private var removed = 0

    private fun shown(width: Int = 376, touch: Boolean = false, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch, reduceMotion = true) {
                CompositionLocalProvider(LocalMaths provides Sums(names = { name, _ -> 100.0.takeIf { name == "seat_diameter" } })) {
                    PropertyRows(Modifier.width(width.dp)) {
                        RangeRow(
                            "wall", open, { open = it },
                            { NumberField(min, { min = it }, "min", Modifier.weight(1f), placeholder = "min", onBlank = { min = null }) },
                            { NumberField(max, { max = it }, "max", Modifier.weight(1f), placeholder = "max", onBlank = { max = null }) },
                            Modifier.testTag("row"), onRemove = { removed++ }, menu = { listOf(MenuItem("Rename") { naming = true }) }, naming = naming, onName = { naming = false },
                        ) { NumberField(value, { value = it }, "value", Modifier.weight(1f), limits = Limits.of(min, max), unit = Measure.Millimetres, sum = sum, onSum = { sum = it }) }
                        PropertyRow("Other") { NumberField(1.0, {}, "other", Modifier.weight(1f)) }
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.at(name: String): Rect {
        val node = onNodeWithContentDescription(name).fetchSemanticsNode()
        return Rect(node.positionInRoot, androidx.compose.ui.geometry.Size(node.size.width.toFloat(), node.size.height.toFloat()))
    }

    private fun ComposeUiTest.dragged(by: Float) {
        onNodeWithContentDescription("value").performMouseInput {
            moveTo(center)
            press()
            repeat(20) { moveBy(Offset(by / 20, 0f)) }
            release()
        }
        waitForIdle()
    }

    @Test
    fun itsLimitsStandUnderItsValueAndItsValueWhereOtherRowsHaveTheirs() {
        open = true
        shown {
            val field = at("value")
            assertEquals(at("other").left, field.left, 0.6f)
            assertEquals(field.left, at("min").left, 0.6f)
            assertEquals(field.right, at("max").right, 0.6f)
            assertEquals(at("min").width, at("max").width, 1.1f)
            assertTrue(at("Remove wall").right <= 376f)
        }
    }

    @Test
    fun inANarrowPanelTheLimitsGoOnToTheRowsEnd() {
        open = true
        shown(264) {
            assertEquals(at("value").left, at("min").left, 0.6f)
            assertEquals(264f, at("max").right, 0.6f)
        }
    }

    @Test
    fun onlyItsButtonUnfoldsIt() = shown {
        onNodeWithText("wall").performClick()
        waitForIdle()
        assertTrue(!open)
        onNodeWithContentDescription("Range of wall").performClick()
        waitForIdle()
        assertTrue(open)
        onNodeWithContentDescription("Remove wall").performClick()
        waitForIdle()
        assertEquals(1, removed)
    }

    @Test
    fun aDoublePressOnItsNameRenames() = shown {
        onNodeWithText("wall").performMouseInput { doubleClick() }
        waitForIdle()
        assertTrue(naming)
    }

    @Test
    fun aDragStopsAtBothEnds() = shown {
        dragged(400f)
        assertEquals(20.0, value)
        dragged(-400f)
        assertEquals(2.0, value)
    }

    @Test
    fun aDragStopsAtTheOneEndThereIs() {
        min = null
        shown {
            dragged(400f)
            assertEquals(20.0, value)
            dragged(-400f)
            assertTrue(value < 0, "$value")
        }
    }

    @Test
    fun aDraggedSumStopsToo() {
        value = 10.0
        sum = "5 + 5"
        max = 12.0
        min = null
        shown {
            dragged(300f)
            assertEquals(12.0, value)
        }
    }

    @Test
    fun aDragBegunOutsideDoesNotLeapWhereThereIsNoFill() {
        value = 30.0
        min = null
        shown {
            dragged(-24f)
            assertTrue(value in 21.0..29.0, "$value")
        }
    }

    @Test
    fun typingGoesPastThem() = shown {
        onNodeWithContentDescription("value").performMouseInput { click() }
        waitForIdle()
        onNode(isFocused()).performTextInput("24")
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(24.0, value)
        assertEquals(RangeLook.Past, RangeLook.of(Limits.of(min, max), value))
    }

    @Test
    fun aSumThatDoesNotFitTakesTheNamesRoomWhileItIsTyped() {
        value = 20.0
        sum = "seat_diameter / 5"
        shown(264) {
            val rest = at("value")
            onNodeWithContentDescription("value").performMouseInput { click() }
            waitForIdle()
            assertEquals(onNodeWithTag("row").fetchSemanticsNode().positionInRoot.x, at("value").left, 12f)
            assertTrue(at("value").width > rest.width)
            onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(rest.left, at("value").left, 0.6f)
            assertEquals("seat_diameter / 5", sum)
        }
    }

    @Test
    fun aNumberThatFitsStaysWhereItIsWhileItIsTyped() = shown(264) {
        val rest = at("value")
        onNodeWithContentDescription("value").performMouseInput { click() }
        waitForIdle()
        assertEquals(rest.width, at("value").width, 40f)
    }

    @Test
    fun byTouchTheNameStandsAbove() {
        open = true
        shown(340, touch = true) {
            assertTrue(at("value").top >= at("Remove wall").center.y)
            assertTrue(at("max").right <= 340.5f)
        }
    }

    @Test
    fun noRangeIsNone() {
        assertNull(Limits.of(null, null))
        assertNull(Limits.of(5.0, 5.0))
        assertEquals(RangeLook.Past, RangeLook.of(Limits.of(2.0, null), 1.0))
        assertEquals(RangeLook.Set, RangeLook.of(Limits.of(2.0, null), 3.0))
        assertEquals(RangeLook.None, RangeLook.of(null, 3.0))
    }
}
