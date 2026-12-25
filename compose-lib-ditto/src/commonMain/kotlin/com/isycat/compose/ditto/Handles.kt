package com.isycat.compose.ditto

import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * What a thing on the view is taken hold of by, standing [at] a point of the model, the same size on the screen at any
 * zoom. [key] tells it from the view's others. Shown and dragged by [handles].
 *
 * These are dittoCAD's handles, finished: every size here is its HandleView.kt's.
 */
@Stable
public sealed class Handle(public val key: Any, public val at: Vec3) {
    /** Its axes, each one long. */
    internal abstract val axes: List<Vec3>
}

/**
 * Moves a thing: an arrow along each of its own [axes], a square between each two, and a cube where they meet. Only the
 * axes in [shown] have an arrow (a plane moves along its normal alone); one not in [drags] is drawn but cannot be held, as
 * where a formula gives its place.
 */
@Stable
public class MoveHandle(key: Any, at: Vec3, axes: List<Vec3> = Vec3.XYZ, public val shown: Set<Int> = ALL, public val drags: Set<Int> = shown) : Handle(key, at) {
    override val axes: List<Vec3> = axes.map { it.unit }
}

/** Turns a thing about its own [axes]; or [about] one line that was picked. With a [centre] a ball where they meet turns it as the view faces. */
@Stable
public class RotateRings(key: Any, at: Vec3, axes: List<Vec3> = Vec3.XYZ, public val about: Vec3? = null, public val centre: Boolean) : Handle(key, at) {
    public constructor(key: Any, at: Vec3, axes: List<Vec3> = Vec3.XYZ, about: Vec3? = null) : this(key, at, axes, about, centre = false)

    override val axes: List<Vec3> = if (about == null) axes.map { it.unit } else listOf(about.unit)
}

/** Scales a thing: a ball at the end of each of its own [axes], and one where they meet for all three. */
@Stable
public class ScaleHandle(key: Any, at: Vec3, axes: List<Vec3> = Vec3.XYZ) : Handle(key, at) {
    override val axes: List<Vec3> = axes.map { it.unit }
}

/** The arrow a size is dragged by, standing on the face it moves and pointing [out] of it. */
@Stable
public class FaceArrow(
    key: Any,
    at: Vec3,
    public val out: Vec3,
    /** The face's longest straight edge, which the square at its foot lies along. */
    public val lying: Vec3? = null,
    /** It waits for a press on the model to reach to. */
    public val waiting: Boolean = false,
    /** A locked parameter gives its size: a lock stands at its head. */
    public val locked: Boolean = false,
    /** The icon of the constraint it keeps, at its head's other side. */
    public val keeps: ImageVector? = null,
) : Handle(key, at) {
    override val axes: List<Vec3> = listOf(out.unit)
}

/** The part of a handle that is held or pointed at. */
public sealed interface HandlePart {
    /** An arrow, or a scale handle's ball and shaft, by its axis. A [FaceArrow] is its own, 0. */
    public data class Arrow(public val axis: Int) : HandlePart

    /** The square between the two axes other than [normal]. */
    public data class Square(public val normal: Int) : HandlePart

    public data class Ring(public val axis: Int) : HandlePart

    /** Where the arrows meet. */
    public data object Centre : HandlePart
}

/** One part of a handle as the view shows it, in pixels. */
internal class Drawn(
    val handle: Handle,
    val part: HandlePart?,
    /** How far from the eye: the farthest is drawn first. */
    val depth: Double,
    val color: Color,
    val shaft: Pair<Offset, Offset>? = null,
    val head: List<Offset>? = null,
    /** Filled see-through: a square, a cube's faces, an arrow's foot. */
    val faces: List<List<Offset>> = emptyList(),
    val ring: List<Offset> = emptyList(),
    val ball: Pair<Offset, Float>? = null,
    val alpha: Float = 1f,
    /** Where a face's own arrow points on the screen. */
    val way: Offset = Offset.Zero,
) {
    fun distanceTo(point: Offset): Float = minOf(
        shaft?.let { (from, to) -> toSegment(point, from, head?.first() ?: to) } ?: Float.MAX_VALUE,
        (listOfNotNull(head) + faces).minOfOrNull { if (within(point, it)) 0f else toOutline(point, it) } ?: Float.MAX_VALUE,
        if (ring.isEmpty()) Float.MAX_VALUE else toOutline(point, ring),
        ball?.let { (at, radius) -> ((point - at).getDistance() - radius).coerceAtLeast(0f) } ?: Float.MAX_VALUE,
    )
}

/** The inks a handle is drawn in. */
internal class HandleInks(val axes: List<Color>, val centre: Color, val face: Color, val waiting: Color)

