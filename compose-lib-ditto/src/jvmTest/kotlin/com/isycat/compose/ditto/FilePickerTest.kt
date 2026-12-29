package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class FilePickerTest {
    private val disk = MemoryDisk("/home/", "/home/parts/", "/home/parts/old/", "/home/parts/old/lid.step", "/home/parts/a10.step", "/home/parts/a2.step", "/home/parts/notes.txt", "/home/parts/.git/", "/d/")
    private val step = listOf(FileKind("STEP files", listOf(".step", ".stp")))
    private var picked: List<String>? = null
    private var cancelled = false

    private fun shown(work: FileWork, name: String = "", many: Boolean = false, within: String? = null, kinds: List<FileKind> = step, width: Dp = 1000.dp, test: ComposeUiTest.(FileBrowser) -> Unit) = runComposeUiTest {
        val browser = FileBrowser(disk, "/home/parts", kinds, many, within)
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(width, 640.dp)) { FilePicker("Files", work, disk, remember { browser }, { picked = it }, { cancelled = true }, name = name) }
            }
        }
        waitForIdle()
        test(browser)
    }

    private fun ComposeUiTest.press(key: Key, held: List<Key> = emptyList()) {
        // To the window, as the system sends them: a field asked for would be there only where the keyboard is right already.
        onAllNodes(isRoot()).onFirst().performKeyInput {
            held.forEach { keyDown(it) }
            pressKey(key)
            held.forEach { keyUp(it) }
        }
        waitForIdle()
    }

    private val FileBrowser.names get() = shown.map { it.name }

    @Test
    fun rowsAreTheKindAskedForWithDirectoriesFirst() = shown(FileWork.Open) { browser ->
        assertEquals(listOf("old", "a2.step", "a10.step"), browser.names)
        press(Key.H, listOf(Key.CtrlLeft))
        assertEquals(listOf(".git", "old", "a2.step", "a10.step"), browser.names)
        onNodeWithText("Name").performClick()
        assertEquals(listOf("old", ".git", "a10.step", "a2.step"), browser.names)
    }

    @Test
    fun lettersNarrowTheRowsAndEnterTakesTheFirst() = shown(FileWork.Open) {
        onNodeWithContentDescription("Search this directory").performTextInput("a1")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("/home/parts/a10.step"), picked)
    }

    @Test
    fun escapeAndOpeningADirectoryEmptyTheSearchWithItsField() = shown(FileWork.Open) { browser ->
        fun typed() = onNodeWithContentDescription("Search this directory").fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        onNodeWithContentDescription("Search this directory").performTextInput("a1")
        waitForIdle()
        press(Key.Escape)
        assertEquals("", typed())
        assertEquals(3, browser.names.size)
        assertFalse(cancelled)
        onNodeWithContentDescription("Search this directory").performTextInput("old")
        waitForIdle()
        press(Key.Enter)
        assertEquals("/home/parts/old", browser.directory)
        assertEquals("", typed())
        assertEquals("", browser.query)
    }

    @Test
    fun thePathHasRoomInANarrowWindowToo() = shown(FileWork.Open, width = 560.dp) {
        val path = onNodeWithContentDescription("A directory or file").fetchSemanticsNode().boundsInRoot
        val search = onNodeWithContentDescription("Search this directory").fetchSemanticsNode().boundsInRoot
        assertTrue(path.width >= 200f, "$path")
        assertTrue(search.top >= path.bottom, "$search under $path")
    }

    @Test
    fun arrowsGoAboutTheRowsAndIntoDirectories() = shown(FileWork.Open) { browser ->
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("/home/parts/old", browser.directory)
        press(Key.Backspace)
        assertEquals("/home/parts", browser.directory)
        // The one come out of is chosen.
        assertEquals(setOf("/home/parts/old"), browser.chosen)
        press(Key.DirectionLeft, listOf(Key.AltLeft))
        assertEquals("/home/parts/old", browser.directory)
    }

    @Test
    fun severalAreChosenWhereSeveralMayBe() = shown(FileWork.Open, many = true) {
        onNodeWithText("Open").assertIsNotEnabled()
        onNodeWithText("a2.step").performMouseInput { click() }
        press(Key.DirectionDown, listOf(Key.ShiftLeft))
        onNodeWithText("2 files").assertExists()
        onNodeWithText("Open").performClick()
        assertEquals(setOf("/home/parts/a2.step", "/home/parts/a10.step"), picked?.toSet())
    }

    @Test
    fun aSecondPressOpens() = shown(FileWork.Open) {
        onNodeWithText("a2.step").performMouseInput { doubleClick() }
        assertEquals(listOf("/home/parts/a2.step"), picked)
    }

    /** The directory with a shortcut to a directory, to a file, to a file of another kind and to one that is gone. */
    private fun withShortcuts() {
        disk.paths += listOf("/d/jigs/", "/d/jigs/clamp.step", "/home/parts/jigs.lnk", "/home/parts/clamp.lnk", "/home/parts/read me.lnk", "/home/parts/lost.lnk", "/home/parts/lost jigs.lnk")
        disk.targets = mapOf(
            "/home/parts/jigs.lnk" to "/d/jigs/", "/home/parts/clamp.lnk" to "/d/jigs/clamp.step", "/home/parts/read me.lnk" to "/home/parts/notes.txt",
            "/home/parts/lost.lnk" to "/d/lost.step", "/home/parts/lost jigs.lnk" to "/d/lost jigs/",
        )
    }

    @Test
    fun aShortcutIsWhatItLeadsTo() {
        withShortcuts()
        shown(FileWork.Open) { browser ->
            assertEquals(listOf("jigs", "lost jigs", "old", "a2.step", "a10.step", "clamp", "lost"), browser.names)
            onNodeWithText("clamp").performMouseInput { doubleClick() }
            waitForIdle()
            assertEquals(listOf("/d/jigs/clamp.step"), picked)
            onNodeWithText("jigs").performMouseInput { doubleClick() }
            waitForIdle()
            assertEquals("/d/jigs", browser.directory)
            assertEquals(listOf("clamp.step"), browser.names)
            // Back where it was, with the shortcut chosen.
            press(Key.DirectionLeft, listOf(Key.AltLeft))
            assertEquals("/home/parts", browser.directory)
            assertEquals(setOf("/home/parts/jigs.lnk"), browser.chosen)
        }
    }

    @Test
    fun aShortcutWhoseTargetIsGoneSaysSo() {
        withShortcuts()
        shown(FileWork.Open) { browser ->
            for ((name, gone) in listOf("lost" to "/d/lost.step", "lost jigs" to "/d/lost jigs")) {
                onNodeWithText(name).performMouseInput { doubleClick() }
                waitForIdle()
                assertEquals(DittoWords().nothingAt(gone), browser.problem)
                assertEquals("/home/parts", browser.directory)
            }
            assertNull(picked)
        }
        shown(FileWork.Directory, kinds = emptyList()) { browser ->
            onNodeWithText("lost jigs").performClick()
            onNodeWithText("Choose directory").performClick()
            waitForIdle()
            assertNull(picked)
            assertEquals(DittoWords().nothingAt("/d/lost jigs"), browser.problem)
        }
    }

    @Test
    fun aShortcutsDirectoryIsChosenAndItsFileSavedOver() {
        withShortcuts()
        shown(FileWork.Directory, kinds = emptyList()) {
            onNodeWithText("jigs").performClick()
            onNodeWithText("Choose directory").performClick()
            waitForIdle()
            assertEquals(listOf("/d/jigs"), picked)
        }
        shown(FileWork.Save, "new") {
            onNodeWithText("clamp").performClick()
            waitForIdle()
            onNodeWithText("Save").performClick()
            waitForIdle()
            onNodeWithText("Replace").performClick()
            assertEquals(listOf("/d/jigs/clamp.step"), picked)
        }
    }

    @Test
    fun severalShortcutsAreGivenAsTheirTargets() {
        withShortcuts()
        shown(FileWork.Open, many = true) {
            onNodeWithText("a10.step").performMouseInput { click() }
            press(Key.DirectionDown, listOf(Key.ShiftLeft))
            onNodeWithText("Open").performClick()
            waitForIdle()
            assertEquals(listOf("/home/parts/a10.step", "/d/jigs/clamp.step"), picked)
        }
    }

    @Test
    fun aShortcutLeadsNowhereOutsideWhereItIsKeptWithin() {
        withShortcuts()
        shown(FileWork.Open, within = "/home/parts") { browser ->
            for (name in listOf("jigs", "clamp")) {
                onNodeWithText(name).performMouseInput { doubleClick() }
                waitForIdle()
                assertTrue("outside" in browser.problem.orEmpty(), browser.problem)
                assertEquals("/home/parts", browser.directory)
            }
            assertNull(picked)
        }
    }

    @Test
    fun aShortcutTypedOrDroppedIsItsTarget() {
        withShortcuts()
        val browser = FileBrowser(disk, "/home/parts", step)
        runBlocking {
            assertEquals("/d/jigs/clamp.step", browser.typed("clamp.lnk"))
            assertEquals("/d/jigs/clamp.step", browser.reveal("/home/parts/clamp.lnk")?.path)
            assertEquals("/d/jigs", browser.directory)
            assertNull(browser.target("/home/parts/jigs.lnk"))
        }
        assertEquals("/d/jigs", browser.directory)
    }

    @Test
    fun savingStartsInTheNameAndAddsTheEnding() = shown(FileWork.Save, "bracket.step") {
        // What is typed takes the place of the name but not of its ending.
        onNodeWithContentDescription("File name").assertIsFocused().performTextInput("lid")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("/home/parts/lid.step"), picked)
    }

    @Test
    fun aNameKeepsWhicheverEndingOfItsKindItHas() = shown(FileWork.Save, "bracket.stp") {
        press(Key.Enter)
        assertEquals(listOf("/home/parts/bracket.stp"), picked)
    }

    @Test
    fun typingLeavesTheNamesOwnEnding() = shown(FileWork.Save, "bracket.stp") {
        onNodeWithContentDescription("File name").performTextInput("lid")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("/home/parts/lid.stp"), picked)
    }

    @Test
    fun aNameKeepsItsEndingAsItIsWritten() = shown(FileWork.Save, "BRACKET.STEP") {
        press(Key.Enter)
        assertEquals(listOf("/home/parts/BRACKET.STEP"), picked)
    }

    @Test
    fun anotherKindGivesTheNameItsOwnEnding() = shown(FileWork.Save, "bracket.stp", kinds = step + FileKind("STL files", listOf(".stl"))) {
        onNodeWithText("STEP files (*.step, *.stp)").performClick()
        waitForIdle()
        onNodeWithText("STL files (*.stl)").performClick()
        waitForIdle()
        onNodeWithText("Save").performClick()
        waitForIdle()
        assertEquals(listOf("/home/parts/bracket.stl"), picked)
    }

    @Test
    fun aDocumentIsSavedAsOneFileOrAsAProjectsDirectory() = shown(FileWork.Save, "gearbox.step", kinds = listOf(FileKind("One file", listOf(".step")), FileKind("Project directory (for git)", emptyList(), "Each part in a file of its own"))) {
        onNodeWithText(".step").assertExists()
        onNodeWithText("One file (.step)").performClick()
        waitForIdle()
        onNodeWithText("All files").assertDoesNotExist()
        onNodeWithText("Project directory (for git)").performClick()
        waitForIdle()
        onNodeWithText(".step").assertDoesNotExist()
        onNodeWithText("Save").performClick()
        waitForIdle()
        assertEquals(listOf("/home/parts/gearbox"), picked)
    }

    /** A project goes into a directory that is there where its type allows it and that holds nothing of the person's; any other opens. */
    @Test
    fun aProjectIsSavedIntoADirectoryJustCloned() {
        fun project(into: Boolean) = listOf(FileKind("Project directory", emptyList(), "", intoEmpty = into))
        val cloned = arrayOf("/home/cloned/", "/home/cloned/.git/", "/home/cloned/.gitignore", "/home/cloned/README.md", "/home/cloned/LICENSE")
        fun saved(into: Boolean, vararg more: String) = runComposeUiTest {
            picked = null
            val disk = MemoryDisk("/home/", *cloned, *more)
            val browser = FileBrowser(disk, "/home", project(into))
            setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(1000.dp, 640.dp)) { FilePicker("Files", FileWork.Save, disk, remember { browser }, { picked = it }, {}, name = "cloned") } } }
            waitForIdle()
            onNodeWithText("Save").performClick()
            waitForIdle()
            assertEquals(if (picked == null) "/home/cloned" else "/home", browser.directory)
        }
        saved(true)
        assertEquals(listOf("/home/cloned"), picked, "nothing asks to replace it")
        for ((into, more) in listOf(false to null, true to "/home/cloned/notes.txt", true to "/home/cloned/src/", true to "/home/cloned/.gitea")) {
            saved(into, *listOfNotNull(more).toTypedArray())
            assertNull(picked, "$more")
        }
    }

    @Test
    fun savingOverAFileAsks() = shown(FileWork.Save) {
        onNodeWithContentDescription("File name").performTextInput("a2")
        waitForIdle()
        press(Key.Enter)
        assertNull(picked)
        onNodeWithText("a2.step is already there. Replace it?").assertExists()
        press(Key.Enter)
        onNodeWithText("a2.step is already there. Replace it?").assertDoesNotExist()
        assertNull(picked)
        press(Key.Enter)
        onNodeWithText("Replace").performClick()
        assertEquals(listOf("/home/parts/a2.step"), picked)
    }

    @Test
    fun aDirectoryIsTheOneChosenOrTheOneOpen() = shown(FileWork.Directory, kinds = emptyList()) {
        onNodeWithText("Choose parts").assertExists()
        onNodeWithText("a2.step").performMouseInput { click() }
        onNodeWithText("Choose parts").assertExists()
        onNodeWithText("old").performMouseInput { click() }
        onNodeWithText("Choose old").assertExists()
        onNodeWithText("Choose directory").performClick()
        assertEquals(listOf("/home/parts/old"), picked)
    }

    @Test
    fun aPathIsTyped() = shown(FileWork.Open) { browser ->
        press(Key.L, listOf(Key.CtrlLeft))
        onNodeWithContentDescription("A directory or file").assertIsFocused().performTextReplacement("/home/parts/old")
        waitForIdle()
        press(Key.Enter)
        assertEquals("/home/parts/old", browser.directory)
        press(Key.L, listOf(Key.CtrlLeft))
        onNodeWithContentDescription("A directory or file").performTextReplacement("/nowhere")
        waitForIdle()
        press(Key.Enter)
        assertEquals("There is no directory or file at /nowhere", browser.problem)
    }

    @Test
    fun aDirectoryIsMadeAndNamed() = shown(FileWork.Save) { browser ->
        press(Key.N, listOf(Key.CtrlLeft, Key.ShiftLeft))
        assertEquals(setOf("/home/parts/New directory"), browser.chosen)
        onNode(isFocused()).performTextReplacement("jigs")
        waitForIdle()
        press(Key.Enter)
        assertEquals(setOf("/home/parts/jigs"), browser.chosen)
        assertTrue("/home/parts/jigs/" in disk.paths)
    }

    @Test
    fun escapeGoesOneStepBackAtEachPress() = inEach { browser ->
        // An open menu, with the files' keyboard under it.
        tapWord("STEP files (*.step, *.stp)")
        press(Key.Escape)
        onNodeWithText("All files").assertDoesNotExist()
        assertFalse(cancelled)
        onNodeWithContentDescription("Search this directory").performTextInput("a")
        waitForIdle()
        press(Key.Escape)
        assertEquals("", browser.query)
        onNodeWithContentDescription("Search this directory").assertIsFocused()
        press(Key.Escape)
        assertFalse(cancelled)
        // The files have it: Backspace goes up.
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
        press(Key.L, listOf(Key.CtrlLeft))
        onNodeWithContentDescription("A directory or file").performTextReplacement("/nowhere")
        press(Key.Escape)
        assertFalse(cancelled)
        assertNull(browser.problem)
        press(Key.DirectionLeft, alt)
        assertEquals("/home/parts", browser.directory)
        press(Key.Escape)
        assertTrue(cancelled)
    }

    @Test
    fun escapeOnTheFilesLeavesTheSearchAlone() = inEach { browser ->
        onNodeWithContentDescription("Search this directory").performTextInput("ol")
        waitForIdle()
        tapWord("old")
        press(Key.Escape)
        assertEquals("ol", browser.query)
        assertTrue(cancelled)
    }

    @Test
    fun escapeInTheNameGivesTheFilesTheKeyboard() = shown(FileWork.Save, "new") { browser ->
        press(Key.Escape)
        assertFalse(cancelled)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
        press(Key.Escape)
        assertTrue(cancelled)
    }

    @Test
    fun lettersOnTheFilesGoToTheSearch() = shown(FileWork.Open) { browser ->
        press(Key.A)
        // The letters after it are typed behind it.
        onNode(isFocused()).performTextInput("1")
        waitForIdle()
        assertEquals("a1", browser.query)
        assertEquals(listOf("a10.step"), browser.names)
        press(Key.DirectionDown)
        tapWord("a10.step")
        press(Key.Zero)
        assertEquals("a10", browser.query)
        press(Key.Enter)
        assertEquals(listOf("/home/parts/a10.step"), picked)
    }

    @Test
    fun nothingOutsideOpensWhereItIsKeptWithin() = shown(FileWork.Open, within = "/home/parts") { browser ->
        press(Key.DirectionUp, listOf(Key.AltLeft))
        assertEquals("/home/parts", browser.directory)
        browser.go("/home")
        assertEquals("/home/parts", browser.directory)
        runBlocking { browser.typed("/home") }
        assertEquals("/home is outside parts", browser.problem)
        // Its side is the tree of that directory alone.
        onNodeWithText("Places").assertDoesNotExist()
    }

    @Test
    fun aPlaceIsReachedByKeys() = shown(FileWork.Open) { browser ->
        press(Key.F6, listOf(Key.ShiftLeft))
        press(Key.MoveHome)
        press(Key.Enter)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun aDroppedFilesUriIsItsPath() {
        assertEquals("/home/a b.step", fileAt("file:/home/a%20b.step")?.path)
        assertEquals("/home/a.step", fileAt("/home/a.step")?.path)
    }

    @Test
    fun namesGoInTheOrderAPersonWouldPutThem() {
        assertEquals(listOf("a2", "A3", "a10", "b1"), listOf("b1", "a10", "A3", "a2").sortedWith(::compareNames))
    }

    @Test
    fun aNameWithTheEndingOfAnotherTypeIsSavedAsThat() {
        val both = step + FileKind("STL files", listOf(".stl"))
        shown(FileWork.Save, "bore", kinds = both) { browser ->
            onNode(isFocused()).performTextReplacement("bore.STL")
            press(Key.Enter)
            assertEquals(listOf("/home/parts/bore.STL"), picked)
            assertEquals("STL files", browser.kind?.name)
        }
        shown(FileWork.Save, "bore", kinds = both) {
            onNode(isFocused()).performTextReplacement("bore.v2")
            press(Key.Enter)
            assertEquals(listOf("/home/parts/bore.v2.step"), picked)
        }
    }

    @Test
    fun theMousesOwnButtonsGoBackAndForward() = shown(FileWork.Open) { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        fun click(button: MouseButton) = onNodeWithText("Files").performMouseInput {
            moveTo(center)
            press(button)
            release(button)
        }
        click(MouseButton(3))
        waitForIdle()
        assertEquals("/home/parts", browser.directory)
        click(MouseButton(4))
        waitForIdle()
        assertEquals("/home/parts/old", browser.directory)
    }

    @Test
    fun aRightPressOffersWhatItFallsOn() = shown(FileWork.Open) { browser ->
        onNodeWithText("a10.step").performMouseInput { rightClick() }
        waitForIdle()
        assertEquals(setOf("/home/parts/a10.step"), browser.chosen)
        onNodeWithText("Copy path").assertExists()
        onNodeWithText("Rename").performClick()
        waitForIdle()
        onNode(isFocused()).performTextReplacement("a11.step")
        press(Key.Enter)
        assertTrue("a11.step" in browser.names, "${browser.names}")
    }

    @Test
    fun aRightPressBesideTheFilesOffersWhatTheDirectoryCan() = shown(FileWork.Open) { browser ->
        onNodeWithText("a10.step").performMouseInput { rightClick(androidx.compose.ui.geometry.Offset(5f, 120f)) }
        waitForIdle()
        onNodeWithText("Copy path").assertDoesNotExist()
        onNodeWithText("Show hidden files").performClick()
        waitForIdle()
        assertTrue(browser.showHidden)
    }

    private fun ComposeUiTest.tap(name: String) = onNodeWithContentDescription(name).performMouseInput { click() }.also { waitForIdle() }
    private fun ComposeUiTest.tapWord(text: String) = onAllNodesWithText(text).onFirst().performMouseInput { click() }.also { waitForIdle() }
    private val alt = listOf(Key.AltLeft)

    /** In each kind of picker, as none may lose its keys. */
    private fun inEach(kinds: List<FileKind> = step, within: String? = null, test: ComposeUiTest.(FileBrowser) -> Unit) = FileWork.entries.forEach { work ->
        picked = null
        cancelled = false
        shown(work, "new", within = within, kinds = kinds, test = test)
    }

    @Test
    fun theKeysWorkAfterBackAndForward() = inEach { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        tap("Back")
        assertEquals("/home/parts", browser.directory)
        // The one left is chosen, so Enter goes in again.
        assertEquals(setOf("/home/parts/old"), browser.chosen)
        press(Key.Enter)
        assertEquals("/home/parts/old", browser.directory)
        press(Key.DirectionLeft, alt)
        assertEquals("/home/parts", browser.directory)
        press(Key.DirectionRight, alt)
        assertEquals("/home/parts/old", browser.directory)
        tap("Back")
        tap("Forward")
        press(Key.DirectionLeft, alt)
        assertEquals("/home/parts", browser.directory)
        tap("Forward")
        press(Key.Backspace)
        assertEquals("/home/parts", browser.directory)
        press(Key.L, listOf(Key.CtrlLeft))
        onNodeWithContentDescription("A directory or file").assertIsFocused()
        press(Key.F6)
        tap("Back")
        press(Key.Escape)
        assertTrue(cancelled)
    }

    @Test
    fun theKeysWorkAfterUp() = inEach { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        tap("Up a directory")
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
        assertEquals(setOf("/home/parts"), browser.chosen)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("/home/parts", browser.directory)
    }

    @Test
    fun theKeysWorkAfterAPlaceAndAStepOfThePath() = inEach { browser ->
        tapWord("home")
        assertEquals("/home", browser.directory)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("/home/parts", browser.directory)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
        press(Key.F6, listOf(Key.ShiftLeft))
        press(Key.DirectionDown)
        tapWord("Home")
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("/home/parts", browser.directory)
    }

    @Test
    fun theKeysWorkAfterAColumnsNameIsPressed() {
        shown(FileWork.Open) {
            tapWord("Name")
            tapWord("a2.step")
            press(Key.Enter)
            assertEquals(listOf("/home/parts/a2.step"), picked)
        }
        inEach { browser ->
            tapWord("Modified")
            press(Key.Backspace)
            assertEquals("/home", browser.directory)
        }
    }

    @Test
    fun theKeysWorkAfterTheOtherButtonsAndTheType() = inEach { browser ->
        tap("Show hidden files")
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
        tap("Read the directory again")
        press(Key.DirectionLeft, alt)
        assertEquals("/home/parts", browser.directory)
        tapWord("STEP files (*.step, *.stp)")
        tapWord("All files")
        assertNull(browser.kind)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun theKeysWorkAfterTheSideTreeIsPressed() = inEach(within = "/home") { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        tapWord("parts")
        assertEquals("/home/parts", browser.directory)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun aDirectoryPressedWhileSavingIsOpenedByEnter() = shown(FileWork.Save, "new") { browser ->
        tapWord("old")
        press(Key.Enter)
        assertNull(picked)
        assertEquals("/home/parts/old", browser.directory)
        press(Key.Backspace)
        onNodeWithText("old").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals("/home/parts/old", browser.directory)
        press(Key.Backspace)
        assertEquals("/home/parts", browser.directory)
        tapWord("a2.step")
        press(Key.Enter)
        onNodeWithText("a2.step is already there. Replace it?").assertExists()
        press(Key.Escape)
        assertFalse(cancelled)
        onNodeWithContentDescription("File name").assertIsFocused()
        // In the name the ways still go, and Backspace is the text's.
        press(Key.DirectionUp, alt)
        assertEquals("/home", browser.directory)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun theGroundBesideTheRowsGivesThemTheKeyboard() = shown(FileWork.Save, "new") { browser ->
        onNodeWithText("a10.step").performMouseInput { click(androidx.compose.ui.geometry.Offset(5f, 120f)) }
        waitForIdle()
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun aButtonReachedByTabIsPressedByEnterAndLeavesTheRowsTheKeyboardOnceItIsOff() = inEach { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        press(Key.L, listOf(Key.CtrlLeft))
        repeat(2) { press(Key.Tab, listOf(Key.ShiftLeft)) }
        onNodeWithContentDescription("Back").assertIsFocused()
        press(Key.Enter)
        assertEquals("/home/parts", browser.directory)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun theTypeReachedByTabKeepsTheKeyboard() = shown(FileWork.Open) { browser ->
        repeat(20) { if (runCatching { onNode(isFocused() and androidx.compose.ui.test.hasText("STEP files (*.step, *.stp)")).assertExists() }.isFailure) press(Key.Tab) }
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertNull(browser.kind)
        press(Key.DirectionUp)
        assertEquals("STEP files", browser.kind?.name)
    }

    @Test
    fun theKeysOutliveANameWhoseRowIsGone() = shown(FileWork.Open) { browser ->
        browser.go("/home/parts/old")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.F2)
        onNodeWithText("Files").performMouseInput {
            moveTo(center)
            press(MouseButton(3))
            release(MouseButton(3))
        }
        waitForIdle()
        assertEquals("/home/parts", browser.directory)
        press(Key.Backspace)
        assertEquals("/home", browser.directory)
    }

    @Test
    fun aDialogKeepsItsKeysAsTheButtonThatHadThemIsTurnedOff() = runComposeUiTest {
        var on by androidx.compose.runtime.mutableStateOf(true)
        var closed = false
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Dialog("Ask", "Do it", {}, { closed = true }) { Button("Once", { on = false }, enabled = on) }
            }
        }
        waitForIdle()
        onNodeWithText("Once").performMouseInput { click() }
        waitForIdle()
        assertFalse(on)
        press(Key.Escape)
        assertTrue(closed)
    }
}
