package com.isycat.compose.ditto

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
import androidx.compose.runtime.Stable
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
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** A line across the page at a place of a ruler, by its [key]: [upright] ones are measured along the top. */
@Stable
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
 * Rulers along the top of a page's view and beside the page's left edge, straight on it with no ground of their own. They
 * measure in [unit]s of [perUnit] pixels from 0,0 at [origin], a place of the view and the page's own corner, so that they
 * move with the page. Where the page's left edge is out of sight that ruler stays at the view's. What is [chosen], in units,
 * has its ends on them; [pointer] is read as they are drawn.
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
    /** How deep the top one is: from 18, where the numbers stand beside the ticks, to 36. */
    depth: Dp = 36.dp,
) {
    val density = LocalDensity.current
    var carried by remember { mutableStateOf<CarriedGuide?>(null) }
    var typed by remember { mutableStateOf<Any?>(null) }
    BoxWithConstraints(modifier.fillMaxSize().padding(clear).clipToBounds()) {
        val inset = with(density) { Offset(clear.calculateLeftPadding(LayoutDirection.Ltr).toPx(), clear.calculateTopPadding().toPx()) }
        val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val wide = with(density) { BESIDE.roundToPx() }
        // Its ticks end so far from the page, or it stays at the edge of the view.
        val left = (origin.x - inset.x).let { edge -> if (edge < 0 || edge > room.width) 0 else (edge - with(density) { 16.dp.toPx() } - wide).roundToInt().coerceAtLeast(0) }
        val scale = Scale(origin - inset, perUnit, with(density) { depth.toPx() }, left.toFloat(), wide.toFloat())
        Lines(guides, carried, scale)
        if (onGuides != null) for (guide in guides) key(guide.key) {
            GuideGrip(guide, scale, { carried = it }, { end -> if (scale.onRuler(guide.upright, end)) onGuides.onRemove(guide) else onGuides.onMove(guide, scale.value(guide.upright, end)) }) { typed = guide.key }
        }
        for (across in listOf(true, false)) {
            val ruler = if (across) Modifier.fillMaxWidth().height(depth) else Modifier.offset { IntOffset(left, 0) }.padding(top = depth).fillMaxHeight().width(BESIDE)
            // A guide dragged down out of the top one lies level; one out of the left one is upright.
            Ruler(across, scale, unit, chosen, { pointer()?.minus(inset) }, units, onUnit, ruler, onGuides, room, { carried = it })
        }
        val open = guides.firstOrNull { it.key == typed }
        if (open != null && onGuides != null) {
            val at = scale.pixel(open.upright, open.at).roundToInt()
            val beside = with(density) { 24.dp.roundToPx() }
            Box(Modifier.offset { if (open.upright) IntOffset(at + beside, scale.depth.roundToInt() + beside) else IntOffset(left + wide + beside, at + beside) }) {
                OnModelField(open.at, { onGuides.onMove(open, it) }, Ditto.words.guide, unit = unit, onApply = { typed = null }, focused = true)
            }
        }
    }
}

/** A guide in the pointer's hand, [at] a place of the view: a new one where it has no [guide]. */
private class CarriedGuide(val upright: Boolean, val at: Offset, val guide: Guide?)

/** How wide the ruler beside the page is: its longest ticks, and before them its numbers. */
private val BESIDE = 56.dp

/** Where the page is under the rulers: the top one [depth] deep, the other [wide] from [left] on. */
private class Scale(val origin: Offset, val perUnit: Float, val depth: Float, val left: Float, val wide: Float) {
    fun pixel(across: Boolean, value: Double): Float = (if (across) origin.x else origin.y) + (value * perUnit).toFloat()
    /** The value under [at], to the finest round step that a pixel can tell. */
    fun value(across: Boolean, at: Offset): Double {
        val step = numberStep(perUnit, 1f)
        val steps = ((if (across) at.x - origin.x else at.y - origin.y) / perUnit / step).roundToLong()
        // Divided rather than multiplied by a fraction, so that 0.3 is no 0.30000000000000004.
        return if (step >= 1) steps * step else steps / (1 / step).roundToLong().toDouble()
    }
    /** Whether a guide dropped [at] is back in its ruler, or past it. */
    fun onRuler(across: Boolean, at: Offset) = if (across) at.x < left + wide else at.y < depth
    /** Where the guides begin that run along the other way. */
    fun start(upright: Boolean): Float = if (upright) depth else left + wide
}

