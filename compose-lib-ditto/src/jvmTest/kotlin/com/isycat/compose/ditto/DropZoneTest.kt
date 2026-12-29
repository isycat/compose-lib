package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DropZoneTest {
    /** In a start page's column, 276 wide or less, its words show whole and the button stands under them. */
    @Test
    fun itsWordsShowWholeInANarrowColumn() {
        for (wide in listOf(276, 220)) runComposeUiTest {
            val kinds = "Documents, SVG, DXF, PNG, JPEG, WebP, AVIF"
            var chose = 0
            setContent { DittoTheme { DropZone(kinds, Modifier.width(wide.dp), "Drop a file anywhere to open it") { chose++ } } }
            for (words in listOf("Drop a file anywhere to open it", kinds)) {
                val laid = mutableListOf<TextLayoutResult>()
                onNodeWithText(words, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(laid)
                val text = laid.single()
                assertFalse(text.hasVisualOverflow || (0 until text.lineCount).any(text::isLineEllipsized), "\"$words\" is cut at $wide")
            }
            val said = onNodeWithText(kinds, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val button = onNodeWithText("Choose a file", useUnmergedTree = true)
            assertTrue(button.getUnclippedBoundsInRoot().top >= said.bottom, "the button is under the words at $wide")
            button.performClick()
            assertEquals(1, chose)
        }
    }
}
