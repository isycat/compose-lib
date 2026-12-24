package com.isycat.compose.graph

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
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import com.isycat.compose.theme.nodeGround

/** How a socket is drawn while a wire is pulled: those that fit grow, the rest dim. */
internal enum class SocketState { Rest, Fits, Dim }

/**
 * A node: its title on the ground of the work it does, a row for each socket and setting, and the sockets on its edge.
 * [wired] names what an input is driven by, null where nothing is, which then shows its own field. [far], only its name
 * stays, in the same box, so that no wire moves.
 */
@Composable
internal fun NodeCard(node: GraphNode, chosen: Boolean, wired: (NodeRow) -> String?, onUnplug: (NodeRow) -> Unit, state: (NodeRow) -> SocketState, far: Boolean, modifier: Modifier = Modifier) {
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
                with(kind) { socket(node.socketAt(index, Offset.Zero) * density, (if (shown == SocketState.Fits) 7.dp else 5.dp).toPx(), wired(row) != null, colors.surface, color) }
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().floating(Floating.Panel, shape)) {
            FloatingContent {
                val head = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                Row(Modifier.fillMaxWidth().height(HEAD.dp).clip(head).background(nodeGround(node.work.color)).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (node.icon != null) Icon(node.icon, null, size = 16.dp, tint = Color.White)
                    Text(node.name, Modifier.weight(1f), Ditto.type.small.copy(fontWeight = FontWeight.SemiBold), Color.White)
                    if (!far && node.kind.isNotEmpty() && !node.kind.equals(node.name, ignoreCase = true)) Text(node.kind, style = Ditto.type.small, color = Color.White.copy(alpha = 0.75f))
                }
                if (far) return@FloatingContent Spacer(Modifier.height((2 * PAD + ROW * node.rows.size).dp))
                Column(Modifier.padding(vertical = PAD.dp)) { node.rows.forEach { Entry(it, wired(it), onUnplug) } }
                if (node.picture != null) Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(8.dp)).background(colors.well)) { node.picture() }
                if (node.trouble.isNotEmpty()) Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp)) {
                    Icon(DittoIcons.Error, null, size = 16.dp, tint = colors.error)
                    Text(node.trouble, style = Ditto.type.small, color = colors.error, lines = 3)
                }
            }
        }
    }
}

@Composable
private fun Entry(row: NodeRow, by: String?, onUnplug: (NodeRow) -> Unit) {
    val ink = Ditto.colors.onSurfaceVariant
    val field = if (by != null) null else (row as? NodeRow.Input)?.field ?: (row as? NodeRow.Setting)?.field
    val linked = row is NodeRow.Input && !by.isNullOrEmpty()
    Row(Modifier.fillMaxWidth().height(ROW.dp).padding(start = 12.dp, end = if (linked) 6.dp else 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (row is NodeRow.Output) return@Row Row(Modifier.weight(1f), Arrangement.End) { Text(row.name, style = Ditto.type.small, color = ink) }
        Text(row.name, if (field != null || linked) Modifier.width(72.dp) else Modifier.weight(1f), Ditto.type.small, ink)
        if (field != null) Box(Modifier.weight(1f)) { field() }
        if (linked) {
            Text(by.orEmpty(), Modifier.weight(1f), Ditto.type.small)
            IconButton(DittoIcons.Close, Ditto.words.unlink(by.orEmpty()), { onUnplug(row) }, size = IconSize.Small)
        }
    }
}
