package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    /** Folded, three numbers fill the value column from edge to edge whatever they are, or go from edge to edge under the name: never anything between. */
    @Test
    fun foldedOnesFillTheValueColumnOrGoUnderTheName() {
        val short = listOf(1.0, 2.0, 3.0)
        val uneven = listOf(120.0, 45.5, 1.0)
        val long = listOf(-1200.55, 148.25, -1120.75)
        for ((wide, numbers, changed) in listOf(
            Triple(320.dp, listOf(-120.25, 148.25, -120.75), null), Triple(308.dp, short, null), Triple(309.dp, short, null), Triple(308.dp, uneven, null), Triple(308.dp, long, null), Triple(420.dp, long, null), Triple(420.dp, long, "0"), Triple(220.dp, long, "0"),
        )) for (name in listOf("Location", "Where the second handle stands")) runComposeUiTest {
            setContent {
                DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                    Panel("Transform", Modifier.width(wide)) {
                        AxisField(name, Part(numbers[0], {}), Part(numbers[1], {}), Part(numbers[2], {}), unit = Measure.Degrees, changed = changed)
                        PropertyRow("Width", changed = changed) { NumberField(1.0, {}, "Width", Modifier.weight(1f), unit = Measure.Centimetres) }
                    }
                }
            }
            val says = "$wide, $numbers, $changed, $name"
            val named = onNodeWithText(name).getUnclippedBoundsInRoot()
            val (x, y, z) = axes.map { onNodeWithContentDescription("$name $it").getUnclippedBoundsInRoot() }
            val other = onNodeWithContentDescription("Width").getUnclippedBoundsInRoot()
            // The names give way only as far as the longest of them, so a long one leaves too little here.
            val beside = if (wide == 320.dp) name == "Location" else numbers !== long || wide == 420.dp
            assertEquals(beside, x.top < named.bottom, says)
            assertEquals(if (beside) other.left else named.left, x.left, says)
            if (beside) assertTrue(named.right <= x.left, "$says: $named ends before $x")
            if (beside || changed == null) assertEquals(other.right, z.right, says)
            if (wide != 220.dp) assertEquals(listOf(x.right + 4.dp, y.right + 4.dp), listOf(y.left, z.left), says)
            if (numbers === short) assertEquals(x.width.value, z.width.value, 1f, says)
        }
    }

    /** In a narrow panel every row's values move left together, for the panel's width alone: not as a number grows, and never over a name. */
    @Test
    fun theColumnGivesWayForAllRowsAlike() {
        fun left(wide: Dp, x: Double, vararg names: String): Dp {
            var left = 0.dp
            runComposeUiTest {
                setContent {
                    DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                        Panel("Move", Modifier.width(wide)) {
                            names.forEach { PropertyRow(it) { NumberField(1.0, {}, "$it value") } }
                            AxisField("Location", Part(x, {}), Part(2.0, {}), Part(3.0, {}))
                        }
                    }
                }
                val lefts = names.map { onNodeWithContentDescription("$it value").getUnclippedBoundsInRoot().left }
                left = lefts.first()
                assertEquals(1, lefts.toSet().size, "$wide: $lefts")
                names.forEach { assertTrue(onNodeWithText(it).getUnclippedBoundsInRoot().right <= left, "$it at $wide") }
                val place = onNodeWithContentDescription("Location X").getUnclippedBoundsInRoot()
                if (place.top < onNodeWithText("Location").getUnclippedBoundsInRoot().bottom) assertEquals(left, place.left, "$wide, $x")
            }
            return left
        }
        assertEquals(108.dp, left(400.dp, 1.0, "Moving"))
        assertEquals(left(320.dp, 1.0, "Moving"), left(320.dp, -120.55, "Moving"))
        val narrow = left(300.dp, 1.0, "Moving", "Name")
        assertTrue(narrow < 108.dp, "$narrow")
        assertEquals(narrow, left(300.dp, -1200.55, "Moving", "Name"))
        assertEquals(108.dp, left(300.dp, 1.0, "Moving", "A name longer than its column"))
    }

    /** The values of all items of a list begin at one place, whichever of them holds several numbers, and as one of them is folded. */
    @Test
    fun theItemsOfAListShareOneColumn() = runComposeUiTest {
        var opened by mutableStateOf(setOf("a", "b"))
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Panel("Face adjustments", Modifier.width(300.dp)) {
                    ItemList(
                        listOf(
                            ListItem("a", "Top", open = "a" in opened, settings = {
                                PropertyRow("Axis") { NumberField(1.0, {}, "Axis", Modifier.weight(1f)) }
                                PropertyRow("Angle") { NumberField(1.0, {}, "Angle", Modifier.weight(1f)) }
                            }),
                            ListItem("b", "Side", open = "b" in opened, settings = { AxisField("Location", Part(-12.5, {}), Part(2.0, {}), Part(3.0, {})) }),
                        ), null, {},
                    )
                }
            }
        }
        fun at(name: String) = onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
        assertEquals(listOf(at("Location X").left, at("Location X").left), listOf(at("Axis").left, at("Angle").left))
        assertEquals(at("Angle").right, at("Location Z").right)
        assertTrue(at("Location X").top < onNodeWithText("Location").getUnclippedBoundsInRoot().bottom, "beside its name")
        val shared = at("Location X").left
        assertTrue(shared < 120.dp, "$shared")
        opened = setOf("b")
        waitForIdle()
        assertTrue(at("Location X").left <= shared)
        // Without the numbers the names have their whole column again.
        opened = setOf("a")
        waitForIdle()
        assertEquals(120.dp, at("Axis").left)
    }

    /** Two and three without an axis keep to the same column, a link at its end too. */
    @Test
    fun pairsAndTriplesFillTheValueColumn() = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Panel("Size", Modifier.width(320.dp)) {
                    PairField("Size", "W" to "H", Part(1200.5, {}), Part(4.0, {}), unit = Measure.Millimetres, linked = true)
                    TripleField("Box", Triple("W", "H", "D"), Part(12.0, {}), Part(4.0, {}), Part(3.0, {}))
                    PropertyRow("Width") { NumberField(1.0, {}, "Width") }
                }
            }
        }
        fun at(name: String) = onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
        val other = at("Width")
        // Theirs are the places of the numbers, behind the letters.
        assertTrue(listOf("Size W", "Box W").all { at(it).left - other.left in 8.dp..32.dp })
        assertEquals(listOf(other.right, other.right), listOf(at(DittoWords().proportionsKept).right, at("Box D").right + 6.dp))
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
    fun aLongNameIsCutAtItsColumnAndTheValuesStay() = unfolded("The place of the second handle", 240.dp) {
        val name = onNodeWithText("The place of the second handle").getUnclippedBoundsInRoot()
        val other = onNodeWithContentDescription("Width").getUnclippedBoundsInRoot()
        val places = axes.map { onNodeWithContentDescription("The place of the second handle $it").getUnclippedBoundsInRoot() }
        assertEquals(List(3) { other.left to other.right }, places.map { it.left to it.right })
        assertTrue(name.right <= places[0].left && name.bottom <= places[0].bottom, "$name beside ${places[0]}")
    }

    @Test
    fun byTouchTheNameStandsAbove() = unfolded("Location", 300.dp, touch = true) {
        val name = onNodeWithText("Location").getUnclippedBoundsInRoot()
        assertTrue(onNodeWithContentDescription("Location X").getUnclippedBoundsInRoot().top >= name.bottom)
    }
}
