package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

/** The line round a choice in one track is whole wherever the choice stands, also where what is around it cuts off all that lies outside. */
class ChoiceLineTest {
    private val choices = listOf(Choice(0, "One"), Choice(1, "Two"), Choice(2, "Three"))

    private fun check(where: String, around: @Composable (@Composable () -> Unit) -> Unit) {
        for (toggles in listOf(false, true)) for (density in listOf(1f, 1.25f, 1.5f, 2f)) {
            var line = Color.Unspecified
            var at = Rect.Zero
            val scene = ImageComposeScene((340 * density).toInt(), (200 * density).toInt(), Density(density)) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    line = Ditto.colors.outlineVariant
                    val placed = Modifier.fillMaxWidth().onGloballyPositioned { at = it.boundsInRoot() }
                    Box(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
                        around {
                            if (toggles) SegmentedToggles(choices, setOf(0, 2), {}, placed, fill = true) else SegmentedChoice(choices, 0, {}, placed, fill = true)
                        }
                    }
                }
            }
            try {
                scene.render(0)
                val drawn = scene.render(1_000_000_000).toComposeImageBitmap().toPixelMap()
                val (left, top) = at.left.roundToInt() to at.top.roundToInt()
                val (right, bottom) = at.right.roundToInt() - 1 to at.bottom.roundToInt() - 1
                val said = "$where, ${if (toggles) "toggles" else "choice"}, density $density"
                // Past the corners, on what is chosen and on what is not.
                for (x in left + (12 * density).toInt()..right - (12 * density).toInt() step 7) {
                    assertEquals(line, drawn[x, top], "$said: top at $x")
                    assertEquals(line, drawn[x, bottom], "$said: bottom at $x")
                }
                for (y in top + (12 * density).toInt()..bottom - (12 * density).toInt()) {
                    assertEquals(line, drawn[left, y], "$said: left at $y")
                    assertEquals(line, drawn[right, y], "$said: right at $y")
                }
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun firstInAPanel() = check("first in a panel") { Panel("Design", Modifier.width(300.dp)) { it() } }

    @Test
    fun aloneInWhatScrolls() = check("alone in what scrolls") { ScrollColumn(Modifier.width(300.dp)) { it() } }

    @Test
    fun byItself() = check("by itself") { Box(Modifier.width(300.dp)) { it() } }
}
