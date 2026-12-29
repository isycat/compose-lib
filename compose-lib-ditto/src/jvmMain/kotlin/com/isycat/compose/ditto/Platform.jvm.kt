package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.Cursor

internal actual fun resizePointer(way: Resizes): PointerIcon = when (way) {
    Resizes.Across -> PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
    Resizes.UpDown -> PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR))
    Resizes.Falling -> PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR))
    Resizes.Rising -> PointerIcon(Cursor(Cursor.SW_RESIZE_CURSOR))
}

internal actual val onMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

internal actual val typesOnScreen: Boolean = false
