package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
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
    /** A small button of its own, before the eye and the cross. */
    public val trail: (@Composable () -> Unit)? = null,
    /** A quiet word before its name, which it is said with: “Rotation of”, “Frozen from”. */
    public val before: String = "",
    /** What is wrong with it, in words under its name: a link that doesn't hold, a constraint that repeats another. */
    public val wrong: String = "",
    /** Goes to the thing its name stands for, as a sketch or a face: the name is then a [TextLink]. */
    public val onFollow: (() -> Unit)? = null,
    /** Hears the pointer come over a name that is a link, and leave it, to light what it goes to. */
    public val onPoint: (Boolean) -> Unit = {},
    /** What the colour of its [value] says, as a changed file's; no theme changes that. */
    public val valueColor: Color = Color.Unspecified,
    /**
     * What stands beside its piece in a column of its own, as a branch graph's lines and dot. It is as high as the piece and the
     * gap under it, so that a line goes on into the next one's. The list then stays in one column.
     */
    public val beside: (@Composable () -> Unit)? = null,
) {
    @Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
    check: (K, String) -> Refusal? = { _, _ -> null }, adding: (@Composable RowScope.() -> Unit)? = null,
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, { _, _ -> })

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
    check: (K, String) -> Refusal? = { _, _ -> null }, adding: (@Composable RowScope.() -> Unit)? = null,
): Unit = ItemList(items, chosen, onChoose, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, { _, _ -> })

@Deprecated("Kept for programs built against 1.0.18", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, value: String = "", icon: ImageVector? = null, picture: (@Composable () -> Unit)? = null, on: Boolean? = null, hidden: Boolean? = null, about: String = "",
        field: (@Composable RowScope.() -> Unit)? = null, settings: (@Composable ColumnScope.() -> Unit)? = null, tip: String = "", pickable: Boolean = true, open: Boolean? = null, level: Int = 0,
        color: Color = Color.Unspecified, keys: List<String> = emptyList(), look: NameLook = NameLook.Plain, mono: Boolean = false, modifier: Modifier = Modifier, trail: (@Composable () -> Unit)? = null,
    ) : this(key, name, value, icon, picture, on, hidden, about, field, settings, tip, pickable, open, level, color, keys, look, mono, modifier, trail, "")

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

    /** Struck through, quiet and slanted, as what was taken out and can come back. */
    Removed,
}

/**
 * Things of one kind that are picked, switched, removed and put in order: modifiers, layers, bindings, targets. Each is a
 * piece on a ground of its own, 2 apart, and the [picked] one is lit. Its settings open in a one-off panel beside the
 * list, where they are many or need the view, or unfold in it ([ListItem.settings]), where they are a few rows; one
 * list does one of the two. Pieces are dragged into another order ([onMove]), and what else can be done with one is its [menu].
 *
 * Where there is room they stand in as many equal columns as fit, read down and then across: 200 is enough for a piece of
 * one line, and 320 for one with a second line, a switch or buttons. Those put in order by hand or unfolding stay in one column,
 * and so do all with [oneColumn].
 * Where a pick only shows something, a [Looking] round it ends that with a press on anything else.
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
    /** The one whose name is being typed where it stands, as the program says; [onName] hears the name it got, or null where it stays as it was. */
    naming: K? = null,
    onName: (K, String?) -> Unit = { _, _ -> },
    /** Whether it stays in one column however wide it is, as where each piece says several things in line with the others'. */
    oneColumn: Boolean = false,
    /** Why the name being typed can't be kept, as one that is taken; the typing then goes on. */
    check: (K, String) -> Refusal? = { _, _ -> null },
    /** A last piece for an item that is still being filled in: its name, its value. Null while none is. */
    adding: (@Composable RowScope.() -> Unit)? = null,
    /**
     * Hears of what is dragged here, as it goes on: its key, and where it would go let go now; null where it would stay as
     * it is, as over a place that [refuses] it or beside the list. Null once more as it ends, after [onMove].
     */
    onOver: (K, Drop<K>?) -> Unit = { _, _ -> },
    /** Hears which one the pointer is on, and null as it leaves or as that one goes, as to light in the view what it stands for. */
    onLight: (K?) -> Unit = {},
): Unit = Pieces(
    items, setOfNotNull(picked), { key -> onPick(if (key == picked) null else key) }, { key -> if (key != picked) onPick(key) }, modifier, onSwitch, onHide, onRemove, onMove?.let { move -> { moved, to -> move(moved.first(), to) } },
    { moved, to -> refuses(moved.first(), to) },
    { key ->
        // The menu speaks of what is picked, so a right press on another picks it first.
        if (key != picked) onPick(key)
        menu(key)
    }, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, { moved, to -> onOver(moved.first(), to) }, onLight,
)

