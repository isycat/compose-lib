package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.SystemPointerIcon

// By their names in the freedesktop cursor specification, which compose-kmp's windows map to the system's own.
internal actual val across: PointerIcon = SystemPointerIcon("ew-resize")
internal actual val upDown: PointerIcon = SystemPointerIcon("ns-resize")
internal actual val falling: PointerIcon = SystemPointerIcon("nwse-resize")
internal actual val rising: PointerIcon = SystemPointerIcon("nesw-resize")
