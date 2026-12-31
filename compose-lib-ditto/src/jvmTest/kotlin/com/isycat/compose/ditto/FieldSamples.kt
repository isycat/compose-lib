package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
    "Field" to Sample(240) {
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
            Line {
                val bones = FieldNames(listOf(Option("hand_r", "hand_r")))
                Said("Knows its names", 200.dp) { Field("hand_r", {}, "Bone", names = bones) }
                Said("None of them", 200.dp) { Field("hand_right", {}, "Bone", names = bones) }
            }
        }
    },
    "NumberField" to Sample(150) {
        CompositionLocalProvider(LocalMaths provides Sums(names = { name, _ -> 96.0.takeIf { name == "seat_diameter" } }), LocalParameters provides Parameters(setOf("seat_diameter")) {}) {
            Rows {
                Line {
                    Said("With a range", 150.dp) { NumberField(48.0, {}, "Size", unit = Measure.Pixels, limits = Limits(0.0, 130.0)) }
                    Said("Past a soft range", 150.dp) { NumberField(140.0, {}, "Share", unit = Measure.Percent, limits = Limits(0.0, 100.0, soft = true)) }
                    Said("A wide range", 150.dp) { NumberField(1.0, {}, "Scale", limits = Limits(0.01, 100.0, logarithmic = true)) }
                    Said("No range", 150.dp) { NumberField(12.5, {}, "Width", unit = Measure.Millimetres) }
                    Said("Wrong", 150.dp) { NumberField(180.0, {}, "Width", unit = Measure.Millimetres, error = "Past the sheet’s edge") }
                }
                Line {
                    Said("With a parameter, and what it comes to", 230.dp) { NumberField(48.0, {}, "Seat", unit = Measure.Millimetres, sum = "seat_diameter / 2", onSum = {}) }
                    Said("A count, with steps", 150.dp) { NumberField(60.0, {}, "Count", decimals = 0, steppers = true) }
                    Said("The unit as text", 150.dp) { NumberField(5.0, {}, "Size", unit = Measure.Millimetres, written = true) }
                    Said("A reading in the unit that suits it", 220.dp) { NumberField(1200.0, {}, "Frequency", unit = Measure("Hz", Kind.Frequency), say = { "1.2 kHz" }, typed = "1200") }
                }
            }
        }
    },
    "AssetField" to Sample(130) {
        Ground(280.dp) {
            PropertyRow("Model") { ReferenceField("tuft.gltf", {}, "Model", icon = DittoIcons.ViewInAr, onGo = {}, goes = "Show it in the assets", goIcon = DittoIcons.FitScreen, iconColor = Ditto.colors.success) }
            PropertyRow("Sketch") { ReferenceField("Rim", {}, "Sketch", icon = DittoIcons.CropSquare, onGo = {}, onClear = {}) }
        }
    },
    "AxisBack" to Sample(170) {
        Ground(340.dp) { AxisField("Position", Part(1.0, {}), Part(0.0, {}), Part(2.0, {}), unit = Measure.Degrees, changed = "0, 0, 0") }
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
    "TripleField" to Sample(280) {
        Ground(284.dp) {
            TripleField("Inside", Triple("W", "H", "D"), Part(200.0, {}), Part(52.0, {}), Part(148.0, {}), unit = Measure.Millimetres)
            TripleField("Outside of it", Triple("W", "H", "D"), Part(1207.5, {}), Part(57.0, {}), Part(1153.0, {}), unit = Measure.Millimetres)
        }
    },
    "PairField" to Sample(300) {
        val mm = Measure.Millimetres
        // A panel 308 wide, a narrower one, and a number there is no room for.
        Line(16) {
            Ground(308.dp) {
                PairField("Dimensions", "W" to "H", Part(52.92, {}), Part(28.35, {}), unit = mm, linked = true)
                PairField("Dimensions", "W" to "H", Part(210.0, {}), Part(297.0, {}), unit = mm)
                PairField("Size", "W" to "H", Part(1207.55, {}), Part(1153.25, {}), unit = mm, linked = false)
            }
            Ground(220.dp) {
                PairField("Dimensions", "W" to "H", Part(52.92, {}), Part(28.35, {}), unit = mm, linked = true)
                Line { listOf("", "W").forEach { NumberField(123456.78, {}, "Width", Modifier.width(76.dp), unit = mm, word = it) } }
                PropertyRow("Padding") {
                    NumberField(8.0, {}, "Padding across", Modifier.weight(1f), unit = mm, icon = DittoIcons.SwapHoriz)
                    NumberField(4.0, {}, "Padding down", Modifier.weight(1f), unit = mm, icon = DittoIcons.SwapVert)
                }
            }
        }
    },
    "AxisChoice" to Sample(110) {
        Line(16) {
            Ground(260.dp) { PropertyRow("Axis") { AxisChoice(Axis.Z, {}, fill = true) } }
            Ground(260.dp) { PropertyRow("Planes") { AxisToggles(setOf(Axis.X, Axis.Z), {}, planes = true, fill = true) } }
        }
    },
    "Slider" to Sample(150) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Line(24) {
                Text("Brightness", Modifier.width(80.dp), Ditto.type.page)
                Slider(70.0, {}, Limits(0.0, 100.0), "Brightness", "70%", Modifier.width(420.dp))
            }
            Ground(268.dp) { Slider(72.0, {}, Limits(0.0, 100.0), "Fold", "72%", small = true) }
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
    "ReferenceField" to Sample(264) {
        Rows {
            Said("Holds two edges", 240.dp) { ReferenceField(listOf(Reference("Edge 1", DittoIcons.Tune), Reference("Edge 2")), false, {}, {}, "Edges", "Pick edges", counted = { "$it edges" }) }
            Said("With a picture", 240.dp) { ReferenceField("Brushed steel", {}, "Material", { Box(Modifier.background(Color(0xFF8A93A6))) }, onClear = {}) }
            Said("Picking", 240.dp) { ReferenceField(emptyList(), true, {}, {}, "Faces", "Pick faces") }
            Said("Gone", 240.dp) { ReferenceField(listOf(Reference("Seat", gone = "It was deleted")), false, {}, {}, "Element", "Pick an element") }
        }
    },
    "ColourField" to Sample(272) {
        val orange = Color(0xFFD97A35)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.width(170.dp), Arrangement.spacedBy(12.dp)) {
                ColourField(Paint.Solid(orange), {}, "Colour")
                ColourField(Paint.None, {}, "Colour", onAdd = {})
                ColourField(Paint.Mixed, {}, "Colour")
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
    "LightColourField" to Sample(300) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.width(280.dp), Arrangement.spacedBy(8.dp)) {
                PropertyRow("Light") { LightColourField(LightColour(4.2f, 1.36f, 0.15f), {}, "Light", Modifier.weight(1f)) }
                PropertyRow("Glow") { LightColourField(LightColour(2f, 1.5f, 0.2f, 0.5f), {}, "Glow", Modifier.weight(1f), opacity = true) }
                PropertyRow("Emissive") { ColourField(LightColour(4f, 2f, 0f), {}, "Emissive", Modifier.weight(1f)) }
                PropertyRow("Fill") { ColourField(Paint.None, {}, "Fill", Modifier.weight(1f), onAdd = {}) }
                AxisField("Scale", Part(1.0, {}), Part(-0.5, {}))
            }
            LightPicker(LightColour(4f, 2f, 0f), {}, {}, linear = false, listOf(Color.Red, Color.White), opacity = true, null)
        }
    },
    "KeyField" to Sample(74) {
        Line {
            KeyField(listOf(listOf("Shift", "E")), {}, "Extrude")
            KeyField(listOf(listOf("Ctrl", "Alt", "X")), {}, "Cut", clash = "Also Cut plane", width = 140.dp)
        }
    },
    "TagField" to Sample(74) { TagField(listOf("panels", "ux"), {}, "Tags", Modifier.width(360.dp)) },
    "InlineSymbols" to Sample(370) {
        val find = { text: String -> Regex("\\{(\\w+)\\}").findAll(text).map { InlineSymbol(it.range, SymbolPicture(if (it.value == "{G}") Color(0xFF9BD3AE) else Color(0xFFF2B48A), if (it.value == "{wide}") 2f else 1f), name = it.range.first + 1..it.range.last - 1) }.toList() }
        Line {
            Ground(300.dp) {
                TextArea("{T}: Add {G}{G} or {wide}.\nPay {T}{wide}{G}, then draw a card and put {G} on it.", {}, "Rules", symbols = find, trail = { FieldButton(DittoIcons.Add, "Symbol") {} })
                TextArea("Add one\nplain line", {}, "Plain")
                Field("{wide}{G}{G}", {}, "Cost", symbols = find, trail = { FieldButton(DittoIcons.Add, "Symbol") {} })
                Field("{G} costs far more than fits in it {G}{G}{G} and more", {}, "Long", symbols = find)
                Field("No symbols", {}, "None", symbols = find)
                Field("{G}{T}", {}, "Code", symbols = find, code = true)
            }
            Ground(300.dp) {
                val picture: @Composable (Color) -> Unit = { Image(SymbolPicture(it), null, Modifier.fillMaxSize()) }
                val choices = listOf(Choice(0, "Forest", picture = { picture(Color(0xFF9BD3AE)) }), Choice(1, "Fire", picture = { picture(Color(0xFFF2B48A)) }))
                SegmentedChoice(choices, 0, {})
                SegmentedToggles(choices.map { Choice(it.value, it.name, iconOnly = true, picture = it.picture) }, setOf(1), {})
                ButtonGroup(choices, 1, {})
                ColourField(Paint.None, {}, "Colour", none = "Not set")
                SuggestionList(listOf(Suggestion("{G}", "Green", picture = SymbolPicture(Color(0xFF9BD3AE))), Suggestion("{wide}", "Either", picture = SymbolPicture(Color(0xFFF2B48A), 2f)), Suggestion("Icon", "", DittoIcons.Add)), 0, {}, width = 260.dp)
            }
        }
    },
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
    "SelectFieldWarns" to Sample(420) {
        val roles = listOf("Cut" to "C", "Mountain fold" to "M", "Valley fold" to "V", "Perforation" to "P")
        val fonts = listOf("Example" to true, "Another example" to false).map { (name, away) -> MenuItem(name, detail = "4 styles", checked = !away).apply { if (away) end = DittoIcons.CloudDownload to "Fetched when chosen" } }
        Ground(308.dp) {
            PropertyRow("Layer 3") { SelectField(roles.map { Option(it.first, it.first) }, null, {}, "Layer 3", Modifier.weight(1f), placeholder = "Not set", warns = true) }
            for (two in roles.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((name, key) in two) SampleButton(name, {}, Modifier.weight(1f), key, on = name == "Valley fold") { Box(Modifier.width(14.dp).height(2.dp).background(Ditto.colors.tertiary)) }
            }
            MenuChoices(fonts, 0)
        }
    },
    "PickerGridGroups" to Sample(330) {
        val picks = List(5) { at -> Pick(at, "Example") { Text("Example", style = Ditto.type.page) } }
        Ground(260.dp) { PickerGrid(listOf(PickGroup("Examples", picks.take(3)), PickGroup("More examples", picks.drop(3))), {}, "Search examples", Modifier.height(290.dp)) }
    },
    "PickerGridPopup" to Sample(330) {
        val picks = List(5) { at -> Pick(at, "Example") { Text("Example", style = Ditto.type.page) } }
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            FloatingContent {
                Box(Modifier.floating(Floating.Menu).width(300.dp).padding(top = 10.dp, bottom = 2.dp)) {
                    PickerGrid(listOf(PickGroup("Examples", picks.take(2)), PickGroup("More examples", picks.drop(2))), {}, "Search examples", columns = 3, height = 400.dp)
                }
            }
            CarriedLabel("Before Example", icon = DittoIcons.Tune)
        }
    },
    "RangeRow" to Sample(1060, 760) {
        CompositionLocalProvider(LocalMaths provides Sums(names = { name, _ -> 100.0.takeIf { name == "seat_diameter" } }), LocalParameters provides Parameters(setOf("seat_diameter")) {}) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { for (wide in listOf(400.dp, 288.dp)) Ground(wide) { RangeRows() } }
        }
    },
    "PropertyRow" to Sample(364) {
        val mm = Measure.Millimetres
        Ground(300.dp) {
            PropertyRow("Radius") { NumberField(2.0, {}, "Radius", Modifier.weight(1f), unit = mm, limits = Limits(0.0, 30.0)) }
            PropertyRow("Profile") { SegmentedChoice(listOf(Choice(0, "Round"), Choice(1, "Chamfer")), 0, {}, fill = true) }
            AxisField("Position", Part(0.0, {}), Part(0.0, {}), Part(12.4, {}), unit = mm)
            PropertyRow("Clearance", changed = "0.1 mm") { NumberField(0.2, {}, "Clearance", Modifier.weight(1f), unit = mm) }
            PropertyRow("Roughness", changed = "0.5", back = "Back to its parent’s") { NumberField(0.7, {}, "Roughness", Modifier.weight(1f)) }
            PropertyRow("Volume") { ReadValue("1 482.6", unit = "cm³") }
            SwitchRow("Cast shadows", true, {})
            SwitchRow("Limit", true, {}) { NumberField(40.0, {}, "Limit", Modifier.weight(1f), unit = mm) }
        }
    },
)