@Deprecated("Kept for programs built against 1.0.18", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, { _, _ -> null }, null)

@Deprecated("Kept for programs built against 1.0.18", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
): Unit = ItemList(items, chosen, onChoose, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, { _, _ -> null }, null)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> },
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, false)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null,
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, null)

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
    naming: K? = null,
    onName: (K, String?) -> Unit = { _, _ -> },
    /** Whether it stays in one column however wide it is, as where each piece says several things in line with the others'. */
    oneColumn: Boolean = false,
    /** Why the name being typed can't be kept, as one that is taken; the typing then goes on. */
    check: (K, String) -> Refusal? = { _, _ -> null },
    /** A last piece for an item that is still being filled in: its name, its value. Null while none is. */
    adding: (@Composable RowScope.() -> Unit)? = null,
    /**
     * Hears of what is dragged here, as it goes on: the keys, and where they would go let go now; null where they would stay as
     * they are, as over a place that [refuses] them or beside the list. Null once more as it ends, after [onMove].
     */
    onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
    /** Hears which one the pointer is on, and null as it leaves or as that one goes, as to light in the view what it stands for. */
    onLight: (K?) -> Unit = {},
) {
    val held = rememberHeardKeys()
    var from by remember { mutableStateOf<K?>(null) }
    Pieces(
        items, chosen,
        { key ->
            val keys = held.held()
            val adds = keys.ctrl || keys.meta
            val start = items.indexOfFirst { it.key == from }
            if (keys.shift && start >= 0) {
                val end = items.indexOfFirst { it.key == key }
                val run = items.subList(minOf(start, end), maxOf(start, end) + 1).filter { it.pickable }.map { it.key }.toSet()
                onChoose(if (adds) chosen + run else run)
            } else {
                from = key
                onChoose(if (!adds) setOf(key) else if (key in chosen) chosen - key else chosen + key)
            }
        },
        { key ->
            from = key
            onChoose(setOf(key))
        },
        modifier.then(held.hears),
        onSwitch, onHide, onRemove, onMove, refuses,
        { key ->
            // The menu speaks of what is chosen, so a right press outside it chooses first.
            if (key !in chosen) onChoose(setOf(key))
            menu(key)
        }, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, onOver, onLight,
    )
}

@Deprecated("Kept for programs built against 1.0.65", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, picked: K?, onPick: (K?) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((K, Drop<K>) -> Unit)? = null, refuses: (K, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
    check: (K, String) -> Refusal? = { _, _ -> null }, adding: (@Composable RowScope.() -> Unit)? = null, onOver: (K, Drop<K>?) -> Unit = { _, _ -> },
): Unit = ItemList(items, picked, onPick, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, onOver, {})

@Deprecated("Kept for programs built against 1.0.65", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> }, oneColumn: Boolean = false,
    check: (K, String) -> Refusal? = { _, _ -> null }, adding: (@Composable RowScope.() -> Unit)? = null, onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
): Unit = ItemList(items, chosen, onChoose, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, oneColumn, check, adding, onOver, {})

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null, naming: K? = null, onName: (K, String?) -> Unit = { _, _ -> },
): Unit = ItemList(items, chosen, onChoose, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, false)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ItemList(
    items: List<ListItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onSwitch: (K, Boolean) -> Unit = { _, _ -> }, onHide: (K, hidden: Boolean) -> Unit = { _, _ -> },
    onRemove: ((K) -> Unit)? = null, onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, menu: (K) -> List<MenuEntry> = { emptyList() },
    onOpen: ((K, Boolean) -> Unit)? = null, intoRows: Boolean = false, takes: Takes<K>? = null,
): Unit = ItemList(items, chosen, onChoose, modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, null)

