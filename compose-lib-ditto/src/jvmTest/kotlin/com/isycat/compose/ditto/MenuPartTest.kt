package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A grid of pictures in a menu, as the symbols a button in a field puts in. */
@OptIn(ExperimentalTestApi::class)
class MenuPartTest {
    @Test
    fun aMenuHoldsAGridThatScrollsByItself() = runComposeUiTest {
        var picked by mutableStateOf<Int?>(null)
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 700.dp)) {
                    Menu(
                        {}, entries = { listOf(MenuPart(320.dp) { PickerGrid(List(60) { Pick(it, "Symbol $it") {} }, null, { picked = it }, "Find a symbol", columns = 4, height = 200.dp) }) },
                    )
                }
            }
        }
        waitForIdle()
        val search = onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        assertTrue(search.right - search.left in 280.dp..320.dp, "$search")
        onNode(hasSetTextAction()).performTextInput("57")
        waitForIdle()
        onNodeWithText("Symbol 57").assertIsDisplayed().performClick()
        assertEquals(57, picked)
    }
}
