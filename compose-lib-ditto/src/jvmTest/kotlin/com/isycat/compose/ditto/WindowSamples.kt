package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

private val FILLETS = listOf(
    Tool("Element fillet", DittoIcons.JoinInner, listOf("F")) {}, Tool("Chamfer", DittoIcons.Crop, listOf("Shift", "F")) {},
    Tool("Face fillet", DittoIcons.CropSquare) {}, Tool("Draft", DittoIcons.Edit, listOf("D")) {},
)

private val FILLET = Tool("Element fillet", DittoIcons.JoinInner, listOf("F"), on = true, family = FILLETS) {}

internal val WINDOWS: Map<String, Sample> = mapOf(
    "Panel" to Sample(260) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel("Elements", Modifier.width(272.dp), folded = false, onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}) }) {
                SearchField("", {}, "Find an element")
                PropertyRow("Volume") { ReadValue("12.4", unit = "cm³") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel("Datums", Modifier.width(272.dp), folded = true, onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}) }) {}
                OneOffPanel("Element fillet", {}, {}, Modifier.width(272.dp), icon = DittoIcons.JoinInner, aside = { IconButton(DittoIcons.Delete, "Delete", {}) }) {
                    PropertyRow("Radius") { NumberField(2.0, {}, "Radius", unit = Measure.Millimetres, limits = Limits(0.0, 20.0)) }
                    SwitchRow("Tangent edges", true, {})
                }
            }
        }
    },
    // What a heading asks for in small has the one size all the same, and a panel with nothing in it is its heading.
    "PanelHeadings" to Sample(400, 330) {
        Rows(8) {
            Panel("Modifiers", Modifier.width(288.dp), folded = false, onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}, size = IconSize.Small, opensMenu = true) }) {
                PropertyRow("Bevel") { NumberField(2.0, {}, "Bevel", unit = Measure.Millimetres) }
                Section("Sizes", actions = { IconButton(DittoIcons.Add, "Add a size", {}, size = IconSize.Small, opensMenu = true) }) {}
            }
            Panel("Retopology", Modifier.width(288.dp), folded = false, onFold = {}) { PropertyRow("Faces") { NumberField(5000.0, {}, "Faces", decimals = 0) } }
            Panel("Face groups", Modifier.width(288.dp), folded = false, onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}) }) { ItemList(emptyList<ListItem<Int>>(), picked = null, onPick = {}) }
        }
    },
    "OneOffPanel" to Sample(290) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OneOffPanel("Bevel", {}, {}, Modifier.width(288.dp), main = "Done") {
                PropertyRow("Width") { NumberField(1.5, {}, "Width", unit = Measure.Centimetres, limits = Limits(0.0, 5.0)) }
                PropertyRow("Segments") { NumberField(3.0, {}, "Segments", limits = Limits(0.0, 10.0), decimals = 0) }
                PropertyRow("Angle") { NumberField(30.0, {}, "Angle", unit = Measure.Degrees, limits = Limits(0.0, 180.0)) }
                SwitchRow("Clamp overlap", true, {})
            }
            OneOffPanel("Plane", {}, {}, Modifier.width(288.dp)) {
                PropertyRow("From") { SegmentedChoice(listOf(Choice("XY", "XY"), Choice("XZ", "XZ"), Choice("YZ", "YZ")), "XY", {}, fill = true) }
                PropertyRow("Offset") { NumberField(0.0, {}, "Offset", unit = Measure.Millimetres) }
            }
        }
    },
    "Section" to Sample(310) {
        Panel("Unwrap", Modifier.width(300.dp), docked = Edge.Right) {
            PropertyRow("Margin") { NumberField(4.0, {}, "Margin", unit = Measure.Pixels, limits = Limits(0.0, 32.0)) }
            Section("Quality") {
                PropertyRow("Colour by") { SegmentedChoice(listOf(Choice("Stretch", "Stretch"), Choice("Island", "Island"), Choice("None", "None")), "Stretch", {}, fill = true) }
                PropertyRow("Stretch") { ReadValue("4.2", unit = "% average") }
            }
            Section("Brush", DittoIcons.Edit, actions = { IconButton(DittoIcons.Add, "New brush", {}, size = IconSize.Small) }, summary = "Soft round") { PropertyRow("Size") { NumberField(48.0, {}, "Size", unit = Measure.Pixels, limits = Limits(1.0, 1000.0, logarithmic = true)) } }
        }
    },
    "PanelMenu" to Sample(190) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel("Layers", Modifier.width(240.dp), folded = false, onFold = {}) { PropertyRow("Opacity") { NumberField(100.0, {}, "Opacity", unit = Measure.Percent, limits = Limits(0.0, 100.0)) } }
            MenuBody(listOf(MenuItem("Fold") {}, MenuItem("Dock left") {}, MenuItem("Float") {}), {})
            MenuBody(listOf(MenuItem("New parameter", DittoIcons.Add) {}, MenuLine, MenuItem("Fold") {}, MenuItem("Dock left") {}, MenuItem("Float") {}), {})
        }
    },
    "ActionBar" to Sample(300) {
        val sketch = Tool("Sketch", DittoIcons.Edit) {}
        val box = Tool("Box", DittoIcons.ViewInAr, family = FILLETS) {}
        val rest = listOf(Tool("Measure", DittoIcons.Straighten) {}, Tool("Delete", DittoIcons.Delete) {})
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(400.dp, 260.dp)) { ActionBar(listOf(listOf(sketch, box, FILLET), rest), remember { BarPlace() }, Modifier.fillMaxSize()) }
            Box(Modifier.size(60.dp, 260.dp)) { ActionBar(listOf(listOf(sketch, box, FILLET), rest), remember { BarPlace("Left") }, Modifier.fillMaxSize()) }
            Box(Modifier.size(180.dp, 260.dp)) { ActionBar(listOf(listOf(sketch, box), rest, listOf(FILLET)), remember { BarPlace("Free|0|40") }, Modifier.fillMaxSize()) }
        }
    },
    "ToolStock" to Sample(200) {
        val stock = ToolStock("More tools", listOf(Tool("Measure", DittoIcons.Straighten, on = true) {}, Tool("Delete", DittoIcons.Delete) {}), "Drop to move to More tools", "All are on the bar") { _, _ -> }
        val groups = listOf(listOf(Tool("Sketch", DittoIcons.Edit) {}, FILLET), listOf(Tool("Box", DittoIcons.ViewInAr) {}))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(400.dp, 160.dp)) { ActionBar(groups, remember { BarPlace() }, stock, Modifier.fillMaxSize()) }
            Box(Modifier.size(60.dp, 160.dp)) { ActionBar(groups, remember { BarPlace("Left") }, stock, Modifier.fillMaxSize()) }
        }
    },
    "HoldMenu" to Sample(180) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolButton(FILLET)
            HoldMenu(FILLET) {}
        }
    },
    "ViewEye" to Sample(100) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (ground in listOf(Color(0xFF111118), Color(0xFF8A8F98), Color(0xFFF2F2F2))) Box(Modifier.size(60.dp).background(ground), Alignment.Center) { ViewEye { emptyList() } }
        }
    },
    "SecondView" to Sample(540) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SecondView("3D View", {}, Modifier.size(264.dp, 240.dp), onSwap = {}) { ViewEye(Modifier.align(Alignment.BottomEnd).padding(6.dp), small = true) { emptyList() } }
                SecondView("2D View", {}, Modifier.size(264.dp, 240.dp), remark = "Island 4", onExpand = {}) { ViewEye(Modifier.align(Alignment.BottomEnd).padding(6.dp), small = true) { emptyList() } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SecondView("Schematic", {}, Modifier.size(264.dp, 240.dp), onSwap = {}, tabs = listOf("Schematic", "Board", "3D")) {}
                SecondView("Board", {}, Modifier.size(320.dp, 240.dp), remark = "Island 4", onSwap = {}, tabs = listOf("Schematic", "Board", "3D"), shown = 1) {}
            }
        }
    },
    "HeadsUp" to Sample(180) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            HeadsUp("+2 mm")
            HeadsUp("+104 mm", icon = DittoIcons.Lock, note = "large steps")
        }
    },
    "Prompt" to Sample(160) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Alone { Prompt("Create link?", listOf(Answer("No") {}, Answer("Yes") {})) }
            Alone { Prompt("wall is locked", listOf(Answer("Dismiss") {}, Answer("Unlock") {}), about = "Unlock it to change it", icon = DittoIcons.Lock) }
            Alone { Prompt("Bore is used", listOf(Answer("Cancel") {}, Answer("Delete all 3", deletes = true) {}), buildAnnotatedString {
                withLink(LinkAnnotation.Clickable("1") {}) { append("Fillet 2") }
                append(", ")
                withLink(LinkAnnotation.Clickable("2") {}) { append("Chamfer 1") }
            }) }
        }
    },
)

/** Each over a view of its own, as only one question stands over a view. */
@Composable
private fun Alone(question: @Composable () -> Unit) = CompositionLocalProvider(LocalQuestions provides remember { Questions() }, content = question)
