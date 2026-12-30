package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val ACTIONS: Map<String, Sample> = mapOf(
    "Button" to Sample(170) {
        Rows {
            Line {
                Button("Apply", {}, kind = ButtonKind.Main)
                Button("Remesh", {}, kind = ButtonKind.Main)
                Button("Cancel", {})
                Button("Restore all", {}, kind = ButtonKind.Text)
                Button("Reset the keymap", {}, kind = ButtonKind.Danger)
                Button("Install", {}, enabled = false)
            }
            Line {
                Button("Open", {}, kind = ButtonKind.Main, icon = DittoIcons.FolderOpen)
                Button("Clone", {}, icon = DittoIcons.Download)
                Button("Copy link", {}, icon = DittoIcons.Link)
                Button("Delete", {}, kind = ButtonKind.Delete, icon = DittoIcons.Delete)
                Button("Run", {}, kind = ButtonKind.Run, icon = DittoIcons.PlayArrow)
                Button("Export", {}, kind = ButtonKind.Main, icon = DittoIcons.Download, busy = true)
            }
            PageButton("Export", {}, icon = DittoIcons.Download)
            Button("Cut", {}, keys = listOf("C"), picture = { Box(Modifier.width(18.dp).height(2.dp).background(Ditto.colors.error)) })
        }
    },
    "IconButton" to Sample(76) {
        Line {
            IconButton(DittoIcons.Undo, "Undo", {})
            IconButton(DittoIcons.Visibility, "Show", {})
            IconButton(DittoIcons.Tune, "Grid", {}, on = true)
            IconButton(DittoIcons.Redo, "Redo", {}, enabled = false)
            IconButton(DittoIcons.Close, "Close", {}, size = IconSize.Small)
            IconButton(DittoIcons.Edit, "Edit", {}, size = IconSize.Tool, on = true)
        }
    },
    "SplitButton" to Sample(100) {
        Line {
            SplitButton("Export 3 layers", {}, icon = DittoIcons.Download) { emptyList() }
            SplitButton("Export 3 layers", {}, icon = DittoIcons.Download, large = true) { emptyList() }
        }
    },
    "ButtonGroup" to Sample(200) {
        val shapes = listOf(Choice(0, "Round"), Choice(1, "Smooth"), Choice(2, "Chamfer"))
        Rows {
            SegmentedChoice(shapes, 0, {})
            SegmentedChoice(listOf(Choice(0, "X", color = Ditto.colors.axisX), Choice(1, "Y", color = Ditto.colors.axisY), Choice(2, "Z", color = Ditto.colors.axisZ)), 0, {})
            ButtonGroup(shapes, 0, {})
        }
    },
    "ChoiceTones" to Sample(250) {
        val levels = listOf(Choice(0, "Error", DittoIcons.Error, tone = Tone.Failed), Choice(1, "Warning", DittoIcons.Warning, tone = Tone.Warning), Choice(2, "Off", tone = Tone.Quiet))
        Line {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (chosen in 0..2) ButtonGroup(levels, chosen, {}) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (chosen in 0..2) SegmentedChoice(levels, chosen, {}) }
        }
    },
    "ViewSwitch" to Sample(74) { ViewSwitch(listOf(Choice(0, "Live"), Choice(1, "Source"), Choice(2, "Split")), 0, {}) },
    "Chip" to Sample(330) {
        Rows {
            Chips()
            DittoPage { Chips(8) }
            DittoSized(DittoSizes.Standard) { Chips() }
        }
    },
    "Keycap" to Sample(60) {
        Line {
            Keycaps(listOf("Ctrl", "Shift", "P"))
            KeySequence(listOf(listOf("Ctrl", "K"), listOf("Up")))
            Keycaps(listOf("Alt", "4"), refused = true)
        }
    },
    "KeyTiles" to Sample(100) {
        Line {
            KeyCross("W", "A", "S", "D")
            KeyCross("W", "A", "", "", waits = 2)
            KeyTile("Space")
            BackButton("Example environment", {})
            StateDot("Playing", Tone.Good, small = true)
        }
    },
    "SearchMenu" to Sample(290) {
        SearchMenu("Find a node", {}, 300.dp) {
            listOf(
                MenuHeading("Sources", "Where sound starts"), MenuItem("Noise", DittoIcons.Function, matched = listOf(0..1)), MenuItem("Oscillator", DittoIcons.Mouse, "in"),
                MenuHeading("Shapes", "What changes it"), MenuItem("Filter", DittoIcons.Gamepad, detail = "low pass"), MenuItem("Envelope", DittoIcons.SwapVert),
            )
        }
    },
    "ViewFigures" to Sample(90) { ViewFigures(Modifier, listOf(ViewFigure("60 fps"), ViewFigure("5.87 ms", "of 10"), ViewFigure("Grass 1.44 ms", "of 1.2", over = true))) },
    "Badge" to Sample(60) {
        Line {
            Badge("In progress", tone = Tone.Chosen)
            Badge("On track", tone = Tone.Good, icon = DittoIcons.Check)
            Badge("At risk", tone = Tone.Warning, icon = DittoIcons.Warning)
            Badge("Failed", tone = Tone.Failed, icon = DittoIcons.Error)
            Badge("Linked", tone = Tone.Outside, icon = DittoIcons.Link)
            Badge("Inbox")
            CountBadge(3)
            StateDot("Connected", Tone.Good)
        }
    },
    "LoadingMark" to Sample(90) {
        Line(24) {
            LoadingMark(size = 16.dp, atOnce = true)
            LoadingMark(atOnce = true)
            LoadingMark(size = 48.dp, atOnce = true)
        }
    },
    "Switch" to Sample(74) {
        Line(28) {
            Switch(true, {}, "Tangent edges")
            Switch(false, {}, "Keep edges")
            Switch(null, {}, "Mixed")
            Switch(true, {}, "Ticked", tick = true)
            Switch(true, {}, "Off", enabled = false)
        }
    },
    "Checkbox" to Sample(74) {
        Line {
            CheckRow("3 of 5", null, {})
            CheckRow("Outline", true, {})
            CheckRow("Bore", false, {})
            CheckRow("Cut", true, {}, dot = Ditto.colors.error)
        }
    },
    "ModeSelector" to Sample(130) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeSelector(listOf("Edit", "Sculpt", "Paint", "UV", "Rig", "Nodes").map { Mode(it, it) }, "Edit", {})
            ModeSelector(listOf(Mode("Schematic", "Schematic"), Mode("Board", "Board, Rev B") { emptyList() }), "Board", {})
        }
    },
    "FloatingMenus" to Sample(170) {
        val menus = listOf("Add" to DittoIcons.Add, "Names" to DittoIcons.Edit, "Arrange" to DittoIcons.Tune, "Check" to DittoIcons.Search).map { (name, icon) -> FloatingMenu(name, icon) { emptyList() } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf(500.dp, 160.dp, 110.dp).forEach { wide -> Box(Modifier.width(wide)) { FloatingMenus(menus) } } }
    },
    "Tooltip" to Sample(200) {
        Rows {
            TooltipBody("Undo", listOf("Ctrl", "Z"))
            RichTooltipBody("Fillet", "Rounds the picked edges.", listOf("F"), 260.dp, null)
        }
    },
    "KeysWhole" to Sample(190, 420) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TooltipBody("Reload all pictures from their files (Ctrl+R)", emptyList())
            TooltipBody("Play the environment  (Space)", emptyList())
            TooltipBody("Push tracks aside", listOf("Ctrl+Shift+P"))
            TooltipBody("Mirror horizontal (U)", emptyList())
        }
    },
    "KeysInWords" to Sample(330, 420) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PropertyRow("Format on save", about = "Each save lays the file out with its formatter, as Reformat Code (Ctrl+Alt+L) does. With Alt or Shift it keeps its column actions either way.") { Switch(true, {}, "Format on save") }
            KeyedText("Tab goes to the next, Shift+Tab back; Enter past the last or Esc keeps them, and Ctrl+Up goes up", keys = listOf("Tab"), color = Ditto.colors.onSurface)
            TooltipBody("Never formatted (Format on save is for Ctrl+S), and Undo still undoes what was saved, wherever the caret is", emptyList())
            KeyedText("One line that is cut before its Ctrl+Shift+S comes at the end of it all, as here", style = Ditto.type.small, lines = 1)
        }
    },
    "KeysInParts" to Sample(420, 620) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusLine(listOf(Fact("Saved Shift.moonshine", state = Tone.Good), Fact("Drag an arrow to move it; Ctrl turns snapping off", keys = listOf("Ctrl"))), listOf(Fact("60 fps")))
            StatusLine(listOf(Fact("Drag an arrow to move it; Ctrl turns snapping off", keys = listOf("Ctrl"))), emptyList(), onView = true)
            TooltipBody("Save every file", listOf("Ctrl+K", "Ctrl+S"))
            TooltipBody("Turns snap while Ctrl is held: click to snap always", emptyList())
            TooltipBody("Paints the first picked face's look onto the face (Alt)", emptyList())
            TooltipBody("Toggles the grid  (Q)", emptyList())
            SuggestionList(listOf(Suggestion("onSurface", "Color"), Suggestion("onPrimary", "Color")), 0, {}, width = 380.dp, code = true, foot = "↑↓ to choose, Enter or Tab to complete, Esc to close", footKeys = listOf("↑↓", "Enter", "Tab", "Esc"))
            EmptyState("Nothing here yet. Press Ctrl+N to begin.")
        }
    },
    "MenuKeys" to Sample(300, 280) {
        MenuBody(
            listOf(
                MenuItem("Finish this track", DittoIcons.Edit, keys = "F"), MenuItem("Width", DittoIcons.Tune, submenu = { emptyList() }), MenuLine,
                MenuItem("Push tracks aside", DittoIcons.Tune, keys = "P", checked = true), MenuLine,
                MenuItem("Bus", DittoIcons.Edit, keys = "Shift+W"), MenuItem("Save all", keys = "Ctrl+K Ctrl+S"), MenuItem("Bitter", keys = "18 styles"),
            ),
            {},
        )
    },
    "MenuChecked" to Sample(250) {
        MenuBody(
            listOf(
                MenuItem("Bug", DittoIcons.Edit, checked = true, detail = "12", iconColor = Ditto.colors.error), MenuItem("Task", DittoIcons.Tune, detail = "3"), MenuLine,
                MenuItem("Enabled", keys = "Ctrl+Alt+M", checked = true), MenuItem("Copy", keys = "Ctrl+C"), MenuItem("Off", checked = true, enabled = false),
                MenuItem("More", checked = true, submenu = { emptyList() }),
            ),
            {},
        )
    },
    "MenuSetting" to Sample(270) {
        MenuBody(
            listOf(
                MenuItem("Proportional edit", checked = true), MenuItem("Connected only"), MenuLine,
                MenuSetting("Radius") { NumberField(25.0, {}, "Radius", unit = Measure.Centimetres, limits = Limits(0.0, 100.0)) },
                MenuSetting("Falloff") { SelectField(listOf(Option("Smooth", "Smooth", DittoIcons.Edit)), "Smooth", {}, "Falloff") },
                MenuSetting("Time of day") { NumberField(8.5, {}, "Time of day", unit = Measure("h", Kind.Time, 3600.0), say = { "08:30" }, typed = "8:30") },
                MenuItem("More", submenu = { emptyList() }),
            ),
            {}, least = 250.dp,
        )
    },
    "MenuPart" to Sample(280) {
        MenuBody(
            listOf(
                MenuPart {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Season" to 3.0, "Snowfall" to 0.5, "Sunshine" to null).forEach { (name, value) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CheckRow(name, value != null, {}, Modifier.width(104.dp))
                                if (value == null) Text("as the environment has it", style = Ditto.type.small, color = Ditto.colors.onSurfaceVariant) else NumberField(value, {}, name, Modifier.weight(1f))
                            }
                        }
                        Button("Clear", {}, Modifier.align(Alignment.End))
                    }
                },
            ),
            {}, least = 300.dp,
        )
    },
    "ViewTools" to Sample(170) {
        val tools = ViewBarGroup({ emptyList() }) {
            IconButton(DittoIcons.Edit, "Move", {}, on = true)
            IconButton(DittoIcons.Search, "Turn", {})
        }
        val snaps = ViewBarGroup({ emptyList() }) {
            SnapField(DittoIcons.Link, DittoIcons.Edit, "0.5 m", true, {}, "Step", "Snap") { emptyList() }
            SnapField(DittoIcons.Link, DittoIcons.Search, "15°", false, {}, "Step", "Snap") { emptyList() }
        }
        val menus = ViewBarGroup({ emptyList() }) {
            MenuButton("Brushes", DittoIcons.Edit) { emptyList() }
            MenuButton("Previewing winter", DittoIcons.Visibility, on = true) { emptyList() }
        }
        Column {
            ViewBar(listOf(tools, snaps, menus), Modifier.background(Ditto.colors.surfaceContainer)) { CountButton(DittoIcons.Info, 2, "2 playing", entries = { emptyList() }) }
            Row(Modifier.background(Color(0xFF8877AA)).padding(16.dp)) { ViewFigures(listOf("60 fps", "16.60 ms, 16.4 to 16.9", "CPU 2.40 ms · GPU 5.90 ms")) }
        }
    },
    "ToolPanes" to Sample(520) {
        Row(Modifier.padding(8.dp), Arrangement.spacedBy(12.dp)) {
            val tools = listOf("Select" to DittoIcons.CropSquare, "Block" to DittoIcons.ViewInAr, "Edit" to DittoIcons.Edit, "Clip" to DittoIcons.ContentCut).map { (name, icon) -> Tool(name, icon, on = name == "Block") {} }
            ToolStrip(listOf(tools.take(1), tools.drop(1)))
            Panel("Block", Modifier.width(256.dp)) {
                ChoiceTiles(listOf("Box", "Wedge", "Cylinder", "Arch", "Sphere", "Spike", "Torus", "Stairs").map { Choice(it, it, DittoIcons.ViewInAr) }, "Box", {})
                ActionRow("Remove corners", DittoIcons.Delete, {})
                ActionRow("Carve", DittoIcons.ContentCut, {}) { Text("2", style = Ditto.type.small, color = Ditto.colors.onSurfaceVariant) }
                ActionRow("To the world", DittoIcons.LinkOff, {}, enabled = false)
                AxisActions("Turn 90°", DittoIcons.Undo, {})
                AxisActions("Align min", DittoIcons.AlignHorizontalLeft, {})
            }
            Column(Modifier.width(280.dp), Arrangement.spacedBy(8.dp)) {
                ItemList(
                    listOf(ListItem(0, "Meadow grass", "4 812", DittoIcons.Image), ListItem(1, "Poppies", "236", DittoIcons.Image, tip = "Poppies.foliage"), ListItem(2, "Ferns", "No model", DittoIcons.Image, pickable = false)),
                    0, {},
                )
                Row {
                    listOf(DittoIcons.AlignHorizontalLeft, DittoIcons.AlignHorizontalCenter, DittoIcons.AlignHorizontalRight, DittoIcons.AlignVerticalTop, DittoIcons.AlignVerticalBottom, DittoIcons.FitScreen).forEach { IconButton(it, "Align", {}) }
                }
            }
        }
    },
    "ViewBar" to Sample(130) {
        val tools = ViewBarGroup({ emptyList() }) {
            IconButton(DittoIcons.Edit, "Move", {}, on = true)
            IconButton(DittoIcons.Search, "Turn", {})
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(420.dp, 170.dp).forEach { wide ->
                ViewBar(listOf(tools, tools, tools), Modifier.width(wide).background(Ditto.colors.surfaceContainer)) { IconButton(DittoIcons.Info, "Help", {}) }
            }
        }
    },
    "Menu" to Sample(330) {
        MenuBody(
            listOf(
                MenuItem("Edit", DittoIcons.Edit, "Enter"),
                MenuItem("Rename", DittoIcons.Edit, "F2"),
                MenuItem("Suppress", DittoIcons.VisibilityOff),
                MenuItem("Copy", DittoIcons.ContentCopy, "Ctrl+C"),
                MenuLine,
                MenuItem("Move to", DittoIcons.FolderOpen, submenu = { emptyList() }),
                MenuItem("Paste", DittoIcons.ContentCopy, "Ctrl+V", enabled = false),
                MenuLine,
                MenuItem("Delete", DittoIcons.Delete, "Del", deletes = true),
            ),
            {}, least = 240.dp, lit = 0,
        )
    },
    "MenuChoices" to Sample(210) {
        Line {
            MenuChoices(listOf(MenuHeading("Multiple occurrences found"), MenuItem("Replace this occurrence only"), MenuItem("Replace all 3 occurrences")), 1)
            MenuChoices(listOf(MenuHeading("Problems found"), MenuNote("Following declarations are used outside of selected code fragment: draft"), MenuItem("Extract anyway"), MenuItem("Cancel")), 1, Modifier.width(320.dp))
        }
    },
    "SuggestionList" to Sample(460) {
        fun offer(name: String, detail: String = "Color") = Suggestion(name, detail, iconColor = Color(0xFFE8C46A), mark = "p")
        val offers = listOf(offer("onSurface"), offer("onSurfaceVariant"), offer("onPrimary"), offer("onPrimaryContainer"), offer("onError", "a detail far longer than the room that is left beside its name"))
        SuggestionList(offers + List(20) { offer("onMore$it") }, 1, {}, width = 460.dp, most = 12, typed = "on", code = true, foot = "2 of 25")
    },
)

@Composable
private fun Chips(gap: Int = 12) = Rows {
    Line(gap) {
        Chip("Mine", true, {})
        Chip("Changed", false, {})
        Chip("Clashes", false, {}, icon = DittoIcons.Warning)
        Chip("Any label", false, {}, opensMenu = true)
        Chip("panels", true, {}, onRemove = {})
    }
    Line(gap) {
        Chip("Base color", true, {}, Ditto.colors.primary)
        Chip("Emissive", true, {}, Ditto.colors.axisX)
        Chip("Roughness", false, {}, Ditto.colors.tertiary)
        Chip("Wetness", true, {}, Ditto.colors.axisZ, onRemove = {}, onDot = {})
    }
}
