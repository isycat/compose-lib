package com.isycat.compose.behaviour

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/** Hears a press of the middle button, as it is let go over this. Null hears nothing. */
internal fun Modifier.middlePressed(onPress: (() -> Unit)?): Modifier = if (onPress == null) this else composed {
    val press by rememberUpdatedState(onPress)
    pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitPointerEvent()
            if (first.type != PointerEventType.Press || !first.buttons.isTertiaryPressed) return@awaitEachGesture
            first.changes.forEach { it.consume() }
            while (true) {
                val event = awaitPointerEvent()
                event.changes.forEach { it.consume() }
                if (event.buttons.isTertiaryPressed) continue
                if (event.changes.none { it.isOutOfBounds(size, extendedTouchPadding) }) press()
                break
            }
        }
    }
}
