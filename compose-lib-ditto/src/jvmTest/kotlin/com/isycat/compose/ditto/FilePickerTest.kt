package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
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
        onNode(isFocused()).performKeyInput {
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
        onNode(isFocused()).performTextInput("a1")
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("/home/parts/a10.step"), picked)
    }

    @Test
    fun escapeAndOpeningADirectoryEmptyTheSearchWithItsField() = shown(FileWork.Open) { browser ->
        fun typed() = onNodeWithContentDescription("Search this directory").fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        onNode(isFocused()).performTextInput("a1")
        waitForIdle()
        press(Key.Escape)
        assertEquals("", typed())
        assertEquals(3, browser.names.size)
        assertFalse(cancelled)
        onNode(isFocused()).performTextInput("old")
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
    fun escapeEmptiesTheSearchAndThenCancels() = shown(FileWork.Open) { browser ->
        onNode(isFocused()).performTextInput("a")
        waitForIdle()
        press(Key.Escape)
        assertEquals("", browser.query)
        assertFalse(cancelled)
        press(Key.Escape)
        assertTrue(cancelled)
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
}
