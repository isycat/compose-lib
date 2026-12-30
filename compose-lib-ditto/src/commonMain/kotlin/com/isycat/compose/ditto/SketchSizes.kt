package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** How a size on the view looks, by what can be done with it. */
public enum class SketchSizeLook {
    /** Typed into or dragged where it is drawn, or being set now by a drag or a tool: in the sizes' own colour. */
    INTERACTIVE,

    /** Only says what is there: grey, the colour of what cannot be acted on. */
    INFORMATION,
}

/**
 * A size of a sketch, drawn at what it measures, all in the view's pixels. It reads [text]. [key] names it for what is done
 * with it ([SketchSizeActions]). Where [place] is given, its text was dragged there. One that is [linked] follows something,
 * a parameter or another size, and has a link before its text, with these words for a screen reader.
 */
@Immutable
public sealed class SketchSize(
    public val text: String, public val key: Any?, public val place: Offset?, public val look: SketchSizeLook, public val linked: String?,
) {
    /**
     * A length from [from] to [to]. With a [side], the direction from the line that it is set off to, it is drawn beside what
     * it measures with extension lines, and else on it.
     */
    public class Span(
        public val from: Offset, public val to: Offset, public val side: Offset?, text: String,
        key: Any? = null, place: Offset? = null, look: SketchSizeLook = SketchSizeLook.INTERACTIVE, linked: String? = null,
    ) : SketchSize(text, key, place, look, linked)

    /** A radius from its [centre] to the arc at [to]. */
    public class Radius(
        public val centre: Offset, public val to: Offset, text: String,
        key: Any? = null, place: Offset? = null, look: SketchSizeLook = SketchSizeLook.INTERACTIVE, linked: String? = null,
    ) : SketchSize(text, key, place, look, linked)

    /** An angle at [vertex]: along its [arc], whose places are evenly apart and odd in number, and with a line to the end of each of the [arms]. */
    public class Angle(
        public val vertex: Offset, public val arc: List<Offset>, public val arms: List<Offset>, text: String,
        key: Any? = null, place: Offset? = null, look: SketchSizeLook = SketchSizeLook.INTERACTIVE, linked: String? = null,
    ) : SketchSize(text, key, place, look, linked)
}

/** What is done with the sizes that have a key. Of those the text is pressed and dragged where it stands; it hears no others. */
@Stable
public class SketchSizeActions(
    /** Its text is pressed, so its field is to open. */
    public val onOpen: (key: Any) -> Unit,
    /** The right button is pressed on it, whose middle is there. */
    public val onMenu: ((key: Any, at: Offset) -> Unit)? = null,
    /** Its text is dragged, so that its middle would be there. Null at the end of the drag. */
    public val onDrag: ((key: Any, to: Offset?) -> Unit)? = null,
)

/**
 * The [sizes] of what is drawn as drawings dimension a part: a length beside its line with extension lines and arrows, a radius
 * from its centre. Each reads in the colour of its arrows with no ground behind it, parallel to its arrow and upright: in a
 * gap in the middle of an arrow long enough to hold it, beside a shorter one. The texts keep clear of each other, and of
 * the panels that stand over the view at [covered], where that can be.
 *
 * With [actions] the texts that have a key are pressed to open them. Where the one with the key [open] stands, [field] is
 * shown in its place: an [OnModelField] with no width of its own, or an [OnModelText], both as wide as their text. It calls [unplaced] where that one has no place on the view. A size
 * that a tool is drawing now has no key: while it is typed, [typed] is where it stands in [sizes], and [field] stays inside
 * the view.
 * While a constraint waits for its picks give no [actions]: every press goes through the sizes.
 */
