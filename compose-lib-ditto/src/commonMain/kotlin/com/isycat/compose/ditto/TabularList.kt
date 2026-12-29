package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Rows of a [TabularList] under a [name] of their own, which folds them away. */
public class TabularGroup<T>(public val name: String, public val rows: List<T>)

/** How a [TabularList] is sorted, and which of its groups are folded away, by name. */
@Stable
public class TabularState(sortedBy: String? = null, descending: Boolean = false, folded: Set<String> = emptySet()) {
    /** The column it is sorted by, or null in the rows' own order. */
    public var sortedBy: String? by mutableStateOf(sortedBy)
    public var descending: Boolean by mutableStateOf(descending)
    public var folded: Set<String> by mutableStateOf(folded)

    /** A press on a column's name: sorts by it, and turned round where it is sorted by it already. */
    public fun press(column: String) {
        descending = column == sortedBy && !descending
        sortedBy = column
    }

    internal fun <T> sorted(rows: List<T>, columns: List<TableColumn<T>>): List<T> {
        val on = columns.firstOrNull { it.key == sortedBy } ?: return rows
        // C2 before C12, as files are.
        val by = if (on.numeric) on.comparator else on.order ?: Comparator { a, b -> compareNames(on.text(a), on.text(b)) }
        return rows.sortedWith(if (descending) by.reversed() else by)
    }
}

/**
 * Things of one kind with several short facts each, a row for every one: the parts of a board, the files of a directory. A press
 * picks the whole row, Ctrl adds one, Shift takes all up to it, and a drag begun beside the rows takes those it touches. A
 * press on a column's name sorts by it, and again turns it round. Up and Down, Home and End move through it, with Shift taking
 * all on the way, and Enter or a second press is [onEnter].
 *
 * The first of the [columns] is the one the thing is known by. A row that isn't [pickable] is dimmed. Where a press is to pick a
 * cell it is a [Table], and where there are no columns an [ItemList]. It fills its room.
 */
@Composable
public fun <T, K : Any> TabularList(
    rows: List<T>,
    columns: List<TableColumn<T>>,
    key: (T) -> K,
    picked: Set<K>,
    onPick: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    state: TabularState = remember { TabularState() },
    onEnter: (T) -> Unit = {},
    pickable: (T) -> Boolean = { true },
    menu: (T) -> List<MenuEntry> = { emptyList() },
    list: LazyListState = rememberLazyListState(),
): Unit = Tabular(remember(rows) { listOf(TabularGroup("", rows)) }, false, columns, key, picked, onPick, modifier, state, onEnter, pickable, menu, list)

/** A [TabularList] in [groups], each a list of its own under its name and how many it holds, which a press there folds away. */
@Composable
public fun <T, K : Any> GroupedTabularList(
    groups: List<TabularGroup<T>>,
    columns: List<TableColumn<T>>,
    key: (T) -> K,
    picked: Set<K>,
    onPick: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    state: TabularState = remember { TabularState() },
    onEnter: (T) -> Unit = {},
    pickable: (T) -> Boolean = { true },
    menu: (T) -> List<MenuEntry> = { emptyList() },
    list: LazyListState = rememberLazyListState(),
): Unit = Tabular(groups, true, columns, key, picked, onPick, modifier, state, onEnter, pickable, menu, list)

/** What stands on one line of the list: a group's name, or one of its rows with whether it is the first or last of them. */
private class Line<T>(val group: TabularGroup<T>, val row: T?, val first: Boolean, val last: Boolean)

