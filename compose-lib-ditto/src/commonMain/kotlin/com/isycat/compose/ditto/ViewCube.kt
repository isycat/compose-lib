package com.isycat.compose.ditto

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Which way is up in a program's models, and which way their front looks. */
public class Upright(public val up: Vec3, public val front: Vec3) {
    internal val right = up cross front

    public companion object {
        public val ZUp: Upright = Upright(Vec3.Z, -Vec3.Y)
        public val YUp: Upright = Upright(Vec3.Y, Vec3.Z)
    }
}

/**
 * Which way a view looks, as a cube turned with the model, and the way to turn it. Each face has its name, all in one
 * colour, and the model's X, Y and Z axes run from the cube's corner well past it, to their letters. It is [ViewCubeSize]
 * each way.
 *
 * Pressing a face, an edge or a corner looks from there, and once more from behind: [onTurn] gets each turn on the way,
 * the short way round over 320 ms. Dragging the cube hands how far it went to [onDrag]. A right press opens [menu]: Home,
 * Set as home, Orthographic, Look at the chosen face. [turn] is read as it is drawn, so that turning the view composes
 * nothing.
 *
 * It stands at the view's top right, beside the panels there; the eye that opens the view menu is at the bottom right. In
 * every ditto app a drag now moves the cube instead: those take the one with a [CubeSpot].
 */
@Composable
public fun ViewCube(
    turn: () -> Turn,
    onTurn: (Turn) -> Unit,
    onDrag: (by: Offset) -> Unit,
    modifier: Modifier = Modifier,
    menu: () -> List<MenuEntry> = { emptyList() },
    upright: Upright = Upright.ZUp,
    /** Two arrows at its top right, while the pointer is over it, turn the view a quarter about what is up: one way or the other. */
    spins: Boolean = false,
): Unit = Cube(turn, onTurn, onDrag, modifier, menu, upright, spins, null)

/**
 * A [ViewCube] that a drag carries to another corner of the view, or to the middle of its top or bottom edge, instead of
 * turning it: [spot] says where it stands, and a [CubeLanding] over the view shows where it would stand let go now. The
 * program stands it there, by [CubePlace.alignment], and draws it over what else floats while it is [CubeSpot.carried].
 */
@Composable
public fun ViewCube(
    turn: () -> Turn,
    onTurn: (Turn) -> Unit,
    spot: CubeSpot,
    modifier: Modifier = Modifier,
    menu: () -> List<MenuEntry> = { emptyList() },
    upright: Upright = Upright.ZUp,
    /** Two arrows at its top right, while the pointer is over it, turn the view a quarter about what is up: one way or the other. */
    spins: Boolean = false,
): Unit = Cube(turn, onTurn, {}, modifier.graphicsLayer {
    translationX = spot.shift.x
    translationY = spot.shift.y
}, menu, upright, spins, spot)

