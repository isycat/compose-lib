package com.isycat.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.compose.files.DropSign
import com.isycat.compose.files.DropZone
import com.isycat.compose.files.Dropped
import com.isycat.compose.files.FileBrowser
import com.isycat.compose.files.FileKind
import com.isycat.compose.files.FilePicker
import com.isycat.compose.files.FileTypesBar
import com.isycat.compose.files.FileWork
import com.isycat.compose.files.MemoryDisk
import com.isycat.compose.files.rememberFileBrowser

private fun partsDisk() = MemoryDisk(
    "/home/", "/home/parts/", "/home/parts/bearing block/", "/home/parts/bearing block/fixtures/", "/home/parts/bearing block/old revisions/", "/home/parts/bearing block/bearing-block.step", "/home/parts/bearing block/flange-4-bolt.step",
    "/home/parts/bearing block/gearbox.step", "/home/parts/bearing block/hinge-pin.step", "/home/parts/bearing block/shelf-bracket.step",
).apply {
    dates = mapOf(
        "fixtures" to "12 Dec 2026", "old revisions" to "2 Dec 2026", "bearing-block.step" to "Today, 14:20", "flange-4-bolt.step" to "Today, 11:02", "gearbox.step" to "18 Dec 2026", "hinge-pin.step" to "17 Dec 2026", "shelf-bracket.step" to "14 Dec 2026",
    )
    sizes = mapOf("bearing-block.step" to 284_000L, "flange-4-bolt.step" to 96_000L, "gearbox.step" to 2_100_000L, "hinge-pin.step" to 31_000L, "shelf-bracket.step" to 58_000L)
}

@Composable
private fun Picker(title: String, work: FileWork, name: String = "", kinds: List<FileKind> = listOf(FileKind("STEP files", listOf(".step"))), then: FileBrowser.() -> Unit = {}) {
    val disk = remember { partsDisk() }
    val browser = rememberFileBrowser(disk, "/home/parts/bearing block", kinds)
    Box(Modifier.size(940.dp, 560.dp)) { FilePicker(title, work, disk, browser, {}, {}, name = name) }
    LaunchedEffect(browser.shown.isNotEmpty()) { if (browser.shown.isNotEmpty()) browser.then() }
}

val FILES: Map<String, Sample> = mapOf(
    "DropZone" to Sample(420) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            DropZone("STEP, IGES, STL, 3MF, OBJ, DXF, SVG", Modifier.width(420.dp))
            DropZone("STEP, IGES, STL", Modifier.width(420.dp), onChoose = {})
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                DropSign(Dropped.Taken("Place on the page"), over = false, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
                DropSign(Dropped.Taken("Use as texture"), over = true, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
                DropSign(Dropped.Refused("No program here opens .mp3"), over = true, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
            }
        }
    },
    "FilePicker" to Sample(2420, 980) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Picker("Export as STEP", FileWork.Save, "bearing-block.step") { press(2) }
            Picker("Open", FileWork.Open) { press(2) }
            Picker("Choose directory", FileWork.Directory, kinds = emptyList())
        }
    },
    "FileTypesBar" to Sample(220) {
        Column(Modifier.width(680.dp), Arrangement.spacedBy(16.dp)) {
            FileTypesBar("dittoCAD", ".dittocad, .step and .stp", {}, {})
            FileTypesBar("dittoCAD", "", {}, {}, failure = "Windows keeps this choice to itself: access denied")
        }
    },
)
