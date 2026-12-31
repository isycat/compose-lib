package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A small sign after a row's name in a [Tree] that says in words what it means ([tip]), or can be pressed, as one that opens the document a part came from. */
@Stable
public class TreeMark(
    public val icon: ImageVector,
    /** What it means, or what a press on it does, in a tooltip. */
    public val tip: String,
    /** Goes on it, as a tag for tests. */
    public val modifier: Modifier = Modifier,
    /** Hears a press on it, which chooses nothing. */
    public val onPress: (() -> Unit)? = null,
)

/**
 * The rows of a [Tree] by their [keys] alone, from the top and without those a folded one hides: an [item] is asked for only
 * as its row is drawn, or something is done with it. For a tree of thousands, of which a few are seen. State that [item]
 * reads draws only the rows again that read it; [keys] tell which rows there are, and in what order.
 */
@Stable
public class TreeRows<K : Any> internal constructor(public val keys: List<K>, internal val unfolds: Boolean, internal val from: From<K>) {
    /**
     * [level] and [name] are what the items have. A program that knows them for less than a whole item gives them: dragging and typing a name's first letters ask them of many.
     * [unfolds] says whether any row of them all has rows in it, shown or not ([TreeItem.open]): where none has, no room is kept for arrows.
     * The tree cannot tell by itself, as it asks only for the items that are seen.
     */
    public constructor(keys: List<K>, level: ((K) -> Int)? = null, name: ((K) -> String)? = null, unfolds: Boolean = true, item: (K) -> TreeItem<K>) : this(
        keys, unfolds,
        object : From<K> {
            override fun at(index: Int) = item(keys[index])
            override fun level(index: Int) = if (level != null) level(keys[index]) else at(index).level
            override fun name(index: Int) = if (name != null) name(keys[index]) else at(index).name
        },
    )

    @Deprecated("Kept for programs built against 1.0.64", level = DeprecationLevel.HIDDEN)
    public constructor(keys: List<K>, level: ((K) -> Int)? = null, name: ((K) -> String)? = null, item: (K) -> TreeItem<K>) : this(keys, level, name, true, item)

    /** What there is to know of each row, by its place. */
    internal interface From<K> {
        fun at(index: Int): TreeItem<K>
        fun level(index: Int): Int = at(index).level
        fun name(index: Int): String = at(index).name
    }
}

