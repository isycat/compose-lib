package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AxisFieldTest {
    private val axes = listOf("X", "Y", "Z")

    private fun unfolded(name: String, wide: Dp, touch: Boolean = false, changed: String? = null, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = touch, reduceMotion = true) {
                Panel("Transform", Modifier.width(wide).testTag("panel")) {
                    AxisField(name, Part(4.95, {}), Part(32.56, {}), Part(0.08, {}), unit = Measure.Centimetres, changed = changed)
                    PropertyRow("Width") { NumberField(1.0, {}, "Width", unit = Measure.Centimetres) }
                }
            }
        }
        onNodeWithText(name).performClick()
        waitForIdle()
        System.getenv("AXIS_PICTURES")?.let { folder ->
            val picture = onNodeWithTag("panel").captureToImage()
            val pixels = IntArray(picture.width * picture.height).also { picture.readPixels(it) }
            val saved = java.awt.image.BufferedImage(picture.width, picture.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            saved.setRGB(0, 0, picture.width, picture.height, pixels, 0, picture.width)
            javax.imageio.ImageIO.write(saved, "png", java.io.File(folder, "${name.take(8)}-${wide.value.toInt()}-$touch-${changed != null}.png"))
        }
        check()
    }

    /** Folded, they are as wide as each other and begin and end where the other rows' values do, or go from edge to edge under the name. */
    @Test
    fun foldedOnesAreAlikeAndLineUp() {
        for ((wide, long, changed) in listOf(Triple(308.dp, false, null), Triple(308.dp, true, null), Triple(308.dp, true, "0"), Triple(220.dp, true, "0"))) runComposeUiTest {
            setContent {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    Panel("Transform", Modifier.width(wide)) {
                        AxisField("Location", Part(if (long) -1200.5 else 1.0, {}), Part(2.0, {}), Part(3.0, {}), unit = Measure.Degrees, changed = changed)
                        PropertyRow("Width") { NumberField(1.0, {}, "Width", unit = Measure.Centimetres) }
                    }
                }
            }
            val says = "$wide, $long, $changed"
            val name = onNodeWithText("Location").getUnclippedBoundsInRoot()
            val (x, y, z) = axes.map { onNodeWithContentDescription("Location $it").getUnclippedBoundsInRoot() }
            val other = onNodeWithContentDescription("Width").getUnclippedBoundsInRoot()
            val beside = wide == 308.dp
            if (!beside || !long) assertEquals(listOf(x.width.value, x.width.value), listOf(y.width.value, z.width.value), says)
            assertEquals(listOf(x.top, x.top), listOf(y.top, z.top), says)
            assertEquals(beside, x.top < name.bottom, says)
            if (beside && long) assertTrue(x.left >= name.right - 1.dp && y.left > x.right && x.left <= other.left + 2.dp, "$says: $x between $name and $other") else assertEquals(if (beside) other.left.value else name.left.value, x.left.value, 1f, says)
            assertEquals(other.right.value - if (beside && changed != null) 26f else 0f, z.right.value, 2f, says)
            if (changed != null && !beside) assertTrue(onNodeWithContentDescription("0", substring = true).getUnclippedBoundsInRoot().bottom <= x.top, "$says: the way back on the name's line")
        }
    }

    @Test
    fun theFirstValueStandsOnTheNamesOwnRowAndTheOthersUnderIt() = unfolded("Location", 300.dp) {
        val name = onNodeWithText("Location").getUnclippedBoundsInRoot()
        val (x, y, z) = axes.map { onNodeWithContentDescription("Location $it").getUnclippedBoundsInRoot() }
        val other = onNodeWithContentDescription("Width").getUnclippedBoundsInRoot()
        assertTrue(name.top >= x.top && name.bottom <= x.bottom, "$name beside $x")
        assertEquals(listOf(other.left, other.left, other.left), listOf(x.left, y.left, z.left))
        assertEquals(listOf(other.right, other.right, other.right), listOf(x.right, y.right, z.right))
        assertEquals(listOf(x.bottom + 6.dp, y.bottom + 6.dp), listOf(y.top, z.top))
    }

    @Test
    fun aChangedOneKeepsItsWayBackOnTheNamesRow() = unfolded("Location", 300.dp, changed = "0, 0, 0") {
        val x = onNodeWithContentDescription("Location X").getUnclippedBoundsInRoot()
        val back = onNodeWithContentDescription("0, 0, 0", substring = true).getUnclippedBoundsInRoot()
        assertTrue(back.left >= x.right && back.top >= x.top && back.bottom <= x.bottom, "$back beside $x")
    }

    @Test
    fun aNameWithNoRoomBesideItKeepsItsOwnRow() = unfolded("The place of the second handle", 240.dp) {
        val name = onNodeWithText("The place of the second handle").getUnclippedBoundsInRoot()
        val places = axes.map { onNodeWithContentDescription("The place of the second handle $it").getUnclippedBoundsInRoot() }
        assertTrue(places[0].top >= name.bottom, "$name above ${places[0]}")
        assertEquals(1, places.map { it.left to it.width }.distinct().size)
    }

    @Test
    fun byTouchTheNameStandsAbove() = unfolded("Location", 300.dp, touch = true) {
        val name = onNodeWithText("Location").getUnclippedBoundsInRoot()
        assertTrue(onNodeWithContentDescription("Location X").getUnclippedBoundsInRoot().top >= name.bottom)
    }
}
