package com.isycat.compose.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.Escapes
import com.isycat.compose.behaviour.LocalEscapes
import com.isycat.compose.fields.writtenNumber
import com.isycat.compose.lists.ScrollColumn
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoColors
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

/** Something on a track, by its [key]: a moment where [to] is null, a clip where it is not. */
public class Moment(public val key: Any, public val at: Double, public val to: Double? = null, public val name: String = "", public val color: Color = Color.Unspecified) {
    internal val end get() = to ?: at
}

public class Track(public val key: Any, public val name: String, public val moments: List<Moment>)

/** What becomes of a timeline's moments; each but a scrub is one undo step. */
public interface TimelineActions {
    /** The current moment goes [to] here, again and again while the ruler is dragged. */
    public fun onScrub(to: Double)

    /** Space: plays from the current moment, and stops there when it is playing. */
    public fun onPlay()

    /** Shift Space: back to the start. */
    public fun onStart()
    public fun onChoose(moments: Set<Any>)
    public fun onMove(moments: Set<Any>, by: Double)

    /** [moments] are spread [by] so many times as far from [from], where they stay. */
    public fun onStretch(moments: Set<Any>, from: Double, by: Double)
}

/** Which stretch of time a timeline shows: from [start], [perUnit] pixels to a unit. */
@Stable
public class TimelineLook(start: Double = 0.0, perUnit: Double = 0.0) {
    public var start: Double by mutableStateOf(start)

    /** Nought until it first shows, when everything is fitted in. */
    public var perUnit: Double by mutableStateOf(perUnit)
    internal var width by mutableStateOf(0f)

    /** Shows all of [length]. */
    public fun fit(length: Double) {
        if (width <= 0f || length <= 0.0) return
        start = 0.0
        perUnit = width * 0.96 / length
    }

    /** Nearer or farther by [factor], the moment under [x] staying there. */
    public fun zoomAt(x: Float, factor: Double) {
        val under = timeAt(x)
        perUnit *= factor
        start = maxOf(0.0, under - x / perUnit)
    }

    public fun timeAt(x: Float): Double = start + x / perUnit
    public fun xOf(time: Double): Float = ((time - start) * perUnit).toFloat()
}

private sealed interface Hand {
    class Moving(val moments: Set<Any>, val by: Double) : Hand
    class Stretching(val moments: Set<Any>, val from: Double, val by: Double) : Hand
    class Boxing(val box: Rect) : Hand
}

/**
 * Things in time: keys, clips, notes, on [tracks] under a ruler. [now], the current moment, is read as it is drawn, so
 * that playing composes nothing.
 *
 * Dragging the ruler scrubs. A box dragged over the tracks chooses, and the edges of what is chosen stretch it in time.
 * Things hold to the ruler's ticks, to now and to each other within 6; Alt lets go. The wheel with Ctrl zooms at the
 * pointer, with Shift goes along; Home shows everything, Space plays and stops, Shift Space goes back to the start.
 */
