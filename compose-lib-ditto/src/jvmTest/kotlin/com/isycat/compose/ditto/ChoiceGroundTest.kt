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
}
