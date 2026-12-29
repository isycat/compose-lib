package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** An item is renamed by a double press, as by F2, where its menu has Rename. */
@OptIn(ExperimentalTestApi::class)
class ItemRenameTest {
    private var picked by mutableStateOf<String?>(null)
    private var naming by mutableStateOf<String?>(null)

    private fun shown(menu: List<MenuEntry>, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(reduceMotion = true) {
                Column(Modifier.width(320.dp)) {
                    ItemList(
                        listOf(ListItem("bore", "bore", field = { Button("Field", {}, Modifier.testTag("field")) }), ListItem("wall", "wall")),
                        picked, { picked = it }, menu = { menu }, naming = naming, onName = { _, _ -> naming = null },
                    )
                }
            }
        }
        test()
    }

    private val rename get() = listOf(MenuItem("Rename") { naming = "bore" })

    @Test
    fun aDoublePressRenamesAndLeavesItPicked() = shown(rename) {
        onNodeWithText("bore").performMouseInput { doubleClick(centerLeft + Offset(20f, 0f)) }
        waitForIdle()
        assertEquals("bore" to "bore", naming to picked)
    }

    @Test
    fun aDoublePressOnAPickedOneLeavesItPicked() = shown(rename) {
        picked = "bore"
        waitForIdle()
        onNodeWithText("bore").performMouseInput { doubleClick(centerLeft + Offset(20f, 0f)) }
        waitForIdle()
        assertEquals("bore" to "bore", naming to picked)
    }

    @Test
    fun twoSlowPressesOnlyPick() = shown(rename) {
        onNodeWithText("bore").performMouseInput {
            click(centerLeft + Offset(20f, 0f))
            advanceEventTime(1_000)
            click(centerLeft + Offset(20f, 0f))
        }
        waitForIdle()
        assertEquals(null to null, naming to picked)
    }

    @Test
    fun aDoublePressOnWhatStandsOnItRenamesNothing() = shown(rename) {
        onNodeWithTag("field", useUnmergedTree = true).performMouseInput { doubleClick(center) }
        waitForIdle()
        assertEquals(null, naming)
    }

    @Test
    fun withNoRenameInItsMenuTwoPressesAreTwo() = shown(emptyList()) {
        onNodeWithText("bore").performMouseInput { doubleClick(centerLeft + Offset(20f, 0f)) }
        waitForIdle()
        assertEquals(null to null, naming to picked)
    }
}
