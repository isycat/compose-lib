package com.isycat.compose.ditto

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** What cannot be pressed now is drawn at this strength, in its own colours. */
internal const val OFF: Float = 0.38f

/**
 * Something pressed: its [ground] in [shape], the hand, the theme's step of tone under the pointer, a ring while the keys
 * are on it, and all of it dimmed where it cannot be pressed now.
 */
public fun Modifier.pressable(
    shape: Shape,
    enabled: Boolean = true,
    role: Role = Role.Button,
    source: MutableInteractionSource? = null,
    ground: Color = Color.Transparent,
    onClick: () -> Unit,
): Modifier = pressed(shape, enabled, source, ground) { own -> clickable(own, LocalIndication.current, enabled, null, role, onClick) }

/**
 * [pressable] for words that lie on the surface itself, in no box of their own: a name in a row, a heading. No tone comes
 * under the pointer, as its edges would touch the words. What the press works on answers in their place, where there is
 * one: the switch, the box to tick, the arrow. They share [source] with it.
 */
internal fun Modifier.wordsPressable(shape: Shape, enabled: Boolean = true, role: Role = Role.Button, source: MutableInteractionSource? = null, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, source, Color.Transparent) { own -> clickable(own, null, enabled, null, role, onClick) }

/** [pressable] where a long press does something else, which [holds] names. */
internal fun Modifier.holdable(shape: Shape, enabled: Boolean, ground: Color, holds: String, onHold: () -> Unit, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, null, ground) { own -> combinedClickable(own, LocalIndication.current, enabled, role = Role.Button, onLongClickLabel = holds, onLongClick = onHold, onClick = onClick) }

/** [pressable] for one of several, of which one is chosen. */
internal fun Modifier.choosable(shape: Shape, chosen: Boolean, enabled: Boolean = true, role: Role = Role.RadioButton, ground: Color = Color.Transparent, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, null, ground) { own -> selectable(chosen, own, LocalIndication.current, enabled, role, onClick) }

/** [pressable] for what is on or off by itself. Null is some of each: a screen reader is told so, and a press turns it on. */
internal fun Modifier.switchable(
    shape: Shape, on: Boolean?, enabled: Boolean = true, role: Role = Role.Checkbox, ground: Color = Color.Transparent, source: MutableInteractionSource? = null, onChange: (Boolean) -> Unit,
): Modifier = pressed(shape, enabled, source, ground) { own -> triStateToggleable(state(on), own, LocalIndication.current, enabled, role) { onChange(on != true) } }

/** [wordsPressable] for the name beside a box to tick, which shows the tone of both and is given the same [source]. */
internal fun Modifier.wordsSwitchable(shape: Shape, on: Boolean?, enabled: Boolean, source: MutableInteractionSource, onChange: (Boolean) -> Unit): Modifier =
    pressed(shape, enabled, source, Color.Transparent) { own -> triStateToggleable(state(on), own, null, enabled, Role.Checkbox) { onChange(on != true) } }

/** The row of a name and its [Switch], pressed anywhere. The keyboard, its ring and the tone are the switch's own, which is given the same [source]. */
internal fun Modifier.pressesSwitch(on: Boolean?, enabled: Boolean, source: MutableInteractionSource, onChange: (Boolean) -> Unit): Modifier =
    (if (enabled) pointerHoverIcon(PointerIcon.Hand) else this).focusProperties { canFocus = false }
        .triStateToggleable(state(on), source, null, enabled, Role.Switch) { onChange(on != true) }

private fun state(on: Boolean?) = if (on == null) ToggleableState.Indeterminate else ToggleableState(on)

private fun Modifier.pressed(
    shape: Shape,
    enabled: Boolean,
    given: MutableInteractionSource?,
    ground: Color,
    take: @Composable Modifier.(MutableInteractionSource) -> Modifier,
): Modifier = composed {
    val source = given ?: remember { MutableInteractionSource() }
    this.focusRing(shape, source)
        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier.alpha(OFF))
        // Filled as a shape, not cut to one: a fill inside a round clip needs a shader of its own, which a start waits for.
        .background(ground, shape)
        .clip(shape)
        .take(source)
}

/**
 * What this holds does not take the keyboard as the pointer presses it, so the view a tool is for still hears its keys
 * (Enter ends a line, where the tool's button would take Enter as a press of its own). Tab still stops at it.
 */
internal fun Modifier.leavesKeyboard(): Modifier = composed {
    // Asked as the keyboard is asked for, never drawn: no state of the composition's.
    val pressed = remember { booleanArrayOf(false) }
    focusProperties { if (pressed[0]) canFocus = false }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                // Before the button hears the press, and until it has heard the last release.
                if (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) pressed[0] = true
                if (awaitPointerEvent(PointerEventPass.Final).changes.none { it.pressed }) pressed[0] = false
            }
        }
    }
}

/** A 2 px ring, its middle [away] outside [shape] (2 px clear of it, unless told), while the keyboard is on it; never for a press of the pointer. */
internal fun Modifier.focusRing(shape: Shape, source: MutableInteractionSource, away: Dp = 3.dp): Modifier = composed {
    val focused by source.collectIsFocusedAsState()
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val color = Ditto.colors.primary
    if (!focused || !byKeys) this else drawWithCache {
        // The shape again, that much further out each way.
        val out = away.toPx()
        val ring = Path().apply {
            addOutline(shape.createOutline(Size(size.width + out * 2, size.height + out * 2), layoutDirection, this@drawWithCache))
            translate(Offset(-out, -out))
        }
        onDrawWithContent {
            drawContent()
            drawPath(ring, color, style = Stroke(2.dp.toPx()))
        }
    }
}
