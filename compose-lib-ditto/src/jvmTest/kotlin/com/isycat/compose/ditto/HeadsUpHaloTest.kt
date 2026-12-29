package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a drag has changed reads over a bright picture: the halo round it is dark enough beside every part of it. */
class HeadsUpHaloTest {
    private val ground = Color(0xFFE0A060)

    @Test
    fun theFigureTheNoteAndTheIconStandOnTheirHalo() {
        val drawn = drawn(ground) { HeadsUp("+12.50 mm", icon = DittoIcons.Lock, note = "large steps") }
        fun darkest(across: IntRange, down: IntRange) = across.minOf { x -> down.minOf { y -> drawn[x, y].luminance() } }
        val most = ground.luminance() / 3
        assertTrue(darkest(200..500, 40..100) < most, "figure")
        assertTrue(darkest(100..135, 50..110) < most, "icon")
        assertTrue(darkest(240..360, 118..150) < most, "note")
        assertTrue(drawn[10, 100].luminance() > ground.luminance() * 0.98f, "the picture beside it is as it was")
    }

    /** The halo is laid more than once and the letters are not, or they would come out bolder than their style. */
    @Test
    fun theLettersAreAsThinAsAnyText() {
        val surface = Scheme.Dark.colors.surface
        val haloed = drawn(surface) { HeadsUp("+12.50 mm", note = "large steps") }
        val plain = drawn(surface) {
            Column(Modifier, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Text("+12.50 mm", style = Ditto.type.headsUp.copy(fontFeatureSettings = "tnum"), color = Ditto.colors.primary)
                Text("large steps", style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
            }
        }
        val other = (0 until 200).sumOf { y -> (0 until 600).count { x -> !alike(haloed[x, y], plain[x, y]) } }
        assertTrue((0 until 200).any { y -> (0 until 600).any { x -> plain[x, y] != plain[0, 0] } }, "nothing was drawn")
        assertEquals(0, other)
    }

    /** The same but for a step of rounding for each of the two halos, which no eye sees. */
    private fun alike(one: Color, other: Color) = maxOf(abs(one.red - other.red), abs(one.green - other.green), abs(one.blue - other.blue)) < 2.5f / 255

    private fun drawn(ground: Color, content: @Composable () -> Unit): PixelMap {
        val scene = ImageComposeScene(600, 200, Density(2f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.fillMaxSize().background(ground), Alignment.Center) { content() } }
        }
        repeat(3) { scene.render(it * 100_000_000L) }
        val picture = scene.render(900_000_000L).toComposeImageBitmap().toPixelMap()
        scene.close()
        return picture
    }
}
