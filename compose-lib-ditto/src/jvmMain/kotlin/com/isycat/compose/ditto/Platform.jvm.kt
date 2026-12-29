package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.ClipboardManager
import java.awt.Cursor

internal actual val across: PointerIcon = PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
internal actual val upDown: PointerIcon = PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR))
internal actual val falling: PointerIcon = PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR))
internal actual val rising: PointerIcon = PointerIcon(Cursor(Cursor.SW_RESIZE_CURSOR))

internal actual val onMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

internal actual val typesOnScreen: Boolean = false

internal actual val wheelNotch: Float = 1f

@Suppress("DEPRECATION")
internal actual fun ClipboardManager.mayHoldText(): Boolean = hasText()

@Suppress("DEPRECATION")
internal actual suspend fun ClipboardManager.heldText(): String? = getText()?.text
