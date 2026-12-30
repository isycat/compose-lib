package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An open sketch: its colours and widths by state, where its sizes are written, and its signs. */
@OptIn(ExperimentalTestApi::class)
class SketchTest {
    /** The colours down the middle of what [draw] draws on black, 100 by 100. */
    private fun down(draw: DrawScope.(DittoColors) -> Unit): List<Color> {
        var column = emptyList<Color>()
        runComposeUiTest {
            setContent {
                DittoTheme {
                    val colors = Ditto.colors
                    Canvas(Modifier.requiredSize(100.dp).background(Color.Black).testTag("sketch")) { draw(colors) }
                }
            }
            val pixels = onNodeWithTag("sketch").captureToImage().toPixelMap()
            column = List(100) { pixels[50, it] }
        }
        return column
    }

    private fun wide(state: SketchState, picked: Boolean = false, hovered: Boolean = false) = down { colors ->
        // Whole pixels at 50: a width of 1.5 covers 50 and a quarter of each beside it, and 2.5 three quarters.
        sketchCurve(listOf(Offset(0f, 50.5f), Offset(100f, 50.5f)), colors, state, picked, hovered)
    }

    @Test
    fun aCurveSaysByItsColourWhetherItIsHeldAndByItsWidthWhatIsUnderThePointer() {
        val picked = Color(0xFFFFB86B)
        assertEquals(Color(0xFFBCB1F1), wide(SketchState.FREE)[50])
        assertEquals(picked, wide(SketchState.CONFLICT, picked = true)[50])
        assertEquals(3, setOf(SketchState.FREE, SketchState.DEFINED, SketchState.CONFLICT).map { wide(it)[50] }.toSet().size)
        assertTrue(wide(SketchState.FREE)[51].red < wide(SketchState.FREE, hovered = true)[51].red)
        assertEquals(wide(SketchState.FREE)[50], wide(SketchState.FREE, hovered = true)[50])
    }

    @Test
    fun aPointIsThreeAndOneUnderThePointerFive() {
        fun lit(hovered: Boolean) = down { sketchPoint(Offset(50f, 50f), it, SketchState.FREE, hovered = hovered) }.count { it.red > 0.4f }
        assertEquals(6 to 10, lit(false) to lit(true))
    }

    private val plain = Density(1f)
    private val text = IntSize(40, 14)

    @Test
    fun aSizeStandsInItsLineBesideAShortOneAndPastAVeryShortOne() {
        fun at(length: Float) = with(plain) { placeOf(SketchSize.Span(Offset(0f, 100f), Offset(length, 100f), Offset(0f, -1f), ""), text) }
        val inside = assertNotNull(at(200f))
        assertEquals(Offset(100f, 72f) to true, inside.centre to inside.gap)
        // 28 off, and beside its line by half its height and 4.
        val beside = assertNotNull(at(40f))
        assertEquals(Offset(20f, 72f - 11f) to false, beside.centre to beside.gap)
        // Past the arrow of 8, its tail of 6, 4 of room, the 4 round the text and half of that.
        assertEquals(Offset(10f + 8 + 6 + 4 + 4 + 20, 72f), assertNotNull(at(10f)).centre)
        assertNull(at(3f))
    }

    @Test
    fun textReadsUprightAlongItsLine() {
        fun turn(to: Offset) = with(plain) { assertNotNull(placeOf(SketchSize.Radius(Offset.Zero, to, ""), text)).angle }
        assertEquals(0f, turn(Offset(-200f, 0f)))
        assertEquals(-45f, turn(Offset(200f, -200f)), 0.01f)
        assertEquals(90f, turn(Offset(0f, 200f)), 0.01f)
    }

    @Test
    fun textsKeepClearOfEachOtherAndOfPanels() {
        val here = Label(Place(Offset(100f, 100f), 0f, gap = false), text, isFixed = false)
        val places = apart(listOf(here, here), 2f, emptyList())
        assertEquals(listOf(Offset(100f, 100f), Offset(100f, 116f)), places.map { it?.centre })
        val panel = Rect(0f, 0f, 200f, 120f)
        val clear = assertNotNull(apart(listOf(here), 2f, listOf(panel)).single())
        assertTrue(clear.centre.y - text.height / 2 >= panel.bottom)
        val dragged = Label(here.place, text, isFixed = true)
        assertEquals(Offset(100f, 100f), apart(listOf(here, dragged), 2f, emptyList())[1]?.centre)
    }

