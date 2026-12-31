package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a window is framed with: its tabs, title bar, splits, places, preferences and start page. */
@OptIn(ExperimentalTestApi::class)
class FrameTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 700.dp).testTag("room")) { content() } } }
        test()
    }

    private fun ComposeUiTest.drag(from: Offset, to: Offset) {
        onNodeWithTag("room").performMouseInput {
            moveTo(from)
            press()
            moveTo((from + to) / 2f)
            moveTo(to)
            release()
        }
        waitForIdle()
    }

    private fun tabs(passing: Boolean = false) = TabSet(
        listOf("Alpha", "Beta", "Gamma").map { name -> DocumentTab(name, name, DittoIcons.ViewInAr, path = "/work/$name", passing = passing && name == "Beta") { said += "close $name" } },
        "Alpha", { said += "front $it" }, { key, to -> said += "$key to $to" }, { key, _ -> said += "$key off" }, { said += "keep $it" },
    )

    @Test
    fun aPanelsTabIsChosenAndClosedAndIsAsWideEitherWay() {
        var front by mutableStateOf("a")
        shown({ PanelTabs(listOf(PanelTab("a", "Alpha"), PanelTab("b", "Beta") { said += "close" }), front, { front = it as String }) }) {
            val before = onNodeWithText("Beta").getBoundsInRoot()
            onNodeWithText("Beta").performClick()
            assertEquals("b", front)
            assertEquals(before, onNodeWithText("Beta").getBoundsInRoot())
            onNodeWithText("Beta").performMouseInput { click(button = MouseButton.Tertiary) }
            onNodeWithContentDescription("Close Beta").performClick()
            assertEquals(listOf("close", "close"), said)
        }
    }

    @Test
    fun aSecondViewsTabsStandInPlaceOfItsNameAndItIsStillDraggedBesideThem() {
        var front by mutableStateOf(0)
        shown({
            SecondView("The view", { said += "close" }, Modifier.size(264.dp, 240.dp), onDrag = { if ("drag" !in said) said += "drag" }, tabs = listOf("Schematic", "Board", "3D"), shown = front, onTab = { front = it }) {}
        }) {
            onAllNodesWithText("The view").assertCountEquals(0)
            onNodeWithText("Schematic").assertIsSelected()
            onNodeWithText("3D").performClick()
            assertEquals(2, front)
            onNodeWithText("3D").assertIsSelected()
            drag(Offset(205f, 18f), Offset(240f, 60f))
            assertEquals(listOf("drag"), said)
        }
    }

    @Test
    fun aPagesColumnIs640WideAndThatOfCommands760() {
        val setting = Setting("Fog", row = { Box(Modifier.testTag("row").fillMaxWidth().height(28.dp)) })
        var page by mutableStateOf(SettingsPage("View", "View", DittoIcons.Tune, listOf(SettingsSection("Look", listOf(setting)))))
        shown({ Box(Modifier.requiredWidth(1000.dp)) { SettingsPageBody(page) } }) {
            fun wide() = onNodeWithTag("row").getUnclippedBoundsInRoot().let { it.right - it.left }
            assertEquals(640.dp, wide())
            page = SettingsPage("Keys", "Keys", DittoIcons.Tune, listOf(SettingsSection("Text", listOf(setting))), top = { Text("Keys by") })
            waitForIdle()
            assertEquals(760.dp, wide())
        }
    }

    // Three names this short make tabs of the least width, 96.
    @Test
    fun aTabIsDraggedAlongTheBarOrOffIt() {
        shown({ Tabs(tabs()) }) {
            drag(Offset(30f, 20f), Offset(230f, 20f))
            drag(Offset(30f, 20f), Offset(60f, 20f))
            drag(Offset(130f, 20f), Offset(130f, 60f))
            drag(Offset(130f, 20f), Offset(130f, 90f))
            assertEquals(listOf("Alpha to 2", "front Beta", "front Beta", "Beta off"), said)
        }
    }

    @Test
    fun aTabIsInFrontAsTheMousePressesItAndOnce() {
        var front by mutableStateOf("Alpha")
        shown({ Tabs(tabs().let { TabSet(it.tabs, front, { key -> said += "front $key"; front = key as String }) }) }) {
            onNodeWithText("Gamma").performTouchInput { down(center) }
            waitForIdle()
            assertEquals(emptyList(), said, "a finger chooses as it lifts")
            onNodeWithText("Gamma").performTouchInput { up() }
            waitForIdle()
            assertEquals(listOf("front Gamma"), said)
            said.clear()
            onNodeWithText("Beta").performMouseInput { moveTo(center); press() }
            waitForIdle()
            assertEquals(listOf("front Beta"), said)
            onNodeWithText("Beta").performMouseInput { release() }
            waitForIdle()
            assertEquals(listOf("front Beta"), said)
            onNodeWithText("Alpha").performMouseInput { moveTo(center) }
            onNodeWithContentDescription("Close Alpha").performMouseInput { click() }
            waitForIdle()
            assertEquals(listOf("front Beta", "close Alpha"), said, "its cross only closes it")
        }
    }

    @Test
    fun aTabClosesByItsCrossTheMiddleButtonAndItsMenu() {
        shown({ Tabs(tabs()) }) {
            onNodeWithContentDescription("Close Alpha").performClick()
            onNodeWithTag("room").performMouseInput { click(Offset(120f, 20f), MouseButton.Tertiary) }
            onNodeWithText("Beta").performMouseInput { rightClick() }
            onNodeWithText("Close to the right").performClick()
            assertEquals(listOf("close Alpha", "close Beta", "close Gamma"), said)
        }
    }

    @Test
    fun aDoublePressKeepsAPassingTab() {
        shown({ Tabs(tabs(passing = true)) }) {
            onNodeWithText("Beta").performMouseInput { doubleClick() }
            assertTrue("keep Beta" in said && "front Beta" in said, "$said")
        }
    }

    @Test
    fun tabsShareTheirRoomTheWidestGivingFirst() {
        val natural = listOf(38.dp, 100.dp, 220.dp, 160.dp)
        val fixed = listOf(true, false, false, false)
        assertEquals(natural, shared(fixed, natural, 600.dp))
        assertEquals(listOf(38.dp, 100.dp, 150.dp, 150.dp), shared(fixed, natural, 438.dp))
        assertEquals(listOf(38.dp, 96.dp, 96.dp, 96.dp), shared(fixed, natural, 200.dp))
    }

    @Test
    fun ctrlTabGoesBackByLastUse() {
        val turns = TabTurns()
        val open = listOf<Any>("a", "b", "c")
        open.forEach(turns::front)
        assertEquals("b", turns.step(open, back = false))
        assertEquals("a", turns.step(open, back = false))
        turns.settle()
        assertEquals("c", turns.step(open, back = false))
        turns.settle()
        assertEquals("a", turns.step(open - "b", back = false))
    }

    private inner class Window : TitleWindow {
        override val maximised = false
        override fun minimise() = Unit
        override fun toggleMaximised() { said += "large" }
        override fun close() { said += "close" }
        override fun startMove() { said += "move" }
    }

    @Test
    fun theTitleBarMovesTheWindowAndGivesUpItsNameThenItsSearch() {
        var wide by mutableStateOf(1000.dp)
        shown({ Box(Modifier.width(wide)) { TitleBar("ditto", mark = rememberVectorPainter(DittoIcons.Home), window = remember { Window() }, tabs = tabs(), onSearch = { said += "search" }) } }) {
            onNodeWithText("ditto").assertIsDisplayed()
            drag(Offset(450f, 20f), Offset(480f, 30f))
            onNodeWithTag("room").performMouseInput { doubleClick(Offset(450f, 20f)) }
            onNodeWithContentDescription("Close").performClick()
            assertEquals(listOf("move", "large", "close"), said)
            wide = 830.dp
            waitForIdle()
            onNodeWithText("ditto").assertDoesNotExist()
            onNodeWithText("Search").assertIsDisplayed()
            wide = 600.dp
            waitForIdle()
            onNodeWithText("Search").assertDoesNotExist()
            onNodeWithContentDescription("Search").assertIsDisplayed()
        }
    }

    /** Where the system shows its own places over the maximise button, it is told where that is, and the button's name stays away from under them. */
    @Test
    fun theTitleBarTellsWhereItsMaximiseButtonIs() {
        val told = mutableListOf<Rect?>()
        var there by mutableStateOf(true)
        val window = object : TitleWindow by Window() {
            override val offersPlaces = true
            override fun maximiseButtonAt(area: Rect?) { told += area }
        }
        shown({ Box(Modifier.width(800.dp)) { if (there) TitleBar("ditto", window = window) } }) {
            val button = onNodeWithContentDescription("Maximise").fetchSemanticsNode().boundsInWindow
            assertTrue(told.last()!!.contains(button.center) && told.last()!!.width == window.buttonWidth.value, "$told, $button")
            onNodeWithContentDescription("Maximise").performClick()
            assertEquals(listOf("large"), said)
            there = false
            waitForIdle()
            assertEquals(null, told.last())
        }
    }

    /** A program that still opens what the window shows leaves the window its own to move, put away and close. */
    @Test
    fun whileTheProgramWaitsOnlyTheWindowsButtonsActAndAnyPressMovesIt() {
        var waiting by mutableStateOf(true)
        shown({ TitleBar(AnnotatedString("ditto"), window = remember { Window() }, menu = { emptyList() }, tabs = tabs(), waiting = waiting) }) {
            onNodeWithText("Alpha").performClick()
            onNodeWithText("Beta").performMouseInput { advanceEventTime(2000); click() }
            assertEquals(emptyList(), said)
            val tab = onNodeWithText("Beta").getUnclippedBoundsInRoot()
            // Long after, or it would be the second of a double press.
            mainClock.advanceTimeBy(2000)
            drag(Offset(tab.left.value + 5f, 20f), Offset(tab.left.value + 65f, 20f))
            onNodeWithContentDescription("Close").performClick()
            assertEquals(listOf("move", "close"), said)
            waiting = false
            waitForIdle()
            onNodeWithText("Beta").performClick()
            assertEquals("front Beta", said.last())
        }
    }

    @Test
    fun aFixedTabKeepsItsPlaceAndNoneIsDraggedPastIt() {
        val set = TabSet(
            listOf("World", "Alpha", "Beta").map { DocumentTab(it, it, DittoIcons.ViewInAr, fixed = it == "World") }, "Alpha",
            {}, { key, to -> said += "$key to $to" }, places = TabPlaces(),
        )
        shown({ Tabs(set) }) {
            drag(Offset(30f, 20f), Offset(230f, 20f))
            drag(Offset(240f, 20f), Offset(10f, 20f))
            assertEquals(listOf("Beta to 1"), said)
            assertEquals(listOf(0, 1, 3), listOf(10f, 60f, 400f).map(set.places!!::indexAt))
            assertEquals(Rect(0f, 0f, set.places.area!!.right, 40f), set.places.area)
            assertEquals(listOf("World", "Alpha", null), listOf(Offset(10f, 20f), Offset(160f, 20f), Offset(10f, 60f)).map(set.places::tabAt))
        }
    }

    /** A tab that shows its icon alone is still named to a screen reader and in its tooltip, and as narrow whether saved or not. */
    @Test
    fun aTabOfAnIconAlone() {
        var unsaved by mutableStateOf(false)
        shown({ Tabs(TabSet(listOf(DocumentTab("g", "Game", DittoIcons.ViewInAr, unsaved = unsaved, iconOnly = true), DocumentTab("l", "Level", DittoIcons.ViewInAr, iconOnly = true) { said += "close" }), "l", { said += "front $it" })) }) {
            onNodeWithText("Game").assertDoesNotExist()
            onNodeWithContentDescription("Game").performMouseInput { click() }
            onNodeWithContentDescription("Close Level").performClick()
            assertEquals(listOf("front g", "close"), said)
            val at = onNodeWithContentDescription("Level").getUnclippedBoundsInRoot().left
            unsaved = true
            waitForIdle()
            assertEquals(at, onNodeWithContentDescription("Level").getUnclippedBoundsInRoot().left)
        }
        assertEquals("Game", DocumentTab("g", "Game", DittoIcons.ViewInAr, iconOnly = true).tip())
        assertEquals("a/Game.scene", DocumentTab("g", "Game", DittoIcons.ViewInAr, path = "a/Game.scene", iconOnly = true).tip())
        assertEquals("Game\nCtrl+1", DocumentTab("g", "Game", DittoIcons.ViewInAr, about = "Ctrl+1", iconOnly = true).tip())
    }

    /** Of the same part as the others, right before the first of them, and there however narrow they get. */
    @Test
    fun homeIsATabBeforeTheOthers() {
        var home by mutableStateOf(false)
        var wide by mutableStateOf(1000.dp)
        shown({
            Box(Modifier.width(wide)) {
                TitleBar(AnnotatedString("ditto"), menu = { emptyList() }, onHome = { said += "home" }, atHome = home, tabs = TabSet(tabs().tabs, if (home) null else "Alpha", { said += "front $it" }))
            }
        }) {
            val tab = onNode(hasContentDescription("Start") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            tab.assertIsNotSelected()
            val at = tab.getBoundsInRoot()
            assertEquals(listOf(40.dp, 0.dp, 40.dp), listOf(at.right - at.left, at.top, at.bottom))
            assertEquals(at.right, onNodeWithText("Alpha").getUnclippedBoundsInRoot().left)
            tab.performMouseInput { rightClick() }
            onAllNodes(isPopup()).assertCountEquals(0)
            tab.performClick()
            drag(Offset(at.left.value + 20f, 20f), Offset(at.left.value + 300f, 20f))
            assertEquals("home", said.distinct().single())
            home = true
            wide = 300.dp
            waitForIdle()
            tab.assertIsSelected()
            onNodeWithText("Alpha").assertIsNotSelected()
            onNodeWithText("Gamma").performScrollTo()
            tab.assertIsDisplayed()
        }
    }

    @Test
    fun aHistoryRunsEveryStepDownToTheOnePressed() {
        shown({ TitleBar("ditto", history = History(listOf("Fillet", "Extrude", "Sketch"), emptyList(), onUndo = { said += "undo $it" }, onRedo = {})) }) {
            onNodeWithContentDescription("Undo history").performClick()
            onNodeWithText("Extrude").performClick()
            assertEquals(listOf("undo 2"), said)
        }
    }

    @Test
    fun aNarrowWindowListsItsDocumentsUnderTheNameOfTheOneInFront() {
        var open by mutableStateOf(listOf("Gearbox", "Hinge"))
        shown({
            DittoTheme(Scheme.Dark, touch = true, reduceMotion = true) {
                Column(Modifier.width(390.dp).height(600.dp)) {
                    TitleBar(
                        "ditto", menu = { listOf(MenuItem("Save") { said += "save" }) }, onHome = { said += "home" }, onSearch = { said += "search" },
                        tabs = TabSet(open.map { DocumentTab(it, it, DittoIcons.ViewInAr) { open = open - it } }, "Gearbox", { said += "front $it" }, onAdd = { said += "new" }),
                    )
                    Box(Modifier.weight(1f))
                    BottomBar(History(listOf("Fillet", "Extrude", "Sketch"), emptyList(), onUndo = { said += "undo $it" }, onRedo = {}))
                }
            }
        }) {
            onNodeWithText("ditto").assertDoesNotExist()
            onNodeWithContentDescription("Open documents").performClick()
            onNodeWithContentDescription("Close Hinge").performClick()
            assertEquals(listOf("Gearbox"), open)
            onNodeWithText("New").performClick()
            onNodeWithContentDescription("Close Gearbox").assertDoesNotExist()
            onNodeWithContentDescription("Menu").performClick()
            onNodeWithText("Start").performClick()
            onNodeWithContentDescription("Undo Fillet").performClick()
            onNodeWithContentDescription("Undo Fillet").performTouchInput { longClick() }
            onNodeWithText("Extrude").performClick()
            assertEquals(listOf("new", "home", "undo 1", "undo 2"), said)
        }
    }

    @Test
    fun theButtonAfterTheTabsStandsTheSameWithNoneOpen() {
        var open by mutableStateOf(emptyList<String>())
        shown({ Tabs(TabSet(open.map { DocumentTab(it, it, DittoIcons.ViewInAr) }, null, {}, onAdd = {}), Modifier.width(600.dp)) }) {
            fun add() = onNodeWithContentDescription("New tab").getUnclippedBoundsInRoot()
            assertEquals(4.dp to 36.dp, add().top to add().bottom)
            open = listOf("Gearbox")
            waitForIdle()
            assertEquals(4.dp to 36.dp, add().top to add().bottom)
        }
    }

    @Test
    fun aSplitIsDraggedFoldsAndGoesBack() {
        val place = SplitPlace(300f)
        shown({ Split(place, first = { Text("one") }, second = { Text("two") }) }) {
            drag(Offset(303f, 100f), Offset(403f, 100f))
            assertEquals(400f, place.size, 0.5f)
            drag(Offset(401f, 100f), Offset(180f, 100f))
            assertEquals(220f, place.size, 0.5f)
            drag(Offset(221f, 100f), Offset(50f, 100f))
            assertTrue(place.folded)
            onNodeWithText("one").assertDoesNotExist()
            assertEquals(true, SplitPlace(300f, saved = place.saved).folded)
            drag(Offset(1f, 100f), Offset(251f, 100f))
            assertEquals(250f, place.size, 0.5f)
            mainClock.advanceTimeBy(1000)
            onNodeWithTag("room").performMouseInput { doubleClick(Offset(251f, 100f)) }
            waitForIdle()
            assertEquals(300f, place.size, 0.5f)
        }
    }

    @Test
    fun anEdgeThatIsALineIsOneWideAndTakesThePointerBesideIt() {
        val place = SplitPlace(300f)
        shown({ Split(place, line = true, first = { Text("one") }, second = { Box(Modifier.fillMaxSize().testTag("second")) }) }) {
            assertEquals(301f, onNodeWithTag("second").fetchSemanticsNode().boundsInRoot.left, 0.5f)
            drag(Offset(303f, 100f), Offset(403f, 100f))
            assertEquals(400f, place.size, 0.5f)
        }
    }

    @Test
    fun aNoticeOfWorkUnderWayIsNoWiderThanItsPlaceOnThePage() {
        shown({ Box(Modifier.fillMaxSize()) { NoticeBar("Exporting", Modifier.testTag("notice"), progress = Progress(0.5f)) } }) {
            assertEquals(460f, onNodeWithTag("notice").fetchSemanticsNode().boundsInRoot.width, 0.5f)
        }
    }

    @Test
    fun placesAreReachedByTheirNumbers() {
        val places = listOf(NavPlace("a", "Keymap", DittoIcons.Keyboard), NavPlace("b", "Lighting", DittoIcons.Tune))
        var at by mutableStateOf<Any>("a")
        shown({ NavPages(places, at, { at = it }) { key -> Text("page $key", Modifier.fillMaxSize()) } }) {
            onNodeWithText("Keymap").requestFocus()
            onNodeWithText("Keymap").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Two) } }
            onNodeWithText("page b").assertIsDisplayed()
        }
    }

    @Test
    fun theMiddleOfALongPathBecomesAMenu() {
        val path = listOf("Assembly", "Bearing block", "Base plate", "Outline").map { Crumb(it) { said += it } }
        shown({ Breadcrumbs(path, Modifier.width(190.dp)) }) {
            onNodeWithText("Base plate").assertDoesNotExist()
            onNodeWithText("…").performClick()
            onNodeWithText("Base plate").performClick()
            assertEquals(listOf("Base plate"), said)
        }
    }

    @Test
    fun theSearchOfPreferencesFindsRowsOfEveryPage() {
        fun page(key: String, vararg settings: Setting) = SettingsPage(key, key, DittoIcons.Tune, listOf(SettingsSection("Section of $key", settings.toList())))
        val pages = listOf(page("General", Setting("Language") {}), page("View", Setting("Fog", others = listOf("mist")) {}))
        shown({ Preferences(pages, "General", { said += it }) }) {
            onNodeWithText("Language").assertIsDisplayed()
            onNode(hasSetTextAction()).performTextInput("mist")
            waitForIdle()
            onNodeWithText("Fog").assertIsDisplayed()
            onNodeWithText("Language").assertDoesNotExist()
            onNodeWithText("General").performClick()
            assertEquals(listOf("General"), said)
        }
    }

    /** The words sought stand first, whatever page they are on, and a name that only has their letters last. */
    @Test
    fun theSearchOfPreferencesHasTheWordsItselfFirst() {
        fun page(key: String, vararg names: String) = SettingsPage(key, key, DittoIcons.Tune, listOf(SettingsSection("Section of $key", names.map { Setting(it) {} })))
        val pages = listOf(
            page("Keyboard", "Select to the document start"), page("Look", "Panels", "Subthemes", "Themed icons"),
            page("Code", "Import a theme", "Font"), SettingsPage("Help", "Help", DittoIcons.Tune, listOf(SettingsSection("", listOf(Setting("Colours", about = "Of the theme") {})))),
        )
        shown({ Preferences(pages, "Keyboard", {}, query = "Theme ") }) {
            val tops = listOf("Import a theme", "Themed icons", "Subthemes", "Colours", "Select to the document start").map { onNodeWithText(it).getUnclippedBoundsInRoot().top }
            assertEquals(tops.sorted(), tops)
            onNodeWithText("Font").assertDoesNotExist()
            onNodeWithText("Panels").assertDoesNotExist()
        }
    }

    /** The bar of a long list of pages has a lane beside the rows: the lit one ends before it, as wide as with no bar. */
    @Test
    fun theBarOfTheListOfPreferencesStandsBesideItsRows() {
        val pages = List(40) { SettingsPage("page $it", "Page $it", DittoIcons.Tune, listOf(SettingsSection("", listOf(Setting("Setting $it") {})))) }
        shown({ Preferences(pages, "page 0", {}) }) {
            val row = onAllNodesWithText("Page 0")[0].getUnclippedBoundsInRoot()
            assertEquals(208.dp, row.right, "the lit row's end")
            fun offset() = onNodeWithText("Page 39").getUnclippedBoundsInRoot().top
            val before = offset()
            // Its lane takes the press, at the list's edge, and goes there.
            onNodeWithTag("room").performMouseInput { click(Offset(214f, 600f)) }
            waitForIdle()
            assertTrue(offset() < before - 100.dp, "${offset()} from $before")
        }
    }

    @Test
    fun theListOfPreferencesMarksTheSectionOfTheFocusedControlAndHoldsPagesUnderPages() {
        fun section(name: String) = SettingsSection(name, listOf(Setting("$name path") { Field("", {}, name, Modifier.testTag("$name field")) }))
        val under = SettingsPage("Kotlin", "Kotlin", DittoIcons.Tune, content = { Text("All of Kotlin", it) }, about = "What Kotlin does")
        val pages = listOf(SettingsPage("Code", "Code", DittoIcons.Tune, listOf(section("Files"), section("Lines")), pages = listOf(under)))
        var open by mutableStateOf("Code")
        shown({ Preferences(pages, open, { open = it }) }) {
            // In the list and over its rows.
            onAllNodesWithText("Lines").assertCountEquals(2)
            onAllNodesWithText("Files")[0].assertIsSelected()
            onNodeWithTag("Lines field").performClick()
            waitForIdle()
            onAllNodesWithText("Lines")[0].assertIsSelected()
            onNodeWithText("Kotlin").performClick()
            waitForIdle()
            onNodeWithText("All of Kotlin").assertIsDisplayed()
            // The sections fold as another page opens.
            onNodeWithText("Files").assertDoesNotExist()
            // A page with a layout of its own is found by its name, and opened.
            open = "Code"
            waitForIdle()
            onNodeWithContentDescription("Search settings").performTextInput("kotlin")
            waitForIdle()
            onAllNodesWithText("Kotlin")[1].performClick()
            waitForIdle()
            assertEquals("Kotlin", open)
        }
    }

    @Test
    fun underSixHundredWideTheListOfPreferencesComesFirst() {
        fun page(key: String) = SettingsPage(key, key, DittoIcons.Tune, listOf(SettingsSection("Section of $key", listOf(
            Setting("Fog of $key") { Switch(false, {}, "Fog") }, Setting("Path of $key") { Field("", {}, "Path", Modifier.asSettingWide().testTag("path")) },
        ))), onReset = { said += "reset $key" }, changed = true)
        var open by mutableStateOf("General")
        shown({ Box(Modifier.requiredWidth(390.dp)) { Preferences(listOf(page("General"), page("Look"), page("Code")), open, { open = it }) } }) {
            onNodeWithText("Fog of General").assertDoesNotExist()
            onNodeWithText("Look").performClick()
            waitForIdle()
            assertEquals("Look", open)
            onNodeWithText("Code").assertDoesNotExist()
            val name = onNodeWithText("Fog of Look").getUnclippedBoundsInRoot()
            val switch = onNodeWithContentDescription("Fog").getUnclippedBoundsInRoot()
            assertTrue(switch.left > name.right && switch.top < name.bottom, "A switch ends its name's line: $name, $switch")
            val path = onNodeWithTag("path").getUnclippedBoundsInRoot()
            assertTrue(path.top >= onNodeWithText("Path of Look").getUnclippedBoundsInRoot().bottom && path.right == switch.right, "A field has the width below its name: $path")
            onNodeWithText("Restore defaults").performClick()
            assertEquals(listOf("reset Look"), said)
            onNodeWithContentDescription("Back").performClick()
            waitForIdle()
            onNodeWithText("Code").assertIsDisplayed()
            // Asked for from elsewhere, a page shows at once.
            open = "Code"
            waitForIdle()
            onNodeWithText("Fog of Code").assertIsDisplayed()
        }
    }

    /** Under the last row at the column's left, at the end of what scrolls, and only while there is something to put back. */
    @Test
    fun whatPutsAPageBackStandsAtItsEnd() {
        var wide by mutableStateOf(1000.dp)
        var changed by mutableStateOf(true)
        fun page() = SettingsPage(
            "View", "View page", DittoIcons.Tune,
            listOf(SettingsSection("", listOf(Setting("Fog") { Box(Modifier.fillMaxWidth().height(3000.dp)) })), SettingsSection("Shading", listOf(Setting("Grid") { Box(Modifier.testTag("last").fillMaxWidth().height(32.dp)) }))),
            onReset = { said += "reset" }, changed = changed,
        )
        shown({ Box(Modifier.requiredWidth(wide)) { Preferences(listOf(page()), "View", {}, listed = false) } }) {
            fun place(high: Dp) {
                val button = onNodeWithText("Restore defaults").getUnclippedBoundsInRoot()
                val name = onNodeWithText("Grid").getUnclippedBoundsInRoot()
                val last = onNodeWithTag("last").getUnclippedBoundsInRoot()
                // The icon stands 14 inside the button.
                assertEquals(listOf(last.bottom + 16.dp, name.left - 14.dp), listOf(button.top, button.left))
                assertEquals(high, button.bottom - button.top)
            }
            place(32.dp)
            onNodeWithText("Restore defaults").assertIsNotDisplayed()
            onNodeWithText("Restore defaults").performScrollTo().performClick()
            assertEquals(listOf("reset"), said)
            wide = 500.dp
            waitForIdle()
            place(48.dp)
            changed = false
            waitForIdle()
            onNodeWithText("Restore defaults").assertDoesNotExist()
        }
    }

    @Test
    fun aSwitchLinesUpWithTheTextOfFields() {
        val rows = listOf<Pair<String, @Composable RowScope.() -> Unit>>(
            "Path" to { Field("", {}, "Path", Modifier.testTag("Path")) },
            "Fog" to { Switch(true, {}, "Fog", Modifier.testTag("Fog")) },
            "Grid" to { Checkbox(true, {}, "Grid", Modifier.testTag("Grid")) },
            "Detail" to { Field("", {}, "Detail", Modifier.width(100.dp)); Switch(true, {}, "Detail on", Modifier.testTag("Detail")) },
        )
        val page = SettingsPage("View", "View", DittoIcons.Tune, listOf(SettingsSection("", rows.map { (name, value) -> Setting(name, value = value) })))
        shown({ Preferences(listOf(page), "View", {}) }) {
            fun left(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot().left
            val edge = left("Path")
            assertEquals(listOf(8.dp, 8.dp, 106.dp), listOf("Fog", "Grid", "Detail").map { left(it) - edge })
        }
    }

    @Test
    fun aSectionsNoteStandsBetweenItsHeadingAndItsSettings() {
        val page = SettingsPage("Mouse", "Mouse", DittoIcons.Rotation3d, listOf(SettingsSection("Buttons", listOf(Setting("Menu") {}), note = "Press one to set it.") { Text("More of them") }, SettingsSection("Speed")))
        shown({ Preferences(listOf(page), "Mouse", {}) }) {
            val parts = listOf("Press one to set it.", "Menu", "More of them").map { onNodeWithText(it).getUnclippedBoundsInRoot() }
            val heading = onAllNodesWithText("Buttons")[1].getUnclippedBoundsInRoot()
            assertEquals(heading.left, parts[0].left)
            (listOf(heading) + parts).zipWithNext { over, under -> assertTrue(over.bottom <= under.top) }
        }
    }

    @Test
    fun aPageBeginsWithSettingsWithoutANameAndAHeadingHoldsAnAction() {
        fun page(vararg sections: SettingsSection) = SettingsPage("View", "View page", DittoIcons.Tune, sections.toList(), onReset = { said += "reset" }, changed = true)
        val fog = Setting("Fog") {}
        val plain = page(SettingsSection("", listOf(fog)), SettingsSection("Shading", listOf(Setting("Grid") {})))
        var shown by mutableStateOf(plain)
        shown({ Preferences(listOf(shown), "View", {}) }) {
            // Its name stands in the list alone, and what follows the unnamed settings is lit.
            onAllNodesWithText("View page").assertCountEquals(1)
            onAllNodesWithText("Shading")[0].assertIsSelected()

            shown = page(SettingsSection("Bar", listOf(fog), action = { Button("Add one", { said += "add" }) }), SettingsSection("Menu"))
            waitForIdle()
            onNodeWithText("Add one").performClick()
            onNodeWithText("Restore defaults").performClick()
            assertEquals(listOf("add", "reset"), said)
        }
    }

    @Test
    fun aPageOfCommandsKeepsItsOwnTopAndNamesEachGroupOnce() {
        fun command(name: String, group: String = "") = Setting(name, group = group, row = { Text(name) })
        val page = SettingsPage(
            "Keys", "Keys", DittoIcons.Tune, listOf(SettingsSection("Text", listOf(command("Find"), command("Bold", "The bar"), command("Italic", "The bar")), list = true)),
            onReset = { said += "reset" }, changed = true, top = { Text("Keys by") },
        )
        shown({ SettingsPageBody(page) }) {
            onNodeWithText("The bar").assertIsDisplayed()
            onNodeWithText("Restore defaults").performClick()
            assertEquals(listOf("reset"), said)
        }
    }

    @Test
    fun whatScrollsUnderAPagesTopFadesOutALittleBelowIt() {
        val long = Setting("Long", row = { Box(Modifier.fillMaxWidth().height(3000.dp).background(Color.Red)) })
        val page = SettingsPage("Keys", "Keys", DittoIcons.Tune, listOf(SettingsSection("Text", listOf(long))), top = { Box(Modifier.fillMaxWidth().height(40.dp).background(Color.Blue)) })
        shown({ SettingsPageBody(page, Modifier.background(Color.Black)) }) {
            fun red(y: Int) = onNodeWithTag("room").captureToImage().toPixelMap()[300, y].red
            onNodeWithTag("room").performMouseInput {
                moveTo(Offset(300f, 400f))
                scroll(20f)
            }
            waitForIdle()
            // The top ends at 60. 8 of the window's ground, then 16 in which the red comes, then all of it.
            assertTrue(red(58) < 0.05f && red(64) < 0.2f, "a gap under the top")
            val coming = listOf(68, 72, 76, 80, 84).map(::red)
            assertEquals(coming.sorted(), coming, "more red the further down")
            assertTrue(coming.first() < 0.2f && coming[2] in 0.3f..0.8f, "from none: $coming")
            assertEquals(1f, red(86))
        }
    }

    @Test
    fun typingOnTheStartPageFiltersAndEnterOpens() {
        val recent = listOf("Flange", "Hinge pin").map { name -> RecentDocument(name, "/work/$name", onOpen = { said += name }) {} }
        shown({ StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, emptyList(), Modifier.testTag("page")) }) {
            onNodeWithTag("page").performKeyInput {
                pressKey(Key.H)
                pressKey(Key.I)
            }
            waitForIdle()
            onNodeWithText("Flange").assertDoesNotExist()
            onNodeWithTag("page").performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("Hinge pin"), said)
        }
    }

    @Test
    fun groupsOfPresetsStandSideBySideUnderOneName() {
        val groups by lazy { listOf("Pages" to listOf("Page"), "Labels" to listOf("Address labels", "Stickers")).map { (name, presets) -> PresetGroup(name, presets.map { Preset(it, Diagrams.Page) {} }) } }
        shown({ Box(Modifier.requiredWidth(1000.dp)) { StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), emptyList(), groups, presetsName = "New from a preset") } }) {
            onNodeWithText("New from a preset").assertExists()
            assertEquals(onNodeWithText("Pages").getBoundsInRoot().top, onNodeWithText("Labels").getBoundsInRoot().top)
        }
    }

    @Test
    fun theTilesAndTheFootGiveWayToAPanelBesideThem() {
        var width by mutableStateOf(1000.dp)
        val presets by lazy { listOf(PresetGroup("Boxes", List(9) { Preset("Box $it", Diagrams.Mailer, badge = DittoIcons.Extension) {} })) }
        shown({
            Box(Modifier.requiredWidth(width).height(700.dp)) {
                StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), emptyList(), presets, foot = "1.2.3", beside = { Box(Modifier.size(308.dp, 600.dp).testTag("panel")) })
            }
        }) {
            fun bounds(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot()
            fun toEnd(x: Float) {
                onNodeWithTag("room").performMouseInput { moveTo(Offset(x, 400f)); scroll(100f) }
                waitForIdle()
            }
            for (wide in listOf(1000.dp, 640.dp)) {
                width = wide
                waitForIdle()
                val panel = onNodeWithTag("panel").getUnclippedBoundsInRoot()
                val tiles = List(9) { bounds("Box $it") }
                assertTrue(tiles.all { it.right <= panel.left } && tiles.map { it.top }.toSet().size > 1, "$tiles beside $panel")
                // The foot is there once the page is scrolled to its end, never over a tile.
                onNodeWithText("1.2.3").assertDoesNotExist()
                toEnd(if (wide == 640.dp) 60f else 420f)
                assertTrue(bounds("1.2.3").right <= panel.left)
            }
            // With no room for even one document beside it, it lies over the page.
            width = 500.dp
            waitForIdle()
            toEnd(60f)
            assertTrue(bounds("1.2.3").right > onNodeWithTag("panel").getUnclippedBoundsInRoot().left)
        }
    }

    @Test
    fun factsOnTheViewGiveWayToTheActionBar() {
        var width by mutableStateOf(1000.dp)
        var tools by mutableStateOf(6)
        val place = BarPlace()
        shown({
            Box(Modifier.requiredWidth(width).height(400.dp)) {
                StatusLine(listOf(Fact("No problems", state = Tone.Good), Fact("Nothing selected")), listOf(Fact("A4 210 × 297 mm"), Fact("87%")), Modifier.align(Alignment.BottomStart), onView = true, bar = place)
                ActionBar(listOf(List(tools) { Tool("Tool $it", DittoIcons.Add) {} }), place)
            }
        }) {
            fun seen() = listOf("No problems", "Nothing selected", "A4 210 × 297 mm", "87%").filter { onAllNodesWithText(it).fetchSemanticsNodes().any { node -> node.layoutInfo.isPlaced } }
            assertEquals(4, seen().size)
            width = 600.dp
            waitForIdle()
            val left = seen()
            assertTrue(left.size in 1..3 && left.first() == "No problems", "$left")
            assertTrue(onNodeWithText(left.last()).getUnclippedBoundsInRoot().right < onNodeWithContentDescription("Tool 0").getUnclippedBoundsInRoot().left)
            // With the bar gone, or at another edge, all of them are back.
            tools = 0
            waitForIdle()
            assertEquals(4, seen().size)
            tools = 6
            place.at = BarPlace.At.Top
            waitForIdle()
            assertEquals(4, seen().size)
        }
    }

    /** In a narrow view the state is cut before the bar and never goes, what runs keeps its place, and a number is never cut. */
    @Test
    fun aLongStateIsCutBeforeTheActionBar() {
        val problem = "1 problem: the fillet is larger than the edge beside it allows"
        val chosen = "Face of Extrude 1, 24 by 18 mm"
        var width by mutableStateOf(1600.dp)
        var state by mutableStateOf("Evaluated in 12 ms")
        shown({
            val place = remember { BarPlace() }
            Box(Modifier.requiredWidth(width).height(400.dp)) {
                StatusLine(
                    listOf(Fact(state, state = Tone.Failed), Fact(chosen)), listOf(Fact("87%")), Modifier.align(Alignment.BottomStart).testTag("status"), onView = true, bar = place,
                    jobs = { Box(Modifier.size(20.dp).testTag("runs")) },
                )
                ActionBar(listOf(List(8) { Tool("Tool $it", DittoIcons.Add) {} }), place)
            }
        }) {
            fun placed(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }
            fun right(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot().right
            fun bar() = onNodeWithContentDescription("Tool 0").getUnclippedBoundsInRoot().left
            assertTrue(placed(state) && placed(chosen) && placed("87%"))
            val whole = onNodeWithText(chosen).getUnclippedBoundsInRoot().let { it.right - it.left }
            // What is chosen is cut first, and the zoom is left out whole.
            width = 900.dp
            waitForIdle()
            assertTrue(placed(state) && placed(chosen) && !placed("87%"))
            assertTrue(onNodeWithText(chosen).getUnclippedBoundsInRoot().let { it.right - it.left } < whole)
            assertTrue(right(chosen) < bar())
            // A long problem alone takes the room, and what runs still stands after it.
            state = problem
            waitForIdle()
            assertTrue(placed(problem) && !placed(chosen) && !placed("87%"))
            val runs = onNodeWithTag("runs").getUnclippedBoundsInRoot()
            assertTrue(right(problem) < runs.left && runs.right < bar(), "${right(problem)} $runs ${bar()}")
            // Narrower still, the state is there as long as there is any room.
            for (at in listOf(700.dp, 600.dp, 520.dp)) {
                width = at
                waitForIdle()
                assertTrue(placed(problem) && right(problem) < bar(), "at $at")
            }
        }
    }

    /** In a narrow view the eye stands above the bar it would lie on, its menu above it, and beside a bar that is upright. */
    @Test
    fun theEyeGivesWayToTheActionBar() {
        var width by mutableStateOf(1000.dp)
        val place = BarPlace()
        shown({
            Box(Modifier.requiredWidth(width).height(400.dp).testTag("view")) {
                ActionBar(listOf(List(8) { Tool("Tool $it", DittoIcons.Add) {} }), place, margins = PaddingValues(16.dp))
                ViewEye(Modifier.align(Alignment.BottomEnd).padding(16.dp), bar = place) { listOf(MenuItem("Grid")) }
            }
        }) {
            fun eye() = onNodeWithContentDescription("View").getUnclippedBoundsInRoot()
            fun tools() = List(8) { onNodeWithContentDescription("Tool $it").getUnclippedBoundsInRoot() }
            val view = { onNodeWithTag("view").getUnclippedBoundsInRoot() }
            val home = view().bottom - 16.dp
            assertEquals(home, eye().bottom)
            width = 420.dp
            waitForIdle()
            assertTrue(eye().bottom < tools().minOf { it.top }, "${eye()} ${tools()}")
            assertEquals(view().right - 16.dp, eye().right)
            onNodeWithContentDescription("View").performClick()
            waitForIdle()
            assertTrue(onNodeWithText("Grid").getUnclippedBoundsInRoot().bottom <= eye().top)
            onNodeWithText("Grid").performClick()
            // At another edge the bar leaves it its corner.
            place.at = BarPlace.At.Top
            waitForIdle()
            assertEquals(home, eye().bottom)
            place.at = BarPlace.At.Right
            waitForIdle()
            assertTrue(eye().right < tools().minOf { it.left }, "${eye()} ${tools()}")
            assertEquals(home, eye().bottom)
            width = 1000.dp
            place.at = BarPlace.At.Bottom
            waitForIdle()
            assertEquals(home, eye().bottom)
            assertEquals(view().right - 16.dp, eye().right)
        }
    }

    /** What does not fit on it is told of at the foot, on both its sides, by the arrow that scrolls on or by the bar. */
    @Test
    fun aStartPageShowsThatItScrolls() {
        for ((count, bar) in listOf(12 to false, 200 to true)) {
            var opened = 0
            val presets = List(count) { Preset("Preset $it", Diagrams.Mailer, modifier = Modifier.testTag("tile $it")) { opened++ } }
            shown({ Box(Modifier.requiredSize(900.dp, 500.dp).testTag("page")) { StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), emptyList(), listOf(PresetGroup("Boxes", presets))) } }) {
                val before = onNodeWithTag("tile 0", useUnmergedTree = true).getBoundsInRoot().top
                val at = if (bar) Offset(894f, 400f) else Offset(356f + (900f - 356f) / 2, 486f)
                onNodeWithTag("page").performMouseInput { click(at) }
                waitForIdle()
                assertTrue(onNodeWithTag("tile 0", useUnmergedTree = true).getBoundsInRoot().top < before, "$count presets scroll by what shows it")
                assertEquals(0, opened)
            }
        }
    }

    @Test
    fun aPresetIsFoundByTheLineUnderItsName() {
        // Its drawings need Compose, which the test starts.
        val presets by lazy { listOf("Mailer" to "FEFCO 0427", "Slotted box" to "FEFCO 0201").map { (name, line) -> Preset(name, Diagrams.Mailer, line = line) { said += name } } }
        shown({ StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), emptyList(), listOf(PresetGroup("Boxes", presets)), Modifier.testTag("page")) }) {
            onNodeWithText("FEFCO 0427").assertExists()
            onNodeWithTag("page").performKeyInput { listOf(Key.Zero, Key.Two, Key.Zero).forEach { pressKey(it) } }
            waitForIdle()
            onNodeWithText("Mailer").assertDoesNotExist()
            onNodeWithTag("page").performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("Slotted box"), said)
        }
    }

    @Test
    fun aPresetsModifierIsItsTiles() {
        shown({ StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), emptyList(), listOf(PresetGroup("Boxes", listOf(Preset("Mailer", Diagrams.Mailer, modifier = Modifier.testTag("tile")) {})))) }) {
            onNodeWithTag("tile").assertExists().assertWidthIsEqualTo(128.dp)
        }
    }

    @Test
    fun aPanelScrollsWhileFilesAreHeldNearItsEnd() {
        var at by mutableStateOf<Offset?>(null)
        val scroll = ScrollState(0)
        shown({ ScrollColumn(Modifier.size(200.dp, 300.dp), scroll) { Box(Modifier.scrollsNearEdges { at }.size(200.dp, 900.dp)) } }) {
            mainClock.autoAdvance = false
            fun held(where: Offset?) = scroll.value.let { before -> at = where; mainClock.advanceTimeBy(500); scroll.value - before }
            assertEquals(0, held(Offset(50f, 150f)), "in the middle it rests")
            assertTrue(held(Offset(50f, 290f)) > 0)
            assertEquals(0, held(null), "they left")
            assertEquals(0, held(Offset(500f, 290f)), "beside the panel")
            assertTrue(held(Offset(50f, 5f)) < 0)
        }
    }

    @Test
    fun aStartPageScrollsWhileFilesAreHeldNearItsEnd() {
        var at by mutableStateOf<Offset?>(null)
        val recent = (1..60).map { RecentDocument("Card $it", "", onOpen = {}) }
        shown({ Box(Modifier.size(900.dp, 500.dp)) { StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, emptyList(), carried = { at }) } }) {
            mainClock.autoAdvance = false
            fun top() = onNodeWithText("Card 1").fetchSemanticsNode().positionInRoot.y
            fun held(where: Offset?) = top().let { before -> at = where; mainClock.advanceTimeBy(500); before - top() }
            assertEquals(0f, held(Offset(600f, 250f)), "in the middle it rests")
            assertTrue(held(Offset(600f, 490f)) > 0)
            assertEquals(0f, held(null), "they left")
            assertEquals(0f, held(Offset(60f, 490f)), "over what it begins with, which fits")
            assertTrue(held(Offset(600f, 5f)) < 0)
        }
    }

    @Test
    fun aStartPageOfDirectoriesSaysWhereEachLiesAndSearchesOnceTyped() {
        val recent = listOf("compose-lib", "dittocad").map { name -> RecentDocument(name, "~/w/$name", onOpen = { said += name }) }
        shown({
            StartPage(
                "ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, emptyList(), Modifier.testTag("page"),
                recentName = "Opened lately", search = null, side = { Text("Version 1") }, below = { Text("New here?") },
            )
        }) {
            for (text in listOf("Opened lately", "~/w/dittocad", "Version 1", "New here?")) onNodeWithText(text).assertExists()
            onNodeWithTag("page").performKeyInput { pressKey(Key.C); pressKey(Key.O) }
            waitForIdle()
            onNodeWithText("co").assertExists()
            onNodeWithText("~/w/dittocad").assertDoesNotExist()
            onNodeWithText("compose-lib").performClick()
            assertEquals(listOf("compose-lib"), said)
        }
    }

    @Test
    fun aStartPageAsksForSomethingNewAboveWhatIsRecent() {
        val recent = listOf(
            RecentDocument("Valley", "/work/Valley", onOpen = { said += "open" }) {},
            RecentDocument("Test level", "/old/test", missing = true, onFind = { said += "find" }, onRemove = { said += "remove" }, onOpen = { said += "open lost" }) {},
        )
        shown({
            var name by remember { mutableStateOf("") }
            StartPage(
                "ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, listOf(PresetGroup("Examples", listOf(Preset("Racing", { Text("a real race") }) { said += "race" }))),
                form = { StartForm("New project", "Create project", { said += "make $name" }, { said += "cancel" }, ready = name.isNotEmpty()) { PropertyRow("Name") { Field(name, { name = it }, "Name", Modifier.testTag("name"), live = true) } } },
            )
        }) {
            assertTrue(onNodeWithText("New project").getBoundsInRoot().bottom < onNodeWithText("Valley").getBoundsInRoot().top)
            onNodeWithContentDescription("Name").performTextInput("m")
            onNodeWithContentDescription("Name").performKeyInput { pressKey(Key.Enter) }
            onNodeWithText("Missing: /old/test").assertExists()
            for (text in listOf("Test level", "Find it", "Remove", "a real race", "Cancel")) onNodeWithText(text).performClick()
            assertEquals(listOf("make m", "find", "remove", "race", "cancel"), said)
        }
    }

    /** Typed for something new, in the page's form, its panel or a card of the program's, letters look for nothing; elsewhere they do. */
    @Test
    fun whatIsTypedInAStartPagesFieldsIsNotSearchedFor() {
        for (place in listOf("form", "beside", "below", "side")) {
            var name by mutableStateOf("")
            val recent = listOf("compose-lib", "dittocad").map { RecentDocument(it, "~/w/$it", onOpen = {}) }
            val field: @Composable () -> Unit = { Field(name, { name = it }, "Name", Modifier.width(200.dp), live = true) }
            shown({
                Box(Modifier.requiredSize(1200.dp, 700.dp)) {
                    StartPage(
                        "ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, emptyList(), Modifier.testTag("page"),
                        form = if (place == "form") ({ StartForm("New project", "Create project", {}, {}) { PropertyRow("Name") { field() } } }) else null,
                        beside = if (place == "beside") field else null, below = if (place == "below") ({ field() }) else null, side = if (place == "side") ({ field() }) else null,
                    )
                }
            }) {
                onNodeWithContentDescription("Name").performClick()
                waitForIdle()
                onNodeWithContentDescription("Name").performKeyInput {
                    pressKey(Key.X)
                    pressKey(Key.Backspace)
                    pressKey(Key.X)
                    pressKey(Key.Y)
                }
                waitForIdle()
                for (document in listOf("compose-lib", "dittocad")) onNodeWithText(document).assertExists("$document, typed in $place")
            }
        }
    }

    @Test
    fun aNarrowStartPageIsOneColumnAndAWideOneTwo() {
        var width by mutableStateOf(600.dp)
        val recent = listOf(RecentDocument("Valley", "/work/Valley", onOpen = {}) {})
        shown({ Box(Modifier.requiredWidth(width).height(500.dp)) { StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), listOf(StartAction("New project", "", DittoIcons.Add) { said += "new" }), recent, emptyList()) } }) {
            val action = onNodeWithText("New project").getUnclippedBoundsInRoot()
            val heading = onNodeWithText("Recent").getUnclippedBoundsInRoot()
            assertTrue(heading.top > action.bottom, "$heading under $action")
            assertEquals(action.left, heading.left)
            width = 1000.dp
            waitForIdle()
            assertTrue(onNodeWithText("Recent").getUnclippedBoundsInRoot().left > onNodeWithText("New project").getUnclippedBoundsInRoot().right)
        }
    }

    @Test
    fun aStartActionShowsAllItSaysOfItself() {
        val about = "A .example file, which reads what stands in the directory it is in, or a package (.zip) saved with all of that in it, from any place on this computer."
        shown({ Box(Modifier.requiredWidth(1000.dp).height(500.dp)) { StartPage("ditto", "", rememberVectorPainter(DittoIcons.Home), listOf(StartAction("Open…", about, DittoIcons.FolderOpen, listOf("Ctrl", "O")) {}, StartAction("New", "Empty", DittoIcons.Add) {}), emptyList(), emptyList()) } }) {
            val lines = ArrayList<TextLayoutResult>()
            onNodeWithText(about, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(lines)
            assertTrue(lines.single().lineCount > 3, "it takes ${lines.single().lineCount} lines here")
            assertFalse(lines.single().hasVisualOverflow)
            // The row grows with it, and the next one stands under it.
            assertTrue(onNodeWithText("New").getUnclippedBoundsInRoot().top > onNodeWithText(about, useUnmergedTree = true).getUnclippedBoundsInRoot().bottom)
        }
    }

    @Test
    fun aPresetIsPressedByItsNameToo() {
        shown({ PictureTile("Laser", { said += "laser" }, line = "A saw") { Text("a wave") } }) {
            for (text in listOf("Laser", "A saw", "a wave")) onNodeWithText(text, useUnmergedTree = true).performClick()
            assertEquals(List(3) { "laser" }, said)
        }
    }

    @Test
    fun aStartPageScrollsToItsFormAsThatComes() {
        var width by mutableStateOf(1000.dp)
        var asks by mutableStateOf(false)
        val recent = List(40) { RecentDocument("Project $it", "/work/$it", onOpen = {}) {} }
        shown({
            Box(Modifier.requiredWidth(width).height(500.dp)) {
                StartPage(
                    "ditto", "", rememberVectorPainter(DittoIcons.Home), emptyList(), recent, emptyList(), Modifier.testTag("page"),
                    form = if (asks) ({ StartForm("New project", "Create project", {}, {}) { PropertyRow("Name") { Field("", {}, "Name") } } }) else null,
                )
            }
        }) {
            for (wide in listOf(1000.dp, 600.dp)) {
                width = wide
                waitForIdle()
                onNodeWithTag("page").performMouseInput { moveTo(Offset(this.width * 0.7f, 250f)); scroll(400f) }
                waitForIdle()
                assertTrue(onNodeWithText("Recent").getUnclippedBoundsInRoot().bottom < 0.dp, "scrolled down at $wide")
                asks = true
                waitForIdle()
                val form = onNodeWithText("New project").getUnclippedBoundsInRoot()
                assertTrue(form.top >= 0.dp && form.bottom < 200.dp, "$form at $wide")
                asks = false
                waitForIdle()
            }
        }
    }

    @Test
    fun theFirstRunIsAnsweredByAPressOnEitherPicture() {
        shown({ FirstRun({ said += it.name }, slick = {}, clicky = { ActionBar(listOf(listOf(Tool("Hide", DittoIcons.VisibilityOff) { said += "hide" })), remember { BarPlace() }) }) }) {
            onNodeWithText("Clicky").performMouseInput { click(Offset(195f, 115f)) }
            assertEquals(listOf("Clicky"), said)
        }
    }

    @Test
    fun everyDiagramIsDrawn() {
        val all = Diagrams::class.java.methods.filter { it.returnType == Diagram::class.java }
        assertEquals(53, all.map { it.invoke(Diagrams) }.size)
    }
}
