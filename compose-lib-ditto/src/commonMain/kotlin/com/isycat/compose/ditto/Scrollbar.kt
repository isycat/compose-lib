package com.isycat.compose.ditto

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** A place worth finding, [at] a share of the whole, 0 to 1: a change, an error, something found. */
public class ScrollMark(public val at: Float, public val color: Color)

/** What a [Scrollbar] moves, in pixels, or in any other unit alike for all three. */
public interface Scrolled {
    public val offset: Float
    public val viewport: Float
    public val content: Float
    public suspend fun to(offset: Float)
}

/** What [state] scrolls. */
@Composable
public fun scrolled(state: ScrollState): Scrolled = remember(state) {
    object : Scrolled {
        override val offset get() = state.value.toFloat()
        override val viewport get() = state.viewportSize.toFloat()
        override val content get() = state.viewportSize + (if (state.maxValue == Int.MAX_VALUE) 0 else state.maxValue).toFloat()
        override suspend fun to(offset: Float) {
            state.scrollTo(offset.roundToInt())
        }
    }
}

/** What [state] scrolls, its unseen rows taken to be as high as those seen. */
@Composable
public fun scrolled(state: LazyListState): Scrolled = remember(state) {
    object : Scrolled {
        private val each get() = state.layoutInfo.run { if (visibleItemsInfo.isEmpty()) 1f else visibleItemsInfo.sumOf { it.size }.toFloat() / visibleItemsInfo.size + mainAxisItemSpacing }
        override val offset get() = state.firstVisibleItemIndex * each + state.firstVisibleItemScrollOffset
        override val viewport get() = state.layoutInfo.run { viewportEndOffset - viewportStartOffset }.toFloat()
        override val content get() = state.layoutInfo.run { totalItemsCount * each + beforeContentPadding + afterContentPadding }
        override suspend fun to(offset: Float) {
            val size = each
            val index = (offset / size).toInt().coerceAtLeast(0)
            state.scrollToItem(index, (offset - index * size).roundToInt().coerceAtLeast(0))
        }
    }
}

/** What a grid scrolls, and in how many [rows]. */
internal interface ScrolledRows : Scrolled {
    val rows: Int
}

/** What [state] scrolls, a grid that scrolls down, its unseen rows taken to be as high as those seen. */
@Composable
internal fun scrolled(state: LazyGridState): ScrolledRows = remember(state) {
    object : ScrolledRows {
        // How many stand side by side, as those seen do; the most of any row, as the last may be short.
        private val across get() = state.layoutInfo.visibleItemsInfo.maxOfOrNull { it.column + 1 } ?: 1
        private val each get() = state.layoutInfo.run { if (visibleItemsInfo.isEmpty()) 1f else visibleItemsInfo.sumOf { it.size.height }.toFloat() / visibleItemsInfo.size + mainAxisItemSpacing }
        override val rows get() = (state.layoutInfo.totalItemsCount + across - 1) / across
        override val offset get() = state.firstVisibleItemIndex / across * each + state.firstVisibleItemScrollOffset
        override val viewport get() = state.layoutInfo.run { viewportEndOffset - viewportStartOffset }.toFloat()
        override val content get() = rows * each
        override suspend fun to(offset: Float) {
            val size = each
            val row = (offset / size).toInt().coerceAtLeast(0)
            state.scrollToItem(row * across, (offset - row * size).roundToInt().coerceAtLeast(0))
        }
    }
}

/**
 * The bar of something long, and of places in it worth finding ([marks]): documents, code, tables, logs, results. It has
 * a lane of its own from the start, 12 wide, so nothing moves as it comes. In text it is [always] in full strength;
 * elsewhere it rests at 40% until the pointer is over it or what it scrolls ([pointed]). A press in the lane goes there, and with Shift one height.
 * [says] tells where a long list is while it is dragged: a letter, a date, a line.
 */
@Composable
public fun Scrollbar(of: Scrolled, modifier: Modifier = Modifier, marks: List<ScrollMark> = emptyList(), always: Boolean = false, pointed: Boolean = false, says: ((share: Float) -> String)? = null) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var held by remember { mutableStateOf(false) }
    var high by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(of)
    val places by rememberUpdatedState(marks)
    val strength by animateFloatAsState(if (always || pointed || hovered || held) 1f else 0.4f, tween(Ditto.motion.fast))
    val wide by animateFloatAsState(if (hovered || held) 10f else 6f, tween(Ditto.motion.fast))
    val color = if (hovered || held) Ditto.colors.onSurfaceVariant else Ditto.colors.outline
    val least = with(LocalDensity.current) { 28.dp.toPx() }
    // How long the thumb is and where, in a lane [lane] high; null where everything shows.
    fun thumb(lane: Float): Pair<Float, Float>? {
        val content = now.content
        val seen = now.viewport
        if (content <= seen + 0.5f || lane <= 0f) return null
        val long = (lane * seen / content).coerceIn(least.coerceAtMost(lane), lane)
        return long to (lane - long) * (now.offset / (content - seen)).coerceIn(0f, 1f)
    }
    fun go(top: Float, lane: Float, long: Float) {
        val share = if (lane > long) (top / (lane - long)).coerceIn(0f, 1f) else 0f
        scope.launch { now.to(share * (now.content - now.viewport)) }
    }
    Box(
        modifier.width(12.dp).fillMaxHeight().hoverable(source).onSizeChanged { high = it.height }.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val lane = size.height.toFloat()
                val (long, top) = thumb(lane) ?: return@awaitEachGesture
                down.consume()
                val y = down.position.y
                val mark = places.minByOrNull { abs(it.at * lane - y) }?.takeIf { abs(it.at * lane - y) <= 3.dp.toPx() }
                val on = y in top..top + long
                if (!on && currentEvent.keyboardModifiers.isShiftPressed) {
                    scope.launch { now.to((now.offset + if (y < top) -now.viewport else now.viewport).coerceIn(0f, now.content - now.viewport)) }
                    return@awaitEachGesture
                }
                // A place found stands in the middle; else the thumb comes under the pointer.
                if (!on && mark != null) scope.launch { now.to((mark.at * now.content - now.viewport / 2).coerceIn(0f, now.content - now.viewport)) }
                else if (!on) go(y - long / 2, lane, long)
                val grip = if (on) y - top else long / 2
                held = true
                drag(down.id) {
                    it.consume()
                    go(it.position.y - grip, lane, long)
                }
                held = false
            }
        }.drawBehind {
            for (mark in places) drawRect(mark.color, Offset(0f, (mark.at * size.height - 1.dp.toPx()).coerceIn(0f, size.height)), Size(size.width, 2.dp.toPx()))
            val (long, top) = thumb(size.height) ?: return@drawBehind
            val width = wide.dp.toPx()
            drawRoundRect(color, Offset((size.width - width) / 2, top), Size(width, long), CornerRadius(width / 2), alpha = strength)
        },
    ) {
        val at = if (held && says != null) thumb(high.toFloat()) else null
        if (at != null && says != null) Popup(
            Alignment.TopEnd, IntOffset(with(LocalDensity.current) { -(18.dp.roundToPx()) }, at.second.roundToInt()), properties = PopupProperties(focusable = false, clippingEnabled = false),
        ) { TooltipBody(says(now.offset / (now.content - now.viewport).coerceAtLeast(1f)), emptyList()) }
    }
}
