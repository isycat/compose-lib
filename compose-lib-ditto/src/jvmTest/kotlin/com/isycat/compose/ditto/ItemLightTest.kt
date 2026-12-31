package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A list tells which of its pieces the pointer is on, in one column or several, and whether it is put in order by hand or not. */
@OptIn(ExperimentalTestApi::class)
class ItemLightTest {
    private fun told(wide: Int, ordered: Boolean, several: Boolean) = runComposeUiTest {
        val keys = mutableStateListOf("a", "b", "c", "d")
        val told = mutableListOf<String?>()
        setContent {
            DittoTheme(reduceMotion = true) {
                Box(Modifier.size(700.dp, 400.dp).testTag("room")) {
                    val items = keys.map { ListItem(it, "Item $it") }
                    val list = Modifier.width(wide.dp).fillMaxWidth()
                    if (several) ItemList(items, emptySet<String>(), {}, list, onMove = if (ordered) { _, _ -> } else null, onLight = { told += it })
                    else ItemList(items, null, {}, list, onMove = if (ordered) { _, _ -> } else null, onLight = { told += it })
                }
            }
        }
        fun to(x: Float, y: Float) {
            onNodeWithTag("room").performMouseInput { moveTo(Offset(x, y)) }
            waitForIdle()
        }
        to(690f, 390f)
        assertEquals(emptyList(), told)
        to(60f, 10f)
        assertEquals("a", told.last())
        to(65f, 12f)
        assertEquals(listOf<String?>("a"), told, "told once")
        to(60f, 46f)
        assertEquals("b", told.last())
        to(690f, 390f)
        assertEquals(null, told.last())
        // One that goes under the pointer: what comes in its place may be told of next, but never what is gone.
        to(60f, 10f)
        assertEquals("a", told.last())
        keys.clear()
        waitForIdle()
        assertEquals(null, told.last())
    }

    @Test
    fun oneColumn() = listOf(true, false).forEach { ordered -> listOf(true, false).forEach { told(180, ordered, it) } }

    @Test
    fun severalColumns() = told(600, ordered = false, several = false)
}
