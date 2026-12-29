package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Scrolls what this lies in while something the program hears of itself, as files from another program, is held near the
 * upper or lower end of the part of this that can be seen, as a list does while a row of its own is dragged. [at] is
 * where that is in the window, in pixels, read as Compose state; null while there is none. [state] is what scrolls: the
 * panel or [ScrollColumn] round this where null.
 */
public fun Modifier.scrollsNearEdges(state: ScrollableState? = null, at: () -> Offset?): Modifier = composed {
    val scroll = state ?: LocalScroll.current ?: return@composed this
    val asked by rememberUpdatedState(at)
    var lies by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val held by remember { derivedStateOf { asked() != null } }
    if (held) ScrollsNearEdges(scroll) {
        val pointer = asked()
        val seen = lies?.takeIf { it.isAttached }?.boundsInWindow()
        if (pointer == null || seen == null || pointer !in seen) null else seen to pointer.y
    }
    onGloballyPositioned { lies = it }
}

/** Scrolls [scroll] while [held] says that the pointer is near the upper or lower end of what can be seen: that part of the window, and how far down it is. */
@Composable
internal fun ScrollsNearEdges(scroll: ScrollableState, held: () -> Pair<Rect, Float>?) {
    val near = with(LocalDensity.current) { 28.dp.toPx() }
    val now by rememberUpdatedState(held)
    LaunchedEffect(scroll) {
        var last = withFrameNanos { it }
        while (true) {
            val time = withFrameNanos { it }
            val seconds = ((time - last) / 1e9f).coerceAtMost(0.05f)
            last = time
            val (seen, y) = now() ?: continue
            val past = if (y < seen.top + near) y - seen.top - near else if (y > seen.bottom - near) y - seen.bottom + near else 0f
            if (past != 0f) scroll.scrollBy(past * FASTER * seconds)
        }
    }
}

/** How much faster it scrolls for each pixel nearer the edge. */
private const val FASTER = 24f
