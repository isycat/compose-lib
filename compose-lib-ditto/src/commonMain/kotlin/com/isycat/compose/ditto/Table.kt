package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/** A column of a [Table] or a [TabularList]; in the latter nothing is edited. */
public class TableColumn<T>(
    public val key: String,
    public val name: String,
    public val text: (T) -> String,
    /** Its width at first; what is left over is shared out among those not set by hand. */
    public val width: Dp = 120.dp,
    /** Numbers stand at the right, in digits of one width. */
    public val numeric: Boolean = false,
    /** What sorts it, where that is not its text or its number. */
    public val order: Comparator<T>? = null,
    /** Keeps what was typed in a cell; without it the column cannot be edited. */
    public val onEdit: ((T, String) -> Unit)? = null,
    /** How little it is needed: the highest go first where there is no room, and 0 never does. */
    public val spare: Int = 0,
    public val icon: ((T) -> ImageVector?)? = null,
) {
    internal val comparator: Comparator<T> = order ?: if (numeric) compareBy { text(it).trim().replace(',', '.').toDoubleOrNull() ?: Double.NEGATIVE_INFINITY } else compareBy(String.CASE_INSENSITIVE_ORDER) { text(it) }
}

/** How a [Table] is sorted, and how its columns stand. A program keeps [saved]. */
@Stable
public class TableState(saved: String? = null) {
    /** The column it is sorted by, or null in the rows' own order. */
    public var sortedBy: String? by mutableStateOf(null)
    public var descending: Boolean by mutableStateOf(false)
    internal var order: List<String> by mutableStateOf(emptyList())
    internal var hidden: Set<String> by mutableStateOf(emptySet())
    internal var widths: Map<String, Dp> by mutableStateOf(emptyMap())

    init {
        saved?.lines()?.forEach { line ->
            val what = line.substringBefore('|')
            val parts = line.substringAfter('|', "").split('|').filter { it.isNotEmpty() }
            when (what) {
                "sort" -> if (parts.size == 2) {
                    sortedBy = parts[0]
                    descending = parts[1] == "true"
                }
                "order" -> order = parts
                "hidden" -> hidden = parts.toSet()
                "width" -> parts.getOrNull(1)?.toFloatOrNull()?.let { widths += parts[0] to it.dp.coerceAtLeast(LEAST) }
            }
        }
    }

    public val saved: String
        get() = (listOfNotNull(sortedBy?.let { "sort|$it|$descending" }, "order|${order.joinToString("|")}", "hidden|${hidden.joinToString("|")}") + widths.map { (key, width) -> "width|$key|${width.value}" }).joinToString("\n")

    /** A press on a heading: sorts by it, turned round the next time, and the rows' own order after that. */
    public fun press(column: String) {
        when {
            sortedBy != column -> {
                sortedBy = column
                descending = false
            }
            !descending -> descending = true
            else -> sortedBy = null
        }
    }

    internal fun <T> sorted(rows: List<T>, columns: List<TableColumn<T>>): List<T> {
        val by = columns.firstOrNull { it.key == sortedBy }?.comparator ?: return rows
        return rows.sortedWith(if (descending) by.reversed() else by)
    }

    /** The [columns] shown in a table [room] wide, in their order now, each with its width. */
    internal fun <T> laid(columns: List<TableColumn<T>>, room: Dp): List<Pair<TableColumn<T>, Dp>> {
        val placed = columns.sortedBy { column -> order.indexOf(column.key).let { if (it < 0) columns.indexOf(column) else it } }
        val shown = placed.filter { it.key !in hidden }.ifEmpty { placed.take(1) }.toMutableList()
        fun wide(column: TableColumn<T>) = widths[column.key] ?: column.width
        fun total() = shown.fold(0.dp) { sum, column -> sum + wide(column) }
        if (room < NARROW) while (total() > room) shown -= shown.filter { it.spare > 0 }.maxByOrNull { it.spare } ?: break
        val over = (room - total()).coerceAtLeast(0.dp)
        val free = shown.filter { it.key !in widths }.ifEmpty { listOf(shown.last()) }
        val shares = free.fold(0f) { sum, column -> sum + wide(column).value }
        return shown.map { it to wide(it) + if (it in free) over * (wide(it).value / shares) else 0.dp }
    }