/** A row of a [Tree], as it stands now: a program gives only the rows that no folded one hides, from the top. */
public class TreeItem<K>(
    public val key: K,
    public val name: String,
    /** How many rows it lies within. */
    public val level: Int = 0,
    public val icon: ImageVector? = null,
    /** What the icon's colour says, as an operation's or a file kind's; no theme changes that. With no [icon] it is a swatch, as a layer's. */
    public val color: Color = Color.Unspecified,
    /** What the icon does not say, in a word at the right: the first to go where there is no room. */
    public val detail: String = "",
    /** Whether the rows in it show, or null where there are none. While that is so of every row of the tree, none keeps room for an arrow. */
    public val open: Boolean? = null,
    /** Whether it is hidden in the view, or null where it cannot be. */
    public val hidden: Boolean? = null,
    public val suppressed: Boolean = false,
    /** What is wrong with it, on a second line. */
    public val wrong: String = "",
    /** Something in it is wrong. */
    public val troubled: Boolean = false,
    /** What it is besides, after its name, in this order: linked, locked, imported. */
    public val marks: List<ImageVector> = emptyList(),
    /** What to call a thing that is only being made, whose row stands where it will be: seen while its name is typed. */
    public val asks: String = "",
    /** Takes it out, by the cross that its row has under the pointer, while it is chosen, and always at the larger sizes; without, a row has none. */
    public val onRemove: (() -> Unit)? = null,
    /** Whether it is locked, or null where it cannot be: its row has a lock, faint while it is not, and shows its eye at all times. */
    public val locked: Boolean? = null,
    /** Locks it, or unlocks it, by that lock. */
    public val onLock: (Boolean) -> Unit = {},
    /** Where the letters stand in its name that a search found, as [matched] tells them: they are marked. */
    public val hits: List<Int> = emptyList(),
    /** It takes no part now, though it is neither hidden nor suppressed: its row is as dim as a hidden one's. */
    public val inactive: Boolean = false,
    /** Goes on its row, as a tag for tests. */
    public val modifier: Modifier = Modifier,
    /** A small button or mark of the program's own at its row's end, before the lock. */
    public val trail: (@Composable () -> Unit)? = null,
    /** Opens it to be edited, by the pencil its row then has, as a part of an assembly has one. */
    public val onEdit: (() -> Unit)? = null,
    /** What its name leaves out, quietly on a second line, as what it is linked to. What is [wrong] stands there instead. */
    public val note: String = "",
    /** More [marks], after those, that have a tooltip or can be pressed. */
    public val signs: List<TreeMark> = emptyList(),
    /** Something in it is chosen in the view, as a face of what it made: its row is lit faintly, to say where that lives. */
    public val holds: Boolean = false,
    /** A bar at its row's start in this colour, which says how it stands to what is chosen, as that one is built on the other. */
    public val bar: Color = Color.Unspecified,
) {
    @Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, level: Int = 0, icon: ImageVector? = null, color: Color = Color.Unspecified, detail: String = "", open: Boolean? = null, hidden: Boolean? = null,
        suppressed: Boolean = false, wrong: String = "", troubled: Boolean = false, marks: List<ImageVector> = emptyList(), asks: String = "", onRemove: (() -> Unit)? = null, locked: Boolean? = null,
        onLock: (Boolean) -> Unit = {}, hits: List<Int> = emptyList(), inactive: Boolean = false, modifier: Modifier = Modifier, trail: (@Composable () -> Unit)? = null, onEdit: (() -> Unit)? = null,
        note: String = "",
    ) : this(
        key, name, level, icon, color, detail, open, hidden, suppressed, wrong, troubled, marks, asks, onRemove, locked, onLock, hits, inactive, modifier, trail, onEdit, note, emptyList(),
    )

    @Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, level: Int = 0, icon: ImageVector? = null, color: Color = Color.Unspecified, detail: String = "", open: Boolean? = null, hidden: Boolean? = null,
        suppressed: Boolean = false, wrong: String = "", troubled: Boolean = false, marks: List<ImageVector> = emptyList(), asks: String = "", onRemove: (() -> Unit)? = null, locked: Boolean? = null,
        onLock: (Boolean) -> Unit = {}, hits: List<Int> = emptyList(), inactive: Boolean = false, modifier: Modifier = Modifier, trail: (@Composable () -> Unit)? = null,
    ) : this(
        key, name, level, icon, color, detail, open, hidden, suppressed, wrong, troubled, marks, asks, onRemove, locked, onLock, hits, inactive, modifier, trail, null, "",
    )

    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, onRemove: (() -> Unit)?, locked: Boolean?, onLock: (Boolean) -> Unit, level: Int = 0, icon: ImageVector? = null, color: Color = Color.Unspecified, detail: String = "",
        open: Boolean? = null, hidden: Boolean? = null, suppressed: Boolean = false, wrong: String = "", troubled: Boolean = false, marks: List<ImageVector> = emptyList(), asks: String = "",
    ) : this(key, name, level, icon, color, detail, open, hidden, suppressed, wrong, troubled, marks, asks, onRemove, locked, onLock, emptyList(), false)

    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, level: Int = 0, icon: ImageVector? = null, color: Color = Color.Unspecified, detail: String = "", open: Boolean? = null, hidden: Boolean? = null,
        suppressed: Boolean = false, wrong: String = "", troubled: Boolean = false, marks: List<ImageVector> = emptyList(), asks: String = "",
    ) : this(key, name, level, icon, color, detail, open, hidden, suppressed, wrong, troubled, marks, asks, null, null, {}, emptyList(), false)

    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: K, name: String, onRemove: (() -> Unit)?, level: Int = 0, icon: ImageVector? = null, color: Color = Color.Unspecified, detail: String = "", open: Boolean? = null,
        hidden: Boolean? = null, suppressed: Boolean = false, wrong: String = "", troubled: Boolean = false, marks: List<ImageVector> = emptyList(), asks: String = "",
    ) : this(key, name, level, icon, color, detail, open, hidden, suppressed, wrong, troubled, marks, asks, onRemove, null, {}, emptyList(), false)
}

/** Whether [other] has the same row, whatever it does: many programs make their items anew each time, and only a row that looks different is drawn again. */
private fun <K> TreeItem<K>.looksLike(other: TreeItem<K>): Boolean = this === other || key == other.key && name == other.name && level == other.level && icon === other.icon && color == other.color &&
    detail == other.detail && open == other.open && hidden == other.hidden && suppressed == other.suppressed && wrong == other.wrong && troubled == other.troubled && marks == other.marks && asks == other.asks &&
    (onRemove == null) == (other.onRemove == null) && locked == other.locked && hits == other.hits && inactive == other.inactive && modifier == other.modifier && trail === other.trail && (onEdit == null) == (other.onEdit == null) && note == other.note &&
    holds == other.holds && bar == other.bar && signs.size == other.signs.size && signs.indices.all { signs[it].looksLike(other.signs[it]) }

private fun TreeMark.looksLike(other: TreeMark) = this === other || icon === other.icon && tip == other.tip && modifier == other.modifier && (onPress == null) == (other.onPress == null)

/**
 * The tree of a model, a scene or files, or a plain list of such things. A press chooses, Ctrl adds and Shift takes the run between;
 * a press on empty space clears. The arrows move, fold and open, letters jump, Enter edits, F2 ([LocalRenameKey]) or a slow second press renames, Space previews.
 * [onPress] hears a press without Ctrl or Shift besides, as in a tree of files, where one opens what it falls on.
 * Rows are dragged to another place ([onMove]), and dragging down the eyes changes many. What a row can do beyond that is its [menu].
 * A row let go over a view that [takesCarried] is that view's: it comes as the `List` of the keys dragged.
 *
 * A short list of parts inside a panel is a [NestedList], which shares nothing with this.
 */
