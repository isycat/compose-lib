package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The handles on a model and the view cube, used with a pointer. */
@OptIn(ExperimentalTestApi::class)
class ViewTest {
    private val drags = mutableListOf<HandleDrag>()
    private val said = mutableListOf<String>()
    /** Whether what the handles stand in takes each movement for its own. */
    private var taken = false
    private val actions = object : HandleActions {
        override fun onDrag(drag: HandleDrag) { drags += drag }
        override fun onDrop(drag: HandleDrag) { drags += drag; said += "drop" }
        override fun onBack(handle: Handle) { said += "back" }
        override fun onPress(handle: Handle, part: HandlePart) { said += "press $part" }
    }

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) { Box(Modifier.size(400.dp).testTag("room").focusable().takesMoves { taken }) { content() } } }
        test()
    }

    private fun ComposeUiTest.mouse(does: MouseInjectionScope.() -> Unit) {
        onNodeWithTag("room").performMouseInput(does)
        waitForIdle()
    }

    private fun MouseInjectionScope.drag(from: Offset, to: Offset) {
        moveTo(from)
        press()
        moveTo((from + to) / 2f)
        moveTo(to)
        release()
    }

    /** Seen from the front, X right and Z up, two pixels to a unit, the handle in the middle of the view. */
    private val front = ParallelSight(Turn.looking(Vec3.Y), Offset(200f, 200f), 2.0)

    @Composable
    private fun View(handle: Handle, sight: Sight = front) = Box(Modifier.fillMaxSize().handles(listOf(handle), { sight }, actions))

    private fun near(expected: Double, got: Double) = assertTrue(abs(expected - got) < 1e-3, "$got, not $expected")

    @Test
    fun anArrowMovesAlongItselfAlone() = shown({ View(MoveHandle(0, Vec3.Zero)) }) {
        mouse { drag(Offset(250f, 200f), Offset(290f, 230f)) }
        val last = drags.last()
        assertEquals(HandlePart.Arrow(0), last.part)
        near(20.0, last.by.x)
        near(0.0, last.by.z)
        near(20.0, last.along)
        assertEquals(listOf("drop"), said)
    }

    @Test
    fun aSquareMovesAcrossItsPlaneAndTheCubeFreely() = shown({ View(MoveHandle(0, Vec3.Zero)) }) {
        mouse { drag(Offset(228f, 172f), Offset(248f, 152f)) }
        assertEquals(HandlePart.Square(1), drags.last().part)
        near(10.0, drags.last().by.x)
        near(10.0, drags.last().by.z)
        mouse { drag(Offset(200f, 200f), Offset(180f, 210f)) }
        assertEquals(HandlePart.Centre, drags.last().part)
        near(-10.0, drags.last().by.x)
        near(-5.0, drags.last().by.z)
    }

    @Test
    fun aPressWithoutADragOpensTheSizeAndEmptyGroundIsTheViews() = shown({ View(FaceArrow("top", Vec3.Zero, Vec3.Z)) }) {
        mouse { moveTo(Offset(200f, 180f)); press(); release() }
        assertEquals(listOf("press Arrow(axis=0)"), said)
        mouse { drag(Offset(60f, 60f), Offset(90f, 90f)) }
        assertTrue(drags.isEmpty())
    }

    @Test
    fun whatAFormulaPlacesIsNotHeld() = shown({ View(MoveHandle(0, Vec3.Zero, drags = setOf(2))) }) {
        mouse { drag(Offset(250f, 200f), Offset(290f, 200f)) }
        assertTrue(drags.isEmpty())
        mouse { drag(Offset(200f, 150f), Offset(200f, 130f)) }
        near(10.0, drags.last().along)
    }

    // The Y ring faces the eye; angles grow anticlockwise as Y comes at the eye, so clockwise as it goes away from it.
    @Test
    fun aRingTurnsByFivesAndMoreThanOnceRound() = shown({ View(RotateRings(0, Vec3.Zero)) }) {
        val round = listOf(51f to 0f, 0f to 51f, -51f to 0f, 0f to -51f)
        mouse {
            moveTo(Offset(251f, 210f))
            press()
            repeat(6) { round[(it + 1) % 4].let { (x, y) -> moveTo(Offset(200f + x, 200f + y)) } }
            release()
        }
        val last = drags.last()
        assertIs<HandlePart.Ring>(last.part)
        assertEquals(0.0, abs(last.turned) % 5)
        assertTrue(abs(last.turned) > 500, "${last.turned}")
        assertTrue(last.turned > 0, "${last.turned}")
    }

    @Test
    fun theBallAmongTheRingsTurnsAsTheViewFaces() = shown({ View(RotateRings(0, Vec3.Zero, centre = true)) }) {
        mouse {
            moveTo(Offset(204f, 200f))
            press()
            moveTo(Offset(240f, 200f))
            moveTo(Offset(200f, 240f))
            release()
        }
        assertEquals(HandlePart.Centre, drags.last().part)
        assertEquals(90.0, abs(drags.last().turned))
        assertEquals(Vec3.Zero, drags.last().by)
    }

    @Test
    fun aViewWithItsOwnPointerAsksWhatIsUnderIt() = with(Density(2f)) {
        val twice = ParallelSight(Turn.looking(Vec3.Y), Offset(200f, 200f), 2.0)
        val aside = ParallelSight(turned(145.0, 28.0), Offset(200f, 200f), 2.0)
        val move = MoveHandle("move", Vec3.Zero)
        assertEquals(move to HandlePart.Arrow(0), handleAt(listOf(move), twice, Offset(200f + 170f + 16f, 200f)))
        assertEquals(null, handleAt(listOf(move), twice, Offset(200f + 170f + 20f, 200f)))
        assertEquals(HandlePart.Centre, handleAt(listOf(RotateRings(0, Vec3.Zero, centre = true)), aside, Offset(200f, 200f))?.second)
        assertEquals(null, handleAt(listOf(RotateRings(0, Vec3.Zero)), aside, Offset(200f, 200f)))
    }

    @Test
    fun aBallScalesAwayFromTheMiddle() = shown({ View(ScaleHandle(0, Vec3.Zero)) }) {
        mouse { drag(Offset(279f, 200f), Offset(364f, 200f)) }
        near(2.0, drags.last().scaled)
        assertEquals(Vec3.Zero, drags.last().by)
        mouse { drag(Offset(279f, 200f), Offset(20f, 200f)) }
        near(0.01, drags.last().scaled)
    }

    @Test
    fun escapeTakesADragBack() = shown({ View(MoveHandle(0, Vec3.Zero)) }) {
        onNodeWithTag("room").requestFocus()
        mouse { moveTo(Offset(250f, 200f)); press(); moveTo(Offset(290f, 200f)) }
        onNodeWithTag("room").performKeyInput { pressKey(Key.Escape) }
        val far = drags.size
        mouse { moveTo(Offset(320f, 200f)); release() }
        assertEquals(far, drags.size)
        assertEquals(listOf("back"), said)
    }

    @Test
    fun whatIsAroundTakesADragBack() = shown({ View(MoveHandle(0, Vec3.Zero)) }) {
        mouse { moveTo(Offset(250f, 200f)); press(); moveTo(Offset(252f, 200f)) }
        taken = true
        mouse { moveTo(Offset(290f, 200f)); release() }
        assertEquals(emptyList(), said)
        taken = false
        mouse { moveTo(Offset(250f, 200f)); press(); moveTo(Offset(290f, 200f)) }
        taken = true
        mouse { moveTo(Offset(320f, 200f)); release() }
        assertEquals(listOf("back"), said)
        taken = false
        mouse { drag(Offset(250f, 200f), Offset(290f, 200f)) }
        assertEquals(listOf("back", "drop"), said)
    }

    @Test
    fun stepsAreRoundForTheZoom() {
        assertEquals(5.0, stepFor(1.0))
        assertEquals(50.0, stepFor(1.0, Steps.Large))
        assertEquals(0.05, stepFor(0.01))
        assertEquals(1.0, stepFor(0.25))
        val drag = HandleDrag(MoveHandle(0, Vec3.Zero), HandlePart.Arrow(0), Vec3.Zero, 0.0, 0.0, 1.0, Steps.Round, 0.05, Offset.Zero)
        assertEquals(12.4, drag.rounded(12.37))
    }

    @Test
    fun aTurnGoesTheShortWay() {
        val from = turned(10.0, 20.0)
        val to = turned(200.0, -40.0)
        near(1.0, from.towards(to, 0.0).facing dot from.facing)
        near(1.0, from.towards(to, 1.0).facing dot to.facing)
        near(1.0, from.towards(to, 1.0).right dot to.right)
        val quarter = Turn.looking(Vec3.Y).towards(Turn.looking(Vec3.X), 0.5)
        near(0.7071068, quarter.facing.x)
        near(0.7071068, quarter.facing.y)
    }

    @Test
    fun theCubeLooksFromWhatIsPressedThenFromBehind() {
        var turn = Turn.looking(Vec3(-1.0, 1.0, -1.0))
        var dragged = Offset.Zero
        shown({ ViewCube({ turn }, { turn = it }, { dragged += it }) }) {
            // The front face is the left of the two sides seen.
            mouse { moveTo(Offset(43f, 69f)); press(); release() }
            near(1.0, turn.facing dot Vec3.Y)
            near(1.0, turn.up dot Vec3.Z)
            mouse { moveTo(Offset(60f, 60f)); press(); release() }
            near(1.0, turn.facing dot -Vec3.Y)
            mouse { drag(Offset(60f, 60f), Offset(80f, 70f)) }
            assertEquals(Offset(20f, 10f), dragged)
        }
    }

    @Test
    fun aDragCarriesTheCubeToTheNearestPlace() {
        val turn = Turn.looking(Vec3(-1.0, 1.0, -1.0))
        var turned = 0
        val kept = mutableListOf<CubePlace>()
        val spot = CubeSpot { kept += it }
        shown({
            Box(Modifier.size(400.dp).testTag("view")) {
                CubeLanding(spot)
                ViewCube({ turn }, { turned++ }, spot, Modifier.align(spot.place.alignment).padding(10.dp))
            }
        }) {
            fun view(act: MouseInjectionScope.() -> Unit) {
                onNodeWithTag("view").performMouseInput(act)
                waitForIdle()
            }
            // Each step by itself: the cube goes along, so it is under the pointer again.
            fun carry(from: Offset, to: Offset, places: Int) {
                view { moveTo(from); press() }
                for (step in 1..10) view { moveTo(from + (to - from) * (step / 10f)) }
                assertTrue(spot.carried)
                near(0.0, (spot.shift - (to - from)).getDistance().toDouble())
                assertEquals(places, kept.size, "not before it is let go")
                view { release() }
                assertTrue(!spot.carried)
                assertEquals(Offset.Zero, spot.shift)
            }
            assertEquals(CubePlace.TopRight, spot.place, "until someone moves it")
            carry(Offset(330f, 70f), Offset(60f, 80f), 0)
            carry(Offset(70f, 70f), Offset(190f, 60f), 1)
            carry(Offset(200f, 70f), Offset(210f, 380f), 2)
            // Let go near where it stood, it stays, and nothing is said.
            carry(Offset(200f, 330f), Offset(220f, 312f), 3)
            assertEquals(listOf(CubePlace.TopLeft, CubePlace.Top, CubePlace.Bottom), kept)
            assertEquals(0, turned, "a drag turns nothing")
            view { moveTo(Offset(200f, 330f)); press(); release() }
            assertTrue(turned > 0, "a press still turns the view")
            assertEquals(CubePlace.Bottom, spot.place)
        }
    }

    /** As ditto3D's own cube was: every face one colour, and each axis well past the cube, to its letter. */
    @Test
    fun theAxesRunPastTheCubeToTheirLetters() {
        shown({ Box(Modifier.testTag("cube")) { ViewCube({ Turn.looking(Vec3(-1.0, -1.0, -1.0), Vec3.Y) }, {}, {}, upright = Upright.YUp) } }) {
            val seen = onNodeWithTag("cube").captureToImage().toPixelMap()
            assertEquals(120, seen.width)
            fun at(radius: Double, degrees: Double) = seen[(60 + radius * cos(Math.toRadians(degrees))).roundToInt(), (60 - radius * sin(Math.toRadians(degrees))).roundToInt()]
            // From a corner every axis starts in the middle, and the cube ends 39.6 from there: X right, Y up, Z left.
            val axes = listOf(DarkColors.axisX, DarkColors.axisY, DarkColors.axisZ)
            for ((index, degrees) in listOf(-30.0, 90.0, 210.0).withIndex()) {
                val (seen, wanted) = at(46.0, degrees) to axes[index]
                assertTrue(abs(seen.red - wanted.red) + abs(seen.green - wanted.green) + abs(seen.blue - wanted.blue) < 0.1f, "axis $index")
            }
            // On the top, the front and the right, near the corner of each, clear of its name.
            assertEquals(listOf(0xFF1D1C28.toInt()), listOf(83.0, 203.0, -37.0).map { at(33.0, it).toArgb() }.distinct())
        }
    }

    /** The outline is there while the cube is carried, and as far from the edges as the program stands the cube at that place. */
    @Test
    fun theOutlineStandsWhereEachPlaceSays() {
        val spot = CubeSpot(CubePlace.TopLeft)
        val asked = mutableListOf<CubePlace>()
        shown({
            Box(Modifier.size(400.dp).testTag("view")) {
                CubeLanding(spot) { place ->
                    asked += place
                    if (place.ordinal < 3) PaddingValues(top = 50.dp) else PaddingValues(bottom = 60.dp)
                }
                ViewCube({ Turn.looking(Vec3(-1.0, 1.0, -1.0)) }, {}, spot, Modifier.align(spot.place.alignment).padding(top = 50.dp))
            }
        }) {
            fun view(act: MouseInjectionScope.() -> Unit) {
                onNodeWithTag("view").performMouseInput(act)
                waitForIdle()
            }
            fun outlined(x: Int, y: Int) = onNodeWithTag("view").captureToImage().toPixelMap().let { it[x, y] != it[390, 200] }
            assertTrue(!outlined(200, 300), "nothing before it is carried")
            view { moveTo(Offset(60f, 110f)); press() }
            for (step in 1..10) view { moveTo(Offset(60f, 110f) + Offset(15f, 14f) * step.toFloat()) }
            assertEquals(CubePlace.Bottom, asked.last())
            assertTrue(outlined(200, 290) && outlined(200, 335))
            assertTrue(!outlined(200, 345) && !outlined(280, 330))
            view { release() }
            assertEquals(CubePlace.Bottom, spot.place)
        }
    }

    @Test
    fun aLookFromAboveOrBelowTurnsToTheNearestQuarter() {
        for (way in listOf(Vec3.Z, -Vec3.Z)) {
            // Seen from the front, turned by so much.
            fun rightFrom(yaw: Double) = lookingFrom(turned(180.0 + yaw, 20.0), way, Upright.ZUp).also { near(1.0, it.facing dot -way) }.right
            for (yaw in listOf(-40.0, 0.0, 40.0)) near(1.0, rightFrom(yaw) dot Vec3.X)
            for (yaw in listOf(50.0, 90.0, 130.0)) near(1.0, rightFrom(yaw) dot turned(270.0, 0.0).right)
            near(1.0, rightFrom(180.0) dot -Vec3.X)
            near(1.0, rightFrom(-45.0) dot Vec3.X)
            near(1.0, rightFrom(45.0) dot Vec3.X)
        }
    }

    @Test
    fun aLookFromAboveKeepsTheFrontDown() {
        val above = lookingFrom(Turn.looking(Vec3.Y), Vec3.Z, Upright.ZUp)
        near(1.0, above.right dot Vec3.X)
        near(1.0, above.up dot Vec3.Y)
        val round = Spin.Anticlockwise.from(Turn.looking(Vec3.Y), Vec3.Z)
        near(1.0, round.facing dot -Vec3.X)
        near(1.0, round.up dot Vec3.Z)
    }
}
