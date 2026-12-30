package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Drawn things on a canvas that is always there, as a board is, with no sketch to open first: the canvas keeps all that is not theirs. */
@OptIn(ExperimentalTestApi::class)
class SketchOnCanvasTest {
    private val heard = mutableListOf<String>()
    private var typed by mutableStateOf("")

    private fun hears() = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.isConsumed } && event.type in listOf(PointerEventType.Press, PointerEventType.Scroll)) heard += "canvas ${event.type}"
            }
        }
    }

    /** The canvas is what the parts stand in, or lies [below] them as one of its own. */
    private fun canvas(below: Boolean, typing: Boolean = false, test: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runComposeUiTest {
        heard.clear()
        typed = ""
        val from = Offset(50f, 150f)
        val to = Offset(250f, 150f)
        val middle = Offset(150f, 150f)
        setContent {
            DittoTheme(touch = false, reduceMotion = true) {
                Box(Modifier.size(300.dp).testTag("all").then(if (below) Modifier else hears())) {
                    val colors = Ditto.colors
                    Canvas(Modifier.fillMaxSize().then(if (below) hears() else Modifier)) {
                        sketchCurve(listOf(from, to), colors, SketchState.FREE, picked = true)
                        sketchPoint(from, colors, SketchState.FREE)
                        sketchSnap(to, SketchSnap.POINT, colors)
                    }
                    if (!typing) SketchHandle(SketchHandle.Edge(middle, to - from, 200f), object : SketchHandleActions {
                        override fun onDrag(from: Offset, to: Offset) { heard += "drag" }
                        override fun onDrop() { heard += "drop" }
                        override fun onBack() { heard += "back" }
                    })
                    SketchMarks(listOf(SketchMark(1, SketchConstraintKind.LEVEL, middle, "Level")), { _, _ -> }) { _, _ -> heard += "mark" }
                    SketchSizes(
                        listOf(SketchSize.Span(from, to, Offset(0f, 1f), "200 mm", key = if (typing) null else "a")), if (typing) null else SketchSizeActions(onOpen = { heard += "size" }),
                        typed = if (typing) 0 else null,
                    ) {
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focus.requestFocus() }
                        OnModelText(typed, { typed = it }, "Size", Modifier.focusRequester(focus), live = true)
                    }
                }
            }
        }
        test()
    }

    @Test
    fun theCanvasHearsAllThatIsNotTheirs() {
        for (below in listOf(false, true)) canvas(below) {
            fun at(what: String, x: Float, y: Float, vararg says: String, scroll: Boolean = false, button: MouseButton = MouseButton.Primary) {
                heard.clear()
                onNodeWithTag("all").performMouseInput {
                    moveTo(Offset(x, y))
                    if (scroll) scroll(1f) else { press(button); release(button) }
                }
                assertEquals(says.toList(), heard, "$what, canvas below $below")
            }
            at("nothing there", 20f, 20f, "canvas Press")
            at("the line itself", 80f, 150f, "canvas Press")
            at("its end", 50f, 150f, "canvas Press")
            at("the wheel over nothing", 20f, 20f, "canvas Scroll", scroll = true)
            // Beside it, they keep all that comes on them.
            if (below) return@canvas
            at("the bar", 150f, 150f)
            at("the wheel over the bar", 150f, 150f, "canvas Scroll", scroll = true)
            at("another button on the bar", 150f, 150f, "canvas Press", button = MouseButton.Secondary)
            at("the wheel over a mark", 165f, 133f, "canvas Scroll", scroll = true)
            at("a mark", 165f, 133f, "mark")
            at("a size", 150f, 178f, "size")
            at("another button on a size", 150f, 178f, "canvas Press", button = MouseButton.Secondary)
            at("the wheel over a size", 150f, 178f, "canvas Scroll", scroll = true)
        }
    }

    @Test
    fun aSizeIsTypedWhereItIsDrawn() = canvas(below = false, typing = true) {
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("40")
        waitForIdle()
        assertEquals("40", typed)
        onNodeWithText("40").assertExists()
    }
}
