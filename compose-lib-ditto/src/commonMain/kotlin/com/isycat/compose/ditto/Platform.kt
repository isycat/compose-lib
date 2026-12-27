package com.isycat.compose.ditto

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon

/** The pointer over what drags sideways, as an edge between two panes, and over what drags up and down. */
internal expect val across: PointerIcon
internal expect val upDown: PointerIcon

internal fun Modifier.acrossPointer(): Modifier = pointerHoverIcon(across)
internal fun Modifier.upDownPointer(): Modifier = pointerHoverIcon(upDown)

/** Whether this is a Mac, which writes its keys with signs. */
internal expect val onMac: Boolean

/** Whether text may come from a keyboard on the screen, or one the browser stands before, whose Enter is an action and no key. */
internal expect val typesOnScreen: Boolean
