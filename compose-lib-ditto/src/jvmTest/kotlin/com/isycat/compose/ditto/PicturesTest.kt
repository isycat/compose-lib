package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What is drawn from finished pictures, against the same drawn as it is. */
class PicturesTest {
    /** Whichever scene is the first makes the pictures of Compose's own kind possible. */
    @BeforeTest
    fun scene() = ImageComposeScene(1, 1).close()

    private val sheet = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

    private fun drawn(wide: Int, high: Int, density: Float, draw: DrawScope.() -> Unit): ImageBitmap = ImageBitmap(wide, high).also { image ->
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(image), Size(wide.toFloat(), high.toFloat())) {
            drawRect(Color(0xFF446688))
            draw()
        }
    }

    /** By how much the most different pixel differs, in steps of 255. */
    private fun apart(one: ImageBitmap, other: ImageBitmap): Int {
        val (a, b) = one.toPixelMap() to other.toPixelMap()
        return (0..<a.height).maxOf { y -> (0..<a.width).maxOf { x -> a[x, y].let { p -> b[x, y].let { q -> maxOf(abs(p.red - q.red), abs(p.green - q.green), abs(p.blue - q.blue)) } } } }.let { Math.round(it * 255) }
    }

    private fun surface(shape: Shape, density: Float, ground: Color = Color(0xE615151D)) = Surface(shape, Elevation.Popup, 1f, Color.White.copy(alpha = 0.12f), ground, density, LayoutDirection.Ltr)

    @Test
    fun aSurfaceLooksTheSameFromItsPicture() {
        // The last two are lower than a picture's ends together. One without a ground is what a blurred dialog stands in.
        for (shape in listOf(RoundedCornerShape(18.dp), sheet)) for (ground in listOf(Color(0xE615151D), Color.Transparent)) for ((wide, high) in listOf(800 to 700, 803 to 611, 803 to 480, 800 to 261)) {
            val surface = surface(shape, 1f, ground)
            val plain = drawn(wide, high, 1f) { inset(100f) { surface.draw(this, surface.edge(this), Shadows()) } }
            val pictured = drawn(wide, high, 1f) { inset(100f) { assertTrue(Pictures().surface(this, surface, Shadows()), "$wide by $high has room for its picture") } }
            assertTrue(apart(plain, pictured) <= 3, "$shape, $ground, $wide by $high: ${apart(plain, pictured)} apart")
        }
    }

    /** A narrow one is drawn as it is: it would need a picture for each size it takes. */
    @Test
    fun aNarrowSurfaceHasNoPicture() {
        drawn(300, 300, 1f) { inset(50f) { assertFalse(Pictures().surface(this, surface(sheet, 1f), Shadows())) } }
    }

    @Test
    fun aShadeCoversAllAndNoMore() {
        val shade = Color(0x4708080C)
        val plain = drawn(700, 500, 1f) { inset(33f, 21f, 40f, 30f) { drawRect(shade) } }
        val pictured = drawn(700, 500, 1f) { inset(33f, 21f, 40f, 30f) { Pictures().shade(this, shade) } }
        assertTrue(apart(plain, pictured) <= 1, "${apart(plain, pictured)} apart")
        assertEquals(Color(0xFF446688), pictured.toPixelMap()[660, 400])
    }

    /** A button's ground is filled as its shape: it has to look as one cut to it, and what is in it is still cut. */
    @Test
    fun aButtonsGroundLooksTheSameFilledAsCut() {
        fun shown(look: @Composable (Shape) -> Unit) = ImageComposeScene(120, 60, Density(1f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.fillMaxSize().background(Color.Black).padding(10.dp)) { look(RoundedCornerShape(14.dp)) } }
        }.let { scene -> scene.render(0).toComposeImageBitmap().also { scene.close() } }
        for (inside in listOf(Color.Transparent, Color.Red)) {
            val cut = shown { Box(Modifier.size(90.dp, 28.dp).clip(it).background(Color.White).background(inside)) }
            val filled = shown { Box(Modifier.size(90.dp, 28.dp).pressable(it, ground = Color.White) {}.background(inside)) }
            assertTrue(apart(cut, filled) <= 2, "$inside: ${apart(cut, filled)} apart")
            assertEquals(Color.Black, filled.toPixelMap()[10, 10], "$inside: its corner")
        }
    }
}
