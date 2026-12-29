package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** How long a hint takes to come, in milliseconds. */
private const val COMES = 80

/** What the first step of a fade counts as, in nanoseconds: it begins with the frame after the one that asked for it. */
private const val STEP = 16_000_000L

/**
 * How far the hint at one edge has come, from 0 to 1. Whether it is wanted is said as its area is laid out ([toward]),
 * not a frame or two later, once what was laid out has been composed anew.
 */
internal class Fading {
    var share: Float by mutableFloatStateOf(0f)
        private set
    private var to = 0f
    private var laid = false
    private val turned = Channel<Unit>(Channel.CONFLATED)

    /** Has it come or go. The first time it is there at once, as what an area opens with is, and so it is with [atOnce]. */
    fun toward(wanted: Boolean, atOnce: Boolean) {
        val goal = if (wanted) 1f else 0f
        val first = !laid
        laid = true
        if (goal == to) return
        to = goal
        if (first || atOnce) share = goal else turned.trySend(Unit)
    }

    /** Moves it, frame by frame, as long as it is composed: in [comes] and out again in [goes] milliseconds. */
    suspend fun run(comes: Int, goes: Int) {
        for (turn in turned) {
            var last = 0L
            while (share != to) withFrameNanos { now ->
                val passed = if (last == 0L) STEP else now - last
                last = now
                val time = (if (to > share) comes else goes) * 1_000_000f
                val by = if (time == 0f) 1f else passed / time
                share = if (to > share) (share + by).coerceAtMost(to) else (share - by).coerceAtLeast(to)
            }
        }
    }
}

/** A [Fading] that moves at ditto's pace: at once with reduced motion. */
@Composable
internal fun rememberFading(key: Any?): Fading {
    val fading = remember(key) { Fading() }
    val goes = Ditto.motion.fast
    LaunchedEffect(fading, goes) { fading.run(COMES.coerceAtMost(goes), goes) }
    return fading
}

/**
 * Draws this, fading out over [fade] pixels under [top] by the share [up] and over [bottom] by the share [down]. What it
 * draws may stand [beside] its sides, as a shadow does. Only what fades is drawn apart, to whole pixels.
 */
internal fun ContentDrawScope.drawFading(top: Float, up: Float, bottom: Float, down: Float, fade: Float, beside: Float = 0f) {
    val from = if (up > 0f) top + fade else -beside
    val until = if (down > 0f) bottom - fade else size.height + beside
    clipRect(-beside, from, size.width + beside, until) { this@drawFading.drawContent() }
    fun strip(top: Float, bottom: Float, share: Float, up: Boolean) {
        if (share == 0f) return
        val stops = arrayOf(0f to Color.Black, 0.5f to Color.Black.copy(alpha = 1 - 0.85f * share), 1f to Color.Black.copy(alpha = 1 - share))
        val brush = Brush.verticalGradient(*stops, startY = if (up) bottom else top, endY = if (up) top else bottom)
        clipRect(-beside, top, size.width + beside, bottom) {
            drawContext.canvas.saveLayer(Rect(-beside, top, size.width + beside, bottom), Paint())
            this@drawFading.drawContent()
            drawRect(brush, Offset(-beside, top), Size(size.width + 2 * beside, bottom - top), blendMode = BlendMode.DstIn)
            drawContext.canvas.restore()
        }
    }
    strip(top, from, up, up = true)
    strip(until, bottom, down, up = false)
}

/** The arrow of a hint that has come as far as [fading] says: a press scrolls [state] on [by] pixels. */
@Composable
internal fun HintArrow(icon: ImageVector, fading: Fading, state: ScrollableState, by: Float, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val shown by remember(fading) { derivedStateOf { fading.share > 0f } }
    Box(
        modifier.graphicsLayer { alpha = fading.share }.padding(2.dp).size(24.dp).then(if (shown) Modifier.pressable(CircleShape, source = source) { scope.launch { state.animateScrollBy(by) } } else Modifier),
        Alignment.Center,
    ) { Icon(icon, null, size = 24.dp, tint = if (pointed) Ditto.colors.primary else Ditto.colors.onSurfaceVariant) }
}

/**
 * Whether something in a place has just unfolded or folded. That happens at once, so the hints around it change with the very
 * frame it does: a fade that only began then would let what no longer fits be cut off hard until it has come.
 */
internal class Unfolded {
    var now = false
        private set
    private val turned = Channel<Unit>(Channel.CONFLATED)

    fun mark() {
        now = true
        turned.trySend(Unit)
    }

    /** Forgets it once the heights that follow from it have settled. */
    suspend fun run() {
        for (turn in turned) {
            repeat(SETTLES) { withFrameNanos { } }
            now = false
        }
    }
}

/** For how many frames what has unfolded may still change the heights around it. */
private const val SETTLES = 4

/** One for all the panels of a [PanelArea], or for a [ScrollHints] that stands by itself. */
internal val LocalUnfolded = staticCompositionLocalOf<Unfolded?> { null }

/** The one that a [PanelArea] gives to what its panels hold. */
internal val LocalPanelsUnfolded = staticCompositionLocalOf<Unfolded?> { null }

@Composable
internal fun rememberUnfolded(): Unfolded {
    val unfolded = remember { Unfolded() }
    LaunchedEffect(unfolded) { unfolded.run() }
    return unfolded
}
