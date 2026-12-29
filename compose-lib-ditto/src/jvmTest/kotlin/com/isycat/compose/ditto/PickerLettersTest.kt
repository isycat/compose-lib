package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.Canvas
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Letters typed on the files as the system sends them, each pressed and then typed: the search has each of them once. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class PickerLettersTest {
    private val disk = MemoryDisk("/parts/", "/parts/plate.step", "/parts/lid.step")
    private val browser = FileBrowser(disk, "/parts")
    private val awt = Canvas()
    private var time = 0L
    private val scene = ImageComposeScene(1000, 640, Density(1f)) {
        DittoTheme(Scheme.Dark, touch = false, reduceMotion = true) {
            Box(Modifier.size(1000.dp, 640.dp)) { FilePicker("Files", FileWork.Open, disk, remember { browser }, {}, {}) }
        }
    }

    private fun draw() = repeat(4) { scene.render(time); time += 100_000_000 }

    private fun press(letter: Char) = scene.sendKeyEvent(KeyEvent(Key(java.awt.event.KeyEvent.getExtendedKeyCodeForChar(letter.code)), KeyEventType.KeyDown, letter.code))

    private fun type(letter: Char) {
        val typed = java.awt.event.KeyEvent(awt, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, letter)
        scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, letter.code, nativeEvent = typed))
    }

    @AfterTest
    fun close() = scene.close()

    /** "plate" typed, with frames drawn between the press of the letter at [drawn] and its typing. */
    private fun plate(drawn: Int) {
        draw()
        "plate".forEachIndexed { at, letter ->
            press(letter)
            if (at == drawn) draw()
            type(letter)
        }
        draw()
        assertEquals("plate", browser.query, "drawn at letter $drawn")
        assertEquals(listOf("plate.step"), browser.shown.map { it.name })
    }

    @Test
    fun theFirstLetterIsNotTypedTwiceWhereTheSearchTakesTheKeyboardBeforeIt() = plate(0)

    @Test
    fun aLaterLetterIsNotTypedTwiceEither() = plate(2)

    @Test
    fun allTypedBeforeTheNextFrameAreThere() = plate(-1)

    @Test
    fun aLetterDoubledByThePersonStays() {
        draw()
        press('l')
        draw()
        type('l')
        press('l')
        type('l')
        draw()
        assertEquals("ll", browser.query)
    }
}
