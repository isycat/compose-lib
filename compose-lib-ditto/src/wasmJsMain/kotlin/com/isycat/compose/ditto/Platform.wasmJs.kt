@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.fromKeyword

internal actual val across: PointerIcon = PointerIcon.fromKeyword("ew-resize")
internal actual val upDown: PointerIcon = PointerIcon.fromKeyword("ns-resize")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun platform(): String = js("navigator.platform || ''")

internal actual val onMac: Boolean = platform().startsWith("Mac")

internal actual val typesOnScreen: Boolean = true