@Composable
public fun <K : Any> Tree(
    items: List<TreeItem<K>>,
    chosen: Set<K>,
    onChoose: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (K, Boolean) -> Unit = { _, _ -> },
    onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null,
    onPress: ((K) -> Unit)? = null,
    onPreview: ((K) -> Unit)? = null,
    onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null,
    /**
     * Why what is dragged cannot go there, or null where it can; empty where there is nothing to say. A row never goes into itself. One that
     * so refuses both sides of it takes things in all over, and one that so refuses to take them in has no middle.
     */
    refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null },
    intoRows: Boolean = true,
    /** The thing under the pointer in the view, whose row lights; [onLight] tells of the row under it here. */
    lit: K? = null,
    onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() },
    /** Files keep their ending when renamed. */
    files: Boolean = false,
    /** Given, the tree scrolls itself, for a long one. */
    lazy: LazyListState? = null,
    /**
     * Given, the program says whose name is being typed ([naming]), as from a menu or for a thing it is making, and its
     * own keys begin it, not F2. It is told of the row to name next, or null where there is none.
     */
    onNaming: ((K?) -> Unit)? = null,
    naming: K? = null,
    /** Hears a middle press on a row, which chooses nothing, as where it opens the thing in a tab of its own. */
    onMiddle: ((K) -> Unit)? = null,
    /** Whether letters typed go to the name that starts so. Without, they are left to a program whose tools they pick. */
    letters: Boolean = true,
    /** An empty name typed is one too, as for a thing that is then called by its kind again. */
    takesEmpty: Boolean = false,
    /** Whether rows stand in an order that dragging changes. Without, a thing is only ever dragged into another, and the whole row takes it. */
    ordered: Boolean = true,
    /** What it does with things dragged to it from elsewhere in the window, as from a grid of elements. */
    takes: Takes<K>? = null,
    /** Between two rows. None in moonshine's and dittoCODE's trees, whose rows stand 32 apart. */
    gap: Dp = 1.dp,
    /**
     * Hears of what is dragged here, as it goes on: the keys, and where they would go let go now; null where they would stay as
     * they are, as over a place that [refuses] them or beside the list. Null once more as it ends, after [onMove].
     */
    onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
) {
    val rows = remember(items) { TreeRows(items.map { it.key }, items.any { it.open != null }, object : TreeRows.From<K> { override fun at(index: Int) = items[index] }) }
    TreeOf(
        rows, chosen, onChoose, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, lazy, onNaming, naming, onMiddle, letters,
        takesEmpty, ordered, takes, gap, onOver,
    )
}

/** A long [Tree], which scrolls itself and asks for a row only as that is drawn ([TreeRows]). All else is as in the other. */
@Composable
public fun <K : Any> Tree(
    rows: TreeRows<K>,
    chosen: Set<K>,
    onChoose: (Set<K>) -> Unit,
    lazy: LazyListState,
    modifier: Modifier = Modifier,
    onOpen: (K, Boolean) -> Unit = { _, _ -> },
    onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null,
    onPress: ((K) -> Unit)? = null,
    onPreview: ((K) -> Unit)? = null,
    onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null,
    refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null },
    intoRows: Boolean = true,
    lit: K? = null,
    onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() },
    files: Boolean = false,
    onNaming: ((K?) -> Unit)? = null,
    naming: K? = null,
    onMiddle: ((K) -> Unit)? = null,
    letters: Boolean = true,
    takesEmpty: Boolean = false,
    ordered: Boolean = true,
    takes: Takes<K>? = null,
    gap: Dp = 1.dp,
    onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
): Unit = TreeOf(
    rows, chosen, onChoose, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, lazy, onNaming, naming, onMiddle, letters,
    takesEmpty, ordered, takes, gap, onOver,
)

