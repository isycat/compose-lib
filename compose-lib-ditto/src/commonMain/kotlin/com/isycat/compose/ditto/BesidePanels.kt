package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * What stands over a view in the corner at [side], from its top down or, [low], up from its foot: the view cube, what goes
 * with it, the eye. It stands [margins] from the view's edges, and where the panels of [places] docked at that side come
 * where it stands, it moves beside them. Each corner's is a stack of its own, so that one moves while the other has room.
 *
 * It fills the view, as the [PanelArea] does, and is put beside that one; what lies between its [content] and the edges
 * lets the pointer through. [PanelPlaces.eyeRoom] keeps room under the right-hand panels for the one at the foot.
 */
@Composable
public fun BesidePanels(places: PanelPlaces, side: Edge, low: Boolean, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(10.dp), content: @Composable ColumnScope.() -> Unit) {
    require(side != Edge.Bottom) { "Panels over a view are docked at its left or its right" }
    Layout({ Column(Modifier, Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally, content) }, modifier.fillMaxSize()) { measurables, constraints ->
        val stack = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val atLeft = side == Edge.Left
        val edge = (if (atLeft) margins.calculateLeftPadding(LayoutDirection.Ltr) else margins.calculateRightPadding(LayoutDirection.Ltr)).roundToPx()
        val y = if (low) height - margins.calculateBottomPadding().roundToPx() - stack.height else margins.calculateTopPadding().roundToPx()
        // Panels that end 10 above or below it leave it where it is, also where rounding takes a pixel from that.
        val clear = 10.dp.toPx() - 1.5f
        layout(width, height) {
            val at = coordinates?.positionInWindow()
            val past = if (at == null || stack.height == 0) 0f else places.dockedAt(side).filter { it.bottom - at.y > y - clear && it.top - at.y < y + stack.height + clear }
                .maxOfOrNull { if (atLeft) it.right - at.x else width - (it.left - at.x) } ?: 0f
            val x = past.coerceAtLeast(0f).roundToInt() + edge
            stack.place(if (atLeft) x else width - x - stack.width, y)
        }
    }
}
