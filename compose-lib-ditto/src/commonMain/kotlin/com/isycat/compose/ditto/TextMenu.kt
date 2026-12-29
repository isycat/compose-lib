package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupPositionProvider
import kotlinx.coroutines.launch

/**
 * What the fields under it have in their menu after Cut, Copy, Paste and Select all, as “Make it a variable”. It is asked
 * for as a menu opens. A [PropertyRow] adds “Back to the default” for a value that was changed.
 */
public val LocalFieldMenu: ProvidableCompositionLocal<() -> List<MenuEntry>> = compositionLocalOf { { emptyList() } }

/**
 * The menu a right press opens on a text that is typed in. The fields here have it by themselves; a program has one for a
 * text field of its own: [textMenu] on it, and [TextMenuPopup] beside it.
 */
@Stable
public class TextMenu(internal val keys: FocusRequester) {
    /** Where in the window it was asked for, while it is open. */
    internal var at by mutableStateOf<IntOffset?>(null)
    internal var place: LayoutCoordinates? = null

    /** One for good: a new one each time would have the field placed again, and the pointer over it heard again. */
    internal val placed: Modifier = Modifier.onPlaced { place = it }

    public val isOpen: Boolean get() = at != null
}

@Composable
public fun rememberTextMenu(keys: FocusRequester): TextMenu = remember(keys) { TextMenu(keys) }

/**
 * Opens [menu] at a right press on this text field, which gets the keyboard. What is selected stays so where the press lies
 * on it; else the caret goes there, by the [layout] of what the field shows.
 */
public fun Modifier.textMenu(menu: TextMenu, value: TextFieldValue, onValue: (TextFieldValue) -> Unit, layout: () -> TextLayoutResult?): Modifier = composed {
    val now by rememberUpdatedState(value)
    val set by rememberUpdatedState(onValue)
    val laid by rememberUpdatedState(layout)
    asksMenu(menu) { pressed ->
        menu.keys.requestFocus()
        now.pressed(laid()?.letterAt(pressed, menu.place))?.let { set(it) }
        true
    }
}

/** The popup of [menu], to stand in the same box as its text field. [secret] is a text shown as dots, which is not copied. */
@Composable
public fun TextMenuPopup(menu: TextMenu, value: TextFieldValue, onValue: (TextFieldValue) -> Unit, secret: Boolean = false, entries: () -> List<MenuEntry> = { emptyList() }) {
    val now by rememberUpdatedState(value)
    val more = LocalFieldMenu.current
    TextMenuPopup(menu, true, secret, { now }, onValue) { entries() + MenuLine + more() }
}

/** [TextMenuPopup] of a text that may not be [typed] in: it then has only what its program gives it. */
@Composable
internal fun TextMenuPopup(menu: TextMenu, typed: Boolean, secret: Boolean, value: () -> TextFieldValue, onValue: (TextFieldValue) -> Unit, more: () -> List<MenuEntry>) {
    // Older than the popup, which is gone before a browser has given what is to be pasted.
    val scope = rememberCoroutineScope()
    val at = menu.at ?: return
    val words = Ditto.words
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val set by rememberUpdatedState(onValue)
    val shown = remember(at) {
        val text = value()
        val none = text.selection.collapsed
        val whole = text.selection.length == text.text.length
        fun copy() = value().run { clipboard.setText(AnnotatedString(this.text.substring(selection.min, selection.max))) }
        fun put(piece: String) = set(value().replaced(piece))
        fun keys(letter: String) = if (onMac) "⌘$letter" else "Ctrl+$letter"
        val why = if (none) words.nothingSelected else if (secret) words.hiddenText else ""
        val holds = clipboard.mayHoldText()
        val own = if (!typed) emptyList() else listOf(
            MenuItem(words.cut, keys = keys("X"), enabled = why.isEmpty(), why = why) {
                copy()
                put("")
            },
            MenuItem(words.copy, keys = keys("C"), enabled = why.isEmpty(), why = why) { copy() },
            MenuItem(words.paste, keys = keys("V"), enabled = holds, why = if (holds) "" else words.nothingToPaste) {
                scope.launch { clipboard.heldText()?.takeIf { it.isNotEmpty() }?.let { put(it) } }
            },
            MenuItem(words.selectAll, keys = keys("A"), enabled = !whole, why = if (text.text.isEmpty()) words.nothingToSelect else if (whole) words.allSelected else "") {
                value().let { set(it.copy(selection = TextRange(0, it.text.length))) }
            },
            MenuLine,
        )
        own + more()
    }
    if (shown.none { it is MenuItem }) menu.at = null
    else MenuPopup(remember(at) { InWindow(at) }, { menu.at = null }, { shown }, 200.dp, Int.MAX_VALUE) { menu.at = null }
}

/** [piece] typed over what is selected. */
private fun TextFieldValue.replaced(piece: String) = TextFieldValue(text.replaceRange(selection.min, selection.max, piece), TextRange(selection.min + piece.length))

