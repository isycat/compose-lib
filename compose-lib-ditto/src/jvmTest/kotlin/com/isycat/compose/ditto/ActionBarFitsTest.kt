package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An action bar stays inside a narrow view, whatever its groups are: whole groups go under More, then the last tools of one too long by itself. */
@OptIn(ExperimentalTestApi::class)
class ActionBarFitsTest {
    @Test
    fun aGroupTooLongByItselfPutsItsLastToolsUnderMore() = runComposeUiTest {
        var width by mutableStateOf(1200.dp)
        val said = mutableListOf<String>()
        val place = BarPlace()
        setContent {
            DittoTheme(reduceMotion = true) {
                Box(Modifier.requiredWidth(width).height(300.dp).testTag("view")) {
                    ActionBar(listOf(List(16) { Tool("Tool $it", DittoIcons.Add) { said += "Tool $it" } }, listOf(Tool("Delete", DittoIcons.Delete) { said += "Delete" })), place)
                }
            }
        }
        fun out() = List(16) { "Tool $it" }.filter { onAllNodesWithContentDescription(it).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertEquals(16, out().size)
        for (wide in listOf(660.dp, 500.dp, 200.dp)) {
            width = wide
            waitForIdle()
            val view = onNodeWithTag("view").getUnclippedBoundsInRoot()
            assertTrue(out().size in 1..15, "at $wide: ${out()}")
            assertTrue(onNodeWithContentDescription("Tool 0").getUnclippedBoundsInRoot().left > view.left, "begins inside at $wide")
            assertTrue(onNodeWithContentDescription("More").getUnclippedBoundsInRoot().right < view.right, "ends inside at $wide")
        }
        width = 500.dp
        waitForIdle()
        for (name in listOf("Tool 15", "Delete")) {
            onNodeWithContentDescription("More").performClick()
            waitForIdle()
            onNodeWithText(name).performClick()
            waitForIdle()
        }
        assertEquals(listOf("Tool 15", "Delete"), said)
    }
}