    /** Puts [column] where [onto] stands. */
    internal fun move(column: String, onto: String, all: List<String>) {
        val now = all.sortedBy { key -> order.indexOf(key).let { if (it < 0) all.indexOf(key) else it } }
        val from = now.indexOf(column)
        val to = now.indexOf(onto)
        if (from < 0 || to < 0) return
        order = now.toMutableList().apply { add(to, removeAt(from)) }
    }

    internal companion object {
        val LEAST = 40.dp
        val NARROW = 480.dp
    }
}

/** Which cells of a [Table] are picked: blocks of rows and columns, without some taken out again. */
@Stable
internal class CellPicks<K : Any> {
    /** Every one of [rows] in [columns], or in all where that is null. */
    class Block<K>(val rows: Set<K>, val columns: Set<String>?)

    private var blocks by mutableStateOf(emptyList<Block<K>>())
    private var without by mutableStateOf(emptySet<Pair<K, String>>())

    fun pick(rows: Set<K>, columns: Set<String>?, adds: Boolean = false) {
        blocks = (if (adds) blocks else emptyList()) + Block(rows, columns)
        without = if (adds) without.filterTo(mutableSetOf()) { (row, column) -> row !in rows || columns != null && column !in columns } else emptySet()
    }

    fun take(row: K, column: String) {
        without = without + (row to column)
    }

    fun has(row: K, column: String) = blocks.any { row in it.rows && (it.columns == null || column in it.columns) } && (row to column) !in without

    /** Those of [columns] picked in [row]. */
    fun of(row: K, columns: List<String>): Set<String> = if (blocks.none { row in it.rows }) emptySet() else columns.filterTo(mutableSetOf()) { has(row, it) }

    /** The rows with anything picked in one of [columns]. */
    fun rows(columns: List<String>): Set<K> = blocks.flatMapTo(mutableSetOf()) { it.rows }.let { all -> if (without.isEmpty()) all else all.filterTo(mutableSetOf()) { row -> columns.any { has(row, it) } } }

    /** The program says which rows are chosen: where they aren't those picked in, they are picked whole. */
    fun given(rows: Set<K>, columns: List<String>) {
        if (rows == rows(columns)) return
        blocks = if (rows.isEmpty()) emptyList() else listOf(Block(rows, null))
        without = emptySet()
    }
}

/**
 * Rows and columns that are sorted, picked and edited, as a sheet of values. A press picks a cell, a drag and Shift all up to
 * another, and Ctrl one more; [chosen] are the rows anything is picked in, and those a program chooses itself are picked whole. A
 * press on a heading sorts by it, again turns it round, a third time gives the [rows]' own order; a heading is dragged to
 * move its column, its edge to size it, pressed twice there to fit it; and a right press picks the columns. Enter or
 * typing edits a cell that can be, Tab goes on and Enter down. Copying and pasting speak to spreadsheets. With [numbers] each
 * row has its number in the rows' own order before it, which picks the row whole. It fills its room, and its head stays in
 * view. Where a press is to pick a whole row it is a [TabularList].
 */
