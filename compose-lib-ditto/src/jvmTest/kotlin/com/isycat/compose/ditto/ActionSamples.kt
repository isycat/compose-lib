package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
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
    "Chip" to Sample(130) {
        Rows {
            Line {
                Chip("Mine", true, {})
                Chip("Changed", false, {})
                Chip("Clashes", false, {}, icon = DittoIcons.Warning)
                Chip("Any label", false, {}, opensMenu = true)
                Chip("panels", true, {}, onRemove = {})
                Chip("Mic muted", true, {}, icon = MIC_OFF, tone = Tone.Failed)
            }
            Line {
                Chip("Base color", true, {}, Ditto.colors.primary)
                Chip("Emissive", true, {}, Ditto.colors.axisX)
                Chip("Roughness", false, {}, Ditto.colors.tertiary)
                Chip("Wetness", true, {}, Ditto.colors.axisZ, onRemove = {}, onDot = {})
            }
        }
    },
    "PressPad" to Sample(320) {
        @Composable fun tried(pad: String, limit: Int, marks: List<Int>, said: String) = Column(Modifier.width(408.dp), Arrangement.spacedBy(8.dp)) {
            PressPad(pad, {}, {})
            TimeRuler(limit, 1200, "How long it was held", marks = marks)
            Text(said, style = Ditto.type.small, color = Ditto.colors.tertiary)
        }
        Rows(24) {
            tried("Press and hold the pad", 200, listOf(120), "Tap · 120 ms")
            tried("Tap here once or twice", 300, listOf(0, 220), "Double tap")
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
    "MenuSetting" to Sample(220) {
        MenuBody(
            listOf(
                MenuItem("Proportional edit", checked = true), MenuItem("Connected only"), MenuLine,
                MenuSetting("Radius") { NumberField(25.0, {}, "Radius", unit = Measure.Centimetres, limits = Limits(0.0, 100.0)) },
                MenuSetting("Falloff") { SelectField(listOf(Option("Smooth", "Smooth")), "Smooth", {}, "Falloff") },
            ),
            {}, least = 250.dp,
        )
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

/** A program's own icon. */
private val MIC_OFF = DittoIcons.symbol("M658-381q-10-8-11-20t7-22q10.89-16.84 17.89-35.97T682-498q2-13 10.68-22 8.67-9 21.5-9 12.82 0 21.32 9.07 8.5 9.08 6.5 21.93-4 30.21-14 59.1-10 28.9-28 53.9-8 10-19.94 11-11.93 1-22.06-7ZM461-586Zm2.94-294q42.06 0 71.56 29.46T565-779v226q0 15-9.32 22.5t-20.5 7.5q-11.18 0-20.68-7.94T505-554v-225q0-17.42-12-29.21T464-820q-17 0-29 11.79T423-779v83q0 15-9.32 22.5t-20.5 7.5q-11.18 0-20.68-7.68-9.5-7.69-9.5-22.32v-83q0-42.08 29.44-71.54Q421.88-880 463.94-880ZM434-150v-106q-96-11-166.5-77.5T186-498q-2-12.85 6.59-21.93 8.6-9.07 21.5-9.07 12.91 0 21.35 8.91 8.45 8.92 10.56 22.09 12 81 75 132.5T464.15-314q37.85 0 72.96-12.34Q572.22-338.67 601-361l43 43q-31 26-69.01 41.57Q536.97-260.86 494-256v106q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63-8.5-8.62-8.5-21.37Zm378 76L55-831q-8-8-8-19t8-19q8-8 19-8t19 8l757 757q8 8 8 19t-8 19q-8 8-19 8t-19-8Z")
