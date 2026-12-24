package com.isycat.compose.fields

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.KeySequence
import com.isycat.compose.behaviour.onMac
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import kotlinx.coroutines.delay

/** A shortcut as keys to press: one chord, or two for a sequence such as R R; each chord's keys in the order they are written. */
public typealias Shortcut = List<List<String>>

/**
 * Records a [shortcut]: a press or Enter starts it, and the next chord is taken, with a second where it follows within
 * 600 ms. Escape leaves it as it was and Backspace alone clears it. [clash] names what else has these keys: it warns,
 * and does not stop anyone. The keys the computer keeps for itself never reach a program, so they can't be taken.
 */
@Composable
public fun KeyField(shortcut: Shortcut, onSet: (Shortcut) -> Unit, name: String, modifier: Modifier = Modifier, clash: String = "", width: Dp = 200.dp, enabled: Boolean = true, sequences: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val keys = remember { FocusRequester() }
    var listening by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf<List<String>?>(null) }
    fun keep(taken: Shortcut) {
        listening = false
        first = null
        onSet(taken)
    }
    LaunchedEffect(first) {
        val chord = first ?: return@LaunchedEffect
        delay(BETWEEN)
        keep(listOf(chord))
    }
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FieldFrame(
            if (listening) Ring.Focused else if (clash.isNotEmpty()) Ring.Warned else if (pointed) Ring.Pointed else Ring.Rest,
            Modifier.width(width).semantics { contentDescription = name }.focusRequester(keys)
                .onFocusChanged {
                    if (!it.hasFocus && listening) first?.let { chord -> keep(listOf(chord)) } ?: run { listening = false }
                }
                .onPreviewKeyEvent { event ->
                    if (!listening) return@onPreviewKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                    val before = first
                    val plain = !event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed && !event.isMetaPressed
                    when {
                        event.key == Key.Escape && plain -> {
                            listening = false
                            first = null
                        }
                        event.key == Key.Backspace && plain && before == null -> keep(emptyList())
                        else -> chordOf(event)?.let { chord -> if (before != null) keep(listOf(before, chord)) else if (sequences) first = chord else keep(listOf(chord)) }
                    }
                    true
                }
                .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier).clickable(source, null, enabled) {
                    listening = true
                    keys.requestFocus()
                },
        ) {
            val shown = first?.let { listOf(it) } ?: shortcut.takeUnless { listening }.orEmpty()
            if (shown.isEmpty()) Text(if (listening) Ditto.words.pressKeys else Ditto.words.none, color = Ditto.colors.onSurfaceVariant) else KeySequence(shown)
        }
        if (clash.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(DittoIcons.Warning, null, size = 16.dp, tint = Ditto.colors.warning)
            Text(clash, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
        }
    }
}

/** How long a second chord may take to make a sequence. */
private const val BETWEEN = 600L

/** The chord [event] presses, as this computer writes it, or null while only Ctrl, Alt, Shift and the like are down. */
public fun chordOf(event: KeyEvent): List<String>? {
    val key = keyName(event.key) ?: return null
    val held = if (onMac) listOf("⌃" to event.isCtrlPressed, "⌥" to event.isAltPressed, "⇧" to event.isShiftPressed, "⌘" to event.isMetaPressed)
    else listOf("Ctrl" to event.isCtrlPressed, "Alt" to event.isAltPressed, "Shift" to event.isShiftPressed, "Win" to event.isMetaPressed)
    return held.filter { it.second }.map { it.first } + key
}

/** What stands on a key, or null for one that is only held with others, or has no name here. */
public fun keyName(key: Key): String? = NAMES[key]

private val NAMES: Map<Key, String> = buildMap {
    listOf(
        Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M, Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
    ).forEachIndexed { at, key -> put(key, ('A' + at).toString()) }
    listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine).forEachIndexed { at, key -> put(key, "$at") }
    listOf(Key.NumPad0, Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9).forEachIndexed { at, key -> put(key, "Num $at") }
    listOf(Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12).forEachIndexed { at, key -> put(key, "F${at + 1}") }
    put(Key.DirectionUp, "Up")
    put(Key.DirectionDown, "Down")
    put(Key.DirectionLeft, "Left")
    put(Key.DirectionRight, "Right")
    put(Key.Enter, "Enter")
    put(Key.NumPadEnter, "Num Enter")
    put(Key.Spacebar, "Space")
    put(Key.Tab, "Tab")
    put(Key.Escape, "Esc")
    put(Key.Backspace, "Backspace")
    put(Key.Delete, "Del")
    put(Key.Insert, "Ins")
    put(Key.MoveHome, "Home")
    put(Key.MoveEnd, "End")
    put(Key.PageUp, "PgUp")
    put(Key.PageDown, "PgDn")
    put(Key.Minus, "-")
    put(Key.Equals, "=")
    put(Key.Comma, ",")
    put(Key.Period, ".")
    put(Key.Slash, "/")
    put(Key.Backslash, "\\")
    put(Key.Semicolon, ";")
    put(Key.Apostrophe, "'")
    put(Key.LeftBracket, "[")
    put(Key.RightBracket, "]")
    put(Key.Grave, "`")
    put(Key.NumPadAdd, "Num +")
    put(Key.NumPadSubtract, "Num -")
    put(Key.NumPadMultiply, "Num *")
    put(Key.NumPadDivide, "Num /")
    put(Key.NumPadDot, "Num .")
}
