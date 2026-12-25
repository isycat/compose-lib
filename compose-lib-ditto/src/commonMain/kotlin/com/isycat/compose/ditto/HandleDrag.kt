package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/** What a drag's number steps by: round ones for the zoom, ten times larger with Ctrl, none with Shift. */
public enum class Steps { Round, Large, None }

/** A handle being dragged: how far its [part] has gone since it was taken. */
@Stable
public class HandleDrag(
    public val handle: Handle,
    public val part: HandlePart,
    /** How far the thing has moved. */
    public val by: Vec3,
    /** How far along the arrow held, which is what a [FaceArrow]'s size grows by. */
    public val along: Double,
    /** How far round the ring held, in degrees, in steps already. */
    public val turned: Double,
    /** How many times its size, by a [ScaleHandle]. Never nought. */
    public val scaled: Double,
    public val steps: Steps,
    /** How much of the model a pixel is where the handle stands: for [stepFor]. */
    public val unitsPerPixel: Double,
    /** The pointer, on the view. */
    public val pointer: Offset,
) {
    /**
     * [value] on the round step for the zoom and the keys held. Give it the number itself, not how far it has come,
     * so that it is the number that ends up round.
     */
    public fun rounded(value: Double): Double = if (steps == Steps.None) value else stepFor(unitsPerPixel, steps).let { step -> tidy((value / step).roundToLong(), step) }
}

/** The finest of 1, 2 and 5 times a power of ten that is 4 pixels or more; ten times that for [Steps.Large]. */
public fun stepFor(unitsPerPixel: Double, steps: Steps = Steps.Round): Double {
    val least = unitsPerPixel * 4
    val ten = floor(log10(least)).toInt()
    val round = listOf(1, 2, 5, 10).first { it * 10.0.pow(ten) >= least * (1 - 1e-9) }
    return round * 10.0.pow(if (steps == Steps.Large) ten + 1 else ten)
}

/** [count] times [step] without the dust of a division by ten. */
private fun tidy(count: Long, step: Double): Double = if (step >= 1) count * step else count / (1 / step).roundToLong().toDouble()

/** What the view does as its handles are used. */
public interface HandleActions {
    /** A part was taken hold of and is dragged: show it, without an undo step. */
    public fun onDrag(drag: HandleDrag)

    /** Let go: one undo step. */
    public fun onDrop(drag: HandleDrag)

    /** Escape: as it was before. */
    public fun onBack(handle: Handle)

    /** Pressed and let go without a drag: opens its size to type. */
    public fun onPress(handle: Handle, part: HandlePart) {}
}

/**
 * Draws [handles] over a view and drags them, before the view's own presses. [sight] is read as they are drawn, so that a
 * turn of the view only draws them again; null shows none. [nearOnly] shows a [FaceArrow] only near the pointer.
 */
@Composable
public fun Modifier.handles(handles: List<Handle>, sight: () -> Sight?, actions: HandleActions, nearOnly: Boolean = false): Modifier {
    val inks = handleInks()
    val shown by rememberUpdatedState(handles)
    val seen by rememberUpdatedState(sight)
    val does by rememberUpdatedState(actions)
    val escapes = LocalEscapes.current
    // The key of the handle and its part, rather than the handle: a drag makes new ones as the thing moves.
    var lit by remember { mutableStateOf<Pair<Any, HandlePart>?>(null) }
    var pointer by remember { mutableStateOf<Offset?>(null) }
    var held by remember { mutableStateOf(false) }
    val marks = marksOf(handles)

    val dragging = Modifier.pointerInput(inks) {
        fun under(point: Offset): Pair<Handle, HandlePart>? {
            val now = seen() ?: return null
            return handleAt(shown, now, point)
        }
        awaitEachGesture {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.first()
            if (event.type == PointerEventType.Exit) {
                pointer = null
                lit = null
                return@awaitEachGesture
            }
            pointer = change.position
            if (event.type != PointerEventType.Press) {
                if (event.changes.none { it.pressed }) lit = under(change.position)?.let { (handle, part) -> handle.key to part }
                return@awaitEachGesture
            }
            if (change.isConsumed || change.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) return@awaitEachGesture
            val (handle, part) = under(change.position) ?: return@awaitEachGesture
            val from = checkNotNull(seen())
            change.consume()
            lit = handle.key to part
            held = true
            val drag = Dragging(handle, part, from, change.position, LENGTH.toPx())
            var last: HandleDrag? = null
            var over = false
            val back = {
                over = true
                does.onBack(handle)
            }
            try {
                while (true) {
                    val next = awaitPointerEvent(PointerEventPass.Initial)
                    val moved = next.changes.firstOrNull { it.id == change.id } ?: break
                    if (moved.isConsumed) break
                    moved.consume()
                    val far = (moved.position - change.position).getDistance() > DEAD_ZONE.toPx()
                    if (last == null && far && !over) escapes.add(back)
                    if (!over && (last != null || far)) last = drag.to(moved.position, stepsOf(next)).also(if (moved.pressed) does::onDrag else does::onDrop)
                    if (!moved.pressed) {
                        if (last == null) does.onPress(handle, part)
                        over = true
                        break
                    }
                }
            } finally {
                escapes.remove(back)
                held = false
                if (!over && last != null) does.onBack(handle)
                if (change.type == PointerType.Touch) lit = null
            }
        }
    }
    // While one is held the others stay as they were.
    val near = remember { arrayOfNulls<Offset>(1) }
    return this then dragging then Modifier.drawWithContent {
        drawContent()
        val now = sight() ?: return@drawWithContent
        if (!held) near[0] = pointer
        for (handle in handles) for (part in drawn(handle, now, inks).sortedByDescending { it.depth }) {
            val on = lit == handle.key to part.part
            val seenBy = if (nearOnly && handle is FaceArrow && !on) nearness(near[0]?.let(part::distanceTo) ?: Float.MAX_VALUE) else 1f
            if (seenBy == 0f) continue
            draw(part, on, seenBy)
            marks(handle, part, seenBy)
        }
    }
}