@Composable
private fun <K : Any> TreeOf(
    rows: TreeRows<K>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier, onOpen: (K, Boolean) -> Unit, onEnter: (K) -> Unit, onRename: ((K, String) -> Unit)?, onPress: ((K) -> Unit)?,
    onPreview: ((K) -> Unit)?, onHide: (Set<K>, Boolean) -> Unit, onMove: ((List<K>, Drop<K>) -> Unit)?, refuses: (List<K>, Drop<K>) -> String?, intoRows: Boolean, lit: K?, onLight: (K?) -> Unit,
    menu: (K) -> List<MenuEntry>, files: Boolean, lazy: LazyListState?, onNaming: ((K?) -> Unit)?, naming: K?, onMiddle: ((K) -> Unit)?, letters: Boolean, takesEmpty: Boolean, ordered: Boolean,
    takes: Takes<K>?, gap: Dp, onOver: (List<K>, Drop<K>?) -> Unit,
) {
    val picked by rememberUpdatedState(chosen)
    // What was chosen here last: anything else was chosen elsewhere, and the keys go on from that.
    val own = remember { arrayOf(chosen) }
    val choose by rememberUpdatedState(onChoose)
    val hide by rememberUpdatedState(onHide)
    val keys = remember { FocusRequester() }
    var from by remember { mutableStateOf<K?>(null) }
    var cursor by remember { mutableStateOf<K?>(null) }
    var begun by remember { mutableStateOf<K?>(null) }
    val renamed = if (onNaming != null) naming else begun
    fun name(key: K?) = if (onNaming != null) onNaming(key) else begun = key
    val order = rows.keys
    // Made only as something is chosen or done: drawing a long list's rows needs none.
    val places by remember(order) { lazy(LazyThreadSafetyMode.NONE) { HashMap<K, Int>(order.size * 2).also { map -> order.forEachIndexed { at, key -> map[key] = at } } } }
    // Whether the pointer chose last: what it is on moves no further than it must, or a second press falls beside it.
    var pointed by remember { mutableStateOf(false) }
    // Eyes the pointer goes down over with its button held all become as the first did.
    var sweeping by remember { mutableStateOf<Boolean?>(null) }
    val jump = remember { Jump() }
    // A name begun by a slow second press, while a third could still make a double one of it.
    val slowly = remember { arrayOfNulls<Job>(1) }
    val scope = rememberCoroutineScope()
    val twice = LocalViewConfiguration.current.doubleTapTimeoutMillis
    // A tree that scrolls itself brings its rows into view itself.
    val seen = remember { SeenRow<K>() }
    seen.on = { if (lazy != null) null else cursor?.takeIf { it in places } ?: chosen.firstOrNull { it in places } ?: order.firstOrNull() }

    fun place(key: K?) = if (key == null) -1 else places[key] ?: -1
    fun item(key: K?) = place(key).takeIf { it >= 0 }?.let(rows.from::at)
    fun run(to: K): Set<K> {
        val a = place(from ?: to).coerceAtLeast(0)
        val b = place(to)
        return order.subList(minOf(a, b), maxOf(a, b) + 1).toSet()
    }
    fun press(key: K, adds: Boolean, runs: Boolean) {
        cursor = key
        own[0] = if (runs) run(key) + if (adds) picked else emptySet() else if (adds) (if (key in picked) picked - key else picked + key) else setOf(key)
        choose(own[0])
        if (!runs) from = key
    }
    fun step(to: Int, extends: Boolean) {
        val key = order.getOrNull(to.coerceIn(0, order.lastIndex.coerceAtLeast(0))) ?: return
        pointed = false
        press(key, adds = false, runs = extends)
        if (lazy == null) scope.launch { seen.show(key) }
    }
    fun parent(at: Int): Int {
        if (at < 0) return -1
        val level = rows.from.level(at)
        return if (level <= 0) -1 else (at - 1 downTo 0).firstOrNull { rows.from.level(it) < level } ?: -1
    }
    LaunchedEffect(chosen) {
        if (chosen.isEmpty() || chosen == own[0]) return@LaunchedEffect
        if (cursor !in chosen) cursor = chosen.lastOrNull { it in places }
        if (from !in chosen) from = cursor
    }
    val renameKey = LocalRenameKey.current
    fun hears(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || renamed != null || order.isEmpty()) return false
        slowly[0]?.cancel()
        val key = cursor?.takeIf { it in places } ?: chosen.firstOrNull { it in places }
        val at = place(key)
        val item = item(key)
        when {
            item != null && onRename != null && onNaming == null && renameKey.pressed(event) -> name(item.key)
            event.key == Key.DirectionDown -> step(at + 1, event.isShiftPressed)
            event.key == Key.DirectionUp -> step(if (at < 0) 0 else at - 1, event.isShiftPressed)
            event.key == Key.MoveHome -> step(0, event.isShiftPressed)
            event.key == Key.MoveEnd -> step(order.lastIndex, event.isShiftPressed)
            event.key == Key.A && (event.isCtrlPressed || event.isMetaPressed) -> choose(order.toSet())
            item == null -> return false
            event.key == Key.DirectionLeft -> if (item.open == true) onOpen(item.key, false) else parent(at).let { if (it >= 0) step(it, false) }
            event.key == Key.DirectionRight -> if (item.open == false) onOpen(item.key, true) else if (item.open == true) step(at + 1, false)
            event.key == Key.Enter || event.key == Key.NumPadEnter -> onEnter(item.key)
            event.key == Key.Spacebar && onPreview != null && jump.idle() -> onPreview(item.key)
            !letters || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed -> return false
            else -> {
                val letter = event.utf16CodePoint.takeIf { it >= 32 && it != 127 && it < 0xE000 }?.toChar() ?: return false
                val found = jump.to(letter, order.size, rows.from::name, at) ?: return true
                step(found, false)
            }
        }
        return true
    }
    if (lazy != null) {
        val density = LocalDensity.current
        // What is chosen elsewhere scrolls into view here, and so does the row whose name is asked for.
        LaunchedEffect(chosen) { lazy.reveal(place(chosen.lastOrNull()), density, clear = !pointed) }
        LaunchedEffect(renamed, place(renamed)) { lazy.reveal(place(renamed), density) }
    }
    // The same for as long as the tree stands, so that a row is drawn again only where it itself changes.
    val acts = remember { TreeActs<K>() }
    acts.onName = { key, name -> onRename?.invoke(key, name) }
    acts.onRenamed = { item, end ->
        val then = if (end == NameEnd.Next && item.asks.isEmpty()) order.getOrNull(place(item.key) + 1)?.also { press(it, adds = false, runs = false) } else null
        name(then)
        if (then == null && end != NameEnd.Away) keys.requestFocus()
    }
    acts.onOpen = { key, open -> onOpen(key, open) }
    acts.onHide = { item ->
        val hidden = item.hidden != true
        sweeping = hidden
        hide(if (item.key in chosen) chosen else setOf(item.key), hidden)
    }
    acts.onEye = { item -> sweeping?.let { to -> if (item.hidden != to) hide(setOf(item.key), to) } }
    acts.onLight = onLight
    acts.onPress = { key, adds, runs, again ->
        // The second of two may have begun a name, which has the keyboard now.
        if (!again) keys.requestFocus()
        pointed = true
        // Where a press does no more than choose, one on what alone is chosen already begins its name.
        val slow = !again && !adds && !runs && onRename != null && onPress == null && renamed == null && picked == setOf(key)
        press(key, adds, runs)
        if (slow) slowly[0] = scope.launch {
            delay(twice)
            if (picked == setOf(key)) name(key)
        }
        if (!adds && !runs) onPress?.invoke(key)
    }
    acts.onDragged = { keys.requestFocus() }
    acts.onTwice = onEnter
    acts.onLock = { key, to -> item(key)?.onLock?.invoke(to) }
    acts.onRemove = { key -> item(key)?.onRemove?.invoke() }
    acts.onEdit = { key -> item(key)?.onEdit?.invoke() }
    acts.onSign = { key, at -> item(key)?.signs?.getOrNull(at)?.onPress?.invoke() }
    acts.onMiddle = onMiddle
    fun offered(): List<MenuEntry> {
        val key = acts.under ?: return emptyList()
        // The menu speaks of what is chosen, so a right press outside it chooses first.
        if (key !in chosen) press(key, adds = false, runs = false)
        return menu(key)
    }
    // A press in the room under the last row chooses nothing, so the tree has all of a panel dragged higher than its rows.
    val room = if (lazy != null && LocalPanelSized.current) modifier.fillMaxHeight() else modifier
    // The rows as they are drawn, each the same for as long as it looks the same.
    val faces = remember { HashMap<K, TreeItem<K>>() }
    Box(
        room.getsKeysBack().focusRequester(keys).onKeyEvent { hears(it) }.staysWherePressed(seen).focusable().pointerInput(Unit) {
            detectTapGestures {
                keys.requestFocus()
                choose(emptySet())
            }
        }.pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Release) sweeping = null } }
            // Before the row that is pressed says so.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) {
                acts.under = null
                slowly[0]?.cancel()
            } } },
    ) {
        val step = Ditto.sizes.indent
        val arrows = if (rows.unfolds) ARROW else 0.dp
        // One for all rows: one for each would be made for every row that scrolls or is found.
        ContextMenu({ offered() }, Modifier, { acts.under != null }, { keys.requestFocus() }) {
            OrderedRows(
                order, onMove, Modifier.fillMaxWidth(), chosen, gap, indent = { key -> step * (place(key).takeIf { it >= 0 }?.let(rows.from::level) ?: 0) + arrows }, intoRows = intoRows,
                refuses = { moved, drop ->
                    val inside = moved.any { key -> key == drop.at || generateSequence(parent(place(drop.at))) { parent(it) }.takeWhile { it >= 0 }.any { order[it] == key } }
                    if (inside) "" else refuses(moved, drop)
                },
                onRest = { if (item(it)?.open == false) onOpen(it, true) }, lazy = lazy, between = ordered, takes = takes, onOver = onOver, placed = seen.placed,
            ) { at, key ->
                val given = if (at in order.indices) rows.from.at(at) else return@OrderedRows
                val item = faces[key]?.takeIf { it.looksLike(given) } ?: given.also {
                    // Those of rows long gone are not kept for ever.
                    if (faces.size > MOST_FACES) faces.clear()
                    faces[key] = it
                }
                TreeRow(item, key in chosen, order.getOrNull(at - 1) in chosen, order.getOrNull(at + 1) in chosen, key == lit, files, renaming = key == renamed, carried = onMove != null, middle = onMiddle != null, takesEmpty, arrows, acts)
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> Tree(
    items: List<TreeItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null, onPress: ((K) -> Unit)? = null, onPreview: ((K) -> Unit)? = null, onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, intoRows: Boolean = true, lit: K? = null, onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() }, files: Boolean = false, lazy: LazyListState? = null, onNaming: ((K?) -> Unit)? = null, naming: K? = null,
    onMiddle: ((K) -> Unit)? = null, letters: Boolean = true, takesEmpty: Boolean = false, ordered: Boolean = true, takes: Takes<K>? = null, gap: Dp = 1.dp,
): Unit = Tree(
    items, chosen, onChoose, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, lazy, onNaming, naming, onMiddle, letters,
    takesEmpty, ordered, takes, gap, { _, _ -> },
)

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> Tree(
    rows: TreeRows<K>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, lazy: LazyListState, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null, onPress: ((K) -> Unit)? = null, onPreview: ((K) -> Unit)? = null, onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, intoRows: Boolean = true, lit: K? = null, onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() }, files: Boolean = false, onNaming: ((K?) -> Unit)? = null, naming: K? = null,
    onMiddle: ((K) -> Unit)? = null, letters: Boolean = true, takesEmpty: Boolean = false, ordered: Boolean = true, takes: Takes<K>? = null, gap: Dp = 1.dp,
): Unit = Tree(
    rows, chosen, onChoose, lazy, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, onNaming, naming, onMiddle, letters,
    takesEmpty, ordered, takes, gap, { _, _ -> },
)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> Tree(
    items: List<TreeItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null, onPress: ((K) -> Unit)? = null, onPreview: ((K) -> Unit)? = null, onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, intoRows: Boolean = true, lit: K? = null, onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() }, files: Boolean = false, lazy: LazyListState? = null, onNaming: ((K?) -> Unit)? = null, naming: K? = null,
): Unit = Tree(items, chosen, onChoose, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, lazy, onNaming, naming, null)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> Tree(
    items: List<TreeItem<K>>, chosen: Set<K>, onChoose: (Set<K>) -> Unit, modifier: Modifier = Modifier, onOpen: (K, Boolean) -> Unit = { _, _ -> }, onEnter: (K) -> Unit = {},
    onRename: ((K, String) -> Unit)? = null, onPress: ((K) -> Unit)? = null, onPreview: ((K) -> Unit)? = null, onHide: (Set<K>, hidden: Boolean) -> Unit = { _, _ -> },
    onMove: ((List<K>, Drop<K>) -> Unit)? = null, refuses: (List<K>, Drop<K>) -> String? = { _, _ -> null }, intoRows: Boolean = true, lit: K? = null, onLight: (K?) -> Unit = {},
    menu: (K) -> List<MenuEntry> = { emptyList() }, files: Boolean = false, lazy: LazyListState? = null, onNaming: ((K?) -> Unit)? = null, naming: K? = null,
    onMiddle: ((K) -> Unit)? = null, letters: Boolean = true, takesEmpty: Boolean = false, ordered: Boolean = true, takes: Takes<K>? = null,
): Unit = Tree(
    items, chosen, onChoose, modifier, onOpen, onEnter, onRename, onPress, onPreview, onHide, onMove, refuses, intoRows, lit, onLight, menu, files, lazy, onNaming, naming, onMiddle, letters,
    takesEmpty, ordered, takes, 1.dp,
)

