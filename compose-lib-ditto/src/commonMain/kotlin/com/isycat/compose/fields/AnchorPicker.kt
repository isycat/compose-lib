package com.isycat.compose.fields

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.focusRing
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text

/** One of nine places, row by row from the top left: [across] and [down] are 0, 0.5 or 1 of the way over what it holds. */
public enum class Anchor(public val across: Float, public val down: Float) {
    TopLeft(0f, 0f), Top(0.5f, 0f), TopRight(1f, 0f), Left(0f, 0.5f), Centre(0.5f, 0.5f), Right(1f, 0.5f), BottomLeft(0f, 1f), Bottom(0.5f, 1f), BottomRight(1f, 1f),
}

/**
 * Nine places to hold something by, with the name of the one chosen beside them. Arrows move the choice. [onStretch],
 * where a thing may hold two sides at once, hears a side pressed with Shift: it then keeps to both ends of that way.
 * [stretched] are the places held so, and [said] names them in place of the one chosen.
 */
@Composable
public fun AnchorPicker(
    at: Anchor?,
    onChange: (Anchor) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    stretched: Set<Anchor> = emptySet(),
    onStretch: ((Anchor) -> Unit)? = null,
    said: String = at?.let { Ditto.words.anchors[it.ordinal] } ?: Ditto.words.mixed,
) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)
    val cell = if (Ditto.touch) 40.dp else 20.dp
    val window = LocalWindowInfo.current
    val places = Ditto.words.anchors
    Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(
            Modifier.focusRing(shape, source).semantics {
                contentDescription = name
                stateDescription = said
            }.onKeyEvent {
                val from = (at ?: Anchor.Centre).ordinal
                val to = when (it.key) {
                    Key.DirectionLeft -> if (from % 3 > 0) from - 1 else from
                    Key.DirectionRight -> if (from % 3 < 2) from + 1 else from
                    Key.DirectionUp -> if (from > 2) from - 3 else from
                    Key.DirectionDown -> if (from < 6) from + 3 else from
                    else -> return@onKeyEvent false
                }
                if (it.type == KeyEventType.KeyDown && to != from) onChange(Anchor.entries[to])
                true
            }.focusable(true, source).background(Ditto.colors.surfaceLowest, shape).padding(4.dp),
            Arrangement.spacedBy(2.dp),
        ) {
            Anchor.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { anchor ->
                        val chosen = anchor == at || anchor in stretched
                        Box(
                            Modifier.size(cell).focusProperties { canFocus = false }.pressable(RoundedCornerShape(6.dp), role = Role.RadioButton) {
                                if (onStretch != null && window.keyboardModifiers.isShiftPressed) onStretch(anchor) else onChange(anchor)
                            }.semantics { contentDescription = places[anchor.ordinal] },
                            Alignment.Center,
                        ) { Box(Modifier.size(if (chosen) 10.dp else 4.dp).background(if (chosen) Ditto.colors.primary else Ditto.colors.outline, CircleShape)) }
                    }
                }
            }
        }
        Text(said)
    }
}
