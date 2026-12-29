package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.round

/**
 * A wide track for a setting felt rather than typed, on pages and phones; a panel has a [NumberField] with limits
 * instead. [reading] is the value as it shows beside the track, always. [onLive] hears it while it moves, [onSet] once
 * it is let go. [stops] pull it in from near by; [from] is where the fill starts, for a setting with a middle. [small]
 * makes its row as high as a panel's or a popover's others, which the handle passes a little above and below.
 */
@Composable
public fun Slider(
    value: Double,
    onSet: (Double) -> Unit,
    limits: Limits,
    name: String,
    reading: String,
    modifier: Modifier = Modifier,
    onLive: (Double) -> Unit = {},
    step: Double = (limits.max - limits.min) / 100,
    stops: List<Double> = emptyList(),
    from: Double = limits.min,
    enabled: Boolean = true,
    small: Boolean = false,
) {
    RowValue(writtenNumber(value, 9), spare = true) { typed ->
        (Sums().work(typed, null) as? Worked.Value)?.takeIf { enabled }?.let { { onSet(it.value.coerceIn(limits.min, limits.max)) } }
    }
    var held by remember { mutableStateOf<Double?>(null) }
    val shown = (held ?: value).coerceIn(limits.min, limits.max)
    val colors = Ditto.colors
    val haptics = LocalHapticFeedback.current
    val live by rememberUpdatedState(onLive)
    val set by rememberUpdatedState(onSet)
    val now by rememberUpdatedState(value)
    val source = remember { MutableInteractionSource() }
    val escapes = LocalEscapes.current
    val handle = HANDLE
    fun stepped(by: Double) = set(writtenNumber((value + by * step).coerceIn(limits.min, limits.max), 9).toDouble())
    Row(modifier.keepsPress().alpha(if (enabled) 1f else OFF), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Canvas(
            Modifier.weight(1f).height(if (small) Ditto.sizes.control else 44.dp).focusRing(RoundedCornerShape(8.dp), source)
                .semantics {
                    contentDescription = name
                    progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), limits.min.toFloat()..limits.max.toFloat())
                    setProgress { to -> set(to.toDouble().coerceIn(limits.min, limits.max)).let { true } }
                }
                .onKeyEvent {
                    if (!enabled) return@onKeyEvent false
                    val act: () -> Unit = when (it.key) {
                        Key.DirectionRight, Key.DirectionUp -> ({ stepped(1.0) })
                        Key.DirectionLeft, Key.DirectionDown -> ({ stepped(-1.0) })
                        Key.PageUp -> ({ stepped(10.0) })
                        Key.PageDown -> ({ stepped(-10.0) })
                        Key.MoveHome -> ({ set(limits.min) })
                        Key.MoveEnd -> ({ set(limits.max) })
                        else -> return@onKeyEvent false
                    }
                    if (it.type == KeyEventType.KeyDown) act()
                    true
                }
                .focusable(enabled, source)
                .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
                .pointerInput(enabled, limits.min, limits.max, stops) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val room = size.width - handle.toPx()
                        val first = now
                        var at: Double? = null
                        // Escape puts it back, and the rest of the drag does nothing.
                        var over = false
                        val back = {
                            over = true
                            held = null
                            live(first)
                        }
                        fun move(x: Float) {
                            if (over) return
                            val raw = limits.min + (limits.max - limits.min) * ((x - handle.toPx() / 2) / room).coerceIn(0f, 1f)
                            val stop = stops.minByOrNull { abs(it - raw) }?.takeIf { abs(it - raw) / (limits.max - limits.min) * room < 10.dp.toPx() }
                            val next = stop ?: writtenNumber(round(raw / step) * step, 9).toDouble().coerceIn(limits.min, limits.max)
                            if (next == at) return
                            if (stop != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            at = next
                            held = next
                            live(next)
                        }
                        try {
                            down.consume()
                            escapes.add(back)
                            move(down.position.x)
                            val whole = drag(down.id) {
                                it.consume()
                                move(it.position.x)
                            }
                            // Where what is around took the drag for its own, it never was the slider's.
                            at?.let { if (over) Unit else if (whole) set(it) else live(first) }
                        } finally {
                            escapes.remove(back)
                            held = null
                        }
                    }
                },
        ) {
            fun share(of: Double) = ((of - limits.min) / (limits.max - limits.min)).toFloat().coerceIn(0f, 1f)
            track(share(shown), share(from), colors.primary, colors.track)
        }
        Text(reading, Modifier.width(if (small) 44.dp else 56.dp), if (small) Ditto.type.body else Ditto.type.page, align = TextAlign.Start)
    }
}

private val HANDLE = 4.dp

private fun DrawScope.track(at: Float, from: Float, on: Color, off: Color) {
    val handle: Dp = HANDLE
    val middle = size.height / 2
    val x = handle.toPx() / 2 + (size.width - handle.toPx()) * at
    val start = if (from <= 0f) 0f else handle.toPx() / 2 + (size.width - handle.toPx()) * from
    val height = 16.dp.toPx()
    val clear = 5.dp.toPx() + handle.toPx() / 2
    val inner = CornerRadius(4.dp.toPx())
    val outer = CornerRadius(height / 2)
    fun piece(left: Float, right: Float, color: Color) {
        if (right - left < 1f) return
        val l = if (left <= 0f) outer else inner
        val r = if (right >= size.width) outer else inner
        drawPath(Path().apply { addRoundRect(RoundRect(Rect(left, middle - height / 2, right, middle + height / 2), l, r, r, l)) }, color)
    }
    piece(0f, minOf(x - clear, if (start > 0f) start else Float.MAX_VALUE), if (start > 0f) off else on)
    if (start > 0f && x > start) piece(start, x - clear, on)
    if (start > x) piece(x + clear, start, on)
    piece(maxOf(x + clear, start), size.width, off)
    drawRoundRect(on, Offset(x - handle.toPx() / 2, middle - 18.dp.toPx()), Size(handle.toPx(), 36.dp.toPx()), CornerRadius(2.dp.toPx()))
}
