@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.MacosCursor
import androidx.compose.ui.input.pointer.PointerIcon
import platform.AppKit.NSCursor

// AppKit has no slanted arrows every macOS it runs on would give, so a corner shows those of its side.
internal actual fun resizePointer(way: Resizes): PointerIcon = MacosCursor(if (way == Resizes.UpDown) NSCursor.resizeUpDownCursor else NSCursor.resizeLeftRightCursor)
