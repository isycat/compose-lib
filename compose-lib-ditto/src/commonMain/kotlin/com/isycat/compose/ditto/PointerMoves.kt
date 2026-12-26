package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Whether the mouse itself moves over a list whose rows it chooses by pointing. A list that opens, is typed in or scrolls
 * under a mouse at rest has Compose tell its rows of the mouse too, as entering them and even as moving, and a row that
 * took the choice then would take it from the keys.
 */
public class PointerMoves internal constructor() {
    private var at: Offset? = null
    private var moves = false

    /** On what holds the list and stays where it is as the list scrolls. */
    public val over: Modifier = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                // Before the rows hear it. Where the mouse is found first says nothing of whether it moves.
                val now = awaitPointerEvent(PointerEventPass.Initial).changes.first().position
                moves = at != null && now != at
                at = now
            }
        }
    }

    /** On a row: [onPoint] as the mouse moves on it. */
    public fun row(onPoint: () -> Unit): Modifier = Modifier.pointerInput(this, onPoint) {
        awaitPointerEventScope {
            while (true) {
                val type = awaitPointerEvent().type
                if (moves && (type == PointerEventType.Move || type == PointerEventType.Enter)) onPoint()
            }
        }
    }
}

@Composable
public fun rememberPointerMoves(): PointerMoves = remember { PointerMoves() }
