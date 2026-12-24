package com.isycat.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.ButtonGroup
import com.isycat.compose.actions.Choice
import com.isycat.compose.feedback.Tone
import com.isycat.compose.fields.Switch
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Text
import com.isycat.compose.window.ActionBar
import com.isycat.compose.window.BarPlace
import com.isycat.compose.window.Breadcrumbs
import com.isycat.compose.window.Crumb
import com.isycat.compose.window.DiagramTile
import com.isycat.compose.window.Diagrams
import com.isycat.compose.window.DocumentTab
import com.isycat.compose.window.Fact
import com.isycat.compose.window.FirstRun
import com.isycat.compose.window.History
import com.isycat.compose.window.NavPlace
import com.isycat.compose.window.NavRail
import com.isycat.compose.window.Preferences
import com.isycat.compose.window.Preset
import com.isycat.compose.window.PresetGroup
import com.isycat.compose.window.RecentDocument
import com.isycat.compose.window.Setting
import com.isycat.compose.window.SettingsPage
import com.isycat.compose.window.SettingsSection
import com.isycat.compose.window.Split
import com.isycat.compose.window.SplitPlace
import com.isycat.compose.window.StartAction
import com.isycat.compose.window.StartPage
import com.isycat.compose.window.StatusLine
import com.isycat.compose.window.TabLook
import com.isycat.compose.window.TabSet
import com.isycat.compose.window.Tabs
import com.isycat.compose.window.TitleBar
import com.isycat.compose.window.TitleWindow
import com.isycat.compose.window.Tool

internal object StillWindow : TitleWindow {
    override val maximised = false
    override fun minimise() = Unit
    override fun toggleMaximised() = Unit
    override fun close() = Unit
}

internal fun openTabs(look: TabLook = TabLook.Filled) = TabSet(
    listOf(
        DocumentTab("a", "Bearing block", DittoIcons.ViewInAr) {},
        DocumentTab("b", "Gearbox", DittoIcons.AccountTree, unsaved = true) {},
        DocumentTab("c", "Hinge pin", DittoIcons.ViewInAr, passing = true) {},
    ),
    "a", {}, onAdd = {}, look = look,
)

@Composable
private fun Bar(wide: Int) = TitleBar(
    "dittoCAD", Modifier.width(wide.dp), rememberVectorPainter(DittoIcons.JoinInner), StillWindow, { emptyList() }, {}, tabs = openTabs(), onSearch = {},
    history = History(listOf("Extrude"), emptyList(), onUndo = {}, onRedo = {}),
)

internal val FRAME: Map<String, Sample> = mapOf(
    "Tabs" to Sample(200) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(520.dp).background(Ditto.colors.surfaceContainer)) { Tabs(openTabs()) }
            Box(Modifier.width(520.dp).background(Ditto.colors.surfaceContainer)) { Tabs(openTabs(TabLook.Underlined)) }
            Box(Modifier.width(330.dp).background(Ditto.colors.surfaceContainer)) { Tabs(openTabs()) }
        }
    },
    "TitleBar" to Sample(210) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(680)
            Bar(560)
            Bar(460)
        }
    },
    "StatusLine" to Sample(110) {
        Column(Modifier.width(640.dp), Arrangement.spacedBy(12.dp)) {
            StatusLine(listOf(Fact("No problems", state = Tone.Good), Fact("fields")), listOf(Fact("23:63", 40.dp), Fact("UTF-8"), Fact("Kotlin")))
            StatusLine(listOf(Fact("Evaluated in 40 ms", state = Tone.Good)), listOf(Fact("x 62.4  y 18.0  z 42.0 mm"), Fact("100%")), onView = true)
        }
    },
    "NavRail" to Sample(320) {
        NavRail(listOf(NavPlace(0, "Keymap", DittoIcons.Keyboard), NavPlace(1, "Behaviours", DittoIcons.Tune, 3), NavPlace(2, "Typing", DittoIcons.Edit)), 0, {}, last = NavPlace(3, "Preferences", DittoIcons.Settings))
    },
    "Breadcrumbs" to Sample(170) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val path = listOf("Bearing block", "Base plate", "Outline").map { Crumb(it, { emptyList() }) {} }
            Breadcrumbs(path)
            Breadcrumbs(path, docked = true)
            Breadcrumbs(path, Modifier.width(160.dp))
        }
    },
    "Splitter" to Sample(140) {
        Box(Modifier.width(420.dp).height(100.dp)) {
            Split(remember { SplitPlace(160f) }, least = 100.dp, first = { Pane("Tree") }, second = { Pane("Editor") })
        }
    },
    "Preferences" to Sample(400) {
        Preferences(
            listOf(
                SettingsPage("general", "General", DittoIcons.Tune, listOf(
                    SettingsSection("Interface", listOf(
                        Setting("Interface size", "Makes everything larger or smaller", default = "100%") { ButtonGroup(listOf(Choice(90, "90%"), Choice(100, "100%"), Choice(125, "125%")), 125, {}) },
                        Setting("Blur dialog backgrounds") { Switch(true, {}, "Blur dialog backgrounds") },
                    )),
                    SettingsSection("Files", listOf(Setting("Keep unsaved work", "Brings it back the next time you open the app") { Switch(true, {}, "Keep unsaved work") })),
                ), {}),
                SettingsPage("keyboard", "Keyboard", DittoIcons.Keyboard, emptyList()),
            ), "general", {},
        )
    },
    "StartPage" to Sample(560) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { listOf("Page" to Diagrams.Page, "Card sheet" to Diagrams.Cards, "Mailer" to Diagrams.Mailer, "From spreadsheet" to Diagrams.SheetToCards).forEach { (name, drawing) -> DiagramTile(name, drawing, {}, chosen = name == "Mailer") } }
            Box(Modifier.padding(top = 12.dp).weight(1f)) {
                StartPage(
                    "dittoCAD", "Parts, assemblies and drawings, made by hand or in code.", rememberVectorPainter(DittoIcons.JoinInner),
                    listOf(StartAction("New document", "One empty part", DittoIcons.Add, listOf("Ctrl", "N")) {}, StartAction("Open…", "A document saved before", DittoIcons.FolderOpen, listOf("Ctrl", "O")) {}),
                    listOf(RecentDocument("Bearing block", "", onOpen = {}) { Diagrams.Bracket.Drawn() }, RecentDocument("Hinge pin", "", missing = true, onRemove = {}, onOpen = {}) { Diagrams.Cube.Drawn() }),
                    listOf(PresetGroup("Samples", listOf(Preset("Sample model", Diagrams.Cube) {}))),
                )
            }
        }
    },
    "FirstRun" to Sample(400) {
        val tools = listOf(Tool("Sketch", DittoIcons.Edit) {}, Tool("Measure", DittoIcons.Straighten) {})
        val more = listOf(Tool("Hide", DittoIcons.VisibilityOff) {}, Tool("Delete", DittoIcons.Delete) {})
        FirstRun({}, slick = { ActionBar(listOf(tools), remember { BarPlace() }) }, clicky = { ActionBar(listOf(tools, more), remember { BarPlace() }) })
    },
)

@Composable
private fun Pane(name: String) = Box(Modifier.fillMaxSize().background(Ditto.colors.surfaceLow).padding(12.dp)) { Text(name, style = Ditto.type.panelTitle, color = Ditto.colors.primary) }
