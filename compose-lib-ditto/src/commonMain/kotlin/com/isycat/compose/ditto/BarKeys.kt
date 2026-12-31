package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.delay

/** A tool on a bar that has more under it, as its key finds it. */
internal class KeyedTool(val tool: () -> Tool, val open: () -> Unit)

/**
 * The keys of the tools on a bar that have more under them. Such a key does its job as it is let go, and held as long as the
 * button it opens what is under the tool instead: one input or the other, as with the pointer.
 */
@Stable
internal class BarKeys {
    /** A key that is down: what it does [onTap], and whether it may be held now. */
    class Down(val event: KeyEvent, val on: KeyedTool, val can: () -> Boolean, val onTap: (KeyEvent) -> Unit)

    val tools = mutableListOf<KeyedTool>()

    /** The one that may still be either. */
    var waiting: Down? by mutableStateOf(null)
        private set

    /** The key that opened a menu and is down yet. The computer sends it over and over, and the menu would take it for a letter. */
    private var opened: Key? = null

    fun hears(event: KeyEvent, can: () -> Boolean, onTap: (KeyEvent) -> Unit): Boolean {
        if (swallows(event)) return true
        val before = waiting
        if (event.type == KeyEventType.KeyUp) {
            if (before?.event?.key != event.key) return false
            tapped()
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        if (before != null && before.event.key == event.key) return true
        val chord = chordOf(event) ?: return false
        // Typed on before the first was let go: they act in the order they were pressed.
        tapped()
        val on = tools.firstOrNull { it.tool().let { tool -> tool.enabled && tool.keys.isChord(chord) } }
        if (on == null || !can()) return false
        waiting = Down(event, on, can, onTap)
        return true
    }

    /** Whether [event] is of the key that opened the menu, which does nothing more until it is let go. */
    fun swallows(event: KeyEvent): Boolean {
        if (opened == null || event.key != opened) return false
        if (event.type == KeyEventType.KeyUp) opened = null
        return true
    }

    private fun tapped() {
        val down = waiting ?: return
        waiting = null
        down.onTap(down.event)
    }

    /** [down] has been down as long as a hold takes. */
    private fun held(down: Down) {
        if (waiting !== down) return
        if (down.on !in tools || !down.can()) return tapped()
        waiting = null
        opened = down.event.key
        down.on.open()
    }

    /** The window has the keyboard no more: the letting go goes elsewhere. */
    private fun left() {
        waiting = null
        opened = null
    }

    @Composable
    fun Runs() {
        val down = waiting
        LaunchedEffect(down) {
            if (down != null) {
                delay(DittoMotion.HOLD)
                held(down)
            }
        }
        val here = LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(here) { if (!here) left() }
    }
}

/** Those of the bar this is in, and of what it opens. */
internal val LocalBarKeys = staticCompositionLocalOf<BarKeys?> { null }

/** Whether these, as a tool shows its keys, are the one [chord], however the program writes a modifier key. */
internal fun List<String>.isChord(chord: List<String>): Boolean = stepsOf(this).singleOrNull()?.let { it.plain() == chord.plain() } == true

private fun List<String>.plain(): Set<String> = mapTo(HashSet()) { key -> SAME[key] ?: key.lowercase() }

private val SAME = mapOf("⌃" to "ctrl", "⌥" to "alt", "Option" to "alt", "⇧" to "shift", "⌘" to "win", "Cmd" to "win", "Delete" to "del", "Escape" to "esc", "Insert" to "ins")
