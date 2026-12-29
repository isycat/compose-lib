package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** A row of a [NestedList], at its [level]. */
public class NestedItem<K>(
    public val key: K,
    public val name: String,
    public val level: Int = 0,
    public val icon: ImageVector? = null,
    /** Whether the rows in it show, or null where there are none, and then no room is kept for an arrow. */
    public val open: Boolean? = null,
    /** What the icon's colour says, as a kind's; no theme changes that. */
    public val color: Color = Color.Unspecified,
    /** It takes no part now, as what is hidden or switched off: its row is dim. */
    public val faded: Boolean = false,
    /** What is wrong with it, in the tooltip of a warning at its row's end. */
    public val wrong: String = "",
    /** More about it, in a tooltip. */
    public val tip: String = "",
    /** Goes on its row, as a tag for tests. */
    public val modifier: Modifier = Modifier,
    /** Its one or two buttons, small ones. */
    public val actions: @Composable RowScope.() -> Unit = {},
) {
    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(key: K, name: String, level: Int = 0, icon: ImageVector? = null, open: Boolean? = null, actions: @Composable RowScope.() -> Unit = {}) :
        this(key, name, level, icon, open, Color.Unspecified, false, "", "", Modifier, actions)
}

/**
 * A short nested list of parts inside a panel, as a plant's: each row itself moves in 32 a level, and each unbroken run at
 * one level is a segmented list of its own. Not the tree of a model, a scene or files, which is a [Tree].
 *
 * Up and Down pick the next, Left and Right fold and open, and [onEnter] and [onRename] hear Enter and F2 ([LocalRenameKey]). Rows are dragged
 * to another place ([onMove]), and into other lists of the window that take them ([Takes]).
 */
