package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2

/** What moves the drawn things that are chosen, where it stands on the view, in pixels. A chosen point has its [sketchWay]s instead. */
@Immutable
public sealed interface SketchHandle {
    /** The middle of it. */
    public val at: Offset

    /**
     * One edge, of a line or a curve: a small bar on the middle of it, [at], where it runs [along] on the screen, in either
     * direction and of any length. The pointer over it shows the arrows across it, as [Resizes.across]. With an edge of a
     * [length] on the screen that leaves no room between its ends for the bar there is none, and the edge itself is dragged.
     */
    public data class Edge(override val at: Offset, val along: Offset, val length: Float = Float.POSITIVE_INFINITY) : SketchHandle

    /** A whole shape, or several things: four arrows at the middle of all that is chosen. */
    public data class Whole(override val at: Offset) : SketchHandle
}

/** What a [SketchHandle] does. Every place is the pointer's on the view, in pixels. */
@Stable
public interface SketchHandleActions {
    /** Dragged [from] where it was pressed [to] where the pointer is now: what is chosen goes that far, or as far as it can. */
    public fun onDrag(from: Offset, to: Offset)

    /** Let go: what it moved is one step to undo. */
    public fun onDrop()

    /** Escape, or a drag that was taken away: all goes back to where it was. */
    public fun onBack()

    /** Pressed and let go without a drag, which is a click on what lies under it, a second one of a double click too. */
    public fun onPress(at: Offset, modifiers: PointerKeyboardModifiers) {}
}

/**
 * The [handle] of what is chosen, over what is drawn and under its [SketchMarks] and [SketchSizes], so that those stay to be
 * read and pressed: draw it before them. Show none while a tool draws, a constraint waits for its picks or a size is typed,
 * nor where nothing chosen can move. Only the main button is its own: every other press and the wheel go on to the view
 * it stands in.
 */
@Composable
public fun SketchHandle(handle: SketchHandle, actions: SketchHandleActions) {
    val does by rememberUpdatedState(actions)
    val escapes = LocalEscapes.current
    val density = LocalDensity.current
    val primary = Ditto.colors.primary
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    var held by remember { mutableStateOf(false) }
    val places = remember { arrayOfNulls<LayoutCoordinates>(2) }
    val edge = handle as? SketchHandle.Edge
    // One that is held stays however short its edge becomes, or the drag would end with it.
    if (edge != null && !held && edge.length < with(density) { SHORTEST.toPx() }) return
    val color = if (pointed || held) Color.White else primary
    val (wide, high) = if (edge != null) BAR + REACH * 2 to BAR_WIDTH + REACH * 2 else (ARROW + REACH / 2) * 2 to (ARROW + REACH / 2) * 2
    Box(Modifier.fillMaxSize().onPlaced { places[0] = it }) {
        val stood = Modifier.graphicsLayer {
            translationX = handle.at.x - size.width / 2
            translationY = handle.at.y - size.height / 2
            rotationZ = edge?.along?.let { atan2(it.y, it.x) * 180 / PI.toFloat() } ?: 0f
        }.size(wide, high)
        val pressed = Modifier.onPlaced { places[1] = it }.hoverable(source).pointerInput(Unit) {
            // The handle goes along with the drag, so its own places say nothing: the view's do.
            fun onView(point: Offset): Offset {
                val (view, here) = places
                return if (view == null || here == null) point else view.localPositionOf(here, point)
            }
            awaitEachGesture {
                val event = awaitPointerEvent()
                val down = event.changes.first()
                if (event.type != PointerEventType.Press || down.isConsumed || down.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) return@awaitEachGesture
                down.consume()
                val from = onView(down.position)
                var begun = false
                var over = false
                val back = {
                    over = true
                    does.onBack()
                }
                held = true
                try {
                    while (true) {
                        val next = awaitPointerEvent()
                        val moved = next.changes.firstOrNull { it.id == down.id } ?: break
                        if (moved.isConsumed) break
                        moved.consume()
                        val to = onView(moved.position)
                        if (!begun && !over && (to - from).getDistance() > DEAD_ZONE.toPx()) {
                            begun = true
                            escapes.add(back)
                        }
                        if (begun && !over) does.onDrag(from, to)
                        if (moved.pressed) continue
                        if (!over) if (begun) does.onDrop() else does.onPress(to, next.keyboardModifiers)
                        over = true
                        break
                    }
                } finally {
                    escapes.remove(back)
                    held = false
                    if (begun && !over) does.onBack()
                }
            }
        }
        val arrows = if (edge != null) Modifier.resizeArrows(Resizes.across(edge.along), held) else Modifier
        Box(stood.drawBehind { if (edge != null) bar(color) else fourArrows(color) }.then(pressed).then(arrows))
    }
}

/** The bar on an edge, lying level: with a black edge a pixel wide, so that it reads on any ground. */
private fun DrawScope.bar(color: Color) {
    val half = Offset((BAR - BAR_WIDTH).toPx() / 2, 0f)
    drawLine(Color.Black, center - half, center + half, (BAR_WIDTH + RIM * 2).toPx(), StrokeCap.Round)
    drawLine(color, center - half, center + half, BAR_WIDTH.toPx(), StrokeCap.Round)
}

/** Four arrows out of one middle, each as far as a chosen point's [sketchWay] reaches. */
private fun DrawScope.fourArrows(color: Color) {
    val head = HEAD.toPx()
    for ((ink, width) in listOf(Color.Black to (LINE + RIM * 2).toPx(), color to LINE.toPx())) {
        for (way in listOf(Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f), Offset(0f, -1f))) {
            val tip = center + way * ARROW.toPx()
            val across = Offset(-way.y, way.x) * head
            drawLine(ink, center, tip, width, StrokeCap.Round)
            drawLine(ink, tip, tip - way * head + across, width, StrokeCap.Round)
            drawLine(ink, tip, tip - way * head - across, width, StrokeCap.Round)
        }
    }
}

private val BAR = 26.dp
private val BAR_WIDTH = 6.dp
private val ARROW = 16.dp
private val HEAD = 4.dp
private val LINE = 2.dp
private val RIM = 1.dp

// How far round what is drawn a press still takes it.
private val REACH = 5.dp

// An edge shorter than the bar with what is pressed of the points at both its ends has none.
private val SHORTEST = 52.dp
private val DEAD_ZONE = 4.dp