/** Letters typed soon after one another, which go to the next name that starts so. */
internal class Jump {
    private var typed = ""
    private var last = TimeSource.Monotonic.markNow()

    fun idle() = typed.isEmpty() || last.elapsedNow().inWholeMilliseconds > 900

    fun to(letter: Char, names: List<String>, from: Int): Int? = to(letter, names.size, names::get, from)

    fun to(letter: Char, count: Int, name: (Int) -> String, from: Int): Int? {
        if (idle()) typed = ""
        // The same letter again goes on to the next.
        if (typed != letter.toString()) typed += letter
        last = TimeSource.Monotonic.markNow()
        val start = if (typed.length == 1) from + 1 else from.coerceAtLeast(0)
        return (0 until count).asSequence().map { (it + start) % count }.firstOrNull { name(it).startsWith(typed, ignoreCase = true) }
    }
}

private const val MOST_FACES = 2000

private val SIGN = 12.dp

/** The room of a row's arrow, with the gap after it: every row has it as soon as one of the tree unfolds, so that the icons stay in one line. */
private val ARROW = 20.dp

/** How wide the bar is at the start of a row that has one. */
private val BAR = 3.dp

/** How much a row is lit that something chosen lies in, of what a chosen one is. */
private const val HOLDS = 0.4f

