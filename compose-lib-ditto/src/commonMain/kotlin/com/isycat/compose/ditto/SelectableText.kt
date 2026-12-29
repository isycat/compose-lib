package com.isycat.compose.ditto

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The texts in [content], to be selected with the mouse and copied: Compose's `SelectionContainer`, which it stands for in
 * every program that also runs natively on macOS, where any key pressed on Compose's own ends the program.
 */
@Composable
public fun SelectableText(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSelectionState()
    SelectionContainer(state, modifier.hearsCopy(state), content)
}

/** Does what Compose leaves undone on a system when a key is pressed on selected text. */
internal expect fun Modifier.hearsCopy(state: SelectionState): Modifier
