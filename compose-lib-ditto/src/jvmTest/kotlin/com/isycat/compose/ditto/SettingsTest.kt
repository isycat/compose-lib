package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pages of settings: the pages under others, what is picked on one, lists in columns, and scrolling all of it by the middle button. */
@OptIn(ExperimentalTestApi::class)
class SettingsTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme { Box(Modifier.requiredSize(1000.dp, 700.dp).testTag("room")) { content() } } }
        waitForIdle()
        test()
    }

    private fun page(key: String, pages: List<SettingsPage> = emptyList()) = SettingsPage(key, key, DittoIcons.Tune, listOf(SettingsSection("", listOf(Setting("Setting of $key") {}))), pages = pages)

    @Test
    fun pagesUnderAPageShowOnlyWhileItOrOneOfThemIsOpen() {
        val pages = listOf(page("General"), page("Code", listOf(page("Kotlin"), page("Rust"))), page("Files"))
        var open by mutableStateOf("General")
        shown({ Preferences(pages, open, { open = it }) }) {
            onNodeWithText("Kotlin").assertDoesNotExist()
            onNodeWithText("Code").performClick()
            waitForIdle()
            onNodeWithText("Rust").assertIsDisplayed()
            onNodeWithText("Kotlin").performClick()
            waitForIdle()
            assertEquals("Kotlin", open)
            onNodeWithText("Rust").assertIsDisplayed()
            onNodeWithText("Files").performClick()
            waitForIdle()
            onNodeWithText("Rust").assertDoesNotExist()
            // From elsewhere, as by a command.
            open = "Rust"
            waitForIdle()
            onNodeWithText("Kotlin").assertIsDisplayed()
            open = "Files"
            waitForIdle()
            onNodeWithContentDescription("Search settings").performTextInput("of Kotlin")
            waitForIdle()
            onNodeWithText("Setting of Kotlin").assertIsDisplayed()
        }
    }

    @Test
    fun theSearchFindsASectionByItsNameBeforeScatteredLetters() {
        fun set(name: String) = Setting(name) { Switch(false, {}, name) }
        val keys = SettingsPage("Keys", "Keys", DittoIcons.Tune, listOf(SettingsSection("Files", listOf(set("New"), set("Save as"))), SettingsSection("Window", listOf(set("Interface at its usual size")))))
        shown({ Preferences(listOf(keys), "Keys", {}) }) {
            onNodeWithContentDescription("Search settings").performTextInput("file")
            waitForIdle()
            onNodeWithText("New").assertIsDisplayed()
            onNodeWithText("Save as").assertIsDisplayed()
            fun top(name: String) = onNodeWithText(name).getUnclippedBoundsInRoot().top
            assertTrue(top("Save as") < top("Interface at its usual size"))
        }
    }

    /** The last sections of a page can't come to its top: the one pressed is lit all the same, until the page is scrolled. */
    @Test
    fun aSectionPressedInTheListIsTheOneLitThoughThePageEndsBelowIt() {
        val names = listOf("Look", "Files", "Reports", "Panels")
        val page = SettingsPage("General", "General", DittoIcons.Tune, names.mapIndexed { at, name -> SettingsSection(name, List(if (at < 2) 20 else 2) { Setting("$name $it") {} }) })
        shown({ Preferences(listOf(page), "General", {}) }) {
            // Each name twice: in the list, then over its settings.
            fun lit() = names.filter { name -> onAllNodesWithText(name).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Selected) == true } }
            for (name in listOf("Reports", "Panels", "Reports", "Files", "Look")) {
                onAllNodesWithText(name)[0].performClick()
                waitForIdle()
                assertEquals(listOf(name), lit())
            }
            onAllNodesWithText("Reports")[0].performClick()
            waitForIdle()
            val before = onNodeWithText("Reports 0").getUnclippedBoundsInRoot().top
            onNodeWithTag("room").performMouseInput {
                moveTo(center)
                scroll(-5f)
            }
            waitForIdle()
            assertTrue(onNodeWithText("Reports 0").getUnclippedBoundsInRoot().top > before, "scrolled")
            assertEquals(listOf("Files"), lit(), "scrolled, the page says which is in view")
        }
    }

    /** Presses the middle button at [from], in [on], moves [by] down with it held and lets go: how far [what] moved. */
    private fun ComposeUiTest.pulled(what: String, on: String, from: Offset, by: Float = 120f): Dp {
        val before = onNodeWithText(what).getUnclippedBoundsInRoot().top
        // Scrolling goes on for as long as it is held: there is no waiting for its end.
        mainClock.autoAdvance = false
        onNodeWithTag(on).performMouseInput {
            moveTo(from)
            press(MouseButton.Tertiary)
            moveBy(Offset(0f, by))
        }
        mainClock.advanceTimeBy(300)
        onNodeWithTag(on).performMouseInput { release(MouseButton.Tertiary) }
        mainClock.autoAdvance = true
        waitForIdle()
        return before - onNodeWithText(what).getUnclippedBoundsInRoot().top
    }

    @Test
    fun theMiddleButtonScrollsTheListOfPagesAndAPage() {
        val long = SettingsPage("page 0", "Page 0", DittoIcons.Tune, listOf(SettingsSection("", List(60) { at -> Setting("Setting $at") { Switch(false, {}, "Switch $at") } })))
        val pages = listOf(long) + List(40) { page("Page ${it + 1}") }
        shown({ Preferences(pages, "page 0", {}) }) {
            assertTrue(pulled("Page 20", "room", Offset(100f, 200f)) > 40.dp, "the list")
            assertTrue(pulled("Setting 20", "room", Offset(300f, 200f)) > 40.dp, "a page, on a setting's name")
            assertTrue(pulled("Setting 20", "room", Offset(960f, 200f)) > 40.dp, "a page, beside its column")
        }
    }

    @Test
    fun theMiddleButtonScrollsAListUnderSixHundredWide() {
        shown({ Box(Modifier.requiredWidth(390.dp).testTag("phone")) { Preferences(List(40) { page("Page $it") }, "Page 0", {}) } }) {
            assertTrue(pulled("Page 20", "phone", Offset(200f, 300f)) > 40.dp)
        }
    }

    @Test
    fun theMiddleButtonScrollsMenusSearchStartPagesAndColumns() {
        val rows = List(80) { "Row $it" }
        var what by mutableStateOf(0)
        shown({
            when (what) {
                0 -> MenuBody(rows.take(50).map { MenuItem(it) { said += it } }, {}, Modifier.testTag("list"), most = 10)
                1 -> MenuBody(rows.map { MenuItem(it) { said += it } }, {}, Modifier.testTag("list"), most = 10)
                2 -> QuickSearchBox({ rows.map { SearchItem(it) { said += it } } }, {}, Modifier.testTag("list"), emptyList(), null, "Search")
                3 -> ScrollColumn(Modifier.height(300.dp).fillMaxWidth().testTag("list"), rememberScrollState()) { rows.forEach { Text(it) } }
                4 -> StartPage("App", "", rememberVectorPainter(DittoIcons.Tune), emptyList(), emptyList(), emptyList(), Modifier.testTag("list"), below = { rows.forEach { Text(it) } })
            }
        }) {
            for (each in 0..4) {
                what = each
                waitForIdle()
                assertTrue(pulled("Row 7", "list", Offset(if (each == 4) 700f else 100f, 150f), 60f) > 10.dp, "$each")
            }
            assertEquals(emptyList(), said, "a middle press runs nothing")
        }
    }

    private fun ComposeUiTest.press(key: Key) {
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun whatIsPickedOnAPageIsSetBesideItUntilAPressElsewhere() {
        var picked by mutableStateOf<String?>(null)
        var fog by mutableStateOf(false)
        var on by mutableStateOf(true)
        fun page() = SettingsPage(
            "Rules", "Rules", DittoIcons.Tune,
            listOf(
                SettingsSection("Rules", more = {
                    // So narrow that what is set beside it covers none of its switches.
                    Box(Modifier.width(400.dp)) {
                        ItemList(listOf(ListItem("a", "First rule", on = true), ListItem("b", "Second rule", on = on)), picked, { picked = it }, onSwitch = { key, to -> if (key == "b") on = to else said += "switched $key" })
                    }
                }),
                SettingsSection("Look", listOf(Setting("Fog") { Switch(fog, { fog = it }, "Fog") })),
            ),
            aside = picked?.let { SettingsAside("Settings of $it", { said += "closed"; picked = null }) { PropertyRow("Width") { Field("", {}, "Width", Modifier.testTag("width")) } } },
        )
        shown({ Preferences(listOf(page(), page("Files")), "Rules", { said += "opened $it" }) }) {
            fun stands() = onNodeWithText("Fog").getUnclippedBoundsInRoot() to onNodeWithContentDescription("First rule").getUnclippedBoundsInRoot()
            val stood = stands()
            onNodeWithText("First rule").performClick()
            waitForIdle()
            assertEquals(1000.dp, onNodeWithTag("width").getUnclippedBoundsInRoot().right + 12.dp, "flush at the right")
            assertEquals(stood, stands(), "the page stays")
            // What the pick opened belongs to it.
            onNodeWithTag("width").performClick()
            waitForIdle()
            onNodeWithText("Settings of a").assertIsDisplayed()
            // Another takes its place, with nothing closed between.
            onNodeWithText("Second rule").performClick()
            waitForIdle()
            onNodeWithText("Settings of b").assertIsDisplayed()
            assertEquals(emptyList(), said)
            // Its own switch leaves it, another's is a press elsewhere, and still switches.
            onNodeWithContentDescription("Second rule").performClick()
            waitForIdle()
            assertEquals("b" to false, picked to on)
            onNodeWithContentDescription("First rule").performClick()
            waitForIdle()
            assertEquals(null, picked)
            assertEquals(listOf("closed", "switched a"), said)
            said.clear()

            picked = "a"
            waitForIdle()
            onNodeWithContentDescription("Fog").performClick()
            waitForIdle()
            assertEquals(null to true, picked to fog)
            picked = "a"
            waitForIdle()
            onNodeWithTag("room").performMouseInput { click(Offset(400f, 650f)) }
            waitForIdle()
            assertEquals(null, picked, "empty space")
            onNodeWithText("First rule").performClick()
            waitForIdle()
            onNodeWithText("First rule").performClick()
            waitForIdle()
            assertEquals(null, picked, "pressed again")
            onNodeWithText("First rule").performClick()
            waitForIdle()
            press(Key.Escape)
            assertEquals(null, picked, "Escape")
            picked = "a"
            waitForIdle()
            said.clear()
            onNodeWithText("Files").performClick()
            waitForIdle()
            assertEquals(listOf("closed", "opened Files"), said)
        }
    }

    @Test
    fun underSixHundredWideWhatIsPickedTakesThePagesPlace() {
        var picked by mutableStateOf<String?>("a")
        shown({
            Box(Modifier.requiredWidth(390.dp)) {
                Preferences(listOf(SettingsPage("Rules", "Rules", DittoIcons.Tune, listOf(SettingsSection("", listOf(Setting("Fog") {}))), aside = picked?.let { SettingsAside("Rule", { picked = null }) { Text("Width") } })), "Rules", {}, listed = false)
            }
        }) {
            onNodeWithText("Width").assertIsDisplayed()
            onNodeWithText("Fog").assertDoesNotExist()
            onNodeWithContentDescription("Back").performClick()
            waitForIdle()
            onNodeWithText("Fog").assertIsDisplayed()
        }
    }

    @Test
    fun helpIsWrittenOutOnlyWhereASettingAsksForIt() {
        val setting = Setting("Command", "What the button runs", note = "\$file stands for the file in front") {}
        shown({ Preferences(listOf(SettingsPage("Run", "Run", DittoIcons.Tune, listOf(SettingsSection("", listOf(setting))))), "Run", {}) }) {
            onNodeWithText("\$file stands for the file in front").assertIsDisplayed()
            onNodeWithText("What the button runs").assertDoesNotExist()
        }
    }

    @Test
    fun aListStandsInAsManyEqualColumnsAsFit() {
        assertEquals(listOf(0, 3, 5), columnStarts(7, 3))
        var items by mutableStateOf(List(7) { ListItem(it, "Item $it") })
        var wide by mutableStateOf(600.dp)
        var moves by mutableStateOf(false)
        shown({ Box(Modifier.requiredWidth(wide)) { ItemList(items, null, {}, onMove = if (moves) { _, _ -> } else null) } }) {
            fun left(at: Int) = onNodeWithText("Item $at").getUnclippedBoundsInRoot().left
            fun top(at: Int) = onNodeWithText("Item $at").getUnclippedBoundsInRoot().top
            fun columns() = items.indices.map { left(it) }.distinct().size
            assertEquals(2, columns())
            assertEquals(top(0), top(4), "down, then across")
            assertEquals(308.dp, left(4) - left(0), "16 apart")
            wide = 632.dp
            waitForIdle()
            assertEquals(3, columns())
            items = items.map { ListItem(it.key, it.name, about = "More") }
            waitForIdle()
            assertEquals(1, columns(), "two lines need 320")
            wide = 656.dp
            waitForIdle()
            assertEquals(2, columns())
            moves = true
            waitForIdle()
            assertEquals(1, columns(), "one that is put in order")
        }
    }

    @Test
    fun aChosenRowKeepsItsIconAndHasItsCheckBeforeItsKeys() {
        val entries = listOf(MenuItem("Bug", keys = "Ctrl+B", checked = true, detail = "12"), MenuItem("Task", keys = "Ctrl+T", detail = "3"), MenuItem("Idea"))
        shown({ MenuBody(entries, {}, Modifier.testTag("menu")) }) {
            fun at(text: String) = onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertEquals(at("Task").left, at("Bug").left, "no room for a check at the left")
            assertEquals(at("Idea").left, at("Bug").left)
            assertEquals(8.dp, at("12").left - at("Bug").right, "the count straight after the name")
            assertEquals(at("Ctrl+B").right, at("Ctrl+T").right, "the keys in line")
            onNodeWithText("Bug").assertIsSelected()
        }
    }

    @Test
    fun aFirstHeadingStandsAsHighWithAnActionAsWithout() {
        var acts by mutableStateOf(false)
        shown({ SettingsPageBody(SettingsPage("Targets", "Targets", DittoIcons.Tune, listOf(SettingsSection("Targets", listOf(Setting("Name") {}), action = if (acts) ({ Button("Add", {}) }) else null)))) }) {
            val without = onNodeWithText("Targets").getUnclippedBoundsInRoot()
            acts = true
            waitForIdle()
            onNodeWithText("Add").assertIsDisplayed()
            assertEquals(without.top, onNodeWithText("Targets").getUnclippedBoundsInRoot().top)
        }
    }

    @Test
    fun aValueTakenFromElsewhereSaysWhoseItGoesBackTo() {
        var back by mutableStateOf("Back to the project’s")
        shown({ PropertyRow("Frame rate", changed = "30 fps", back = back, onBack = { said += "back" }) {} }) {
            onNodeWithContentDescription("Back to the project’s: 30 fps").performClick()
            assertEquals(listOf("back"), said)
            back = ""
            waitForIdle()
            onNodeWithContentDescription("Back to the default: 30 fps").assertIsDisplayed()
        }
    }

    /** In a panel's part that folds too, in a row that is pressed whole, and on a page, 12 left of its names. */
    @Test
    fun aChangedValueHasALineAtThePanelsEdgeAndItsNameStaysInPlace() {
        var changed by mutableStateOf<String?>(null)
        val rows: @Composable ColumnScope.() -> Unit = {
            PropertyRow("Clearance", changed = changed) {}
            SwitchRow("Shadows", true, {}, changed = changed)
            AxisField("Place", changed = changed) { _, place -> Box(place) }
            PropertyRow("On a page", changed = changed, onPage = true) {}
        }
        shown({ Panel("Bolt", Modifier.width(300.dp).testTag("panel")) { Section("Size", content = rows) } }) {
            val names = listOf("Clearance", "Shadows", "Place", "On a page")
            fun places() = names.map { onNodeWithText(it).getUnclippedBoundsInRoot() }
            val before = places()
            /** How many pixels of each row's height have the line's colour at the panel's edge, and beside that. */
            fun lines(x: Int): List<Int> {
                val picture = onNodeWithTag("panel").captureToImage().toPixelMap()
                val top = onNodeWithTag("panel").getUnclippedBoundsInRoot().top
                return places().map { name ->
                    val middle = ((name.top + name.bottom) / 2 - top).value.toInt()
                    (middle - 16..middle + 16).count { picture[x, it] == DarkColors.changed }
                }
            }
            assertEquals(listOf(0, 0, 0, 0), lines(0))
            changed = "0.1 mm"
            waitForIdle()
            assertEquals(before.map { it.left to it.top }, places().map { it.left to it.top })
            // Its outer corners are rounded, so the second pixel is a little shorter.
            assertEquals(listOf(16, 16, 16, 16), lines(0))
            assertEquals(listOf(0, 0, 0, 0), lines(2))
        }
    }
}
