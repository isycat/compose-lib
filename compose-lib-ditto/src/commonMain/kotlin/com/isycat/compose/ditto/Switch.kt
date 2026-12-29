package com.isycat.compose.ditto

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Turns one thing on or off, at once: slim on a desktop, larger by touch. [on] is null where the things chosen
 * disagree; the first press then turns them all on. [tick] draws a tick in the knob while on. [why] says in a tooltip what keeps it
 * from being pressed while it is not [enabled].
 */
@Composable
public fun Switch(on: Boolean?, onChange: (Boolean) -> Unit, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, tick: Boolean = false, why: String = ""): Unit =
    if (enabled || why.isEmpty()) SwitchOf(on, onChange, name, modifier, enabled, tick, null) else Tooltip(why, modifier) { SwitchOf(on, onChange, name, Modifier, enabled, tick, null) }

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Switch(on: Boolean?, onChange: (Boolean) -> Unit, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, tick: Boolean = false): Unit = Switch(on, onChange, name, modifier, enabled, tick, "")

/** A [Switch] that also shows the tone of the row it stands in, where that has the same [source]. */
@Composable
internal fun SwitchOf(on: Boolean?, onChange: (Boolean) -> Unit, name: String, modifier: Modifier, enabled: Boolean, tick: Boolean, source: MutableInteractionSource?) {
    RowSwitch(on, enabled, onChange)
    val touch = Ditto.touch
    val colors = Ditto.colors
    val row = LocalPageRow.current
    if (row != null) row.Told()
    val track by animateColorAsState(if (on == true) colors.primary else colors.track, tween(Ditto.motion.fast))
    val knob by animateColorAsState(if (on == null) colors.outline else if (on) colors.surfaceHigh else colors.knob, tween(Ditto.motion.fast))
    val at by animateDpAsState(if (on == true) 22.dp else if (on == null) 12.dp else 2.dp, settle())
    Box(
        modifier.then(if (row != null) row.placed else Modifier).size(if (touch) 52.dp else 44.dp, if (touch) 32.dp else 24.dp).keepsPress()
            .semantics { contentDescription = name }
            .switchable(CircleShape, on, enabled, Role.Switch, track, source, onChange)
            .onKeyEvent {
                val to = when (it.key) {
                    Key.DirectionLeft -> false
                    Key.DirectionRight -> true
                    else -> return@onKeyEvent false
                }
                if (it.type == KeyEventType.KeyDown && to != on) onChange(to)
                true
            },
    ) {
        Box(Modifier.offset(at, 2.dp).size(if (touch) 28.dp else 20.dp).background(knob, CircleShape), Alignment.Center) {
            if (on == null) Icon(DittoIcons.Remove, null, size = 16.dp, tint = colors.surfaceHighest)
            else if (tick && on) Icon(DittoIcons.Check, null, size = 14.dp, tint = colors.primary)
        }
    }
}

/** Marks some of many. [on] is null for some of them. One thing that applies at once is a [Switch]. While it is not [enabled], [why] says so in a tooltip. */
@Composable
public fun Checkbox(on: Boolean?, onChange: (Boolean) -> Unit, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, why: String = "") {
    RowSwitch(on, enabled, onChange)
    val row = LocalPageRow.current
    if (row != null && !row.above) row.Told()
    Tooltip(if (enabled) "" else why, modifier) { Box(Modifier.then(if (row != null) row.placed else Modifier).semantics { contentDescription = name }.switchable(TICK_BOX, on, enabled, onChange = onChange)) { TickBox(on) } }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Checkbox(on: Boolean?, onChange: (Boolean) -> Unit, name: String, modifier: Modifier = Modifier, enabled: Boolean = true): Unit = Checkbox(on, onChange, name, modifier, enabled, "")

/** A [Checkbox] with its name beside it, all of which presses. Before the name may stand a [dot] in the colour of what it marks, as a layer's. While it is not [enabled], [why] says so in a tooltip. */
@Composable
public fun CheckRow(text: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, dot: Color = Color.Unspecified, why: String = "") {
    val source = remember { MutableInteractionSource() }
    Tooltip(if (enabled) "" else why, modifier) { Row(
        Modifier.heightIn(min = Ditto.sizes.row).wordsSwitchable(RoundedCornerShape(4.dp), on, enabled, source, onChange).padding(end = 4.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        TickBox(on, source)
        if (dot != Color.Unspecified) Box(Modifier.padding(horizontal = 4.dp).size(8.dp).background(dot, CircleShape))
        Text(text)
    } }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun CheckRow(text: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, dot: Color = Color.Unspecified): Unit =
    CheckRow(text, on, onChange, modifier, enabled, dot, "")

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun CheckRow(text: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true): Unit = CheckRow(text, on, onChange, modifier, enabled, Color.Unspecified)

@Composable
private fun TickBox(on: Boolean?, source: MutableInteractionSource? = null) {
    val colors = Ditto.colors
    val marked = on != false
    Box(
        Modifier.size(if (Ditto.touch) 20.dp else 16.dp)
            .then(if (marked) Modifier.background(colors.primary, TICK_BOX) else Modifier.insideLine(2.dp, colors.outline, TICK_BOX))
            .then(if (source != null) Modifier.clip(TICK_BOX).indication(source, LocalIndication.current) else Modifier),
        Alignment.Center,
    ) { if (marked) Icon(if (on == null) DittoIcons.Remove else DittoIcons.Check, null, size = 14.dp, tint = colors.onPrimary) }
}

private val TICK_BOX = RoundedCornerShape(4.dp)
