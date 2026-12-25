package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renames something where it stands: takes the place of its name with the same text in the same spot, in a box that
 * reaches 8 out to the left of it. Everything is chosen, or for a [file] all before its ending. Enter, Tab and leaving
 * keep it, Escape does not, and an empty name keeps the old one. [onEnd] always follows, with whether Tab asks for the
 * next one's name.
 */
@Composable
public fun InlineEdit(
    name: String, onName: (String) -> Unit, onEnd: (next: Boolean) -> Unit, modifier: Modifier = Modifier, file: Boolean = false, style: TextStyle = Ditto.type.body, height: Dp = Ditto.sizes.row - 4.dp,
    check: (String) -> Refusal? = { null },
    /** What was typed to begin it, in place of the old text, as a table's cell takes it. */
    begun: String? = null,
    /** What is asked for, where there is no name yet: seen until something is typed. */
    placeholder: String = "",
) {
    val typing = rememberTyping()
    // The name typed stays in sight until the edit ends, however late the program takes it.
    var shown by remember(name) { mutableStateOf(name) }
    var had by remember { mutableStateOf(false) }
    var next by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        typing.requester.requestFocus()
        typing.select(if (file) Chosen.NameWithoutEnding else Chosen.All)
        if (begun != null) typing.type(begun)
    }
    LaunchedEffect(typing.focused) { if (typing.focused) had = true else if (had) onEnd(next) }
    val shape = RoundedCornerShape(6.dp)
    WithReason(typing.wrong, room = false, modifier.reachingLeft(8.dp)) {
        Box(Modifier.fillMaxWidth().height(height).background(Ditto.colors.surfaceLowest, shape).insideLine(2.dp, if (typing.wrong != null) Ditto.colors.error else Ditto.colors.primary, shape).padding(horizontal = 8.dp), Alignment.CenterStart) {
            TypedText(
                typing, shown, name.ifEmpty { placeholder },
                { typed ->
                    if (typed.isNotBlank()) {
                        shown = typed
                        onName(typed.trim())
                    }
                },
                check = { typed -> if (typed.isBlank()) null else check(typed.trim()) }, placeholder = placeholder, style = style,
                onEnter = { true.also { typing.leave() } },
                onKey = { event ->
                    if (event.key == Key.Tab && !event.isShiftPressed) {
                        next = true
                        if (typing.commit()) typing.leave()
                        true
                    } else if (event.key == Key.Escape) {
                        typing.revert()
                        typing.leave()
                        true
                    } else false
                },
            )
        }
    }
}

/** Laid out in its own room, but [by] wider to the left of it, so that what is padded by as much stands where the room starts. */
private fun Modifier.reachingLeft(by: Dp): Modifier = layout { measurable, constraints ->
    val more = by.roundToPx()
    val placed = measurable.measure(if (constraints.hasBoundedWidth) constraints.copy(maxWidth = constraints.maxWidth + more, minWidth = if (constraints.minWidth == 0) 0 else constraints.minWidth + more) else constraints)
    layout((placed.width - more).coerceAtLeast(0), placed.height) { placed.place(-more, 0) }
}
