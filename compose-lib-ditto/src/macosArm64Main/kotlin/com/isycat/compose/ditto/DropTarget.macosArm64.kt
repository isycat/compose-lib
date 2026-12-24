package com.isycat.compose.ditto

import androidx.compose.ui.draganddrop.DragAndDropEvent

// Compose tells nothing of what is carried over a native window here.
internal actual fun carriesFiles(event: DragAndDropEvent): Boolean = false
internal actual fun filesOf(event: DragAndDropEvent): List<DroppedFile> = emptyList()