@Composable
private fun RangeRows() {
    @Composable
    fun one(name: String, value: Double, min: Double? = null, max: Double? = null, open: Boolean = false, sum: String? = null) {
        val limits = Limits.of(min, max)
        RangeRow(
            name, open, {},
            { NumberField(min, {}, "min", Modifier.weight(1f), unit = Measure.Millimetres, placeholder = "min") },
            { NumberField(max, {}, "max", Modifier.weight(1f), unit = Measure.Millimetres, placeholder = "max") },
            range = RangeLook.of(limits, value), onRemove = {}, trail = { IconButton(DittoIcons.Lock, "Unlock $name", {}, size = IconSize.Small, tint = Ditto.ink) },
        ) { NumberField(value, {}, name, Modifier.weight(1f), unit = Measure.Millimetres, limits = limits, sum = sum, onSum = {}) }
    }
    one("thickness", 8.0, 2.0, 20.0, open = true)
    one("wall", 20.0, sum = "seat_diameter / 5")
    one("seat_diameter", 100.0, 60.0, 140.0)
    one("threadPitch", 1.5)
    one("cardWidth", 63.0, max = 70.0, open = true)
    one("above", 24.0, 2.0, 20.0)
    one("below", 1.0, 2.0)
    one("cover_plate_inner_wall_thickness", 8.0, 2.0, 20.0)
    PropertyRow("Another row") { NumberField(8.0, {}, "Another row", Modifier.weight(1f), unit = Measure.Millimetres) }
}
