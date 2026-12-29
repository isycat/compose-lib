package com.isycat.compose.ditto

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import java.awt.Canvas
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Digits pressed over the view, for the number on the model that is still at rest. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class OnModelKeysTest {
    private val keys = OnModelKeys()
    private val set = mutableListOf<Double>()
    private var axis by mutableStateOf(Color.Red)
    private var word by mutableStateOf("")
    private var asItComes by mutableStateOf<Char?>(null)
    private var time = 0L
    private val awt = Canvas()
    private val scene = ImageComposeScene(400, 200, Density(1f)) {
        DittoTheme(Scheme.Dark, reduceMotion = true) {
            // Comes with the text field, and before that one asks for the keyboard.
            val next = asItComes?.takeIf { keys.typing?.engaged == true }
            LaunchedEffect(next) { if (next != null) over(next).also { asItComes = null } }
            OnModelField(0.0, { set += it }, "Move", axis = axis, word = word, keys = keys)
        }
    }

    @AfterTest fun close() = scene.close()

    private fun draw() = repeat(3) { scene.render(time); time += 100_000_000 }

    private fun over(char: Char) = keys.keyed(KeyEvent(Key.Unknown, KeyEventType.KeyDown, char.code))

    private fun inField(text: String) = text.forEach { char ->
        val typed = java.awt.event.KeyEvent(awt, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, char)
        scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, char.code, nativeEvent = typed))
        draw()
    }

    private fun enter() {
        scene.sendKeyEvent(KeyEvent(Key.Enter, KeyEventType.KeyDown))
        draw()
    }

    @Test
    fun theDigitThatOpensItIsTyped() {
        draw()
        assertTrue(over('5'))
        draw()
        enter()
        assertEquals(listOf(5.0), set)
    }

    @Test
    fun theNextDigitsGoBehindIt() {
        word = "Radius"
        axis = Color.Unspecified
        draw()
        assertTrue(over('5'))
        draw()
        inField("07")
        assertFalse(over('9'), "The field has the keyboard itself")
        enter()
        assertEquals(listOf(507.0), set)
    }

    @Test
    fun twoDigitsWithinOneFrameAreBothTyped() {
        draw()
        over('5')
        over('2')
        draw()
        enter()
        assertEquals(listOf(52.0), set)
    }

    @Test
    fun aDigitThatComesBetweenTheTextFieldAndItsKeyboardGoesBehindTheFirst() {
        draw()
        asItComes = '2'
        draw()
        over('5')
        draw()
        assertEquals(null, asItComes, "It came")
        enter()
        assertEquals(listOf(52.0), set)
    }
}
