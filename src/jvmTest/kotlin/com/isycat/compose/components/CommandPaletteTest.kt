package com.isycat.compose.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CommandPaletteTest {
    private val ran = mutableListOf<String>()
    private val items = listOf("New part", "Close tab", "Frame all", "Undo").map { title ->
        PaletteItem(title, detail = "File") { ran += title }
    } + PaletteItem("Redo", enabled = false) { ran += "Redo" }

    @Test
    fun aRunOfTheQueryRanksAboveScatteredLettersAndAtTheStartAboveLaterOn() {
        assertEquals(items.map { it.title }, paletteSearch(items, " ").map { it.title }, "with nothing typed, everything in its own order")
        assertEquals("Frame all", paletteSearch(items, "fra").first().title)
        assertEquals("Close tab", paletteSearch(items, "ct").first().title, "scattered letters: c(lose) t(ab)")
        assertEquals(listOf(0, 1, 2), matchPositions("fra", "Frame all"))
        assertEquals(null, matchScore("zz", "Frame all"))
    }

    @Test
    fun anItemIsFoundByAKeywordHoldingTheQueryWholeBelowATitleMatchingAsWell() {
        val moveFace = PaletteItem("Move face", keywords = listOf("Push pull", "Offset face")) {}
        val pushing = PaletteItem("Push to remote") {}
        val found = paletteSearch(listOf(moveFace, pushing) + items, "push")
        assertEquals(listOf("Push to remote", "Move face"), found.map { it.title }, "its title first, then by a keyword")
        assertEquals(listOf("Move face"), paletteSearch(listOf(moveFace) + items, "offset").map { it.title })
        assertEquals(emptyList(), paletteSearch(listOf(moveFace), "pspl"), "a keyword's letters scattered find nothing")
    }

    @Test
    fun everyLetterThePaletteWritesItselfIsInTheBundledFont() {
        // The browser has no fonts but the ones bundled: a glyph missing from Roboto draws as an empty box there.
        val font = com.isycat.compose.ui.AwtFonts.roboto(12f)
        val inline = '�'
        val written = keysHint("runs", "Type to find more").text + "Nothing matches “x”"
        val missing = written.filter { it != inline && !font.canDisplay(it) }.toSet()
        assertTrue(missing.isEmpty(), "not in Roboto: ${missing.joinToString { "U+" + it.code.toString(16).uppercase() }}")
    }

    @Test
    fun theFieldHasTheFocusTypingFiltersArrowsChooseAndEnterRunsTheChoice() = runSkikoComposeUiTest {
        var open by mutableStateOf(true)
        setContent { MaterialTheme { if (open) CommandPalette(items, onDismiss = { open = false }) } }
        onNodeWithTag(COMMAND_PALETTE_FIELD).assertIsFocused()
        onNodeWithTag(COMMAND_PALETTE_FIELD).performTextInput("a")
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()
        assertEquals(1, ran.size, "Enter ran one command: $ran")
        assertTrue(!open, "running a command closes the palette")
    }

    @Test
    fun escapeClosesItAndADisabledCommandDoesNotRun() = runSkikoComposeUiTest {
        var open by mutableStateOf(true)
        setContent { MaterialTheme { if (open) CommandPalette(items, onDismiss = { open = false }) } }
        onNodeWithTag(COMMAND_PALETTE_FIELD).performTextInput("redo")
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(ran.isEmpty() && open, "a disabled command neither runs nor closes the palette")
        onNodeWithText("Redo").assertExists()
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(!open, "Escape closes the palette")
    }

    @Test
    fun aRestingMouseChoosesNothingAndAMovingOneTheRowItIsOn() = runSkikoComposeUiTest {
        var open by mutableStateOf(false)
        setContent { MaterialTheme { Box(Modifier.fillMaxSize().testTag("window")) { if (open) CommandPalette(items, onDismiss = { open = false }) } } }
        fun mouse(y: Float) = onNodeWithTag("window").performMouseInput { moveTo(Offset(width / 2f, y)) }.also { waitForIdle() }
        // On the third row.
        mouse(240f)
        open = true
        waitForIdle()
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf("New part"), ran)
        open = true
        waitForIdle()
        mouse(241f)
        mouse(242f)
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Enter) }
        assertNotEquals("New part", ran.last())
    }

    @Test
    fun withNothingTypedTheQuickItemsStandFirstNumberedAndANumberRunsOne() = runSkikoComposeUiTest {
        var open by mutableStateOf(true)
        val quick = (1..11).map { n -> PaletteItem("Quick $n") { ran += "Quick $n" } }
        setContent { MaterialTheme { if (open) CommandPalette(items, onDismiss = { open = false }, quick = quick) } }
        onNodeWithTag("$QUICK_NUMBER:1", useUnmergedTree = true).assertExists()
        onNodeWithTag("$QUICK_NUMBER:0", useUnmergedTree = true).assertExists()
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Zero) }
        assertEquals(listOf("Quick 10"), ran, "0 runs the tenth")
        assertTrue(!open, "and closes the palette")
        open = true
        waitForIdle()
        onNodeWithTag(COMMAND_PALETTE_FIELD).performTextInput("fr")
        onNodeWithTag(COMMAND_PALETTE_FIELD).performKeyInput { pressKey(Key.Two) }
        assertEquals(listOf("Quick 10"), ran, "typing, a number is typed, not run")
        onNodeWithTag("$QUICK_NUMBER:1", useUnmergedTree = true).assertDoesNotExist()
    }
}
