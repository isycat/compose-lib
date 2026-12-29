package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A switch that is off is seen whole in every scheme: its track on what it stands on, and its knob on the track. */
class SwitchColorsTest {
    /** The track and the knob of a switch that is off, as drawn. */
    private fun off(scheme: Scheme, touch: Boolean): Pair<Color, Color> {
        val scene = ImageComposeScene(100, 80, Density(1f)) {
            DittoTheme(scheme, touch = touch, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(Ditto.colors.surfaceLow).padding(10.dp)) { Switch(false, {}, "Snap to grid") }
            }
        }
        try {
            repeat(3) { scene.render(it * 1_000_000_000L) }
            val drawn = scene.render(4_000_000_000).toComposeImageBitmap().toPixelMap()
            val middle = 10 + if (touch) 16 else 12
            return drawn[10 + (if (touch) 42 else 36), middle] to drawn[10 + (if (touch) 16 else 12), middle]
        } finally {
            scene.close()
        }
    }

    private fun contrast(one: Color, other: Color): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun itsTrackAndItsKnobAreSeen() {
        for (scheme in Scheme.entries) for (touch in listOf(false, true)) {
            val (track, knob) = off(scheme, touch)
            assertTrue(contrast(track, scheme.colors.surfaceLow) > 1.5f, "$scheme, touch $touch: the track on a panel")
            assertTrue(contrast(knob, track) > 3f, "$scheme, touch $touch: the knob on its track")
        }
    }

    @Test
    fun inLightItsKnobIsTheAccentAndElsewhereAsTheText() {
        assertEquals(Color(0xFFC9C0E2) to LightColors.primary, off(Scheme.Light, false))
        assertEquals(Color(0xFF37364B) to DarkColors.onSurface, off(Scheme.Dark, false))
        assertEquals(ContrastColors.primaryContainer to ContrastColors.onSurface, off(Scheme.Contrast, false))
    }

    @Test
    fun whatIsChosenInLightKeepsItsColour() = assertEquals(Color(0xFFE4DEF6), LightColors.primaryContainer)
}
