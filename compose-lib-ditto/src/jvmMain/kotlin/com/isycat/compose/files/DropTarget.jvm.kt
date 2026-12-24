@file:OptIn(ExperimentalComposeUiApi::class)

package com.isycat.compose.files

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import java.io.File
import java.net.URI

internal actual fun carriesFiles(event: DragAndDropEvent): Boolean = event.dragData() is DragData.FilesList

// Some systems hold a drag's files back until they are let go, and then throw.
internal actual fun filesOf(event: DragAndDropEvent): List<DroppedFile> =
    runCatching { (event.dragData() as? DragData.FilesList)?.readFiles() }.getOrNull().orEmpty().mapNotNull(::fileAt).map { DroppedFile(it.name, it.path) }

/** The file that [uri] names: a `file:` URI as the system writes it, or a plain path. */
internal fun fileAt(uri: String): File? = runCatching { if (uri.startsWith("file:")) File(URI(uri)) else File(uri) }.getOrNull()
