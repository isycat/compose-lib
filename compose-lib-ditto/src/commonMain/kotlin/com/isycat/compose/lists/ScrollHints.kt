package com.isycat.compose.lists

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import kotlinx.coroutines.launch

/**
 * Says there is more above or below what [state] scrolls: the content itself fades out there into whatever lies behind
 * it, under an arrow that scrolls on when pressed. The hint paints no ground of its own.
 */
@Composable
public fun ScrollHints(state: ScrollableState, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val above by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, tween(Ditto.motion.fast))
    val below by animateFloatAsState(if (state.canScrollForward) 1f else 0f, tween(Ditto.motion.fast))
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 240.dp.toPx() }
    Box(modifier) {
        Box(
            Modifier.graphicsLayer { compositingStrategy = if (above > 0f || below > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent {
                drawContent()
                val fade = 40.dp.toPx().coerceAtMost(size.height / 2)
                fun strip(top: Float, bottom: Float, share: Float, up: Boolean) {
                    if (share == 0f) return
                    val stops = listOf(0f to Color.Black, 0.5f to Color.Black.copy(alpha = 1 - 0.85f * share), 1f to Color.Black.copy(alpha = 1 - share))
                    val brush = Brush.verticalGradient(*stops.toTypedArray(), startY = if (up) bottom else top, endY = if (up) top else bottom)
                    drawRect(brush, Offset(0f, top), Size(size.width, bottom - top), blendMode = BlendMode.DstIn)
                }
                strip(0f, fade, above, up = true)
                strip(size.height - fade, size.height, below, up = false)
            },
            content = content,
        )
        @Composable fun arrow(icon: ImageVector, share: Float, where: Alignment, by: Float) {
            if (share > 0f) Box(Modifier.align(where).alpha(share).padding(2.dp).size(24.dp).pressable(CircleShape) { scope.launch { state.animateScrollBy(by) } }, Alignment.Center) {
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

/** What a list in a panel lies in and may scroll, as while something is dragged to its edge. */
internal val LocalScroll = staticCompositionLocalOf<ScrollableState?> { null }
