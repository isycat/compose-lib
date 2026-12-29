package com.isycat.compose.ditto

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How far the content fades out at an edge with more past it, which a lit row is kept clear of. */
internal val FADE = 40.dp

/** How far what scrolls away under something that stands still fades out there, once that much of it has gone. */
private val SOFT = 16.dp

/** Has what this draws fade out at its top into whatever lies behind it, the more the further it has scrolled [gone], in pixels. */
internal fun Modifier.fadesUp(gone: () -> Int): Modifier = drawWithContent {
    val soft = SOFT.toPx().roundToInt().toFloat()
    val share = (gone() / soft).coerceIn(0f, 1f)
    if (share == 0f) return@drawWithContent drawContent()
    clipRect(0f, soft, size.width, size.height) { this@drawWithContent.drawContent() }
    clipRect(0f, 0f, size.width, soft) {
        drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, soft), Paint())
        this@drawWithContent.drawContent()
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 1 - share), 1f to Color.Black, startY = 0f, endY = soft), Offset.Zero, Size(size.width, soft), blendMode = BlendMode.DstIn)
        drawContext.canvas.restore()
    }
}

/** How an area shows that there is more: a [Fade] with an arrow at its edges, or a [Bar], a [Scrollbar] over its right edge. */
public enum class ScrollKind { Fade, Bar }

/** Above how many heights of the area what it scrolls has a bar, under how many the fade again, and above how many rows. */
private const val BAR_HEIGHTS = 3
private const val FADE_HEIGHTS = 2
private const val BAR_ROWS = 200

/** How long, in milliseconds, nothing scrolls before the person has done scrolling. */
private const val REST = 200L

/** Whether what is [content] long, seen [viewport] at a time, of [rows] rows (0 where it has none) has a bar, where it [had] one or not. */
internal fun barred(had: Boolean, content: Float, viewport: Float, rows: Int): Boolean = when {
    viewport <= 0f -> had
    rows > BAR_ROWS || content > viewport * BAR_HEIGHTS -> true
    else -> had && content >= viewport * FADE_HEIGHTS
}

/** What [state] scrolls, and of how many rows; null for a state that does not say. */
@Composable
private fun scrolledOf(state: ScrollableState): Pair<Scrolled, () -> Int>? = when (state) {
    is ScrollState -> scrolled(state) to { 0 }
    is LazyListState -> scrolled(state) to { state.layoutInfo.totalItemsCount }
    is LazyGridState -> scrolled(state).let { it to it::rows }
    is ScrolledRows -> state to state::rows
    else -> null
}

/**
 * Says there is more above or below what [state] scrolls. What ends soon fades out there itself into whatever lies behind
 * it, under an arrow that scrolls on when pressed; the hint paints no ground of its own. What is longer than 3 heights, or
 * 200 rows, has a [Scrollbar] over its right edge instead. Which of the two is decided as the area opens; it changes past
 * those marks, back to the fade only under 2 heights, and never while the person scrolls. The fade begins with the frame in
 * which something no longer fits, or before it, as soon as something in the area begins to unfold that won't. [kind] fixes it. By touch it is the
 * fade, however long: a finger scrolls anywhere, and a bar would stand in its way.
 */
@Composable
public fun ScrollHints(state: ScrollableState, modifier: Modifier = Modifier, kind: ScrollKind? = null, content: @Composable BoxScope.() -> Unit): Unit =
    HintedArea(state, modifier, kind, { false }, { 0 }, content)

/**
 * [ScrollHints] of an area whose lowest [cut] pixels aren't seen yet, as it unfolds: the hint stands at the edge that is
 * seen and goes down with it. [short] says that it will have less room than it needs, before it has.
 */
