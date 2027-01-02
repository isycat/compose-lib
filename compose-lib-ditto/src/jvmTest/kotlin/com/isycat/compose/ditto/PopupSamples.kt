package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

internal val POPUPS: Map<String, Sample> = mapOf(
    "Dialog" to Sample(260) {
        DialogLayer(Modifier.fillMaxSize(), {
            Dialog("Save changes to Example document?", "Save", {}, {}, about = "Your changes are lost if you don’t save them.", aside = { Button("Don’t save", {}, kind = ButtonKind.Text) })
        }) { Panel("Behind", Modifier.width(360.dp)) { EmptyState("Behind", about = "Shows through, blurred.", action = "Behind") } }
    },
    "DialogDeletes" to Sample(240) {
        DialogLayer(Modifier.fillMaxSize(), { Dialog("Delete Example file?", "Delete", {}, {}, about = "It goes to the recycle bin.", deletes = true) }) {}
    },
    "DialogRow" to Sample(420, 560) {
        DialogLayer(Modifier.fillMaxSize(), {
            Dialog("Add channel", "Add channel", {}, {}) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Opacity", "Subsurface", "Coat", "Sheen").forEach { Chip(it, it == "Subsurface", {}) } }
                DialogRow("Name") { Field("Subsurface", {}, "Name", Modifier.weight(1f)) }
                DialogRow("Format") { SelectField(listOf(Option(0, "L8 (8-bit Gray)")), 0, {}, "Format", Modifier.weight(1f)) }
                PropertyRows {
                    PropertyRow("Default") { NumberField(0.0, {}, "Default", Modifier.weight(1f), Measure.Percent) }
                    PropertyRow("Method") { ButtonGroup(listOf(Choice(0, "Low"), Choice(1, "High")), 0, {}, fill = true) }
                }
            }
        }) {}
    },
    "ListDialog" to Sample(420, 800) {
        DialogLayer(Modifier.fillMaxSize(), {
            ListDialogFrame(
                "Export", {}, Modifier.width(750.dp).height(371.dp), DialogKindsWidth, answers = { AnswerRow("Export", {}, onCancel = {}) },
                list = {
                    DialogKinds(
                        listOf(
                            DialogKind(0, "Linux", DittoIcons.Terminal, "This computer"), DialogKind(1, "Windows", DittoIcons.DesktopWindows, "From any computer"),
                            DialogKind(2, "macOS", DittoIcons.LaptopMac, "From any computer"), DialogKind(3, "Android", DittoIcons.Android, "Phones and tablets"),
                        ), 3, {},
                    )
                },
            ) {
                PropertyRows(Modifier.padding(20.dp), remember { LabelColumn(128.dp) }) {
                    PropertyRow("Build for") { SelectField(listOf(Option(0, "Export target: phone")), 0, {}, "Build for", Modifier.weight(1f)) }
                    PropertyRow("Key alias") { Field("meadow", {}, "Key alias", Modifier.weight(1f)) }
                    PropertyRow("Into") { PathField("~/games/Meadow-build", {}, {}, "Into", Modifier.weight(1f)) }
                }
            }
        }) {}
    },
    "Licences" to Sample(700, 1060) {
        val text = "Example licence, line one of the example text\n\n" + (1..60).joinToString("\n") { "$it. Example example example example example example example example" }
        DialogLayer(Modifier.fillMaxSize(), { Licences(listOf("Example one", "Example two", "Example three, whose name is longer than its row", "Example four").map { Licence(it, text) }, {}) }) {}
    },
    "QuickSearch" to Sample(400) {
        val items = listOf(
            SearchItem("Element fillet", icon = DittoIcons.JoinInner, keys = "F") {}, SearchItem("Extrude", "Command", icon = DittoIcons.ViewInAr, keys = "E", detail = "Create") {}, SearchItem("Export", "Command", icon = DittoIcons.UploadFile, keys = "Ctrl+Shift+E", detail = "File") {},
            SearchItem("Find in file", icon = DittoIcons.Search, keys = "Ctrl F") {}, SearchItem("Files and saving", "Preferences", DittoIcons.Settings) {}, SearchItem("Fit to window", icon = DittoIcons.OpenInFull, keys = "Shift 1") {},
        )
        QuickSearchBox({ items.drop(2) }, {}, Modifier, items.take(2), null, "Search commands and files")
    },
    "DatePicker" to Sample(440) {
        val today = Day(2026, 12, 23)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePicker(Day(2027, 1, 9), today, {}, {}, optional = true)
            DateRangePicker(Days(Day(2026, 12, 14), Day(2026, 12, 20)), today, {}, {}, shortcuts = listOf("7d", "30d", "This month", "90d", "YTD").map { DaysShortcut(it, Days(today, today)) })
        }
    },
    "AskedParts" to Sample(620, 340) {
        Rows(14) {
            NoticeBar(
                "The fillet is larger than the edge allows", Modifier.width(300.dp), Tone.Failed, "The edge is 8.4 mm long, and the radius is 10 mm.", inPanel = true,
                actions = listOf(NoticeAction("Use 8.4 mm", ButtonKind.Main) {}, NoticeAction("Remove this edge", ButtonKind.Plain) {}),
            )
            ItemList(
                listOf(
                    ListItem(0, "Sketch 2", onFollow = {}, trail = { IconButton(DittoIcons.Close, "Unlink", {}, size = IconSize.Small) }),
                    ListItem(1, "Face 3 of Shell", before = "Frozen from", onFollow = {}),
                    ListItem(2, "Origin of Lid", before = "Snapped to", wrong = "Not holding: the face it was tied to is gone"),
                    ListItem(3, "gearbox.cad", value = "Modified", valueColor = Ditto.colors.changed),
                ),
                null, {}, Modifier.width(300.dp),
                adding = {
                    Field("wall", {}, "Name", Modifier.weight(0.4f))
                    Field("2 mm", {}, "Value", Modifier.weight(0.6f))
                },
            )
            Box(Modifier.width(300.dp)) { SegmentedChoice(listOf("Tangent to both", "Through a point", "Normal to a curve").map { Choice(it, it) }, "Through a point", {}, fill = true) }
            DimensionText(24.0, Measure.Millimetres, icon = DittoIcons.Link, tip = "Linked", onOpen = {})
        }
    },
    "Changes" to Sample(420, 340) {
        val colors = Ditto.colors
        Rows(14) {
            ItemList(
                listOf(
                    ListItem(
                        0, "Example 1", about = "Element", value = "Modified", valueColor = colors.changed, open = true,
                        settings = {
                            ValueChange("Radius", "4 mm", "6 mm")
                            ValueChange("Angle", null, "30°")
                            ValueChange("Note", "example example", null)
                        },
                        trail = { IconButton(DittoIcons.Add, "Stage", {}, size = IconSize.Small) },
                    ),
                    ListItem(1, "Example 2", about = "Part", value = "Added", valueColor = colors.success, open = false, trail = { IconButton(DittoIcons.Add, "Stage", {}, size = IconSize.Small) }),
                ),
                null, {}, Modifier.width(300.dp), onOpen = { _, _ -> },
            )
            ItemList(
                (0..2).map { at ->
                    ListItem(at, "Example commit ${3 - at}", value = "a1b2c${at}d", about = "Example, ${at + 1} h ago", trail = if (at == 0) { { Badge("main") } } else null, beside = {
                        val line = colors.primary
                        Canvas(Modifier.width(28.dp)) {
                            val middle = Offset(size.width / 2, size.height / 2 - if (at < 2) 1.dp.toPx() else 0f)
                            drawLine(line, middle.copy(y = if (at == 0) middle.y else 0f), middle.copy(y = if (at == 2) middle.y else size.height), 2.dp.toPx())
                            drawCircle(line, 4.dp.toPx(), middle)
                        }
                    })
                },
                1, {}, Modifier.width(300.dp),
            )
        }
    },
    "NoticeBar" to Sample(400) {
        Rows {
            NoticeBar("bearing-block.step is already here. Exporting replaces it.", Modifier.width(520.dp), Tone.Warning, actions = listOf(NoticeAction("Keep both") {}), onClose = {})
            NoticeBar("The fillet is larger than the edge allows, 8.4 mm.", tone = Tone.Failed, count = 3, actions = listOf(NoticeAction("Use 8.4 mm") {}), onClose = {})
            NoticeBar("2 degrees of freedom left.", onClose = {})
            NoticeBar("Exporting bearing-block.step", Modifier.width(300.dp), progress = Progress(0.4f), inPanel = true, onClose = {})
            NoticeBar("Exporting for Android", about = "Signing the package", progress = Progress(0.6f), actions = listOf(NoticeAction("Cancel") {}))
        }
    },
    "StatusBubble" to Sample(76) {
        Line {
            StatusWord("Copied")
            Button("Copy link", {}, icon = DittoIcons.Link)
            Button("Save", {})
        }
    },
    "Jobs" to Sample(330) {
        val jobs = listOf(
            Job("Remeshing Body", share = 0.64f, onStop = {}), Job("Reading gearbox.step", onStop = {}),
            Job("Exporting hinge.step", Job.State.Failed, why = "The disk is full.", onRetry = {}), Job("Exported bearing-block.step", Job.State.Done, at = "14:20", onOpen = {}),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            JobsList(jobs)
            Rows {
                JobsSign(jobs)
                JobsSign(jobs.take(1))
            }
        }
    },
    "EmptyState" to Sample(230) { Panel("Layers", Modifier.width(288.dp), actions = { IconButton(DittoIcons.Add, "Add a layer", {}) }) { EmptyState("No layers yet", about = "Drop a picture here, or add a layer.", action = "Add a layer", icon = DittoIcons.Add) } },
    "BugReport" to Sample(620, 1000) {
        Box(Modifier.fillMaxSize()) {
            BugReport(
                remember {
                    Feedback().apply {
                        kind = 0
                        vibe = "🙂"
                    }
                },
                "dittoCAD", {}, {}, {}, files = listOf(Attached("dittocad.log", "14 kB"), Attached("example.mov", "120 MB", tooBig = true) {}), onAttach = {}, offersDocument = true,
            )
        }
    },
    // Sent with no type chosen.
    "BugReportAsking" to Sample(460, 1000) {
        Box(Modifier.fillMaxSize()) {
            BugReport(
                remember {
                    Feedback().apply {
                        words = "Example example example"
                        send {}
                    }
                },
                "dittoCAD", null, {}, {}, files = listOf(Attached("state.txt", "43 B") {}), onAttach = {},
                keys = {
                    Keycaps(listOf("Enter"))
                    Text("submits it", style = Ditto.type.caption)
                    Keycaps(listOf("Esc"))
                    Text("cancels", style = Ditto.type.caption)
                },
            )
        }
    },
)
