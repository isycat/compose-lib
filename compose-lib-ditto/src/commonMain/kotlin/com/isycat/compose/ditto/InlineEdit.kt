package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renames something where it stands: takes the place of its name with the same text in the same spot, in a box that
 * reaches 8 out to the left of it. Everything is chosen, or for a [file] all before its ending. Enter, Tab and leaving,
 * as by a press anywhere else, keep it, Escape does not, and an empty name keeps the old one. [onEnd] always follows,
 * with whether Tab asks for the next one's name.
 */
@Composable
public fun InlineEdit(
    name: String, onName: (String) -> Unit, onEnd: (next: Boolean) -> Unit, modifier: Modifier = Modifier, file: Boolean = false, style: TextStyle = Ditto.type.body, height: Dp = Ditto.sizes.row - 4.dp,
    check: (String) -> Refusal? = { null },
    /** What was typed to begin it, in place of the old text, as a table's cell takes it. */
    begun: String? = null,
    /** What is asked for, where there is no name yet: seen until something is typed. */
    placeholder: String = "",
    /** An empty name is one too, as for a thing that is then called by its kind again: [onName] hears it. */
    takesEmpty: Boolean = false,
): Unit = InlineEditor(name, onName, { onEnd(it == NameEnd.Next) }, modifier, file, style, height, check, begun, placeholder, takesEmpty)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun InlineEdit(
    name: String, onName: (String) -> Unit, onEnd: (next: Boolean) -> Unit, modifier: Modifier = Modifier, file: Boolean = false, style: TextStyle = Ditto.type.body, height: Dp = Ditto.sizes.row - 4.dp,
    check: (String) -> Refusal? = { null }, begun: String? = null, placeholder: String = "",
): Unit = InlineEdit(name, onName, onEnd, modifier, file, style, height, check, begun, placeholder, false)

/** What ended the typing of a name. */
internal enum class NameEnd {
    /** Tab, which asks for the next one's name. */
    Next,

    /** Enter or Escape: the keyboard goes back to where the name stands. */
    Key,

    /** A press elsewhere, or whatever took the keyboard: it stays with that. */
    Away,
}

/** [InlineEdit], told besides what ended it, for what then takes the keyboard back. */
@Composable
internal fun InlineEditor(
    name: String, onName: (String) -> Unit, onEnd: (NameEnd) -> Unit, modifier: Modifier = Modifier, file: Boolean = false, style: TextStyle = Ditto.type.body, height: Dp = Ditto.sizes.row - 4.dp,
    check: (String) -> Refusal? = { null }, begun: String? = null, placeholder: String = "", takesEmpty: Boolean = false,
    /** How far its box reaches out to the left of the name: less where an icon stands close before it. */
    reach: Dp = 8.dp,
) {
    val typing = rememberTyping()
    // The name typed stays in sight until the edit ends, however late the program takes it.
    var shown by remember(name) { mutableStateOf(name) }
    var had by remember { mutableStateOf(false) }
    var end by remember { mutableStateOf(NameEnd.Away) }
    LaunchedEffect(Unit) {
        typing.requester.requestFocus()
        typing.select(if (file) Chosen.NameWithoutEnding else Chosen.All)
        if (begun != null) typing.type(begun)
    }
    LaunchedEffect(typing.focused) { if (typing.focused) had = true else if (had) onEnd(end) }
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val presses = LocalPresses.current
    DisposableEffect(presses) {
        val leaves: (Offset) -> Unit = { at -> if (typing.focused && place[0]?.takeIf { it.isAttached }?.boundsInWindow()?.contains(at) == false) typing.leave() }
        presses?.add(leaves)
        onDispose { presses?.remove(leaves) }
    }
    val shape = RoundedCornerShape(6.dp)
    WithReason(typing.wrong, room = false, modifier.reachingLeft(reach)) {
        Box(Modifier.fillMaxWidth().height(height).onGloballyPositioned { place[0] = it }.background(Ditto.colors.surfaceLowest, shape).insideLine(2.dp, if (typing.wrong != null) Ditto.colors.error else Ditto.colors.primary, shape).padding(start = reach, end = 8.dp), Alignment.CenterStart) {
            TypedText(
                typing, shown, name.ifEmpty { placeholder },
                { typed ->
                    if (takesEmpty || typed.isNotBlank()) {
                        shown = typed
                        onName(typed.trim())
                    }
                },
                check = { typed -> if (typed.isBlank()) null else check(typed.trim()) }, placeholder = placeholder, style = style,
                onEnter = {
                    end = NameEnd.Key
                    typing.leave()
                    true
                },
                onKey = { event ->
                    if (event.key == Key.Tab && !event.isShiftPressed) {
                        if (typing.commit()) {
                            end = NameEnd.Next
                            typing.leave()
                        }
                        true
                    } else if (event.key == Key.Escape) {
                        end = NameEnd.Key
                        typing.revert()
                        typing.leave()
                        true
                    } else false
                },
            )
        }
    }
}

/**
 * [InlineEditor] in a list whose program says which thing is being named: [onName] hears once how it ended, with null where
 * the name stays as it was, and after a key ended it [onBack] takes the keyboard back.
 */
@Composable
internal fun NameTyping(name: String, onName: (String?) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier, style: TextStyle = Ditto.type.body, check: (String) -> Refusal? = { null }, height: Dp = Ditto.sizes.row - 4.dp, reach: Dp = 8.dp) {
    val typed = remember { arrayOfNulls<String>(1) }
    InlineEditor(name, { typed[0] = it.takeIf { it != name } }, { end ->
        onName(typed[0])
        if (end != NameEnd.Away) onBack()
    }, modifier, style = style, height = height, check = { typed -> if (typed == name) null else check(typed) }, reach = reach)
}

/** Laid out in its own room, but [by] wider to the left of it, so that what is padded by as much stands where the room starts. */
private fun Modifier.reachingLeft(by: Dp): Modifier = layout { measurable, constraints ->
    val more = by.roundToPx()
    val placed = measurable.measure(if (constraints.hasBoundedWidth) constraints.copy(maxWidth = constraints.maxWidth + more, minWidth = if (constraints.minWidth == 0) 0 else constraints.minWidth + more) else constraints)
    layout((placed.width - more).coerceAtLeast(0), placed.height) { placed.place(-more, 0) }
}
