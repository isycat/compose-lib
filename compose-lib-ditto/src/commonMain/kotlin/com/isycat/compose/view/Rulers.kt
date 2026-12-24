package com.isycat.compose.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.LocalEscapes
import com.isycat.compose.behaviour.acrossPointer
import com.isycat.compose.behaviour.carries
import com.isycat.compose.behaviour.upDownPointer
import com.isycat.compose.fields.Measure
import com.isycat.compose.fields.OnModelField
import com.isycat.compose.fields.writtenNumber
import com.isycat.compose.popups.ContextMenu
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoColors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** A line across the page at a place of a ruler, by its [key]: [upright] ones are measured along the top. */
public class Guide(public val key: Any, public val upright: Boolean, public val at: Double)

/** What becomes of guides, each one undo step. */
public interface GuideActions {
    /** Dragged out of a ruler. */
    public fun onAdd(upright: Boolean, at: Double)
    public fun onMove(guide: Guide, to: Double)

    /** Dragged back into its ruler. */
    public fun onRemove(guide: Guide)
}

/**
 * Rulers along the top and the left of a page's view, straight on it with no ground of their own. They measure in [unit]s of
 * [perUnit] pixels from 0,0 at [origin], a place of the view, so that they move with the page. What is [chosen], in
 * units, has its ends on them; [pointer] is read as they are drawn.
 *
 * They lie over the whole view, and take presses only on themselves and on their [guides]. [clear] is what panels take of
 * the view: they stop there.
 */
@Composable
public fun Rulers(
    origin: Offset,
    perUnit: Float,
    unit: Measure,
    modifier: Modifier = Modifier,
    chosen: Rect? = null,
    pointer: () -> Offset? = { null },
    guides: List<Guide> = emptyList(),
    /** Null has no guides dragged out. */
    onGuides: GuideActions? = null,
    /** What a right press offers to measure in. */
    units: List<Measure> = emptyList(),
    onUnit: (Measure) -> Unit = {},
    clear: PaddingValues = PaddingValues(),
    /** From 18, where the numbers stand beside the ticks, to 36. */
    depth: Dp = 36.dp,
) {
    val density = LocalDensity.current
    var carried by remember { mutableStateOf<Carried?>(null) }
    var typed by remember { mutableStateOf<Any?>(null) }
    BoxWithConstraints(modifier.fillMaxSize().padding(clear).clipToBounds()) {
        val inset = with(density) { Offset(clear.calculateLeftPadding(LayoutDirection.Ltr).toPx(), clear.calculateTopPadding().toPx()) }
        val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val scale = Scale(origin - inset, perUnit, with(density) { depth.toPx() })
        Lines(guides, carried, scale)
        if (onGuides != null) for (guide in guides) key(guide.key) {
            GuideGrip(guide, scale, { carried = it }, { end -> if (scale.onRuler(guide.upright, end)) onGuides.onRemove(guide) else onGuides.onMove(guide, scale.value(guide.upright, end)) }) { typed = guide.key }
        }
        for (across in listOf(true, false)) {
            val ruler = if (across) Modifier.padding(start = depth).fillMaxWidth().height(depth) else Modifier.padding(top = depth).fillMaxHeight().width(depth)
            // A guide dragged down out of the top one lies level; one out of the left one is upright.
            Ruler(across, scale, unit, chosen, { pointer()?.minus(inset) }, units, onUnit, ruler, onGuides, room, { carried = it })
        }
        val open = guides.firstOrNull { it.key == typed }
        if (open != null && onGuides != null) {
            val at = scale.pixel(open.upright, open.at).roundToInt()
            val beside = with(density) { 24.dp.roundToPx() }
            val along = with(density) { (depth + 24.dp).roundToPx() }
            Box(Modifier.offset { if (open.upright) IntOffset(at + beside, along) else IntOffset(along, at + beside) }) {
                OnModelField(open.at, { onGuides.onMove(open, it) }, Ditto.words.guide, unit = unit, onApply = { typed = null }, focused = true)
            }
        }
    }
}

/** A guide in the pointer's hand, [at] a place of the view: a new one where it has no [guide]. */
private class Carried(val upright: Boolean, val at: Offset, val guide: Guide?)