@Composable
public fun <T, K : Any> Table(
    rows: List<T>,
    columns: List<TableColumn<T>>,
    key: (T) -> K,
    modifier: Modifier = Modifier,
    state: TableState = remember { TableState() },
    chosen: Set<K> = emptySet(),
    onChoose: (Set<K>) -> Unit = {},
    /** Enter, or a second press, on a row whose cell cannot be edited: opens it. */
    onEnter: (T) -> Unit = {},
    menu: (T) -> List<MenuEntry> = { emptyList() },
    list: LazyListState = rememberLazyListState(),
    numbers: Boolean = false,
) {
    val sorted = remember(rows, columns, state.sortedBy, state.descending) { state.sorted(rows, columns) }
    val keys = remember { FocusRequester() }
    // Whether the keyboard is on the table itself, not on a field in it.
    val own = remember { booleanArrayOf(false) }
    var row by remember { mutableStateOf<K?>(null) }
    var column by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var from by remember { mutableStateOf<Pair<K, String>?>(null) }
    val picks = remember { CellPicks<K>() }
    remember(chosen) { picks.given(chosen, columns.map { it.key }) }
    val numbered = remember(rows, numbers) { if (numbers) rows.withIndex().associate { key(it.value) to it.index + 1 } else emptyMap() }
    val before = if (numbers) maxOf(56.dp, 26.dp + 7.dp * rows.size.toString().length) else 0.dp
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val foot = rememberListFoot(rows.size)
    BoxWithConstraints(modifier.then(foot.measured)) {
        val laid = state.laid(columns, maxWidth - 12.dp - before)
        val across = laid.map { it.first.key }
        val whole = before + laid.fold(0.dp) { sum, (_, width) -> sum + width }
        fun rowAt() = sorted.indexOfFirst { key(it) == row }
        fun columnAt() = laid.indexOfFirst { it.first.key == column }.coerceAtLeast(0)
        /** Puts the caret in the row at [to] and in column [on]; it alone is picked then, or all from where the last pick began. */
        fun go(to: Int, extends: Boolean = false, on: String = column ?: across.first()) {
            val at = sorted.getOrNull(to.coerceIn(0, sorted.lastIndex.coerceAtLeast(0))) ?: return
            row = key(at)
            column = on
            val start = from?.takeIf { extends }
            val a = start?.let { sorted.indexOfFirst { item -> key(item) == it.first } } ?: -1
            if (start == null || a < 0) {
                from = key(at) to on
                picks.pick(setOf(key(at)), setOf(on))
            } else {
                val b = sorted.indexOf(at)
                val ends = listOf(across.indexOf(start.second).coerceAtLeast(0), across.indexOf(on))
                picks.pick(sorted.subList(minOf(a, b), maxOf(a, b) + 1).map(key).toSet(), across.subList(ends.min(), ends.max() + 1).toSet())
            }
            onChoose(picks.rows(across))
        }
        fun add(own: K, on: String) {
            row = own
            column = on
            from = own to on
            if (picks.has(own, on)) picks.take(own, on) else picks.pick(setOf(own), setOf(on), adds = true)
            onChoose(picks.rows(across))
        }
        fun whole(rows: Set<K>, adds: Boolean = false) {
            picks.pick(rows, null, adds)
            onChoose(picks.rows(across))
        }
        fun edit(typed: String = "") {
            if (laid[columnAt()].first.onEdit != null) editing = typed
        }
        fun ended(end: NameEnd, down: Boolean) {
            editing = null
            if (end == NameEnd.Away) return
            keys.requestFocus()
            if (end == NameEnd.Next) {
                val after = laid.drop(columnAt() + 1).firstOrNull { it.first.onEdit != null }
                if (after != null) {
                    go(rowAt(), on = after.first.key)
                    editing = ""
                } else if (rowAt() < sorted.lastIndex) {
                    go(rowAt() + 1, on = laid.first { it.first.onEdit != null }.first.key)
                    editing = ""
                }
            } else if (down) go(rowAt() + 1)
        }
        fun copy() {
            val taken = sorted.map { it to picks.of(key(it), across) }.filter { it.second.isNotEmpty() }
            val wide = across.filter { on -> taken.any { on in it.second } }
            if (taken.isNotEmpty()) clipboard.setText(AnnotatedString(taken.joinToString("\n") { (item, cells) ->
                laid.filter { it.first.key in wide }.joinToString("\t") { if (it.first.key in cells) it.first.text(item).replace('\t', ' ').replace('\n', ' ') else "" }
            }))
        }
        fun paste() {
            val text = clipboard.getText()?.text?.trimEnd('\n', '\r') ?: return
            val top = rowAt().takeIf { it >= 0 } ?: return
            text.lines().forEachIndexed { down, line ->
                val item = sorted.getOrNull(top + down) ?: return
                line.trimEnd('\r').split('\t').forEachIndexed { across, cell -> laid.getOrNull(columnAt() + across)?.first?.onEdit?.invoke(item, cell) }
            }
        }
        fun hears(event: KeyEvent): Boolean {
            if (event.type != KeyEventType.KeyDown) return false
            val held = event.isCtrlPressed || event.isMetaPressed
            val letter = event.utf16CodePoint.takeIf { !held && !event.isAltPressed && it > 32 && it != 127 && it < 0xE000 }?.toChar()
            editing?.let {
                // Letters typed before the cell's field has the keyboard wait for it.
                if (!own[0] || letter == null) return false
                editing = it + letter
                UsedLetter.used(letter)
                return true
            }
            when {
                held && event.key == Key.C -> copy()
                held && event.key == Key.V -> paste()
                held && event.key == Key.A -> whole(sorted.map(key).toSet())
                event.key == Key.DirectionDown -> go(rowAt() + 1, event.isShiftPressed)
                event.key == Key.DirectionUp -> go((rowAt() - 1).coerceAtLeast(0), event.isShiftPressed)
                event.key == Key.DirectionLeft -> go(rowAt(), event.isShiftPressed, across[(columnAt() - 1).coerceAtLeast(0)])
                event.key == Key.DirectionRight -> go(rowAt(), event.isShiftPressed, across[(columnAt() + 1).coerceAtMost(laid.lastIndex)])
                event.key == Key.MoveHome -> go(0, event.isShiftPressed)
                event.key == Key.MoveEnd -> go(sorted.lastIndex, event.isShiftPressed)
                rowAt() < 0 || held || event.isAltPressed -> return false
                event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.F2 -> if (laid[columnAt()].first.onEdit != null) edit() else onEnter(sorted[rowAt()])
                else -> {
                    if (letter == null) return false
                    edit(letter.toString())
                    if (editing != null) UsedLetter.used(letter)
                }
            }
            return true
        }
        LaunchedEffect(row) { list.keepSeen(rowAt()) }
        // The rows go on under the lane of the bar, so that the ground of a chosen one reaches the edge.
        Box(Modifier.hoverable(source)) {
            Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).getsKeysBack().focusRequester(keys).onFocusChanged { own[0] = it.isFocused }.onKeyEvent { hears(it) }.staysWherePressed().focusable()) {
                Heads(state, columns, laid, sorted, before, whole + 12.dp)
                val now by rememberUpdatedState(sorted)
                val pressed by rememberUpdatedState { own: K, at: String?, adds: Boolean, runs: Boolean, again: Boolean ->
                    when {
                        at == null -> {
                            row = own
                            from = own to across.first()
                            whole(setOf(own), adds)
                        }
                        again -> now.getOrNull(rowAt())?.let { if (laid[columnAt()].first.onEdit != null) edit() else onEnter(it) }
                        adds -> add(own, at)
                        else -> go(now.indexOfFirst { key(it) == own }, runs, at)
                    }
                }
                val widths by rememberUpdatedState(laid)
                val typedIn by rememberUpdatedState { own: K, at: String? -> editing != null && own == row && at == column }
                LazyColumn(
                    Modifier.width(whole + 12.dp).weight(1f, fill = false).pointerInput(before) {
                        /** The column under [x], or null over the rows' numbers. */
                        fun columnAt(x: Float): String? {
                            var left = x - before.toPx()
                            if (left < 0) return null
                            return (widths.firstOrNull { (_, wide) ->
                                left -= wide.toPx()
                                left < 0
                            } ?: widths.last()).first.key
                        }
                        var last = 0L
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                            val seen = list.layoutInfo.visibleItemsInfo
                            val own = seen.firstOrNull { down.position.y >= it.offset && down.position.y < it.offset + it.size }?.let { now.getOrNull(it.index) }?.let(key) ?: return@awaitEachGesture
                            val at = columnAt(down.position.x)
                            if (typedIn(own, at)) return@awaitEachGesture
                            val held = currentEvent.keyboardModifiers
                            val adds = held.isCtrlPressed || held.isMetaPressed
                            val again = at != null && last != 0L && own == row && at == column && down.uptimeMillis - last < viewConfiguration.doubleTapTimeoutMillis
                            last = if (again) 0L else down.uptimeMillis
                            keys.requestFocus()
                            editing = null
                            pressed(own, at, adds, held.isShiftPressed, again)
                            if (again || adds || at == null || down.type != PointerType.Mouse) return@awaitEachGesture
                            var onto = own to at
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val y = change.position.y
                                val shown = list.layoutInfo.visibleItemsInfo
                                // Beyond an end, the next row out of sight.
                                val index = if (y < 0) shown.first().index - 1 else shown.firstOrNull { y < it.offset + it.size && y < size.height }?.index ?: (shown.last().index + if (y > size.height) 1 else 0)
                                val to = key(now.getOrNull(index.coerceIn(0, now.lastIndex)) ?: break) to (columnAt(change.position.x) ?: widths.first().first.key)
                                if (to == onto) continue
                                onto = to
                                pressed(to.first, to.second, false, true, false)
                            }
                        }
                    },
                    list,
                    foot,
                ) {
                    itemsIndexed(sorted, { _, item -> key(item).toString() }) { at, item ->
                        val own = key(item)
                        fun of(index: Int) = sorted.getOrNull(index)?.let { picks.of(key(it), across) }.orEmpty()
                        TableRow(item, laid, at, numbered[own], before, of(at - 1), of(at), of(at + 1), if (own == row) column else null, editing.takeIf { own == row }, {
                            // Its menu shut again, the keys are the table's.
                            keys.requestFocus()
                            menu(item)
                        }, { end, down -> ended(end, down) })
                    }
                }
            }
            Box(Modifier.matchParentSize(), Alignment.TopEnd) { Scrollbar(scrolled(list), Modifier.padding(top = HEAD), pointed = hovered) }
        }
    }
}

