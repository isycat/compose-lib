package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The ground of a [SegmentedChoice] lies on the one chosen, whichever that is: names of different lengths tell the places apart. */
class ChoiceGroundTest {
    private val names = listOf("Round", "Oval", "Rectangle", "Soft")

    /** Which of [names] are lit after each of [picks], one after another; with [width] changed on the way it still stands right. */
    private fun check(fill: Boolean, touch: Boolean = false, tips: Boolean = false, density: Float = 1f) {
        var chosen by mutableStateOf(0)
        var wide by mutableStateOf(300)
        var ground = Color.Unspecified
        var track = Rect.Zero
        val scene = ImageComposeScene((700 * density).toInt(), (100 * density).toInt(), Density(density)) {
            DittoTheme(Scheme.Dark, touch = touch) {
                ground = Ditto.colors.secondaryContainer
                Box(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
                    SegmentedChoice(
                        names.mapIndexed { at, name -> Choice(at, name, tip = if (tips) "About $name" else "") }, chosen, {},
                        (if (fill) Modifier.width(wide.dp) else Modifier).onGloballyPositioned { track = it.boundsInRoot() }, fill,
                    )
                }
            }
        }
        try {
            var time = 0L
            fun lit(): Pair<Int, Int> {
                repeat(4) { scene.render(time); time += 1_000_000_000 }
                val drawn = scene.render(time).toComposeImageBitmap().toPixelMap()
                // Under the words, above the line.
                val y = track.bottom.roundToInt() - (4 * density).roundToInt()
                val on = (track.left.roundToInt()..<track.right.roundToInt()).filter { drawn[it, y] == ground }
                assertTrue(on.isNotEmpty(), "something is lit")
                assertEquals(on.last() - on.first() + 1, on.size, "it is one piece")
                return on.first() - track.left.roundToInt() to on.last() - track.left.roundToInt()
            }
            for (width in listOf(300, 420)) {
                wide = width
                val spans = names.indices.map { chosen = it; lit() }
                val said = "fill $fill, touch $touch, tips $tips, density $density, width $width: $spans"
                spans.zipWithNext { one, next -> assertTrue(next.first > one.second, said) }
                assertTrue(spans.first().first <= 8 * density && spans.last().second >= track.width - 1 - 8 * density, said)
                // Back to one from the middle, as the pointer takes them in any order.
                chosen = 2
                val again = lit()
                assertTrue(abs(again.first - spans[2].first) <= 1 && abs(again.second - spans[2].second) <= 1, said)
                if (!fill) break
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun itLiesOnTheOneChosen() = check(fill = false)

    @Test
    fun alsoWhereTheyFillARowThatGetsWider() = check(fill = true)

    @Test
    fun alsoWithTooltipsAndByTouch() {
        check(fill = true, tips = true)
        check(fill = false, touch = true)
    }

    @Test
    fun alsoOnAFineScreen() = check(fill = true, density = 1.5f)

    /** Beside an icon with a colour of its own, the word of one not chosen is as quiet as without. */
    @Test
    fun theWordBesideAColouredIconIsQuietUntilChosen() {
        for (group in listOf(false, true)) for (chosen in 0..1) {
            var quiet = Color.Unspecified
            var plain = Color.Unspecified
            val scene = ImageComposeScene(600, 100, Density(2f)) {
                DittoTheme(Scheme.Dark, touch = false) {
                    quiet = Ditto.colors.onSurfaceVariant
                    plain = Ditto.colors.onSurface
                    val choices = listOf(Choice(0, "Adds", DittoIcons.Add, color = Color.Green), Choice(1, "Takes", DittoIcons.Remove, color = Color.Red))
                    Box(Modifier.fillMaxSize().background(Color.Black)) { if (group) ButtonGroup(choices, chosen, {}) else SegmentedChoice(choices, chosen, {}) }
                }
            }
            try {
                val drawn = scene.render().toComposeImageBitmap().toPixelMap()
                val all = (0..<drawn.width).flatMap { x -> (0..<drawn.height).map { drawn[x, it] } }
                assertTrue(quiet in all, "the word not chosen is quiet")
                assertTrue(plain !in all, "and not as plain text")
            } finally {
                scene.close()
            }
        }
    }

    /** One that says what it means has its own ground and ink while chosen, and takes them along as the choice moves; the rest are as ever. */
    @Test
    fun theOneChosenIsInTheColoursOfItsTone() {
        for (scheme in listOf(Scheme.Dark, Scheme.Light, Scheme.Contrast)) for (group in listOf(false, true)) {
            var chosen by mutableStateOf(0)
            lateinit var colors: DittoColors
            val scene = ImageComposeScene(800, 100, Density(2f)) {
                DittoTheme(scheme, touch = false) {
                    colors = Ditto.colors
                    val choices = listOf(
                        Choice(0, "Error", DittoIcons.Add, tone = Tone.Failed), Choice(1, "Warning", DittoIcons.Add, tone = Tone.Warning),
                        Choice(2, "Off", tone = Tone.Quiet), Choice(3, "Plain"),
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black)) { if (group) ButtonGroup(choices, chosen, {}) else SegmentedChoice(choices, chosen, {}) }
                }
            }
            try {
                var time = 0L
                val grounds = listOf(colors.errorContainer, colors.warningContainer, colors.quietChosen, colors.secondaryContainer)
                val inks = listOf(colors.error, colors.warning, colors.onSurface, colors.onSecondaryContainer)
                for (at in listOf(0, 2, 1, 3, 0)) {
                    chosen = at
                    repeat(4) { scene.render(time); time += 1_000_000_000 }
                    val drawn = scene.render(time).toComposeImageBitmap().toPixelMap()
                    val all = (0..<drawn.width).flatMap { x -> (0..<drawn.height).map { drawn[x, it] } }.toSet()
                    val said = "$scheme, group $group, chosen $at"
                    assertTrue(grounds[at] in all, "its ground: $said")
                    assertTrue(inks[at] in all, "its ink: $said")
                    // The line round the track has the grey of light mode's quiet ground.
                    grounds.filter { it != grounds[at] && it != colors.outlineVariant }.forEach { assertTrue(it !in all, "no other's ground: $said") }
                }
            } finally {
                scene.close()
            }
        }
    }
}
