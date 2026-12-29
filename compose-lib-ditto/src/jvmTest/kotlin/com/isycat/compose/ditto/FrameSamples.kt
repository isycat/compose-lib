package com.isycat.compose.ditto

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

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
    "PanelTabs" to Sample(130) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(380, 200).forEach { width ->
                Box(Modifier.width(width.dp).background(Ditto.colors.surfaceContainer)) {
                    PanelTabs(
                        listOf(PanelTab("a", "Example thing", DittoIcons.ViewInAr, onClose = {}), PanelTab("b", "Materials"), PanelTab("c", "A thing with a long name", most = 100.dp)),
                        "a", {}, word = "Emitter", end = { IconButton(DittoIcons.Lock, "Keep this one", {}, size = IconSize.Small) },
                    )
                }
            }
        }
    },
    "TitleBar" to Sample(210) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(680)
            Bar(560)
            Bar(460)
        }
    },
    "HomeTab" to Sample(210) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (look in TabLook.entries) for (home in listOf(true, false)) {
                TitleBar("dittoCAD", Modifier.width(680.dp), rememberVectorPainter(DittoIcons.JoinInner), menu = { emptyList() }, onHome = {}, atHome = home, tabs = TabSet(openTabs().tabs, if (home) null else "a", {}, look = look))
            }
        }
    },
    "PhoneBar" to Sample(420) {
        DittoTheme(Scheme.Dark, touch = true) {
            Column(Modifier.width(390.dp).height(400.dp).background(Ditto.colors.surface)) {
                TitleBar("dittoCAD", mark = rememberVectorPainter(DittoIcons.JoinInner), menu = { emptyList() }, onHome = {}, tabs = openTabs(), onSearch = {})
                Box(Modifier.weight(1f))
                BottomBar(History(listOf("Extrude"), emptyList(), onUndo = {}, onRedo = {}))
            }
        }
    },
    "StatusLine" to Sample(210) {
        Column(Modifier.width(640.dp), Arrangement.spacedBy(12.dp)) {
            StatusLine(listOf(Fact("No problems", state = Tone.Good), Fact("fields")), listOf(Fact("23:63", 40.dp), Fact("UTF-8"), Fact("Kotlin")))
            StatusLine(listOf(Fact("Evaluated in 40 ms", state = Tone.Good)), listOf(Fact("x 62.4  y 18.0  z 42.0 mm"), Fact("100%")), onView = true)
            val place = remember { BarPlace() }
            Box(Modifier.fillMaxWidth().height(78.dp)) {
                StatusLine(listOf(Fact("No problems", state = Tone.Good), Fact("Nothing selected")), listOf(Fact("A4 210 × 297 mm"), Fact("87%")), Modifier.align(Alignment.BottomStart), onView = true, bar = place)
                ActionBar(listOf(List(5) { Tool("Example", DittoIcons.Add) {} }), place)
            }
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
    "Splitter" to Sample(260) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            for (line in listOf(false, true)) Box(Modifier.width(420.dp).height(100.dp)) {
                Split(remember { SplitPlace(160f) }, least = 100.dp, line = line, first = { Pane("Tree") }, second = { Pane("Editor") })
            }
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
    "PreferencesAside" to Sample(420, 1240) {
        Preferences(
            listOf(
                SettingsPage("general", "General", DittoIcons.Tune),
                SettingsPage("rules", "Rules", DittoIcons.Code, listOf(
                    SettingsSection("Rules", more = {
                        ItemList(List(5) { ListItem(it, "Example rule ${it + 1}", if (it == 2) "0.2 mm" else "") }, 2, {})
                    }),
                    SettingsSection("Reports", listOf(Setting("Send reports", "What a report holds", note = "Sends the open file with each report.") { Switch(true, {}, "Send reports") })),
                ), onReset = {}, pages = listOf(SettingsPage("rust", "Rust", DittoIcons.Description), SettingsPage("kotlin", "Kotlin", DittoIcons.Description)),
                    aside = SettingsAside("Example rule 3", {}, DittoIcons.Tune) {
                        PropertyRow("Width") { NumberField(0.2, {}, "Width", unit = Measure.Millimetres) }
                        PropertyRow("Shown") { Switch(true, {}, "Shown") }
                    }),
                SettingsPage("keyboard", "Keyboard", DittoIcons.Keyboard, pages = listOf(SettingsPage("folded", "Folded", DittoIcons.Description))),
            ), "rules", {},
        )
    },
    "PreferencesPhone" to Sample(700) {
        val code = SettingsPage("code", "Code", DittoIcons.Code, listOf(
            SettingsSection("Colour theme", listOf(
                Setting("Theme") { SelectField(listOf(Option(0, "isycat")), 0, {}, "Theme", Modifier.asSettingWide()) },
                Setting("Theme background") { Switch(false, {}, "Theme background") },
                Setting("Import") { Button("Import a theme…", {}, icon = DittoIcons.UploadFile) },
            )),
            SettingsSection("Saving", listOf(
                Setting("Save files automatically") { Switch(true, {}, "Save files automatically") },
                Setting("Save after") { NumberField(15.0, {}, "Save after", Modifier.asSettingWide()) },
            )),
        ), onReset = {}, changed = true, pages = listOf(SettingsPage("kotlin", "Kotlin", DittoIcons.Description)))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            for (listed in listOf(true, false)) Box(Modifier.width(350.dp).fillMaxHeight()) {
                Preferences(listOf(SettingsPage("general", "General", DittoIcons.Tune), code, SettingsPage("keyboard", "Keyboard", DittoIcons.Keyboard)), "code", {}, listed = listed)
            }
        }
    },
    "SettingsSection" to Sample(400) {
        Preferences(
            listOf(
                SettingsPage("view", "View", DittoIcons.Tune, listOf(
                    SettingsSection("", listOf(
                        Setting("Interface size") { ButtonGroup(listOf(Choice(90, "90%"), Choice(100, "100%"), Choice(125, "125%")), 125, {}) },
                        Setting("Blur dialog backgrounds", default = "Off") { Switch(true, {}, "Blur dialog backgrounds") },
                    )),
                    SettingsSection("Channels", listOf(Setting("Base color") { Switch(true, {}, "Base color") }), note = "Press a channel to pick what it is made from.", action = { Button("Add channel", {}, icon = DittoIcons.Add) }),
                ), onReset = {}, changed = true),
                SettingsPage("mouse", "3D mouse", DittoIcons.Rotation3d),
            ), "view", {},
        )
    },
    "StartPage" to Sample(560) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { listOf("Page" to Diagrams.Page, "Card sheet" to Diagrams.Cards, "Mailer" to Diagrams.Mailer, "From spreadsheet" to Diagrams.SheetToCards).forEach { (name, drawing) -> DiagramTile(name, drawing, {}, chosen = name == "Mailer", line = if (name == "Mailer") "FEFCO 0427" else "") } }
            Box(Modifier.padding(top = 12.dp).weight(1f)) {
                StartPage(
                    "dittoCAD", "Parts, assemblies and drawings, made by hand or in code.", rememberVectorPainter(DittoIcons.JoinInner),
                    listOf(StartAction("New document", "One empty part", DittoIcons.Add, listOf("Ctrl", "N")) {}, StartAction("Open…", "A document saved before, or a package (.zip) with all that it needs in it, from any directory on this computer or a disk", DittoIcons.FolderOpen, listOf("Ctrl", "O")) {}),
                    listOf(RecentDocument("Bearing block", "", onOpen = {}) { Diagrams.Bracket.Drawn() }, RecentDocument("Hinge pin", "", missing = true, onRemove = {}, onOpen = {}) { Diagrams.Cube.Drawn() }),
                    listOf(PresetGroup("Samples", listOf(Preset("Sample model", Diagrams.Cube) {}))),
                )
            }
        }
    },
    "StartPageBeside" to Sample(700) {
        StartPage(
            "Example", "", rememberVectorPainter(DittoIcons.JoinInner), listOf(StartAction("Blank page", "A4, to draw on", DittoIcons.Add, listOf("Ctrl", "N")) {}), emptyList(),
            listOf(PresetGroup("Cards", List(5) { Preset("Example", Diagrams.Cards, chosen = it == 1, line = "Plugin", badge = DittoIcons.Extension) {} })), foot = "1.2.3",
            beside = { Panel("Card sheet", Modifier.width(260.dp)) { PropertyRow("Size") { Field("A4", {}, "Size", Modifier.weight(1f)) } } }, presetsName = "New from a preset",
        )
    },
    "PanelsBeside" to Sample(700, 1100) {
        val places = remember { PanelPlaces(emptyList(), listOf("preset", "size", "board")) }
        PanelsBeside(
            places,
            listOf(
                PanelSpec("preset", "Example", actions = { IconButton(DittoIcons.Close, "Close", {}, size = IconSize.Small) }) { Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) { Diagrams.Mailer.Drawn() } },
                PanelSpec("size", "Size") { PropertyRow("Width") { NumberField(100.0, {}, "Width", Modifier.weight(1f)) } },
                PanelSpec("board", "Board") { PropertyRow("Thickness") { NumberField(2.0, {}, "Thickness", Modifier.weight(1f)) } },
            ),
            go = { Button("Create example", {}, kind = ButtonKind.Main, icon = DittoIcons.Add) },
        ) {
            StartPage(
                "Example", "", rememberVectorPainter(DittoIcons.JoinInner), listOf(StartAction("Blank page", "A4, to draw on", DittoIcons.Add, listOf("Ctrl", "N")) {}), emptyList(),
                listOf(PresetGroup("Boxes", List(5) { Preset("Example", Diagrams.Mailer, chosen = it == 1) {} })), foot = "1.2.3", presetsName = "New from a preset",
            )
        }
    },
    "StartPageNew" to Sample(1000) {
        StartPage(
            "Example", "Example line on what it is for", rememberVectorPainter(DittoIcons.JoinInner), emptyList(),
            listOf(
                RecentDocument("Example item", "", line = "14 min ago", onOpen = {}) { Diagrams.Bracket.Drawn() },
                RecentDocument("Example item", "~/example/lost", missing = true, onRemove = {}, onOpen = {}) {},
                RecentDocument("Example directory", "~/example/lost", missing = true, onRemove = {}, onOpen = {}),
            ),
            listOf(PresetGroup("Examples", listOf(Preset("Example", { Box(Modifier.fillMaxSize().background(Ditto.colors.tertiary)) }) {}))),
            form = {
                StartForm("New project", "Create project", {}, {}) {
                    PropertyRow("Name") { Field("Example name", {}, "Name", Modifier.weight(1f)) }
                    PropertyRow("Location") { PathField("~/example", {}, {}, "Location", Modifier.weight(1f)) }
                }
            },
        )
    },
    "StartPageNarrow" to Sample(1100) {
        Box(Modifier.width(520.dp).fillMaxHeight()) {
            StartPage(
                "Example", "Example line on what it is for", rememberVectorPainter(DittoIcons.JoinInner), listOf(StartAction("New project", "", DittoIcons.Add) {}, StartAction("Open…", "", DittoIcons.FolderOpen) {}),
                listOf(RecentDocument("Example item", "", line = "14 min ago", onOpen = {}) { Diagrams.Bracket.Drawn() }, RecentDocument("Example item", "", onOpen = {}) { Diagrams.Cube.Drawn() }),
                listOf(PresetGroup("Examples", List(4) { Preset("Example", Diagrams.Page) {} })),
            )
        }
    },
    "About" to Sample(400) {
        About("dittoCAD", "Precise parts, from sketch to solid", "0.9.4", rememberVectorPainter(DittoIcons.Home), {}, onCopy = {})
    },
    "AboutFacts" to Sample(460) {
        About("moonshine", "Example line on what it is for", "0.9.4", rememberVectorPainter(DittoIcons.Home), {}, onCopy = {}, facts = listOf("Graphics" to "Example card", "Java" to "Example version", "Kotlin" to "Example version"))
    },
    "AboutLinks" to Sample(420) {
        About("dittoPRINT", "Example line on what it is for", "0.9.4", rememberVectorPainter(DittoIcons.Home), {}, onCopy = {}, links = listOf("Third-party licences" to {}))
    },
    "StartPagePresets" to Sample(900) {
        fun group(name: String, vararg presets: Pair<String, String>) = PresetGroup(name, presets.map { (preset, line) -> Preset(preset, Diagrams.Page, line = line) {} })
        StartPage(
            "dittoPRINT", "Pages, cards, stickers and folded boxes, to print and cut.", rememberVectorPainter(DittoIcons.JoinInner), emptyList(),
            listOf(RecentDocument("Example page", "", line = "Page", onOpen = {}) { Diagrams.Page.Drawn() }),
            listOf(group("Pages", "Page" to "A4, 210 × 297 mm"), group("Labels", "Address labels" to "63.5 × 38.1 mm"), group("Cards", "Card sheet" to "63 × 88 mm, 9 on A4", "Tarot sheet" to "70 × 120 mm, 4 on A4")),
            presetsName = "New from a preset",
        )
    },
    "FirstRun" to Sample(400) {
        val tools = listOf(Tool("Sketch", DittoIcons.Edit) {}, Tool("Measure", DittoIcons.Straighten) {})
        val more = listOf(Tool("Hide", DittoIcons.VisibilityOff) {}, Tool("Delete", DittoIcons.Delete) {})
        FirstRun({}, slick = { ActionBar(listOf(tools), remember { BarPlace() }) }, clicky = { ActionBar(listOf(tools, more), remember { BarPlace() }) })
    },
)

@Composable
private fun Pane(name: String) = Box(Modifier.fillMaxSize().background(Ditto.colors.surfaceLow).padding(12.dp)) { Text(name, style = Ditto.type.panelTitle, color = Ditto.colors.primary) }
