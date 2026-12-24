package com.isycat.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.IconButton
import com.isycat.compose.feedback.EmptyState
import com.isycat.compose.feedback.Job
import com.isycat.compose.feedback.JobsList
import com.isycat.compose.feedback.JobsSign
import com.isycat.compose.feedback.NoticeAction
import com.isycat.compose.feedback.NoticeBar
import com.isycat.compose.feedback.Progress
import com.isycat.compose.feedback.StatusWord
import com.isycat.compose.feedback.Tone
import com.isycat.compose.fields.DatePicker
import com.isycat.compose.fields.DateRangePicker
import com.isycat.compose.fields.Day
import com.isycat.compose.fields.Days
import com.isycat.compose.fields.DaysShortcut
import com.isycat.compose.popups.Attached
import com.isycat.compose.popups.Dialog
import com.isycat.compose.popups.Feedback
import com.isycat.compose.popups.FeedbackDialog
import com.isycat.compose.popups.QuickSearchBox
import com.isycat.compose.popups.SearchItem
import com.isycat.compose.theme.DialogLayer
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.window.Panel

internal val POPUPS: Map<String, Sample> = mapOf(
    "Dialog" to Sample(260) {
        DialogLayer(Modifier.fillMaxSize(), {
            Dialog("Save changes to Example document?", "Save", {}, {}, about = "Your changes are lost if you don’t save them.", aside = { Button("Don’t save", {}, kind = ButtonKind.Text) })
        }) { Panel("Behind", Modifier.width(360.dp)) { EmptyState("Behind", about = "Shows through, blurred.", action = "Behind") } }
    },
    "QuickSearch" to Sample(400) {
        val items = listOf(
            SearchItem("Element fillet", icon = DittoIcons.JoinInner, keys = "F") {}, SearchItem("Extrude", icon = DittoIcons.ViewInAr, keys = "E") {}, SearchItem("Export", icon = DittoIcons.UploadFile, keys = "Ctrl E") {},
            SearchItem("Find in file", icon = DittoIcons.Search, keys = "Ctrl F") {}, SearchItem("Files and saving", "Preferences", DittoIcons.Settings) {}, SearchItem("Fit to window", icon = DittoIcons.OpenInFull, keys = "Shift 1") {},
        )
        QuickSearchBox(items.drop(2), {}, Modifier, items.take(2), null, "Search commands and files")
    },
    "DatePicker" to Sample(440) {
        val today = Day(2026, 12, 23)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePicker(Day(2027, 1, 9), today, {}, {}, optional = true)
            DateRangePicker(Days(Day(2026, 12, 14), Day(2026, 12, 20)), today, {}, {}, shortcuts = listOf("7d", "30d", "This month", "90d", "YTD").map { DaysShortcut(it, Days(today, today)) })
        }
    },
    "NoticeBar" to Sample(330) {
        Rows {
            NoticeBar("bearing-block.step is already here. Exporting replaces it.", Modifier.width(520.dp), Tone.Warning, actions = listOf(NoticeAction("Keep both") {}), onClose = {})
            NoticeBar("The fillet is larger than the edge allows, 8.4 mm.", tone = Tone.Failed, count = 3, actions = listOf(NoticeAction("Use 8.4 mm") {}), onClose = {})
            NoticeBar("2 degrees of freedom left.", onClose = {})
            NoticeBar("Exporting bearing-block.step", Modifier.width(300.dp), progress = Progress(0.4f), inPanel = true, onClose = {})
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
    "BugReport" to Sample(460) {
        Box(Modifier.fillMaxSize()) {
            FeedbackDialog(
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
)