@Composable
private fun <K : Any> Pieces(
    items: List<ListItem<K>>, chosen: Set<K>, onPress: (K) -> Unit,
    /** Hears where the arrows bring the keyboard, while something is picked: that goes along. */
    onStep: (K) -> Unit, modifier: Modifier, onSwitch: (K, Boolean) -> Unit, onHide: (K, Boolean) -> Unit, onRemove: ((K) -> Unit)?,
    onMove: ((List<K>, Drop<K>) -> Unit)?, refuses: (List<K>, Drop<K>) -> String?, menu: (K) -> List<MenuEntry>, onOpen: ((K, Boolean) -> Unit)?, intoRows: Boolean, takes: Takes<K>?,
    naming: K?, onName: (K, String?) -> Unit, oneColumn: Boolean, check: (K, String) -> Refusal?, adding: (@Composable RowScope.() -> Unit)?,
    onOver: (List<K>, Drop<K>?) -> Unit, onLight: (K?) -> Unit,
    /** Whether another piece follows the last. */
    goesOn: Boolean = false,
) {
    if (adding != null) {
        Column(modifier, Arrangement.spacedBy(BETWEEN)) {
            if (items.isNotEmpty()) Pieces(items, chosen, onPress, onStep, Modifier, onSwitch, onHide, onRemove, onMove, refuses, menu, onOpen, intoRows, takes, naming, onName, true, check, null, onOver, onLight, goesOn = true)
            Row(
                Modifier.fillMaxWidth().background(Ditto.raised, pieceShape(items.isEmpty(), last = true, lit = false)).heightIn(min = Ditto.sizes.item).padding(horizontal = 12.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically, adding,
            )
        }
        return
    }
    val byKey = remember(items) { items.associateBy { it.key } }
    val steps = remember { PieceSteps() }
    val label = Ditto.sizes.label
    val names = remember(label) { LabelColumn(label) }
    val under = remember { UnderPointer<K>() }
    under.tell = onLight
    val stepped: (Int) -> Unit = { at -> items.getOrNull(at)?.let { if (chosen.isNotEmpty()) onStep(it.key) } }
    val picked = items.indexOfFirst { it.key in chosen }
    steps.stop = if (picked >= 0 && items[picked].pickable) picked else items.indexOfFirst { it.pickable }
    val bare = items.lastOrNull()?.let { it.on == null && it.hidden == null && it.trail == null && it.field == null && it.settings == null && it.open == null && onRemove == null } == true
    val lies = modifier.onFocusChanged { if (!it.hasFocus) steps.passing = false }.onPreviewKeyEvent {
        // Heard before anything on a piece takes it: a field may move the keyboard on by itself.
        if (it.type == KeyEventType.KeyDown) steps.passing = it.key == Key.Tab
        false
    }.pointerInput(steps) {
        awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) steps.passing = false }
    }.focusProperties {
        // Tab comes to what is picked, from where the arrows go on; backwards it comes to what is on the last piece first.
        onEnter = {
            if (requestedFocusDirection == FocusDirection.Next) steps.pieces[picked]?.requestFocus()
            else if (requestedFocusDirection == FocusDirection.Previous && bare) steps.pieces[steps.stop]?.requestFocus()
        }
    }.focusGroup()
    val step = Ditto.sizes.indent
    if (!oneColumn && onMove == null && takes == null && items.size > 1 && items.none { it.settings != null || it.open != null || it.level > 0 || it.beside != null }) {
        val large = onRemove != null || items.any { it.about.isNotEmpty() || it.on != null || it.hidden != null || it.trail != null || it.field != null || it.wrong.isNotEmpty() }
        return Columns(items.size, if (large) 320.dp else 200.dp, lies) { at, first, last ->
            val item = items[at]
            val key = item.key
            key(key) {
                val lit = key in chosen
                Piece(item, under, pieceShape(first, last, lit), lit, chosen.isNotEmpty(), { onPress(key) }, { onSwitch(key, it) }, { onHide(key, it) }, onRemove?.let { remove -> { remove(key) } }, null, if (key == naming) { { onName(key, it) } } else null, { check(key, it) }, steps, at, stepped, names) { menu(key) }
            }
        }
    }
    ReorderList(
        items.map { it.key }, onMove, lies, chosen, gap = 2.dp, indent = { step * (byKey[it]?.level ?: 0) }, intoRows = intoRows, refuses = refuses,
        onRest = { if (byKey[it]?.open == false) onOpen?.invoke(it, true) }, takes = takes, onOver = onOver,
    ) { key ->
        val item = byKey[key] ?: return@ReorderList
        val at = items.indexOf(item)
        val lit = key in chosen
        val last = at == items.lastIndex && !goesOn
        Beside(item.beside, if (last) 0.dp else BETWEEN) { Piece(
            item, under, pieceShape(first = at == 0, last, lit), lit, chosen.isNotEmpty(), { onPress(key) }, { onSwitch(key, it) }, { onHide(key, it) }, onRemove?.let { remove -> { remove(key) } },
            onOpen?.takeIf { item.open != null }?.let { open -> { open(key, item.open != true) } }, if (key == naming) { { onName(key, it) } } else null, { check(key, it) }, steps, at, stepped, names,
        ) { menu(key) } }
    }
}

