package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a socket is drawn while a wire is pulled: those that fit grow, the rest dim. */
public enum class SocketState { Rest, Fits, Dim }

/**
 * A node: its title on the ground of the work it does, a row for each socket and setting, and the sockets on its edge.
 * A [NodeGraph] shows its own; alone it is for a program whose graph has gestures of its own, with [graphGround] and
 * [drawWire].
 * [wired] names what an input is driven by, null where nothing is, which then shows its own field. [far], only its name
 * stays, in the same box, so that no wire moves.
 */
@Composable
public fun NodeCard(
    node: GraphNode, modifier: Modifier = Modifier, chosen: Boolean = false, wired: (NodeRow) -> String? = { null }, onUnplug: (NodeRow) -> Unit = {}, state: (NodeRow) -> SocketState = { SocketState.Rest },
    far: Boolean = false,
) {
    val colors = Ditto.colors
    val shape = RoundedCornerShape(12.dp)
    val ring = if (chosen) colors.primary else if (node.trouble.isNotEmpty()) colors.error else Color.Unspecified
    Box(
        modifier.width(node.width).alpha(if (node.off) 0.5f else 1f).drawWithContent {
            drawContent()
            val edge = 2.dp.toPx()
            if (ring != Color.Unspecified) drawRoundRect(ring, Offset(edge / 2, edge / 2), Size(size.width - edge, size.height - edge), CornerRadius(11.dp.toPx()), Stroke(edge))
            node.rows.forEachIndexed { index, row ->
                val kind = row.socketKind ?: return@forEachIndexed
                val shown = state(row)
                val color = if (shown == SocketState.Dim) kind.color.copy(alpha = 0.35f) else kind.color
                with(kind) { socket(node.socketAt(index, Offset.Zero) * density, (if (shown == SocketState.Fits) kind.radius + 2.dp else kind.radius).toPx(), wired(row) != null, colors.surface, color) }
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().floating(Floating.Panel, shape)) {
            FloatingContent {
                val head = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                Row(Modifier.fillMaxWidth().height(NODE_HEAD.dp).clip(head).background(nodeGround(node.work.color)).padding(start = 12.dp, end = if (node.actions == null) 12.dp else 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (node.icon != null) Icon(node.icon, null, size = 16.dp, tint = Color.White)
                    Text(node.name, Modifier.weight(1f), Ditto.type.small.copy(fontWeight = FontWeight.SemiBold), Color.White)
                    if (!far && node.kind.isNotEmpty() && !node.kind.equals(node.name, ignoreCase = true)) Text(node.kind, style = Ditto.type.small, color = Color.White.copy(alpha = 0.75f))
                    if (!far && node.actions != null) CompositionLocalProvider(LocalInk provides Color.White) { node.actions.invoke(this) }
                }
                if (far) Spacer(Modifier.height((2 * PAD + NODE_ROW * node.rows.size).dp))
                else Column(Modifier.padding(vertical = PAD.dp)) { node.rows.forEach { Entry(it, node.names, wired(it), onUnplug) } }
                // Seen from afar it takes the same room, and is not there to see or press.
                Column(if (far) Modifier.layout { measurable, room -> measurable.measure(room).let { layout(it.width, it.height) {} } } else Modifier) {
                    if (node.picture != null) Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(8.dp)).background(colors.well)) { node.picture() }
                    if (node.trouble.isNotEmpty()) Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp)) {
                        Icon(DittoIcons.Error, null, size = 16.dp, tint = colors.error)
                        Text(node.trouble, style = Ditto.type.small, color = colors.error, lines = 3)
                    }
                }
            }
        }
    }
}

@Composable
private fun Entry(row: NodeRow, names: Dp, by: String?, onUnplug: (NodeRow) -> Unit) {
    val ink = Ditto.colors.onSurfaceVariant
    val field = if (by != null) null else (row as? NodeRow.Input)?.field ?: (row as? NodeRow.Setting)?.field
    val linked = row is NodeRow.Input && !by.isNullOrEmpty()
    Row(Modifier.fillMaxWidth().height(NODE_ROW.dp).padding(start = 12.dp, end = if (linked) 6.dp else 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (row is NodeRow.Output) return@Row Row(Modifier.weight(1f), Arrangement.End) { Text(row.name, style = Ditto.type.small, color = ink) }
        var cut by remember { mutableStateOf(false) }
        Tooltip(if (cut) row.name else "", if (field != null || linked) Modifier.width(names) else Modifier.weight(1f)) {
            Text(row.name, style = Ditto.type.small, color = ink, onLayout = { cut = it.hasVisualOverflow })
        }
        if (field != null) Box(Modifier.weight(1f)) { field() }
        if (linked) {
            Text(by.orEmpty(), Modifier.weight(1f), Ditto.type.small)
            IconButton(DittoIcons.Close, Ditto.words.unlink(by.orEmpty()), { onUnplug(row) }, size = IconSize.Small)
        }
    }
}
