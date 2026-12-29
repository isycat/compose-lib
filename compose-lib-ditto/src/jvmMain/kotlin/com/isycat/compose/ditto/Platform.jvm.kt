package com.isycat.compose.ditto

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.ClipboardManager
import java.awt.Cursor
import java.awt.event.KeyEvent

internal actual fun resizePointer(way: Resizes): PointerIcon = when (way) {
    Resizes.Across -> PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
    Resizes.UpDown -> PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR))
    Resizes.Falling -> PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR))
    Resizes.Rising -> PointerIcon(Cursor(Cursor.SW_RESIZE_CURSOR))
}

internal actual val onMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

internal actual val typesOnScreen: Boolean = false

internal actual val wheelNotch: Float = 1f

@Suppress("DEPRECATION")
internal actual fun ClipboardManager.mayHoldText(): Boolean = hasText()

@Suppress("DEPRECATION")
internal actual suspend fun ClipboardManager.heldText(): String? = getText()?.text

// Compose's own `Key.Menu` is one no Java window ever sends.
internal actual val menuKey: Key = Key(KeyEvent.VK_CONTEXT_MENU)