    private fun ComposeUiTest.middle(name: String) = onNodeWithContentDescription(name).getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 to (it.top + it.bottom) / 2 }

    @Test
    fun signsAtOnePlaceStandSideBySideAndAreHoveredAndPressed() = runComposeUiTest {
        val heard = mutableListOf<Any>()
        val at = Offset(100f, 100f)
        setContent {
            DittoTheme {
                Box(Modifier.requiredSize(300.dp)) {
                    SketchMarks(
                        listOf(SketchMark(1, SketchConstraintKind.LEVEL, at, "Level"), SketchMark(2, SketchConstraintKind.EQUAL, at, "Equal")),
                        onHover = { key, on -> heard += key to on },
                        onPress = { key, _ -> heard += key },
                    )
                }
            }
        }
        val (first, second) = middle("Level") to middle("Equal")
        assertEquals(20f, (second.first - first.first).value, 0.01f)
        assertEquals(first.second, second.second)
        onNodeWithContentDescription("Equal").performMouseInput { click() }
        assertEquals(setOf<Any>(2 to true, 2), heard.take(2).toSet())
    }

    @Test
    fun aSizeOpensItsFieldWhereItStands() = runComposeUiTest {
        var opened: Any? = null
        var open: Any? by mutableStateOf(null)
        setContent {
            DittoTheme {
                Box(Modifier.requiredSize(300.dp)) {
                    SketchSizes(
                        listOf(SketchSize.Span(Offset(50f, 150f), Offset(250f, 150f), Offset(0f, 1f), "12.5", key = "a")),
                        SketchSizeActions(onOpen = { opened = it }), open = open,
                    ) { Box(Modifier.requiredSize(160.dp, 30.dp).testTag("field")) }
                }
            }
        }
        onNodeWithText("12.5").performClick()
        assertEquals("a", opened)
        open = opened
        waitForIdle()
        val field = onNodeWithTag("field").getUnclippedBoundsInRoot()
        assertEquals(150.dp to 178.dp, (field.left + field.right) / 2 to (field.top + field.bottom) / 2)
        onNodeWithText("12.5").assertDoesNotExist()
    }

    /** A size that is typed: its field is as wide as its text needs, and nothing of the size's line shows through it. */
    private fun typedSize(field: @androidx.compose.runtime.Composable () -> Unit, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme {
                Box(Modifier.requiredSize(300.dp).background(Color.Black).testTag("view")) {
                    // Its text leaves a gap far narrower than the field: the line would run on under it.
                    SketchSizes(listOf(SketchSize.Span(Offset(20f, 150f), Offset(280f, 150f), Offset(0f, 1f), "4")), typed = 0, field = field)
                }
            }
        }
        waitForIdle()
        check()
        val pixels = onNodeWithTag("view").captureToImage()
        System.getenv("SKETCH_PICTURES")?.let { javax.imageio.ImageIO.write(pixels.toAwtImage(), "png", java.io.File(it, "typed-${System.nanoTime()}.png")) }
        val at = onNodeWithTag("field").getUnclippedBoundsInRoot()
        // Down the field just within its ends, above and below where text can be, all is one ground.
        val map = pixels.toPixelMap()
        val ground = map[at.left.value.toInt() + 5, at.top.value.toInt() + 6]
        for (y in at.top.value.toInt() + 6..at.bottom.value.toInt() - 6) assertEquals(ground, map[at.left.value.toInt() + 5, y])
        assertEquals(1f, ground.alpha)
    }

    @Test
    fun aSizeBeingDrawnIsAsWideAsItsText() {
        var short = 0.dp
        typedSize({ OnModelText("40", {}, "Size", Modifier.testTag("field"), live = true) }) { short = onNodeWithTag("field").getUnclippedBoundsInRoot().let { it.right - it.left } }
        assertTrue(short in 28.dp..60.dp, "$short")
        typedSize({ OnModelText("40 + width / 2", {}, "Size", Modifier.testTag("field"), live = true) }) {
            assertTrue(onNodeWithTag("field").getUnclippedBoundsInRoot().let { it.right - it.left } > short + 40.dp)
        }
    }

    @Test
    fun aSizeThatStandsIsAsWideAsItsNumber() {
        for (focused in listOf(true, false)) typedSize({ OnModelField(40.0, {}, "Size", Modifier.testTag("field"), unit = Measure.Millimetres, width = androidx.compose.ui.unit.Dp.Unspecified, focused = focused) }) {
            val wide = onNodeWithTag("field").getUnclippedBoundsInRoot().let { it.right - it.left }
            assertTrue(wide in 40.dp..90.dp, "$focused $wide")
        }
    }

    @Test
    fun aUnitOfASizeIsSmallerThanItsNumber() {
        fun small(text: String) = sizeWords(text).let { drawn -> drawn.text to drawn.spanStyles.map { drawn.text.substring(it.start, it.end) } }
        assertEquals("40\u202Fmm" to listOf("mm"), small("40 mm"))
        assertEquals("R 2.5\u202Fcm" to listOf("cm"), small("R 2.5cm"))
        assertEquals("10\u202Fmm + 5\u202Fmm / 2" to listOf("mm", "mm"), small("10 mm + 5 mm / 2"))
        assertEquals("1\u00A0234\u00A0567.25\u202Fmm" to listOf("mm"), small("1234567.25 mm"))
        assertEquals("90°" to emptyList(), small("90 deg"))
        for (plain in listOf("40", "1482.6", "26.565°", "len_10mm", "width * 2", "4 mmm", "M8x1.25mm")) assertEquals(plain to emptyList(), small(plain))
    }
}
