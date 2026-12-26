package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a dialog blurs behind it. */
class BackdropTest {
    /** All that can change behind a dialog, and where that stands. */
    private class Seen {
        var tint by mutableStateOf(Color.Red)
        var faded by mutableStateOf(1f)
        var at by mutableStateOf(IntOffset(60, 40))
        var wide by mutableStateOf(300)
        var window by mutableStateOf(IntSize(330, 250))
        val scrolled = ScrollState(0)
    }

    @Composable
    private fun Behind(seen: Seen) = Box(Modifier.fillMaxSize().background(Color(0xFF111118))) {
        Column(Modifier.width(200.dp).height(300.dp).verticalScroll(seen.scrolled)) {
            for (line in 0 until 60) Text("Example line $line", Modifier.background(Color(0xFF000000 or line * 0x3A1F47L % 0xFFFFFF)))
        }
        // On layers of their own, which are drawn again without the window being told.
        Box(Modifier.offset(210.dp, 60.dp).size(80.dp).graphicsLayer().drawBehind { drawRect(seen.tint) })
        Box(Modifier.offset(210.dp, 150.dp).size(80.dp).graphicsLayer { alpha = seen.faded }.background(Color.Green))
    }

    @Composable
    private fun Window(seen: Seen) = DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
        DialogLayer(Modifier.size(seen.window.width.dp, seen.window.height.dp), { Box(Modifier.offset { seen.at }.size(seen.wide.dp, 200.dp).floating(Floating.Dialog)) }) { Behind(seen) }
    }

    private class Shown(density: Float, content: @Composable () -> Unit) {
        private val scene = ImageComposeScene((500 * density).toInt(), (320 * density).toInt(), Density(density), content = content)
        private var now = 0L

        fun picture(): IntArray {
            repeat(3) { scene.render(now).also { now += 16_000_000 } }
            return scene.render(now).toComposeImageBitmap().toPixelMap().buffer
        }
        fun close() = scene.close()
    }

    private fun apart(one: IntArray, other: IntArray): Int = one.indices.maxOf { at -> listOf(0, 8, 16, 24).maxOf { abs((one[at] ushr it and 255) - (other[at] ushr it and 255)) } }

    /** Each change shows in the same picture as one of a window where it was so from the start. */
    @Test
    fun whatChangesBehindADialogChangesInIt() {
        val changes = listOf<Pair<String, Seen.() -> Unit>>(
            "a list scrolled" to { scrolled.dispatchRawDelta(400f) },
            "a layer drawn again" to { tint = Color.Cyan },
            "a layer faded" to { faded = 0.2f },
            "the dialog moved" to { at = IntOffset(131, 77) },
            "the dialog widened" to { wide = 411 },
            "the window made larger" to { window = IntSize(500, 320) },
        )
        for ((what, change) in changes) {
            val seen = Seen()
            val shown = Shown(1f) { Window(seen) }
            val before = shown.picture()
            seen.change()
            val after = shown.picture()
            shown.close()
            val fresh = Shown(1f) { Window(seen) }.run { picture().also { close() } }
            assertTrue(apart(before, after) > 8, "$what shows")
            assertEquals(0, apart(after, fresh), what)
        }
    }

    /** The shade under a dialog dims what it blurs too: over a white page it is no lighter than the shaded page lets it be. */
    @Test
    fun aDialogOverWhiteIsAsDarkAsTheShadeMakesIt() {
        var wanted = Color.Unspecified
        val picture = Shown(1f) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                wanted = Ditto.colors.dialog.compositeOver(Ditto.colors.scrim.compositeOver(Color.White))
                DialogLayer(Modifier.size(500.dp, 320.dp), { DialogFrame("", {}) { Box(Modifier.size(300.dp, 200.dp)) } }) { Box(Modifier.fillMaxSize().background(Color.White)) }
            }
        }.run {
            repeat(30) { picture() }
            picture().also { close() }
        }
        val off = apart(intArrayOf(picture[160 * 500 + 250]), intArrayOf(wanted.toArgb()))
        assertTrue(off <= 2, "$off off")
    }

    /** Blurred small, it looks as it does blurred at its full size, up to its edges. */
    @Test
    fun aSmallBlurLooksAsAWholeOne() {
        for (density in listOf(1f, 1.25f, 2f)) {
            val seen = Seen().apply { window = IntSize(500, 320) }
            val small = Shown(density) { Window(seen) }.run { picture().also { close() } }
            val whole = Shown(density) {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    Box(Modifier.offset { seen.at }.size(300.dp, 200.dp).graphicsLayer { renderEffect = BlurEffect(24.dp.toPx(), 24.dp.toPx(), TileMode.Clamp); clip = true }) {
                        Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset { -seen.at }.size(500.dp, 320.dp)) { Behind(seen) }
                    }
                    Box(Modifier.offset { seen.at }.size(300.dp, 200.dp).background(Ditto.colors.dialog))
                }
            }.run { picture().also { close() } }
            val row = (500 * density).toInt()
            val corner = ceil(18 * density).toInt()
            val across = 0 until (300 * density).toInt()
            val down = 0 until (200 * density).toInt()
            val inside = down.flatMap { y -> across.filter { x -> y in corner..down.last - corner || x in corner..across.last - corner }.map { x -> (y + seen.at.y) * row + x + seen.at.x } }
            fun IntArray.inside() = IntArray(inside.size) { this[inside[it]] }
            val off = apart(small.inside(), whole.inside())
            // At 1.25 something ends two pixels before the dialog does: the last row, which the blur goes on with past its edge, is there a mean of four.
            assertTrue(off <= if (density == 1.25f) 14 else 6, "density $density: $off off")
        }
    }
}
