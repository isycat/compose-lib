@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.fromKeyword

internal actual fun resizePointer(way: Resizes): PointerIcon = when (way) {
    Resizes.Across -> PointerIcon.fromKeyword("ew-resize")
    Resizes.UpDown -> PointerIcon.fromKeyword("ns-resize")
    Resizes.Falling -> PointerIcon.fromKeyword("nwse-resize")
    Resizes.Rising -> PointerIcon.fromKeyword("nesw-resize")
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun platform(): String = js("navigator.platform || ''")

internal actual val onMac: Boolean = platform().startsWith("Mac")

internal actual val typesOnScreen: Boolean = true
