package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A panel that a cross closes, as find and replace: it never folds, and its cross stands where another's arrow does. */
@OptIn(ExperimentalTestApi::class)
class PanelCrossTest {
    @Test
    fun itHasNoArrowAndNeverFolds() = runComposeUiTest {
        // Kept folded from before it had a cross.
        val places = PanelPlaces(emptyList(), listOf("find"), setOf("find"))
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 400.dp).testTag("room")) {
                    PanelArea(places, listOf(PanelSpec("find", "Find", actions = { IconButton(DittoIcons.Close, "Close", {}, Modifier.testTag("cross")) }, folds = false) { Text("Matches") }))
                }
            }
        }
        waitForIdle()
        onNodeWithText("Matches").assertExists()
        // The panel's edge is 10 from the room's, and the cross 4 inside it.
        assertEquals(onNodeWithTag("room").getBoundsInRoot().right - 14.dp, onNodeWithTag("cross").getBoundsInRoot().right)
        onNodeWithText("Find").performClick()
        waitForIdle()
        onNodeWithText("Matches").assertExists()
    }
}
