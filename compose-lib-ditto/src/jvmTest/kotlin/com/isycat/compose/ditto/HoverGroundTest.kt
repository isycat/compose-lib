package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the pointer lights: no ground comes under words that lie on the surface itself, and what their press works on answers. */
class HoverGroundTest {
    /** Where the pictures without and with the pointer at [at] differ, both in dp of a surface 288 wide that starts at 20, 20. */
    private fun lit(at: Offset, content: @Composable () -> Unit): IntRect? {
        val scene = ImageComposeScene(WIDE, HIGH, Density(1f)) {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(Ditto.colors.surfaceLow).padding(20.dp)) { Box(Modifier.width(288.dp)) { content() } }
            }
        }
        try {
            var time = 0L
            fun drawn(): PixelMap {
                repeat(6) { time += 100_000_000; scene.render(time).close() }
                return scene.render(time).toComposeImageBitmap().toPixelMap()
            }
            val rest = drawn()
            scene.sendPointerEvent(PointerEventType.Move, at + Offset(20f, 20f))
            val over = drawn()
            val changed = (0 until WIDE * HIGH).filter { apart(rest[it % WIDE, it / WIDE], over[it % WIDE, it / WIDE]) > 0.004f }
            if (changed.isEmpty()) return null
            return IntRect(changed.minOf { it % WIDE } - 20, changed.minOf { it / WIDE } - 20, changed.maxOf { it % WIDE } - 19, changed.maxOf { it / WIDE } - 19)
        } finally {
            scene.close()
        }
    }

    private fun apart(a: Color, b: Color) = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))

    @Test
    fun aSwitchsRowLightsItsSwitchAlone() {
        for (on in listOf(true, false, null)) assertEquals(IntRect(244, 4, 288, 28), lit(NAME) { SwitchRow("Print backs", on, {}) }, "$on")
    }

    @Test
    fun aRowThatCannotBeSwitchedLightsNothing() = assertNull(lit(NAME) { SwitchRow("Print backs", true, {}, enabled = false) })

    @Test
    fun aTickedRowLightsItsBoxAlone() {
        val box = assertNotNull(lit(Offset(40f, 14f)) { CheckRow("Outline", false, {}) })
        assertTrue(box.right <= 16 && box.width <= 16, "$box")
    }

    /** Folded, open, without an arrow or a program's own once-off: the same light, from side to side and gone half way down. */
    @Test
    fun aHeadingLightsFromItsTopEdge() {
        val panels: Map<String, @Composable () -> Unit> = mapOf(
            "open" to { Panel("Grid", onFold = {}) { Text("In it") } },
            "folded" to { Panel("Grid", folded = true, onFold = {}) { Text("In it") } },
            "empty" to { Panel("Grid", onFold = {}, empty = true) {} },
            "fixed" to { Panel("Grid") { Text("In it") } },
            "one-off" to { OneOffPanel("Grid", {}, {}) { Text("In it") } },
        )
        for ((name, panel) in panels) {
            val light = assertNotNull(lit(NAME, panel), name)
            // Its top corners are the panel's, and its last rows are too faint to count.
            assertTrue(light.top <= 1 && light.bottom in 10..18 && light.left <= 4 && light.right >= 284, "$name $light")
        }
    }

    /** On one of its buttons the heading stays lit, and the button has its own tone. */
    @Test
    fun aHeadingStaysLitOnItsButtons() {
        val lit = assertNotNull(lit(Offset(234f, 18f)) { Panel("Cards", onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}) }) { Text("In it") } })
        assertTrue(lit.left <= 4 && lit.right >= 284 && lit.top <= 1 && lit.bottom in 30..36, "$lit")
    }

    /** Its arrow only shows whether it is open: the pointer on it lights what it does anywhere else on the heading. */
    @Test
    fun aHeadingsArrowHasNoGround() {
        val panel: @Composable () -> Unit = { Panel("Cards", onFold = {}) { Text("In it") } }
        assertEquals(lit(NAME, panel), assertNotNull(lit(Offset(268f, 18f), panel)))
    }

    /** A docked one is flush with the window, and has none. */
    @Test
    fun aDockedHeadingLightsNothing() = assertNull(lit(NAME) { Panel("Grid", docked = Edge.Right, onFold = {}) { Text("In it") } })

    /** Words that press, in no box of their own. A section's arrow comes, at the heading's end. */
    @Test
    fun wordsOnTheSurfaceGetNoGround() {
        val parts: Map<String, @Composable () -> Unit> = mapOf(
            "axes" to { AxisField("Position", Part(1.0, {}), Part(2.0, {}), Part(3.0, {})) },
            "fact" to { StatusLine(listOf(Fact("Example fact", onClick = {})), emptyList()) },
            "dimension" to { DimensionText(120.5, null, onOpen = {}) },
        )
        for ((name, part) in parts) assertNull(lit(Offset(8f, 10f), part), name)
        val arrow = assertNotNull(lit(NAME) { Section("Sizes") {} })
        assertTrue(arrow.left >= 270, "$arrow")
    }

    private companion object {
        const val WIDE = 340
        const val HIGH = 200
        val NAME = Offset(30f, 18f)
    }
}
