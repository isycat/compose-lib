package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/**
 * How wide the names of a panel's rows stand, which dragging the line between a name and its value changes for all of
 * them. [PropertyRows] gives one to its rows.
 */
@Stable
public class LabelColumn(
    internal val standard: Dp,
    width: Dp = standard,
    /** How far it is dragged; from a width to the same one, not at all. */
    internal val range: ClosedRange<Dp> = 48.dp..280.dp,
    /** Hears each width it is given by hand, for a program that keeps it. */
    private val onWidth: (Dp) -> Unit = {},
) {
    /** Its width: the standard one until it is dragged. */
    public var width: Dp by mutableStateOf(width)

    internal fun drag(to: Dp) {
        width = to.coerceIn(range)
        onWidth(width)
    }

    /** Each row's name and what it asks for. */
    internal val names = mutableStateMapOf<Any, NamedRow>()

    /** How wide each [PropertyRows] with this column is, names and values, as it was last laid out: a list has one for each of its items. */
    internal val rows = mutableStateMapOf<Any, Dp>()

    /** How wide a name is. */
    internal var wide: (String) -> Dp by mutableStateOf({ 0.dp })

    /**
     * Where the values begin, the same for every row. Beside a row of several numbers the names give way in a narrow panel,
     * all of them together and never so far that one is cut, so that those numbers have room in the column too. That goes by
     * the panel's width and its names, never by the numbers, or all would move as one changes. Dragged by hand, it stays as it was put.
     */
    internal val values: Dp
        get() {
            val asked = names.values.maxOfOrNull { it.values } ?: 0.dp
            if (asked == 0.dp || width != standard) return width
            val longest = names.values.maxOf { wide(it.name) + it.more + NAME_GAP }
            return ((rows.values.minOrNull() ?: Dp.Infinity) - asked).coerceAtLeast(longest).coerceAtMost(width)
        }
}

/** A row's [name], how much [more] room than other names it needs, and how much its [values] ask for: nothing where they take what there is. */
internal data class NamedRow(val name: String, val more: Dp, val values: Dp)

/** What stands free between a name and its value, at the least. */
private val NAME_GAP = 6.dp

public val LocalLabelColumn: ProvidableCompositionLocal<LabelColumn?> = staticCompositionLocalOf { null }

