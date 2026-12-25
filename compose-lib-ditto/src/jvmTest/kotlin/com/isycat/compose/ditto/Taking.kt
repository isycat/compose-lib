package com.isycat.compose.ditto

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Something around a part that takes each movement of a press for its own while [taking], before the part hears it. */
internal fun Modifier.takesMoves(taking: () -> Boolean) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (taking() && it.previousPressed) it.consume() }
    }
}
