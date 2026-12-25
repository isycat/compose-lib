package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** An icon filled once for all that show it looks as Compose's own image of it does. */
class IconsTest {
    private fun drawn(density: Float, look: @Composable () -> Unit): List<Color> {
        val scene = ImageComposeScene(60, 60, Density(density)) { DittoTheme { Box(Modifier.fillMaxSize().background(Color.White), Alignment.Center) { look() } } }
        try {
            val pixels = scene.render().toComposeImageBitmap().toPixelMap()
            return List(60 * 60) { pixels[it % 60, it / 60] }
        } finally {
            scene.close()
        }
    }

    @Test
    fun anIconLooksAsComposesOwn() {
        for (icon in listOf(DittoIcons.Edit, DittoIcons.History, DittoIcons.ViewInAr)) for (density in listOf(1f, 1.25f, 1.5f, 2f)) for (tint in listOf(Color.Black, Color(0x80AA3366))) {
            assertTrue(IconPictures.holds(icon))
            val own = drawn(density) { Image(icon, null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(tint)) }
            val ours = drawn(density) { Icon(icon, null, size = 18.dp, tint = tint) }
            val most = own.zip(ours).maxOf { (a, b) -> maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue)) * 255 }
            assertTrue(most <= 1.01f, "${icon.name} at $density in $tint differs by $most")
        }
    }

    @Test
    fun aPictureIsKeptForItsIconAndSize() {
        val pictures = IconPictures()
        assertSame(pictures.of(DittoIcons.Edit, 18), pictures.of(DittoIcons.Edit, 18))
        assertEquals(20, pictures.of(DittoIcons.Edit, 20).width)
    }

    /** Parts of their own strength, strokes and icons that turn round where one reads from the right stay as Compose draws them. */
    @Test
    fun whatIsMoreThanOneShapeIsLeftToCompose() {
        fun icon(mirrored: Boolean = false, parts: ImageVector.Builder.() -> Unit) = ImageVector.Builder("i", 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored).apply(parts).build()
        val square = addPathNodes("M4 4h16v16H4Z")
        val black = SolidColor(Color.Black)
        assertFalse(IconPictures.holds(icon { addPath(square, fill = black); addPath(square, fill = black) }))
        assertFalse(IconPictures.holds(icon { addPath(square, stroke = black, strokeLineWidth = 2f) }))
        assertFalse(IconPictures.holds(icon { addPath(square, fill = black, fillAlpha = 0.3f) }))
        assertFalse(IconPictures.holds(icon(mirrored = true) { addPath(square, fill = black) }))
        assertTrue(IconPictures.holds(icon { addPath(square, fill = black) }), "one with no group round it")
    }
}