/** [handle]'s parts as [sight] shows them. */
internal fun Density.drawn(handle: Handle, sight: Sight, inks: HandleInks): List<Drawn> {
    val foot = sight.at(handle.at) ?: return emptyList()
    val unit = unitsPerPixel(sight, handle.at) ?: return emptyList()
    val place = Placed(handle, sight, foot, unit)
    return when (handle) {
        is MoveHandle -> arrows(place, inks, handle.shown, handle.drags, ball = false) + squares(place, inks, handle.shown intersect handle.drags) + centre(place, inks, handle.shown == ALL && handle.drags == ALL)
        is ScaleHandle -> arrows(place, inks, ALL, ALL, ball = true) + ball(place, inks)
        is RotateRings -> handle.axes.mapIndexedNotNull { index, axis -> ring(place, index, axis, if (handle.about == null) inks.axes[index] else inks.waiting) } +
            listOfNotNull(if (handle.centre) ball(place, inks) else null)
        is FaceArrow -> listOf(faceArrow(place, handle, if (handle.waiting) inks.waiting else inks.face))
    }
}

/** A [handle] where [sight] shows it: its [foot] on the screen, and how much of the model a pixel there is. */
private class Placed(val handle: Handle, val sight: Sight, val foot: Offset, val unit: Double) {
    /** How far behind the handle's own place the point [by] pixels from it is. */
    fun depth(by: Vec3) = by dot sight.turn.facing

    /** Where the point [by] pixels from the handle, seen square on, is. */
    fun at(by: Vec3) = sight.at(handle.at + by * unit)

    fun all(points: List<Vec3>) = points.mapNotNull(::at).takeIf { it.size == points.size }
}

/** How much of the model one pixel across the view is at [point]. */
internal fun unitsPerPixel(sight: Sight, point: Vec3): Double? {
    val at = sight.at(point) ?: return null
    val aside = sight.at(point + sight.turn.right) ?: return null
    return (aside - at).getDistance().takeIf { it > 0f }?.let { 1.0 / it }
}

private fun Density.arrows(place: Placed, inks: HandleInks, shown: Set<Int>, drags: Set<Int>, ball: Boolean): List<Drawn> = shown.mapNotNull { index ->
    val length = LENGTH.toPx()
    val axis = place.handle.axes[index]
    val to = place.at(axis * length.toDouble()) ?: return@mapNotNull null
    val seen = (to - place.foot).getDistance()
    // Seen too nearly end on to draw, or to hold.
    if (seen < maxOf(length * SHORTEST, SHORTEST_PIXELS.toPx())) return@mapNotNull null
    val way = (to - place.foot) / seen
    val from = place.foot + (to - place.foot) * SHAFT_FROM
    val half = HEAD_HALF_WIDTH.toPx()
    val part = HandlePart.Arrow(index).takeIf { index in drags }
    val alpha = if (abs(axis dot place.sight.turn.facing) > END_ON_FACING) END_ON_ALPHA else 1f
    val depth = place.depth(axis * (length / 2.0))
    if (ball) (to - way * half).let { Drawn(place.handle, part, depth, inks.axes[index], from to it, ball = it to half, alpha = alpha) }
    else Drawn(place.handle, part, depth, inks.axes[index], from to to - way * (seen * (1 - HEAD_FROM)), headAt(to, way, seen * (1 - HEAD_FROM), half), alpha = alpha)
}

private fun Density.squares(place: Placed, inks: HandleInks, drags: Set<Int>): List<Drawn> = (0..2).mapNotNull { normal ->
    val (first, second) = (0..2).filter { it != normal }
    if (first !in drags || second !in drags) return@mapNotNull null
    val length = LENGTH.toPx().toDouble()
    val (u, v) = place.handle.axes[first] * length to place.handle.axes[second] * length
    // Put away seen edge on, and fading in as it turns to the eye.
    val shown = ((abs((u cross v).unit dot place.sight.turn.facing) - EDGE_ON) / (FADED_IN - EDGE_ON)).coerceIn(0.0, 1.0).toFloat()
    if (shown == 0f) return@mapNotNull null
    val corners = place.all(listOf(SQUARE_FROM to SQUARE_FROM, SQUARE_TO to SQUARE_FROM, SQUARE_TO to SQUARE_TO, SQUARE_FROM to SQUARE_TO).map { (a, b) -> u * a + v * b })
    corners?.let { Drawn(place.handle, HandlePart.Square(normal), place.depth((u + v) * 0.25), inks.axes[normal], faces = listOf(it), alpha = shown) }
}

