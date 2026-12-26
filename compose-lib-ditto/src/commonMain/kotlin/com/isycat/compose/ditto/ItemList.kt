package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp

/** A thing in an [ItemList]. */
public class ListItem<K>(
    public val key: K,
    public val name: String,
    /** A quiet word at its right: a value, a kind. */
    public val value: String = "",
    public val icon: ImageVector? = null,
    /** What it looks like, in place of an icon. */
    public val picture: (@Composable () -> Unit)? = null,
    /** Whether it is on, or null where it cannot be turned off. One that is off can still be picked, dragged and edited. */
    public val on: Boolean? = null,
    /** Whether it is hidden in the view, or null for what isn't a thing in the view; never for whether it is on. */
    public val hidden: Boolean? = null,
    /** Another line under its name. */
    public val about: String = "",
    /** Its value, where that can be set in the row itself. */
    public val field: (@Composable RowScope.() -> Unit)? = null,
    /** Its settings, unfolding inside its own piece while it is picked. Where they open in a [OneOffPanel] instead, leave this out. */
    public val settings: (@Composable ColumnScope.() -> Unit)? = null,
    /** More about it, in a tooltip. */
    public val tip: String = "",
    /** Whether it can be picked. One that cannot, as for want of a model, is quiet and slanted; what else its row has still works. */
    public val pickable: Boolean = true,
) {
    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, value: String = "", icon: ImageVector? = null, picture: (@Composable () -> Unit)? = null, on: Boolean? = null, hidden: Boolean? = null, about: String = "",
        field: (@Composable RowScope.() -> Unit)? = null, settings: (@Composable ColumnScope.() -> Unit)? = null,
    ) : this(key, name, value, icon, picture, on, hidden, about, field, settings, "", true)
}

/**
 * Things of one kind that are picked, switched, removed and put in order: modifiers, layers, bindings, targets. Each is a
 * piece on a ground of its own, 2 apart, and the [picked] one is lit. Its settings open in a one-off panel beside the
 * list, where they are many or need the view, or unfold in it ([ListItem.settings]), where they are a few rows; one
 * list does one of the two. Pieces are dragged into another order ([onMove]), and what else can be done with one is its [menu].
 */
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>,
    picked: K?,
    /** Null where the one that was picked is pressed again. */
    onPick: (K?) -> Unit,
    modifier: Modifier = Modifier,
    onSwitch: (K, Boolean) -> Unit = { _, _ -> },
    onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null,
    onMove: ((K, Drop<K>) -> Unit)? = null,
    refuses: (K, Drop<K>) -> String? = { _, _ -> null },
    menu: (K) -> List<MenuEntry> = { emptyList() },
) {
    val byKey = remember(items) { items.associateBy { it.key } }
    ReorderList(items.map { it.key }, onMove?.let { move -> { moved, to -> move(moved.first(), to) } }, modifier, gap = 2.dp, refuses = { moved, to -> refuses(moved.first(), to) }) { key ->
        val item = byKey[key] ?: return@ReorderList
        val at = items.indexOf(item)
        val lit = key == picked
        Piece(
            item, pieceShape(first = at == 0, last = at == items.lastIndex, lit), lit, { onPick(if (lit) null else key) }, { onSwitch(key, it) }, { onHide(key, it) }, onRemove?.let { remove -> { remove(key) } },
        ) { menu(key) }
    }
}

/** 12 at a segmented list's two ends and all round the lit piece, 4 between pieces. */
internal fun pieceShape(first: Boolean, last: Boolean, lit: Boolean): Shape {
    val top = if (first || lit) 12.dp else 4.dp
    val foot = if (last || lit) 12.dp else 4.dp
    return RoundedCornerShape(top, top, foot, foot)
}

@Composable
private fun <K> Piece(item: ListItem<K>, shape: Shape, lit: Boolean, onPick: () -> Unit, onSwitch: (Boolean) -> Unit, onHide: (Boolean) -> Unit, onRemove: (() -> Unit)?, menu: () -> List<MenuEntry>) {
    val colors = Ditto.colors
    val off = item.on == false || item.hidden == true || !item.pickable
    val quiet = if (lit) colors.onSecondaryContainer else colors.onSurfaceVariant
    ContextMenu(menu) {
        Column(Modifier.fillMaxWidth().background(if (lit) colors.secondaryContainer else Ditto.raised, shape)) {
            Tooltip(item.tip) {
                Row(
                    Modifier.fillMaxWidth().then(if (item.pickable) Modifier.pressable(shape, onClick = onPick) else Modifier).heightIn(min = Ditto.sizes.item).padding(start = 12.dp, end = 4.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    item.picture?.invoke()
                    if (item.icon != null && item.picture == null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = quiet)
                    Column(if (item.field == null) Modifier.weight(1f) else Modifier.weight(0.4f)) {
                        Text(item.name, style = if (item.pickable) Ditto.type.body else Ditto.type.body.copy(fontStyle = FontStyle.Italic), color = if (off) colors.onSurfaceVariant else if (lit) colors.onSecondaryContainer else colors.onSurface)
                        if (item.about.isNotEmpty()) Text(item.about, Modifier.padding(bottom = 6.dp), Ditto.type.caption, quiet, lines = 2)
                    }
                    if (item.field != null) Row(Modifier.weight(0.6f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { OnPiece(lit) { item.field.invoke(this) } }
                    if (item.value.isNotEmpty()) Text(item.value, style = if (item.pickable) Ditto.type.caption else Ditto.type.caption.copy(fontStyle = FontStyle.Italic), color = colors.onSurfaceVariant)
                    if (item.on != null) Switch(item.on, onSwitch, item.name)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.hidden != null) IconButton(if (item.hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility, if (item.hidden) Ditto.words.show(item.name) else Ditto.words.hide(item.name), { onHide(!item.hidden) }, size = IconSize.Small)
                        if (onRemove != null) IconButton(DittoIcons.Close, Ditto.words.remove(item.name), onRemove, size = IconSize.Small)
                    }
                }
            }
            if (item.settings != null) Unfolding(lit) {
                OnPiece(lit) { PropertyRows(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp), content = item.settings) }
            }
        }
    }
}

/** What a program puts on a piece: its text and icons take the lit piece's colour, the quiet ones too. */
@Composable
private fun OnPiece(lit: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInk provides if (lit) Ditto.colors.onSecondaryContainer else Color.Unspecified, content = content)
}
