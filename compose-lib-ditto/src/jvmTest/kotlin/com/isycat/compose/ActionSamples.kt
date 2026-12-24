package com.isycat.compose

import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonGroup
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.Chip
import com.isycat.compose.actions.Choice
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.actions.KeySequence
import com.isycat.compose.actions.Keycaps
import com.isycat.compose.actions.PageButton
import com.isycat.compose.actions.SegmentedChoice
import com.isycat.compose.actions.SplitButton
import com.isycat.compose.actions.ViewSwitch
import com.isycat.compose.feedback.Badge
import com.isycat.compose.feedback.CountBadge
import com.isycat.compose.feedback.LoadingMark
import com.isycat.compose.feedback.StateDot
import com.isycat.compose.feedback.Tone
import com.isycat.compose.fields.CheckRow
import com.isycat.compose.fields.Switch
import com.isycat.compose.popups.MenuBody
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.popups.MenuLine
import com.isycat.compose.popups.RichTooltipBody
import com.isycat.compose.popups.TooltipBody
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Text
import com.isycat.compose.window.Mode
import com.isycat.compose.window.ModeSelector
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
    "ViewSwitch" to Sample(74) { ViewSwitch(listOf(Choice(0, "Live"), Choice(1, "Source"), Choice(2, "Split")), 0, {}) },
    "Chip" to Sample(68) {
        Line {
            Chip("Mine", true, {})
            Chip("Changed", false, {})
            Chip("Clashes", false, {}, icon = DittoIcons.Warning)
            Chip("Any label", false, {}, opensMenu = true)
            Chip("panels", true, {}, onRemove = {})
        }
    },
    "Keycap" to Sample(60) {
        Line {
            Keycaps(listOf("Ctrl", "Shift", "P"))
            KeySequence(listOf(listOf("Ctrl", "K"), listOf("Up")))
            Keycaps(listOf("Alt", "4"), refused = true)
        }
    },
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
        }
    },
    "ModeSelector" to Sample(80) { ModeSelector(listOf("Edit", "Sculpt", "Paint", "UV", "Rig", "Nodes").map { Mode(it, it) }, "Edit", {}) },
    "Tooltip" to Sample(200) {
        Rows {
            TooltipBody("Undo", listOf("Ctrl", "Z"))
            RichTooltipBody("Fillet", "Rounds the picked edges.", listOf("F"), 260.dp, null)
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
)