/** How much is seen of the lock of a row that is not locked: enough to find it, and less than of one that is. */
private const val UNLOCKED = 0.45f

/** What the rows of a [Tree] do, as the tree last had it: read only as something is done, never as a row is drawn. */
@Stable
private class TreeActs<K> {
    lateinit var onName: (K, String) -> Unit
    lateinit var onRenamed: (TreeItem<K>, NameEnd) -> Unit
    lateinit var onOpen: (K, Boolean) -> Unit
    lateinit var onHide: (TreeItem<K>) -> Unit
    lateinit var onEye: (TreeItem<K>) -> Unit
    lateinit var onLight: (K?) -> Unit
    lateinit var onPress: (K, adds: Boolean, runs: Boolean, again: Boolean) -> Unit
    lateinit var onDragged: () -> Unit
    lateinit var onTwice: (K) -> Unit
    var onMiddle: ((K) -> Unit)? = null
    lateinit var onLock: (K, Boolean) -> Unit
    lateinit var onRemove: (K) -> Unit
    lateinit var onEdit: (K) -> Unit
    lateinit var onSign: (K, at: Int) -> Unit

    /** The row that was pressed last, whose menu a right press opens; null where that was beside them all. */
    var under: K? = null
}

@Composable
private fun <K> TreeRow(item: TreeItem<K>, chosen: Boolean, above: Boolean, below: Boolean, lit: Boolean, files: Boolean, renaming: Boolean, carried: Boolean, middle: Boolean, takesEmpty: Boolean, arrows: Dp, acts: TreeActs<K>) {
    val colors = Ditto.colors
    var hovered by remember { mutableStateOf(false) }
    val round = Ditto.sizes.fieldRadius
    // Chosen rows one under another are one block.
    val shape = if (!chosen) RoundedCornerShape(round) else RoundedCornerShape(if (above) 2.dp else round, if (above) 2.dp else round, if (below) 2.dp else round, if (below) 2.dp else round)
    val dim = item.hidden == true || item.suppressed || item.inactive
    val ink = if (chosen) colors.onSecondaryContainer else if (dim) colors.onSurfaceVariant else colors.onSurface
    val style = if (item.suppressed) Ditto.type.body.copy(fontStyle = FontStyle.Italic) else Ditto.type.body
    val key by rememberUpdatedState(item.key)
    // Whether the press on it now is the second of two.
    val again = remember { booleanArrayOf(false) }
    Column(
        // One thing for a screen reader, which reads all that the row says; its small buttons are each their own.
        item.modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            role = Role.Button
            selected = chosen
            onClick { true.also { acts.onPress(key, false, false, false) } }
        }.then(if (item.holds && !chosen) Modifier.background(colors.secondaryContainer.copy(alpha = HOLDS), shape) else Modifier).then(if (item.bar == Color.Unspecified) Modifier else Modifier.drawBehind {
            val row = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
            clipPath(row) { drawRect(item.bar, size = Size(BAR.toPx(), size.height)) }
        }).then(if (chosen || hovered || lit) Modifier.background(if (chosen) colors.secondaryContainer else colors.stateHover, shape) else Modifier).middlePressed(if (middle) ({ acts.onMiddle?.invoke(key) }) else null).pointerInput(carried) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val mouse = down.type == PointerType.Mouse
                if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val held = currentEvent.keyboardModifiers
                // Chosen as it is let go, so that dragging one of many takes them all, or a finger scrolls; at once
                // where a press can become neither.
                var up = down
                while (up.pressed && (carried || !mouse)) {
                    up = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    if (up.isConsumed) return@awaitEachGesture
                    // The list, or what scrolls, hears a movement after the row, and makes it its own only then.
                    if (up.pressed && awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) {
                        // Dragged, it is Escape that puts it back, so the tree has to hear the keys.
                        if (mouse) acts.onDragged()
                        return@awaitEachGesture
                    }
                }
                up.consume()
                acts.onPress(key, held.isCtrlPressed || held.isMetaPressed, held.isShiftPressed, again[0])
            }
        }.pointerInput(Unit) {
            // Whether the pointer is on it, and two presses soon after one another; the first has chosen already.
            var last = 0L
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Enter || event.type == PointerEventType.Exit) {
                        hovered = event.type == PointerEventType.Enter
                        acts.onLight(if (hovered) key else null)
                    }
                    if (event.type == PointerEventType.Press) acts.under = key
                    val press = event.changes.first()
                    if (event.type != PointerEventType.Press || press.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) continue
                    val time = press.uptimeMillis
                    again[0] = last != 0L && time - last < viewConfiguration.doubleTapTimeoutMillis
                    // One that an arrow, a mark or a button in the row takes is no press on the row.
                    if (awaitPointerEvent(PointerEventPass.Main).changes.any { it.id == press.id && it.isConsumed }) last = 0L
                    else if (again[0]) {
                        last = 0L
                        acts.onTwice(key)
                    } else last = time
                }
            }
        },
    ) {
        Row(Modifier.fillMaxWidth().height(Ditto.sizes.row).padding(start = 6.dp + Ditto.sizes.indent * item.level, end = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (item.open != null) Box(Modifier.size(14.dp).pressable(CircleShape) { acts.onOpen(item.key, !item.open) }, Alignment.Center) {
                Icon(if (item.open) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowRight, if (item.open) Ditto.words.fold(item.name) else Ditto.words.unfold(item.name), size = 14.dp)
            } else if (arrows > 0.dp) Spacer(Modifier.size(14.dp))
            val size = if (Ditto.touch) 24.dp else 18.dp
            if (item.icon == null && item.color != Color.Unspecified) Spacer(Modifier.size(size).alpha(if (dim) 0.5f else 1f).background(item.color, SWATCH).insideLine(1.dp, SWATCH_EDGE, SWATCH))
            if (item.icon != null) Icon(item.icon, null, if (dim) Modifier.alpha(0.5f) else Modifier, size, if (item.color != Color.Unspecified) item.color else if (chosen) ink else colors.onSurfaceVariant)
            Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                if (renaming) InlineEditor(item.name, { acts.onName(item.key, it) }, { acts.onRenamed(item, it) }, Modifier.weight(1f), file = files && item.open == null, placeholder = item.asks, takesEmpty = takesEmpty)
                else {
                    // The name takes what it needs before the detail gets any.
                    if (item.hits.isEmpty()) Text(item.name, style = style, color = ink) else Text(marked(item.name, item.hits, if (chosen) ink else colors.primary), style = style, color = ink)
                    item.marks.forEach { Icon(it, null, size = SIGN) }
                    item.signs.forEachIndexed { at, sign -> Sign(sign) { acts.onSign(item.key, at) } }
                    if (item.troubled) Dot(Tone.Failed)
                    if (item.detail.isNotEmpty()) Box(Modifier.weight(1f), Alignment.CenterEnd) { Text(item.detail, style = if (item.suppressed) Ditto.type.caption.copy(fontStyle = FontStyle.Italic) else Ditto.type.caption, color = if (chosen) ink else colors.onSurfaceVariant) }
                }
            }
            if (item.wrong.isNotEmpty()) Icon(DittoIcons.Error, null, size = Ditto.sizes.smallIcon, tint = colors.error)
            val live = hovered || chosen || Ditto.touch
            if (item.onEdit != null) RowButton(DittoIcons.Edit, Ditto.words.edit(item.name), live, Ditto.quietInk) { acts.onEdit(item.key) }
            item.trail?.invoke()
            if (item.locked != null) RowButton(
                DittoIcons.RowLock, if (item.locked) Ditto.words.unlock(item.name) else Ditto.words.lock(item.name), live,
                if (item.locked) colors.primary else Ditto.quietInk.let { it.copy(alpha = it.alpha * UNLOCKED) },
            ) { acts.onLock(item.key, !item.locked) }
            if (item.hidden != null) {
                val seen by rememberUpdatedState(item)
                Box(Modifier.size(if (Ditto.touch) 40.dp else 24.dp).pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Enter) acts.onEye(seen) } }, Alignment.Center) {
                    RowButton(
                        if (item.hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility, if (item.hidden) Ditto.words.show(item.name) else Ditto.words.hide(item.name), live, Ditto.quietInk,
                    ) { acts.onHide(seen) }
                }
            }
            // Its room is kept, so that the detail does not move as the pointer comes.
            if (item.onRemove != null) Box(Modifier.size(if (Ditto.touch) 40.dp else 20.dp)) {
                if (live && !renaming) IconButton(DittoIcons.Close, Ditto.words.remove(item.name), { acts.onRemove(item.key) }, size = IconSize.Small)
            }
        }
        val under = item.wrong.ifEmpty { item.note }
        if (under.isNotEmpty()) Text(
            under, Modifier.padding(start = 30.dp + arrows + Ditto.sizes.indent * item.level, end = 8.dp, bottom = 6.dp), if (item.suppressed) Ditto.type.caption.copy(fontStyle = FontStyle.Italic) else Ditto.type.caption,
            if (item.wrong.isNotEmpty()) colors.error else if (chosen) ink else colors.onSurfaceVariant, lines = 3,
        )
    }
}

