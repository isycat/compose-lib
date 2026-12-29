package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.Cursor

internal actual val across: PointerIcon = PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
internal actual val upDown: PointerIcon = PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR))
internal actual val falling: PointerIcon = PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR))
internal actual val rising: PointerIcon = PointerIcon(Cursor(Cursor.SW_RESIZE_CURSOR))

internal actual val onMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

internal actual val typesOnScreen: Boolean = false
