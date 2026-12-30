package com.isycat.compose.ditto

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/*
 * Drawn lines over any view, as dittoCAD's sketches look: curves, points and what a tool would draw next, all in the view's
 * pixels. Nothing here knows of a sketch that is open: a canvas that is always there, as a board, draws them alike.
 * Its [SketchMarks], [SketchSizes] and [SketchHandle] stand inside the element that hears the canvas's pointer, not beside it:
 * the wheel and the buttons they have no use for then go on to the canvas.
 * Who draws it owns the canvas and keeps this order: the box to pick in, the axes, the regions, the curves, the texts, the
 * points, the ways to go, the preview with its snap mark, and the piece that would be trimmed.
 */

/** How far a part of a sketch is held. */
public enum class SketchState {
    /** It can still move. */
    FREE,

    /** Its constraints hold it where it is. */
    DEFINED,

    /** Its constraints can't all hold. */
    CONFLICT,
}

/** What the next point of a drawing tool lands on. */
public enum class SketchSnap { POINT, MIDDLE, CURVE }

/** A curve, or an outline of a text, along [points]. One for [construction] is dashed; one picked, or [hovered], is bold. */
public fun DrawScope.sketchCurve(
    points: List<Offset>, colors: DittoColors, state: SketchState, picked: Boolean = false, hovered: Boolean = false, construction: Boolean = false,
) {
    polyline(points, colors.sketch(state, picked), (if (picked || hovered) BOLD else STROKE).toPx(), construction)
}

/** A curve of another sketch, there to see and not to edit. */
public fun DrawScope.sketchFaded(points: List<Offset>, colors: DittoColors, construction: Boolean = false) {
    polyline(points, colors.onSurface.copy(alpha = FADED), STROKE.toPx(), construction)
}

/** A point. Only one [hovered] is larger. */
public fun DrawScope.sketchPoint(at: Offset, colors: DittoColors, state: SketchState, picked: Boolean = false, hovered: Boolean = false) {
    drawCircle(colors.sketch(state, picked), (if (hovered) DOT_HOVERED else DOT).toPx(), at)
}

/** The area within [loops], its holes among them: filled where it is [picked], or faintly where it is only under the pointer. */
public fun DrawScope.sketchRegion(loops: List<List<Offset>>, colors: DittoColors, picked: Boolean) {
    val fill = Path()
    for (loop in loops) {
        if (loop.size <= 2) continue
        fill.moveTo(loop.first().x, loop.first().y)
        for (corner in loop.drop(1)) fill.lineTo(corner.x, corner.y)
        fill.close()
    }
    fill.fillType = PathFillType.EvenOdd
    drawPath(fill, colors.sketchPicked.copy(alpha = if (picked) REGION_PICKED else REGION_HOVERED))
}

/** One of the sketch's own axes, between two places far outside the view. */
public fun DrawScope.sketchAxis(from: Offset, to: Offset, colors: DittoColors) {
    drawLine(colors.outline, from, to, AXIS.toPx(), pathEffect = dashes())
}

/** The box drawn to pick in: solid while it takes what it holds, dashed while it takes what it is [crossing] too. */
public fun DrawScope.sketchBox(from: Offset, to: Offset, colors: DittoColors, crossing: Boolean) {
    val topLeft = Offset(minOf(from.x, to.x), minOf(from.y, to.y))
    val size = Size(abs(to.x - from.x), abs(to.y - from.y))
    drawRect(colors.sketchPicked.copy(alpha = BOX_FILL), topLeft, size)
    drawRect(colors.sketchPicked, topLeft, size, style = Stroke(STROKE.toPx(), pathEffect = if (crossing) dashes() else null))
}

/** A double-headed arrow through the free point [at], along a way it can go: [way] is its direction, of any length. */
public fun DrawScope.sketchWay(at: Offset, way: Offset, colors: DittoColors) {
    val length = way.getDistance().takeIf { it > 0f } ?: return
    val along = way / length
    val across = Offset(-along.y, along.x)
    val reach = WAY_ARROW.toPx()
    val head = WAY_HEAD.toPx()
    val width = STROKE.toPx()
    for (side in listOf(1f, -1f)) {
        val tip = at + along * (reach * side)
        drawLine(colors.primary, at + along * (DOT_HOVERED.toPx() * side), tip, width)
        drawLine(colors.primary, tip, tip - along * (head * side) + across * head, width)
        drawLine(colors.primary, tip, tip - along * (head * side) - across * head, width)
    }
}

/** What the tool would draw next. A [ghost] only leads the eye, as the circle does that an arc will lie on. */
public fun DrawScope.sketchPreview(points: List<Offset>, colors: DittoColors, ghost: Boolean = false) {
    val colour = if (ghost) colors.primary.copy(alpha = GHOST) else colors.primary
    if (points.size == 2) {
        drawLine(colour, points[0], points[1], STROKE.toPx(), pathEffect = dashes())
    } else {
        polyline(points, colour, STROKE.toPx(), dashed = true)
    }
}

/** Where the next point lands: a ring round a point, a triangle on a line's middle, a diamond on a curve. */
public fun DrawScope.sketchSnap(at: Offset, on: SketchSnap, colors: DittoColors) {
    val r = SNAP.toPx()
    val style = Stroke(STROKE.toPx())
    val corners = when (on) {
        SketchSnap.POINT -> return drawCircle(colors.primary, r, at, style = style)
        SketchSnap.MIDDLE -> listOf(Offset(0f, -r), Offset(r, r), Offset(-r, r))
        SketchSnap.CURVE -> listOf(Offset(0f, -r), Offset(r, 0f), Offset(0f, r), Offset(-r, 0f))
    }
    val mark = Path().apply {
        moveTo(at.x + corners[0].x, at.y + corners[0].y)
        for (corner in corners.drop(1)) lineTo(at.x + corner.x, at.y + corner.y)
        close()
    }
    drawPath(mark, colors.primary, style = style)
}

/** The piece that a click with the trim tool would take. */
public fun DrawScope.sketchTrimmed(points: List<Offset>, colors: DittoColors): Unit = polyline(points, colors.error, BOLD.toPx())

private fun DittoColors.sketch(state: SketchState, isPicked: Boolean): Color = when {
    isPicked -> sketchPicked
    state == SketchState.CONFLICT -> error
    state == SketchState.FREE -> primary
    else -> onSurface
}

private fun DrawScope.dashes() = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx()))

private fun DrawScope.polyline(points: List<Offset>, colour: Color, width: Float, dashed: Boolean = false) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (point in points.drop(1)) lineTo(point.x, point.y)
    }
    drawPath(path, colour, style = Stroke(width, pathEffect = if (dashed) dashes() else null))
}

private val STROKE = 1.5.dp
private val BOLD = 2.5.dp
private val AXIS = 1.dp
private val DOT = 3.dp
private val DOT_HOVERED = 5.dp
private val DASH = 5.dp
private val SNAP = 7.dp

// How far from its point an arrow of a way to go reaches, and how long its head's strokes are, along and across.
private val WAY_ARROW = 16.dp
private val WAY_HEAD = 4.dp

private const val REGION_PICKED = 0.35f
private const val REGION_HOVERED = 0.15f
private const val BOX_FILL = 0.08f
private const val GHOST = 0.35f
private const val FADED = 0.3f
