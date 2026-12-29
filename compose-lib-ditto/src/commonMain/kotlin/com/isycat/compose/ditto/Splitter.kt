package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/**
 * The edge between two docked places: the one line they have between them, or without [line] 2 of ground; 8 that take
 * the pointer, lit once the pointer rests on it and while it is dragged. [onDrag] hears how far it went, from where it was taken hold of, and [onEnd] that it was let go; a double
 * press is [onReset]; the arrows move it 8. A [Split] keeps the sizes too, and is what most places want.
 */
@Composable
public fun Splitter(vertical: Boolean, onDrag: (first: Boolean, by: Dp) -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier, onEnd: () -> Unit = {}, line: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    var held by remember { mutableStateOf(false) }
    var rested by remember { mutableStateOf(false) }
    val drags by rememberUpdatedState(onDrag)
    val resets by rememberUpdatedState(onReset)
    val ends by rememberUpdatedState(onEnd)
    LaunchedEffect(hovered) {
        if (hovered) delay(RESTS)
        rested = hovered
    }
    // Above both sides, so that its 8 take the pointer over either.
    Box(
        modifier.zIndex(1f).then(if (vertical) Modifier.width(edgeSize(line)).fillMaxHeight() else Modifier.height(edgeSize(line)).fillMaxWidth())
            .background(Ditto.colors.surface)
            .background(if (held || rested || focused) Ditto.colors.primary else if (line) Ditto.colors.outlineVariant.copy(alpha = 0.8f) else Color.Transparent),
        Alignment.Center,
    ) {
        Box(
            (if (vertical) Modifier.requiredWidth(8.dp).fillMaxHeight() else Modifier.requiredHeight(8.dp).fillMaxWidth())
                .hoverable(source)
                .onKeyEvent {
                    val by = when (it.key) {
                        if (vertical) Key.DirectionLeft else Key.DirectionUp -> (-8).dp
                        if (vertical) Key.DirectionRight else Key.DirectionDown -> 8.dp
                        else -> return@onKeyEvent false
                    }
                    if (it.type == KeyEventType.KeyDown) {
                        drags(true, 0.dp)
                        drags(false, by)
                        ends()
                    }
                    true
                }
                .focusable(interactionSource = source)
                .pointerInput(vertical) {
                    var last = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        if (last != 0L && down.uptimeMillis - last < viewConfiguration.doubleTapTimeoutMillis) {
                            last = 0L
                            resets()
                            return@awaitEachGesture
                        }
                        last = down.uptimeMillis
                        held = true
                        drags(true, 0.dp)
                        var by = 0f
                        try {
                            drag(down.id) {
                                by += if (vertical) it.positionChange().x else it.positionChange().y
                                it.consume()
                                last = 0L
                                drags(false, by.toDp())
                            }
                        } finally {
                            held = false
                            ends()
                        }
                    }
                }
                .resizeArrows(if (vertical) Resizes.Across else Resizes.UpDown, held),
        )
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun Splitter(vertical: Boolean, onDrag: (first: Boolean, by: Dp) -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier, onEnd: () -> Unit = {}): Unit =
    Splitter(vertical, onDrag, onReset, modifier, onEnd, line = false)

private fun edgeSize(line: Boolean) = if (line) 1.dp else 2.dp

/**
 * How large the sized side of a [Split] is: [start] in dp, as a panel beside the work, or with [share] a part of the whole,
 * 0 to 1, as split editors are. [saved] is kept by the program and given back.
 */
@Stable
public class SplitPlace(private val start: Float, internal val share: Boolean = false, saved: String? = null) {
    internal var size by mutableFloatStateOf(saved?.substringBefore('|')?.toFloatOrNull() ?: start)
    public var folded: Boolean by mutableStateOf(saved?.endsWith("|folded") == true)

    public val saved: String get() = if (folded) "$size|folded" else "$size"

    internal fun reset() {
        size = start
        folded = false
    }
}

/**
 * Two docked sides with a [Splitter] between them, beside each other, or with [vertical] false one over the other. [place]
 * sizes the [first], or with [sizesSecond] the [second], and the other has the rest; neither gets smaller than its least.
 * Dragged below half of that, the sized side folds away, and the edge stays to pull it back. [line] is the [Splitter]'s.
 */
@Composable
public fun Split(
    place: SplitPlace,
    modifier: Modifier = Modifier,
    vertical: Boolean = true,
    least: Dp = 220.dp,
    leastOther: Dp = 220.dp,
    sizesSecond: Boolean = false,
    folds: Boolean = true,
    line: Boolean = true,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val room = (if (vertical) maxWidth else maxHeight) - edgeSize(line)
        val most = (room - leastOther).coerceAtLeast(0.dp)
        val low = least.coerceAtMost(most)
        val size = (if (place.share) room * place.size else place.size.dp).coerceIn(low, most)
        var from by remember { mutableStateOf(0.dp) }
        val edge = @Composable {
            Splitter(vertical, { begins, by ->
                if (begins) from = if (place.folded) 0.dp else size
                else {
                    val wanted = from + if (sizesSecond) -by else by
                    place.folded = folds && wanted < least / 2
                    val kept = wanted.coerceIn(low, most)
                    if (!place.folded) place.size = if (place.share) kept / room else kept.value
                }
            }, place::reset, line = line)
        }
        val sized = if (vertical) Modifier.width(size).fillMaxHeight() else Modifier.height(size).fillMaxWidth()
        val shows = !place.folded
        if (vertical) Row(Modifier.fillMaxSize()) {
            if (sizesSecond || shows) Box(if (sizesSecond) Modifier.weight(1f).fillMaxHeight() else sized) { first() }
            edge()
            if (!sizesSecond || shows) Box(if (sizesSecond) sized else Modifier.weight(1f).fillMaxHeight()) { second() }
        } else Column(Modifier.fillMaxSize()) {
            if (sizesSecond || shows) Box(if (sizesSecond) Modifier.weight(1f).fillMaxWidth() else sized) { first() }
            edge()
            if (!sizesSecond || shows) Box(if (sizesSecond) sized else Modifier.weight(1f).fillMaxWidth()) { second() }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun Split(
    place: SplitPlace,
    modifier: Modifier = Modifier,
    vertical: Boolean = true,
    least: Dp = 220.dp,
    leastOther: Dp = 220.dp,
    sizesSecond: Boolean = false,
    folds: Boolean = true,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
): Unit = Split(place, modifier, vertical, least, leastOther, sizesSecond, folds, line = false, first, second)

/** How long the pointer rests on an edge before it lights, so that crossing it lights nothing. */
private const val RESTS = 150L
