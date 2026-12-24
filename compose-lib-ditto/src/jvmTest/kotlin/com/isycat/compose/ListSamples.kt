package com.isycat.compose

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
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.fields.Limits
import com.isycat.compose.fields.Measure
import com.isycat.compose.fields.NumberField
import com.isycat.compose.fields.RangeField
import com.isycat.compose.lists.Card
import com.isycat.compose.lists.CardKind
import com.isycat.compose.lists.ItemList
import com.isycat.compose.lists.ListItem
import com.isycat.compose.lists.NestedItem
import com.isycat.compose.lists.NestedList
import com.isycat.compose.lists.ReorderList
import com.isycat.compose.lists.ScrollMark
import com.isycat.compose.lists.Scrollbar
import com.isycat.compose.lists.Table
import com.isycat.compose.lists.TableColumn
import com.isycat.compose.lists.TableState
import com.isycat.compose.lists.Tree
import com.isycat.compose.lists.TreeItem
import com.isycat.compose.lists.scrolled
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.window.Panel
import com.isycat.compose.window.Popover

internal val LISTS: Map<String, Sample> = mapOf(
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
                { it.first }, chosen = setOf("Grove"), state = remember { TableState("sort|name|false") },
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
