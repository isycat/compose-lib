package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp

/**
 * Lifts what the pointer took hold of once it has gone 8, or, where [rests], a finger once it has rested 280 ms, and hears how far it has gone from there. [onEnd] says
 * whether it was let go, rather than taken back by Escape. A press on a control within that [keepsPress] lifts nothing.
 */
internal suspend fun PointerInputScope.carries(escapes: Escapes, within: Boolean, onMove: (by: Offset, press: Offset) -> Unit, rests: Boolean = false, onEnd: (kept: Boolean) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = !within)
    if (keptWithin(down)) return@awaitEachGesture
    var by = Offset.Zero
    var lifted = false
    var over = false
    val back = {
        over = true
        onEnd(false)
    }
    try {
        if (rests && down.type == PointerType.Touch) {
            // Moving sooner scrolls what it lies in.
            val rested = try {
                withTimeout(DittoMotion.HOLD) {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                    false
                }
            } catch (_: PointerEventTimeoutCancellationException) {
                true
            }
            if (!rested) return@awaitEachGesture
            lifted = true
            escapes.add(back)
            onMove(Offset.Zero, down.position)
        }
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if (change.isConsumed && !lifted) return@awaitEachGesture
            by += change.positionChange()
            if (!lifted && by.getDistance() >= LIFT.toPx()) {
                lifted = true
                escapes.add(back)
            }
            if (lifted) {
                change.consume()
                if (!over) onMove(by, down.position)
            }
        }
        if (lifted && !over) onEnd(true)
        over = true
    } finally {
        escapes.remove(back)
        if (lifted && !over) onEnd(false)
    }
}

internal val LIFT = 8.dp
