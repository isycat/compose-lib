package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Where the keyboard goes and what shows it, with keys and presses sent to the window as a person's are. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class OneStopTest {
    private class Hand(content: @Composable () -> Unit) {
        val scene = ImageComposeScene(500, 400, Density(1f)) { DittoTheme(Scheme.Dark, reduceMotion = true) { Box(Modifier.fillMaxSize().background(Color.Black)) { content() } } }
        private var time = 0L

        init {
            settle()
        }

        /** Lets [millis] go by. */
        fun settle(millis: Int = 100): PixelMap {
            var image = scene.render(time)
            repeat(4) {
                time += millis * 250_000L
                image = scene.render(time)
            }
            return image.toComposeImageBitmap().toPixelMap()
        }

        fun key(key: Key, shift: Boolean = false): PixelMap {
            for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) scene.sendKeyEvent(KeyEvent(key, type, isShiftPressed = shift))
            return settle()
        }

        private fun event(type: PointerEventType, at: Offset, button: PointerButton? = null, down: PointerButtons = PointerButtons()) {
            time += 100_000_000
            scene.sendPointerEvent(type, at, timeMillis = time / 1_000_000, button = button, buttons = down)
            settle()
        }

        /** Presses [from], goes over the places of [by], and lets go at the last, with [before] just ahead of that. */
        fun drag(from: Offset, by: List<Offset> = emptyList(), right: Boolean = false, before: () -> Unit = {}) {
            val button = if (right) PointerButton.Secondary else PointerButton.Primary
            val held = PointerButtons(isPrimaryPressed = !right, isSecondaryPressed = right)
            event(PointerEventType.Move, from)
            event(PointerEventType.Press, from, button, held)
            for (at in by) event(PointerEventType.Move, at, down = held)
            before()
            event(PointerEventType.Release, by.lastOrNull() ?: from, button)
        }
    }

    private val three = listOf(Choice(1, "One"), Choice(2, "Two"), Choice(3, "Three"))

    private fun oneStop(group: @Composable (chosen: Int, onChoose: (Int) -> Unit) -> Unit) {
        var chosen by mutableStateOf(2)
        val pressed = mutableListOf<String>()
        val hand = Hand {
            Column(Modifier.padding(20.dp), Arrangement.spacedBy(10.dp)) {
                Button("Before", { pressed += "before" })
                group(chosen) { chosen = it }
                Button("After", { pressed += "after" })
            }
        }
        hand.key(Key.Tab)
        hand.key(Key.Tab)
        hand.key(Key.DirectionRight)
        assertEquals(3, chosen, "Right goes on from the one chosen")
        hand.key(Key.DirectionLeft)
        hand.key(Key.DirectionLeft)
        assertEquals(1, chosen, "Left goes back")
        hand.key(Key.Tab)
        hand.key(Key.Enter)
        assertEquals(listOf("after"), pressed, "the next Tab leaves the group")
        hand.key(Key.Tab, shift = true)
        hand.key(Key.DirectionRight)
        assertEquals(2, chosen, "Tab back enters at the one chosen")
        hand.key(Key.Tab, shift = true)
        hand.key(Key.Enter)
        assertEquals(listOf("after", "before"), pressed, "and leaves it at the other side")
        hand.scene.close()
    }

    @Test
    fun aSegmentedChoiceIsOneStop() = oneStop { chosen, onChoose -> SegmentedChoice(three, chosen, onChoose) }

    @Test
    fun aButtonGroupIsOneStop() = oneStop { chosen, onChoose -> ButtonGroup(three, chosen, onChoose) }

    @Test
    fun choiceTilesAreOneStop() = oneStop { chosen, onChoose -> ChoiceTiles(three, chosen, onChoose) }

    @Test
    fun aViewSwitchIsOneStop() = oneStop { chosen, onChoose -> ViewSwitch(three, chosen, onChoose) }

    @Test
    fun togglesAreOneStopWithTheArrowsWithin() {
        var on by mutableStateOf(setOf<Int>())
        var after = 0
        val hand = Hand { Column { SegmentedToggles(three, on, { on = it }); Button("After", { after++ }) } }
        hand.key(Key.Tab)
        hand.key(Key.DirectionRight)
        hand.key(Key.Spacebar)
        assertEquals(setOf(2), on)
        hand.key(Key.DirectionLeft)
        hand.key(Key.DirectionLeft)
        hand.key(Key.Spacebar)
        assertEquals(setOf(1, 2), on, "the arrows stay within")
        hand.key(Key.Tab)
        hand.key(Key.Enter)
        assertEquals(1, after)
        hand.scene.close()
    }

    @Test
    fun theRingOfAFirstRowIsWhole() {
        var at = Rect.Zero
        var ring = Color.Unspecified
        val hand = Hand {
            ring = Ditto.colors.primary
            Box(Modifier.padding(20.dp)) { Panel("Design", Modifier.width(300.dp)) { Button("First", {}, Modifier.onGloballyPositioned { at = it.boundsInRoot() }) } }
        }
        val drawn = hand.key(Key.Tab)
        val middle = at.center.x.roundToInt()
        for (y in listOf(at.top.roundToInt() - 3, at.top.roundToInt() - 4, at.bottom.roundToInt() + 2, at.bottom.roundToInt() + 3)) assertEquals(ring, drawn[middle, y], "at $y of $at")
        assertNotEquals(ring, drawn[middle, at.top.roundToInt() - 2])
        hand.scene.close()
    }

    @Test
    fun whatTheKeysGoToIsClearOfTheFade() {
        val places = mutableMapOf<Int, Rect>()
        val hand = Hand { Box(Modifier.padding(top = 20.dp).width(200.dp)) { ScrollColumn(Modifier.height(200.dp)) { repeat(12) { at -> Button("Line $at", {}, Modifier.onGloballyPositioned { places[at] = it.boundsInRoot() }) } } } }
        repeat(7) { hand.key(Key.Tab) }
        hand.settle(2000)
        val sixth = places.getValue(6)
        assertTrue(sixth.bottom <= 220 - 40 + 0.5f, "ends at ${sixth.bottom}")
        hand.scene.close()
    }

    @Test
    fun theKeyboardShowsATooltip() {
        val hand = Hand { Box(Modifier.padding(20.dp)) { IconButton(DittoIcons.Add, "Add", {}) } }
        val before = hand.key(Key.Tab)
        // The wait for a tooltip is the clock's, not the frames'.
        val until = System.nanoTime() + 5_000_000_000
        var shown = false
        while (!shown && System.nanoTime() < until) {
            Thread.sleep(50)
            val now = hand.settle()
            shown = (20..60).any { x -> (58..80).any { y -> before[x, y] != now[x, y] } }
        }
        assertTrue(shown, "nothing came up under the button")
        hand.scene.close()
    }

    @Test
    fun escapePutsADragBackWhereNothingHasTheKeyboard() {
        var width = 10.0
        val live = mutableListOf<Double>()
        val hand = Hand { NumberField(width, { width = it }, "Width", Modifier.padding(20.dp).width(200.dp), onLive = { live += it }) }
        hand.drag(Offset(100f, 36f), listOf(Offset(120f, 36f), Offset(160f, 36f))) { hand.key(Key.Escape) }
        assertTrue(live.any { it != 10.0 }, "the drag changed nothing")
        assertEquals(10.0, width)
        hand.scene.close()
    }

    @Test
    fun aRightPressHeldSlidesToARow() {
        val done = mutableListOf<String>()
        val hand = Hand { ContextMenu({ listOf(MenuItem("First") { done += "first" }, MenuItem("Second") { done += "second" }) }) { Box(Modifier.fillMaxSize()) } }
        hand.drag(Offset(50f, 50f), listOf(Offset(70f, 70f), Offset(90f, 102f)), right = true)
        assertEquals(listOf("second"), done)
        hand.drag(Offset(50f, 50f), right = true)
        assertEquals(listOf("second"), done, "one let go where it came down only opens the menu")
        hand.key(Key.DirectionDown)
        hand.key(Key.Enter)
        assertEquals(listOf("second", "first"), done, "which stays open for the keys")
        hand.scene.close()
    }

    @Test
    fun aDialogBeginsAtItsFirstFieldOrItsMainButton() {
        var name = "Old"
        val field = Hand { Dialog("Rename", "Rename", {}, {}) { Field(name, { name = it }, "Name") } }
        field.key(Key.Backspace)
        field.key(Key.Enter)
        assertEquals("", name)
        field.scene.close()
        val said = mutableListOf<String>()
        val plain = Hand { Dialog("Leave", "Leave", { said += "main" }, { said += "cancel" }, about = "It is not saved.") }
        plain.key(Key.Spacebar)
        plain.key(Key.Escape)
        assertEquals(listOf("main", "cancel"), said)
        plain.scene.close()
    }
}