/** Rows one under another, 8 apart and 12 by touch, with their names in one column. They are compact in a dialog too. */
@Composable
public fun PropertyRows(modifier: Modifier = Modifier, column: LabelColumn = Ditto.sizes.label.let { remember(it) { LabelColumn(it) } }, content: @Composable ColumnScope.() -> Unit) {
    val measurer = rememberTextMeasurer()
    // As wide as a name gets once its value is changed.
    val style = Ditto.type.body.changed()
    val density = LocalDensity.current
    val wide = remember(measurer, style, density) {
        val measured = HashMap<String, Dp>()
        return@remember { name: String -> measured.getOrPut(name) { with(density) { measurer.measure(name, style, maxLines = 1).size.width.toDp() } } }
    }
    val key = remember { Any() }
    DisposableEffect(column, wide) {
        column.wide = wide
        onDispose { }
    }
    DisposableEffect(column) { onDispose { column.rows -= key } }
    val told = Modifier.layout { rows, room ->
        column.rows[key] = if (room.hasBoundedWidth) room.maxWidth.toDp() else Dp.Infinity
        val placed = rows.measure(room)
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
    DittoSized(DittoSizes.Compact) { CompositionLocalProvider(LocalLabelColumn provides column) { Column(modifier.then(told), Arrangement.spacedBy(Ditto.sizes.gap), content = content) } }
}

/**
 * A [name] and its value on one line; by touch the name stands above. [changed] is what a value set here by hand would
 * go back to, as it reads: it has a brighter name, a line at the panel's left edge and a button back. [about] explains it on a second line, on
 * pages. A right press on the name offers Copy, Paste and, once [changed], the way
 * back, and the program's own [menu] under them; [label] goes on the name where a program hears that press
 * itself, and then nothing else does. Copy and Paste know the controls of this package, and a program's own by [RowValue]. A value that is another thing's until one is set here, as a target's of its project, says with [back] whose it
 * goes back to, as “Back to the project’s”: that button is round. [tip] explains the name in a tooltip. Values that [wraps] make the row taller, the name beside their first line.
 * On a page of settings ([onPage]) a name is as bright as other text and takes a second line where it is long; above its
 * value, as under 600 wide, a lone switch still stands at the end of its line.
 *
 * It is a setting, compact in a dialog too, as Export's are. A field that a dialog itself asks for stands in a [DialogRow].
 */
@Composable
public fun PropertyRow(
    name: String,
    modifier: Modifier = Modifier,
    changed: String? = null,
    onBack: () -> Unit = {},
    about: String = "",
    menu: (() -> List<MenuEntry>)? = null,
    label: Modifier = Modifier,
    tip: String = "",
    wraps: Boolean = false,
    onPage: Boolean = false,
    back: String = "",
    value: @Composable RowScope.() -> Unit,
): Unit = DittoSized(DittoSizes.Compact) { WithRowValues { values ->
    val named: @Composable (Modifier) -> Unit = { place ->
        RowMenu(values, place, changed, back, onBack, menu, label) { RowName(name, changed != null, tip, it, onPage) }
    }
    val end: @Composable RowScope.() -> Unit = {
        // The menu of the field that is its value goes back too.
        val outer = LocalFieldMenu.current
        val to = back.ifEmpty { Ditto.words.backToDefault }
        val goesBack by rememberUpdatedState(if (changed == null) null else onBack)
        CompositionLocalProvider(LocalFieldMenu provides remember(outer, to) { { listOfNotNull(goesBack?.let { MenuItem(to) { it() } }) + outer() } }) { value() }
        if (changed != null) BackButton(changed, back, onBack)
    }
    Column(modifier.fillMaxWidth()) {
        val marked = if (changed == null) Modifier else Modifier.changedLine(if (onPage) PAGE_EDGE else Ditto.sizes.padding, firstLine = wraps && !Ditto.touch)
        if (onPage && (Ditto.touch || LocalNarrow.current)) PageRow(marked, { named(Modifier) }, end)
        else if (Ditto.touch) Column(marked) {
            named(Modifier.padding(bottom = 4.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = Ditto.sizes.control), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, end)
        } else Row(marked.fillMaxWidth().heightIn(min = Ditto.sizes.control), verticalAlignment = if (wraps) Alignment.Top else Alignment.CenterVertically) {
            NameCell(name) { named(if (wraps) Modifier.height(Ditto.sizes.control).wrapContentHeight() else Modifier) }
            if (onPage) OnPageValue(Modifier.weight(1f), end) else Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, end)
        }
        if (about.isNotEmpty()) KeyedText(about, Modifier.padding(top = 2.dp, bottom = 2.dp), Ditto.type.caption, Ditto.quietInk, lines = 6)
    }
} }

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun PropertyRow(
    name: String, modifier: Modifier = Modifier, changed: String? = null, onBack: () -> Unit = {}, about: String = "", menu: (() -> List<MenuEntry>)? = null, label: Modifier = Modifier, tip: String = "",
    wraps: Boolean = false, onPage: Boolean = false, value: @Composable RowScope.() -> Unit,
): Unit = PropertyRow(name, modifier, changed, onBack, about, menu, label, tip, wraps, onPage, "", value)

/** What puts a row's value back to [changed]: to the default, or where [back] says so to what it is elsewhere. */
@Composable
private fun BackButton(changed: String, back: String, onBack: () -> Unit) {
    val to = back.ifEmpty { Ditto.words.backToDefault }
    FieldButton(if (back.isEmpty()) DittoIcons.Undo else DittoIcons.BackToSource, if (changed.isEmpty()) to else "$to: $changed", tint = Ditto.quietInk, onClick = onBack)
}

/** Whether a page of settings stands where there is room for one column only. */
internal val LocalNarrow: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** Told by a [Switch] that it is what a row of a page sets, and by a [Checkbox] where its name is not [above] it. */
@Stable
internal class PageRowKind(val above: Boolean) {
    var switches by mutableStateOf(false)

    /** Whether something else stands before it in the row. */
    var later by mutableStateOf(false)
    var row: LayoutCoordinates? = null

    val placed: Modifier = Modifier.onPlaced { at -> row?.takeIf { it.isAttached }?.let { later = it.localPositionOf(at, Offset.Zero).x > 0f } }

    @Composable
    fun Told(): Unit = DisposableEffect(this) {
        switches = true
        onDispose { switches = false }
    }
}

internal val LocalPageRow: ProvidableCompositionLocal<PageRowKind?> = staticCompositionLocalOf { null }