/** It takes the room of a mark, and what can be pressed hears it a little round that too. */
@Composable
private fun Sign(sign: TreeMark, onPress: () -> Unit) = Tooltip(sign.tip) {
    Box(sign.modifier.size(SIGN), Alignment.Center) {
        if (sign.onPress == null) Icon(sign.icon, sign.tip, size = SIGN)
        else Box(Modifier.requiredSize(20.dp).pressable(CircleShape, onClick = onPress), Alignment.Center) { Icon(sign.icon, sign.tip, size = SIGN) }
    }
}

/** A small button of a row: while the pointer is elsewhere it only looks and works as one, as a whole button in every row of a long tree is felt. */
@Composable
private fun RowButton(icon: ImageVector, name: String, live: Boolean, tint: Color, onClick: () -> Unit) {
    // One pressed as the pointer comes stays as it is until it is let go, or the press would be lost with it.
    var held by remember { mutableStateOf(false) }
    if (live && !held) return IconButton(icon, name, onClick, size = IconSize.Small, tint = tint)
    val press by rememberUpdatedState(onClick)
    Box(
        Modifier.size(IconSize.Small.box()).semantics(mergeDescendants = true) {
            role = Role.Button
            onClick { true.also { press() } }
        }.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                held = true
                try {
                    waitForUpOrCancellation()?.let {
                        it.consume()
                        press()
                    }
                } finally {
                    held = false
                }
            }
        },
        Alignment.Center,
    ) { Icon(icon, name, size = IconSize.Small.icon(), tint = tint) }
}

private val SWATCH = RoundedCornerShape(4.dp)

/** Seen on every ground and on every colour, so that a white swatch does not vanish on a light panel, or a black one on a dark. */
private val SWATCH_EDGE = Color(0x66807E96)