/** This after a right press on its [letter]: null where it stays as it is. */
internal fun TextFieldValue.pressed(letter: Int?): TextFieldValue? {
    val at = (letter ?: return null).coerceIn(0, text.length)
    return if (at in selection.min..selection.max) null else copy(selection = TextRange(at))
}

/** The letter drawn at [at], or null for a line that may be scrolled, as one too long for its [field] is: how far is not known. */
internal fun TextLayoutResult.letterAt(at: Offset?, field: LayoutCoordinates?): Int? =
    if (at == null || lineCount == 1 && field != null && getLineRight(0) > field.size.width) null else getOffsetForPosition(at)

/**
 * Asks for [menu] where it is pressed with the right button, or by a finger that rests half a second and is let go. [on] is
 * told where in the text that was, or null for a finger, whose word is chosen by then; false opens nothing.
 */
internal fun Modifier.asksMenu(menu: TextMenu, on: (Offset?) -> Boolean): Modifier = then(menu.placed).opensAt(menu, PointerEventPass.Initial, on = on)

/**
 * [asksMenu] of [typing]'s text on what lies round it, as its frame: what lies in it hears a press first. The mouse's own press there
 * [enters] the text, with the caret at the letter nearest to it: the text is lower than its frame, whose edges else would do nothing.
 */
@Composable
internal fun Modifier.asksMenuAround(typing: Typing, enters: Boolean = true): Modifier {
    return then(remember(typing, enters) {
        val place = arrayOfNulls<LayoutCoordinates>(1)
        val asks = Modifier.onPlaced { place[0] = it }.opensAt(typing.menu, PointerEventPass.Main, { place[0] }) { typing.asked(it) }
        if (enters) asks.entersFrom(typing) { place[0] } else asks
    })
}

private fun Modifier.entersFrom(typing: Typing, place: () -> LayoutCoordinates?): Modifier = pointerInput(typing) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val press = event.changes.first()
            if (event.type != PointerEventType.Press || press.type != PointerType.Mouse || !event.buttons.isPrimaryPressed || press.isConsumed) continue
            val at = place()?.takeIf { it.isAttached }?.localToWindow(press.position) ?: continue
            val text = typing.menu.place?.takeIf { it.isAttached } ?: continue
            // On the text itself it is the text's.
            if (text.boundsInWindow().contains(at)) continue
            // What was chosen is not kept, as it is under a press for the menu.
            if (typing.focused) typing.field = typing.field.copy(selection = TextRange(typing.field.selection.end))
            typing.asked(text.windowToLocal(at))
            if (typing.focused) press.consume()
        }
    }
}

private fun Modifier.opensAt(menu: TextMenu, pass: PointerEventPass, place: () -> LayoutCoordinates? = { menu.place }, on: (Offset?) -> Boolean): Modifier = pointerInput(menu, pass) {
    val presses = MenuPresses(menu, place, on)
    awaitPointerEventScope { while (true) with(presses) { hears(awaitPointerEvent(pass), around = pass != PointerEventPass.Initial) } }
}

/** Tells the presses that ask for [menu] from all that the pointer does over [place]. */
internal class MenuPresses(private val menu: TextMenu, private val place: () -> LayoutCoordinates? = { menu.place }, private val on: (Offset?) -> Boolean) {
    /** The finger that came down, when and where, while it rests. */
    private var rests: Triple<PointerId, Long, Offset>? = null

    /** Takes [event] if it opens the menu; [around] the text rather than on it. */
    fun AwaitPointerEventScope.hears(event: PointerEvent, around: Boolean = false) {
        val pointer = event.changes.first()
        if (pointer.type != PointerType.Touch) {
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed && event.changes.none { it.isConsumed } && open(pointer.position, finger = false)) event.changes.forEach { it.consume() }
            return
        }
        // On a screen that is typed on, the text's own bar over it has these.
        if (typesOnScreen && !around) return
        val from = rests
        if (event.type == PointerEventType.Press) rests = if (event.changes.size == 1 && !pointer.isConsumed) Triple(pointer.id, pointer.uptimeMillis, pointer.position) else null
        else if (from != null && (pointer.id != from.first || event.changes.size > 1 || pointer.isConsumed || (pointer.position - from.third).getDistance() > viewConfiguration.touchSlop)) rests = null
        else if (from != null && event.type == PointerEventType.Release) {
            rests = null
            if (pointer.uptimeMillis - from.second >= viewConfiguration.longPressTimeoutMillis && open(pointer.position, finger = true)) pointer.consume()
        }
    }

    private fun open(at: Offset, finger: Boolean): Boolean {
        val there = place()?.takeIf { it.isAttached }?.localToWindow(at) ?: return false
        return on(if (finger) null else menu.place?.takeIf { it.isAttached }?.windowToLocal(there)).also { if (it) menu.at = there.round() }
    }
}

/** At a point of the window, whatever it opens from. */
private class InWindow(private val point: IntOffset) : PopupPositionProvider, AtPlace {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        AtPoint(point).calculatePosition(IntRect.Zero, windowSize, layoutDirection, popupContentSize)
}