@Composable
public fun <K : Any> NestedList(
    items: List<NestedItem<K>>, picked: K?, onPick: (K) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, menu: (K) -> List<MenuEntry> = { emptyList() },
    /** Others that are lit besides the one picked, as where one module is used in several places. */
    lit: Set<K> = emptySet(),
    onEnter: ((K) -> Unit)? = null, onRename: ((K) -> Unit)? = null,
    onMove: ((moved: K, to: Drop<K>) -> Unit)? = null, refuses: (moved: K, to: Drop<K>) -> String? = { _, _ -> null }, takes: Takes<K>? = null,
    /** The one whose name is being typed where it stands, as the program says; [onName] hears the name it got, or null where it stays as it was. */
    naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> },
) {
    val keys = remember { FocusRequester() }
    val renameKey = LocalRenameKey.current
    val scope = rememberCoroutineScope()
    val seen = remember { SeenRow<K>() }
    seen.on = { (items.firstOrNull { it.key == picked } ?: items.firstOrNull())?.key }
    fun go(to: K) {
        onPick(to)
        scope.launch { seen.show(to) }
    }
    fun at(key: K?) = items.indexOfFirst { it.key == key }
    fun parent(of: Int): Int = (of - 1 downTo 0).firstOrNull { items[it].level < items[of].level } ?: -1
    fun hears(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || naming != null || items.isEmpty()) return false
        val on = at(picked)
        val item = items.getOrNull(on)
        when {
            onRename != null && item != null && renameKey.pressed(event) -> onRename(item.key)
            event.key == Key.DirectionDown -> go(items[(on + 1).coerceAtMost(items.lastIndex)].key)
            event.key == Key.DirectionUp -> go(items[(on - 1).coerceAtLeast(0)].key)
            item == null -> return false
            event.key == Key.DirectionLeft -> if (item.open == true) onOpen(item.key, false) else parent(on).let { if (it >= 0) go(items[it].key) }
            event.key == Key.DirectionRight -> if (item.open == false) onOpen(item.key, true) else if (item.open == true && on < items.lastIndex) go(items[on + 1].key)
            onEnter != null && (event.key == Key.Enter || event.key == Key.NumPadEnter) -> onEnter(item.key)
            else -> return false
        }
        return true
    }
    val byKey = remember(items) { items.withIndex().associateBy { it.value.key } }
    OrderedRows(
        items.map { it.key }, onMove?.let { move -> { moved, to -> move(moved.first(), to) } }, modifier.fillMaxWidth().focusRequester(keys).onKeyEvent { hears(it) }.staysWherePressed(seen).focusable(), chosen = emptySet(), gap = 2.dp,
        indent = { 32.dp * (byKey[it]?.value?.level ?: 0) }, intoRows = true,
        refuses = { moved, to ->
            val inside = to.at == moved.first() || generateSequence(parent(at(to.at))) { parent(it) }.takeWhile { it >= 0 }.any { items[it].key == moved.first() }
            if (inside) "" else refuses(moved.first(), to)
        },
        onRest = { if (byKey[it]?.value?.open == false) onOpen(it, true) }, lazy = null, takes = takes, placed = seen.placed,
    ) { _, key ->
        val (index, item) = byKey[key] ?: return@OrderedRows
        val on = key == picked || key in lit
        NestedRow(item, on, pieceShape(items.getOrNull(index - 1)?.level != item.level, items.getOrNull(index + 1)?.level != item.level, on), { onOpen(key, it) }, if (key != naming) null else { { onName(key, it) } }, keys::requestFocus, {
            // Its menu shut again, the keys are the list's.
            keys.requestFocus()
            menu(key)
        }) {
            keys.requestFocus()
            onPick(key)
        }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> NestedList(
    items: List<NestedItem<K>>, picked: K?, onPick: (K) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, menu: (K) -> List<MenuEntry> = { emptyList() },
    lit: Set<K> = emptySet(), onEnter: ((K) -> Unit)? = null, onRename: ((K) -> Unit)? = null,
    onMove: ((moved: K, to: Drop<K>) -> Unit)? = null, refuses: (moved: K, to: Drop<K>) -> String? = { _, _ -> null }, takes: Takes<K>? = null,
): Unit = NestedList(items, picked, onPick, modifier, onOpen, menu, lit, onEnter, onRename, onMove, refuses, takes, null)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> NestedList(
    items: List<NestedItem<K>>, picked: K?, onPick: (K) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, menu: (K) -> List<MenuEntry> = { emptyList() },
): Unit = NestedList(items, picked, onPick, modifier, onOpen, menu, emptySet())

@Composable
private fun <K> NestedRow(item: NestedItem<K>, lit: Boolean, shape: Shape, onOpen: (Boolean) -> Unit, onName: ((String?) -> Unit)?, onNamed: () -> Unit, menu: () -> List<MenuEntry>, onPick: () -> Unit) {
    val colors = Ditto.colors
    val ink = if (lit) colors.onSecondaryContainer else if (item.faded) colors.onSurfaceVariant else colors.onSurface
    ContextMenu(menu, Modifier.padding(start = 32.dp * item.level)) {
        Tooltip(item.tip) {
            Row(
                item.modifier.fillMaxWidth().background(if (lit) colors.secondaryContainer else Ditto.raised, shape)
                    // The list has the keyboard for all its rows, but for a name being typed.
                    .then(if (onName == null) Modifier.focusProperties { canFocus = false }.pressable(shape, onClick = onPick) else Modifier).height(Ditto.sizes.row).padding(start = 8.dp, end = 4.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                if (item.open != null) Box(Modifier.size(14.dp).pressable(CircleShape) { onOpen(!item.open) }, Alignment.Center) {
                    Icon(if (item.open) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowRight, if (item.open) Ditto.words.fold(item.name) else Ditto.words.unfold(item.name), size = 14.dp)
                }
                if (item.icon != null) Icon(
                    item.icon, null, if (item.faded) Modifier.alpha(0.5f) else Modifier, Ditto.sizes.smallIcon,
                    if (item.color != Color.Unspecified) item.color else if (lit) ink else colors.onSurfaceVariant,
                )
                if (onName != null) NameTyping(item.name, onName, onNamed, Modifier.weight(1f)) else Text(item.name, Modifier.weight(1f), color = ink)
                if (item.wrong.isNotEmpty()) Tooltip(item.wrong) { Icon(DittoIcons.Warning, item.wrong, size = Ditto.sizes.smallIcon, tint = colors.warning) }
                item.actions(this)
            }
        }
    }
}