/** [ViewCube], which a drag carries where it has a [spot], and turns by [onDrag] where it has none. */
@Composable
private fun Cube(turn: () -> Turn, onTurn: (Turn) -> Unit, onDrag: (Offset) -> Unit, modifier: Modifier, menu: () -> List<MenuEntry>, upright: Upright, spins: Boolean, spot: CubeSpot?) {
    val colors = Ditto.colors
    val words = Ditto.words
    val slow = Ditto.motion.slow
    val now by rememberUpdatedState(turn)
    val turns by rememberUpdatedState(onTurn)
    val drags by rememberUpdatedState(onDrag)
    val spots by rememberUpdatedState(spot)
    // Carried, the cube goes with the pointer, which then stays where it is on it: how far it went shows in the window alone.
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.small.copy(color = colors.onSurface, fontWeight = FontWeight.Normal)
    val faces = remember(upright, words) { facesOf(upright, words.cubeFaces) }
    val names = remember(faces, style) { faces.map { measurer.measure(it.name, style) } }
    val axes = remember(colors) { listOf(colors.axisX, colors.axisY, colors.axisZ) }
    // The window's colour behind the letters, so that they read over any picture.
    val letters = remember(style, colors) {
        val halo = Shadow(colors.surface, blurRadius = LETTER_HALO)
        AXIS_NAMES.mapIndexed { index, letter -> measurer.measure(letter, style.copy(color = axes[index], shadow = halo)) }
    }
    var lit by remember { mutableStateOf<Vec3?>(null) }
    var spin by remember { mutableStateOf<Spin?>(null) }
    var over by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val turning = remember { arrayOfNulls<Job>(1) }

    fun go(to: Turn) {
        turning[0]?.cancel()
        val from = now()
        turning[0] = scope.launch { Animatable(0f).animateTo(1f, tween(slow, easing = FastOutSlowInEasing)) { turns(from.towards(to, value.toDouble())) } }
    }

    val input = Modifier.pointerInput(faces, spins) {
        fun point(at: Offset?) {
            spin = at?.takeIf { spins }?.let { spinAt(it, Size(size.width.toFloat(), size.height.toFloat())) }
            lit = at?.takeIf { spin == null }?.let { CubeShape(now(), Size(size.width.toFloat(), size.height.toFloat())).viewAt(faces, it) }
        }
        awaitEachGesture {
            val event = awaitPointerEvent()
            val change = event.changes.first()
            over = event.type != PointerEventType.Exit
            if (event.type != PointerEventType.Press) return@awaitEachGesture point(change.position.takeIf { over })
            if (change.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) return@awaitEachGesture
            change.consume()
            point(change.position)
            turning[0]?.cancel()
            var carried = false
            var last = change.position
            fun inWindow(at: Offset) = place[0]?.takeIf { it.isAttached }?.localToWindow(at) ?: at
            val began = inWindow(change.position)
            var carrying: CubeSpot? = null
            try {
                while (true) {
                    val moved = awaitPointerEvent().changes.firstOrNull { it.id == change.id } ?: break
                    moved.consume()
                    if (!carried && (moved.position - change.position).getDistance() > DEAD_ZONE.toPx()) {
                        carried = true
                        carrying = spots
                        place[0]?.takeIf { it.isAttached }?.let { carrying?.begin(it.boundsInWindow(clipBounds = false)) }
                        lit = null
                        spin = null
                    }
                    val carry = carrying
                    if (carry != null) carry.shift = inWindow(moved.position) - began else if (carried && moved.position != last) drags(moved.position - last)
                    if (carried) last = moved.position
                    if (moved.pressed) continue
                    val view = lit
                    val quarter = spin
                    if (carried) Unit else if (quarter != null) go(quarter.from(now(), upright.up)) else if (view != null) go(lookingFrom(now(), view, upright))
                    if (change.type == PointerType.Touch) {
                        over = false
                        point(null)
                    }
                    break
                }
            } finally {
                // Also where the drag breaks off: it never stays in the air.
                carrying?.letGo()
            }
        }
    }
    val name = words.viewCube
    ContextMenu(menu, modifier) {
        Canvas(Modifier.size(ViewCubeSize).semantics { contentDescription = name }.onPlaced { place[0] = it }.then(input)) {
            val cube = CubeShape(turn(), size)
            // A letter that the cube stands before goes first, for the cube to cover.
            fun letters(behind: Boolean) = Vec3.XYZ.forEachIndexed { index, axis ->
                val end = CORNER + axis * (AXIS + LETTER_GAP)
                val letter = letters[index]
                if (cube.hides(end) == behind) drawText(letter, topLeft = cube.at(end) - Offset(letter.size.width / 2f, letter.size.height / 2f))
            }
            letters(behind = true)
            faces.forEachIndexed { index, face -> cube.draw(this, face, names[index], lit, colors.surfaceContainer, colors.line.copy(alpha = 1f), colors.primary) }
            // Over the cube, fainter where the cube is in front, so that every axis shows from any side. Each stretch is one line.
            Vec3.XYZ.forEachIndexed { index, axis ->
                fun faint(step: Int) = cube.hides(CORNER + axis * (AXIS * (step + 0.5) / AXIS_STEPS))
                var from = 0
                for (step in 1..AXIS_STEPS) {
                    val behind = faint(from)
                    if (step < AXIS_STEPS && faint(step) == behind) continue
                    val (start, end) = CORNER + axis * (AXIS * from / AXIS_STEPS) to CORNER + axis * (AXIS * step / AXIS_STEPS)
                    drawLine(axes[index].copy(alpha = if (behind) BEHIND else 1f), cube.at(start), cube.at(end), 2.dp.toPx(), StrokeCap.Round)
                    from = step
                }
            }
            letters(behind = false)
            if (spins && over) Spin.entries.forEach { draw(it, if (it == spin) colors.primary else colors.onSurfaceVariant.copy(alpha = SPIN_REST)) }
        }
    }
}

