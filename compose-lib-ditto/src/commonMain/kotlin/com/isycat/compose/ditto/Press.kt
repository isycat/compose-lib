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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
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
): Modifier = pressed(shape, enabled, source, ground, onClick) { own -> clickable(own, LocalIndication.current, enabled, null, role, onClick) }

/**
 * [pressable] for words that lie on the surface itself, in no box of their own: a name in a row, a heading. No tone comes
 * under the pointer, as its edges would touch the words. What the press works on answers in their place, where there is
 * one: the switch, the box to tick, the arrow. They share [source] with it.
 */
internal fun Modifier.wordsPressable(shape: Shape, enabled: Boolean = true, role: Role = Role.Button, source: MutableInteractionSource? = null, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, source, Color.Transparent, onClick) { own -> clickable(own, null, enabled, null, role, onClick) }

/** [pressable] where a long press does something else, which [holds] names. */
internal fun Modifier.holdable(shape: Shape, enabled: Boolean, ground: Color, holds: String, onHold: () -> Unit, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, null, ground, onClick) { own -> combinedClickable(own, LocalIndication.current, enabled, role = Role.Button, onLongClickLabel = holds, onLongClick = onHold, onClick = onClick) }

/** [pressable] for one of several, of which one is chosen. One that never changes its fill, as the tab in front, is not [lit] by the pointer. */
internal fun Modifier.choosable(shape: Shape, chosen: Boolean, enabled: Boolean = true, role: Role = Role.RadioButton, ground: Color = Color.Transparent, lit: Boolean = true, onClick: () -> Unit): Modifier =
    pressed(shape, enabled, null, ground, onClick) { own -> selectable(chosen, own, if (lit) LocalIndication.current else null, enabled, role, onClick) }

/** [pressable] for what is on or off by itself. Null is some of each: a screen reader is told so, and a press turns it on. */
internal fun Modifier.switchable(
    shape: Shape, on: Boolean?, enabled: Boolean = true, role: Role = Role.Checkbox, ground: Color = Color.Transparent, source: MutableInteractionSource? = null, onChange: (Boolean) -> Unit,
): Modifier = pressed(shape, enabled, source, ground, { onChange(on != true) }) { own -> triStateToggleable(state(on), own, LocalIndication.current, enabled, role) { onChange(on != true) } }

/** [wordsPressable] for the name beside a box to tick, which shows the tone of both and is given the same [source]. */
internal fun Modifier.wordsSwitchable(shape: Shape, on: Boolean?, enabled: Boolean, source: MutableInteractionSource, onChange: (Boolean) -> Unit): Modifier =
    pressed(shape, enabled, source, Color.Transparent, { onChange(on != true) }) { own -> triStateToggleable(state(on), own, null, enabled, Role.Checkbox) { onChange(on != true) } }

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
    press: () -> Unit,
    take: @Composable Modifier.(MutableInteractionSource) -> Modifier,
): Modifier = composed {
    val source = given ?: remember { MutableInteractionSource() }
    this.focusRing(shape, source).getsKeysBack()
        .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier.alpha(OFF))
        // Filled as a shape, not cut to one: a fill inside a round clip needs a shader of its own, which a start waits for.
        .background(ground, shape)
        .clip(shape)
        .take(source)
        .then(PressElement(source, enabled, press))
}

/**
 * What this holds does not take the keyboard as the pointer presses it, so the view a tool is for still hears its keys
 * (Enter ends a line, where the tool's button would take Enter as a press of its own). Tab still stops at it.
 */
internal fun Modifier.leavesKeyboard(): Modifier = leavesKeyboard(keeps = false)

/**
 * For a button that opens a menu. The pointer's press on it leaves the keyboard where it is, or Enter for a tool taken after
 * would open the menu again. What is typed in a field is kept, as by a press anywhere else; and Tab still stops at the button.
 * While another menu is open it answers the pointer as ever, and one press goes from that menu to its own.
 */
public fun Modifier.opensMenu(): Modifier = leavesKeyboard(keeps = true).then(OpenerElement)