@Composable
private fun handleInks(): HandleInks = Ditto.colors.let { colors -> remember(colors) { HandleInks(HandleAxes, colors.onSurface, colors.primary, colors.tertiary) } }

/** What draws the icons beside a [FaceArrow]'s head: a lock, and what it keeps. */
@Composable
private fun marksOf(handles: List<Handle>): DrawScope.(Handle, Drawn, alpha: Float) -> Unit {
    val ink = Ditto.colors.onSurface
    val lock = rememberVectorPainter(DittoIcons.Lock)
    val kept = handles.filterIsInstance<FaceArrow>().mapNotNull { it.keeps }.distinct().associateWith { rememberVectorPainter(it) }
    return { handle, part, alpha ->
        if (handle is FaceArrow) {
            if (handle.locked) mark(lock, besideHead(part, left = false), ink, alpha)
            handle.keeps?.let { mark(kept.getValue(it), besideHead(part, left = true), ink, alpha) }
        }
    }
}

/**
 * Draws [handles] as the modifier `handles` does, with the part in [lit], a handle's key and its part, lit. For a view that
 * has its own way with the pointer: it asks [handleAt] what is under it.
 */
@Composable
public fun Modifier.showsHandles(handles: List<Handle>, sight: () -> Sight?, lit: Pair<Any, HandlePart>? = null): Modifier {
    val inks = handleInks()
    val marks = marksOf(handles)
    return this then Modifier.drawWithContent {
        drawContent()
        val now = sight() ?: return@drawWithContent
        for (handle in handles) for (part in drawn(handle, now, inks).sortedByDescending { it.depth }) {
            draw(part, lit == handle.key to part.part, 1f)
            marks(handle, part, 1f)
        }
    }
}

/** The part of [handles] that a press at [point] takes hold of, as [sight] shows them; null where there is none. */
public fun Density.handleAt(handles: List<Handle>, sight: Sight, point: Offset): Pair<Handle, HandlePart>? =
    partAt(handles.flatMap { drawn(it, sight, NoInks) }, point, sight)?.let { it.handle to checkNotNull(it.part) }

private val NoInks = HandleInks(List(3) { Color.Unspecified }, Color.Unspecified, Color.Unspecified, Color.Unspecified)

private fun stepsOf(event: PointerEvent) = when {
    event.keyboardModifiers.isShiftPressed -> Steps.None
    event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed -> Steps.Large
    else -> Steps.Round
}

/** Whole within 56 of the pointer, gone by 150. */
private fun DrawScope.nearness(distance: Float): Float {
    val share = ((NEAR_GONE.toPx() - distance) / (NEAR_GONE - NEAR_FULL).toPx()).coerceIn(0f, 1f)
    return share * share * (3 - 2 * share)
}

