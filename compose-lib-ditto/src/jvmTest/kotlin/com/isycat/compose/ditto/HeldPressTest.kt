package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A press held still lists what lies under it, and leaves the view's own click and drag alone. */
@OptIn(ExperimentalTestApi::class)
class HeldPressTest {
    private val said = mutableListOf<String>()
    private val held = HeldPress()
    private var chooses = false
    private var names = listOf("Lid", "Face", "Face")

    private fun shown(touch: Boolean = true, test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = true
        setContent {
            DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
                Box(Modifier.size(800.dp, 600.dp).testTag("room")) {
                    Box(Modifier.offset(100.dp, 50.dp).size(500.dp)) {
                        Box(
                            Modifier.fillMaxSize().pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    var far = false
                                    while (true) {
                                        val change = awaitPointerEvent().changes.first()
                                        if ((change.position - down.position).getDistance() > 4) far = true
                                        if (!change.pressed) {
                                            if (!change.isConsumed) said += if (far) "drag" else "click"
                                            break
                                        }
                                        change.consume()
                                    }
                                }
                            }.heldPress(held, touch = touch, chooses = { chooses }) { at ->
                                said += "under ${at.x.toInt()},${at.y.toInt()}"
                                names.mapIndexed { i, name -> UnderPress(name, light = { said += "$i ${if (it) "on" else "off"}" }) { adds -> said += "$i chosen${if (adds) " too" else ""}" } }
                            },
                        )
                        val real = LocalWindowInfo.current
                        val window = remember { object : WindowInfo by real { override val keyboardModifiers get() = PointerKeyboardModifiers() } }
                        CompositionLocalProvider(LocalWindowInfo provides window) { HeldList(held) }
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.mouse(does: MouseInjectionScope.() -> Unit) {
        onNodeWithTag("room").performMouseInput(does)
        waitForIdle()
    }

    private fun ComposeUiTest.rows() = listOf("Lid", "Face 1", "Face 2").filter { onAllNodes(hasText(it), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.hold(by: Long = 400, button: MouseButton = MouseButton.Primary) = mouse { moveTo(Offset(300f, 250f)); press(button); advanceEventTime(by) }.also { mainClock.advanceTimeBy(by); waitForIdle() }

    @Test
    fun heldStillItListsAndLettingGoIsStillAClick() = shown {
        hold()
        assertEquals(listOf("Lid", "Face 1", "Face 2"), rows())
        assertEquals(listOf("under 200,200"), said)
        mouse { release() }
        assertEquals("click", said.last())
        assertEquals(3, rows().size, "the list stays")
        // At the pointer, wherever the view stands in the window.
        val first = onNodeWithText("Lid").getBoundsInRoot()
        assertTrue(first.left in 300.dp..330.dp && first.top in 250.dp..275.dp, "$first")
    }

    @Test
    fun aShortPressAndAnotherButtonListNothing() = shown {
        hold(200)
        mouse { release() }
        mainClock.advanceTimeBy(500)
        hold(button = MouseButton.Secondary)
        mouse { release(MouseButton.Secondary) }
        assertEquals(emptyList(), rows())
        assertTrue(said.none { it.startsWith("under") }, "$said")
    }

    @Test
    fun aDragListsNothingAndClosesTheList() = shown {
        mouse { moveTo(Offset(300f, 250f)); press(); moveTo(Offset(330f, 250f)); advanceEventTime(500) }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertEquals(emptyList(), rows())
        mouse { release() }
        hold()
        assertEquals(3, rows().size)
        mouse { moveTo(Offset(330f, 270f)) }
        assertEquals(emptyList(), rows())
        mouse { release() }
        assertEquals(listOf("drag", "under 200,200", "drag"), said)
    }

    @Test
    fun aRowLightsItsThingAndChoosesExactlyIt() = shown {
        hold()
        mouse { release() }
        said.clear()
        val (one, two) = listOf("Face 1", "Face 2").map { onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center }
        // The first move over a list that has just opened lights nothing.
        mouse { moveTo(one - Offset(4f, 0f)) }
        mouse { moveTo(one) }
        mouse { moveTo(two) }
        assertEquals(listOf("1 on", "1 off", "2 on"), said)
        mouse { press(); release() }
        assertEquals(listOf("2 off", "2 chosen"), said.drop(3))
        assertEquals(emptyList(), rows())
    }

    @Test
    fun theKeysChooseShiftAddsAndEscapePutsOutTheLight() = shown {
        hold()
        mouse { release() }
        said.clear()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.DirectionDown) }
        onNode(isFocused()).performKeyInput { keyDown(Key.ShiftLeft); pressKey(Key.Enter); keyUp(Key.ShiftLeft) }
        waitForIdle()
        assertEquals(listOf("0 on", "0 off", "1 on", "1 off", "1 chosen too"), said)
        hold()
        mouse { release() }
        said.clear()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("0 on", "0 off"), said)
        assertEquals(emptyList(), rows())
    }

    /** The window says nothing of the keys in these two, as one that isn't Java's. */
    @Test
    fun aPressOnARowWithShiftAdds() = shown {
        hold()
        mouse { release() }
        val row = onNodeWithText("Face 1", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center
        onNode(isFocused()).performKeyInput { keyDown(Key.ShiftLeft) }
        mouse { moveTo(row - Offset(4f, 0f)); moveTo(row); press(); release() }
        assertEquals("1 chosen too", said.last())
    }

    @Test
    fun enterWithCtrlAdds() = shown {
        hold()
        mouse { release() }
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown); keyDown(Key.CtrlLeft); keyDown(Key.Enter) }
        waitForIdle()
        assertEquals("0 chosen too", said.last())
    }