/** [keeps]: what is typed in a field is kept, as by a press that takes the keyboard. */
internal fun Modifier.leavesKeyboard(keeps: Boolean): Modifier = composed {
    // Asked as the keyboard is asked for, never drawn: no state of the composition's.
    val pressed = remember { booleanArrayOf(false) }
    focusProperties { if (pressed[0]) canFocus = false }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                // Before the button hears the press, and until it has heard the last release.
                if (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) {
                    if (keeps && !pressed[0]) keepTyped()
                    pressed[0] = true
                }
                if (awaitPointerEvent(PointerEventPass.Final).changes.none { it.pressed }) pressed[0] = false
            }
        }
    }
}

/**
 * The ring of what has the keyboard in an area that scrolls. Such an area cuts off what is drawn past its top and bottom, so
 * where all of the part is in view it draws the ring itself, outside that cut.
 */
internal class RingHost {
    /** The part, and its ring drawn from the part's own top left corner. */
    class Ring(val place: LayoutCoordinates, val draw: DrawScope.() -> Unit)

    var ring: Ring? by mutableStateOf(null, neverEqualPolicy())
    private var area: LayoutCoordinates? = null

    /** Around the scrolled area, whose [scrolled] place is read so that the ring goes along. */
    fun drawn(scrolled: () -> Any?): Modifier = Modifier.onPlaced { area = it }.drawWithContent {
        drawContent()
        val ring = ring ?: return@drawWithContent
        scrolled()
        val whole = whole(ring.place) ?: return@drawWithContent
        translate(whole.x, whole.y) { ring.draw(this) }
    }

    /** Where [part] stands in the area, or null where the area cuts some of it off. */
    fun whole(part: LayoutCoordinates): Offset? {
        val area = area?.takeIf { it.isAttached && part.isAttached } ?: return null
        val at = area.localPositionOf(part, Offset.Zero)
        return at.takeIf { it.y > -0.5f && it.y + part.size.height < area.size.height + 0.5f }
    }
}

internal val LocalRings = staticCompositionLocalOf<RingHost?> { null }

/** The dialogs open over something. What lies behind one keeps the keyboard in its own layer, and shows no ring for it: the ring is in the dialog. */
internal class DialogsOver {
    private var count by mutableIntStateOf(0)
    val open: Boolean get() = count > 0

    @Composable
    fun Counts() = DisposableEffect(this) {
        count++
        onDispose { count-- }
    }
}

internal val LocalDialogsOver = staticCompositionLocalOf { DialogsOver() }

/** A 2 px ring, its middle [away] outside [shape] (2 px clear of it, unless told), while the keyboard is on it; never for a press of the pointer. */
internal fun Modifier.focusRing(shape: Shape, source: MutableInteractionSource, away: Dp = 3.dp): Modifier = composed {
    val focused by source.collectIsFocusedAsState()
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val color = Ditto.colors.primary
    val host = LocalRings.current
    // A heading leaves 2 px round its buttons, and cuts off what is further out.
    val clear = if (LocalInHeading.current) minOf(away, 1.dp) else away
    if (!focused || !byKeys || LocalDialogsOver.current.open) return@composed this
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val drawn = remember { arrayOfNulls<RingHost.Ring>(1) }
    if (host != null) DisposableEffect(host) { onDispose { if (host.ring === drawn[0]) host.ring = null } }
    onGloballyPositioned {
        place[0] = it
        // Told again as it moves, as while what is before it unfolds.
        drawn[0]?.let { ring -> if (host?.ring === ring) host.ring = ring }
    }.drawWithCache {
        // The shape again, that much further out each way.
        val out = clear.toPx()
        val ring = Path().apply {
            addOutline(shape.createOutline(Size(size.width + out * 2, size.height + out * 2), layoutDirection, this@drawWithCache))
            translate(Offset(-out, -out))
        }
        val stroke = Stroke(2.dp.toPx())
        val at = place[0]
        if (host != null && at != null) RingHost.Ring(at) { drawPath(ring, color, style = stroke) }.let {
            drawn[0] = it
            host.ring = it
        }
        onDrawWithContent {
            drawContent()
            // Its area draws it where all of the part is in view.
            if (host == null || at == null || host.whole(at) == null) drawPath(ring, color, style = stroke)
        }
    }
}
