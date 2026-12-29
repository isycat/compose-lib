package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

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
    Box(Modifier.size(932.dp, 588.dp)) { FilePicker(title, work, disk, browser, {}, {}, name = name) }
    LaunchedEffect(browser.shown.isNotEmpty()) { if (browser.shown.isNotEmpty()) browser.then() }
}

val FILES: Map<String, Sample> = mapOf(
    "DropZone" to Sample(560) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            DropZone("STEP, IGES, STL, 3MF, OBJ, DXF, SVG", Modifier.width(420.dp))
            DropZone("STEP, IGES, STL", Modifier.width(420.dp), onChoose = {})
            // As narrow as a start page's column.
            DropZone("Documents, SVG, DXF, PNG, JPEG, WebP, AVIF", Modifier.width(276.dp), onChoose = {})
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                DropSign(Dropped.Taken("Place on the page"), over = false, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
                DropSign(Dropped.Taken("Use as texture"), over = true, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
                DropSign(Dropped.Refused("No program here opens .mp3"), over = true, RoundedCornerShape(8.dp), Modifier.size(200.dp, 120.dp))
            }
        }
    },
    "Carried" to Sample(620) {
        val picture = remember { ColorPainter(Color(0xFF6FA8C9)) }
        val second = remember { ColorPainter(Color(0xFFD9B27C)) }
        Column(verticalArrangement = Arrangement.spacedBy(36.dp)) {
            Row(Modifier.padding(top = 16.dp), Arrangement.spacedBy(48.dp), Alignment.CenterVertically) {
                CarriedStack(1, picture = picture)
                CarriedStack(2, picture = picture, second = second)
                CarriedStack(12, kind = CarriedKind(DittoIcons.Description, "DXF"))
                CarriedStack(1, kind = CarriedKind(DittoIcons.Description, "PSD"), refused = true)
                CarriedStack(1, picture = picture, refused = true)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CarriedWords("Place 3 pictures", more = "Notes.docx is left out", icon = DittoIcons.AddCircle)
                CarriedWords("Place text")
                CarriedWords("dittoPRINT cannot read PSD files", refused = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.takesDrop(DropPlace.Could).size(120.dp, 32.dp).background(Ditto.colors.surfaceHigh))
                Box(Modifier.takesDrop(DropPlace.Lit).size(120.dp, 32.dp).background(Ditto.colors.surfaceHigh))
                CarriedStack(2, picture = picture, second = second, pictureSize = DpSize(66.dp, 93.dp))
                Box(Modifier.takesDrop(DropPlace.Lit, large = true).size(90.dp, 120.dp).background(Ditto.colors.surfaceHigh))
                Box(Modifier.size(200.dp, 130.dp).takesDrop(DropPlace.Lit, shape = RoundedCornerShape(12.dp), inside = true).background(Ditto.colors.surfaceLow))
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
