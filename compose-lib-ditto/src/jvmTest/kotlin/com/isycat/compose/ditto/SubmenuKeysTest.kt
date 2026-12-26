package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** With the keys sent to the window, as a keyboard's are, and not to the part that a test names. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class SubmenuKeysTest {
    @Test
    fun aFieldInASubmenuIsTypedIn() {
        var snow by mutableStateOf(0.2)
        val part = MenuPart { NumberField(snow, { snow = it }, "Snow", Modifier.width(150.dp)) }
        val scene = ImageComposeScene(700, 300, Density(1f)) {
            DittoTheme(Scheme.Dark, reduceMotion = true) { Box { Menu({}) { listOf(MenuItem("Season", submenu = { listOf(part) }), MenuItem("Stats")) } } }
        }
        var time = 0L
        fun settle() = repeat(4) { scene.render(time); time += 100_000_000 }
        fun press(at: Offset) {
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, button = PointerButton.Primary, buttons = PointerButtons(isPrimaryPressed = true))
            settle()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary, buttons = PointerButtons())
            settle()
        }
        fun key(key: Key) {
            for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) scene.sendKeyEvent(KeyEvent(key, type))
            settle()
        }
        settle()
        press(Offset(60f, 24f))
        press(Offset(260f, 24f))
        listOf(Key.MoveEnd, Key.Backspace, Key.Enter).forEach(::key)
        assertEquals(0.0, snow)
        scene.close()
    }
}
