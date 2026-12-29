package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** One level of the way in: a sketch, a part, a directory. */
public class Crumb(
    public val name: String,
    /** What else is at this level, listed by the chevron before it. */
    public val others: (() -> List<MenuEntry>)? = null,
    public val onGo: () -> Unit,
)

/**
 * Where you are, from the outside in, and the way back up: each name of the [path] goes there. Over a view it floats, and
 * stands in the middle of the top; in a [docked] program it lies plainly in its row. Too long for its room, its middle becomes
 * “…” with a menu, and where even that is too long, all but the last. At the top level there is nothing to show, and nothing is.
 */
@Composable
public fun Breadcrumbs(path: List<Crumb>, modifier: Modifier = Modifier, docked: Boolean = false) {
    if (path.size < 2) return
    val style = Ditto.type.small
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widths = remember(path.map { it.name }, style, density) {
        path.map { with(density) { (measurer.measure(it.name, style.copy(fontWeight = FontWeight.SemiBold), maxLines = 1).size.width + 1).toDp() } }
    }
    BoxWithConstraints(modifier) {
        // Every step but the first has a chevron before it, with the gaps round that.
        val step = 20.dp
        val edge = if (docked) 6.dp else 12.dp
        val whole = widths.fold(edge * 2 - step) { sum, width -> sum + width + step }
        var hidden = 0
        var left = whole
        while (left > maxWidth && hidden < path.size - 2) {
            hidden++
            left -= widths[hidden] + step
            if (hidden == 1) left += 12.dp + step
        }
        // The first goes under the menu too, or neither of the two names could be read.
        val first = left <= maxWidth
        val ground = if (docked) Modifier.height(Ditto.sizes.row) else Modifier.floating(Floating.Bar, CircleShape).height(if (Ditto.touch) 48.dp else 32.dp)
        Row(ground.padding(horizontal = edge - 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val names: @Composable () -> Unit = {
                path.forEachIndexed { at, crumb ->
                    if (at == 0 && !first) {
                        Hidden(path.subList(0, hidden + 1))
                        return@forEachIndexed
                    }
                    if (at in 1..hidden) {
                        if (at == 1 && first) {
                            Chevron(null)
                            Hidden(path.subList(1, hidden + 1))
                        }
                        return@forEachIndexed
                    }
                    if (at > 0) Chevron(crumb)
                    val last = at == path.lastIndex
                    Text(
                        crumb.name,
                        Modifier.weight(1f, fill = false).then(if (last) Modifier else Modifier.pressable(RoundedCornerShape(6.dp), onClick = crumb.onGo)).padding(horizontal = 4.dp, vertical = 2.dp),
                        if (last) style.copy(fontWeight = FontWeight.SemiBold) else style,
                        if (last) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant,
                    )
                }
            }
            if (docked) names() else FloatingContent(names)
        }
    }
}

@Composable
private fun Chevron(crumb: Crumb?) {
    var open by remember { mutableStateOf(false) }
    val lists = crumb?.others
    Box(Modifier.width(12.dp).height(20.dp).then(if (lists != null) Modifier.pressable(RoundedCornerShape(4.dp)) { open = !open } else Modifier), Alignment.Center) {
        Icon(DittoIcons.ChevronRight, if (lists != null) Ditto.words.besides(crumb.name) else null, size = 12.dp)
        if (open && lists != null) Menu({ open = false }, entries = lists)
    }
}

@Composable
private fun Hidden(crumbs: List<Crumb>) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.pressable(RoundedCornerShape(6.dp)) { open = !open }.padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text("…", style = Ditto.type.small, color = Ditto.colors.onSurfaceVariant)
        if (open) Menu({ open = false }) { crumbs.map { MenuItem(it.name, onClick = it.onGo) } }
    }
}