/** [piece] with [beside] at its left, which reaches [on] past its foot. */
@Composable
private fun Beside(beside: (@Composable () -> Unit)?, on: Dp, piece: @Composable () -> Unit) {
    if (beside == null) return piece()
    Layout({
        Box(propagateMinConstraints = true) { beside() }
        Box(propagateMinConstraints = true) { piece() }
    }, Modifier.fillMaxWidth()) { (side, main), constraints ->
        // How wide it is comes first, then how high the piece is in what that leaves.
        val wide = side.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(constraints.maxWidth)
        val placed = main.measure(Constraints.fixedWidth(constraints.maxWidth - wide))
        val drawn = side.measure(Constraints.fixed(wide, placed.height + on.roundToPx()))
        layout(constraints.maxWidth, placed.height) {
            drawn.placeRelative(0, 0)
            placed.placeRelative(wide, 0)
        }
    }
}

/** [count] pieces in as many equal columns as have [least] each, 16 apart, read down and then across; each is told whether it is its column's [first] or [last]. */
@Composable
private fun Columns(count: Int, least: Dp, modifier: Modifier, piece: @Composable (Int, first: Boolean, last: Boolean) -> Unit) {
    var columns by remember { mutableIntStateOf(1) }
    val starts = remember(count, columns) { columnStarts(count, columns.coerceAtMost(count)) }
    Layout({ repeat(count) { Box(propagateMinConstraints = true) { piece(it, it in starts, it + 1 == count || it + 1 in starts) } } }, modifier.fillMaxWidth(), remember(count, least) {
        object : MeasurePolicy {
            private fun Density.fit(width: Int) = if (width == Constraints.Infinity) 1 else ((width + APART.roundToPx()) / (least + APART).roundToPx()).coerceIn(1, count)

            private fun Density.wide(width: Int, columns: Int) = (width - APART.roundToPx() * (columns - 1)) / columns

            private fun Density.high(heights: List<Int>, columns: Int): Int {
                val from = columnStarts(count, columns) + count
                return from.zipWithNext { start, end -> heights.subList(start, end).sum() + (end - start - 1) * BETWEEN.roundToPx() }.max()
            }

            override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                val fit = fit(constraints.maxWidth)
                columns = fit
                val from = columnStarts(count, fit)
                val room = if (constraints.hasBoundedWidth) constraints.maxWidth else measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
                val wide = wide(room, fit)
                val placed = measurables.map { it.measure(Constraints.fixedWidth(wide)) }
                return layout(room, constraints.constrainHeight(high(placed.map { it.height }, fit))) {
                    var column = -1
                    var y = 0
                    placed.forEachIndexed { at, one ->
                        if (at in from) {
                            column++
                            y = 0
                        }
                        one.placeRelative(column * (wide + APART.roundToPx()), y)
                        y += one.height + BETWEEN.roundToPx()
                    }
                }
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.maxOf { it.minIntrinsicWidth(height) }

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.maxOf { it.maxIntrinsicWidth(height) }

            override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
                fit(width).let { fit -> high(measurables.map { it.minIntrinsicHeight(if (width == Constraints.Infinity) width else wide(width, fit)) }, fit) }

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
                fit(width).let { fit -> high(measurables.map { it.maxIntrinsicHeight(if (width == Constraints.Infinity) width else wide(width, fit)) }, fit) }
        }
    })
}