/**
 * The turn that looks from [view], a way out from the cube's middle; or from behind, where [now] looks from there already.
 * Straight from above or below, what is right on the screen stays so to the nearest quarter: the front is at the bottom
 * where no side is nearer.
 */
internal fun lookingFrom(now: Turn, view: Vec3, upright: Upright): Turn {
    val from = if (-now.facing dot view.unit >= 1 - 1e-6) -view else view
    if ((from cross upright.up).length > 1e-6) return Turn.looking(-from, upright.up)
    val quarters = listOf(upright.right, upright.front, -upright.right, -upright.front)
    val nearest = quarters.maxOf { it dot now.right }
    return Turn(-from.unit, quarters.first { it dot now.right > nearest - 1e-6 })
}

/** A face of the cube: which way it looks [out], and which ways its name reads. */
private class Face(val name: String, val out: Vec3, val right: Vec3, val up: Vec3)

private fun facesOf(upright: Upright, names: List<String>): List<Face> {
    val (up, front, right) = Triple(upright.up, upright.front, upright.right)
    return listOf(
        Face(names[0], front, right, up), Face(names[1], -front, -right, up), Face(names[2], right, -front, up),
        Face(names[3], -right, front, up), Face(names[4], up, right, -front), Face(names[5], -up, right, front),
    )
}

/** The cube, from -1 to 1 each way, as [turn] shows it. */
private class CubeShape(private val turn: Turn, size: Size) {
    private val middle = Offset(size.width / 2, size.height / 2)
    private val scale = size.minDimension / 2 / sqrt(3f) * FILL
    private val eye = -turn.facing

    fun at(point: Vec3) = Offset(middle.x + (point dot turn.right).toFloat() * scale, middle.y - (point dot turn.up).toFloat() * scale)

    /** Where a face's own [u] across and [v] down, each from nought to one, is. */
    private fun on(face: Face, u: Float, v: Float) = at(face.out + face.right * (2.0 * u - 1) + face.up * (1 - 2.0 * v))

    private fun quad(face: Face, across: ClosedFloatingPointRange<Float>, down: ClosedFloatingPointRange<Float>) =
        listOf(on(face, across.start, down.start), on(face, across.endInclusive, down.start), on(face, across.endInclusive, down.endInclusive), on(face, across.start, down.endInclusive))

    /** The way out that the cell in a face's [column] and [row] stands for: a face, an edge or a corner. */
    private fun viewOf(face: Face, column: Int, row: Int) = face.out + face.right * (column - 1.0) + face.up * (1.0 - row)

    fun viewAt(faces: List<Face>, point: Offset): Vec3? = faces.filter { it.out dot eye > FLAT }.firstNotNullOfOrNull { face ->
        val origin = on(face, 0f, 0f)
        val (across, down, from) = Triple(on(face, 1f, 0f) - origin, on(face, 0f, 1f) - origin, point - origin)
        val area = across.x * down.y - across.y * down.x
        if (abs(area) < FLAT) return@firstNotNullOfOrNull null
        val u = (from.x * down.y - from.y * down.x) / area
        val v = (across.x * from.y - across.y * from.x) / area
        if (u in 0f..1f && v in 0f..1f) viewOf(face, BANDS.indexOfFirst { u in it }, BANDS.indexOfFirst { v in it }) else null
    }

    fun draw(scope: DrawScope, face: Face, name: TextLayoutResult, lit: Vec3?, ground: Color, edge: Color, light: Color) = with(scope) {
        val towards = face.out dot eye
        if (towards <= FLAT) return@with
        val outline = pathOf(quad(face, 0f..1f, 0f..1f))
        drawPath(outline, ground)
        for (column in 0..2) for (row in 0..2) if (lit != null && (viewOf(face, column, row) - lit).length < 1e-6) drawPath(pathOf(quad(face, BANDS[column], BANDS[row])), light.copy(alpha = LIGHT))
        drawPath(outline, edge, style = Stroke(1.dp.toPx()))
        // Printed on the face: turned and squeezed as it is, and fading as it turns away.
        val origin = on(face, 0f, 0f)
        val (across, down) = on(face, 1f, 0f) - origin to on(face, 0f, 1f) - origin
        val (width, height) = name.size.width.toFloat() to name.size.height.toFloat()
        val per = maxOf(width / NAME_WIDTH, height / NAME_HEIGHT)
        val corner = on(face, 0.5f - width / per / 2, 0.5f - height / per / 2)
        val print = Matrix().apply {
            values[Matrix.ScaleX] = across.x / per
            values[Matrix.SkewY] = across.y / per
            values[Matrix.SkewX] = down.x / per
            values[Matrix.ScaleY] = down.y / per
            values[Matrix.TranslateX] = corner.x
            values[Matrix.TranslateY] = corner.y
        }
        withTransform({ transform(print) }) { drawText(name, alpha = (towards * LEGIBLE).toFloat().coerceIn(0f, 1f)) }
    }

