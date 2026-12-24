package com.isycat.compose.fields

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.LocalEscapes
import com.isycat.compose.behaviour.OFF
import com.isycat.compose.behaviour.focusRing
import com.isycat.compose.theme.Ditto
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where a [Dial]'s hand points at 0 degrees. */
public enum class Zero(internal val degrees: Double) { Right(0.0), Up(90.0) }

/**
 * An angle as a direction, always with a [NumberField] beside it. The hand is dragged round and holds at every 15 degrees
 * unless Shift is down; a double press goes back to 0. [onLive] hears each step of a drag and [onSet] the end of it,
 * which is one undo step. [turns] keeps what goes past a whole turn, as an animation does; without it the angle stays
 * within 0 to 360. [size] is 26 in a row, and 40 where the angle is the main thing.
 */
@Composable
public fun Dial(
    degrees: Double,
    onSet: (Double) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    onLive: (Double) -> Unit = {},
    zero: Zero = Zero.Right,
    clockwise: Boolean = false,
    turns: Boolean = false,
    size: Dp = if (Ditto.touch) 40.dp else 26.dp,
    enabled: Boolean = true,
) {
    val colors = Ditto.colors
    val source = remember { MutableInteractionSource() }
    val escapes = LocalEscapes.current
    val now by rememberUpdatedState(degrees)
    val set by rememberUpdatedState(onSet)
    val live by rememberUpdatedState(onLive)
    var dragged by remember { mutableStateOf<Double?>(null) }
    var lastPress by remember { mutableStateOf(Long.MIN_VALUE / 2) }
    val shown = dragged ?: degrees
    Canvas(
        modifier.size(size).alpha(if (enabled) 1f else OFF).focusRing(CircleShape, source).semantics {
            contentDescription = name
            stateDescription = "${writtenNumber(shown, 1)}°"
        }.onKeyEvent {
            val by = when (it.key) {
                Key.DirectionUp, Key.DirectionRight -> 1.0
                Key.DirectionDown, Key.DirectionLeft -> -1.0
                else -> return@onKeyEvent false
            }
            if (it.type == KeyEventType.KeyDown && enabled) set(wrapped(now + if (it.isShiftPressed) by * 15 else by, turns))
            true
        }.focusable(enabled, source).then(
            if (!enabled) Modifier else Modifier.pointerInput(zero, clockwise, turns) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val before = now
                    if (down.uptimeMillis - lastPress < viewConfiguration.doubleTapTimeoutMillis) {
                        lastPress = Long.MIN_VALUE / 2
                        set(0.0)
                        return@awaitEachGesture
                    }
                    lastPress = down.uptimeMillis
                    var taken = false
                    var free = before
                    fun at(place: Offset, shift: Boolean) {
                        free = turnedTo(free, pointedAt(place - Offset(this.size.width / 2f, this.size.height / 2f), zero, clockwise))
                        val held = wrapped(if (shift) free else heldAt(free), turns)
                        if (held == dragged) return
                        dragged = held
                        live(held)
                    }
                    val back = {
                        taken = true
                        dragged = null
                        live(before)
                    }
                    escapes.add(back)
                    try {
                        at(down.position, currentEvent.keyboardModifiers.isShiftPressed)
                        val ended = drag(down.id) {
                            it.consume()
                            if (!taken) at(it.position, currentEvent.keyboardModifiers.isShiftPressed)
                        }
                        val result = dragged
                        if (!taken && ended && result != null && result != before) set(result) else if (!ended && !taken) live(before)
                    } finally {
                        escapes.remove(back)
                        dragged = null
                    }
                }
            },
        ),
    ) {
        val middle = Offset(this.size.width / 2, this.size.height / 2)
        val scale = this.size.width / 40.dp.toPx()
        val round = this.size.width / 2 - 2.dp.toPx() * scale
        drawCircle(colors.surfaceLowest, round, middle)
        drawCircle(colors.outline, round, middle, style = Stroke(1.5.dp.toPx()))
        val turn = (zero.degrees + if (clockwise) -shown else shown) * PI / 180
        drawLine(colors.primary, middle, middle + Offset(cos(turn).toFloat(), -sin(turn).toFloat()) * round, 3.dp.toPx(), StrokeCap.Round)
        drawCircle(colors.primary, 3.dp.toPx() * scale.coerceAtMost(1f), middle)
    }
}

/** The angle a place [from] the middle is at, 0 until 360. */
internal fun pointedAt(from: Offset, zero: Zero, clockwise: Boolean): Double {
    val counter = atan2(-from.y.toDouble(), from.x.toDouble()) * 180 / PI - zero.degrees
    return (if (clockwise) -counter else counter).mod(360.0)
}

/** [angle] with the whole turns that bring it nearest [before], so a hand dragged past 0 goes on counting. */
internal fun turnedTo(before: Double, angle: Double): Double = before + ((angle - before + 180).mod(360.0) - 180)

/** The multiple of 15 within 3 degrees of [angle], or else the whole degree it is at. */
internal fun heldAt(angle: Double): Double {
    val near = (angle / 15).roundToInt() * 15.0
    return if (abs(angle - near) <= 3) near else angle.roundToInt().toDouble()
}

private fun wrapped(angle: Double, turns: Boolean): Double = if (turns) angle else angle.mod(360.0)
