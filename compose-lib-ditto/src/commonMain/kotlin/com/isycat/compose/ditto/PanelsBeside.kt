package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * A [page] that gives way to the panels beside it, as a [StartPage] or a grid of tiles does to the settings of the preset
 * picked on it. They are the panels of a [PanelArea] at their [places]: moved, sized, folded and kept as over a view. The
 * page has the room the columns leave, or all of it, under them, where that is too little; without [panels] it is alone.
 * [go] makes what they set up: its buttons stand at the foot of the right side, clear of the panels, however low the window
 * is. They stay there as the panels are carried to the other side, and the page then ends above them.
 *
 * It stands round a [StartPage], in place of its own `beside`, which holds a single thing as wide as it is.
 */
@Composable
public fun PanelsBeside(
    places: PanelPlaces,
    panels: List<PanelSpec>,
    modifier: Modifier = Modifier,
    go: @Composable RowScope.() -> Unit = {},
    page: @Composable () -> Unit,
) {
    val keys = panels.map { it.key }
    Layout({
        Box(propagateMinConstraints = true) { page() }
        if (panels.isNotEmpty()) {
            PanelArea(places, panels)
            Row(horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically, content = go)
        }
    }, modifier.background(Ditto.colors.surface)) { measurables, constraints ->
        val high = constraints.maxHeight
        fun taken(side: Edge) = if (places.docked(side, keys)) (places.width(side) + EDGE * 2).roundToPx() else 0
        val left = taken(Edge.Left)
        val right = taken(Edge.Right)
        val room = constraints.maxWidth - left - right
        val under = room < LEAST_PAGE.roundToPx()
        val buttons = measurables.getOrNull(2)?.measure(Constraints(maxWidth = (constraints.maxWidth - EDGE.roundToPx() * 2).coerceAtLeast(0)))
        val foot = if (buttons == null || buttons.height == 0) 0 else buttons.height + GAP.roundToPx()
        // Under a column of panels as wide as they are, the buttons take nothing from the page.
        val over = foot > 0 && (under || buttons!!.width + EDGE.roundToPx() * 2 > right)
        val held = measurables.first().measure(Constraints.fixed(if (under) constraints.maxWidth else room, (if (over) high - foot - EDGE.roundToPx() else high).coerceAtLeast(0)))
        val area = measurables.getOrNull(1)?.measure(Constraints.fixed(constraints.maxWidth, (high - foot).coerceAtLeast(0)))
        layout(constraints.maxWidth, high) {
            held.place(if (under) 0 else left, 0)
            area?.place(0, 0)
            buttons?.let { it.place(constraints.maxWidth - EDGE.roundToPx() - it.width, high - EDGE.roundToPx() - it.height) }
        }
    }
}

private val EDGE = 10.dp
private val GAP = 8.dp

/** Less than this and the page lies under the panels: one recent document no longer fits. */
private val LEAST_PAGE = 280.dp