@Composable
public fun SketchSizes(
    sizes: List<SketchSize>,
    actions: SketchSizeActions? = null,
    covered: List<Rect> = emptyList(),
    open: Any? = null,
    typed: Int? = null,
    unplaced: () -> Unit = {},
    field: @Composable () -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    val colors = Ditto.colors
    val density = LocalDensity.current
    val base = Ditto.type.small
    val looks = remember(colors, base, measurer) {
        SketchSizeLook.entries.associateWith { look ->
            Style(look.line(colors), base.copy(color = look.words(colors), shadow = Shadow(colors.surface, Offset.Zero, HALO)), measurer)
        }
    }
    val styles = sizes.map { looks.getValue(it.look) }
    val written = sizes.mapTo(HashSet()) { it.text }
    for (style in looks.values) style.keep(written)
    val mark = with(density) { (LINK_MARK + LINK_SPACE).roundToPx() }
    val extents = sizes.mapIndexed { index, size ->
        styles[index].size(size.text).let { if (size.linked == null || size.key == null) it else IntSize(it.width + mark, it.height) }
    }
    val labels = sizes.mapIndexed { index, size -> Label(density.placeOf(size, extents[index]), extents[index], isFixed = size.place != null) }
    val places = apart(labels, with(density) { APART.toPx() }, covered)
    val opened = if (open == null) -1 else sizes.indexOfFirst { it.key == open }
    if (opened >= 0 && places[opened] == null) LaunchedEffect(open) { unplaced() }
    val boxes = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        // No line is ever drawn through text, a size's own or another's: every line stops at every text's box.
        boxes.rewind()
        places.forEachIndexed { index, place -> place?.let { boxes.textBox(it, extents[index], GAP_PAD.toPx()) } }
        clipPath(boxes, ClipOp.Difference) {
            sizes.forEachIndexed { index, size -> drawSize(size, styles[index], places[index], extents[index]) }
        }
        // First stroked in black a pixel wider all round, then in its own colour over that, so it reads on any ground.
        for (outline in listOf(OUTLINE.toPx(), 0f)) {
            sizes.forEachIndexed { index, size ->
                if (size.key == null && index != typed) places[index]?.let { drawLabel(size.text, it, styles[index], outline) }
            }
        }
    }
    sizes.forEachIndexed { index, size ->
        val place = places[index]
        val name = size.key
        if (place == null || name == null) return@forEachIndexed
        // The same by its key wherever it stands in the list, so that one that is open keeps the keyboard and what is typed.
        key(name) {
            if (index == opened) {
                Centred(place.centre, content = field)
            } else {
                Centred(place.centre) { Written(size, styles[index], if (actions == null) Modifier.rotate(place.angle) else Modifier.pressed(name, place, actions)) }
            }
        }
    }
    typed?.let(sizes::getOrNull)?.let { Centred(places[typed]?.centre ?: it.anchor, isInside = true, content = field) }
}

private fun SketchSizeLook.line(colors: DittoColors): Color = when (this) {
    SketchSizeLook.INTERACTIVE -> colors.primary
    SketchSizeLook.INFORMATION -> colors.outline
}

private fun SketchSizeLook.words(colors: DittoColors): Color = when (this) {
    SketchSizeLook.INTERACTIVE -> colors.primary
    SketchSizeLook.INFORMATION -> colors.onSurfaceVariant
}

/** Where the field of a size stands that has no place for its text. */
private val SketchSize.anchor: Offset get() = when (this) {
    is SketchSize.Span -> to
    is SketchSize.Radius -> to
    is SketchSize.Angle -> vertex
}

/** What the text of a size at [place] hears of the pointer: presses, drags and the right button. */
@Composable
private fun Modifier.pressed(name: Any, place: Place, actions: SketchSizeActions): Modifier {
    val centre by rememberUpdatedState(place.centre)
    val now by rememberUpdatedState(actions)
    val dragged = if (actions.onDrag == null) this else pointerInput(name) {
        var from = Offset.Zero
        var gone = Offset.Zero
        detectDragGestures(
            onDragStart = {
                from = centre
                gone = Offset.Zero
            },
            onDragEnd = { now.onDrag?.invoke(name, null) },
            onDragCancel = { now.onDrag?.invoke(name, null) },
        ) { change, by ->
            change.consume()
            gone += by
            now.onDrag?.invoke(name, from + gone)
        }
    }
    val menu = if (actions.onMenu == null) Modifier else Modifier.pointerInput(name) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                for (change in event.changes) change.consume()
                now.onMenu?.invoke(name, centre)
            }
        }
    }
    return dragged.rotate(place.angle).pointerHoverIcon(PointerIcon.Hand).then(menu).focusProperties { canFocus = false }.clickable { now.onOpen(name) }
}

/** The text of [size]. */
@Composable
private fun Written(size: SketchSize, style: Style, modifier: Modifier) {
    Row(modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (size.linked != null) {
            Icon(SketchIcons.Link, size.linked, size = LINK_MARK, tint = style.text.color)
            Spacer(Modifier.width(LINK_SPACE))
        }
        OutlinedText(remember(size.text) { sizeWords(size.text) }, style.text)
    }
}

