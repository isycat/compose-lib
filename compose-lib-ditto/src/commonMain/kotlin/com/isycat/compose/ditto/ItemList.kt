package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
    /**
     * Its settings, unfolding inside its own piece while it is picked, or as [open] says; the piece then starts with an
     * arrow. Where they open in a [OneOffPanel] instead, leave this out.
     */
    public val settings: (@Composable ColumnScope.() -> Unit)? = null,
    /** More about it, in a tooltip. */
    public val tip: String = "",
    /** Whether it can be picked. One that cannot, as for want of a model, is quiet and slanted; what else its row has still works. */
    public val pickable: Boolean = true,
    /**
     * Whether it is unfolded, where that is not for the picking to say: its arrow then tells the list's `onOpen`, and shows or
     * hides its [settings] or, for one that others lie in, those. With no `onOpen` there is no arrow, and it stays as it is.
     */
    public val open: Boolean? = null,
    /** How many items it lies within: its piece stands in by as many steps. */
    public val level: Int = 0,
    /** What the icon's colour says, as a kind's; no theme changes that. */
    public val color: Color = Color.Unspecified,
    /** The keys that are its name, drawn as such; [name] is then what a screen reader and its buttons say. */
    public val keys: List<String> = emptyList(),
    public val look: NameLook = NameLook.Plain,
    /** Its name in the face of code. */
    public val mono: Boolean = false,
    /** Goes on its piece, as a tag for tests. */
    public val modifier: Modifier = Modifier,
    /** A small button of its own, before the cross. */
    public val trail: (@Composable () -> Unit)? = null,
) {
    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, value: String = "", icon: ImageVector? = null, picture: (@Composable () -> Unit)? = null, on: Boolean? = null, hidden: Boolean? = null, about: String = "",
        field: (@Composable RowScope.() -> Unit)? = null, settings: (@Composable ColumnScope.() -> Unit)? = null,
    ) : this(key, name, value, icon, picture, on, hidden, about, field, settings, "", true)
}

/** What the name of a [ListItem] says by the way it is written. */
public enum class NameLook {
    Plain,

    /** Stands out among the others. */
    Strong,

    /** Quiet and slanted, though it can be picked, as what comes from elsewhere. */
    Inherited,

    /** Struck through, as what was taken out and can come back. */
    Removed,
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
    /** Hears the arrow of an item that has an [ListItem.open] of its own. */
    onOpen: ((K, Boolean) -> Unit)? = null,
    /** Whether the middle third of a piece takes in what is dragged onto it. */
    intoRows: Boolean = false,
    /** What it does with things dragged to it from elsewhere in the window. */
    takes: Takes<K>? = null,
): Unit = Pieces(
    items, setOfNotNull(picked), { key -> onPick(if (key == picked) null else key) }, modifier, onSwitch, onHide, onRemove, onMove?.let { move -> { moved, to -> move(moved.first(), to) } },
    { moved, to -> refuses(moved.first(), to) }, menu, onOpen, intoRows, takes,
)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, null)

/**
 * An [ItemList] of which several can be [chosen]: a press chooses, Ctrl adds and Shift takes the run between, and all of them
 * are dragged together ([onMove]).
 */
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>,
    chosen: Set<K>,
    onChoose: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    onSwitch: (K, Boolean) -> Unit = { _, _ -> },
    onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null,
    onMove: ((List<K>, Drop<K>) -> Unit)? = null,
    refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null },
    menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null,
    intoRows: Boolean = false,
    takes: Takes<K>? = null,
) {
    val window = LocalWindowInfo.current
    // The keys held as the pointer went down: the window itself only knows those it was told of while it had the keyboard.
    val held = remember { arrayOfNulls<PointerKeyboardModifiers>(1) }
    var from by remember { mutableStateOf<K?>(null) }
    Pieces(
        items, chosen,
        { key ->
            val keys = held[0] ?: window.keyboardModifiers
            held[0] = null
            val adds = keys.isCtrlPressed || keys.isMetaPressed
            val start = items.indexOfFirst { it.key == from }
            if (keys.isShiftPressed && start >= 0) {
                val end = items.indexOfFirst { it.key == key }
                val run = items.subList(minOf(start, end), maxOf(start, end) + 1).filter { it.pickable }.map { it.key }.toSet()
                onChoose(if (adds) chosen + run else run)
            } else {
                from = key
                onChoose(if (!adds) setOf(key) else if (key in chosen) chosen - key else chosen + key)
            }
        },
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) held[0] = event.keyboardModifiers else if (event.type == PointerEventType.Exit) held[0] = null
                }
            }
        },
        onSwitch, onHide, onRemove, onMove, refuses,
        { key ->
            // The menu speaks of what is chosen, so a right press outside it chooses first.
            if (key !in chosen) onChoose(setOf(key))
            menu(key)
        }, onOpen, intoRows, takes,
    )
}