/** The cube the arrows meet in, its three faces to the eye; or a dot, where not all three drag. */
private fun Density.centre(place: Placed, inks: HandleInks, cube: Boolean): List<Drawn> {
    if (!cube) return listOf(Drawn(place.handle, null, Double.NEGATIVE_INFINITY, inks.centre, ball = place.foot to PIVOT.toPx()))
    val eye = place.sight.towards(place.handle.at)
    val faces = place.handle.axes.map { axis ->
        val side = if (axis dot eye >= 0) axis else -axis
        val (u, v) = place.handle.axes.filter { it !== axis }
        place.all(listOf(u + v, u - v, -u - v, v - u).map { (side + it) * CENTRE.toPx().toDouble() }) ?: return emptyList()
    }
    return listOf(Drawn(place.handle, HandlePart.Centre, 0.0, inks.centre, faces = faces))
}

private fun Density.ball(place: Placed, inks: HandleInks) = Drawn(place.handle, HandlePart.Centre, 0.0, inks.centre, ball = place.foot to CENTRE.toPx())

/** A circle about [axis], as the screen shows it. One the eye cannot see the whole of is not drawn. */
private fun Density.ring(place: Placed, index: Int, axis: Vec3, color: Color): Drawn? {
    val radius = LENGTH.toPx() * RING_SHARE.toDouble()
    val u = (axis cross axis.leastAxis).unit * radius
    val v = axis cross u
    val points = place.all(List(RING_POINTS) { step -> (2 * PI * step / RING_POINTS).let { u * cos(it) + v * sin(it) } })
    return points?.let { Drawn(place.handle, HandlePart.Ring(index), 0.0, color, ring = it) }
}

private fun Density.faceArrow(place: Placed, handle: FaceArrow, color: Color): Drawn {
    val normal = handle.axes.single()
    val length = FACE_LENGTH.toPx()
    val to = place.at(normal * length.toDouble()) ?: place.foot
    val seen = (to - place.foot).getDistance()
    val way = if (seen == 0f) Offset(0f, -1f) else (to - place.foot) / seen
    val head = minOf(FACE_HEAD.toPx(), seen * FACE_HEAD_SHARE)
    // On the face, never turned to the screen.
    val along = (handle.lying?.unit ?: normal.leastAxis).let { it - normal * (it dot normal) }.unit
    val aside = normal cross along
    val half = FOOT_SQUARE.toPx() / 2.0
    val foot = place.all(listOf(along + aside, along - aside, -along - aside, aside - along).map { it * half })
    return Drawn(
        handle, HandlePart.Arrow(0), place.depth(normal * (length / 2.0)), color, place.foot to to - way * head, headAt(to, way, head, head / 2),
        faces = listOfNotNull(foot), ball = if (foot == null) place.foot to FOOT_DOT.toPx() else null, way = way,
    )
}

/** Draws one part, white and stronger where it is [lit], [shown] so much. */
internal fun DrawScope.draw(part: Drawn, lit: Boolean, shown: Float) {
    val alpha = part.alpha * shown
    val color = (if (lit) Color.White else part.color).let { it.copy(alpha = it.alpha * alpha) }
    val wider = if (lit) LIT_WIDER else 1f
    val face = part.handle is FaceArrow
    if (face) rim(part, wider, Color.Black.copy(alpha = alpha))
    part.shaft?.let { (from, to) -> drawLine(color, from, to, (if (face) FACE_SHAFT else SHAFT).toPx() * wider) }
    part.head?.let { drawPath(pathOf(it), color) }
    val fill = if (face) if (lit) FOOT_LIT_FILL else FOOT_FILL else if (lit) LIT_FILL else FILL
    val edge = Stroke((if (face) FACE_SHAFT / 2 else EDGE).toPx(), join = StrokeJoin.Round)
    part.faces.forEachIndexed { index, corners ->
        // Each face of a cube a little stronger than the last, so that it reads as one.
        drawPath(pathOf(corners), color.copy(alpha = color.alpha * (fill * (1 + index * CUBE_SHADING)).coerceAtMost(1f)))
        drawPath(pathOf(corners), color, style = edge)
    }
    if (part.ring.isNotEmpty()) drawPath(pathOf(part.ring), color, style = Stroke(SHAFT.toPx() * wider))
    part.ball?.let { (at, radius) ->
        if (part.part == HandlePart.Centre) {
            drawCircle(color.copy(alpha = color.alpha * fill), radius, at)
            drawCircle(color, radius, at, style = edge)
        } else drawCircle(color, radius, at)
    }
}

/** The black round a face's arrow, which has it read on any face. */
private fun DrawScope.rim(part: Drawn, wider: Float, color: Color) {
    val grow = RIM.toPx() * 2
    part.shaft?.let { (from, to) -> drawLine(color, from, to, FACE_SHAFT.toPx() * wider + grow, StrokeCap.Butt) }
    part.head?.let {
        drawPath(pathOf(it), color)
        drawPath(pathOf(it), color, style = Stroke(grow, join = StrokeJoin.Round))
    }
    part.faces.forEach { drawPath(pathOf(it), color, style = Stroke(FACE_SHAFT.toPx() / 2 + grow)) }
    part.ball?.let { (at, radius) -> drawCircle(color, radius + grow / 2, at) }
}