/** [text] with a black outline round each letter, under its shadow, then over that in its own colour, so it reads on any ground. */
@Composable
private fun OutlinedText(text: AnnotatedString, style: TextStyle) {
    val width = with(LocalDensity.current) { OUTLINE.toPx() * 2 }
    Box {
        // The outline is no text of its own: the words are read once.
        Text(text, Modifier.clearAndSetSemantics {}, style.copy(drawStyle = Stroke(width, join = StrokeJoin.Round)), Color.Black)
        Text(text, style = style.copy(shadow = Shadow.None), color = style.color)
    }
}

/** [content] with its middle at [at], or as near to it as it stays inside. */
@Composable
private fun Centred(at: Offset, isInside: Boolean = false, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val placed = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            fun start(middle: Float, extent: Int, limit: Int): Int =
                (middle - extent / 2f).roundToInt().let { if (isInside) it.coerceAtMost(limit - extent).coerceAtLeast(0) else it }
            for (one in placed) one.place(IntOffset(start(at.x, one.width, constraints.maxWidth), start(at.y, one.height, constraints.maxHeight)))
        }
    }
}

/** How sizes are drawn: the colour of their lines and arrows, and their text, in the same colour, measured by [measurer]. */
private class Style(val line: Color, val text: TextStyle, val measurer: TextMeasurer) {
    private val measured = HashMap<String, TextLayoutResult>()

    fun keep(labels: Set<String>) {
        if (measured.isNotEmpty()) measured.keys.retainAll(labels)
    }

    fun layout(label: String): TextLayoutResult = measured.getOrPut(label) { measurer.measure(sizeWords(label), text) }

    fun size(label: String): IntSize = layout(label).size
}

/** Where a size's text goes: its [centre], its [angle] in degrees, and whether it sits in a [gap] in its line. */
internal class Place(val centre: Offset, val angle: Float, val gap: Boolean)

/** What a size's text is to be placed at: where it reads best, [size] pixels, and whether it was put there by hand. */
internal class Label(val place: Place?, val size: IntSize, val isFixed: Boolean)

/**
 * [labels] kept apart, so no size's text is drawn over another's or under what [covered] holds: those put by hand where
 * they were put, first, then each other where it reads best or, where that is taken, moved square to its line, [step]
 * pixels at a time beyond its own height, to the nearest place that is free, as far as it takes to come out from under
 * what covers it; where none is near, where it reads best.
 */
internal fun apart(labels: List<Label>, step: Float, covered: List<Rect>): List<Place?> {
    val taken = covered.toMutableList()
    val placed = arrayOfNulls<Place>(labels.size)
    for (index in labels.indices.sortedBy { !labels[it].isFixed }) {
        val label = labels[index]
        val place = label.place ?: continue
        val chosen = if (label.isFixed) place else {
            val radians = place.angle * PI.toFloat() / HALF_TURN
            val unit = label.size.height + step
            val square = Offset(-sin(radians), cos(radians)) * unit
            val box = boxOf(place, label.size)
            val tries = covered.filter { it.overlaps(box) }.maxOfOrNull { ceil(max(it.width, it.height) / unit).toInt() + 1 }?.coerceAtLeast(TRIES) ?: TRIES
            (listOf(0) + (1..tries).flatMap { listOf(it, -it) }).asSequence()
                .map { if (it == 0) place else Place(place.centre + square * it.toFloat(), place.angle, gap = false) }
                .firstOrNull { tried -> taken.none { it.overlaps(boxOf(tried, label.size)) } } ?: place
        }
        placed[index] = chosen
        taken += boxOf(chosen, label.size)
    }
    return placed.toList()
}

/** The upright box round text [size] pixels at [place], turned as it is drawn. */
private fun boxOf(place: Place, size: IntSize): Rect {
    val radians = place.angle * PI.toFloat() / HALF_TURN
    val (c, s) = abs(cos(radians)) to abs(sin(radians))
    val half = Offset(c * size.width + s * size.height, s * size.width + c * size.height) / 2f
    return Rect(place.centre - half, place.centre + half)
}

/** Where a length's line is drawn: on what it measures, or set off beside it to the unit direction [side]. */
private class SpanLine(val from: Offset, val to: Offset, val start: Offset, val end: Offset, val side: Offset?)

