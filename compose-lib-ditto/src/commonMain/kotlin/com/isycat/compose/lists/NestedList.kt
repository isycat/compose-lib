package com.isycat.compose.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.popups.ContextMenu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text

/** A row of a [NestedList], at its [level]. */
public class NestedItem<K>(
    public val key: K,
    public val name: String,
    public val level: Int = 0,
    public val icon: ImageVector? = null,
    /** Whether the rows in it show, or null where there are none, and then no room is kept for an arrow. */
    public val open: Boolean? = null,
    /** Its one or two buttons, small ones. */
    public val actions: @Composable RowScope.() -> Unit = {},
)

/**
 * A short nested list of parts inside a panel, as a plant's: each row itself moves in 32 a level, and each unbroken run at
 * one level is a segmented list of its own. Not the tree of a model, a scene or files, which is a [Tree].
 */
@Composable
public fun <K : Any> NestedList(
    items: List<NestedItem<K>>, picked: K?, onPick: (K) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, menu: (K) -> List<MenuEntry> = { emptyList() },
) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { at, item ->
            key(item.key) {
                val lit = item.key == picked
                val shape = pieceShape(items.getOrNull(at - 1)?.level != item.level, items.getOrNull(at + 1)?.level != item.level, lit)
                ContextMenu({ menu(item.key) }, Modifier.padding(start = 32.dp * item.level)) {
                    Row(
                        Modifier.fillMaxWidth().pressable(shape, ground = if (lit) Ditto.colors.secondaryContainer else Ditto.raised) { onPick(item.key) }.height(Ditto.sizes.row).padding(start = 8.dp, end = 4.dp),
                        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                    ) {
                        if (item.open != null) Box(Modifier.size(14.dp).pressable(CircleShape) { onOpen(item.key, !item.open) }, Alignment.Center) {
                            Icon(if (item.open) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowRight, if (item.open) Ditto.words.fold(item.name) else Ditto.words.unfold(item.name), size = 14.dp)
                        }
                        val ink = if (lit) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurface
                        if (item.icon != null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = if (lit) ink else Ditto.colors.onSurfaceVariant)
                        Text(item.name, Modifier.weight(1f), color = ink)
                        item.actions(this)
                    }
                }
            }
        }
    }
}