@Composable
private fun <T, K : Any> Tabular(
    groups: List<TabularGroup<T>>, named: Boolean, columns: List<TableColumn<T>>, key: (T) -> K, picked: Set<K>, onPick: (Set<K>) -> Unit, modifier: Modifier, state: TabularState, onEnter: (T) -> Unit,
    pickable: (T) -> Boolean, menu: (T) -> List<MenuEntry>, list: LazyListState,
) {
    val lines = remember(groups, named, columns, state.sortedBy, state.descending, state.folded) {
        groups.flatMap { group ->
            val rows = if (named && group.name in state.folded) emptyList() else state.sorted(group.rows, columns)
            (if (named) listOf(Line<T>(group, null, first = false, last = false)) else emptyList()) + rows.mapIndexed { at, row -> Line(group, row, at == 0, at == rows.lastIndex) }
        }
    }
    val shown = remember(lines, pickable) { lines.mapNotNull { it.row }.filter(pickable) }
    val keys = remember { FocusRequester() }
    var cursor by remember { mutableStateOf<K?>(null) }
    var from by remember { mutableStateOf<K?>(null) }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    fun at(of: K?) = shown.indexOfFirst { key(it) == of }
    fun go(to: Int, extends: Boolean) {
        val row = shown.getOrNull(to.coerceIn(0, shown.lastIndex.coerceAtLeast(0))) ?: return
        cursor = key(row)
        val start = at(from)
        if (extends && start >= 0) onPick(shown.subList(minOf(start, to), maxOf(start, to) + 1).map(key).toSet())
        else {
            from = cursor
            onPick(setOf(key(row)))
        }
    }
    fun hears(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || shown.isEmpty()) return false
        val now = at(cursor)
        when (event.key) {
            Key.DirectionDown -> go((now + 1).coerceAtMost(shown.lastIndex), event.isShiftPressed)
            Key.DirectionUp -> go((now - 1).coerceAtLeast(0), event.isShiftPressed)
            Key.MoveHome -> go(0, event.isShiftPressed)
            Key.MoveEnd -> go(shown.lastIndex, event.isShiftPressed)
            Key.A -> if (event.isCtrlPressed || event.isMetaPressed) onPick(shown.map(key).toSet()) else return false
            Key.Enter, Key.NumPadEnter -> onEnter(shown.getOrNull(now) ?: return false)
            else -> return false
        }
        return true
    }
    LaunchedEffect(cursor) {
        val line = lines.indexOfFirst { it.row != null && key(it.row) == cursor }
        if (line >= 0) list.keepSeen(line)
    }
    BoxWithConstraints(modifier) {
        // Given its height, it has room under its rows to begin a drag in.
        val fills = minHeight == maxHeight
        val laid = remember(columns) { TableState() }.laid(columns, maxWidth - ROW_SIDE * 2 + ROW_GAP)
        Column(Modifier.fillMaxWidth().focusRequester(keys).onKeyEvent(::hears).focusable()) {
            TabularHead {
                laid.forEach { (column, width) -> TabularName(column.name, state.sortedBy == column.key, state.descending, Modifier.width(width - ROW_GAP), column.numeric) { state.press(column.key) } }
            }
            Box(Modifier.weight(1f, fill = fills).hoverable(source)) {
                var before by remember { mutableStateOf(emptySet<K>()) }
                LazyColumn(
                    Modifier.fillMaxWidth().then(if (fills) Modifier.fillMaxHeight() else Modifier).middleScroll(list).picksByDrag(
                        list, isRow = { lines.getOrNull(it)?.let { line -> line.row != null || named } == true },
                        onStart = { adds ->
                            keys.requestFocus()
                            before = if (adds) picked else emptySet()
                            onPick(before)
                        },
                    ) { touched -> onPick(before + touched.mapNotNull { lines.getOrNull(it)?.row }.filter(pickable).map(key)) },
                    list,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(lines, { _, line -> if (line.row == null) "\u0000${line.group.name}" else key(line.row).toString() }) { _, line ->
                        val row = line.row
                        if (row == null) GroupName(line.group, line.group.name in state.folded) {
                            state.folded = if (line.group.name in state.folded) state.folded - line.group.name else state.folded + line.group.name
                        } else {
                            val own = key(row)
                            val can = pickable(row)
                            ContextMenu({
                                // Its menu shut again, the keys are the list's.
                                keys.requestFocus()
                                menu(row)
                            }) {
                                TabularRow(own in picked, own == cursor, line.first, line.last, can, { adds, runs ->
                                    keys.requestFocus()
                                    if (adds) {
                                        cursor = own
                                        from = own
                                        onPick(if (own in picked) picked - own else picked + own)
                                    } else go(at(own), runs)
                                }, { onEnter(row) }) { ink, quiet ->
                                    laid.forEachIndexed { nth, (column, width) ->
                                        val color = if (nth == 0) ink else quiet
                                        Row(Modifier.width(width - ROW_GAP), Arrangement.spacedBy(8.dp, if (column.numeric) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
                                            column.icon?.invoke(row)?.let { Icon(it, null, size = Ditto.sizes.smallIcon, tint = color) }
                                            Text(column.text(row), Modifier.weight(1f, fill = false), Ditto.type.body.copy(fontFeatureSettings = "tnum"), color)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Box(Modifier.matchParentSize(), Alignment.TopEnd) { Scrollbar(scrolled(list), pointed = hovered) }
            }
        }
    }
}

@Composable
private fun GroupName(group: TabularGroup<*>, folded: Boolean, onFold: () -> Unit) {
    val said = if (folded) Ditto.words.unfold(group.name) else Ditto.words.fold(group.name)
    Row(
        Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 32.dp).pressable(RoundedCornerShape(6.dp), onClick = onFold).semantics { stateDescription = said }.padding(horizontal = 6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        FoldArrow(!folded)
        Text(group.name, style = Ditto.type.heading, color = Ditto.colors.onSurface)
        Text(group.rows.size.toString(), style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
    }
}

/** Room at a row's sides, and between its columns. */
internal val ROW_SIDE = 12.dp
internal val ROW_GAP = 12.dp

/** Brings the line at [at] in sight where it isn't. */
internal suspend fun LazyListState.keepSeen(at: Int) {
    val seen = layoutInfo.visibleItemsInfo
    if (at < 0 || seen.isEmpty() || seen.any { it.index == at && it.offset >= 0 && it.offset + it.size <= layoutInfo.viewportEndOffset }) return
    scrollToItem(if (at <= seen.first().index) at else (at - seen.size + 2).coerceAtLeast(0))
}

/** The line of column names over a tabular list, on no ground. */
@Composable
internal fun TabularHead(modifier: Modifier = Modifier, names: @Composable RowScope.() -> Unit): Unit =
    Row(modifier.fillMaxWidth().height(if (Ditto.touch) 40.dp else Ditto.sizes.row).padding(horizontal = ROW_SIDE), Arrangement.spacedBy(ROW_GAP), Alignment.CenterVertically, names)

/** One column's name, with the arrow beside it where the list is [sorted] by it. */
@Composable
internal fun TabularName(name: String, sorted: Boolean, descending: Boolean, modifier: Modifier = Modifier, end: Boolean = false, onPress: () -> Unit) {
    Row(modifier.wordsPressable(RoundedCornerShape(4.dp), onClick = onPress), Arrangement.spacedBy(4.dp, if (end) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f, fill = false), Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurfaceVariant)
        if (sorted) Icon(DittoIcons.ArrowUpward, null, Modifier.rotate(if (descending) 180f else 0f), 12.dp, Ditto.colors.onSurfaceVariant)
    }
}

/**
 * One row's ground and presses: a piece of the list, round at the list's two ends, and on all four corners where it is
 * [picked]. The keys are on it with [cursor]. [content] is given the colours of its first column and of the others.
 */
@Composable
internal fun TabularRow(
    picked: Boolean, cursor: Boolean, first: Boolean, last: Boolean, pickable: Boolean, onPress: (adds: Boolean, runs: Boolean) -> Unit, onTwice: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable RowScope.(ink: Color, quiet: Color) -> Unit,
) {
    val colors = Ditto.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val press by rememberUpdatedState(onPress)
    val twice by rememberUpdatedState(onTwice)
    val shape: Shape = pieceShape(first, last, picked)
    Row(
        modifier.fillMaxWidth().height(Ditto.sizes.row).semantics { selected = picked }.then(if (pickable) Modifier.hoverable(source) else Modifier).clip(shape)
            .background(if (picked) colors.secondaryContainer else Ditto.raised).background(if (hovered && !picked) colors.stateHover else Color.Transparent)
            .then(if (cursor && !picked) Modifier.insideLine(1.dp, colors.outline, shape) else Modifier)
            .pointerInput(pickable) {
                if (!pickable) return@pointerInput
                var before: Long? = null
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!currentEvent.buttons.isPrimaryPressed && down.type == PointerType.Mouse) return@awaitEachGesture
                    val held = currentEvent.keyboardModifiers
                    val adds = held.isCtrlPressed || held.isMetaPressed
                    val again = !adds && !held.isShiftPressed && before?.let { down.uptimeMillis - it < viewConfiguration.doubleTapTimeoutMillis } == true
                    before = if (again) null else down.uptimeMillis
                    if (again) twice() else press(adds, held.isShiftPressed)
                }
            }.padding(horizontal = ROW_SIDE),
        Arrangement.spacedBy(ROW_GAP), Alignment.CenterVertically,
    ) {
        val quiet = if (picked) colors.onSecondaryContainer else colors.onSurfaceVariant
        content(if (picked) colors.onSecondaryContainer else if (pickable) colors.onSurface else colors.onSurfaceVariant, quiet)
    }
}

/**
 * A drag with the mouse, begun where the list has no row ([isRow]), draws a box and tells which lines it touches; a press there
 * alone is [onStart] only, which clears what was picked unless it adds.
 */
internal fun Modifier.picksByDrag(list: LazyListState, isRow: (Int) -> Boolean, onStart: (adds: Boolean) -> Unit, onTouch: (List<Int>) -> Unit): Modifier = composed {
    var box by remember { mutableStateOf<Rect?>(null) }
    val row by rememberUpdatedState(isRow)
    val start by rememberUpdatedState(onStart)
    val touch by rememberUpdatedState(onTouch)
    val line = Ditto.colors.primary
    pointerInput(list) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Mouse || !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            val at = down.position
            if (list.layoutInfo.visibleItemsInfo.any { at.y >= it.offset && at.y < it.offset + it.size && row(it.index) }) return@awaitEachGesture
            val held = currentEvent.keyboardModifiers
            start(held.isCtrlPressed || held.isMetaPressed || held.isShiftPressed)
            var last: List<Int>? = null
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val to = Offset(change.position.x.coerceIn(0f, size.width.toFloat()), change.position.y.coerceIn(0f, size.height.toFloat()))
                if (box == null && abs(to.x - at.x) + abs(to.y - at.y) < 3.dp.toPx()) continue
                change.consume()
                val now = Rect(minOf(at.x, to.x), minOf(at.y, to.y), maxOf(at.x, to.x), maxOf(at.y, to.y))
                box = now
                val touched = list.layoutInfo.visibleItemsInfo.filter { it.offset < now.bottom && it.offset + it.size > now.top }.map { it.index }
                if (touched != last) touch(touched)
                last = touched
            }
            box = null
        }
    }.drawWithContent {
        drawContent()
        box?.let {
            drawRect(line.copy(alpha = 0.12f), it.topLeft, it.size)
            drawRect(line, it.topLeft, it.size, style = Stroke(1.dp.toPx()))
        }
    }
}