    @Test
    fun aPressOnARowWithShiftAdds() = shown {
        hold()
        mouse { release() }
        val row = onNodeWithText("Face 1", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center
        onNode(isFocused()).performKeyInput { keyDown(Key.ShiftLeft) }
        mouse { moveTo(row - Offset(4f, 0f)); moveTo(row); press(); release() }
        assertEquals("1 chosen too", said.last())
    }

    @Test
    fun enterWithCtrlAdds() = shown {
        hold()
        mouse { release() }
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown); keyDown(Key.CtrlLeft); keyDown(Key.Enter) }
        waitForIdle()
        assertEquals("0 chosen too", said.last())
    }

    @Test
    fun aPressBesideItOnlyClosesIt() = shown {
        hold()
        mouse { release() }
        said.clear()
        mouse { moveTo(Offset(150f, 500f)); press(); release() }
        assertEquals(emptyList(), rows())
        assertEquals(emptyList(), said)
    }

    @Test
    fun aListThatChoosesTakesTheLettingGo() = shown {
        chooses = true
        hold()
        mouse { release() }
        assertEquals(3, rows().size)
        assertEquals(listOf("under 200,200"), said)
    }

    @Test
    fun whereNothingLiesItIsAClick() = shown {
        chooses = true
        names = emptyList()
        hold()
        assertEquals(null, held.at)
        mouse { release() }
        assertEquals(listOf("under 200,200", "click"), said)
    }

    private fun ComposeUiTest.finger() {
        onNodeWithTag("room").performTouchInput { down(Offset(300f, 250f)); advanceEventTime(400) }
        mainClock.advanceTimeBy(400)
        waitForIdle()
        onNodeWithTag("room").performTouchInput { up() }
        waitForIdle()
    }

    @Test
    fun aFingerThatRestsToo() = shown {
        finger()
        assertEquals(3, rows().size)
    }

    @Test
    fun butNotWhereItOpensTheMenu() = shown(touch = false) {
        finger()
        assertEquals(listOf("click"), said)
    }

    @Test
    fun onlyWhatReadsTheSameIsNumbered() {
        assertEquals(listOf("Hole 1", "Hole", "Hole 2", "Lid"), numbered(listOf("Hole" to "", "Hole" to "Drill", "Hole" to "", "Lid" to "")))
    }
}