/** A setting's [value] beside its name. A switch or a checkbox there lines up with the text of the fields in other rows, which stands 8 inside them. */
@Composable
private fun OnPageValue(modifier: Modifier, value: @Composable RowScope.() -> Unit) {
    val kind = remember { PageRowKind(above = false) }
    CompositionLocalProvider(LocalPageRow provides kind) {
        Row(
            modifier.layout { measurable, room ->
                val inset = if (kind.switches && !kind.later) 8.dp.roundToPx() else 0
                val placed = measurable.measure(room.offset(-inset))
                layout(room.constrainWidth(placed.width + inset), placed.height) { placed.placeRelative(inset, 0) }
            }.onPlaced { kind.row = it },
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically, value,
        )
    }
}

/** A setting under 600 wide: [name] with [value] below it, or at its end where that is a switch. */
@Composable
private fun PageRow(modifier: Modifier, name: @Composable () -> Unit, value: @Composable RowScope.() -> Unit) {
    val kind = remember { PageRowKind(above = true) }
    Layout({
        Box { name() }
        CompositionLocalProvider(LocalPageRow provides kind) { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = value) }
    }, modifier.fillMaxWidth()) { (first, second), room ->
        val wide = room.maxWidth
        if (kind.switches) {
            val end = second.measure(Constraints(maxWidth = wide))
            val start = first.measure(Constraints(maxWidth = (wide - end.width - 16.dp.roundToPx()).coerceAtLeast(0)))
            val high = maxOf(start.height, end.height, 56.dp.roundToPx())
            layout(wide, high) {
                start.placeRelative(0, (high - start.height) / 2)
                end.placeRelative(wide - end.width, (high - end.height) / 2)
            }
        } else {
            val above = first.measure(Constraints(maxWidth = wide))
            val below = second.measure(Constraints(maxWidth = wide))
            val from = above.height + 6.dp.roundToPx()
            layout(wide, from + below.height) {
                above.placeRelative(0, 0)
                below.placeRelative(0, from)
            }
        }
    }
}

/** A [name] with its switch at the row's end; the whole row presses it. [on] is null where the things chosen disagree. While it is not [enabled], [why] says so in a tooltip. */
@Composable
public fun SwitchRow(
    name: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, about: String = "", changed: String? = null, onBack: () -> Unit = {},
    /** Whose value it goes back to, as a [PropertyRow]'s. */
    back: String = "",
    why: String = "",
    /** A value that can be switched off stands before its switch, in the same row. */
    value: (@Composable RowScope.() -> Unit)? = null,
): Unit = DittoSized(DittoSizes.Compact) { WithRowValues { values ->
    val named: @Composable () -> Unit = { RowMenu(values, if (value == null) Modifier.fillMaxWidth() else Modifier, changed, back, onBack, null) { RowName(name, changed != null, modifier = it) } }
    val source = remember { MutableInteractionSource() }
    // With a value before it, only the switch presses.
    val whole = value == null
    val dim = if (whole && !enabled) Modifier.alpha(OFF) else Modifier
    Tooltip(if (enabled) "" else why, modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth()) {
        Row(
            (if (changed == null) Modifier else Modifier.changedLine()).fillMaxWidth().heightIn(min = Ditto.sizes.control).then(if (whole) Modifier.pressesSwitch(on, enabled, source, onChange) else Modifier),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            if (value == null) Box(Modifier.weight(1f).then(dim)) { named() }
            else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                NameCell(name) { named() }
                Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, value)
            }
            if (changed != null) Box(dim) { BackButton(changed, back, onBack) }
            SwitchOf(on, onChange, name, Modifier, enabled, false, if (whole) source else null)
        }
        if (about.isNotEmpty()) KeyedText(about, Modifier.padding(top = 2.dp, bottom = 2.dp), Ditto.type.caption, Ditto.quietInk, lines = 6)
    } }
} }

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun SwitchRow(
    name: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, about: String = "", changed: String? = null, onBack: () -> Unit = {}, back: String = "",
    value: (@Composable RowScope.() -> Unit)? = null,
): Unit = SwitchRow(name, on, onChange, modifier, enabled, about, changed, onBack, back, "", value)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun SwitchRow(
    name: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, about: String = "", changed: String? = null, onBack: () -> Unit = {},
    value: (@Composable RowScope.() -> Unit)? = null,
): Unit = SwitchRow(name, on, onChange, modifier, enabled, about, changed, onBack, "", "", value)