@Composable
private fun Lines(guides: List<Guide>, carried: CarriedGuide?, scale: Scale) {
    val color = Ditto.colors.constructing
    Canvas(Modifier.fillMaxSize()) {
        fun line(upright: Boolean, at: Float) {
            val on = floor(at) + 0.5f
            if (upright) drawLine(color, Offset(on, scale.start(true)), Offset(on, size.height)) else drawLine(color, Offset(scale.start(false), on), Offset(size.width, on))
        }
        for (guide in guides) if (guide.key != carried?.guide?.key) line(guide.upright, scale.pixel(guide.upright, guide.at))
        if (carried != null && !scale.onRuler(carried.upright, carried.at)) line(carried.upright, scale.pixel(carried.upright, scale.value(carried.upright, carried.at)))
    }
}

/** What a guide is held by: 7 wide, all along it. */
@Composable
private fun GuideGrip(guide: Guide, scale: Scale, onCarry: (CarriedGuide?) -> Unit, onDrop: (Offset) -> Unit, onOpen: () -> Unit) {
    val escapes = LocalEscapes.current
    val now by rememberUpdatedState(guide to scale)
    val drop by rememberUpdatedState(onDrop)
    val half = with(LocalDensity.current) { 3.5.dp.toPx() }
    var held by remember { mutableStateOf(false) }
    val at = (scale.pixel(guide.upright, guide.at) - half).roundToInt()
    val start = scale.start(guide.upright).roundToInt()
    val place = Modifier.offset { if (guide.upright) IntOffset(at, start) else IntOffset(start, at) }
    Box(
        place.then(if (guide.upright) Modifier.width(7.dp).fillMaxHeight() else Modifier.height(7.dp).fillMaxWidth())
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onOpen() }) }
            .pointerInput(Unit) {
                var end = Offset.Zero
                carries(escapes, within = true, { by, _ ->
                    held = true
                    val (taken, seen) = now
                    val from = seen.pixel(taken.upright, taken.at)
                    end = if (taken.upright) Offset(from + by.x, 0f) else Offset(0f, from + by.y)
                    onCarry(CarriedGuide(taken.upright, end, taken))
                }) { kept ->
                    held = false
                    if (kept) drop(end)
                    onCarry(null)
                }
            }
            .resizeArrows(if (guide.upright) Resizes.Across else Resizes.UpDown, held),
    )
}

@Composable
private fun Ruler(
    across: Boolean, scale: Scale, unit: Measure, chosen: Rect?, pointer: () -> Offset?, units: List<Measure>, onUnit: (Measure) -> Unit, modifier: Modifier,
    onGuides: GuideActions?, room: Size, onCarry: (CarriedGuide?) -> Unit,
) {
    val colors = Ditto.colors
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.caption
    val escapes = LocalEscapes.current
    val seen by rememberUpdatedState(scale)
    val guides by rememberUpdatedState(onGuides)
    val density = LocalDensity.current
    val ends = chosen?.let { if (across) it.left.toDouble() to it.right.toDouble() else it.top.toDouble() to it.bottom.toDouble() }
    // The one beside the page starts so far into the view.
    val drag = if (onGuides == null) Modifier else Modifier.pointerInput(across) {
        var end = Offset.Zero
        carries(escapes, within = false, { by, press ->
            end = press + by + if (across) Offset.Zero else Offset(seen.left, seen.depth)
            onCarry(CarriedGuide(!across, end, null))
        }) { kept ->
            if (kept && !seen.onRuler(!across, end)) guides?.onAdd(!across, seen.value(!across, end))
            onCarry(null)
        }
    }
    val marks = remember(scale.origin, scale.perUnit, room, ends, style, density) { Marks(across, scale, unit, ends, if (across) room.width else room.height, measurer, style, density) }
    ContextMenu({ units.map { MenuItem(it.symbol, checked = it.symbol == unit.symbol) { onUnit(it) } } }, modifier) {
        Box(Modifier.fillMaxSize().then(drag).clipToBounds().drawBehind { marks.draw(this, colors, pointer()) })
    }
}

/** A ruler's ticks and numbers, which stand upright on both. */
private class Marks(private val across: Boolean, private val scale: Scale, unit: Measure, private val ends: Pair<Double, Double>?, private val length: Float, measurer: TextMeasurer, style: TextStyle, density: Density) {
    private val small: Boolean = with(density) { scale.depth < 30.dp.toPx() }
    private val step: Double = numberStep(scale.perUnit, with(density) { 40.dp.toPx() })
    private val parts: Int = partsOf(step)
    private val pill: Float = with(density) { 36.dp.toPx() }
    /** How far a number stands beside its tick on a small one. */
    private val beside: Float = with(density) { 3.dp.toPx() }
    private val origin: Float = if (across) scale.origin.x else scale.origin.y
    /** How far into the view it begins. */
    private val from: Float = if (across) 0f else scale.depth

