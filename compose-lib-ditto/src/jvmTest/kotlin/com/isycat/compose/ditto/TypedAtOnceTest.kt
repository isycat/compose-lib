package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.Canvas
import kotlin.test.Test
import kotlin.test.assertEquals

/** Letters typed in the very moment a field takes the keyboard, before anything is drawn again. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TypedAtOnceTest {
    private var name by mutableStateOf("Untitled")
    private var typing: Typing? = null
    private var time = 0L
    private val awt = Canvas()
    private val scene = ImageComposeScene(400, 200, Density(1f)) {
        DittoTheme(Scheme.Dark, reduceMotion = true) {
            val other = remember { FocusRequester() }
            val field = rememberTyping().also { typing = it }
            Column {
                Box(Modifier.size(10.dp).focusRequester(other).focusable())
                TypedText(field, name, "File name", { name = it })
            }
            LaunchedEffect(Unit) { other.requestFocus() }
        }
    }

    private fun draw() = repeat(3) { scene.render(time); time += 100_000_000 }

    private fun type(text: String) = text.forEach { char ->
        val typed = java.awt.event.KeyEvent(awt, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, char)
        scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, char.code, nativeEvent = typed))
    }

    @Test
    fun whatIsTypedBeforeTheNextFrameTakesThePlaceOfTheOldText() {
        draw()
        typing!!.requester.requestFocus()
        type("plate")
        assertEquals("plate", typing!!.field.text)
        draw()
        assertEquals("plate", typing!!.field.text)
        type("s")
        draw()
        assertEquals("plates", typing!!.field.text)
        assertEquals(6, typing!!.field.selection.end)
        scene.close()
    }

    @Test
    fun theFirstLetterAloneTakesThePlaceOfTheOldText() {
        draw()
        typing!!.requester.requestFocus()
        type("p")
        draw()
        type("late")
        draw()
        assertEquals("plate", typing!!.field.text)
        scene.close()
    }
}