/** The first of each of [columns] of [count] pieces, the earlier columns one longer where they don't come out even. */
internal fun columnStarts(count: Int, columns: Int): List<Int> = (0 until columns).map { it * (count / columns) + minOf(it, count % columns) }

/** Between two columns of pieces, and between two pieces in one. */
private val APART = 16.dp
private val BETWEEN = 2.dp

/** 12 at a segmented list's two ends and all round the lit piece, 4 between pieces. */
internal fun pieceShape(first: Boolean, last: Boolean, lit: Boolean): Shape {
    val top = if (first || lit) 12.dp else 4.dp
    val foot = if (last || lit) 12.dp else 4.dp
    return RoundedCornerShape(top, top, foot, foot)
}

/**
 * The pieces of a list that take the keyboard, by where they stand: Up and Down go from one to the next, past what is on them.
 * For Tab they are one stop together, at [stop]; it goes on through the fields and buttons on them.
 */
internal class PieceSteps {
    val pieces = mutableMapOf<Int, FocusRequester>()

    /** The piece Tab stops at: the one picked, or the first. */
    var stop = -1

    /** Whether Tab is what moves the keyboard. */
    var passing = false

    /** Where the keyboard went, or null at the end. */
    fun from(at: Int, by: Int): Int? {
        val on = pieces.keys.filter { if (by > 0) it > at else it < at }
        return (if (by > 0) on.minOrNull() else on.maxOrNull())?.also { pieces[it]?.requestFocus() }
    }
}

/** Which piece of a list the pointer is on: the next one is told of before the last is left, or after. */
private class UnderPointer<K> {
    var tell: (K?) -> Unit = {}
    private var on: K? = null

    fun left(key: K) {
        if (on != key) return
        on = null
        tell(null)
    }

    fun hears(key: K): Modifier = Modifier.pointerInput(this, key) {
        awaitPointerEventScope {
            while (true) when (awaitPointerEvent(PointerEventPass.Initial).type) {
                PointerEventType.Enter -> {
                    on = key
                    tell(key)
                }
                PointerEventType.Exit -> left(key)
            }
        }
    }
}

