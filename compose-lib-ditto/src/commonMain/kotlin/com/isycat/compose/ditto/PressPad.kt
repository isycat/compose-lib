package com.isycat.compose.ditto

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlin.time.TimeSource

/**
 * A main button that tells how it is pressed rather than that it was, to try out what a key does by the time it is held.
 * [onPress] hears it go down, and how many milliseconds after the press before it, null for the first; [onRelease] how
 * many it was held. Space and Enter press it as the pointer does, and it is held wherever the pointer goes meanwhile.
 * A press that something else ends, as by the window losing the keyboard, is not released.
 */
@Composable
public fun PressPad(text: String, onPress: (since: Long?) -> Unit, onRelease: (held: Long) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val presses = remember { Presses() }
    presses.onPress = onPress
    presses.onRelease = onRelease
    Box(modifier) {
        ButtonFace(text, ButtonKind.Main) { shape, source, ground -> pressed(shape, enabled, source, ground) { own -> timed(presses, own, enabled) } }
    }
}

/** One press at a time, by the pointer or by the keys, whose times are not of one clock. */
private class Presses {
    var onPress: (Long?) -> Unit = {}
    var onRelease: (Long) -> Unit = {}
    private var down: PressInteraction.Press? = null
    private var byKeys = false
    private var at: Long? = null

    /** False where it is held already, as by a key that repeats. */
    fun press(now: Long, keys: Boolean, where: Offset, source: MutableInteractionSource): Boolean {
        if (down != null) return false
        val since = at?.takeIf { byKeys == keys }?.let { now - it }
        down = PressInteraction.Press(where).also { source.tryEmit(it) }
        byKeys = keys
        at = now
        onPress(since)
        return true
    }

    fun release(now: Long, keys: Boolean, source: MutableInteractionSource) {
        val press = down?.takeIf { byKeys == keys } ?: return
        down = null
        source.tryEmit(PressInteraction.Release(press))
        onRelease(now - (at ?: now))
    }

    fun cancel(keys: Boolean, source: MutableInteractionSource) {
        val press = down?.takeIf { byKeys == keys } ?: return
        down = null
        source.tryEmit(PressInteraction.Cancel(press))
    }
}

@Composable
private fun Modifier.timed(presses: Presses, source: MutableInteractionSource, enabled: Boolean): Modifier {
    val focus = remember { FocusRequester() }
    val start = remember { TimeSource.Monotonic.markNow() }
    fun now() = start.elapsedNow().inWholeMilliseconds
    return indication(source, LocalIndication.current).semantics(mergeDescendants = true) {
        role = Role.Button
        if (enabled) onClick {
            now().let { if (presses.press(it, true, Offset.Zero, source)) presses.release(it, true, source) }
            true
        } else disabled()
    }.onKeyEvent {
        if (!enabled || it.key != Key.Spacebar && it.key != Key.Enter && it.key != Key.NumPadEnter) return@onKeyEvent false
        if (it.type == KeyEventType.KeyDown) presses.press(now(), true, Offset.Zero, source)
        if (it.type == KeyEventType.KeyUp) presses.release(now(), true, source)
        true
    }.focusRequester(focus).onFocusChanged { if (!it.isFocused) presses.cancel(true, source) }.focusable(enabled, source).pointerInput(enabled) {
        if (enabled) awaitEachGesture {
            val first = awaitFirstDown()
            first.consume()
            focus.requestFocus()
            if (!presses.press(first.uptimeMillis, false, first.position, source)) return@awaitEachGesture
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id }
                    // Taken by something else, or by the system.
                    if (change == null || change.isConsumed) break
                    change.consume()
                    if (change.pressed) continue
                    presses.release(change.uptimeMillis, false, source)
                    break
                }
            } finally {
                presses.cancel(false, source)
            }
        }
    }
}