/** Where the page is under the rulers. */
private class Scale(val origin: Offset, val perUnit: Float, val depth: Float) {
    fun pixel(across: Boolean, value: Double): Float = (if (across) origin.x else origin.y) + (value * perUnit).toFloat()
    /** The value under [at], to the finest round step that a pixel can tell. */
    fun value(across: Boolean, at: Offset): Double {
        val step = numberStep(perUnit, 1f)
        val steps = ((if (across) at.x - origin.x else at.y - origin.y) / perUnit / step).roundToLong()
        // Divided rather than multiplied by a fraction, so that 0.3 is no 0.30000000000000004.
        return if (step >= 1) steps * step else steps / (1 / step).roundToLong().toDouble()
    }
    fun onRuler(across: Boolean, at: Offset) = if (across) at.x < depth else at.y < depth
}

@Composable
private fun Lines(guides: List<Guide>, carried: Carried?, scale: Scale) {
    val color = Ditto.colors.constructing
    Canvas(Modifier.fillMaxSize()) {
        fun line(upright: Boolean, at: Float) {
            val on = floor(at) + 0.5f
            if (upright) drawLine(color, Offset(on, scale.depth), Offset(on, size.height)) else drawLine(color, Offset(scale.depth, on), Offset(size.width, on))
        }
        for (guide in guides) if (guide.key != carried?.guide?.key) line(guide.upright, scale.pixel(guide.upright, guide.at))
        if (carried != null && !scale.onRuler(carried.upright, carried.at)) line(carried.upright, scale.pixel(carried.upright, scale.value(carried.upright, carried.at)))
    }
}

/** What a guide is held by: 7 wide, all along it. */
@Composable
private fun GuideGrip(guide: Guide, scale: Scale, onCarry: (Carried?) -> Unit, onDrop: (Offset) -> Unit, onOpen: () -> Unit) {
    val escapes = LocalEscapes.current
    val now by rememberUpdatedState(guide to scale)
    val drop by rememberUpdatedState(onDrop)
    val half = with(LocalDensity.current) { 3.5.dp.toPx() }
    val at = (scale.pixel(guide.upright, guide.at) - half).roundToInt()
    val start = scale.depth.roundToInt()
    val place = Modifier.offset { if (guide.upright) IntOffset(at, start) else IntOffset(start, at) }
    Box(
        place.then(if (guide.upright) Modifier.width(7.dp).fillMaxHeight().acrossPointer() else Modifier.height(7.dp).fillMaxWidth().upDownPointer())
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onOpen() }) }
            .pointerInput(Unit) {
                var end = Offset.Zero
                carries(escapes, within = true, { by, _ ->
                    val (held, seen) = now
                    val from = seen.pixel(held.upright, held.at)
                    end = if (held.upright) Offset(from + by.x, 0f) else Offset(0f, from + by.y)
                    onCarry(Carried(held.upright, end, held))
                }) { kept ->
                    if (kept) drop(end)
                    onCarry(null)
                }
            },
    )
}

@Composable
private fun Ruler(
    across: Boolean, scale: Scale, unit: Measure, chosen: Rect?, pointer: () -> Offset?, units: List<Measure>, onUnit: (Measure) -> Unit, modifier: Modifier,
    onGuides: GuideActions?, room: Size, onCarry: (Carried?) -> Unit,
) {
    val colors = Ditto.colors
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.caption
    val escapes = LocalEscapes.current
    val seen by rememberUpdatedState(scale)
    val guides by rememberUpdatedState(onGuides)
    val density = LocalDensity.current
    val ends = chosen?.let { if (across) it.left.toDouble() to it.right.toDouble() else it.top.toDouble() to it.bottom.toDouble() }
    // Its own start is the other ruler's depth into the view.
    val drag = if (onGuides == null) Modifier else Modifier.pointerInput(across) {
        var end = Offset.Zero
        carries(escapes, within = false, { by, press ->
            end = press + by + if (across) Offset(seen.depth, 0f) else Offset(0f, seen.depth)
            onCarry(Carried(!across, end, null))
        }) { kept ->
            if (kept && !seen.onRuler(!across, end)) guides?.onAdd(!across, seen.value(!across, end))
            onCarry(null)
        }
    }
    val marks = remember(scale.origin, scale.perUnit, room, ends, style, density) { Marks(across, scale, unit, ends, if (across) room.width else room.height, measurer, style, density) }
    ContextMenu({ units.map { MenuItem(it.symbol, checked = it.symbol == unit.symbol) { onUnit(it) } } }, modifier) {
        Box(Modifier.fillMaxSize().then(drag).clipToBounds().drawBehind { turnedAlong(across, scale.depth) { marks.draw(this, colors, pointer()) } })
    }
}

