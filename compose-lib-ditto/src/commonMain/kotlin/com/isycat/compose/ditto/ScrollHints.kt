package com.isycat.compose.ditto

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** How far the content fades out at an edge with more past it, which a lit row is kept clear of. */
internal val FADE = 40.dp

/**
 * Says there is more above or below what [state] scrolls: the content itself fades out there into whatever lies behind
 * it, under an arrow that scrolls on when pressed. The hint paints no ground of its own.
 */
@Composable
public fun ScrollHints(state: ScrollableState, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    // Nothing is measured before the first frame, and a state then says there is more to come: no hint flashes up for it.
    var measured by remember { mutableStateOf(false) }
    LaunchedEffect(state) { withFrameNanos { measured = true } }
    // Read as the hints are drawn, not as they are composed: fading in or out composes nothing again.
    val above = animateFloatAsState(if (measured && state.canScrollBackward) 1f else 0f, tween(Ditto.motion.fast))
    val below = animateFloatAsState(if (measured && state.canScrollForward) 1f else 0f, tween(Ditto.motion.fast))
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 240.dp.toPx() }
    Box(modifier) {
        Box(
            Modifier.drawWithContent {
                val up = above.value
                val down = below.value
                if (up == 0f && down == 0f) return@drawWithContent drawContent()
                // Only what fades is drawn apart, to whole pixels: the rest, most of a long list, as it is.
                val fade = FADE.toPx().coerceAtMost(size.height / 2).roundToInt().toFloat()
                val top = if (up > 0f) fade else 0f
                val bottom = if (down > 0f) size.height - fade else size.height
                clipRect(0f, top, size.width, bottom) { this@drawWithContent.drawContent() }
                fun strip(top: Float, bottom: Float, share: Float, up: Boolean) {
                    if (share == 0f) return
                    val stops = listOf(0f to Color.Black, 0.5f to Color.Black.copy(alpha = 1 - 0.85f * share), 1f to Color.Black.copy(alpha = 1 - share))
                    val brush = Brush.verticalGradient(*stops.toTypedArray(), startY = if (up) bottom else top, endY = if (up) top else bottom)
                    clipRect(0f, top, size.width, bottom) {
                        drawContext.canvas.saveLayer(Rect(0f, top, size.width, bottom), Paint())
                        this@drawWithContent.drawContent()
                        drawRect(brush, Offset(0f, top), Size(size.width, bottom - top), blendMode = BlendMode.DstIn)
                        drawContext.canvas.restore()
                    }
                }
                strip(0f, top, up, up = true)
                strip(bottom, size.height, down, up = false)
            },
            content = content,
        )
        @Composable fun arrow(icon: ImageVector, share: State<Float>, where: Alignment, by: Float) {
            val shown by remember(share) { derivedStateOf { share.value > 0f } }
            if (shown) Box(Modifier.align(where).graphicsLayer { alpha = share.value }.padding(2.dp).size(24.dp).pressable(CircleShape) { scope.launch { state.animateScrollBy(by) } }, Alignment.Center) {
                Icon(icon, null, size = 24.dp, tint = Ditto.colors.onSurfaceVariant)
            }
        }
        arrow(DittoIcons.KeyboardArrowUp, above, Alignment.TopCenter, -step)
        arrow(DittoIcons.KeyboardArrowDown, below, Alignment.BottomCenter, step)
    }
}

/** A column that scrolls with its [ScrollHints]. */
@Composable
public fun ScrollColumn(modifier: Modifier = Modifier, state: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalScroll provides state) { ScrollHints(state, modifier) { Column(Modifier.verticalScroll(state), content = content) } }
}

/**
 * Scrolls until the row at [index] shows whole: one near an edge by what is missing of it, one further away to the
 * middle. With [clear] it also comes out from under the fade there, as a row the keys go to does.
 */
public suspend fun LazyListState.reveal(index: Int, density: Density, clear: Boolean = true) {
    val info = layoutInfo
    val seen = info.visibleItemsInfo
    if (index < 0 || seen.isEmpty()) return
    val row = seen.firstOrNull { it.index == index } ?: when (index) {
        // The next one past an edge, as the arrows step to it.
        seen.first().index - 1, seen.last().index + 1 -> null
        else -> return animateScrollToItem((index - seen.size / 2).coerceAtLeast(0))
    }
    val size = row?.size ?: seen.last().size
    val top = row?.offset ?: if (index < seen.first().index) seen.first().offset - info.mainAxisItemSpacing - size else seen.last().let { it.offset + it.size + info.mainAxisItemSpacing }
    val fade = if (clear) with(density) { FADE.roundToPx() }.coerceAtMost((info.viewportEndOffset - size).coerceAtLeast(0) / 2) else 0
    val by = if (top < fade) top - fade else (top + size - info.viewportEndOffset + fade).coerceAtLeast(0)
    if (by != 0) scrollBy(by.toFloat())
}

/** What a list in a panel lies in and may scroll, as while something is dragged to its edge. */
internal val LocalScroll = staticCompositionLocalOf<ScrollableState?> { null }