@Composable
internal fun HintedArea(state: ScrollableState, modifier: Modifier, kind: ScrollKind?, short: () -> Boolean, cut: () -> Int, content: @Composable BoxScope.() -> Unit) {
    val of = scrolledOf(state)
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    // A button or finger down, as on the bar's thumb: between two moves nothing scrolls, and yet the person does.
    var pressed by remember { mutableStateOf(false) }
    var long by remember(state) { mutableStateOf(false) }
    // Whether it has been decided between the fade and the bar. Until then the length alone says that there is no fade.
    var measured by remember(state) { mutableStateOf(false) }
    // Panels are laid out before they are placed, with less room than they get: nothing is decided from that.
    var placed by remember(state) { mutableStateOf(false) }
    val nowOf by rememberUpdatedState(of)
    LaunchedEffect(state) {
        withFrameNanos { }
        snapshotFlow {
            val (scrolled, rows) = nowOf ?: return@snapshotFlow Triple(false, 0f, true)
            val bar = if (pressed || state.isScrollInProgress) long else barred(long, scrolled.content, scrolled.viewport, rows())
            // Where it is scrolled to tells only whether it rests, which matters only while one is to become the other.
            Triple(bar, if (bar == long) 0f else scrolled.offset, placed && scrolled.viewport > 0f)
        }.collectLatest { (bar, _, known) ->
            if (!known) return@collectLatest
            // At once as it opens; later once what scrolls has rested, as between two turns of the wheel it is not in progress.
            if (measured && bar != long) delay(REST)
            long = bar
            measured = true
        }
    }
    val bar = of != null && (kind ?: if (long && !Ditto.touch) ScrollKind.Bar else ScrollKind.Fade) == ScrollKind.Bar
    val above = rememberFading(state)
    val below = rememberFading(state)
    val touch = Ditto.touch
    val step = with(LocalDensity.current) { 240.dp.toPx() }
    val around = LocalGrowth.current
    val growth = remember { Growth() }
    // How high the area may become, and how high it is.
    val room = remember { intArrayOf(0, 0) }
    DisposableEffect(around, growth) {
        val gone = around?.add { growth.total().coerceAtMost(room[0] - room[1]) }
        onDispose { gone?.invoke() }
    }
    Box(
        // What scrolls hears the middle button by itself; this is for the room beside it, where that is narrower than its area.
        modifier.middleScroll(state).layout { measurable, constraints ->
            val area = measurable.measure(constraints)
            room[0] = constraints.maxHeight
            room[1] = area.height
            layout(area.width, area.height) {
                // What it scrolls has been measured by now, so the hint is decided with the very frame that needs it.
                val fades = !bar && area.height > 0 && (measured || kind != null || touch || of == null || !barred(false, of.first.content, of.first.viewport, of.second()))
                val all = !state.canScrollForward && !state.canScrollBackward
                val soon = all && (short() || constraints.hasBoundedHeight && growth.total().let { it > 0 && area.height + it > constraints.maxHeight })
                above.toward(fades && state.canScrollBackward, atOnce = true)
                below.toward(fades && (state.canScrollForward || soon), atOnce = cut() == 0)
                area.place(0, 0)
                placed = true
            }
        }.hoverable(source).pointerInput(Unit) {
            awaitPointerEventScope { while (true) pressed = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed } }
        },
    ) {
        Box(
            Modifier.drawWithContent {
                // The fade goes at once as a bar comes: never both.
                val up = if (bar) 0f else above.share
                val down = if (bar) 0f else below.share
                if (up == 0f && down == 0f) return@drawWithContent drawContent()
                val seen = (size.height - cut()).coerceAtLeast(0f)
                drawFading(0f, up, seen, down, FADE.toPx().coerceAtMost(seen / 2).roundToInt().toFloat())
            },
        ) { CompositionLocalProvider(LocalGrowth provides growth) { content() } }
        if (bar) Box(Modifier.matchParentSize(), Alignment.TopEnd) { Scrollbar(of.first, pointed = pointed) }
        // Over it and no part of its size: what holds nothing stays without a height.
        else Box(Modifier.matchParentSize()) {
            HintArrow(DittoIcons.KeyboardArrowUp, above, state, -step, Modifier.align(Alignment.TopCenter))
            HintArrow(DittoIcons.KeyboardArrowDown, below, state, step, Modifier.align(Alignment.BottomCenter), cut)
        }
    }
}

/** As it was in 1.0.2, for programs compiled against that. */
@Deprecated("Has kind", level = DeprecationLevel.HIDDEN)
@Composable
public fun ScrollHints(state: ScrollableState, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit): Unit = ScrollHints(state, modifier, null, content)

/** What the keys go to in what scrolls comes out from under the fade at its edges. What the pointer presses is seen already, and stays where it is. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberClearOfFade(): BringIntoViewSpec {
    val mode = LocalInputModeManager.current
    val fade = with(LocalDensity.current) { FADE.toPx() }
    return remember(mode, fade) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                val clear = if (mode.inputMode == InputMode.Keyboard) fade.coerceAtMost((containerSize - size).coerceAtLeast(0f) / 2) else 0f
                val end = offset + size
                return when {
                    offset >= clear && end <= containerSize - clear -> 0f
                    // Longer than the area: what is seen of it is enough.
                    offset < 0f && end > containerSize -> 0f
                    offset < clear && (size <= containerSize || offset > 0f) -> offset - clear
                    else -> end - containerSize + clear
                }
            }
        }
    }
}

/** A column that scrolls with its [ScrollHints], a fade or a bar as they decide or [kind] says. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun ScrollColumn(modifier: Modifier = Modifier, state: ScrollState = rememberScrollState(), kind: ScrollKind? = null, content: @Composable ColumnScope.() -> Unit) {
    HintedColumn(modifier, state, kind, { false }, { 0 }, content)
}

/** A [ScrollColumn] that is a [HintedArea]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HintedColumn(modifier: Modifier, state: ScrollState, kind: ScrollKind?, short: () -> Boolean, cut: () -> Int, content: @Composable ColumnScope.() -> Unit) {
    val rings = remember { RingHost() }
    CompositionLocalProvider(LocalScroll provides state, LocalRings provides rings, LocalBringIntoViewSpec provides rememberClearOfFade()) {
        HintedArea(state, modifier.then(remember(state) { rings.drawn(state::value) }), kind, short, cut) { Column(Modifier.verticalScroll(state), content = content) }
    }
}

/** As it was in 1.0.2, for programs compiled against that. */
@Deprecated("Has kind", level = DeprecationLevel.HIDDEN)
@Composable
public fun ScrollColumn(modifier: Modifier = Modifier, state: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit): Unit = ScrollColumn(modifier, state, null, content)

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
