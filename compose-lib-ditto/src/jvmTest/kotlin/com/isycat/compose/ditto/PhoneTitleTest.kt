package com.isycat.compose.ditto

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test

/** The title bar under 600 wide with no document in front. */
@OptIn(ExperimentalTestApi::class)
class PhoneTitleTest {
    @Test
    fun aProgramWithoutAStartPageSaysItsName() {
        for (starts in listOf(true, false)) runComposeUiTest {
            setContent {
                DittoTheme(Scheme.Dark, touch = true, reduceMotion = true) {
                    TitleBar("Example", onHome = if (starts) ({}) else null, atHome = true, tabs = TabSet(emptyList(), null, onFront = {}, onAdd = {}))
                }
            }
            onNodeWithText("Example").run { if (starts) assertDoesNotExist() else assertExists() }
        }
    }
}
