// Compose's native macOS has no function that says which key copies (isCopyKeyEvent throws), and asks for it at every key
// unless its SelectionManager is told not to, which it keeps to itself. Were that gone, this would not compile.
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER", "INVISIBLE_SETTER")

package com.isycat.compose.ditto

import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent

// Heard before Compose's own, which each composition has it ask again: so it is told at each key. Every other key goes on.
internal actual fun Modifier.hearsCopy(state: SelectionState): Modifier = onPreviewKeyEvent { event ->
    val manager = state.manager ?: return@onPreviewKeyEvent false
    manager.shouldIgnoreCopyKeyEvent = true
    val copies = event.key == Key.C && event.isMetaPressed || event.key == Key.Copy
    if (copies) manager.copy()
    copies
}
