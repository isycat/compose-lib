package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Two fingers move and zoom a view; one finger, and the wheel, are its own gestures'. */
@OptIn(ExperimentalTestApi::class)
class PinchesTest {
    private val said = mutableListOf<String>()
    private val pinches = mutableListOf<Pinch>()

    /** What the view's own gestures were left. */
    private val left = mutableListOf<String>()

    private fun shown(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            Box(
                Modifier.size(600.dp).testTag("view").pinches({ said += "start" }, { said += "end" }) { pinches += it }.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.isConsumed }) left += event.type.toString()
                        }
                    }
                },
            )
        }
        test()
    }

    @Test
    fun fingersThatPartZoomAboutTheirMiddle() = shown {
        onNodeWithTag("view").performTouchInput {
            down(0, Offset(200f, 300f))
            down(1, Offset(300f, 300f))
            for (step in 1..5) {
                updatePointerTo(0, Offset(200f - 10 * step, 300f))
                updatePointerTo(1, Offset(300f + 10 * step, 300f))
                move()
            }
            up(0)
            up(1)
        }
        assertEquals(2f, pinches.fold(1f) { all, it -> all * it.zoom }, 1e-3f)
        assertEquals(Offset(250f, 300f), pinches.last().at)
        assertEquals(Offset.Zero, pinches.fold(Offset.Zero) { all, it -> all + it.moved })
        assertEquals(listOf("start", "end"), said)
    }

    @Test
    fun fingersThatGoTogetherMoveTheView() = shown {
        onNodeWithTag("view").performTouchInput {
            down(0, Offset(200f, 300f))
            down(1, Offset(300f, 300f))
            for (step in 1..4) {
                updatePointerTo(0, Offset(200f + 10 * step, 300f))
                updatePointerTo(1, Offset(300f + 10 * step, 300f))
                move()
            }
            up(1)
            up(0)
        }
        assertEquals(Offset(40f, 0f), pinches.fold(Offset.Zero) { all, it -> all + it.moved })
        assertEquals(1f, pinches.fold(1f) { all, it -> all * it.zoom }, 1e-3f)
    }

    @Test
    fun theFingerThatStaysDoesNothingUntilItLeaves() = shown {
        onNodeWithTag("view").performTouchInput { down(0, Offset(200f, 300f)) }
        waitForIdle()
        assertTrue(left.isNotEmpty())
        left.clear()
        onNodeWithTag("view").performTouchInput {
            down(1, Offset(300f, 300f))
            up(1)
        }
        onNodeWithTag("view").performTouchInput {
            updatePointerTo(0, Offset(400f, 400f))
            move()
        }
        waitForIdle()
        assertEquals(emptyList(), left)
        assertEquals(listOf("start"), said)
        assertEquals(emptyList(), pinches)
        onNodeWithTag("view").performTouchInput { up(0) }
        waitForIdle()
        assertEquals(emptyList(), left)
        assertEquals(listOf("start", "end"), said)
        onNodeWithTag("view").performTouchInput { down(0, Offset(200f, 300f)) }
        waitForIdle()
        assertTrue(left.isNotEmpty(), "the next finger is the view's own again")
    }

    @Test
    fun oneFingerAndTheWheelAreTheViewsOwn() = shown {
        onNodeWithTag("view").performTouchInput {
            down(Offset(200f, 300f))
            moveBy(Offset(50f, 0f))
            up()
        }
        onNodeWithTag("view").performMouseInput { scroll(1f) }
        waitForIdle()
        assertTrue("Scroll" in left && "Move" in left, "$left")
        assertEquals(emptyList(), pinches)
        assertEquals(emptyList(), said)
    }
}
