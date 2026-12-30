@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerIconService
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalPointerIconService
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** What moves a chosen edge or a whole shape of a sketch: where it is, what it says and what it leaves to the view. */
@OptIn(ExperimentalTestApi::class)
class SketchHandleTest {
    private val said = mutableListOf<String>()
    private var handle: SketchHandle by mutableStateOf(SketchHandle.Whole(Offset(150f, 150f)))
    private var pointer: PointerIcon? = null
    private var follows = true
    private val escapes = Escapes()

    private val icons = object : PointerIconService {
        override fun getIcon() = pointer ?: PointerIcon.Default
        override fun setIcon(value: PointerIcon?) { pointer = value }
        override fun getStylusHoverIcon(): PointerIcon? = null
        override fun setStylusHoverIcon(value: PointerIcon?) = Unit
    }

    private fun Offset.said() = "${x.roundToInt()},${y.roundToInt()}"

    private fun shown(of: SketchHandle, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        handle = of
        val start = of.at
        said.clear()
        val actions = object : SketchHandleActions {
            override fun onDrag(from: Offset, to: Offset) {
                said += "drag ${from.said()} ${to.said()}"
                val at = start + to - from
                if (follows) handle = when (val now = handle) {
                    is SketchHandle.Edge -> now.copy(at = at)
                    is SketchHandle.Whole -> now.copy(at = at)
                }
            }

            override fun onDrop() { said += "drop" }
            override fun onBack() { said += "back" }
            override fun onPress(at: Offset, modifiers: PointerKeyboardModifiers) { said += "press ${at.said()}" }
        }
        setContent {
            DittoTheme(touch = false, reduceMotion = true) {
                CompositionLocalProvider(LocalPointerIconService provides icons, LocalEscapes provides escapes) {
                    Box(
                        Modifier.size(300.dp).background(Color.Black).testTag("view").pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.isConsumed } && event.type in listOf(PointerEventType.Press, PointerEventType.Scroll)) said += "view ${event.type}"
                                }
                            }
                        },
                    ) { SketchHandle(handle, actions) }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.view() = onNodeWithTag("view")

    @Test
    fun aDragSaysThePointersPlaceOnTheViewWhileTheHandleGoesAlong() {
        for (of in listOf(SketchHandle.Whole(Offset(150f, 150f)), SketchHandle.Edge(Offset(150f, 150f), Offset(3f, 4f)))) shown(of) {
            view().performMouseInput {
                moveTo(Offset(152f, 151f))
                press()
                moveTo(Offset(170f, 160f))
                moveTo(Offset(220f, 90f))
                release()
            }
            assertEquals(listOf("drag 152,151 170,160", "drag 152,151 220,90", "drop"), said.filterIndexed { index, it -> it != said.getOrNull(index - 1) }, "$of")
        }
    }

    @Test
    fun aClickAndTheOtherButtonsAreTheViews() = shown(SketchHandle.Whole(Offset(150f, 150f))) {
        view().performMouseInput {
            moveTo(Offset(150f, 150f))
            press()
            moveBy(Offset(2f, 0f))
            release()
            press(MouseButton.Secondary)
            release(MouseButton.Secondary)
            scroll(1f)
        }
        assertEquals(listOf("press 152,150", "view Press", "view Scroll"), said)
    }

    @Test
    fun escapePutsItBackAndTheRestOfTheDragIsNothing() = shown(SketchHandle.Whole(Offset(150f, 150f))) {
        view().performMouseInput {
            moveTo(Offset(150f, 150f))
            press()
            moveTo(Offset(200f, 150f))
        }
        said.clear()
        runOnIdle { escapes.escape() }
        view().performMouseInput {
            moveTo(Offset(210f, 150f))
            release()
        }
        assertEquals(listOf("back"), said)
    }

    @Test
    fun aHandleTakenAwayInADragPutsItBack() = shown(SketchHandle.Edge(Offset(150f, 150f), Offset(1f, 0f), 200f)) {
        view().performMouseInput {
            moveTo(Offset(150f, 150f))
            press()
            moveTo(Offset(150f, 180f))
        }
        // Too short now: it stays to the end of the drag, and is gone after it.
        runOnIdle { handle = SketchHandle.Edge(Offset(150f, 180f), Offset(1f, 0f), 10f) }
        view().performMouseInput { moveTo(Offset(150f, 190f)) }
        view().performMouseInput { release() }
        assertEquals("drop", said.last())
        said.clear()
        view().performMouseInput {
            press()
            release()
        }
        assertEquals(listOf("view Press"), said)
    }

    @Test
    fun thePointerShowsTheNearestOfFourArrowsAcrossTheEdge() {
        fun along(degrees: Double) = Offset(cos(degrees * PI / 180).toFloat(), sin(degrees * PI / 180).toFloat())
        val ways = listOf(0.0 to Resizes.UpDown, 22.0 to Resizes.UpDown, 23.0 to Resizes.Rising, 45.0 to Resizes.Rising, 67.0 to Resizes.Rising, 68.0 to Resizes.Across, 90.0 to Resizes.Across, 113.0 to Resizes.Falling, 135.0 to Resizes.Falling, 158.0 to Resizes.UpDown)
        for ((degrees, way) in ways) for (turned in listOf(degrees, degrees + 180, degrees - 180)) assertEquals(way, Resizes.across(along(turned)), "$turned")
        shown(SketchHandle.Edge(Offset(150f, 150f), along(45.0))) {
            view().performMouseInput { moveTo(Offset(150f, 150f)) }
            waitForIdle()
            assertEquals(Resizes.Rising.pointer, pointer)
            view().performMouseInput { moveTo(Offset(20f, 20f)) }
            waitForIdle()
            assertNotEquals(Resizes.Rising.pointer, pointer)
        }
    }

    @Test
    fun theBarLiesOnTheEdgeAtItsOwnAngle() = shown(SketchHandle.Edge(Offset(150f, 150f), Offset(-1f, -1f))) {
        val pixels = view().captureToImage().toPixelMap()
        assertNotEquals(Color.Black, pixels[156, 156])
        assertNotEquals(Color.Black, pixels[144, 144])
        assertEquals(Color.Black, pixels[156, 144])
        assertEquals(Color.Black, pixels[144, 156])
    }
}
