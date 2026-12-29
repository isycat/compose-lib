package com.isycat.compose.ditto

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.ClipboardManager

/** The pointer over what drags sideways, as an edge between two panes, over what drags up and down, and over a corner that sizes: from the top left to the bottom right, or the other way. */
internal expect val across: PointerIcon
internal expect val upDown: PointerIcon
internal expect val falling: PointerIcon
internal expect val rising: PointerIcon

internal fun Modifier.acrossPointer(): Modifier = pointerHoverIcon(across)
internal fun Modifier.upDownPointer(): Modifier = pointerHoverIcon(upDown)

/** Whether this is a Mac, which writes its keys with signs. */
internal expect val onMac: Boolean

/** Whether text may come from a keyboard on the screen, or one the browser stands before, whose Enter is an action and no key. */
internal expect val typesOnScreen: Boolean

/** How far a notch of the wheel is told to be: 1, or in a browser as many pixels as a page scrolls by it. */
internal expect val wheelNotch: Float

/** Whether this may hold text to paste: only asking for it tells in a browser. */
@Suppress("DEPRECATION")
internal expect fun ClipboardManager.mayHoldText(): Boolean

/** The text this holds, which a browser may ask its user for first. */
@Suppress("DEPRECATION")
internal expect suspend fun ClipboardManager.heldText(): String?