/** A row's name: cut where its column ends, with all of it in a tooltip then. */
@Composable
internal fun RowName(name: String, changed: Boolean = false, tip: String = "", modifier: Modifier = Modifier, onPage: Boolean = false) {
    var cut by remember { mutableStateOf(false) }
    Tooltip(if (!cut) tip else if (tip.isEmpty()) name else "$name: $tip", modifier) {
        val style = if (onPage && (Ditto.touch || LocalNarrow.current)) Ditto.type.page else Ditto.type.body
        Text(
            name, style = if (changed) style.changed() else style, color = if (onPage || changed) Ditto.ink else Ditto.quietInk, lines = if (onPage) 2 else 1,
            onLayout = { it: TextLayoutResult -> cut = it.hasVisualOverflow },
        )
    }
}

/** The name of a value that was changed. */
internal fun TextStyle.changed(): TextStyle = copy(fontWeight = FontWeight.Medium)

/** How far left of the names of a page of settings the line of a changed one stands. */
private val PAGE_EDGE = 12.dp

/**
 * The line that marks a row whose value was changed, [edge] left of where the row begins: in a panel that is the panel's
 * own edge. It is centred on the row, or on its [firstLine] where the name stands beside that. It takes no room, so that
 * all names begin at one place, and goes before whatever clips the row.
 */
@Composable
internal fun Modifier.changedLine(edge: Dp = Ditto.sizes.padding, firstLine: Boolean = false): Modifier {
    val color = Ditto.colors.changed
    val line = Ditto.sizes.control
    return drawBehind {
        val wide = 2.dp.toPx()
        val high = 16.dp.toPx()
        val ltr = layoutDirection == LayoutDirection.Ltr
        val left = if (ltr) -edge.toPx() else size.width + edge.toPx() - wide
        val top = ((if (firstLine) line.toPx().coerceAtMost(size.height) else size.height) - high) / 2
        val round = CornerRadius(1.dp.toPx())
        val square = CornerRadius.Zero
        val (start, end) = if (ltr) square to round else round to square
        drawPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(left, top), Size(wide, high)), topLeft = start, topRight = end, bottomRight = end, bottomLeft = start)) }, color)
    }
}

/** Where the values of a panel's rows begin. Every row that lays itself out goes by it, and reads it only as it does. */
@Composable
internal fun valuesBegin(): () -> Dp {
    val column = LocalLabelColumn.current
    val alone = Ditto.sizes.label
    return remember(column, alone) { { column?.values ?: alone } }
}

/** Has the column know a row by its [name], which needs [more] room than others do, and by the width that several [values] in it ask for. */
@Composable
internal fun ColumnName(name: String, more: Dp = 0.dp, values: Dp = 0.dp) {
    val column = LocalLabelColumn.current ?: return
    val key = remember { Any() }
    DisposableEffect(column, name, more, values) {
        column.names[key] = NamedRow(name, more, values)
        onDispose { column.names -= key }
    }
}

/** The column a row's [name] stands in. The line at its end is dragged to make it wider; a double press there fits the longest name. */
@Composable
internal fun NameCell(name: String, content: @Composable () -> Unit) {
    val column = LocalLabelColumn.current
    if (column == null) {
        Box(Modifier.width(Ditto.sizes.label).padding(end = 4.dp)) { content() }
        return
    }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // As wide as it gets once its value is changed.
    val style = Ditto.type.body.changed()
    ColumnName(name)
    Box(Modifier.layout { cell, room ->
        val wide = room.constrainWidth(column.values.roundToPx())
        val placed = cell.measure(room.copy(minWidth = wide, maxWidth = wide))
        layout(wide, placed.height) { placed.place(0, 0) }
    }, Alignment.CenterStart) {
        Box(Modifier.padding(end = NAME_GAP)) { content() }
        if (column.range.start < column.range.endInclusive) Box(Modifier.matchParentSize(), Alignment.CenterEnd) {
            var from by remember { mutableStateOf(0.dp) }
            Spacer(
                Modifier.width(6.dp).fillMaxHeight().resizes(Resizes.Across, onReset = {
                    val widest = column.names.values.maxOfOrNull { measurer.measure(it.name, style, maxLines = 1).size.width + with(density) { it.more.roundToPx() } } ?: 0
                    column.drag(with(density) { widest.toDp() } + 12.dp)
                }) { first, by ->
                    if (first) from = column.values
                    column.drag(from + by.x)
                },
            )
        }
    }
}
