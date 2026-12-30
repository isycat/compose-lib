package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo

/** The keys held with a press or a key. */
internal class KeysHeld(val shift: Boolean, val ctrl: Boolean, val meta: Boolean, val alt: Boolean) {
    /** Whether a thing chosen with them is added to what is chosen. */
    val add: Boolean get() = shift || ctrl || meta
}

/**
 * Which keys were held as a part was pressed. [hears] stands round the part, and [held] is asked in its click, which says nothing
 * of them. Compose's `WindowInfo.keyboardModifiers` can't be asked for them alone: only Java's windows and compose-kmp's keep it,
 * not Compose's own on macOS nor its page in a browser, and they know only the keys they were told of.
 */
internal class HeardKeys(private val window: () -> WindowInfo) {
    private var heard: KeysHeld? = null

    val hears: Modifier = Modifier.onPreviewKeyEvent { event ->
        heard = KeysHeld(event.isShiftPressed, event.isCtrlPressed, event.isMetaPressed, event.isAltPressed)
        false
    }.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val keys = event.keyboardModifiers
                if (event.type == PointerEventType.Press) heard = KeysHeld(keys.isShiftPressed, keys.isCtrlPressed, keys.isMetaPressed, keys.isAltPressed)
            }
        }
    }

    /** The keys of the press or key that is under way, or the window's where there was none, as for a screen reader's click. */
    fun held(): KeysHeld {
        val now = heard ?: window().keyboardModifiers.let { KeysHeld(it.isShiftPressed, it.isCtrlPressed, it.isMetaPressed, it.isAltPressed) }
        heard = null
        return now
    }
}

@Composable
internal fun rememberHeardKeys(): HeardKeys {
    val window = rememberUpdatedState(LocalWindowInfo.current)
    return remember { HeardKeys { window.value } }
}
