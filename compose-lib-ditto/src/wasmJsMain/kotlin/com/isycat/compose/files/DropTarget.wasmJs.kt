@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalWasmJsInterop::class)

package com.isycat.compose.files

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.domDataTransferOrNull

internal actual fun carriesFiles(event: DragAndDropEvent): Boolean = event.transferData?.domDataTransferOrNull?.let(::hasFiles) == true

internal actual fun filesOf(event: DragAndDropEvent): List<DroppedFile> {
    val files = event.transferData?.domDataTransferOrNull?.let(::files) ?: return emptyList()
    return (0 until files.length).mapNotNull { files[it] }.map { DroppedFile(nameOf(it), handle = it) }
}

private fun hasFiles(transfer: JsAny): Boolean = js("Array.from(transfer.types).includes('Files')")

private fun files(transfer: JsAny): JsArray<JsAny> = js("Array.from(transfer.files)")

private fun nameOf(file: JsAny): String = js("file.name")
