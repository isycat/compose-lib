package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Which way an edge or a corner sizes something, which says the arrows the pointer shows over it: never the hand. */
@Stable
public enum class Resizes {
    /** An edge at a side: ↔. */
    Across,

    /** An edge above or below: ↕. */
    UpDown,

    /** The corner at the bottom right, or at the top left: ⤡. */
    Falling,

    /** The corner at the bottom left, or at the top right: ⤢. */
    Rising;

    /** The system's own arrows for it. */
    public val pointer: PointerIcon get() = resizePointer(this)

    public companion object {
        /** The arrows straight across an edge that runs [along] on the screen, as near as one of the four comes to it. */
        public fun across(along: Offset): Resizes {
            // Square to it, and down the screen is on: 45 degrees fall to the right.
            val turned = atan2(along.x, -along.y) / (PI / 4)
            return when (turned.roundToInt().mod(4)) {
                0 -> Across
                1 -> Falling
                2 -> UpDown
                else -> Rising
            }
        }
    }
}

internal expect fun resizePointer(way: Resizes): PointerIcon

/**
 * The pointer's arrows over what sizes something, and as long as it is [held], wherever the drag goes. For an edge that
 * takes its drag in a way of its own, last of its modifiers, so that the drag's places stay as they are; every other is [resizes].
 */
public fun Modifier.resizeArrows(way: Resizes, held: Boolean = false): Modifier = this then Reach(held) then Modifier.pointerHoverIcon(way.pointer, overrideDescendants = true)

/**
 * While [held] the arrows reach over the whole window, so that the pointer does not leave them where the size has come to
 * its limit. An element that is equal to the last measures nothing again: else each move would be told again, for ever.
 */
private data class Reach(private val held: Boolean) : ModifierNodeElement<ReachNode>() {
    override fun create() = ReachNode(held)
    override fun update(node: ReachNode) { node.held = held }
    override fun InspectorInfo.inspectableProperties() { name = "resizeArrows" }
}

private class ReachNode(var held: Boolean) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        if (!held || !constraints.hasFixedWidth || !constraints.hasFixedHeight) {
            val edge = measurable.measure(constraints)
            return layout(edge.width, edge.height) { edge.place(0, 0) }
        }
        val edge = measurable.measure(Constraints.fixed(constraints.maxWidth.coerceAtMost(REACH) + 2 * REACH, constraints.maxHeight.coerceAtMost(REACH) + 2 * REACH))
        return layout(constraints.maxWidth, constraints.maxHeight) { edge.place(-REACH, -REACH) }
    }
}

/**
 * An edge or a corner that sizes something: its arrows, its drag and its double press, which is [onReset]. [onDrag] hears
 * how far it went from where it was taken hold of, once that is more than a hand's shake; [first] is true with the first of
 * a drag. Give it a size of its own before, and draw what it shows before too.
 */
@Composable
public fun Modifier.resizes(way: Resizes, onReset: (() -> Unit)? = null, onDrag: (first: Boolean, by: DpOffset) -> Unit): Modifier = resizes(way, remember { EdgeLight() }, onReset, onDrag)

/** [resizes] which tells [light] what the pointer does with it. Several strips that size the same edge share one. */
@Composable
internal fun Modifier.resizes(way: Resizes, light: EdgeLight, onReset: (() -> Unit)? = null, onDrag: (first: Boolean, by: DpOffset) -> Unit): Modifier {
    var held by remember { mutableStateOf(false) }
    val drags by rememberUpdatedState(onDrag)
    val resets by rememberUpdatedState(onReset)
    return hoverable(light.source).pointerInput(Unit) { detectTapGestures(onDoubleTap = { resets?.invoke() }) }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                held = true
                light.held = true
                try {
                    var by = Offset.Zero
                    var begun = false
                    drag(down.id) {
                        by += it.positionChange()
                        if (!begun && by.getDistance() < STILL.toPx()) return@drag
                        it.consume()
                        drags(!begun, DpOffset(by.x.toDp(), by.y.toDp()))
                        begun = true
                    }
                } finally {
                    held = false
                    light.held = false
                }
            }
        }
        .resizeArrows(way, held)
}

/** What the pointer does with an edge that sizes something: whether it is over it, or drags it. */
@Stable
internal class EdgeLight {
    val source = MutableInteractionSource()
    var held: Boolean by mutableStateOf(false)
}

/** The line of an edge that [light] is told of: there at once under the pointer, and stronger while it is dragged. */
@Composable
internal fun EdgeLine(light: EdgeLight, modifier: Modifier) {
    val pointed by light.source.collectIsHoveredAsState()
    if (pointed || light.held) Box(modifier.background(Ditto.colors.primary.copy(alpha = if (light.held) 0.95f else 0.72f), RoundedCornerShape(1.dp)))
}

/** Hears how far a drag has gone since the press, once that is [STILL]. */
internal suspend fun PointerInputScope.dragged(onDrag: PointerInputScope.(first: Boolean, by: Offset) -> Unit): Unit = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var by = Offset.Zero
    var begun = false
    drag(down.id) {
        by += it.positionChange()
        if (!begun && by.getDistance() < STILL.toPx()) return@drag
        it.consume()
        this@dragged.onDrag(!begun, by)
        begun = true
    }
}

/** How far a press on an edge moves before it sizes anything, so that a double press stays one. */
private val STILL = 3.dp

/** Further than any window goes, in pixels. */
private const val REACH = 10_000
