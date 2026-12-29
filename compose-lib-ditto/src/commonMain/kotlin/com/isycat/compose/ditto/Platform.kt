package com.isycat.compose.ditto

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipboardManager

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

/** The key that opens the menu of what is chosen, beside the right Ctrl. */
internal expect val menuKey: Key