@Composable
private fun <K : Any> Pieces(
    items: List<ListItem<K>>, chosen: Set<K>, onPress: (K) -> Unit, modifier: Modifier, onSwitch: (K, Boolean) -> Unit, onHide: (K, Boolean) -> Unit, onRemove: ((K) -> Unit)?,
    onMove: ((List<K>, Drop<K>) -> Unit)?, refuses: (List<K>, Drop<K>) -> String?, menu: (K) -> List<MenuEntry>, onOpen: ((K, Boolean) -> Unit)?, intoRows: Boolean, takes: Takes<K>?,
) {
    val byKey = remember(items) { items.associateBy { it.key } }
    val step = Ditto.sizes.indent
    ReorderList(
        items.map { it.key }, onMove, modifier, chosen, gap = 2.dp, indent = { step * (byKey[it]?.level ?: 0) }, intoRows = intoRows, refuses = refuses,
        onRest = { if (byKey[it]?.open == false) onOpen?.invoke(it, true) }, takes = takes,
    ) { key ->
        val item = byKey[key] ?: return@ReorderList
        val at = items.indexOf(item)
        val lit = key in chosen
        Piece(
            item, pieceShape(first = at == 0, last = at == items.lastIndex, lit), lit, { onPress(key) }, { onSwitch(key, it) }, { onHide(key, it) }, onRemove?.let { remove -> { remove(key) } },
            onOpen?.takeIf { item.open != null }?.let { open -> { open(key, item.open != true) } },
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
private fun <K> Piece(
    item: ListItem<K>, shape: Shape, lit: Boolean, onPick: () -> Unit, onSwitch: (Boolean) -> Unit, onHide: (Boolean) -> Unit, onRemove: (() -> Unit)?, onOpen: (() -> Unit)?, menu: () -> List<MenuEntry>,
) {
    val colors = Ditto.colors
    val quiet = if (lit) colors.onSecondaryContainer else colors.onSurfaceVariant
    val open = item.open ?: (item.settings != null && lit)
    val arrow = onOpen != null || item.open == null && item.settings != null
    ContextMenu(menu, Modifier.padding(start = Ditto.sizes.indent * item.level)) {
        Column(item.modifier.fillMaxWidth().background(if (lit) colors.secondaryContainer else Ditto.raised, shape)) {
            Tooltip(item.tip) {
                Row(
                    Modifier.fillMaxWidth().then(if (item.pickable) Modifier.pressable(shape, onClick = onPick) else Modifier).heightIn(min = Ditto.sizes.item)
                        .padding(start = if (arrow) 6.dp else 12.dp, end = if (item.hidden != null || onRemove != null || item.trail != null) 6.dp else 12.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                ) {
                    if (arrow) {
                        // One that only the picking unfolds is pressed with its piece.
                        val pressed = if (onOpen == null) Modifier else Modifier.pressable(CircleShape, onClick = onOpen)
                        Box(Modifier.size(14.dp).then(pressed), Alignment.Center) {
                            Icon(if (open) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowRight, if (onOpen == null) null else if (open) Ditto.words.fold(item.name) else Ditto.words.unfold(item.name), size = 14.dp, tint = quiet)
                        }
                    }
                    item.picture?.invoke()
                    if (item.icon != null && item.picture == null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = if (item.color != Color.Unspecified) item.color else quiet)
                    if (item.field == null && item.about.isEmpty()) Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        // The name takes what it needs, and a long value gives way.
                        PieceName(item, lit)
                        if (item.value.isNotEmpty()) Box(Modifier.weight(1f), Alignment.CenterEnd) { PieceValue(item) }
                    } else {
                        Column(if (item.field == null) Modifier.weight(1f) else Modifier.weight(0.4f)) {
                            PieceName(item, lit)
                            if (item.about.isNotEmpty()) Text(item.about, Modifier.padding(bottom = 6.dp), Ditto.type.caption, quiet, lines = 2)
                        }
                        if (item.field != null) Row(Modifier.weight(0.6f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { OnPiece(lit) { item.field.invoke(this) } }
                        if (item.value.isNotEmpty()) PieceValue(item)
                    }
                    if (item.on != null) Switch(item.on, onSwitch, item.name)
                    if (item.hidden != null) IconButton(if (item.hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility, if (item.hidden) Ditto.words.show(item.name) else Ditto.words.hide(item.name), { onHide(!item.hidden) }, size = IconSize.Small)
                    item.trail?.invoke()
                    if (onRemove != null) IconButton(DittoIcons.Close, Ditto.words.remove(item.name), onRemove, size = IconSize.Small)
                }
            }
            if (item.settings != null) Unfolding(open) {
                OnPiece(lit) { PropertyRows(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp), content = item.settings) }
            }
        }
    }
}

@Composable
private fun <K> PieceName(item: ListItem<K>, lit: Boolean) {
    if (item.keys.isNotEmpty()) return Keycaps(item.keys, Modifier.semantics(mergeDescendants = true) { contentDescription = item.name })
    val colors = Ditto.colors
    val slanted = !item.pickable || item.look == NameLook.Inherited
    val off = item.on == false || item.hidden == true || slanted || item.look == NameLook.Removed
    val style = (if (item.mono) Ditto.type.code.copy(fontSize = Ditto.type.body.fontSize, lineHeight = Ditto.type.body.lineHeight) else Ditto.type.body).let {
        when {
            slanted -> it.copy(fontStyle = FontStyle.Italic)
            item.look == NameLook.Strong -> it.copy(fontWeight = FontWeight.SemiBold)
            item.look == NameLook.Removed -> it.copy(textDecoration = TextDecoration.LineThrough)
            else -> it
        }
    }
    Text(item.name, style = style, color = if (off) colors.onSurfaceVariant else if (lit) colors.onSecondaryContainer else colors.onSurface)
}

@Composable
private fun <K> PieceValue(item: ListItem<K>) =
    Text(item.value, style = if (item.pickable) Ditto.type.caption else Ditto.type.caption.copy(fontStyle = FontStyle.Italic), color = Ditto.colors.onSurfaceVariant)

/** What a program puts on a piece: its text and icons take the lit piece's colour, the quiet ones too. */
@Composable
private fun OnPiece(lit: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInk provides if (lit) Ditto.colors.onSecondaryContainer else Color.Unspecified, content = content)
}
