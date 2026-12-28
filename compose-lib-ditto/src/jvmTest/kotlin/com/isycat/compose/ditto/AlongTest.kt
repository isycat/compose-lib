package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Guides out of the rulers, and moments along a timeline, by mouse and keys. */
@OptIn(ExperimentalTestApi::class)
class AlongTest {
    private val said = mutableListOf<String>()

    private fun shown(content: @Composable () -> Unit, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(600.dp, 400.dp).testTag("room").focusable()) { content() }
            }
        }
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

    private val guides = object : GuideActions {
        override fun onAdd(upright: Boolean, at: Double) { said += "add ${if (upright) "upright" else "level"} $at" }
        override fun onMove(guide: Guide, to: Double) { said += "move ${guide.key} $to" }
        override fun onRemove(guide: Guide) { said += "remove ${guide.key}" }
    }

    /** 0,0 of the page is 100,100 into the view, at 2 pixels to a millimetre; an upright guide stands at 50. */
    private fun rulers(test: ComposeUiTest.() -> Unit) =
        shown({ Rulers(Offset(100f, 100f), 2f, Measure.Millimetres, guides = listOf(Guide("g", true, 50.0)), onGuides = guides) }, test)

    @Test
    fun aGuideIsDraggedOutOfEitherRuler() = rulers {
        mouse { drag(Offset(300f, 10f), Offset(320f, 200f)) }
        mouse { drag(Offset(40f, 300f), Offset(180f, 310f)) }
        assertEquals(listOf("add level 50.0", "add upright 40.0"), said)
    }

    @Test
    fun aGuideMovesAndGoesBackIntoItsRuler() = rulers {
        mouse { drag(Offset(200f, 250f), Offset(240f, 260f)) }
        assertEquals("move g 70.0", said.last())
        mouse { drag(Offset(200f, 250f), Offset(10f, 250f)) }
        assertEquals("remove g", said.last())
    }

    @Test
    fun withThePageOutOfSightTheRulerStaysAtTheViewsEdge() =
        shown({ Rulers(Offset(-40f, 100f), 2f, Measure.Millimetres, onGuides = guides) }) {
            mouse { drag(Offset(10f, 300f), Offset(180f, 310f)) }
            assertEquals(listOf("add upright 110.0"), said)
        }

    /** At 2 pixels to a millimetre the numbers go by 20: 200 stands at 500 of the view, and 260 at 620. */
    @Test
    fun aNumberWithoutRoomForAllOfItIsLeftOut() {
        fun marks(width: Int): Int {
            var seen = 0
            shown({ Box(Modifier.width(width.dp)) { Rulers(Offset(100f, 100f), 2f, Measure.Millimetres) } }) {
                val pixels = onNodeWithTag("room").captureToImage().toPixelMap()
                seen = (485 until width).sumOf { x -> (3 until 19).count { y -> pixels[x, y] != pixels[x, 2] } }
            }
            return seen
        }
        assertTrue(marks(515) > 0)
        assertEquals(0, marks(505))
    }

    @Test
    fun aGuideDroppedOnItsRulerIsNone() = rulers {
        mouse { drag(Offset(300f, 10f), Offset(330f, 30f)) }
        assertTrue(said.isEmpty(), "$said")
    }

    @Test
    fun escapePutsAGuideBack() = rulers {
        onNodeWithTag("room").requestFocus()
        mouse { moveTo(Offset(200f, 250f)); press(); moveTo(Offset(220f, 250f)); moveTo(Offset(240f, 250f)) }
        onNodeWithTag("room").performKeyInput { pressKey(Key.Escape) }
        mouse { release() }
        assertTrue(said.isEmpty(), "$said")
    }

    @Test
    fun aDoublePressTypesWhereAGuideIs() = rulers {
        mouse { moveTo(Offset(200f, 250f)); press(); release(); advanceEventTime(80); press(); release() }
        onNode(hasSetTextAction()).assertExists()
    }

    private val moments = object : TimelineActions {
        override fun onScrub(to: Double) { said += "scrub $to" }
        override fun onPlay() { said += "play" }
        override fun onStart() { said += "start" }
        override fun onChoose(moments: Set<Any>) { said += "choose ${moments.joinToString("")}" }
        override fun onMove(moments: Set<Any>, by: Double) { said += "move ${moments.joinToString("")} $by" }
        override fun onStretch(moments: Set<Any>, from: Double, by: Double) { said += "stretch from $from by $by" }
    }

    /** 10 pixels to a frame from 100 across; a at 10, b at 20 on the first track, a clip c from 5 to 15 on the second. */
    private fun timeline(chosen: Set<Any> = emptySet(), test: ComposeUiTest.() -> Unit) = shown({
        val tracks = listOf(Track(1, "One", listOf(Moment("a", 10.0), Moment("b", 20.0))), Track(2, "Two", listOf(Moment("c", 5.0, 15.0))))
        Timeline(tracks, { 30.0 }, 48.0, chosen, moments, look = TimelineLook(perUnit = 10.0))
    }, test)

    private fun at(frame: Double, track: Int) = Offset((100 + frame * 10).toFloat(), 20f + 28 * track + 14)

    @Test
    fun theRulerScrubsWithinItsLength() = timeline {
        mouse { moveTo(Offset(150f, 10f)); press(); moveTo(Offset(250f, 10f)); moveTo(Offset(595f, 10f)); release() }
        assertEquals(listOf("scrub 5.0", "scrub 15.0", "scrub 48.0"), said.distinct())
    }

    @Test
    fun aMomentIsChosenAndMovedOntoATick() = timeline {
        // To 14.3, within 6 of the tick at 14.
        mouse { drag(at(10.0, 0), at(14.3, 0)) }
        assertEquals(listOf("choose a", "move a 4.0"), said)
    }

    @Test
    fun altLetsGoOfTheTicks() = timeline {
        onNodeWithTag("room").requestFocus()
        onNodeWithTag("room").performKeyInput { keyDown(Key.AltLeft) }
        mouse { drag(at(10.0, 0), at(14.3, 0)) }
        onNodeWithTag("room").performKeyInput { keyUp(Key.AltLeft) }
        assertTrue(said.last().startsWith("move a 4.3"), "$said")
    }

    @Test
    fun nothingGoesBeforeTheStart() = timeline {
        mouse { drag(at(8.0, 1), at(-20.0, 1)) }
        assertEquals("move c -5.0", said.last())
    }

    @Test
    fun aBoxChoosesWhatItTouches() = timeline {
        mouse { drag(at(17.0, 0), at(12.0, 1)) }
        assertEquals("choose c", said.last())
        mouse { drag(at(25.0, 0), at(12.0, 1)) }
        assertEquals("choose bc", said.last())
    }

    @Test
    fun theEdgeOfWhatIsChosenStretchesIt() = timeline(setOf("a", "b")) {
        // The band's right edge, beside the moment itself, is held on the track below.
        mouse { drag(at(20.0, 1), at(30.0, 1)) }
        assertEquals("stretch from 10.0 by 2.0", said.last())
    }

    @Test
    fun spacePlaysAndShiftSpaceGoesToTheStart() = timeline {
        mouse { moveTo(Offset(150f, 10f)); press(); release() }
        said.clear()
        onNodeWithTag("room").performKeyInput {
            pressKey(Key.Spacebar)
            withKeyDown(Key.ShiftLeft) { pressKey(Key.Spacebar) }
        }
        assertEquals(listOf("play", "start"), said)
    }
}
