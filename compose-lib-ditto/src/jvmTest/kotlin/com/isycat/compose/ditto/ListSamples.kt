package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val LISTS: Map<String, Sample> = mapOf(
    "ScrollHints" to Sample(290) {
        Line(16) {
            for ((name, count) in listOf("Ends soon" to 12, "Long" to 60)) Panel(name, Modifier.width(260.dp).height(250.dp)) {
                val items = List(count) { TreeItem(it, "Part ${it + 1}", 0, icon = DittoIcons.CropSquare, hidden = it == 1) }
                Tree(items, setOf(2), {})
            }
        }
    },
    "TreeLocks" to Sample(190) {
        Popover(Modifier.width(280.dp)) {
            Tree(
                listOf(
                    TreeItem("a", "Lantern", icon = DittoIcons.FolderOpen, open = true, hidden = false, onRemove = {}, locked = false),
                    TreeItem("b", "Frame", 1, DittoIcons.ViewInAr, hidden = false, onRemove = {}, locked = true),
                    TreeItem("c", "Glass", 1, DittoIcons.ViewInAr, hidden = true, onRemove = {}, locked = false),
                ),
                setOf("b"), {},
            )
        }
    },
    "TreeFound" to Sample(190) {
        Popover(Modifier.width(280.dp)) {
            fun found(key: Int, name: String, inactive: Boolean = false) = TreeItem(key, name, 1, DittoIcons.ViewInAr, hidden = false, hits = matched(name, "la").orEmpty(), inactive = inactive)
            Tree(listOf(TreeItem(0, "Courtyard", icon = DittoIcons.FolderOpen, open = true, hidden = false), found(1, "Lantern"), found(2, "Lamp post", inactive = true), found(3, "Plaza")), setOf(3), {})
        }
    },
    "TreeNotes" to Sample(250) {
        Popover(Modifier.width(300.dp)) {
            Tree(
                listOf(
                    TreeItem("a", "Gearbox assembly", icon = DittoIcons.JoinInner, detail = "assembly", open = true, hidden = false, onEdit = {}),
                    TreeItem("b", "Bearing block", 1, DittoIcons.ViewInAr, detail = "part", hidden = false, marks = listOf(DittoIcons.Link), onEdit = {}),
                    TreeItem("c", "Edge A", 1, DittoIcons.CropSquare, detail = "2 mm", marks = listOf(DittoIcons.Link), note = "Linked to Element fillet"),
                    TreeItem("d", "Rib", 1, DittoIcons.CropSquare, detail = "extrude", hidden = false, suppressed = true, note = "Suppressed"),
                ),
                setOf("c"), {},
            )
        }
    },
    "TreeFlat" to Sample(230) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (open in listOf(null, false)) Popover(Modifier.width(280.dp)) {
                Tree(
                    listOf(
                        TreeItem("a", "Example one", icon = DittoIcons.ViewInAr, detail = "example", hidden = false),
                        TreeItem("b", "Example two", icon = DittoIcons.CropSquare, detail = "example", hidden = false, open = open),
                        TreeItem("c", "Example three", icon = DittoIcons.CropSquare, detail = "example", hidden = false, note = "A second line"),
                        TreeItem("d", "Example four", color = Color(0xFFE5534B), hidden = false),
                    ),
                    setOf("b"), {},
                )
            }
        }
    },
    "TreeSigns" to Sample(230) {
        Popover(Modifier.width(300.dp)) {
            val list = rememberLazyListState()
            val items = listOf(
                TreeItem("a", "Example part", icon = DittoIcons.ViewInAr, detail = "part", hidden = false, signs = listOf(TreeMark(DittoIcons.Link, "Linked to Example"), TreeMark(DittoIcons.Lock, "Locked"), TreeMark(DittoIcons.OpenInNew, "Open its document") {}), onEdit = {}),
                TreeItem("b", "Example element", icon = DittoIcons.JoinInner, detail = "element", open = true, hidden = false, holds = true),
                TreeItem("c", "Built on it", 1, DittoIcons.CropSquare, detail = "extrude", hidden = false, bar = Ditto.colors.primary),
                TreeItem("d", "Chosen", 1, DittoIcons.CropSquare, detail = "extrude", hidden = false),
                TreeItem("e", "Builds on it", 1, DittoIcons.CropSquare, detail = "extrude", hidden = false, bar = Ditto.colors.tertiary),
            ).associateBy { it.key }
            Tree(TreeRows(items.keys.toList()) { items.getValue(it) }, setOf("d"), {}, list)
        }
    },
    "TreeRow" to Sample(270) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val colors = Ditto.colors
            Popover(Modifier.width(280.dp)) {
                Tree(
                    listOf(
                        TreeItem("a", "Bearing block", icon = DittoIcons.JoinInner, detail = "part", open = true, hidden = false, troubled = true),
                        TreeItem("b", "Base plate", 1, DittoIcons.AddCircle, colors.success, "extrude", hidden = false),
                        TreeItem("c", "Bore", 1, DittoIcons.DoNotDisturbOn, colors.error, "extrude", hidden = false),
                        TreeItem("d", "Rim", 1, DittoIcons.JoinInner, colors.error, "revolve", hidden = false, marks = listOf(DittoIcons.Link, DittoIcons.Lock)),
                        TreeItem("e", "Element fillet", 1, DittoIcons.CropSquare, detail = "fillet", hidden = false, suppressed = true),
                        TreeItem("f", "Seat plane with a name that is far too long", 1, DittoIcons.CropSquare, colors.warning, "plane", hidden = true),
                    ),
                    setOf("c", "d"), {},
                )
            }
            Popover(Modifier.width(230.dp)) { Tree(listOf("crate.gltf", "wood_c.png", "stone.material").map { TreeItem(it, it, icon = DittoIcons.Description, wrong = if (it[0] == 'w') "This file is gone." else "") }, emptySet(), {}) }
        }
    },
    "NestedList" to Sample(290) {
        Popover(Modifier.width(280.dp)) {
            fun part(at: Int, name: String, level: Int, open: Boolean? = null) = NestedItem(at, name, level, DittoIcons.ViewInAr, open) { IconButton(if (open == null) DittoIcons.Close else DittoIcons.Visibility, "x", {}, size = IconSize.Small) }
            NestedList(
                listOf(
                    part(0, "Example part", 0, true), part(1, "Example item", 1), part(2, "Example part", 1, true), part(3, "Example item", 2), part(4, "Example part", 2), part(5, "Example part", 1, true),
                    part(6, "Example item", 2),
                ),
                0, {},
            )
        }
    },
    "ItemList" to Sample(270) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel("Modifiers", Modifier.width(288.dp), actions = { IconButton(DittoIcons.Add, "Add", {}) }) {
                ItemList(listOf(ListItem(0, "Mirror", on = true), ListItem(1, "Bevel", on = true), ListItem(2, "Subdivision surface", on = false)), 1, {}, onRemove = {}, onMove = { _, _ -> })
            }
            Panel("Parameters", Modifier.width(300.dp), actions = { IconButton(DittoIcons.Add, "Add", {}) }) {
                ItemList(
                    listOf(
                        ListItem("seat", "seat_diameter", field = { NumberField(100.0, {}, "seat_diameter", Modifier.weight(1f), unit = Measure.Millimetres, limits = Limits(60.0, 140.0)) }, settings = { RangeField(60.0, 140.0, {}, {}) }),
                        ListItem("wall", "wall", value = "20 mm", hidden = false),
                    ), "seat", {}, onRemove = {},
                )
            }
        }
    },
    "ItemListColumns" to Sample(230) {
        Rows {
            ItemList(List(7) { ListItem(it, "Example item ${it + 1}", if (it % 2 == 0) "12 mm" else "", DittoIcons.Tune) }, 1, {}, Modifier.width(640.dp))
            ItemList(List(3) { ListItem(it, "Example rule ${it + 1}", on = it != 1, about = "What it holds") }, null, {}, Modifier.width(660.dp))
        }
    },
    "ItemListKinds" to Sample(420) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Panel("Clips", Modifier.width(300.dp)) {
                ItemList(
                    listOf(
                        ListItem("walk", "Example clip", "a long quiet summary that gives way", DittoIcons.PlayArrow, settings = {}),
                        ListItem("run", "Example clip two", icon = DittoIcons.PlayArrow, settings = { PropertyRow("Speed") { NumberField(1.0, {}, "Speed") } }, open = true),
                        ListItem("jump", "Jump", keys = listOf("Ctrl", "Space"), open = true, settings = { PropertyRow("Held") { Switch(true, {}, "Held") } }),
                    ), "walk", {}, onRemove = {}, onOpen = { _, _ -> }, naming = "run",
                )
            }
            Panel("Composition", Modifier.width(320.dp)) {
                ItemList(
                    listOf(
                        ListItem("a", "hearth", icon = DittoIcons.ViewInAr, color = Color(0xFF7FC97A), look = NameLook.Strong, open = true), ListItem("b", "flame_01", "own", level = 1, mono = true),
                        ListItem("c", "smoke_02", "from the base", level = 1, mono = true, look = NameLook.Inherited), ListItem("d", "ember_03", "removed", level = 1, mono = true, look = NameLook.Removed, trail = { IconButton(DittoIcons.Undo, "Restore", {}, size = IconSize.Small) }),
                    ), chosen = setOf("b", "c"), onChoose = {}, onOpen = { _, _ -> },
                )
            }
        }
    },
    "NestedListKinds" to Sample(150) {
        Popover(Modifier.width(280.dp)) {
            NestedList(
                listOf(
                    NestedItem(0, "Example part", 0, DittoIcons.ViewInAr, true, Color(0xFF7FC97A)), NestedItem(1, "Switched off", 1, DittoIcons.ViewInAr, faded = true),
                    NestedItem(2, "In trouble", 1, DittoIcons.ViewInAr, wrong = "Example reason"),
                ), 0, {}, lit = setOf(2), naming = 1,
            )
        }
    },
    "ReorderList" to Sample(180) {
        Popover(Modifier.width(300.dp)) {
            ReorderList(listOf("Whiskers", "Fur shadows", "Cheeks", "Base orange"), { _, _ -> }) { name ->
                Row(Modifier.fillMaxWidth().height(Ditto.sizes.row).padding(horizontal = 24.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Icon(DittoIcons.Edit, null, size = 16.dp)
                    Text(name, Modifier.weight(1f))
                    Text("100%", style = Ditto.type.caption)
                }
            }
        }
    },
    "Table" to Sample(190) {
        Panel("deck.xlsx", Modifier.width(420.dp), scrolls = false, actions = { Text("24 rows", style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant) }) {
            Table(
                listOf(Triple("Ember", "Fire", 4), Triple("Grove", "Forest", 5), Triple("Tide", "Water", 3)),
                listOf(TableColumn("name", "name", { it.first }), TableColumn("element", "element", { it.second }), TableColumn("cost", "cost", { it.third.toString() }, 80.dp, numeric = true)),
                { it.first }, chosen = setOf("Grove"), state = remember { TableState("sort|name|false") }, numbers = true,
            )
        }
    },
    "TabularList" to Sample(420) {
        val columns = listOf(TableColumn<List<String>>("part", "Part", { it[0] }, 70.dp), TableColumn("value", "Value", { it[1] }, 80.dp), TableColumn("footprint", "Footprint", { it[2] }, 86.dp), TableColumn("maker", "Maker", { it[3] }, 76.dp))
        val parts = listOf("C2", "C4", "C8", "C12", "C13").map { listOf(it, "100 nF", "0402", "Murata") }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            TabularList(parts, columns, { it[0] }, setOf("C8", "C12"), {}, Modifier.width(330.dp), remember { TabularState("part") })
            GroupedTabularList(
                listOf(TabularGroup("Capacitors", parts), TabularGroup("Resistors", listOf(listOf("R1", "10 k", "0402", "Yageo"), listOf("R2", "22 k", "0402", "Yageo"))), TabularGroup("Connectors", listOf(listOf("J1", "USB-C", "", "GCT")))),
                columns, { it[0] }, setOf("R1"), {}, Modifier.width(330.dp), remember { TabularState(folded = setOf("Connectors")) },
            )
        }
    },
    "Card" to Sample(180) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Card(Modifier.width(220.dp), "Firmware") {
                Text("0.5.0 is ready.", style = Ditto.type.page, color = Ditto.colors.onSurfaceVariant)
                Button("Install", {}, kind = ButtonKind.Main)
            }
            Card(Modifier.width(240.dp), onClick = {}, chosen = true) {
                Card(Modifier.fillMaxWidth(), "Panels fold to their header", CardKind.Item) { Text("CAD-142", style = Ditto.type.key) }
                Card(Modifier.fillMaxWidth(), "STEP export drops part names", CardKind.Item) {}
            }
        }
    },
    "Scrollbar" to Sample(260) {
        Panel("Find in project", Modifier.width(250.dp).height(210.dp), scrolls = false) {
            val list = rememberLazyListState()
            Row {
                Tree((1..90).map { TreeItem(it, "Result $it", icon = DittoIcons.Description) }, emptySet(), {}, Modifier.weight(1f).padding(start = 12.dp), lazy = list)
                Scrollbar(scrolled(list), Modifier.fillMaxHeight(), marks = listOf(ScrollMark(0.5f, Ditto.colors.primary), ScrollMark(0.7f, Ditto.colors.error)), always = true)
            }
        }
    },
)
