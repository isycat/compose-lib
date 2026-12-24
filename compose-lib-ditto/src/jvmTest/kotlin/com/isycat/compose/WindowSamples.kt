package com.isycat.compose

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
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Choice
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.actions.SegmentedChoice
import com.isycat.compose.fields.Limits
import com.isycat.compose.fields.Measure
import com.isycat.compose.fields.NumberField
import com.isycat.compose.window.PropertyRow
import com.isycat.compose.fields.ReadValue
import com.isycat.compose.fields.SearchField
import com.isycat.compose.window.SwitchRow
import com.isycat.compose.popups.MenuBody
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.popups.MenuLine
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.window.ActionBar
import com.isycat.compose.window.Answer
import com.isycat.compose.window.BarPlace
import com.isycat.compose.window.Edge
import com.isycat.compose.window.HeadsUp
import com.isycat.compose.window.HoldMenu
import com.isycat.compose.window.OneOffPanel
import com.isycat.compose.window.Panel
import com.isycat.compose.window.Prompt
import com.isycat.compose.window.SecondView
import com.isycat.compose.window.Section
import com.isycat.compose.window.Tool
import com.isycat.compose.window.ToolButton
import com.isycat.compose.window.ViewEye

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
    "Section" to Sample(240) {
        Panel("Unwrap", Modifier.width(300.dp), docked = Edge.Right) {
            PropertyRow("Margin") { NumberField(4.0, {}, "Margin", unit = Measure.Pixels, limits = Limits(0.0, 32.0)) }
            Section("Quality") {
                PropertyRow("Colour by") { SegmentedChoice(listOf(Choice("Stretch", "Stretch"), Choice("Island", "Island"), Choice("None", "None")), "Stretch", {}, fill = true) }
                PropertyRow("Stretch") { ReadValue("4.2", unit = "% average") }
            }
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
    "HoldMenu" to Sample(180) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolButton(FILLET)
            HoldMenu(FILLET) {}
        }
    },
    "SecondView" to Sample(280) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SecondView("3D View", {}, Modifier.size(264.dp, 240.dp), onSwap = {}) { ViewEye(Modifier.align(Alignment.BottomEnd).padding(6.dp), small = true) { emptyList() } }
            SecondView("2D View", {}, Modifier.size(264.dp, 240.dp), remark = "Island 4", onExpand = {}) { IconButton(DittoIcons.Tune, "Channel", {}, Modifier.padding(8.dp), size = IconSize.Small) }
        }
    },
    "HeadsUp" to Sample(80) { Box(Modifier.fillMaxWidth(), Alignment.Center) { HeadsUp("+2 mm") } },
    "Prompt" to Sample(160) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Prompt("Create link?", listOf(Answer("No") {}, Answer("Yes") {}))
            Prompt("wall is locked", listOf(Answer("Dismiss") {}, Answer("Unlock") {}), about = "Unlock it to change it", icon = DittoIcons.Lock)
            Prompt("Bore is used", listOf(Answer("Cancel") {}, Answer("Delete all 3", deletes = true) {}), about = "Fillet 2, Chamfer 1")
        }
    },
)
