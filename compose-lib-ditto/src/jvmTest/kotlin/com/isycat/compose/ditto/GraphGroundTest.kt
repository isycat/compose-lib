package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The dots behind a graph, by the grid's opacity. */
@OptIn(ExperimentalTestApi::class)
class GraphGroundTest {
    @Test
    fun theDotsFollowTheGridsOpacityAndStayAsTheyAreWithoutOne() = runComposeUiTest {
        val look = GraphLook(Offset(50f, 50f))
        lateinit var colors: DittoColors
        setContent {
            DittoTheme {
                colors = Ditto.colors
                // Dots large enough to have pixels of their whole color.
                CompositionLocalProvider(LocalDensity provides Density(4f)) {
                    Box(Modifier.requiredSize(60.dp).background(colors.surface).graphGround(look).testTag("ground"))
                }
            }
        }
        fun pixels() = onNodeWithTag("ground").captureToImage().toPixelMap()
        fun colorsIn() = pixels().let { map -> (0 until map.width).flatMap { x -> (0 until map.height).map { y -> map[x, y] } } }.toSet()
        fun shows(color: Color) = assertTrue(colorsIn().any { abs(it.red - color.red) + abs(it.green - color.green) + abs(it.blue - color.blue) < 0.02f }, "no $color in ${colorsIn()}")
        fun set(opacity: Float?) { runOnIdle { look.gridOpacity = opacity } }

        shows(colors.outlineVariant)
        set(0f)
        assertEquals(1, colorsIn().size)
        set(GridLook.OPACITY)
        shows(colors.gridLine.copy(alpha = GridLook.strong(GridLook.OPACITY)).compositeOver(colors.surface))
        set(1f)
        shows(colors.gridLine)
        set(null)
        shows(colors.outlineVariant)
    }
}
