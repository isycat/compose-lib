package com.isycat.compose.ditto

import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.ui.Modifier

// Compose copies by itself here.
internal actual fun Modifier.hearsCopy(state: SelectionState): Modifier = this
