package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What dialogs, quick search and the date picker do with the keys and presses they get. */
@OptIn(ExperimentalTestApi::class)
class PopupsTest {
    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(900.dp, 700.dp)) { content() } } }
        test()
    }

    private val said = mutableListOf<String>()

    private fun items(vararg names: String) = names.map { name -> SearchItem(name) { said += name } }

    @Test
    fun aSearchedMenuRunsWhatIsFoundAndClearsBeforeItCloses() {
        val said = mutableListOf<String>()
        val all = listOf("Noise", "Oscillator", "Filter")
        shown({
            SearchMenu("Find a node", { said += "close" }, 300.dp) { typed ->
                listOf(MenuHeading("Nodes", "To add")) + all.filter { typed.lowercase() in it.lowercase() }.map { MenuItem(it) { said += it } }
            }
        }) {
            val field = onNodeWithContentDescription("Find a node")
            field.assertIsFocused()
            field.performTextInput("fil")
            // Before it is drawn: Enter takes what is typed.
            field.performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("close", "Filter"), said)
            field.performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertEquals(2, said.size)
            onNodeWithText("Noise").assertExists()
            field.performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Enter) }
            assertEquals("Oscillator", said.last())
            field.performKeyInput { pressKey(Key.Escape) }
            assertEquals("close", said.last())
        }
    }

    @Test
    fun aSearchedMenuOpensWithItsFirstEntryLitButNotItsSubmenu() {
        val said = mutableListOf<String>()
        shown({
            SearchMenu("Find a node", {}, 300.dp) {
                listOf(MenuHeading("Nodes"), MenuItem("Gone", enabled = false) {}, MenuItem("Maths", submenu = { listOf(MenuItem("Lerp") { said += "Lerp" }) }) {}, MenuItem("Noise") {})
            }
        }) {
            mainClock.advanceTimeBy(1000)
            onNodeWithText("Lerp").assertDoesNotExist()
            onNodeWithContentDescription("Find a node").performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            onNodeWithContentDescription("Find a node").performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("Lerp"), said)
        }
    }

    @Test
    fun aDialogsKeysRunItsButtonsAlsoFromItsField() {
        shown({ Dialog("Rename branch", "Rename", { said += "main" }, { said += "cancel" }) { Field("main", {}, "Name") } }) {
            onNode(hasSetTextAction()).performClick()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            // Escape in a field takes back what was typed first, and only then leaves the dialog.
            onNodeWithText("Cancel").performClick()
            assertEquals("cancel", said.last())
        }
    }

    @Test
    fun aDialogHearsEnterAndEscapeAtOnce() {
        shown({ Dialog("Save changes to Example?", "Save", { said += "main" }, { said += "cancel" }) }) {
            onNodeWithText("Save changes to Example?").performKeyInput { pressKey(Key.Enter) }
            onNodeWithText("Save changes to Example?").performKeyInput { pressKey(Key.Escape) }
            assertEquals(listOf("main", "cancel"), said)
        }
    }

    @Test
    fun escapeCancelsADialogAtOnceFromTheFieldItOpensIn() {
        for (search in listOf(false, true)) {
            var query by mutableStateOf("")
            said.clear()
            shown({
                Dialog("Rename branch", "Rename", {}, { said += "cancel" }) { if (search) SearchField(query, { query = it }, "Name") else Field("old", {}, "Name") }
            }) {
                waitForIdle()
                onNode(hasSetTextAction()).performTextInput("a")
                onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
                waitForIdle()
                assertEquals(emptyList(), said, "what was typed goes first")
                onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
                waitForIdle()
                assertEquals(listOf("cancel"), said)
            }
        }
    }

    @Test
    fun enterInADialogsOnlyFieldKeepsWhatIsTypedAndEndsTheDialog() {
        var name by mutableStateOf("old")
        shown({
            val now = name
            Dialog("Rename branch", "Rename", { said += now }, {}) { Field(name, { name = it }, "Name") }
        }) {
            onNode(hasSetTextAction()).performTextReplacement("new")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("new"), said, "the program has the name by then")
        }
    }

    /** As in Export, where a number is typed among others. */
    @Test
    fun enterInOneOfADialogsFieldsKeepsWhatIsTypedAndThenIsTheDialogs() {
        shown({
            Dialog("Export", "Export", { said += "main" }, {}) {
                Field("old", { said += it }, "Name")
                Field("other", {}, "Other")
            }
        }) {
            val field = onNodeWithContentDescription("Name")
            field.performTextReplacement("new")
            field.performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("new"), said)
            field.performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(listOf("new", "main"), said)
        }
    }

    /** Drawn as part of what it would blur, where a program puts one straight in its window, it is drawn all the same. */
    @Test
    fun aDialogInWhatLiesBehindDialogsBlursNothing() {
        shown({ BehindPopups { Dialog("Save changes to Example?", "Save", { said += "main" }, { said += "cancel" }) } }) {
            onNodeWithText("Save changes to Example?").captureToImage()
            onNodeWithText("Save").performClick()
            assertEquals(listOf("main"), said)
        }
    }

    @Test
    fun aShortcutsTextIsTheCapsOfItsSteps() {
        assertEquals(listOf(listOf("Ctrl", "Shift", "F")), capsOf("Ctrl+Shift+F"))
        assertEquals(listOf(listOf("Ctrl", "E")), capsOf("Ctrl E"))
        assertEquals(listOf(listOf("⇧", "⌘", "F")), capsOf("⇧⌘F"))
        assertEquals(listOf(listOf("Ctrl", "+")), capsOf("Ctrl++"))
        assertEquals(listOf(listOf("Ctrl", "Num +")), capsOf("Ctrl+Num +"))
        assertEquals(listOf(listOf("Shift", "Page Up")), capsOf("Shift+Page Up"))
        assertEquals(listOf(listOf("Ctrl", "K"), listOf("Ctrl", "S")), capsOf("Ctrl+K Ctrl+S"))
        assertEquals(listOf(listOf("Page Up")), capsOf("Page Up"))
    }

    /** The box 600 wide and 80 down, its keys before what the thing is, and what it is in one column. */
    @Test
    fun quickSearchStandsUnderTheWindowsTopWithItsKindsInOneColumn() {
        val found = listOf(SearchItem("Find", "Command", keys = "Ctrl+F", detail = "Code editor") {}, SearchItem("Find.kt", "File") {})
        shown({ QuickSearch({ found }, {}, tag = "field") }) {
            val box = onNodeWithTag("field").fetchSemanticsNode().boundsInRoot
            assertEquals(80f + 56f / 2, box.center.y, 1f)
            val kinds = listOf("Command", "File").map { onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
            assertEquals(kinds[0].right, kinds[1].right, 0.5f)
            assertEquals(150f + 600 - 8 - 12, kinds[0].right, 1f)
            assertTrue(onNodeWithText("F", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right < kinds[0].left)
        }
    }

    @Test
    fun quickSearchShowsWholeWhatItsKeysReach() {
        val rows = List(40) { SearchItem("Row ${100 + it}") {} }
        shown({ QuickSearch({ rows }, {}) }) {
            fun tall(row: Int) = onNodeWithText("Row $row", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height
            val whole = tall(100)
            for ((key, reached) in listOf(Key.DirectionDown to (101..139), Key.DirectionUp to (138 downTo 100))) for (row in reached) {
                onNode(hasSetTextAction()).performKeyInput { pressKey(key) }
                waitForIdle()
                assertEquals(whole, tall(row), 0.5f, "Row $row")
            }
        }
    }

    @Test
    fun quickSearchRunsWhatIsTypedAndCounts() {
        val use = SearchUse()
        shown({ QuickSearch(items("Extrude", "Export", "Fit to window"), { said += "closed" }, use = use) }) {
            onNode(hasSetTextAction()).performTextInput("exp")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("closed", "Export"), said)
            assertEquals("1|Export", use.saved)
        }
    }

    /** Where a view is slow, whole words are typed between two frames: Enter runs what they find, never what the last frame listed. */
    @Test
    fun quickSearchRunsWhatIsTypedBeforeItIsDrawn() {
        shown({ QuickSearch(items("Extrude", "Export", "Fit to window"), { said += "closed" }) }) {
            val field = onNode(hasSetTextAction())
            field.performKeyInput { pressKey(Key.DirectionDown) }
            val type = checkNotNull(field.fetchSemanticsNode().config[SemanticsActions.SetText].action)
            mainClock.autoAdvance = false
            runOnUiThread { type(AnnotatedString("fit")) }
            field.performKeyInput { keyDown(Key.Enter) }
            assertEquals(listOf("closed", "Fit to window"), said)
        }
    }

    /** Opened, typed in or stepped through under a mouse at rest, quick search keeps the row its keys chose; the mouse chooses as it moves. */
    @Test
    fun aRestingMouseChoosesNothingInQuickSearch() = runComposeUiTest {
        var open by mutableStateOf(false)
        val names = List(40) { "Row $it" }.toTypedArray()
        val state = SearchState()
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(900.dp, 700.dp).testTag("window")) { if (open) QuickSearch(state, { query -> ranked(items(*names), query, null) }, {}) }
            }
        }
        fun mouse(y: Float) = onNodeWithTag("window").performMouseInput { moveTo(Offset(450f, y)) }.also { waitForIdle() }
        mouse(300f)
        open = true
        waitForIdle()
        assertEquals(0, state.chosen, "as it opens")
        onNode(hasSetTextAction()).performTextInput("1")
        waitForIdle()
        assertEquals(0, state.chosen, "as a letter is typed")
        onNode(hasSetTextAction()).performTextReplacement("")
        repeat(20) { onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionDown) } }
        waitForIdle()
        assertEquals(20, state.chosen, "as the list moves on under it")
        mouse(301f)
        mouse(302f)
        assertNotEquals(20, state.chosen, "moved, it chooses the row it is on")
    }

    /** A long name is cut only once what stands after it has given its room. */
    @Test
    fun aNameInQuickSearchHasTheRoomItsDetailLeaves() {
        val long = "Example hill with a longer name than half of its row has room for"
        val items = listOf(SearchItem(long, "Entity", detail = "hill") {}, SearchItem("$long, and longer still so that it is cut", "Entity", detail = "in Example environment") {})
        shown({ QuickSearch(items, {}) }) {
            fun edges(text: String) = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val whole = edges("hill").left - edges(long).left - 10
            assertTrue(whole > 330, "more than the half it had, $whole")
            assertEquals(72f, edges("in Example environment").width, 1f)
        }
    }

    /** What a letter costs in quick search, counted: the lines laid out, of which each row has up to four. */
    @Test
    fun aLetterTypedInQuickSearchLaysOutOnlyTheNamesItMarks() {
        val items = List(60) { SearchItem("Select part $it", "Command", keys = "Ctrl $it", detail = "Edit menu $it") {} }
        val state = SearchState()
        lateinit var lines: Lines
        shown({
            lines = LocalLines.current!!
            QuickSearch(state, { query -> ranked(items, query, null) }, {})
        }) {
            fun laidOut(typed: String): Int {
                waitForIdle()
                val before = lines.laidOut
                state.type(TextFieldValue(typed, TextRange(typed.length)))
                waitForIdle()
                return lines.laidOut - before
            }
            laidOut("s")
            for (typed in listOf("se", "sel")) laidOut(typed).let { assertTrue(it in 1..16, "$it lines laid out for $typed") }
            assertEquals(0, laidOut("se"), "a letter taken back")
        }
    }

    /** A program with an index of its own finds by it, says what it finds nothing by, and hears the keys the search has no use for. */
    @Test
    fun quickSearchFindsByAProgramsOwnIndex() {
        shown({
            QuickSearch(
                { query -> items("Lamp", "Lantern").filter { query in it.name } }, { said += "closed" }, query = "La", nothing = { "No $it" }, tag = "field",
                onPreviewKey = { it.key == Key.F5 && said.add("F5") },
            )
        }) {
            onNodeWithText("Lamp").assertIsDisplayed()
            onNodeWithTag("field").performTextInput("n")
            onNodeWithText("Lamp").assertDoesNotExist()
            onNodeWithTag("field").performKeyInput { pressKey(Key.F5) }
            onNodeWithTag("field").performTextInput("z")
            onNodeWithText("No Lanz").assertIsDisplayed()
            assertEquals(listOf("F5"), said.distinct())
        }
    }

    /** A program that holds the state opens it on one of its things, says which is chosen as a text is typed, and sets both as its own search goes on. */
    @Test
    fun aProgramHoldsWhatQuickSearchHasTypedAndChosen() {
        val names = List(40) { "Row $it" }
        val state = SearchState(first = { query -> if (query == "3") 2 else 0 }).apply { chosen = 30 }
        shown({ QuickSearch(state, { query -> names.filter { query in it }.map { SearchItem(it, mark = "f", iconColor = Color.Red, depth = 1, matched = listOf(0)) { said += it } } }, {}) }) {
            onNodeWithText("Row 30").assertIsDisplayed()
            onNode(hasSetTextAction()).performTextInput("3")
            assertEquals("3" to 2, state.query to state.chosen)
            onNode(hasSetTextAction()).performTextInput("9")
            state.type(TextFieldValue(""))
            state.chosen = 25
            waitForIdle()
            onNodeWithText("Row 25").assertIsDisplayed()
            onNode(hasSetTextAction()).performTextInput("3")
            state.chosen = 1
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf("Row 13"), said)
        }
    }

    /** The text it opens with, selected, is typed over. */
    @Test
    fun aSelectedTextIsTypedOver() {
        val state = SearchState("Lamp", selected = true)
        shown({ QuickSearch(state, { emptyList() }, {}) }) {
            onNode(hasSetTextAction()).performTextInput("n")
            assertEquals("n", state.query)
        }
    }

    @Test
    fun quickItemsRunByNumberOnlyWhileNothingIsTyped() {
        shown({ QuickSearch(items("Extrude"), {}, quick = items("Hide", "Show")) }) {
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Two) }
            assertEquals(listOf("Show"), said)
        }
    }

    @Test
    fun escapeClearsQuickSearchThenCloses() {
        shown({ QuickSearch(items("Extrude"), { said += "closed" }) }) {
            onNode(hasSetTextAction()).performTextInput("zzz")
            onNodeWithText("Nothing by that name.").assertIsDisplayed()
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            assertEquals(emptyList(), said)
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
            assertEquals(listOf("closed"), said)
        }
    }

    @Test
    fun aWholeRunComesBeforeLettersApartAndUseSettlesATie() {
        val use = SearchUse().apply { note("Fit b") }
        val found = ranked(items("Face fillet", "Unfit", "Fit a", "Fit b", "Refit it"), "fit", use).map { it.name }
        assertEquals(listOf("Fit b", "Fit a", "Unfit", "Refit it", "Face fillet"), found)
        assertEquals(listOf("Push"), ranked(listOf(SearchItem("Move face") {}, SearchItem("Push", others = listOf("extrude face")) {}), "extrude", null).map { it.name })
    }

    @Test
    fun daysAreCountedAsTheCalendarDoes() {
        assertEquals(0, Day(1970, 1, 1).number)
        assertEquals(3, Day(2026, 12, 24).weekday)
        assertEquals(Day(2028, 2, 29), Day(2028, 1, 31).plusMonths(1))
        assertEquals(Day(2027, 1, 1), Day(2026, 12, 31) + 1)
        for (n in -800_000L..800_000L step 97) assertEquals(n, Day.of(n).number)
        assertNull(Day.read("2027-02-29"))
        assertEquals(Day(2027, 1, 9), Day.read("2027-1-9"))
    }

    @Test
    fun aDateIsTypedOrPicked() {
        val kept = mutableListOf<Day?>()
        shown({ DateField(Day(2026, 12, 24), { kept += it }, "Deadline", Day(2026, 12, 24)) }) {
            onNode(hasSetTextAction()).performClick()
            onNode(hasSetTextAction()).performTextReplacement("2027-01-09")
            onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
            assertEquals(listOf<Day?>(Day(2027, 1, 9)), kept)
            onNode(androidx.compose.ui.test.hasContentDescription("Deadline") and hasClickAction() and !hasSetTextAction()).performClick()
            onNodeWithContentDescription("2026-12-30").performClick()
            onNodeWithText("OK").performClick()
            assertEquals(Day(2026, 12, 30), kept.last())
        }
    }

    @Test
    fun aRangeMayBePickedFromItsEnd() {
        val kept = mutableListOf<Days>()
        shown({ DateRangePicker(null, Day(2026, 12, 24), { kept += it }, {}) }) {
            onNodeWithContentDescription("2026-12-20").performClick()
            onNode(hasText("Apply") and hasClickAction()).assertIsNotEnabled()
            onNodeWithContentDescription("2026-12-14").performClick()
            onNodeWithText("Apply").performClick()
            assertEquals(listOf(Days(Day(2026, 12, 14), Day(2026, 12, 20))), kept)
        }
    }

    @Test
    fun aStatusGoesByItself() {
        val status = Status()
        shown({ StatusBubble(status) { Text("Copy link") } }) {
            mainClock.autoAdvance = false
            status.say("Copied")
            mainClock.advanceTimeBy(300)
            onNodeWithText("Copied").assertIsDisplayed()
            mainClock.advanceTimeBy(2000)
            onNodeWithText("Copied").assertDoesNotExist()
        }
    }
}