/** Null only where its ends are too near to tell apart. */
private fun Density.lineOf(span: SketchSize.Span): SpanLine? {
    val along = span.to - span.from
    val length = along.getDistance()
    if (length < MIN_SPAN.toPx()) return null
    val square = Offset(-along.y, along.x) / length
    // Dragged, the line runs through where its text was put, set off as far from what it measures as that is.
    span.place?.let { place ->
        val off = (place - span.from).let { it.x * square.x + it.y * square.y }
        return SpanLine(span.from, span.to, span.from + square * off, span.to + square * off, if (off == 0f) null else square * sign(off))
    }
    val away = span.side ?: return SpanLine(span.from, span.to, span.from, span.to, null)
    val side = if (away.x * square.x + away.y * square.y < 0f) -square else square
    return (side * GAP.toPx()).let { SpanLine(span.from, span.to, span.from + it, span.to + it, side) }
}

/** The line that the text of [size] goes along, and the side it is set off to; null for an angle. */
private fun Density.alongOf(size: SketchSize): Triple<Offset, Offset, Offset?>? = when (size) {
    is SketchSize.Span -> lineOf(size)?.let { Triple(it.start, it.end, it.side) }
    is SketchSize.Radius -> Triple(size.centre, size.to, null)
    is SketchSize.Angle -> null
}

/** Where the text of [size], [extent] pixels, goes: where it was dragged to, else where it reads best. */
internal fun Density.placeOf(size: SketchSize, extent: IntSize): Place? {
    val at = size.place ?: return bestPlace(size, extent)
    if (size is SketchSize.Angle) return Place(at, 0f, gap = false)
    val (start, end) = alongOf(size) ?: return null
    return draggedPlace(at, start, end, extent.width / 2f + GAP_PAD.toPx())
}

/**
 * Along its line, upright, in a gap in the middle where the line is long enough to hold it with room for both arrows, else
 * beside the line, on its outer side.
 */
private fun Density.bestPlace(size: SketchSize, extent: IntSize): Place? {
    if (size is SketchSize.Angle) return outsideArc(size, extent)
    val (start, end, side) = alongOf(size) ?: return null
    val along = end - start
    val length = along.getDistance()
    if (length == 0f) return null
    val unit = along / length
    val angle = upright((atan2(along.y, along.x) * DEGREES_PER_RADIAN / PI).toFloat())
    val middle = (start + end) / 2f
    val half = extent.width / 2f + GAP_PAD.toPx()
    if (length >= 2 * (half + ARROW_LENGTH.toPx())) return Place(middle, angle, gap = true)
    // Beside a short line: on the side it is set off to, or above it; where its arrows point in from outside, past one of them.
    val at = if (hasArrowsInside(length)) {
        val square = side ?: Offset(unit.y, -unit.x).let { if (it.y > 0) -it else it }
        middle + square * (extent.height / 2f + BESIDE.toPx())
    } else {
        pastEnd(size, start, end, (ARROW_LENGTH + OUTSIDE_TAIL + GAP_PAD).toPx() + half)
    }
    return Place(at, angle, gap = false)
}

/** Where text goes past a short line's arrows, [reach] pixels on: past a radius's arc, or past a length's right-hand end. */
private fun pastEnd(size: SketchSize, start: Offset, end: Offset, reach: Float): Offset {
    val unit = (end - start) / (end - start).getDistance()
    return if (size is SketchSize.Radius || unit.x >= 0f) end + unit * reach else start - unit * reach
}

/**
 * Where text dragged to [at] stands: there, upright along its line from [start] to [end]; in a gap in the line where it
 * lies on it, [half] its width inside both ends.
 */
private fun draggedPlace(at: Offset, start: Offset, end: Offset, half: Float): Place {
    val way = end - start
    val length = way.getDistance()
    val unit = if (length == 0f) Offset(1f, 0f) else way / length
    val angle = upright((atan2(way.y, way.x) * DEGREES_PER_RADIAN / PI).toFloat())
    val along = (at - start).let { it.x * unit.x + it.y * unit.y }
    val across = (at - start).let { it.x * unit.y - it.y * unit.x }
    return Place(at, angle, gap = abs(across) < ON_LINE && along - half > 0f && along + half < length)
}

/** Just outside the arc's middle, away from its vertex, upright. */
private fun Density.outsideArc(angle: SketchSize.Angle, extent: IntSize): Place? {
    val middle = angle.arc.getOrNull(angle.arc.size / 2) ?: return null
    val out = (middle - angle.vertex).let { if (it.getDistance() == 0f) Offset(0f, -1f) else it / it.getDistance() }
    val reach = (abs(out.x) * extent.width + abs(out.y) * extent.height) / 2 + BESIDE.toPx()
    return Place(middle + out * reach, 0f, gap = false)
}

