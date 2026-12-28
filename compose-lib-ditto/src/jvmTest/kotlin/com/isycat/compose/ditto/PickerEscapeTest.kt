package com.isycat.compose.ditto

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Escape in the search over a grid of pictures, as the window's keyboard sends it: a popup hears only what its content leaves. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class PickerEscapeTest {
    /** Whether the picture of the grid's one pick is there: neither while it is closed nor while other letters are searched for. */
    private var shows by mutableStateOf(false)

    private val picks = listOf(Pick(1, "Soft") { DisposableEffect(Unit) { shows = true; onDispose { shows = false } } })

    private fun emptiesThenCloses(opens: Boolean, isOpen: () -> Boolean, unused: () -> Unit, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(500, 500, Density(1f)) { DittoTheme(Scheme.Dark, reduceMotion = true) { content() } }
        var time = 0L
        fun settle() = repeat(4) { scene.render(time); time += 100_000_000 }
        fun key(key: Key) {
            // A window closes what opened last with an Escape that nothing in it used; a scene alone does not.
            if (!scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))) unused()
            scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
            settle()
        }
        settle()
        if (opens) {
            val at = Offset(60f, 14f)
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, button = PointerButton.Primary, buttons = PointerButtons(isPrimaryPressed = true))
            settle()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary, buttons = PointerButtons())
            settle()
        }
        assertTrue(isOpen(), "open")
        // A letter is typed by the system's own event.
        val typed = java.awt.event.KeyEvent(object : java.awt.Component() {}, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, 'z')
        scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, 'z'.code, nativeEvent = typed))
        settle()
        assertFalse(shows, "searched for z")
        key(Key.Escape)
        assertTrue(shows, "emptied, and still open")
        key(Key.Escape)
        assertFalse(isOpen(), "closed")
        scene.close()
    }

    @Test
    fun aGridOfElementsLetsEscapeCloseThePopupItIsIn() {
        var open by mutableStateOf(true)
        emptiesThenCloses(false, { open }, { open = false }) {
            if (open) Popup(properties = PopupProperties(focusable = true)) {
                PickerGrid(listOf(PickGroup("", picks)), {}, "Search", Modifier.width(280.dp), focused = true, height = 300.dp)
            }
        }
    }

    @Test
    fun aPickFieldClosesWithEscapeOnceItsSearchIsEmpty() = emptiesThenCloses(true, { shows }, {}) {
        PickField(picks, null, {}, "Alpha", "Search alphas", Modifier.width(150.dp))
    }
}
