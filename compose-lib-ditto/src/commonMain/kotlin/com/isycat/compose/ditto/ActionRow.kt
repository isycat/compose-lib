package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Something a tool's panel does at once, one of several that would be too many as buttons: its [icon] and [text] in a row
 * as a menu's, as wide as the panel. [end] is what it takes, at its right. Where it cannot be done now, [tip] says why.
 */
@Composable
public fun ActionRow(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tip: String = "", end: (@Composable RowScope.() -> Unit)? = null) {
    Tooltip(tip, modifier.fillMaxWidth()) {
        Row(
            Modifier.reaching().fillMaxWidth().height(Ditto.sizes.menuRow).pressable(RoundedCornerShape(12.dp), enabled, onClick = onClick).padding(horizontal = 12.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant)
            Text(text, Modifier.weight(1f))
            end?.invoke(this)
        }
    }
}

/**
 * Something done at once along one axis, or about it: its [icon] and [text], and a button for each axis, which does it.
 * [says] is a button's name in full: "Flip along X". While it is not [enabled], [why] says so after that.
 */
@Composable
public fun AxisActions(text: String, icon: ImageVector, onPick: (Axis) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, why: String = "", says: (Axis) -> String = { "$text ${it.name}" }) {
    Row(modifier.fillMaxWidth().height(Ditto.sizes.control).padding(start = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(icon, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant)
        Text(text, Modifier.weight(1f))
        Axis.entries.forEach { axis ->
            val said = says(axis)
            Tooltip(namedTip(said, enabled, why)) {
                Box(Modifier.size(Ditto.sizes.control).pressable(RoundedCornerShape(Ditto.sizes.fieldRadius), enabled, ground = Ditto.colors.well) { onPick(axis) }.semantics { contentDescription = said }, Alignment.Center) {
                    Text(axis.name, style = Ditto.type.small.copy(fontWeight = FontWeight.SemiBold), color = axis.color())
                }
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun AxisActions(text: String, icon: ImageVector, onPick: (Axis) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, says: (Axis) -> String = { "$text ${it.name}" }): Unit =
    AxisActions(text, icon, onPick, modifier, enabled, "", says)

/** 4 further out at each side than its place, so that its light goes round what lines up with the rows above. */
private fun Modifier.reaching() = layout { measurable, constraints ->
    val out = if (constraints.hasBoundedWidth) 4.dp.roundToPx() else 0
    val placed = measurable.measure(if (out == 0) constraints else constraints.copy(minWidth = (constraints.minWidth + out * 2).coerceAtMost(constraints.maxWidth + out * 2), maxWidth = constraints.maxWidth + out * 2))
    layout(placed.width - out * 2, placed.height) { placed.place(-out, 0) }
}
