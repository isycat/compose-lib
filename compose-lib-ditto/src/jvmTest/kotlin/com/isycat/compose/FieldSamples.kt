package com.isycat.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Choice
import com.isycat.compose.actions.SegmentedChoice
import com.isycat.compose.fields.Anchor
import com.isycat.compose.fields.AnchorPicker
import com.isycat.compose.fields.Axis
import com.isycat.compose.fields.AxisChoice
import com.isycat.compose.fields.AxisField
import com.isycat.compose.fields.AxisToggles
import com.isycat.compose.fields.ColourField
import com.isycat.compose.fields.ColourPicker
import com.isycat.compose.fields.Dial
import com.isycat.compose.fields.Field
import com.isycat.compose.fields.InlineEdit
import com.isycat.compose.fields.KeyField
import com.isycat.compose.fields.Limits
import com.isycat.compose.fields.LocalMaths
import com.isycat.compose.fields.LocalParameters
import com.isycat.compose.fields.Measure
import com.isycat.compose.fields.NumberField
import com.isycat.compose.fields.OnModelField
import com.isycat.compose.fields.Option
import com.isycat.compose.fields.Paint
import com.isycat.compose.fields.PairField
import com.isycat.compose.fields.Parameters
import com.isycat.compose.fields.Part
import com.isycat.compose.fields.PathField
import com.isycat.compose.fields.Pick
import com.isycat.compose.fields.PickField
import com.isycat.compose.fields.PickerGrid
import com.isycat.compose.fields.RangeField
import com.isycat.compose.fields.ReadValue
import com.isycat.compose.fields.Reference
import com.isycat.compose.fields.ReferenceField
import com.isycat.compose.fields.SearchField
import com.isycat.compose.fields.SelectField
import com.isycat.compose.fields.Slider
import com.isycat.compose.fields.Sums
import com.isycat.compose.fields.TagField
import com.isycat.compose.fields.TextArea
import com.isycat.compose.popups.MenuBody
import com.isycat.compose.popups.MenuHeading
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import com.isycat.compose.window.PropertyRow
import com.isycat.compose.window.PropertyRows
import com.isycat.compose.window.SwitchRow

/** A panel's ground with rows on it, as the property rows stand in one. */
@Composable
internal fun Ground(width: Dp, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.floating(Floating.Panel).width(width).padding(12.dp)) {
    FloatingContent { PropertyRows(content = content) }
}

@Composable
private fun Said(under: String, width: Dp, part: @Composable () -> Unit) = Column(Modifier.width(width), Arrangement.spacedBy(6.dp)) {
    part()
    Text(under, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
}

private val SOFT: @Composable () -> Unit = { Spacer(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White, Color.Transparent)))) }
private val HARD: @Composable () -> Unit = { Box(Modifier.fillMaxSize().padding(6.dp).background(Color(0xFFE9E7F2), RoundedCornerShape(50))) }
private val NAMES = listOf("None", "Soft", "Hard", "Slash", "Star", "Rivet", "Scales", "Cracks", "Bricks", "SkinPores", "Weave", "Horn", "Ear", "Scale")

