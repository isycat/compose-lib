package com.isycat.compose.lists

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.LocalEscapes
import com.isycat.compose.behaviour.acrossPointer
import com.isycat.compose.behaviour.carries
import com.isycat.compose.fields.InlineEdit
import com.isycat.compose.popups.ContextMenu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text

/** A column of a [Table]. */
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

/**
 * Rows and columns that are sorted, chosen and edited. A press on a heading sorts by it, again turns it round, a third time
 * gives the [rows]' own order; a heading is dragged to move its column, its edge to size it, pressed twice there to fit it; and a
 * right press picks the columns. Enter or typing edits a cell that can be, Tab goes on and Enter down. Copying and
 * pasting speak to spreadsheets. It fills its room, and its head stays in view.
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
) {
    val sorted = remember(rows, columns, state.sortedBy, state.descending) { state.sorted(rows, columns) }
    val keys = remember { FocusRequester() }
    var row by remember { mutableStateOf<K?>(null) }
    var column by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var from by remember { mutableStateOf<K?>(null) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    BoxWithConstraints(modifier) {
        val laid = state.laid(columns, maxWidth - 12.dp)
        val whole = laid.fold(0.dp) { sum, (_, width) -> sum + width }
        fun rowAt() = sorted.indexOfFirst { key(it) == row }
        fun columnAt() = laid.indexOfFirst { it.first.key == column }.coerceAtLeast(0)
        fun go(to: Int, extends: Boolean = false) {
            val at = sorted.getOrNull(to.coerceIn(0, sorted.lastIndex.coerceAtLeast(0))) ?: return
            row = key(at)
            if (column == null) column = laid.first().first.key
            if (extends) {
                val a = sorted.indexOfFirst { key(it) == from }.coerceAtLeast(0)
                val b = sorted.indexOf(at)
                onChoose(sorted.subList(minOf(a, b), maxOf(a, b) + 1).map(key).toSet())
            } else {
                from = row
                onChoose(setOf(key(at)))
            }
        }
        fun edit(typed: String = "") {
            if (laid[columnAt()].first.onEdit != null) editing = typed
        }
        fun ended(next: Boolean, down: Boolean) {
            editing = null
            keys.requestFocus()
            if (next) {
                val after = laid.drop(columnAt() + 1).firstOrNull { it.first.onEdit != null }
                if (after != null) {
                    column = after.first.key
                    editing = ""
                } else if (rowAt() < sorted.lastIndex) {
                    go(rowAt() + 1)
                    column = laid.first { it.first.onEdit != null }.first.key
                    editing = ""
                }
            } else if (down) go(rowAt() + 1)
        }
        fun copy() {
            val taken = sorted.filter { key(it) in chosen }
            if (taken.isNotEmpty()) clipboard.setText(AnnotatedString(taken.joinToString("\n") { item -> laid.joinToString("\t") { it.first.text(item).replace('\t', ' ').replace('\n', ' ') } }))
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
            if (event.type != KeyEventType.KeyDown || editing != null) return false
            val held = event.isCtrlPressed || event.isMetaPressed
            when {
                held && event.key == Key.C -> copy()
                held && event.key == Key.V -> paste()
                held && event.key == Key.A -> onChoose(sorted.map(key).toSet())
                event.key == Key.DirectionDown -> go(rowAt() + 1, event.isShiftPressed)
                event.key == Key.DirectionUp -> go((rowAt() - 1).coerceAtLeast(0), event.isShiftPressed)
                event.key == Key.DirectionLeft -> column = laid[(columnAt() - 1).coerceAtLeast(0)].first.key
                event.key == Key.DirectionRight -> column = laid[(columnAt() + 1).coerceAtMost(laid.lastIndex)].first.key
                event.key == Key.MoveHome -> go(0, event.isShiftPressed)
                event.key == Key.MoveEnd -> go(sorted.lastIndex, event.isShiftPressed)
                rowAt() < 0 || held || event.isAltPressed -> return false
                event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.F2 -> if (laid[columnAt()].first.onEdit != null) edit() else onEnter(sorted[rowAt()])
                else -> {
                    val letter = event.utf16CodePoint.takeIf { it > 32 && it != 127 && it < 0xE000 }?.toChar() ?: return false
                    edit(letter.toString())
                }
            }
            return true
        }
        LaunchedEffect(row) {
            val at = rowAt()
            val seen = list.layoutInfo.visibleItemsInfo
            if (at >= 0 && seen.isNotEmpty() && seen.none { it.index == at && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) {
                list.scrollToItem(if (at <= seen.first().index) at else (at - seen.size + 2).coerceAtLeast(0))
            }
        }
        // The rows go on under the lane of the bar, so that the ground of a chosen one reaches the edge.
        Box(Modifier.hoverable(source)) {
            Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).focusRequester(keys).onKeyEvent(::hears).focusable()) {
                Heads(state, columns, laid, sorted)
                LazyColumn(Modifier.width(whole + 12.dp).weight(1f, fill = false).middleScroll(list), list) {
                    itemsIndexed(sorted, { _, item -> key(item).toString() }) { _, item ->
                        val own = key(item)
                        TableRow(
                            item, laid, own in chosen, if (own == row) column else null, editing.takeIf { own == row }, { menu(item) },
                            onPress = { at, adds, runs ->
                                keys.requestFocus()
                                editing = null
                                column = at
                                if (adds) {
                                    row = own
                                    from = own
                                    onChoose(if (own in chosen) chosen - own else chosen + own)
                                } else go(sorted.indexOf(item), runs)
                            },
                            onTwice = { if (laid[columnAt()].first.onEdit != null) edit() else onEnter(item) }, onEnd = ::ended,
                        )
                    }
                }
            }
            Box(Modifier.matchParentSize(), Alignment.TopEnd) { Scrollbar(scrolled(list), Modifier.padding(top = HEAD), pointed = hovered) }
        }
    }
}

@Composable
private fun <T> Heads(state: TableState, columns: List<TableColumn<T>>, laid: List<Pair<TableColumn<T>, Dp>>, rows: List<T>) {
    val words = Ditto.words
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.body
    val headStyle = Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold)
    val escapes = LocalEscapes.current
    val density = LocalDensity.current
    val now by rememberUpdatedState(laid)
    var carried by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun fit(column: TableColumn<T>) {
        val widest = (listOf(measurer.measure(column.name, headStyle).size.width) + rows.take(FITTED).map { measurer.measure(column.text(it), style, maxLines = 1).size.width }).max()
        state.widths += column.key to with(density) { widest.toDp() } + 24.dp + 16.dp + if (column.icon != null) 24.dp else 0.dp
    }
    val line = Ditto.colors.primary
    ContextMenu({
        columns.map { column -> MenuItem(column.name, checked = column.key !in state.hidden, enabled = column.key in state.hidden || state.hidden.size < columns.size - 1) { state.hidden = if (column.key in state.hidden) state.hidden - column.key else state.hidden + column.key } }
    }) {
        Row(Modifier.height(HEAD)) {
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
                        }.pointerInput(column.key) { detectTapGestures { state.press(column.key) } }.padding(horizontal = 12.dp),
                        Arrangement.spacedBy(4.dp, if (column.numeric) Alignment.End else Alignment.Start), Alignment.CenterVertically,
                    ) {
                        Text(column.name, Modifier.weight(1f, fill = false), headStyle, Ditto.colors.onSurfaceVariant)
                        if (state.sortedBy == column.key) Icon(DittoIcons.ArrowUpward, null, Modifier.rotate(if (state.descending) 180f else 0f), 14.dp)
                    }
                    Box(
                        Modifier.align(Alignment.CenterEnd).width(6.dp).fillMaxHeight().acrossPointer().pointerInput(column.key) {
                            detectTapGestures(onDoubleTap = { fit(column) })
                        }.pointerInput(column.key) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var wide = now.firstOrNull { it.first.key == column.key }?.second ?: return@awaitEachGesture
                                drag(down.id) {
                                    wide += it.positionChange().x.toDp()
                                    it.consume()
                                    state.widths += column.key to wide.coerceAtLeast(TableState.LEAST)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> TableRow(
    item: T, laid: List<Pair<TableColumn<T>, Dp>>, chosen: Boolean, cursor: String?, editing: String?, menu: () -> List<MenuEntry>, onPress: (column: String, adds: Boolean, runs: Boolean) -> Unit, onTwice: () -> Unit,
    onEnd: (next: Boolean, down: Boolean) -> Unit,
) {
    val colors = Ditto.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by rememberUpdatedState(onPress)
    val twice by rememberUpdatedState(onTwice)
    val now by rememberUpdatedState(laid)
    val line = colors.outlineVariant
    ContextMenu(menu) {
        Row(
            Modifier.fillMaxWidth().height(Ditto.sizes.row).semantics { selected = chosen }.hoverable(source).background(if (chosen) colors.secondaryContainer else if (hovered) colors.stateHover else Color.Transparent)
                .drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) }.pointerInput(Unit) {
                    var last = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                        val held = currentEvent.keyboardModifiers
                        var x = down.position.x
                        val at = now.firstOrNull { (_, wide) ->
                            x -= wide.toPx()
                            x < 0
                        } ?: now.last()
                        val again = last != 0L && down.uptimeMillis - last < viewConfiguration.doubleTapTimeoutMillis
                        last = if (again) 0L else down.uptimeMillis
                        if (again) twice() else pressed(at.first.key, held.isCtrlPressed || held.isMetaPressed, held.isShiftPressed)
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = if (chosen) colors.onSecondaryContainer else colors.onSurface
            val style = Ditto.type.body.copy(fontFeatureSettings = "tnum")
            laid.forEach { (column, width) ->
                Row(Modifier.width(width).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp, if (column.numeric) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
                    if (cursor == column.key && editing != null) {
                        var down by remember { mutableStateOf(false) }
                        InlineEdit(
                            column.text(item), { column.onEdit?.invoke(item, it) }, { next -> onEnd(next, down) }, Modifier.weight(1f).onPreviewKeyEvent {
                                if (it.type == KeyEventType.KeyDown) down = it.key == Key.Enter || it.key == Key.NumPadEnter
                                false
                            }, style = style, begun = editing.ifEmpty { null },
                        )
                    } else {
                        column.icon?.invoke(item)?.let { Icon(it, null, size = Ditto.sizes.smallIcon) }
                        Text(column.text(item), Modifier.weight(1f, fill = false), style, ink)
                    }
                }
            }
        }
    }
}

private val HEAD = 24.dp

/** How many rows a column is fitted to; more would only make a long table slow. */
private const val FITTED = 500
