package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/** How far along a number stands is seen by its fill, not only by the line at its foot. */
class NumberFillTest {
    private fun near(a: Color, b: Color, what: String) = assertTrue(
        listOf(a.red - b.red, a.green - b.green, a.blue - b.blue).all { abs(it) < 0.012f }, "$what: $a is not $b",
    )

    @Test
    fun aFullFieldAndAHalfOne() {
        for (value in listOf(12.5, 25.0)) {
            var at = Rect.Zero
            lateinit var colors: DittoColors
            val scene = ImageComposeScene(240, 80, Density(1f)) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    colors = Ditto.colors
                    Box(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
                        NumberField(value, {}, "Depth", Modifier.width(200.dp).onGloballyPositioned { at = it.boundsInRoot() }, limits = Limits(0.0, 25.0))
                    }
                }
            }
            try {
                scene.render(0)
                val drawn = scene.render(1_000_000_000).toComposeImageBitmap().toPixelMap()
                val y = at.top.roundToInt() + 5
                val foot = at.bottom.roundToInt() - 3
                val (filled, beyond) = (at.left + 80).roundToInt() to (at.right - 20).roundToInt()
                val empty = drawn[filled, at.top.roundToInt() + 1]
                val fill = Color(0xFF4D456B).copy(alpha = 0.52f).compositeOver(empty)
                near(drawn[filled, y], fill, "fill at $value")
                near(drawn[filled, foot], colors.primary.copy(alpha = 0.63f).compositeOver(fill), "line at $value")
                near(drawn[beyond, y], if (value == 25.0) fill else empty, "right end at $value")
            } finally {
                scene.close()
            }
        }
    }
}
