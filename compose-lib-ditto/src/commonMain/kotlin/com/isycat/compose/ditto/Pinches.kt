package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput

/** One step of a pinch: the view goes along by [moved], then becomes [zoom] times as large about [at], where the fingers' middle is now. */
@Immutable
public class Pinch internal constructor(public val at: Offset, public val moved: Offset, public val zoom: Float)

/**
 * Two fingers over a view, on a touch screen: they move it along and zoom it as they part, both at once. A pinch of a
 * touchpad in a browser zooms it too, where the pointer is; the page itself is never zoomed by one.
 *
 * It stands before the view's own gestures in the chain and hears each event before them. One finger is theirs. As a
 * second one comes down, [onStart] tells the program to give up what the first began: a turn, a stroke, a box, a press
 * held still. From then until the last finger leaves, every event is consumed, which the view's gestures must heed: the
 * finger that stays neither turns the view nor clicks. [onEnd] tells that the last one has left. A touchpad's pinch has
 * neither a start nor an end.
 */
@Composable
public fun Modifier.pinches(onStart: () -> Unit = {}, onEnd: () -> Unit = {}, onPinch: (Pinch) -> Unit): Modifier {
    val starts by rememberUpdatedState(onStart)
    val ends by rememberUpdatedState(onEnd)
    val pinched by rememberUpdatedState(onPinch)
    return pointerInput(Unit) {
        takePinches()
        awaitPointerEventScope {
            var on = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Scroll) {
                    val zoom = event.touchpadZoom()
                    if (zoom == 1f) continue
                    pinched(Pinch(event.changes.first().position, Offset.Zero, zoom))
                    event.changes.forEach { it.consume() }
                    continue
                }
                val down = event.changes.count { it.pressed && it.type == PointerType.Touch }
                if (!on && down < 2) continue
                if (!on) starts()
                on = true
                val moved = event.calculatePan()
                val zoom = event.calculateZoom()
                if (down >= 2 && (moved != Offset.Zero || zoom != 1f)) pinched(Pinch(event.calculateCentroid(useCurrent = true), moved, zoom))
                event.changes.forEach { it.consume() }
                if (down == 0) {
                    on = false
                    ends()
                }
            }
        }
    }
}

/**
 * Takes pinches from a browser, which zooms the page by them otherwise: two fingers' where the program is the whole page,
 * and a touchpad's, for [touchpadZoom] to read. A program calls it as it is first composed, so that none zooms the page
 * before a view with [pinches] shows; elsewhere it does nothing.
 */
public expect fun takePinches()

/** How many times larger this scroll event makes a view where it is a touchpad's pinch; 1 for a wheel, or two fingers that scroll. */
public expect fun PointerEvent.touchpadZoom(): Float
