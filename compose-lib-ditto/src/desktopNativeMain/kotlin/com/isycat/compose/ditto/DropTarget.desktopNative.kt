@file:OptIn(ExperimentalComposeUiApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent

internal actual fun carriesFiles(event: DragAndDropEvent): Boolean = event.files.isNotEmpty()

internal actual fun filesOf(event: DragAndDropEvent): List<DroppedFile> = event.files.map { DroppedFile(it.substringAfterLast('/').substringAfterLast('\\'), it) }