/** Draws a ruler as the top one is, from its own start; the left one is that one turned to read upwards. */
private inline fun DrawScope.turnedAlong(across: Boolean, depth: Float, draw: DrawScope.() -> Unit) = if (across) draw() else rotate(-90f, Offset(depth / 2, depth / 2)) { draw() }

/** A ruler's ticks and numbers, along x: turned, the left one runs backwards, from 0 to minus its length. */
private class Marks(private val across: Boolean, private val scale: Scale, unit: Measure, private val ends: Pair<Double, Double>?, private val length: Float, measurer: TextMeasurer, style: TextStyle, density: Density) {
    private val small: Boolean = with(density) { scale.depth < 30.dp.toPx() }
    private val step: Double = numberStep(scale.perUnit, with(density) { 40.dp.toPx() })
    private val parts: Int = partsOf(step)
    private val pill: Float = with(density) { 36.dp.toPx() }

    private fun x(value: Double): Float = scale.pixel(across, value).let { if (across) it - scale.depth else scale.depth - (it - scale.depth) }

    private val pills: List<Pair<Double, TextLayoutResult>> = ends?.let { (from, to) -> if (abs(to - from) * scale.perUnit < 1) listOf(from) else listOf(from, to) }.orEmpty()
        .map { it to measurer.measure(writtenNumber(it, decimals(step) + 1), style.copy(fontWeight = FontWeight.SemiBold)) }
    private val first: Int = floor((scale.depth - (if (across) scale.origin.x else scale.origin.y)) / scale.perUnit / step * parts).toInt()
    private val last: Int = ceil((length - (if (across) scale.origin.x else scale.origin.y)) / scale.perUnit / step * parts).toInt()
    private val numbers: List<Pair<Double, TextLayoutResult>> = (first..last).filter { it % parts == 0 }.map { it / parts * step }.map { it to measurer.measure(writtenNumber(it, decimals(step)), style) }
        // One that would touch a pill is left out.
        .filter { (value, text) -> pills.none { (at, _) -> !small && abs(x(at) - x(value)) < (pill + text.size.width) / 2 + 4 } }

    fun draw(scope: DrawScope, colors: DittoColors, pointer: Offset?) = with(scope) {
        val foot = scale.depth - 2.dp.toPx()
        val middle = 11.dp.toPx()
        if (ends != null) {
            val (a, b) = x(ends.first) to x(ends.second)
            drawRect(colors.primary.copy(alpha = 0.28f), Offset(minOf(a, b), foot - 10.dp.toPx()), Size(abs(b - a), 10.dp.toPx()))
        }
        for (tick in first..last) {
            val on = floor(x(tick * step / parts)) + 0.5f
            drawLine(colors.outline, Offset(on, foot - (if (tick % parts == 0) 12.dp else 6.dp).toPx()), Offset(on, foot))
        }
        for ((value, text) in numbers) {
            val at = if (small) Offset(x(value) + 3.dp.toPx(), 0f) else Offset(x(value) - text.size.width / 2f, middle - text.size.height / 2f)
            drawText(text, colors.onSurfaceVariant, at)
        }
        if (!small) for ((value, text) in pills) {
            drawRoundRect(colors.primary, Offset(x(value) - pill / 2, middle - 9.dp.toPx()), Size(maxOf(pill, text.size.width + 12.dp.toPx()), 18.dp.toPx()), CornerRadius(9.dp.toPx()))
            drawText(text, colors.onPrimary, Offset(x(value) - pill / 2 + (maxOf(pill, text.size.width + 12.dp.toPx()) - text.size.width) / 2, middle - text.size.height / 2f))
        }
        if (pointer != null) {
            val on = if (across) pointer.x - scale.depth else scale.depth - (pointer.y - scale.depth)
            drawLine(colors.primary, Offset(on, 0f), Offset(on, foot))
        }
    }
}

/** The finest of 1, 2 and 5 times a power of ten that stands [least] pixels apart. */
internal fun numberStep(perUnit: Float, least: Float): Double {
    val apart = least / perUnit.toDouble()
    val ten = floor(log10(apart)).toInt()
    return listOf(1, 2, 5, 10).first { it * 10.0.pow(ten) >= apart * (1 - 1e-6) } * 10.0.pow(ten)
}

/** How many ticks from one number to the next: whole ones, so 2 goes by halves. */
internal fun partsOf(step: Double): Int = if (step.toString().first { it in '1'..'9' } == '2') 4 else 5

private fun decimals(step: Double) = if (step >= 1) 0 else ceil(-log10(step) - 1e-9).toInt()
