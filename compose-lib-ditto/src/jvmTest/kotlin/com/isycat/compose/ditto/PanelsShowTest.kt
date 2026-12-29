package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.test.Test

/** Every panel shows as the view opens, whichever of them float. */
@OptIn(ExperimentalTestApi::class)
class PanelsShowTest {
    @Test
    fun dockedPanelsShowBesideFloatingOnes() {
        for (floating in listOf(emptyList(), listOf("b"), listOf("a", "b"), listOf("a", "b", "c"))) runComposeUiTest {
            val places = PanelPlaces(listOf("a"), listOf("b", "c"))
            floating.forEachIndexed { index, key -> places.change(key) { it.copy(at = DpOffset(400.dp, 50.dp + 200.dp * index)) } }
            val panels = listOf("a", "b", "c").map { key -> PanelSpec(key, "Panel $key") { Column { repeat(3) { Box(Modifier.height(20.dp)) { Text("Row $it") } } } } }
            setContent { DittoTheme(Scheme.Dark, touch = false) { Box(Modifier.size(1000.dp, 700.dp)) { PanelArea(places, panels) } } }
            for (panel in panels) onNodeWithText(panel.title).assertIsDisplayed()
        }
    }
}
