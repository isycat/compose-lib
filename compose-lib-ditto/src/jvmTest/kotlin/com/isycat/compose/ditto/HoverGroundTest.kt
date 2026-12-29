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

    @Test
    fun aHeadingLightsItsArrowAlone() {
        for (folded in listOf(true, false)) {
            val arrow = assertNotNull(lit(NAME) { Panel("Grid", folded = folded, onFold = {}) { Text("In it") } })
            assertEquals(listOf(252, 284, 32), listOf(arrow.left, arrow.right, arrow.height), "$arrow")
        }
    }

    /** Its button lights, and not the arrow too, which that doesn't press. */
    @Test
    fun aHeadingsButtonLightsItselfAlone() {
        val lit = assertNotNull(lit(Offset(234f, 18f)) { Panel("Cards", onFold = {}, actions = { IconButton(DittoIcons.Add, "Add", {}) }) { Text("In it") } })
        assertEquals(218 to 250, lit.left to lit.right)
    }

    @Test
    fun aHeadingThatDoesNotFoldLightsNothing() = assertNull(lit(NAME) { Panel("Grid") { Text("In it") } })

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
