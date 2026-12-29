package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.SystemPointerIcon

// By their names in the freedesktop cursor specification, which compose-kmp's windows map to the system's own.
internal actual fun resizePointer(way: Resizes): PointerIcon = when (way) {
    Resizes.Across -> SystemPointerIcon("ew-resize")
    Resizes.UpDown -> SystemPointerIcon("ns-resize")
    Resizes.Falling -> SystemPointerIcon("nwse-resize")
    Resizes.Rising -> SystemPointerIcon("nesw-resize")
}