/** [degrees] turned by a half turn where text at it would read upside down. */
private fun upright(degrees: Float): Float = when {
    degrees > QUARTER -> degrees - HALF_TURN
    degrees <= -QUARTER -> degrees + HALF_TURN
    else -> degrees
}

/** The lines and arrows of [size], whose text is [extent] pixels at [place]. */
private fun DrawScope.drawSize(size: SketchSize, style: Style, place: Place?, extent: IntSize) {
    val half = extent.width / 2f + GAP_PAD.toPx()
    // The gap left in the line for the text, where the text is.
    val gap = place?.takeIf { it.gap }?.let { Gap(it.centre, half) }
    val dragged = place?.takeIf { size.place != null && !it.gap }
    when (size) {
        is SketchSize.Span -> lineOf(size)?.let { line ->
            span(line, gap, style)
            // Text dragged past either end is reached by the line drawn on to it.
            dragged?.let { beyond(line, it.centre, half, style) }
        }
        is SketchSize.Radius -> radius(size, gap, style, dragged?.let { Gap(it.centre, half) })
        is SketchSize.Angle -> angle(size, style)
    }
}

/** A size's [text] where [place] puts it, or only the [outline] round its letters, with the shadow. */
private fun DrawScope.drawLabel(text: String, place: Place, style: Style, outline: Float) {
    val layout = style.layout(text)
    rotate(place.angle, pivot = place.centre) {
        val at = place.centre - Offset(layout.size.width / 2f, layout.size.height / 2f)
        if (outline > 0f) {
            drawText(layout, Color.Black, at, drawStyle = Stroke(outline * 2, join = StrokeJoin.Round))
        } else {
            drawText(layout, topLeft = at, shadow = Shadow.None)
        }
    }
}

/** Adds the box that text [size] pixels takes where [place] puts it, [pad] round it, turned as the text is. */
private fun Path.textBox(place: Place, size: IntSize, pad: Float) {
    val (halfWidth, halfHeight) = size.width / 2f + pad to size.height / 2f + pad
    val turn = place.angle * PI.toFloat() / HALF_TURN
    val corners = listOf(Offset(-halfWidth, -halfHeight), Offset(halfWidth, -halfHeight), Offset(halfWidth, halfHeight), Offset(-halfWidth, halfHeight))
        .map { place.centre + Offset(it.x * cos(turn) - it.y * sin(turn), it.x * sin(turn) + it.y * cos(turn)) }
    moveTo(corners[0].x, corners[0].y)
    for (corner in corners.drop(1)) lineTo(corner.x, corner.y)
    close()
}

/** A gap left in a size's line for its text: centred where the text is, [half] wide either side. */
private class Gap(val at: Offset, val half: Float)

/** A length: on what it measures with arrows at both ends, or set off beside it with extension lines back to it; open at [gap] for its text. */
private fun DrawScope.span(line: SpanLine, gap: Gap?, style: Style) {
    line.side?.let { side ->
        val overshoot = side * EXTENSION_OVERSHOOT.toPx()
        val start = side * EXTENSION_START.toPx()
        drawLine(style.line, line.from + start, line.start + overshoot, THIN.toPx())
        drawLine(style.line, line.to + start, line.end + overshoot, THIN.toPx())
    }
    if (hasArrowsInside((line.end - line.start).getDistance())) {
        gapped(line.start, line.end, gap, style)
        arrow(line.end, line.end - line.start, style)
        arrow(line.start, line.start - line.end, style)
    } else {
        // Too short to hold its arrows: they point in from outside, on its line drawn on past both ends.
        val out = (line.end - line.start) / (line.end - line.start).getDistance()
        val tail = out * (ARROW_LENGTH + OUTSIDE_TAIL).toPx()
        drawLine(style.line, line.start - tail, line.end + tail, LINE.toPx())
        arrow(line.end, -out, style)
        arrow(line.start, out, style)
    }
}

/** Whether a size's line [length] pixels long holds its two arrows between its ends; else they point in from outside. */
private fun Density.hasArrowsInside(length: Float): Boolean = length >= (ARROW_LENGTH * 2 + ARROWS_APART).toPx()

/** An arrow from outside a short line from [other] to [tip], its tip at [tip], the line drawn on past it for its tail. */
private fun DrawScope.pointingIn(tip: Offset, other: Offset, style: Style) {
    val out = (tip - other) / (tip - other).getDistance()
    drawLine(style.line, other, tip + out * (ARROW_LENGTH + OUTSIDE_TAIL).toPx(), LINE.toPx())
    arrow(tip, -out, style)
}