/** Where the middle of an icon beside an arrow's head is, at its right or its left. */
internal fun Density.besideHead(part: Drawn, left: Boolean): Offset {
    val side = MARK.toPx()
    val across = Offset(-part.way.y, part.way.x).let { if (it.x < 0 != left) -it else it }
    return checkNotNull(part.head).first() + across * (side * MARK_BESIDE) + part.way * (side / 2)
}

/** The part at [point], of those that can be held. */
internal fun Density.partAt(parts: List<Drawn>, point: Offset, sight: Sight): Drawn? {
    val reach = REACH.toPx()
    return parts.filter { it.part != null }.map { part ->
        // An arrow goes before a square as near, a face's own before the move handle's, and the cube before all.
        val behind = when (part.part) {
            is HandlePart.Square -> reach / 2
            HandlePart.Centre -> -TIE
            is HandlePart.Arrow -> if (part.handle is FaceArrow) 0f else TIE
            else -> 0f
        }
        Triple(part, part.distanceTo(point), behind)
    }.filter { (_, distance) -> distance <= reach }
        .minWithOrNull(compareBy({ (_, distance, behind) -> distance + behind }, { (part) -> awayAt(part, point, sight) }))?.first
}

/** How far off the eye meets a square at [point]: of two under the pointer the nearer is held, the one drawn over the other. */
private fun awayAt(part: Drawn, point: Offset, sight: Sight): Double {
    val square = part.part as? HandlePart.Square ?: return 0.0
    val ray = sight.ray(point)
    return meets(ray, part.handle.at, part.handle.axes[square.normal])?.let { (it - ray.from) dot ray.way.unit } ?: Double.MAX_VALUE
}

private fun headAt(tip: Offset, way: Offset, length: Float, half: Float): List<Offset> {
    val base = tip - way * length
    val aside = Offset(-way.y, way.x) * half
    return listOf(tip, base + aside, base - aside)
}

internal fun pathOf(points: List<Offset>): Path = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (index in 1 until points.size) lineTo(points[index].x, points[index].y)
    close()
}

private fun toOutline(point: Offset, corners: List<Offset>) = corners.indices.minOf { toSegment(point, corners[it], corners[(it + 1) % corners.size]) }

/** Whether [point] is within the convex outline [corners]. */
private fun within(point: Offset, corners: List<Offset>): Boolean {
    val sides = corners.indices.map { corners[it] to corners[(it + 1) % corners.size] }.map { (a, b) -> (b.x - a.x) * (point.y - a.y) - (b.y - a.y) * (point.x - a.x) }
    return sides.all { it >= 0f } || sides.all { it <= 0f }
}

private fun toSegment(point: Offset, from: Offset, to: Offset): Float {
    val along = to - from
    val squared = along.getDistanceSquared()
    val share = if (squared == 0f) 0f else (((point - from).x * along.x + (point - from).y * along.y) / squared).coerceIn(0f, 1f)
    return (point - from - along * share).getDistance()
}

internal val ALL = setOf(0, 1, 2)

/** An arrow of the move handle, from where it stands, seen square on. */
internal val LENGTH = 85.dp
private const val SHAFT_FROM = 0.15f
private const val HEAD_FROM = 0.8f
private val HEAD_HALF_WIDTH = 6.dp
private val SHAFT = 3.dp
private const val SHORTEST = 0.3f
private val SHORTEST_PIXELS = 6.dp
private const val END_ON_FACING = 0.97
private const val END_ON_ALPHA = 0.25f
private const val LIT_WIDER = 1.3f
private val PIVOT = 3.dp
private val CENTRE = 6.dp
private const val CUBE_SHADING = 0.5f
private const val SQUARE_FROM = 0.2
private const val SQUARE_TO = 0.45
private const val EDGE_ON = 0.17
private const val FADED_IN = 0.3
private const val FILL = 0.3f
private const val LIT_FILL = 0.55f
private val EDGE = 1.5.dp
internal const val RING_SHARE = 0.6f
private const val RING_POINTS = 72
private val FACE_LENGTH = 34.dp
private val FACE_SHAFT = 2.5.dp
private val FACE_HEAD = 11.dp
private const val FACE_HEAD_SHARE = 0.45f
private val FOOT_DOT = 4.dp
private val FOOT_SQUARE = 12.dp
private const val FOOT_FILL = 0.35f
private const val FOOT_LIT_FILL = 0.6f
private val RIM = 1.dp
internal val MARK = 14.dp
private const val MARK_BESIDE = 0.9f
private val REACH = 9.dp
private const val TIE = 1.5f