    private fun along(value: Double): Float = scale.pixel(across, value) - from

    private val pills: List<Pair<Double, TextLayoutResult>> = ends?.let { (from, to) -> if (abs(to - from) * scale.perUnit < 1) listOf(from) else listOf(from, to) }.orEmpty()
        .map { it to measurer.measure(writtenNumber(it, decimals(step) + 1), style.copy(fontWeight = FontWeight.SemiBold)) }
    private val first: Int = floor((from - origin) / scale.perUnit / step * parts).toInt()
    private val last: Int = ceil((length - origin) / scale.perUnit / step * parts).toInt()
    private val numbers: List<Pair<Double, TextLayoutResult>> = (first..last).filter { it % parts == 0 }.map { it / parts * step }.map { it to measurer.measure(writtenNumber(it, decimals(step)), style) }
        // One that the ruler has no room for is left out, as is one that would touch a pill.
        .filter { (value, text) -> begins(value, text).let { it >= -0.5f && it + (if (across) text.size.width else text.size.height) <= length - from + 0.5f } }
        .filter { (value, text) -> pills.none { (at, _) -> !small && abs(along(at) - along(value)) < if (across) (pill + text.size.width) / 2 + 4 else with(density) { 18.dp.toPx() } / 2 + text.size.height / 2f } }

    /** Where a number begins along the ruler. */
    private fun begins(value: Double, text: TextLayoutResult): Float = when {
        !across -> along(value) - text.size.height / 2f
        small -> along(value) + beside
        else -> along(value) - text.size.width / 2f
    }

    fun draw(scope: DrawScope, colors: DittoColors, pointer: Offset?) = with(scope) {
        // Where the ticks end, and beside the page where they begin.
        val foot = if (across) scale.depth - 2.dp.toPx() else scale.wide
        val head = foot - 12.dp.toPx()
        val middle = 11.dp.toPx()
        if (ends != null) {
            val (a, b) = along(ends.first) to along(ends.second)
            val tint = 10.dp.toPx()
            drawRect(colors.primary.copy(alpha = 0.28f), if (across) Offset(minOf(a, b), foot - tint) else Offset(foot - tint, minOf(a, b)), if (across) Size(abs(b - a), tint) else Size(tint, abs(b - a)))
        }
        for (tick in first..last) {
            val on = floor(along(tick * step / parts)) + 0.5f
            val begins = foot - (if (tick % parts == 0) 12.dp else 6.dp).toPx()
            if (across) drawLine(colors.outline, Offset(on, begins), Offset(on, foot)) else drawLine(colors.outline, Offset(begins, on), Offset(foot, on))
        }
        for ((value, text) in numbers) {
            val at = when {
                !across -> Offset(head - 6.dp.toPx() - text.size.width, begins(value, text))
                small -> Offset(begins(value, text), 0f)
                else -> Offset(begins(value, text), middle - text.size.height / 2f)
            }
            drawText(text, colors.onSurfaceVariant, at)
        }
        if (!small) for ((value, text) in pills) {
            val wide = maxOf(pill, text.size.width + 12.dp.toPx())
            val high = 18.dp.toPx()
            val center = if (across) Offset(along(value) - pill / 2 + wide / 2, middle) else Offset(head - 2.dp.toPx() - wide / 2, along(value))
            drawRoundRect(colors.primary, Offset(center.x - wide / 2, center.y - high / 2), Size(wide, high), CornerRadius(high / 2))
            drawText(text, colors.onPrimary, Offset(center.x - text.size.width / 2f, center.y - text.size.height / 2f))
        }
        if (pointer != null) {
            if (across) drawLine(colors.primary, Offset(pointer.x, 0f), Offset(pointer.x, foot)) else drawLine(colors.primary, Offset(0f, pointer.y - from), Offset(foot, pointer.y - from))
        }
    }
}

/**
 * The finest of 1, 2 and 5 times a power of ten that stands at least [least] pixels apart where one unit is [perUnit] pixels
 * long: the step of [Rulers]' numbers, for the lines of a grid too. Both are above 0.
 */
public fun numberStep(perUnit: Float, least: Float): Double {
    val apart = least / perUnit.toDouble()
    val ten = floor(log10(apart)).toInt()
    return listOf(1, 2, 5, 10).first { it * 10.0.pow(ten) >= apart * (1 - 1e-6) } * 10.0.pow(ten)
}

/** How many ticks from one number to the next: whole ones, so 2 goes by halves. */
internal fun partsOf(step: Double): Int = if (step.toString().first { it in '1'..'9' } == '2') 4 else 5

private fun decimals(step: Double) = if (step >= 1) 0 else ceil(-log10(step) - 1e-9).toInt()
