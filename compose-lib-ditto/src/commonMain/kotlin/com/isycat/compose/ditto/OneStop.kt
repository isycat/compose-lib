package com.isycat.compose.ditto

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager

/**
 * What this holds is one stop for Tab: it enters at [entry], where that says one, and the next Tab leaves the whole of it.
 * With [arrows] the arrow keys go from one to the next within; a choice moves by them itself.
 */
internal fun Modifier.oneStop(arrows: Boolean = false, entry: () -> FocusRequester? = { null }): Modifier = composed {
    val focus = LocalFocusManager.current
    // Asked as the keyboard goes on, never drawn: no state of the composition's.
    val leaving = remember { booleanArrayOf(false) }
    onKeyEvent { event ->
        if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return@onKeyEvent false
        val to = when (event.key) {
            Key.Tab -> if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next
            Key.DirectionLeft -> FocusDirection.Left
            Key.DirectionRight -> FocusDirection.Right
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onKeyEvent false
        }
        val leaves = event.key == Key.Tab
        if (!leaves && !arrows) return@onKeyEvent false
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent true
        leaving[0] = leaves
        try {
            focus.moveFocus(to)
        } finally {
            leaving[0] = false
        }
        true
    }.focusProperties {
        onEnter = { if (requestedFocusDirection == FocusDirection.Next || requestedFocusDirection == FocusDirection.Previous) entry()?.requestFocus() }
        onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() }
    }.focusGroup().focusProperties { if (leaving[0]) canFocus = false }
}

private val ARROWS = setOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)