@Composable
public fun Timeline(
    tracks: List<Track>,
    now: () -> Double,
    length: Double,
    chosen: Set<Any>,
    actions: TimelineActions,
    modifier: Modifier = Modifier,
    look: TimelineLook = remember { TimelineLook() },
    /** How the ruler writes a moment: a frame, seconds, bars. */
    label: (Double) -> String = { writtenNumber(it) },
) {
    val colors = Ditto.colors
    val measurer = rememberTextMeasurer(64)
    val (small, caption) = Ditto.type.small to Ditto.type.caption
    val escapes = LocalEscapes.current
    val does by rememberUpdatedState(actions)
    val shown by rememberUpdatedState(tracks)
    val lit by rememberUpdatedState(chosen)
    val long by rememberUpdatedState(length)
    val time by rememberUpdatedState(now)
    var hand by remember { mutableStateOf<Hand?>(null) }
    val focus = remember { FocusRequester() }
    val density = LocalDensity.current
    val names = with(density) { NAMES.toPx() }
    val row = with(density) { TRACK.toPx() }

    fun all() = shown.flatMap { it.moments }

    fun held(time: Double, free: Boolean, leave: Set<Any>, reach: Float, tick: Float): Double {
        if (free) return time
        val step = numberStep(look.perUnit.toFloat(), tick).let { it / partsOf(it) }
        val others = all().filter { it.key !in leave }.flatMap { listOfNotNull(it.at, it.to) }
        return (others + time() + (time / step).roundToLong() * step).minBy { abs(it - time) }.takeIf { abs(it - time) * look.perUnit <= reach } ?: time
    }

    val keys = Modifier.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.Spacebar -> if (event.isShiftPressed) does.onStart() else does.onPlay()
            Key.MoveHome -> look.fit(long)
            else -> return@onKeyEvent false
        }
        true
    }
    val wheel = Modifier.pointerInput(look) {
        awaitEachGesture {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.first()
            val by = change.scrollDelta.let { if (it.y != 0f) it.y else it.x }
            val on = event.keyboardModifiers
            if (event.type == PointerEventType.Press) focus.requestFocus()
            if (event.type != PointerEventType.Scroll || !(on.isCtrlPressed || on.isMetaPressed || on.isShiftPressed)) return@awaitEachGesture
            if (on.isShiftPressed) look.start = maxOf(0.0, look.start + by * 40 / look.perUnit) else look.zoomAt(change.position.x - names, 1.15.pow(-by.toDouble()))
            change.consume()
        }
    }
    val scrub = Modifier.pointerInput(look) {
        awaitEachGesture {
            val down = awaitPointerEvent().takeIf { it.type == PointerEventType.Press }?.changes?.first() ?: return@awaitEachGesture
            if (down.position.x < names) return@awaitEachGesture
            down.consume()
            does.onScrub(look.timeAt(down.position.x - names).coerceIn(0.0, long))
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
                does.onScrub(look.timeAt(change.position.x - names).coerceIn(0.0, long))
            }
        }
    }
    val arrange = Modifier.pointerInput(look) {
        val (snap, tick) = 6.dp.toPx() to NUMBERS.toPx()
        awaitEachGesture {
            val event = awaitPointerEvent()
            val down = event.changes.first()
            if (event.type != PointerEventType.Press || down.isConsumed || event.buttons.isSecondaryPressed || down.position.x < names) return@awaitEachGesture
            down.consume()
            if (event.buttons.isTertiaryPressed) {
                go(escapes, down, {}, { by, _ -> look.start = maxOf(0.0, look.start - by.x / look.perUnit) }, stepwise = true) {}
                return@awaitEachGesture
            }
            val at = down.position - Offset(names, 0f)
            val more = event.keyboardModifiers.let { it.isShiftPressed || it.isCtrlPressed || it.isMetaPressed }
            val edges = spanOf(all(), lit)
            val edge = edges?.toList()?.firstOrNull { abs(look.xOf(it) - at.x) <= 5.dp.toPx() }
            val under = momentAt(shown, look, at, row)
            when {
                under != null -> {
                    val took = under.key !in lit
                    val moved = if (took && !more) setOf(under.key) else lit + under.key
                    if (took) does.onChoose(moved)
                    val went = go(escapes, down, { hand = null }, { by, on ->
                        val to = held(under.at + by.x / look.perUnit, on.keyboardModifiers.isAltPressed, moved, snap, tick)
                        val first = all().filter { it.key in moved }.minOf { it.at }
                        hand = Hand.Moving(moved, maxOf(to - under.at, -first))
                    }) { (hand as? Hand.Moving)?.takeIf { it.by != 0.0 }?.let { does.onMove(it.moments, it.by) } }
                    if (!went && !took) does.onChoose(if (more) lit - under.key else setOf(under.key))
                }
                edges != null && edge != null -> {
                    val from = if (edge == edges.first) edges.second else edges.first
                    val those = lit
                    go(escapes, down, { hand = null }, { by, on ->
                        val to = held(edge + by.x / look.perUnit, on.keyboardModifiers.isAltPressed, those, snap, tick)
                        hand = Hand.Stretching(those, from, ((to - from) / (edge - from)).coerceAtLeast(0.01))
                    }) { (hand as? Hand.Stretching)?.let { does.onStretch(it.moments, it.from, it.by) } }
                }
                else -> {
                    val before = if (more) lit else emptySet()
                    val went = go(escapes, down, { hand = null }, { by, _ -> hand = Hand.Boxing(Rect(minOf(at.x, at.x + by.x), minOf(at.y, at.y + by.y), maxOf(at.x, at.x + by.x), maxOf(at.y, at.y + by.y))) }) {
                        val box = (hand as? Hand.Boxing)?.box ?: return@go
                        does.onChoose(before + shown.flatMapIndexed { index, track -> track.moments.filter { boxOf(it, index, look, row).overlaps(box) }.map { it.key } })
                    }
                    if (!went && !more && lit.isNotEmpty()) does.onChoose(emptySet())
                }
            }
        }
    }

    val ruled = Modifier.drawWithContent {
        // Behind everything, a line down from each number.
        if (look.perUnit > 0) clipRect(left = names) { ticks(look, names) { x, value -> if (value != null) drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, size.height)) } }
        drawContent()
        if (look.perUnit > 0) clipRect(left = names - HEAD.toPx() / 2) {
            val x = names + look.xOf(now())
            if (x >= names - 1) {
                drawLine(colors.primary, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                val half = HEAD.toPx() / 2
                drawPath(pathOf(listOf(Offset(x - half, 0f), Offset(x + half, 0f), Offset(x + half, half), Offset(x, half * 2), Offset(x - half, half))), colors.primary)
            }
        }
    }
    Column(
        modifier.clipToBounds().focusRequester(focus).then(keys).focusable().then(wheel)
            .onSizeChanged {
                look.width = it.width - names
                if (look.perUnit <= 0.0) look.fit(length)
            }.then(ruled),
    ) {
        Canvas(Modifier.fillMaxWidth().height(RULER).then(scrub)) {
            if (look.perUnit > 0) clipRect(left = names) {
                ticks(look, names) { x, value ->
                    if (value == null) drawLine(colors.outlineVariant, Offset(x, size.height - 4.dp.toPx()), Offset(x, size.height))
                    else drawText(measurer.measure(label(value), caption), colors.onSurfaceVariant, Offset(x + 4.dp.toPx(), 3.dp.toPx()))
                }
            }
        }
        ScrollColumn {
            Canvas(Modifier.fillMaxWidth().height(TRACK * tracks.size).then(arrange)) {
                tracks.forEachIndexed { index, track ->
                    val name = measurer.measure(track.name, small, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = (names - 16.dp.toPx()).toInt().coerceAtLeast(0)))
                    drawText(name, colors.onSurface, Offset(4.dp.toPx(), row * index + (row - name.size.height) / 2))
                }
                if (look.perUnit > 0) clipRect(left = names - 8.dp.toPx()) {
                    val place = hand
                    fun moved(it: Double, key: Any) = when (place) {
                        is Hand.Moving -> if (key in place.moments) it + place.by else it
                        is Hand.Stretching -> if (key in place.moments) place.from + (it - place.from) * place.by else it
                        else -> it
                    }
                    spanOf(tracks.flatMap { it.moments }, chosen)?.let { (from, to) ->
                        val any = chosen.first()
                        val (a, b) = listOf(moved(from, any), moved(to, any)).map { names + look.xOf(it) }
                        drawRect(colors.primary.copy(alpha = 0.08f), Offset(a, 0f), Size(b - a, size.height))
                        for (x in listOf(a, b)) drawLine(colors.primary, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    }
                    tracks.forEachIndexed { index, track ->
                        for (moment in track.moments) moment(
                            names + look.xOf(moved(moment.at, moment.key)), moment.to?.let { names + look.xOf(moved(it, moment.key)) }, row * (index + 0.5f), moment, moment.key in chosen, colors, measurer, caption,
                        )
                    }
                    (place as? Hand.Boxing)?.box?.translate(names, 0f)?.let {
                        drawRect(colors.primary.copy(alpha = 0.12f), it.topLeft, it.size)
                        drawRect(colors.primary, it.topLeft, it.size, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Rings a view in the colour of an error while changes are being recorded, so that nobody records unawares. */
public fun Modifier.recording(on: Boolean): Modifier = if (!on) this else composed {
    val color = Ditto.colors.error
    drawWithContent {
        drawContent()
        drawRect(color, Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}

/** The ruler's ticks where they are drawn, each with its value where it has a number. */
private inline fun DrawScope.ticks(look: TimelineLook, names: Float, each: (x: Float, value: Double?) -> Unit) {
    val step = numberStep(look.perUnit.toFloat(), NUMBERS.toPx())
    val parts = partsOf(step)
    val last = (look.timeAt(size.width - names) / step * parts).toInt()
    for (tick in floor(look.start / step).toInt() * parts..last) each(names + look.xOf(tick * step / parts), if (tick % parts == 0) tick / parts * step else null)
}

private fun DrawScope.moment(x: Float, to: Float?, middle: Float, moment: Moment, lit: Boolean, colors: DittoColors, measurer: TextMeasurer, style: TextStyle) {
    if (to == null) {
        val half = 8.dp.toPx()
        return drawPath(pathOf(listOf(Offset(x, middle - half), Offset(x + half, middle), Offset(x, middle + half), Offset(x - half, middle))), if (lit) colors.primary else moment.color.takeIf { it != Color.Unspecified } ?: colors.onSurfaceVariant)
    }
    val tall = 24.dp.toPx()
    val (at, size) = Offset(x, middle - tall / 2) to Size(to - x, tall)
    drawRoundRect(moment.color.takeIf { it != Color.Unspecified }?.copy(alpha = 0.6f) ?: colors.secondaryContainer, at, size, CornerRadius(6.dp.toPx()))
    if (lit) drawRoundRect(colors.primary, at + Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), tall - 2.dp.toPx()), CornerRadius(5.dp.toPx()), Stroke(2.dp.toPx()))
    val room = (size.width - 16.dp.toPx()).toInt()
    if (moment.name.isEmpty() || room < 12.dp.toPx()) return
    val name = measurer.measure(moment.name, style, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
    drawText(name, colors.onSurface, Offset(x + 8.dp.toPx(), middle - name.size.height / 2f))
}

/** From the first to the last of what is [chosen]; null where it is not spread out. */
private fun spanOf(moments: List<Moment>, chosen: Set<Any>): Pair<Double, Double>? {
    val those = moments.filter { it.key in chosen }
    if (those.size < 2) return null
    val (from, to) = those.minOf { it.at } to those.maxOf { it.end }
    return if (to > from) from to to else null
}

private fun PointerInputScope.boxOf(moment: Moment, track: Int, look: TimelineLook, row: Float): Rect {
    val half = if (moment.to == null) 8.dp.toPx() else 0f
    return Rect(look.xOf(moment.at) - half, row * track + 2.dp.toPx(), look.xOf(moment.end) + half, row * (track + 1) - 2.dp.toPx())
}

private fun PointerInputScope.momentAt(tracks: List<Track>, look: TimelineLook, at: Offset, row: Float): Moment? =
    tracks.flatMapIndexed { index, track -> track.moments.map { it to boxOf(it, index, look, row) } }.lastOrNull { (_, box) -> box.contains(at) }?.first

/** Follows [down] once it has gone 4: [each] hears how far, or with [stepwise] how far since last; [end], that it was let go. */
private suspend fun AwaitPointerEventScope.go(escapes: Escapes, down: PointerInputChange, clear: () -> Unit, each: (Offset, PointerEvent) -> Unit, stepwise: Boolean = false, end: () -> Unit): Boolean {
    var far = false
    var over = false
    var last = down.position
    val back = {
        over = true
        clear()
    }
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!far && (change.position - down.position).getDistance() > 4.dp.toPx()) {
                far = true
                escapes.add(back)
            }
            if (far && !over) each(change.position - if (stepwise) last else down.position, event)
            last = change.position
            if (!change.pressed) {
                if (far && !over) end()
                break
            }
        }
    } finally {
        escapes.remove(back)
        clear()
    }
    return far
}

private val RULER = 20.dp
private val TRACK = 28.dp
private val NAMES = 100.dp
private val HEAD = 12.dp
private val NUMBERS = 40.dp
