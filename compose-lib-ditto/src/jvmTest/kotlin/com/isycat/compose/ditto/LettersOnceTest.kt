package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.Canvas
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A letter is pressed and then typed, as two events, and frames may fall between them. Where its press begins the typing in a
 * field, the field has it once.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class LettersOnceTest {
    private val awt = Canvas()

    private inner class Keys(val scene: ImageComposeScene) {
        var time = 0L
        fun draw() = repeat(4) { scene.render(time); time += 100_000_000 }
        fun key(key: Key) { scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown)); scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp)); draw() }

        /** Types [text], with frames between the press and the typing of the letter at [between], and after each letter where [slow]. */
        fun type(text: String, between: Int, slow: Boolean) {
            text.forEachIndexed { at, letter ->
                val key = Key(java.awt.event.KeyEvent.getExtendedKeyCodeForChar(letter.code))
                scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown, letter.code))
                if (at == between) draw()
                scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, letter.code, nativeEvent = java.awt.event.KeyEvent(awt, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, letter)))
                scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp, letter.code))
                if (slow) draw()
            }
            draw()
        }
    }

    private fun shown(content: @Composable () -> Unit, test: Keys.() -> Unit) {
        val scene = ImageComposeScene(600, 400, Density(1f)) { DittoTheme(Scheme.Dark, touch = false, reduceMotion = true, content = content) }
        try {
            Keys(scene).apply { draw(); test() }
        } finally {
            scene.close()
        }
    }

    /** Each way frames may fall: between a letter's press and its typing, or none, and after each letter or only at the end. */
    private fun everyWay(test: (between: Int, slow: Boolean) -> Unit) {
        val wrong = (-1..2).flatMap { between -> listOf(true, false).mapNotNull { slow -> runCatching { test(between, slow) }.exceptionOrNull()?.message } }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun aCellOfATable() {
        for (text in listOf("552", "lid")) everyWay { between, slow ->
            var kept = "1"
            shown({
                val rows = listOf("a", "b")
                Table(rows, listOf(TableColumn<String>("size", "Size", { if (it == "a") kept else "2" }, onEdit = { _, now -> kept = now })), { it }, Modifier.width(300.dp))
            }) {
                key(Key.Tab)
                key(Key.DirectionDown)
                type(text, between, slow)
                key(Key.Enter)
                assertEquals(text, kept, "frames at $between, slow $slow")
            }
        }
    }

    @Test
    fun theNumberOnTheModel() {
        for (word in listOf("", "Radius")) everyWay { between, slow ->
            val set = mutableListOf<Double>()
            val keys = OnModelKeys()
            shown({
                val view = remember { FocusRequester() }
                LaunchedEffect(Unit) { view.requestFocus() }
                Box(Modifier.onKeyEvent(keys::keyed).focusRequester(view).focusable()) {
                    Box(Modifier.width(300.dp).padding(80.dp)) { OnModelField(0.0, { set += it }, "Size", word = word, keys = keys) }
                }
            }) {
                type("552", between, slow)
                key(Key.Enter)
                assertEquals(listOf(552.0), set, "word $word, frames at $between, slow $slow")
            }
        }
    }

    /** Its letter runs a line of a menu, which asks for a name. */
    @Test
    fun aNameAMenusLetterAsksFor() = everyWay { between, slow ->
        var kept = "lid"
        shown({
            var open by remember { mutableStateOf(true) }
            var naming by remember { mutableStateOf(false) }
            Column {
                if (naming) InlineEdit(kept, { kept = it }, { naming = false }, Modifier.width(200.dp))
                if (open) MenuContent(listOf(MenuItem("Rename") { naming = true }), { open = false }, letters = { texts -> texts.map { it.first() } })
            }
        }) {
            type("r", if (between == 0) 0 else -1, slow)
            key(Key.Enter)
            assertEquals("lid", kept, "frames at $between, slow $slow")
        }
    }
}