internal val FIELDS: Map<String, Sample> = mapOf(
    "Field" to Sample(150) {
        Rows {
            Line {
                Said("Rest", 200.dp) { Field("Bearing block", {}, "Name") }
                Said("Empty", 200.dp) { Field("", {}, "Name", placeholder = "Name") }
                Said("", 200.dp) { Field("Bore/2", {}, "Name", error = "A name cannot hold a slash.") }
            }
            Line {
                Said("Read only", 200.dp) { ReadValue("1 482.6", unit = "cm³") }
                Said("Mixed", 200.dp) { Field(null, {}, "Name") }
                Said("Off", 200.dp) { Field("Set by the sketch", {}, "Name", enabled = false) }
            }
        }
    },
    "NumberField" to Sample(150) {
        CompositionLocalProvider(LocalMaths provides Sums(names = { name, _ -> 96.0.takeIf { name == "seat_diameter" } }), LocalParameters provides Parameters(setOf("seat_diameter")) {}) {
            Rows {
                Line {
                    Said("With a range", 150.dp) { NumberField(48.0, {}, "Size", unit = Measure.Pixels, limits = Limits(0.0, 130.0)) }
                    Said("No range", 150.dp) { NumberField(12.5, {}, "Width", unit = Measure.Millimetres) }
                    Said("Wrong", 150.dp) { NumberField(180.0, {}, "Width", unit = Measure.Millimetres, error = "Past the sheet’s edge") }
                }
                Line {
                    Said("With a parameter, and what it comes to", 230.dp) { NumberField(48.0, {}, "Seat", unit = Measure.Millimetres, sum = "seat_diameter / 2", onSum = {}) }
                    Said("A count, with steps", 150.dp) { NumberField(60.0, {}, "Count", decimals = 0, steppers = true) }
                    Said("The unit as text", 150.dp) { NumberField(5.0, {}, "Size", unit = Measure.Millimetres, written = true) }
                }
            }
        }
    },
    "AxisField" to Sample(340) {
        val cm = Measure.Centimetres
        Line(16) {
            Ground(320.dp) {
                AxisField("Location", Part(0.0, {}), Part(0.0, {}), Part(12.0, {}), unit = cm)
                AxisField("Rotation", Part(0.0, {}), Part(0.0, {}), Part(-8.0, {}), unit = Measure.Degrees)
                PairField("Size", "W" to "H", Part(63.0, {}), Part(88.0, {}), unit = cm, linked = true)
                RangeField(0.8, null, {}, {}, unit = cm)
            }
            // Too narrow for three beside the name: they stand under it.
            Ground(210.dp) { AxisField("Location", Part(120.25, {}), Part(-1200.5, {}), Part(12.0, {}), unit = cm) }
        }
    },
    "AxisChoice" to Sample(110) {
        Line(16) {
            Ground(260.dp) { PropertyRow("Axis") { AxisChoice(Axis.Z, {}, fill = true) } }
            Ground(260.dp) { PropertyRow("Planes") { AxisToggles(setOf(Axis.X, Axis.Z), {}, planes = true, fill = true) } }
        }
    },
    "Slider" to Sample(84) {
        Line(24) {
            Text("Brightness", Modifier.width(80.dp), Ditto.type.page)
            Slider(70.0, {}, Limits(0.0, 100.0), "Brightness", "70%", Modifier.width(420.dp))
        }
    },
    "SelectField" to Sample(270) {
        val falloffs = listOf(Option(0, "Smooth", DittoIcons.Tune), Option(1, "Linear", DittoIcons.Edit), Option(2, "Constant"))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.width(200.dp), Arrangement.spacedBy(6.dp)) {
                SelectField(falloffs, 0, {}, "Falloff")
                MenuBody(falloffs.map { MenuItem(it.name, it.icon, checked = it.value == 0) }, {}, most = 12)
            }
            Column(Modifier.width(240.dp), Arrangement.spacedBy(6.dp)) {
                SelectField(listOf(Option(0, "Bitter")), 0, {}, "Font")
                MenuBody(
                    listOf(MenuHeading("In this document"), MenuItem("Bitter", keys = "18 styles", checked = true), MenuItem("Lobster", keys = "1 style"), MenuHeading("All fonts"), MenuItem("Caveat", keys = "4 styles")), {}, least = 240.dp, most = 12,
                    head = { SearchField("", {}, "Search fonts", Modifier.fillMaxWidth().padding(bottom = 4.dp), onKey = it) },
                )
            }
        }
    },
    "SearchField" to Sample(74) {
        Line {
            SearchField("", {}, "Find an element", Modifier.width(264.dp))
            SearchField("bolt", {}, "Find an element", Modifier.width(264.dp), working = true)
        }
    },
    "PathField" to Sample(150) {
        Rows {
            Said("A place on disk", 360.dp) { PathField("D:/w/parts/bearing-block.step", {}, {}, "File") }
            Said("", 360.dp) { PathField("cards/art/fen.png", {}, {}, "Picture", icon = DittoIcons.Image, missing = "Not there any more") }
            PathField("D:/projects/parts/2026/bearings/large/bearing-block-with-seat.step", {}, {}, "File", Modifier.width(260.dp))
        }
    },
    "ReferenceField" to Sample(210) {
        Rows {
            Said("Holds two edges", 240.dp) { ReferenceField(listOf(Reference("Edge 1", DittoIcons.Tune), Reference("Edge 2")), false, {}, {}, "Edges", "Pick edges", counted = { "$it edges" }) }
            Said("Picking", 240.dp) { ReferenceField(emptyList(), true, {}, {}, "Faces", "Pick faces") }
            Said("Gone", 240.dp) { ReferenceField(listOf(Reference("Seat", gone = "It was deleted")), false, {}, {}, "Element", "Pick an element") }
        }
    },
    "ColourField" to Sample(272) {
        val orange = Color(0xFFD97A35)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.width(170.dp), Arrangement.spacedBy(12.dp)) {
                ColourField(Paint.Solid(orange), {}, "Colour")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColourField(Paint.None, {}, "Colour", Modifier.weight(1f))
                    ColourField(Paint.Mixed, {}, "Colour", Modifier.weight(1f))
                }
                ColourField(Paint.Solid(orange), {}, "Colour", filled = true)
            }
            FloatingContent {
                ColourPicker(
                    orange, {}, Modifier.floating(Floating.Panel).padding(12.dp),
                    listOf(orange, Color(0xFF8A4B22), Color(0xFFF5ECDD), Color(0xFF57A05A), Color(0xFF274F9B), Color(0x805D2A8C)), onPipette = {},
                )
            }
        }
    },
    "KeyField" to Sample(74) {
        Line {
            KeyField(listOf(listOf("Shift", "E")), {}, "Extrude")
            KeyField(listOf(listOf("Ctrl", "Alt", "X")), {}, "Cut", clash = "Also Cut plane", width = 140.dp)
        }
    },
    "TagField" to Sample(74) { TagField(listOf("panels", "ux"), {}, "Tags", Modifier.width(360.dp)) },
    "TextArea" to Sample(120) { TextArea("Two bolts were too few.\nFour holds the seat flat.", {}, "Note", Modifier.width(360.dp)) },
    "InlineEdit" to Sample(74) {
        Row(Modifier.width(300.dp).height(Ditto.sizes.row).background(Ditto.colors.primaryContainer, RoundedCornerShape(8.dp)).padding(start = 28.dp, end = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Icon(DittoIcons.Tune, null, size = 14.dp)
            InlineEdit("Seat", {}, {}, Modifier.weight(1f))
        }
    },
    "OnModelField" to Sample(114) {
        Line(28) {
            OnModelField(12.0, {}, "Height", unit = Measure.Millimetres, axis = Ditto.colors.axisZ)
            OnModelField(50.0, {}, "Width", unit = Measure.Millimetres)
            OnModelField(13.0, {}, "Radius", unit = Measure.Millimetres, word = "Radius", width = 150.dp, focused = true)
        }
    },
    "Dial" to Sample(80) {
        Line(6) {
            Dial(35.0, {}, "Angle", size = 40.dp)
            NumberField(35.0, {}, "Angle", Modifier.width(90.dp), unit = Measure.Degrees)
            Dial(35.0, {}, "Angle")
        }
    },
    "AnchorPicker" to Sample(180) { AnchorPicker(Anchor.Centre, {}, "Held by") },
    "PickField" to Sample(476) {
        val picks = NAMES.mapIndexed { at, name -> Pick(at, name, if (at % 3 == 2) HARD else SOFT) }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ground(260.dp) {
                PropertyRow("Alpha") { PickField(picks, 1, {}, "Alpha", "Search alphas and stamps", Modifier.weight(1f)) }
                PropertyRow("Stencil") { PickField(picks, 2, {}, "Stencil", "Search stencils", Modifier.weight(1f)) }
            }
            FloatingContent { Box(Modifier.floating(Floating.Menu).width(288.dp).padding(8.dp)) { PickerGrid(picks, 1, {}, "Search alphas and stamps") } }
        }
    },
    "PropertyRow" to Sample(330) {
        val mm = Measure.Millimetres
        Ground(300.dp) {
            PropertyRow("Radius") { NumberField(2.0, {}, "Radius", Modifier.weight(1f), unit = mm, limits = Limits(0.0, 30.0)) }
            PropertyRow("Profile") { SegmentedChoice(listOf(Choice(0, "Round"), Choice(1, "Chamfer")), 0, {}, fill = true) }
            AxisField("Position", Part(0.0, {}), Part(0.0, {}), Part(12.4, {}), unit = mm)
            PropertyRow("Clearance", changed = "0.1 mm") { NumberField(0.2, {}, "Clearance", Modifier.weight(1f), unit = mm) }
            PropertyRow("Volume") { ReadValue("1 482.6", unit = "cm³") }
            SwitchRow("Cast shadows", true, {})
            SwitchRow("Limit", true, {}) { NumberField(40.0, {}, "Limit", Modifier.weight(1f), unit = mm) }
        }
    },
)