@Composable
private fun <K> Piece(
    item: ListItem<K>, under: UnderPointer<K>, shape: Shape, lit: Boolean,
    /** Whether one of the list is picked, which another then takes the place of. */
    turns: Boolean, onPick: () -> Unit, onSwitch: (Boolean) -> Unit, onHide: (Boolean) -> Unit, onRemove: (() -> Unit)?, onOpen: (() -> Unit)?,
    /** Given while its name is being typed. */
    onName: ((String?) -> Unit)?, check: (String) -> Refusal?, steps: PieceSteps, at: Int, onStep: (Int) -> Unit,
    /** The names' column of the settings of all pieces, so that their values line up from one to the next. */
    names: LabelColumn, menu: () -> List<MenuEntry>,
) {
    val keys = remember { FocusRequester() }
    DisposableEffect(steps, at, item.pickable) {
        if (item.pickable) steps.pieces[at] = keys
        onDispose { if (steps.pieces[at] === keys) steps.pieces.remove(at) }
    }
    DisposableEffect(under, item.key) { onDispose { under.left(item.key) } }
    // Whether the piece itself has the keyboard, and not something on it.
    val here = remember { booleanArrayOf(false) }
    var returns by remember { mutableStateOf(false) }
    LaunchedEffect(onName == null) {
        // The piece takes the keyboard once it can be pressed again.
        if (onName == null && returns) {
            steps.passing = false
            keys.requestFocus()
        }
        returns = false
    }
    val colors = Ditto.colors
    val quiet = if (lit) colors.onSecondaryContainer else colors.onSurfaceVariant
    val open = item.open ?: (item.settings != null && lit)
    val own = if (lit) Modifier else Modifier.lookedPast()
    val arrow = onOpen != null || item.open == null && item.settings != null
    val word = Ditto.words.rename
    // What its menu has for that.
    fun renames() = menu().firstNotNullOfOrNull { entry -> (entry as? MenuItem)?.takeIf { row -> row.enabled && row.text.trimEnd('…', '.') == word } }
    val renameKey = LocalRenameKey.current
    val twice = remember { PressedTwice() }
    ContextMenu(menu, Modifier.padding(start = Ditto.sizes.indent * item.level)) {
        Column(item.modifier.fillMaxWidth().then(under.hears(item.key)).then(if (lit) Modifier.lookedAt() else Modifier).background(if (lit) colors.secondaryContainer else Ditto.raised, shape)) {
            Tooltip(item.tip) {
                Row(
                    Modifier.fillMaxWidth().onKeyEvent {
                        if (here[0] && renameKey.pressed(it)) return@onKeyEvent renames()?.onClick?.invoke() != null
                        if (!here[0] || it.type != KeyEventType.KeyDown || it.isCtrlPressed || it.isAltPressed || it.isMetaPressed || it.isShiftPressed) return@onKeyEvent false
                        when (it.key) {
                            Key.DirectionDown -> steps.from(at, 1)?.let(onStep)
                            Key.DirectionUp -> steps.from(at, -1)?.let(onStep)
                            Key.DirectionRight -> if (onOpen != null && !open) onOpen() else return@onKeyEvent false
                            Key.DirectionLeft -> if (onOpen != null && open) onOpen() else return@onKeyEvent false
                            else -> return@onKeyEvent false
                        }
                        true
                    }.focusRequester(keys).onFocusChanged { here[0] = it.isFocused }.focusProperties { if (steps.passing && at != steps.stop && !here[0]) canFocus = false }.then(if (item.pickable && onName == null) Modifier.then(twice.hears).pressable(shape) {
                        val naming = if (twice.click()) renames()?.onClick else null
                        // The first press of a chosen one let go of it: what is renamed stays chosen.
                        if (naming == null || !lit) onPick()
                        naming?.invoke()
                    } else Modifier)
                        .then(if (turns && !lit && item.pickable) Modifier.lookedAt() else Modifier).heightIn(min = Ditto.sizes.item)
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
                    if (item.field == null && item.about.isEmpty() && item.wrong.isEmpty()) Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        // The name takes what it needs, and a long value gives way.
                        if (onName != null) NameTyping(item.name, onName, { returns = true }, Modifier.weight(1f), nameStyle(item), check) else PieceName(item, lit)
                        if (item.value.isNotEmpty() && onName == null) Box(Modifier.weight(1f), Alignment.CenterEnd) { PieceValue(item) }
                    } else {
                        Column(if (item.field == null) Modifier.weight(1f) else Modifier.weight(0.4f)) {
                            if (onName != null) NameTyping(item.name, onName, { returns = true }, style = nameStyle(item), check = check) else PieceName(item, lit)
                            if (item.about.isNotEmpty()) Text(item.about, Modifier.padding(bottom = 6.dp), Ditto.type.caption, quiet, lines = 2)
                            if (item.wrong.isNotEmpty()) Text(item.wrong, Modifier.padding(bottom = 6.dp), Ditto.type.caption, colors.error, lines = 4)
                        }
                        if (item.field != null) Row(Modifier.weight(0.6f).then(own), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { OnPiece(lit) { item.field.invoke(this) } }
                        if (item.value.isNotEmpty()) PieceValue(item)
                    }
                    if (item.on != null || item.hidden != null || item.trail != null || onRemove != null) Row(own, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        if (item.on != null) Switch(item.on, onSwitch, item.name)
                        item.trail?.invoke()
                        if (item.hidden != null) IconButton(if (item.hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility, if (item.hidden) Ditto.words.show(item.name) else Ditto.words.hide(item.name), { onHide(!item.hidden) }, size = IconSize.Small)
                        if (onRemove != null) IconButton(DittoIcons.Close, Ditto.words.remove(item.name), onRemove, size = IconSize.Small)
                    }
                }
            }
            if (item.settings != null) Unfolding(open) {
                OnPiece(lit) { PropertyRows(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp), names, item.settings) }
            }
        }
    }
}

