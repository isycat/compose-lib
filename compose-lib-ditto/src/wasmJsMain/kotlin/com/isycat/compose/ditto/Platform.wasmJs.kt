@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.fromKeyword
import androidx.compose.ui.platform.ClipboardManager
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

internal actual val across: PointerIcon = PointerIcon.fromKeyword("ew-resize")
internal actual val upDown: PointerIcon = PointerIcon.fromKeyword("ns-resize")
internal actual val falling: PointerIcon = PointerIcon.fromKeyword("nwse-resize")
internal actual val rising: PointerIcon = PointerIcon.fromKeyword("nesw-resize")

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