@Composable
private fun <T> Heads(state: TableState, columns: List<TableColumn<T>>, laid: List<Pair<TableColumn<T>, Dp>>, rows: List<T>, before: Dp, whole: Dp) {
    val words = Ditto.words
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.body
    val headStyle = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold)
    val escapes = LocalEscapes.current
    val density = LocalDensity.current
    val now by rememberUpdatedState(laid)
    var carried by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun fit(column: TableColumn<T>) {
        val widest = (listOf(measurer.measure(column.name, headStyle).size.width) + rows.take(FITTED).map { measurer.measure(column.text(it), style, maxLines = 1).size.width }).max()
        state.widths += column.key to with(density) { widest.toDp() } + CELL * 2 + 16.dp + if (column.icon != null) 24.dp else 0.dp
    }
    val line = Ditto.colors.primary
    val lastColumn = Ditto.words.lastColumn
    ContextMenu({
        columns.map { column -> MenuItem(column.name, checked = column.key !in state.hidden, enabled = column.key in state.hidden || state.hidden.size < columns.size - 1, why = lastColumn) { state.hidden = if (column.key in state.hidden) state.hidden - column.key else state.hidden + column.key } }
    }) {
        Row(Modifier.width(whole).height(HEAD).background(Ditto.colors.surfaceHighest)) {
            if (before > 0.dp) Spacer(Modifier.width(before))
            laid.forEach { (column, width) ->
                val target = carried?.second == column.key && carried?.first != column.key
                Box(Modifier.width(width).fillMaxHeight().drawBehind { if (target) drawRect(line, size = Size(2.dp.toPx(), size.height)) }) {
                    Row(
                        Modifier.fillMaxWidth().fillMaxHeight().pointerInput(column.key) {
                            carries(escapes, within = true, { by, press ->
                                // The column under the pointer, counted from this one's left edge.
                                var x = now.takeWhile { it.first.key != column.key }.fold(0f) { sum, (_, wide) -> sum + wide.toPx() } + press.x + by.x
                                val onto = now.firstOrNull { (_, wide) ->
                                    x -= wide.toPx()
                                    x < 0
                                } ?: now.last()
                                carried = column.key to onto.first.key
                            }) { kept ->
                                val at = carried
                                carried = null
                                if (kept && at != null) state.move(at.first, at.second, columns.map { it.key })
                            }
                        }.pointerInput(column.key) { detectTapGestures { state.press(column.key) } }.padding(horizontal = CELL),
                        Arrangement.spacedBy(4.dp, if (column.numeric) Alignment.End else Alignment.Start), Alignment.CenterVertically,
                    ) {
                        Text(column.name, Modifier.weight(1f, fill = false), headStyle, Ditto.colors.onSurface)
                        if (state.sortedBy == column.key) Icon(DittoIcons.ArrowUpward, null, Modifier.rotate(if (state.descending) 180f else 0f), 14.dp)
                    }
                    var from by remember { mutableStateOf(0.dp) }
                    Box(
                        Modifier.align(Alignment.CenterEnd).width(6.dp).fillMaxHeight().resizes(Resizes.Across, onReset = { fit(column) }) { first, by ->
                            if (first) from = now.firstOrNull { it.first.key == column.key }?.second ?: return@resizes
                            state.widths += column.key to (from + by.x).coerceAtLeast(TableState.LEAST)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> TableRow(
    item: T, laid: List<Pair<TableColumn<T>, Dp>>, at: Int, number: Int?, before: Dp, above: Set<String>, picked: Set<String>, below: Set<String>, cursor: String?, editing: String?, menu: () -> List<MenuEntry>,
    onEnd: (NameEnd, down: Boolean) -> Unit,
) {
    val colors = Ditto.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    ContextMenu(menu) {
        Row(
            Modifier.fillMaxWidth().height(Ditto.sizes.row).semantics { selected = picked.isNotEmpty() }.hoverable(source)
                .background(if (at % 2 == 0) colors.surfaceLow else colors.surfaceContainer).background(if (hovered) colors.stateHover else Color.Transparent)
                .drawWithCache {
                    var from = before.toPx()
                    val edges = laid.map { (_, width) -> from.also { from += width.toPx() } } + from
                    val drawn = pickedCells(edges, laid.map { it.first.key }, above, picked, below)
                    onDrawBehind { drawn?.let { (ground, line, inside) ->
                        drawPath(ground, colors.secondaryContainer)
                        cursor?.let { key -> laid.indexOfFirst { it.first.key == key } }?.takeIf { it >= 0 && cursor in picked }?.let { nth ->
                            clipPath(ground) { drawRect(colors.onSecondaryContainer.copy(alpha = CARET), Offset(edges[nth], 0f), Size(edges[nth + 1] - edges[nth], size.height)) }
                        }
                        clipPath(ground) {
                            drawPath(line, colors.primary, style = Stroke(4.dp.toPx()))
                            drawPath(inside, colors.primary)
                        }
                    } }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = Ditto.type.body.copy(fontFeatureSettings = "tnum")
            if (before > 0.dp) Text(number?.toString().orEmpty(), Modifier.width(before).padding(end = 14.dp), Ditto.type.caption.copy(fontFeatureSettings = "tnum"), colors.onSurfaceVariant, align = TextAlign.End)
            laid.forEach { (column, width) ->
                val ink = if (column.key in picked) colors.onSecondaryContainer else colors.onSurface
                Row(Modifier.width(width).padding(horizontal = CELL), Arrangement.spacedBy(8.dp, if (column.numeric) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
                    if (cursor == column.key && editing != null) {
                        var down by remember { mutableStateOf(false) }
                        InlineEditor(
                            column.text(item), { column.onEdit?.invoke(item, it) }, { end -> onEnd(end, down) }, Modifier.weight(1f).onPreviewKeyEvent {
                                if (it.type == KeyEventType.KeyDown) down = it.key == Key.Enter || it.key == Key.NumPadEnter
                                false
                            }, style = style, begun = editing.ifEmpty { null },
                        )
                    } else {
                        column.icon?.invoke(item)?.let { Icon(it, null, size = Ditto.sizes.smallIcon) }
                        Text(column.text(item), Modifier.weight(1f, fill = false), if (cursor == column.key && cursor in picked) style.copy(fontWeight = FontWeight.SemiBold) else style, ink)
                    }
                }
            }
        }
    }
}

/**
 * The ground of the [picked] cells of a row whose columns begin and end at [edges], and the part of the line round all picked cells
 * that runs here: where the cell beside, [above] or [below] isn't picked. Corners are round only where two such sides meet. Last
 * are the inner corners, which no side reaches.
 */
private fun CacheDrawScope.pickedCells(edges: List<Float>, keys: List<String>, above: Set<String>, picked: Set<String>, below: Set<String>): Triple<Path, Path, Path>? {
    if (picked.isEmpty()) return null
    val ground = Path()
    val line = Path()
    val inside = Path()
    val high = size.height
    val round = 6.dp.toPx()
    val notch = 2.dp.toPx()
    fun on(row: Set<String>, at: Int) = keys.getOrNull(at)?.let { it in row } == true
    for (at in keys.indices) {
        if (!on(picked, at)) continue
        val (left, right) = edges[at] to edges[at + 1]
        val (up, down) = on(above, at) to on(below, at)
        val (start, end) = on(picked, at - 1) to on(picked, at + 1)
        fun corner(a: Boolean, b: Boolean) = if (a || b) CornerRadius.Zero else CornerRadius(round)
        val cell = RoundRect(left, 0f, right, high, corner(up, start), corner(up, end), corner(down, end), corner(down, start))
        ground.addRoundRect(cell)
        line.outline(cell, !up, !end, !down, !start)
        // Where cells meet at an inner corner, the two lines leave a gap.
        fun inner(a: Boolean, b: Boolean, across: Boolean, x: Float, y: Float) {
            if (a && b && !across) inside.addRect(Rect(x - notch, y - notch, x + notch, y + notch))
        }
        inner(up, start, on(above, at - 1), left, 0f)
        inner(up, end, on(above, at + 1), right, 0f)
        inner(down, start, on(below, at - 1), left, high)
        inner(down, end, on(below, at + 1), right, high)
    }
    return Triple(ground, line, inside)
}

/** Adds the sides of [cell] that are asked for, each with the round corners it shares with the next. */
private fun Path.outline(cell: RoundRect, top: Boolean, right: Boolean, bottom: Boolean, left: Boolean) {
    val (a, b, c, d) = listOf(cell.topLeftCornerRadius.x, cell.topRightCornerRadius.x, cell.bottomRightCornerRadius.x, cell.bottomLeftCornerRadius.x)
    if (top) {
        moveTo(cell.left + a, cell.top)
        lineTo(cell.right - b, cell.top)
        if (right) arcTo(Rect(cell.right - 2 * b, cell.top, cell.right, cell.top + 2 * b), -90f, 90f, false)
    }
    if (right) {
        moveTo(cell.right, cell.top + b)
        lineTo(cell.right, cell.bottom - c)
        if (bottom) arcTo(Rect(cell.right - 2 * c, cell.bottom - 2 * c, cell.right, cell.bottom), 0f, 90f, false)
    }
    if (bottom) {
        moveTo(cell.right - c, cell.bottom)
        lineTo(cell.left + d, cell.bottom)
        if (left) arcTo(Rect(cell.left, cell.bottom - 2 * d, cell.left + 2 * d, cell.bottom), 90f, 90f, false)
    }
    if (left) {
        moveTo(cell.left, cell.bottom - d)
        lineTo(cell.left, cell.top + a)
        if (top) arcTo(Rect(cell.left, cell.top, cell.left + 2 * a, cell.top + 2 * a), 180f, 90f, false)
    }
}

private val HEAD = 32.dp

/** Room at the sides of a cell. */
private val CELL = 16.dp

/** How much lighter the cell with the caret is. */
private const val CARET = 0.13f

/** How many rows a column is fitted to; more would only make a long table slow. */
private const val FITTED = 500

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T, K : Any> Table(
    rows: List<T>, columns: List<TableColumn<T>>, key: (T) -> K, modifier: Modifier = Modifier, state: TableState = remember { TableState() }, chosen: Set<K> = emptySet(), onChoose: (Set<K>) -> Unit = {},
    onEnter: (T) -> Unit = {}, menu: (T) -> List<MenuEntry> = { emptyList() }, list: LazyListState = rememberLazyListState(),
): Unit = Table(rows, columns, key, modifier, state, chosen, onChoose, onEnter, menu, list, false)