/** An angle's arc, from one arm round to the other, with an arrow at each end pointing along the arc, and its arms. */
private fun DrawScope.angle(angle: SketchSize.Angle, style: Style) {
    val points = angle.arc
    if (points.size <= 2) return
    for (arm in angle.arms) drawLine(style.line, angle.vertex, arm, LINE.toPx())
    points.zipWithNext { a, b -> drawLine(style.line, a, b, LINE.toPx()) }
    arrow(points.first(), points.first() - points[1], style)
    arrow(points.last(), points.last() - points[points.size - 2], style)
}

/**
 * A radius: from a dot at the centre to an arrow on the arc, open at [gap] for its text; with its text dragged off the line,
 * past the arc, [beyond], drawn on to the text there.
 */
private fun DrawScope.radius(radius: SketchSize.Radius, gap: Gap?, style: Style, beyond: Gap?) {
    val (centre, to) = radius.centre to radius.to
    val length = (to - centre).getDistance()
    if (length < MIN_SPAN.toPx()) return
    drawCircle(style.line, CENTRE_DOT.toPx(), centre)
    if (beyond == null && !hasArrowsInside(length)) return pointingIn(to, centre, style)
    val half = beyond?.half ?: 0f
    val out = beyond?.let { it.at - centre }?.takeIf { it.getDistance() > length + half }
    if (out == null) {
        gapped(centre, to, gap, style)
    } else {
        drawLine(style.line, centre, centre + out * (1 - half / out.getDistance()), LINE.toPx())
    }
    arrow(to, to - centre, style)
}

/** A line on from [line]'s nearer end to text at [at] dragged past it, stopping [short] of its middle. */
private fun DrawScope.beyond(line: SpanLine, at: Offset, short: Float, style: Style) {
    val end = listOf(line.start, line.end).minBy { (it - at).getDistance() }
    val way = at - end
    val length = way.getDistance()
    if (length > short) drawLine(style.line, end, end + way * ((length - short) / length), LINE.toPx())
}

/** A line from [from] to [to], open where there is a [gap]. */
private fun DrawScope.gapped(from: Offset, to: Offset, gap: Gap?, style: Style) {
    if (gap == null) return drawLine(style.line, from, to, LINE.toPx())
    val unit = (to - from) / (to - from).getDistance()
    // The gap's place along the line is the text's, which may have been dragged off the middle.
    val at = from + unit * ((gap.at.x - from.x) * unit.x + (gap.at.y - from.y) * unit.y)
    drawLine(style.line, from, at - unit * gap.half, LINE.toPx())
    drawLine(style.line, at + unit * gap.half, to, LINE.toPx())
}

/** An arrowhead with its tip at [tip], pointing along [direction]. */
private fun DrawScope.arrow(tip: Offset, direction: Offset, style: Style) {
    val unit = direction / direction.getDistance()
    val base = tip - unit * ARROW_LENGTH.toPx()
    val square = Offset(-unit.y, unit.x) * ARROW_HALF_WIDTH.toPx()
    val head = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + square.x, base.y + square.y)
        lineTo(base.x - square.x, base.y - square.y)
        close()
    }
    drawPath(head, style.line)
}

private const val HALO = 4f

/** How wide the black outline round a size's text is, each side. */
private val OUTLINE = 1.dp
private const val DEGREES_PER_RADIAN = 180.0
private const val QUARTER = 90f
private const val HALF_TURN = 180f

// A size whose line is so short that its ends cannot be told apart is not drawn. A line too short to hold its two arrows
// this far apart has them point in from outside, each on a tail this long past it.
private val MIN_SPAN = 4.dp
private val ARROWS_APART = 4.dp
private val OUTSIDE_TAIL = 6.dp

private val GAP = 28.dp

// Text kept off other text by this much more than its own height, at most this many steps either side; dragged text
// within this many pixels of its line is on it.
private val APART = 2.dp
private const val TRIES = 4
private const val ON_LINE = 1f
private val GAP_PAD = 4.dp

// The link before the text of a size that follows something, and the room after it.
private val LINK_MARK = 12.dp
private val LINK_SPACE = 2.dp

private val BESIDE = 4.dp
private val EXTENSION_START = 4.dp
private val EXTENSION_OVERSHOOT = 6.dp
private val THIN = 1.dp
private val LINE = 1.2.dp
private val ARROW_LENGTH = 8.dp
private val ARROW_HALF_WIDTH = 3.dp
private val CENTRE_DOT = 2.5.dp
