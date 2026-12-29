package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Scrolling by the middle button, for a view whose scrolling is its own. Whatever scrolls by Compose's own means, as
 * `verticalScroll` and `LazyColumn` do, has it in a [DittoTheme] by itself and needs this nowhere.
 *
 * A middle press on a view whose content is longer than it starts it; the view scrolls towards the pointer at
 * [autoScrollSpeed] of its distance from the press. Held and moved, letting go ends it; a click (let go before the pointer
 * has moved far enough to scroll) keeps it on until a wheel turn or any other press, which it takes where that is on the
 * view. The pointer shows the way it scrolls. A press something inside takes first (a tab closing on it) is left to it.
 */
@Composable
public fun Modifier.middleScroll(state: ScrollableState): Modifier =
    middleScroll(state, { state.canScrollForward || state.canScrollBackward }, vertical = true, horizontal = false) { state.scrollBy(it.y) }

/**
 * [middleScroll] for a view that scrolls itself, [vertical]ly, [horizontal]ly or both: [canScroll] says
 * whether its content is longer than it, [scroll] scrolls it by so many pixels (positive: down, right). [key] restarts it.
 */
@Composable
public fun Modifier.middleScroll(
    key: Any?,
    canScroll: () -> Boolean,
    vertical: Boolean,
    horizontal: Boolean,
    scroll: suspend (Offset) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    var pointer by remember { mutableStateOf<PointerIcon?>(null) }
    val presses = LocalPresses.current
    return this
        .then(pointer?.let { Modifier.pointerHoverIcon(it, overrideDescendants = true) } ?: Modifier)
        .pointerInput(key, presses) {
            awaitPointerEventScope { middleScrolls(scope, presses, { if (canScroll()) MiddleWay(vertical, horizontal, scroll) else null }) { pointer = it } }
        }
}

/** Which ways a middle press scrolls, and by what. */
internal class MiddleWay(val vertical: Boolean, val horizontal: Boolean, val scroll: suspend (Offset) -> Unit)

/**
 * Hears middle presses for as long as it runs, and scrolls the [way] there is at each: null leaves the press to what lies
 * around. One that goes sideways alone waits until nothing around it took the press, as tabs in a panel that scrolls down.
 * [show] is told the pointer to show after everything it hears, null once it is over.
 */
internal suspend fun AwaitPointerEventScope.middleScrolls(scope: CoroutineScope, presses: Presses?, way: () -> MiddleWay?, show: (PointerIcon?) -> Unit) {
    while (true) {
        val down = awaitPointerEvent(PointerEventPass.Main)
        @OptIn(ExperimentalComposeUiApi::class)
        if (down.type != PointerEventType.Press || down.button != PointerButton.Tertiary) continue
        val press = down.changes.firstOrNull() ?: continue
        if (press.isConsumed) continue
        val goes = way() ?: continue
        if (!goes.vertical) {
            awaitPointerEvent(PointerEventPass.Final)
            if (press.isConsumed) continue
        }
        press.consume()
        scrolls(scope, presses, goes, press.position, show)
    }
}

/** One scrolling by the middle button, pressed at [anchor], until it is over. */
private suspend fun AwaitPointerEventScope.scrolls(scope: CoroutineScope, presses: Presses?, way: MiddleWay, anchor: Offset, show: (PointerIcon?) -> Unit) {
    var at = anchor
    var held = true
    var draggedWhileHeld = false
    val icon = (if (way.vertical) Resizes.UpDown else Resizes.Across).pointer
    show(icon)
    val scrolling = scope.launch {
        var last = 0L
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            val speed = Offset(
                if (way.horizontal) autoScrollSpeed(at.x - anchor.x, density) else 0f,
                if (way.vertical) autoScrollSpeed(at.y - anchor.y, density) else 0f,
            )
            if (speed != Offset.Zero && seconds > 0f) way.scroll(speed * seconds)
        }
    }
    // A press beside the view, which the view never hears of: it ends here too, and that press is left alone.
    var over = false
    val beside: (Offset) -> Unit = {
        over = true
        scrolling.cancel()
        show(null)
    }
    presses?.add(beside)
    try {
        // Set when a press ended it: its release is autoscroll's too.
        var swallowRelease = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            if (event.type == PointerEventType.Scroll) break
            if (event.type == PointerEventType.Press) {
                event.changes.forEach { it.consume() }
                swallowRelease = true
                break
            }
            if (over) break
            at = change.position
            val moved = way.vertical && autoScrollSpeed(at.y - anchor.y, density) != 0f ||
                way.horizontal && autoScrollSpeed(at.x - anchor.x, density) != 0f
            draggedWhileHeld = draggedWhileHeld || held && moved
            @OptIn(ExperimentalComposeUiApi::class)
            if (event.type == PointerEventType.Release && event.button == PointerButton.Tertiary) {
                event.changes.forEach { it.consume() }
                if (draggedWhileHeld) break
                held = false
            } else if (event.type == PointerEventType.Move) {
                change.consume()
            }
            // Once what lies inside has heard it too, and may have shown a pointer of its own.
            awaitPointerEvent(PointerEventPass.Final)
            if (!over) show(icon)
        }
        if (swallowRelease) {
            scrolling.cancel()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Release || event.type == PointerEventType.Press) event.changes.forEach { it.consume() }
            } while (event.buttons.isPrimaryPressed || event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed)
        }
    } finally {
        presses?.remove(beside)
        scrolling.cancel()
        if (!over) show(null)
    }
}

/**
 * Autoscroll's speed, pixels a second, at [distance] pixels from where it started, in the direction the pointer went: none within 4 dp, then
 * 9 dp a second for each dp beyond, and more the further the pointer goes.
 */
internal fun autoScrollSpeed(distance: Float, density: Float): Float {
    val travel = (abs(distance) / density - 4f).coerceAtLeast(0f)
    return sign(distance) * density * travel * (9f + travel * 0.09f)
}