/** Tells the second of two quick presses of the pointer on a piece itself; one on what stands on it, as a field, is none. */
private class PressedTwice {
    private var pressed = 0L
    private var clicked: Long? = null
    private var twice = false

    /** Whether the click that comes now is the second one. */
    fun click(): Boolean {
        val second = twice
        clicked = if (second) null else pressed
        twice = false
        return second
    }

    val hears: Modifier = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val at = event.changes.first().uptimeMillis
                if (event.type == PointerEventType.Press) {
                    twice = clicked?.let { at - it < viewConfiguration.doubleTapTimeoutMillis } == true
                    pressed = at
                    clicked = null
                } else if (event.type != PointerEventType.Release && event.changes.none { it.pressed }) twice = false
            }
        }
    }
}

@Composable
private fun <K> PieceName(item: ListItem<K>, lit: Boolean) {
    if (item.keys.isNotEmpty()) return Keycaps(item.keys, Modifier.semantics(mergeDescendants = true) { contentDescription = item.name })
    val colors = Ditto.colors
    val off = item.on == false || item.hidden == true || item.isSlanted()
    val color = if (off) colors.onSurfaceVariant else if (lit) colors.onSecondaryContainer else colors.onSurface
    val name: @Composable () -> Unit = {
        if (item.onFollow != null) TextLink(item.name, item.onFollow, style = nameStyle(item), onPoint = item.onPoint) else Text(item.name, style = nameStyle(item), color = color)
    }
    if (item.before.isEmpty()) name() else Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(item.before, style = Ditto.type.caption, color = if (lit) colors.onSecondaryContainer else colors.onSurfaceVariant)
        name()
    }
}

private fun ListItem<*>.isSlanted() = !pickable || look == NameLook.Inherited || look == NameLook.Removed

/** The face of code looks as large as the names beside it at this share of their size. */
private const val MONO = 0.92f

@Composable
private fun nameStyle(item: ListItem<*>): TextStyle =
    (if (item.mono) Ditto.type.code.copy(fontSize = Ditto.type.body.fontSize * MONO, lineHeight = Ditto.type.body.lineHeight) else Ditto.type.body).let {
        when {
            item.isSlanted() -> it.copy(fontStyle = FontStyle.Italic, textDecoration = if (item.look == NameLook.Removed) TextDecoration.LineThrough else null)
            item.look == NameLook.Strong -> it.copy(fontWeight = FontWeight.SemiBold)
            else -> it
        }
    }

@Composable
private fun <K> PieceValue(item: ListItem<K>) =
    Text(item.value, style = if (item.isSlanted()) Ditto.type.caption.copy(fontStyle = FontStyle.Italic) else Ditto.type.caption, color = if (item.valueColor != Color.Unspecified) item.valueColor else Ditto.colors.onSurfaceVariant)

/** What a program puts on a piece: its text and icons take the lit piece's colour, the quiet ones too. */
@Composable
private fun OnPiece(lit: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInk provides if (lit) Ditto.colors.onSecondaryContainer else Color.Unspecified, content = content)
}
