package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** That a hint is there by the time something is cut off, looked at frame by frame. */
class HintsInTimeTest {
    /** What a frame shows of the red thing: its first and last row, and how strong the last of it is, 1 where it is cut off hard. */
    private data class Seen(val top: Int, val bottom: Int, val last: Float) {
        val high get() = bottom - top + 1
    }

    private class Film(private val content: @Composable BoxScope.() -> Unit) : AutoCloseable {
        val scene = ImageComposeScene(400, 600, Density(1f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = false) { Box(Modifier.fillMaxSize().background(Color.Black), content = content) }
        }
        private var time = 0L

        fun frames(count: Int, high: Int = 600): List<Seen?> = List(count) {
            val picture = scene.render(time * 1_000_000)
            time += 16
            System.getProperty("ditto.pictures")?.let { File(it, "hints").apply { mkdirs() }.resolve("${"%06d".format(time)}.png").writeBytes(picture.encodeToData()!!.bytes) }
            val pixels = picture.toComposeImageBitmap().toPixelMap()
            fun red(y: Int) = pixels[40, y].let { it.red - it.green }
            val rows = (0 until high).filter { red(it) > 0.08f }
            if (rows.isEmpty()) null else Seen(rows.first(), rows.last(), red(rows.last()))
        }

        fun rest() {
            frames(2)
            time += 500
            frames(2)
        }

        override fun close() = scene.close()
    }

    private fun red(key: String, high: () -> Dp) = PanelSpec(key, key) { Box(Modifier.fillMaxWidth().height(high()).background(Color.Red)) }
    private fun blue(key: String, high: Dp) = PanelSpec(key, key) { Box(Modifier.fillMaxWidth().height(high).background(Color.Blue)) }

    /** Of what is [whole] pixels high, no frame shows a hard cut where more than a few of them are missing. */
    private fun neverCut(seen: List<Seen?>, whole: Int) = seen.forEachIndexed { at, one ->
        if (one != null && one.high < whole - 12) assertTrue(one.last < 0.35f, "frame $at: $seen")
    }

    @Test
    fun aPanelThatOpensFadesTheOneItPushesDownBeforeThatIsCutOff() {
        val places = PanelPlaces(listOf("a", "b"), emptyList(), setOf("a"))
        Film { PanelArea(places, listOf(blue("a", 300.dp), red("b") { 400.dp })) }.use { film ->
            film.rest()
            assertEquals(1f, film.frames(1).single()!!.last, 0.02f)
            places.show("a")
            val opening = film.frames(30)
            neverCut(opening, 400)
            // Nor does it lose its height for a frame as the other one appears.
            assertTrue(opening.zipWithNext().all { (one, next) -> next!!.high <= one!!.high && one.high - next.high < 90 }, "$opening")
            assertTrue(opening.last()!!.last < 0.2f)
        }
    }

    @Test
    fun aPanelThatOpensTooTallFadesAtItsEdgeAsItGoesDown() {
        val places = PanelPlaces(listOf("a"), emptyList(), setOf("a"))
        Film { PanelArea(places, listOf(red("a") { 900.dp })) }.use { film ->
            film.rest()
            places.show("a")
            val opening = film.frames(30).filterNotNull()
            neverCut(opening.drop(4), 900)
            assertTrue(opening.zipWithNext().all { (one, next) -> next.bottom >= one.bottom - 1 }, "$opening")
        }
    }

    @Test
    fun aSectionThatOpensFadesWhatWontFit() {
        var open by mutableStateOf(false)
        val panel = PanelSpec("a", "a") {
            Box(Modifier.fillMaxWidth().height(400.dp).background(Color.Red))
            Section("More", open, { open = it }) { Box(Modifier.fillMaxWidth().height(300.dp).background(Color.Red)) }
        }
        Film { PanelArea(PanelPlaces(listOf("a"), emptyList()), listOf(panel)) }.use { film ->
            film.rest()
            open = true
            val opening = film.frames(30).filterNotNull()
            // Once it reaches the foot, 16 above the window's edge.
            opening.filter { it.bottom > 580 }.forEach { assertTrue(it.last < 0.45f, "$opening") }
            assertTrue(opening.last().last < 0.2f && opening.last().bottom > 550, "$opening")
        }
    }

    @Test
    fun aColumnThatScrollsAsAWholeFadesAtItsFootAndAtItsTop() {
        val keys = listOf("a", "b", "c", "d", "e")
        val places = PanelPlaces(keys, emptyList(), setOf("a"))
        Film { PanelArea(places, listOf(blue("a", 300.dp)) + keys.drop(1).map { key -> red(key) { 300.dp } }) }.use { film ->
            film.rest()
            places.show("a")
            val opening = film.frames(30)
            opening.filterNotNull().filter { it.bottom > 580 }.forEach { assertTrue(it.last < 0.4f, "$opening") }
        }
    }

    @Test
    fun whatNoLongerFitsAtOnceFadesWithinAFewFrames() {
        var high by mutableStateOf(300.dp)
        Film { PanelArea(PanelPlaces(listOf("a"), emptyList()), listOf(red("a") { high })) }.use { film ->
            film.rest()
            high = 900.dp
            val grown = film.frames(12)
            assertTrue(grown[2]!!.last < 0.95f && grown[6]!!.last < 0.2f, "grown: $grown")
            high = 400.dp
            film.rest()
            assertEquals(1f, film.frames(1).single()!!.last, 0.02f, "it fits")
            film.scene.constraints = androidx.compose.ui.unit.Constraints.fixed(400, 400)
            val lower = film.frames(12, 400)
            assertTrue(lower[2]!!.last < 0.95f && lower[6]!!.last < 0.2f, "a lower window: $lower")
        }
    }

    @Test
    fun anAreaOpensWithItsHintAndItsHeights() {
        Film { PanelArea(PanelPlaces(listOf("a", "b", "c"), emptyList()), listOf(red("a") { 900.dp }, blue("b", 30.dp), blue("c", 30.dp))) }.use { film ->
            val shown = film.frames(20).filterNotNull()
            assertEquals(1, shown.distinct().size, "$shown")
            assertTrue(shown.first().last < 0.2f, "$shown")
        }
    }

    @Test
    fun aHintIsGoneWhereEverythingWasScrolledTo() {
        val state = androidx.compose.foundation.ScrollState(Int.MAX_VALUE)
        Film { ScrollColumn(Modifier.width(300.dp).height(200.dp), state) { Box(Modifier.fillMaxWidth().height(380.dp).background(Color.Red)) } }.use { film ->
            film.rest()
            assertEquals(1f, film.frames(1).single()!!.last, 0.02f)
        }
    }
}