/** An icon beside an arrow's head, with the arrow's own black edge. */
private fun DrawScope.mark(icon: Painter, middle: Offset, color: Color, alpha: Float) {
    val side = MARK.toPx()
    val rim = 1.dp.toPx()
    fun at(by: Offset, ink: Color) = translate(middle.x - side / 2 + by.x, middle.y - side / 2 + by.y) { with(icon) { draw(Size(side, side), alpha, ColorFilter.tint(ink)) } }
    for (by in listOf(Offset(rim, 0f), Offset(-rim, 0f), Offset(0f, rim), Offset(0f, -rim))) at(by, Color.Black)
    at(Offset.Zero, color)
}

/**
 * [part] of [handle] taken at [press], in the view as it was then: what the pointer elsewhere makes of it. An axis or a
 * plane follows the pointer exactly, in perspective too.
 */
internal class Dragging(private val handle: Handle, private val part: HandlePart, private val sight: Sight, private val press: Offset, private val length: Float) {
    private val unit = unitsPerPixel(sight, handle.at) ?: 1.0
    private val turn = sight.turn
    private val turnsAbout = if (part is HandlePart.Ring) handle.axes[part.axis] else turn.facing.takeIf { handle is RotateRings }
    private var angle = 0.0
    private var before = turnsAbout?.let { angleAt(press, it) }

    fun to(pointer: Offset, steps: Steps): HandleDrag {
        val far = if (part is HandlePart.Arrow) along(handle.axes[part.axis], pointer) else 0.0
        val across = when {
            turnsAbout != null -> Vec3.Zero
            part is HandlePart.Arrow -> handle.axes[part.axis] * far
            part is HandlePart.Square -> across(handle.axes[part.normal], pointer)
            else -> across(turn.facing, pointer)
        }
        if (turnsAbout != null) turnTo(pointer, turnsAbout)
        val scaling = handle is ScaleHandle
        val scaled = when {
            !scaling -> 1.0
            // Its ball stays under the pointer.
            part is HandlePart.Arrow -> 1 + far / (length * unit)
            else -> 1 + ((pointer - press).x - (pointer - press).y) / length.toDouble()
        }
        return HandleDrag(
            handle, part, if (scaling) Vec3.Zero else across, far, if (turnsAbout != null) steppedAngle(steps) else 0.0,
            scaled.coerceAtLeast(LEAST_SCALE), steps, unit, pointer,
        )
    }

    private fun along(way: Vec3, pointer: Offset): Double {
        val from = nearest(sight.ray(press), handle.at, way)
        val to = nearest(sight.ray(pointer), handle.at, way)
        return if (from == null || to == null) 0.0 else to - from
    }

    private fun across(normal: Vec3, pointer: Offset): Vec3 {
        val from = meets(sight.ray(press), handle.at, normal)
        val to = meets(sight.ray(pointer), handle.at, normal)
        return if (from == null || to == null) Vec3.Zero else to - from
    }

    /** Followed a little at a time, so that it may go round more than once. */
    private fun turnTo(pointer: Offset, axis: Vec3) {
        val now = angleAt(pointer, axis) ?: return
        val step = now - (before ?: now)
        angle += step - 360 * (step / 360).roundToLong()
        before = now
    }

    /** Where the pointer is round [axis], in degrees; on a ring seen edge on, by how far along it the pointer is. */
    private fun angleAt(point: Offset, axis: Vec3): Double? {
        val u = (axis cross axis.leastAxis).unit
        val v = axis cross u
        val facing = axis dot turn.facing
        if (abs(facing) < RING_EDGE_ON) {
            val by = (axis cross turn.facing).unit
            val foot = sight.at(handle.at) ?: return null
            val aside = (point - foot).let { turn.right * it.x.toDouble() - turn.up * it.y.toDouble() }
            // The side of the ring nearer the eye is the one held.
            return -(aside dot by) / (length * RING_SHARE) * 180 / PI
        }
        val out = (meets(sight.ray(point), handle.at, axis) ?: return null) - handle.at
        return atan2(out dot v, out dot u) * 180 / PI
    }

    private fun steppedAngle(steps: Steps): Double = when (steps) {
        Steps.Round -> (angle / 5).roundToLong() * 5.0
        Steps.Large -> (angle / 15).roundToLong() * 15.0
        Steps.None -> (angle * 10).roundToLong() / 10.0
    }
}

private const val RING_EDGE_ON = 0.1
private const val LEAST_SCALE = 0.01
private val DEAD_ZONE = 4.dp
private val NEAR_FULL = 56.dp
private val NEAR_GONE = 150.dp
