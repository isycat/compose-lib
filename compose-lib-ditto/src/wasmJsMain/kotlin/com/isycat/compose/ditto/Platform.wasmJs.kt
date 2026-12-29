@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.fromKeyword
import androidx.compose.ui.platform.ClipboardManager
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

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

internal actual val wheelNotch: Float = 100f

@Suppress("DEPRECATION")
internal actual fun ClipboardManager.mayHoldText(): Boolean = true

// Compose's own clipboard has no text to give here, and the browser gives it only later, once it is allowed to.
@Suppress("DEPRECATION")
internal actual suspend fun ClipboardManager.heldText(): String? = suspendCancellableCoroutine { waits -> readClipboard { waits.resume(it) } }

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun readClipboard(then: (String?) -> Unit): Unit =
    js("{ const board = navigator.clipboard; if (board && board.readText) board.readText().then((text) => then(text), () => then(null)); else then(null); }")

internal actual val menuKey: Key = Key.Menu
