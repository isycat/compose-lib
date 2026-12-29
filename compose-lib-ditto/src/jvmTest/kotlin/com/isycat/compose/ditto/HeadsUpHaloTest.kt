package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertTrue

/** What a drag has changed reads over a bright picture: the halo round it is dark enough beside every part of it. */
class HeadsUpHaloTest {
    private val ground = Color(0xFFE0A060)

    @Test
    fun theFigureTheNoteAndTheIconStandOnTheirHalo() {
        val scene = ImageComposeScene(600, 200, Density(2f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(ground), Alignment.Center) { HeadsUp("+12.50 mm", icon = DittoIcons.Lock, note = "large steps") }
            }
        }
        repeat(3) { scene.render(it * 100_000_000L) }
        val drawn = scene.render(900_000_000L).toComposeImageBitmap().toPixelMap()
        scene.close()
        fun darkest(across: IntRange, down: IntRange) = across.minOf { x -> down.minOf { y -> drawn[x, y].luminance() } }
        val most = ground.luminance() / 3
        assertTrue(darkest(200..500, 40..100) < most, "figure")
        assertTrue(darkest(100..135, 50..110) < most, "icon")
        assertTrue(darkest(240..360, 118..150) < most, "note")
        assertTrue(drawn[10, 100].luminance() > ground.luminance() * 0.98f, "the picture beside it is as it was")
    }
}
