package com.isycat.compose.ditto

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lets digits pressed over the view go to its [OnModelField]: the view hands its keys to [keyed] first. */
@Stable
public class OnModelKeys {
    internal var typing: Typing? = null

    /** Types a digit, a point or a minus into the field, taking the keyboard there. False for any other key, or with no field. */
    public fun keyed(event: KeyEvent): Boolean {
        val field = typing ?: return false
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed || field.focused) return false
        val sign = event.utf16CodePoint.takeIf { it in 32..126 }?.toChar() ?: return false
        if (!sign.isDigit() && sign !in ".,-(") return false
        // The field may take the keyboard only now, with the digits before this one: this one then goes on after them.
        val goesOn = field.early.isNotEmpty()
        field.requester.requestFocus()
        if (field.focused) {
            if (!goesOn) field.select(Chosen.All)
            field.type(sign.toString())
        } else if (field.engaged) {
            // At rest its text field comes with the next frame.
            field.early += sign
        } else {
            return false
        }
        UsedLetter.used(sign)
        return true
    }
}

/**
 * The number of the current tool, beside what it changes: a [NumberField] itself, on a ground of its own with a shadow,
 * and nothing round it. Place it 24 from the handle. [word] names what is no axis (“Radius”); an axis is said by its
 * colour. Enter in it applies the tool ([onApply]). It fades to 40% while its handle is [dragged]. With no [width] of its
 * own, [Dp.Unspecified], it is as wide as what it says needs, as the size it stands for on a drawing is.
 */
@Composable
public fun OnModelField(
    value: Double?,
    onSet: (Double) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    unit: Measure? = null,
    onLive: (Double) -> Unit = {},
    onApply: () -> Unit = {},
    limits: Limits? = null,
    step: Double = 1.0,
    decimals: Int = 2,
    sum: String? = null,
    onSum: ((String?) -> Unit)? = null,
    written: Boolean = false,
    axis: Color = Color.Unspecified,
    word: String = "",
    width: Dp = 112.dp,
    dragged: Boolean = false,
    keys: OnModelKeys? = null,
    /** Takes the keyboard as it appears, its number chosen. */
    focused: Boolean = false,
    error: String? = null,
) {
    val typing = rememberTyping()
    if (keys != null) DisposableEffect(typing) {
        keys.typing = typing
        onDispose { if (keys.typing === typing) keys.typing = null }
    }
    if (focused) LaunchedEffect(Unit) {
        typing.requester.requestFocus()
        typing.select(Chosen.All)
    }
    val seen by animateFloatAsState(if (dragged) 0.4f else 1f)
    NumberBox(
        typing, value, onSet, name, modifier.alpha(seen).onModel(width), unit, onLive, limits, step, decimals, sum, onSum, written,
        LocalMaths.current, axis, word, "", steppers = false, enabled = true, error, ground = Ditto.colors.surfaceLowest, leaves = false, onEnter = { true.also { onApply() } },
    )
}

/**
 * What is typed for a size on a drawing that says more than a number, as one being drawn does: a [Field] as wide as its
 * text, on a ground of its own as an [OnModelField] is, so that nothing of the drawing shows behind it. Each letter is
 * kept at once with [live], and [error] is why what stands in it can't be used.
 */
@Composable
public fun OnModelText(
    value: String,
    onSet: (String) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    live: Boolean = false,
    error: String? = null,
    /** What of its text is chosen as it is entered; else all of it. */
    selection: ((String) -> TextRange)? = null,
    onDraft: (String?) -> Unit = {},
    onEnter: () -> Boolean = { false },
) {
    val typing = rememberTyping()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    WithReason(typing.wrong ?: error, room = false, modifier) {
        FieldFrame(ringOf(typing.wrong != null || error != null, typing.focused, pointed), Modifier.onModel(Dp.Unspecified).asksMenuAround(typing), ground = Ditto.colors.surfaceLowest) {
            TypedText(typing, value, name, onSet, Modifier.weight(1f), onDraft = onDraft, selection = selection, live = live, source = source, leaves = true, onEnter = onEnter)
        }
    }
}

/** [width], or as wide as the field's own text needs but never narrower than it is high, over a shadow. */
@Composable
private fun Modifier.onModel(width: Dp): Modifier =
    (if (width == Dp.Unspecified) widthIn(min = Ditto.sizes.control).width(IntrinsicSize.Max) else width(width)).outerShadow(Elevation.Panel, RoundedCornerShape(Ditto.sizes.fieldRadius))
