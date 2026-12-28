package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals

/** A chip's sizes on a page, in a dialog, in a compact view and in a narrow window. */
@OptIn(ExperimentalTestApi::class)
class ChipTest {
    private fun shown(place: @Composable (@Composable () -> Unit) -> Unit, touch: Boolean = false, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(touch = touch) {
                place {
                    Row {
                        Chip("Off", false, {}, Modifier.testTag("off"))
                        Chip("On", true, {}, Modifier.testTag("on"))
                        Chip("Icon", false, {}, Modifier.testTag("icon"), icon = DittoIcons.Warning)
                        Chip("Both", true, {}, Modifier.testTag("both"), icon = DittoIcons.Warning)
                        Chip("Menu", false, {}, Modifier.testTag("menu"), opensMenu = true)
                    }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.height(tag: String): Dp = onNodeWithTag(tag).getBoundsInRoot().height

    /** How much wider the chip is than its word. */
    private fun ComposeUiTest.beside(tag: String, word: String): Float =
        (onNodeWithTag(tag).getBoundsInRoot().width - onNodeWithText(word, useUnmergedTree = true).getBoundsInRoot().width).value

    @Test
    fun onAPageItIsMaterials() = shown({ DittoPage(it) }) {
        for (tag in listOf("off", "on", "icon", "both", "menu")) assertEquals(32.dp, height(tag), tag)
        assertEquals(16f + 16f, beside("off", "Off"), 1f)
        // The icon, or the check in its place: 8 before it, 18 wide, 4 after it.
        for ((tag, word) in listOf("on" to "On", "icon" to "Icon", "both" to "Both", "menu" to "Menu")) assertEquals(8f + 18f + 4f + 16f, beside(tag, word), 1f, tag)
    }

    @Test
    fun aCompactOneAndOneByTouchStayAsTheyWere() {
        shown({ it() }) {
            assertEquals(32.dp, height("off"))
            assertEquals(20f, beside("off", "Off"), 1f)
            assertEquals(20f + 14f + 6f, beside("on", "On"), 1f)
            assertEquals(20f + 16f + 6f, beside("both", "Both"), 1f)
        }
        shown({ DittoPage(it) }, touch = true) {
            assertEquals(40.dp, height("off"))
            assertEquals(32f, beside("off", "Off"), 1f)
        }
    }

    private fun ComposeUiTest.asADialogs() {
        for (tag in listOf("off", "on", "icon", "both", "menu")) assertEquals(40.dp, height(tag), tag)
        assertEquals(20f, beside("off", "Off"), 1f)
        assertEquals(20f + 14f + 6f, beside("on", "On"), 1f)
        assertEquals(20f + 16f + 6f, beside("both", "Both"), 1f)
    }

    @Test
    fun aDialogsOwnAreAsHighAsItsFields() {
        shown({ Dialog("Import", "Import", {}, {}, width = 700.dp) { it() } }) { asADialogs() }
        // A dialog that is a window of a program's own.
        shown({ DittoSized(DittoSizes.Standard, it) }) { asADialogs() }
    }

    @Test
    fun aDialogOpenedFromAPageIsNoneOfThePage() {
        shown({ DittoPage { Dialog("Import", "Import", {}, {}, width = 700.dp) { it() } } }) { asADialogs() }
        shown({ DittoPage { DittoSized(DittoSizes.Compact, it) } }) { assertEquals(32.dp, height("off")) }
    }

    @Test
    fun aPressJustBesideThePagesCrossRemoves() = runComposeUiTest {
        var removed = 0
        var changed = 0
        setContent { DittoTheme { DittoPage { Chip("panels", true, { changed++ }, Modifier.testTag("chip"), onRemove = { removed++ }) } } }
        onNodeWithTag("chip").performMouseInput { click(Offset(width - 6.5f * density, height / 2f)) }
        assertEquals(1 to 0, removed to changed)
        onNodeWithTag("chip").performMouseInput { click(Offset(20f * density, height / 2f)) }
        assertEquals(1 to 1, removed to changed)
    }
}