    /** Whether the cube is between [point] and the eye. */
    fun hides(point: Vec3): Boolean {
        var near = 0.0
        var far = Double.POSITIVE_INFINITY
        for (axis in Vec3.XYZ) {
            val (at, way) = (point dot axis) to (eye dot axis)
            if (abs(way) < 1e-9) {
                if (abs(at) >= INSIDE) return false
            } else {
                val (a, b) = (-INSIDE - at) / way to (INSIDE - at) / way
                near = maxOf(near, minOf(a, b))
                far = minOf(far, maxOf(a, b))
            }
        }
        return near < far
    }
}

/** An arrow round the cube, between two angles in degrees anticlockwise from the right, its head at [to]. */
internal enum class Spin(val start: Float, val to: Float) {
    Anticlockwise(52f, 80f),
    Clockwise(38f, 10f),
    ;

    /** [now] a quarter further round [up], the way the arrow points: the model goes the other way on the screen. */
    fun from(now: Turn, up: Vec3): Turn {
        val way = (if (this == Anticlockwise) 1 else -1) * (if (now.facing dot up > 0) -1 else 1)
        fun quarter(it: Vec3) = up * (up dot it) + (up cross it) * way.toDouble()
        return Turn(quarter(now.facing), quarter(now.right))
    }
}

private fun spinAt(point: Offset, size: Size): Spin? {
    val from = point - Offset(size.width / 2, size.height / 2)
    if (abs(from.getDistance() / (size.minDimension / 2) - SPIN_RADIUS) > SPIN_REACH) return null
    val angle = (atan2(-from.y, from.x) * 180 / PI).toFloat()
    return Spin.entries.firstOrNull { angle in minOf(it.start, it.to) - SPIN_SLACK..maxOf(it.start, it.to) + SPIN_SLACK }
}

private fun DrawScope.draw(spin: Spin, color: Color) {
    fun on(share: Float): Offset {
        val angle = (spin.start + (spin.to - spin.start) * share) * PI.toFloat() / 180
        return center + Offset(cos(angle), -sin(angle)) * (size.minDimension / 2 * SPIN_RADIUS)
    }
    for (step in 0 until SPIN_STEPS) drawLine(color, on(step / SPIN_STEPS.toFloat()), on((step + 1) / SPIN_STEPS.toFloat()), 2.dp.toPx(), StrokeCap.Round)
    val way = (on(1f) - on(0.95f)).let { it / it.getDistance() }
    val head = 7.dp.toPx()
    val base = on(1f) - way * (head / 2)
    val aside = Offset(-way.y, way.x) * (head * 0.6f)
    drawPath(pathOf(listOf(on(1f) + way * (head / 2), base + aside, base - aside)), color)
}

private val BANDS = listOf(0f..0.22f, 0.22f..0.78f, 0.78f..1f)

/** How much of its square the cube takes, turned as it may be. */
private const val FILL = 0.7f
private const val FLAT = 1e-6
private const val INSIDE = 1 - 1e-6
private const val LIGHT = 0.55f
private const val NAME_WIDTH = 0.62f
private const val NAME_HEIGHT = 0.3f
private const val LEGIBLE = 1.85

/** The axes run along the cube's own edges, from the corner nearest nought, and on past it to their letters. */
private val CORNER = Vec3(-1.0, -1.0, -1.0)
private const val AXIS = 2.7
private const val AXIS_STEPS = 27
private const val LETTER_GAP = 0.35
private const val LETTER_HALO = 4f
private val AXIS_NAMES = listOf("X", "Y", "Z")
private const val BEHIND = 0.3f
private const val SPIN_RADIUS = 0.78f
private const val SPIN_REACH = 0.1f
private const val SPIN_SLACK = 4f
private const val SPIN_STEPS = 12
private const val SPIN_REST = 0.55f
private val DEAD_ZONE = 4.dp
